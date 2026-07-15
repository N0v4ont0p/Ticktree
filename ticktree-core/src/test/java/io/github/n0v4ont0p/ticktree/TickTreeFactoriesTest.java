package io.github.n0v4ont0p.ticktree;

import org.junit.jupiter.api.Test;

import static io.github.n0v4ont0p.ticktree.Status.FAILURE;
import static io.github.n0v4ont0p.ticktree.Status.RUNNING;
import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static io.github.n0v4ont0p.ticktree.TickTree.action;
import static io.github.n0v4ont0p.ticktree.TickTree.condition;
import static io.github.n0v4ont0p.ticktree.TickTree.cooldown;
import static io.github.n0v4ont0p.ticktree.TickTree.delay;
import static io.github.n0v4ont0p.ticktree.TickTree.forceFailure;
import static io.github.n0v4ont0p.ticktree.TickTree.forceSuccess;
import static io.github.n0v4ont0p.ticktree.TickTree.millis;
import static io.github.n0v4ont0p.ticktree.TickTree.parallelAll;
import static io.github.n0v4ont0p.ticktree.TickTree.parallelRace;
import static io.github.n0v4ont0p.ticktree.TickTree.rateLimit;
import static io.github.n0v4ont0p.ticktree.TickTree.repeatForever;
import static io.github.n0v4ont0p.ticktree.TickTree.retry;
import static io.github.n0v4ont0p.ticktree.TickTree.run;
import static io.github.n0v4ont0p.ticktree.TickTree.runOnce;
import static io.github.n0v4ont0p.ticktree.TickTree.seconds;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Dogfoods the {@code TickTree.*} public factory surface not already exercised elsewhere (Round 15
 * coverage closure). Each test asserts real behavior of the built node, not just "doesn't throw" —
 * this is also, independently, verifying the exact surface a consuming team actually calls.
 */
class TickTreeFactoriesTest {

    private final Blackboard bb = new Blackboard();

    @Test void parallelAll_requiresEverySuccess_abortsOnAnyFailure() {
        Node p = parallelAll(new ScriptedLeaf("a", SUCCESS), new ScriptedLeaf("b", FAILURE));
        assertThat(p.tick(bb)).isEqualTo(FAILURE);
    }

    @Test void parallelRace_firstToFinishWins() {
        Node p = parallelRace(new ScriptedLeaf("a", SUCCESS), new ScriptedLeaf("b", RUNNING));
        assertThat(p.tick(bb)).isEqualTo(SUCCESS);
    }

    @Test void forceSuccess_mapsFailureToSuccess_passesRunningThrough() {
        assertThat(forceSuccess(new ScriptedLeaf(FAILURE)).tick(bb)).isEqualTo(SUCCESS);
        assertThat(forceSuccess(new ScriptedLeaf(RUNNING)).tick(bb)).isEqualTo(RUNNING);
    }

    @Test void forceFailure_mapsSuccessToFailure_passesRunningThrough() {
        assertThat(forceFailure(new ScriptedLeaf(SUCCESS)).tick(bb)).isEqualTo(FAILURE);
        assertThat(forceFailure(new ScriptedLeaf(RUNNING)).tick(bb)).isEqualTo(RUNNING);
    }

    @Test void repeatForever_restartsChildOnSuccess_exitsOnFailure() {
        ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
        Node r = repeatForever(child);
        assertThat(r.tick(bb)).isEqualTo(RUNNING);
        assertThat(r.tick(bb)).isEqualTo(RUNNING);
        assertThat(child.onEnterCount).isEqualTo(2);   // restarted each time, via the real factory
        assertThat(repeatForever(new ScriptedLeaf(FAILURE)).tick(bb)).isEqualTo(FAILURE);
    }

    @Test void retry_exhaustsAttempts_returnsFailure() {
        Node r = retry(2, new ScriptedLeaf(FAILURE));
        assertThat(r.tick(bb)).isEqualTo(RUNNING);   // attempt 1
        assertThat(r.tick(bb)).isEqualTo(FAILURE);   // attempt 2 -> exhausted
    }

    @Test void runOnce_runsChildOnceEver_thenReplaysCachedResult() {
        ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
        Node r = runOnce(child);
        assertThat(r.tick(bb)).isEqualTo(SUCCESS);
        assertThat(r.tick(bb)).isEqualTo(SUCCESS);
        assertThat(child.tickCount).isEqualTo(1);
    }

    @Test void cooldown_defaultClock_blocksReRunImmediatelyAfterCompletion() {
        // Real SystemTimeSource wall clock; a 60s cooldown vastly exceeds real test execution
        // time, so "still cooling" is a deterministic assertion, not a timing guess.
        ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
        Node c = cooldown(seconds(60), child);
        assertThat(c.tick(bb)).isEqualTo(SUCCESS);   // child runs, cooldown starts
        assertThat(c.tick(bb)).isEqualTo(FAILURE);   // still cooling -> child not re-ticked
        assertThat(child.tickCount).isEqualTo(1);
    }

    @Test void cooldown_explicitClock_reRunsAfterDurationElapses() {
        FakeClock clock = new FakeClock();
        ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
        Node c = cooldown(1000, clock, child);
        assertThat(c.tick(bb)).isEqualTo(SUCCESS);
        assertThat(c.tick(bb)).isEqualTo(FAILURE);
        clock.advance(1000);
        assertThat(c.tick(bb)).isEqualTo(SUCCESS);   // cooldown elapsed -> tickable again
        assertThat(child.tickCount).isEqualTo(2);
    }

    @Test void delay_defaultClock_withholdsChildImmediately() {
        ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
        Node d = delay(seconds(60), child);          // 60s vastly exceeds real test execution time
        assertThat(d.tick(bb)).isEqualTo(RUNNING);   // still waiting -> child untouched
        assertThat(child.tickCount).isZero();
    }

    @Test void delay_explicitClock_ticksChildOnceDurationElapses() {
        FakeClock clock = new FakeClock();
        ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
        Node d = delay(1000, clock, child);
        assertThat(d.tick(bb)).isEqualTo(RUNNING);
        clock.advance(1000);
        assertThat(d.tick(bb)).isEqualTo(SUCCESS);
        assertThat(child.tickCount).isEqualTo(1);
    }

    @Test void rateLimit_defaultClock_alwaysRunsChildOnFirstTick() {
        ScriptedLeaf child = new ScriptedLeaf(RUNNING);
        Node r = rateLimit(1.0, child);              // first tick is never throttled (§ activation reset)
        assertThat(r.tick(bb)).isEqualTo(RUNNING);
        assertThat(child.tickCount).isEqualTo(1);
    }

    @Test void rateLimit_explicitClock_throttlesThenReTicksAfterPeriod() {
        FakeClock clock = new FakeClock();
        ScriptedLeaf child = new ScriptedLeaf(RUNNING);
        Node r = rateLimit(1000.0, clock, child);     // period = 1_000_000 ns
        assertThat(r.tick(bb)).isEqualTo(RUNNING);
        assertThat(child.tickCount).isEqualTo(1);
        assertThat(r.tick(bb)).isEqualTo(RUNNING);    // throttled
        assertThat(child.tickCount).isEqualTo(1);
        clock.advance(1_000_000);
        assertThat(r.tick(bb)).isEqualTo(RUNNING);
        assertThat(child.tickCount).isEqualTo(2);
    }

    @Test void action_statefulActionOverload_drivesTheRealLifecycle() {
        // Exercises TickTree.action(name, StatefulAction) specifically — the entry point every
        // FTC Command shim (Round 11) actually goes through, wired end-to-end via the fluent builder.
        StatefulAction body = new StatefulAction() {
            int starts = 0;
            @Override public void onStart(Blackboard b) { starts++; }
            @Override public Status onRunning(Blackboard b) { return starts == 1 ? SUCCESS : FAILURE; }
            @Override public void onHalt(Blackboard b) {}
        };
        BehaviorTree tree = TickTree.tree("t").root(action("cmd", body)).build(bb);
        assertThat(tree.tick()).isEqualTo(SUCCESS);
    }

    @Test void run_executesRunnableOnceAndReturnsSuccess() {
        int[] calls = {0};
        Node r = run("resetEncoders", () -> calls[0]++);
        assertThat(r.tick(bb)).isEqualTo(SUCCESS);
        assertThat(calls[0]).isEqualTo(1);
    }

    @Test void condition_predicateOverload_readsBlackboardState() {
        Key<Integer> n = Key.of("n", Integer.class);
        bb.set(n, 5);
        Condition c = condition("positive", b -> b.get(n) > 0);
        assertThat(c.tick(bb)).isEqualTo(SUCCESS);
        bb.set(n, -1);
        assertThat(c.tick(bb)).isEqualTo(FAILURE);
        assertThat(c.name()).isEqualTo("positive");   // reports the given name for telemetry
    }

    @Test void millis_convertsToNanosCorrectly() {
        assertThat(millis(500)).isEqualTo(500_000_000L);
        assertThat(millis(1)).isEqualTo(1_000_000L);
    }
}
