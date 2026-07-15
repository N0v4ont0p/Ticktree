package io.github.n0v4ont0p.ticktree;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static io.github.n0v4ont0p.ticktree.Status.FAILURE;
import static io.github.n0v4ont0p.ticktree.Status.RUNNING;
import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Direct, rigorous tests for {@link StatefulActionNode} — the adapter every non-Command
 * {@link StatefulAction} goes through (PLAN.md §6.4). Held to the same standard as
 * {@code NodeContractTest} (Phase 1) and the halt-propagation tests in Phases 2-3.
 */
class StatefulActionNodeTest {

    /** Hand-written recording StatefulAction: scripted onRunning results (last repeats), full
     *  call-order log, and per-callback counts. Mirrors ScriptedLeaf's pattern. */
    static final class RecordingStatefulAction implements StatefulAction {
        private final Status[] script;
        private int i = 0;
        int onStartCount = 0, onRunningCount = 0, onHaltCount = 0;
        final List<String> order = new ArrayList<>();

        RecordingStatefulAction(Status... script) { this.script = script; }

        @Override public void onStart(Blackboard bb) { onStartCount++; order.add("onStart"); i = 0; }
        @Override public Status onRunning(Blackboard bb) {
            onRunningCount++;
            Status s = script[Math.min(i++, script.length - 1)];
            order.add("onRunning:" + s);
            return s;
        }
        @Override public void onHalt(Blackboard bb) { onHaltCount++; order.add("onHalt"); }
    }

    private final Blackboard bb = new Blackboard();

    @Test
    void reportsTheGivenNameForTelemetry() {
        StatefulActionNode node = new StatefulActionNode("driveToPoint", new RecordingStatefulAction(SUCCESS));
        assertThat(node.name()).isEqualTo("driveToPoint");
    }

    @Test
    void onStartFiresExactlyOncePerActivation_notPerTick() {
        RecordingStatefulAction body = new RecordingStatefulAction(RUNNING, RUNNING, SUCCESS);
        StatefulActionNode node = new StatefulActionNode("a", body);

        assertThat(node.tick(bb)).isEqualTo(RUNNING);
        assertThat(node.tick(bb)).isEqualTo(RUNNING);
        assertThat(node.tick(bb)).isEqualTo(SUCCESS);

        assertThat(body.onStartCount).isEqualTo(1);      // once for the whole 3-tick activation
        assertThat(body.onRunningCount).isEqualTo(3);    // once per tick
    }

    @Test
    void onRunningDrivesReturnedStatusAcrossMultiTickSequence() {
        RecordingStatefulAction body = new RecordingStatefulAction(RUNNING, RUNNING, RUNNING, FAILURE);
        StatefulActionNode node = new StatefulActionNode("a", body);

        assertThat(node.tick(bb)).isEqualTo(RUNNING);
        assertThat(node.tick(bb)).isEqualTo(RUNNING);
        assertThat(node.tick(bb)).isEqualTo(RUNNING);
        assertThat(node.tick(bb)).isEqualTo(FAILURE);
        assertThat(body.onRunningCount).isEqualTo(4);
    }

    @Test
    void onHaltFiresExactlyOnceWhenPreemptedWhileRunning() {
        RecordingStatefulAction body = new RecordingStatefulAction(RUNNING);
        StatefulActionNode node = new StatefulActionNode("a", body);

        node.tick(bb);                       // now RUNNING / active
        node.halt(bb);

        assertThat(body.onHaltCount).isEqualTo(1);
        assertThat(body.order).containsExactly("onStart", "onRunning:RUNNING", "onHalt");
    }

    @Test
    void onHaltDoesNotFireAgainIfAlreadyTerminalThisActivation() {
        // Mirrors the Command-shim "not also end(false)" guarantee (Round 11), proved here at the
        // adapter every non-Command StatefulAction actually goes through.
        RecordingStatefulAction body = new RecordingStatefulAction(SUCCESS);
        StatefulActionNode node = new StatefulActionNode("a", body);

        assertThat(node.tick(bb)).isEqualTo(SUCCESS);   // terminal — activation already closed
        node.halt(bb);                                   // a driver calling halt anyway (sloppy or not)

        assertThat(body.onHaltCount).isEqualTo(0);       // no double "end" call
    }

    @Test
    void reEntryAfterHaltIsAFreshActivation() {
        RecordingStatefulAction body = new RecordingStatefulAction(RUNNING);
        StatefulActionNode node = new StatefulActionNode("a", body);

        node.tick(bb);
        node.halt(bb);
        assertThat(body.onStartCount).isEqualTo(1);

        node.tick(bb);                                   // re-entry
        assertThat(body.onStartCount).isEqualTo(2);      // onStart fires again — fresh activation
    }

    @Test
    void haltOnNeverStartedInstanceIsASafeNoOp() {
        RecordingStatefulAction body = new RecordingStatefulAction(SUCCESS);
        StatefulActionNode node = new StatefulActionNode("a", body);

        node.halt(bb);   // never ticked at all

        assertThat(body.onStartCount).isZero();
        assertThat(body.onRunningCount).isZero();
        assertThat(body.onHaltCount).isZero();
    }

    /**
     * The ordering question, pinned down explicitly (not assumed). Structurally: AbstractNode.tick()
     * flips its `active` flag to false SYNCHRONOUSLY, inside itself, the instant a terminal status is
     * determined — before tick() ever returns to any caller. AbstractNode.halt() only fires doHalt()
     * when `active` is still true. Since this is a single-threaded, non-reentrant polling model (§7.4
     * — the tick path never blocks/sleeps, and a StatefulAction has no handle back to its own node to
     * re-enter halt() from inside onRunning), there is no path by which halt() can observe "the same
     * tick" as a terminal onRunning return: by the time ANY caller could react to that terminal result,
     * the activation is already closed. The closest REAL scenario — a parent tick()s a child, sees
     * RUNNING, and on a LATER call halts it without ticking again (the actual halt-on-abandon pattern
     * every composite/decorator uses) — is exercised below, confirming halt() never re-invokes
     * onRunning as a side effect of halting.
     */
    @Test
    void haltAfterObservedRunning_neverReInvokesOnRunning_andFiresHaltExactlyOnce() {
        RecordingStatefulAction body = new RecordingStatefulAction(RUNNING);
        StatefulActionNode node = new StatefulActionNode("a", body);

        node.tick(bb);                                    // parent ticks; sees RUNNING
        assertThat(body.onRunningCount).isEqualTo(1);

        node.halt(bb);                                     // parent abandons — halts, does NOT tick again

        assertThat(body.onRunningCount).isEqualTo(1);      // halt never drove another onRunning call
        assertThat(body.onHaltCount).isEqualTo(1);
        assertThat(body.order).containsExactly("onStart", "onRunning:RUNNING", "onHalt");
    }
}
