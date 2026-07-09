package io.github.n0v4ont0p.ticktree;

import org.junit.jupiter.api.Test;

import static io.github.n0v4ont0p.ticktree.Status.FAILURE;
import static io.github.n0v4ont0p.ticktree.Status.RUNNING;
import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Phase 1 contract invariants + the Phase-2-readiness nesting proof (PLAN.md §18 Phase 1, §6.1). */
class NodeContractTest {

    /** A leaf returning a scripted status sequence, counting lifecycle calls. Extends AbstractNode,
     *  so its activation lifecycle is driven automatically by {@code tick()}. */
    static final class ScriptedLeaf extends AbstractNode {
        private final Status[] script;
        private int i = 0;
        int onEnterCount = 0, tickCount = 0, haltCount = 0;

        ScriptedLeaf(Status... script) { this.script = script; }

        @Override protected void onEnter(Blackboard bb) { onEnterCount++; i = 0; }
        @Override protected Status doTick(Blackboard bb) {
            tickCount++;
            return script[Math.min(i++, script.length - 1)];   // clamp: last status repeats
        }
        @Override protected void doHalt(Blackboard bb) { haltCount++; }
        @Override public String name() { return "scripted"; }
    }

    /** A hand-written stand-in for a real Phase 2 composite: a minimal sequence-like driver that
     *  ticks {@code a}, and on a's SUCCESS ticks {@code b}. It does ZERO onEnter/activation
     *  bookkeeping on its children — it only decides WHEN to tick/halt them. If activation
     *  semantics are correct, they come entirely from AbstractNode, not from this driver. */
    static final class FakeParent extends AbstractNode {
        private final Node a, b;
        FakeParent(Node a, Node b) { this.a = a; this.b = b; }

        @Override protected Status doTick(Blackboard bb) {
            Status sa = a.tick(bb);
            if (sa != SUCCESS) return sa;   // RUNNING / FAILURE bubble up
            return b.tick(bb);
        }
        @Override protected void doHalt(Blackboard bb) { a.halt(bb); b.halt(bb); }
        @Override public String name() { return "fakeParent"; }
    }

    // ── Phase 1 invariants, driven through BehaviorTree ────────────────────────────────────────

    @Test
    void onEnterFiresOncePerActivation_notPerTick() {
        ScriptedLeaf leaf = new ScriptedLeaf(RUNNING, RUNNING, SUCCESS);
        BehaviorTree tree = new BehaviorTree(leaf, new Blackboard());

        assertThat(tree.tick()).isEqualTo(RUNNING);
        assertThat(tree.tick()).isEqualTo(RUNNING);
        assertThat(tree.tick()).isEqualTo(SUCCESS);   // activation ends here

        assertThat(leaf.onEnterCount).isEqualTo(1);   // once for the whole 3-tick activation
        assertThat(leaf.tickCount).isEqualTo(3);

        assertThat(tree.tick()).isEqualTo(RUNNING);   // terminal ended it → next tick is fresh
        assertThat(leaf.onEnterCount).isEqualTo(2);
    }

    @Test
    void haltResetsStateSoReentryIsAFreshActivation() {
        ScriptedLeaf leaf = new ScriptedLeaf(RUNNING);
        BehaviorTree tree = new BehaviorTree(leaf, new Blackboard());

        assertThat(tree.tick()).isEqualTo(RUNNING);
        assertThat(leaf.onEnterCount).isEqualTo(1);

        tree.halt();
        assertThat(leaf.haltCount).isEqualTo(1);      // halt propagated to the running leaf

        tree.tick();                                  // re-entry after halt
        assertThat(leaf.onEnterCount).isEqualTo(2);   // fresh activation → onEnter again
    }

    @Test
    void haltWhenIdleIsASafeNoOp() {
        ScriptedLeaf leaf = new ScriptedLeaf(SUCCESS);
        BehaviorTree tree = new BehaviorTree(leaf, new Blackboard());

        assertThat(tree.tick()).isEqualTo(SUCCESS);   // terminal → tree is now idle
        tree.halt();                                  // must not touch the leaf
        assertThat(leaf.haltCount).isEqualTo(0);
    }

    @Test
    void conditionReturningRunningIsRejected() {
        Condition bad = new Condition() {
            @Override protected Status evaluate(Blackboard bb) { return RUNNING; }
            @Override public String name() { return "bad"; }
        };
        assertThatThrownBy(() -> bad.tick(new Blackboard()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("RUNNING");

        Condition badNull = new Condition() {
            @Override protected Status evaluate(Blackboard bb) { return null; }
            @Override public String name() { return "badNull"; }
        };
        assertThatThrownBy(() -> badNull.tick(new Blackboard()))
            .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void wellBehavedConditionPassesStatusThrough() {
        Condition ok = new Condition() {
            @Override protected Status evaluate(Blackboard bb) { return SUCCESS; }
            @Override public String name() { return "ok"; }
        };
        assertThat(ok.tick(new Blackboard())).isEqualTo(SUCCESS);
    }

    // ── Phase-2-readiness: a dumb driver gets correct activation semantics for free ─────────────

    @Test
    void nestedChildrenActivateCorrectlyWithDumbParent() {
        ScriptedLeaf a = new ScriptedLeaf(RUNNING, SUCCESS);
        ScriptedLeaf b = new ScriptedLeaf(SUCCESS);
        FakeParent parent = new FakeParent(a, b);
        Blackboard bb = new Blackboard();

        // Tick 1: a RUNNING → parent RUNNING. a entered once; b never touched.
        assertThat(parent.tick(bb)).isEqualTo(RUNNING);
        assertThat(a.onEnterCount).isEqualTo(1);
        assertThat(a.tickCount).isEqualTo(1);
        assertThat(b.onEnterCount).isEqualTo(0);

        // Tick 2: a SUCCESS (same activation — NOT re-entered), then b ticked once → SUCCESS.
        assertThat(parent.tick(bb)).isEqualTo(SUCCESS);
        assertThat(a.onEnterCount).isEqualTo(1);   // still 1 across the RUNNING→SUCCESS span
        assertThat(a.tickCount).isEqualTo(2);
        assertThat(b.onEnterCount).isEqualTo(1);
    }

    @Test
    void nestedChildReEntersAfterHalt_withNoParentBookkeeping() {
        ScriptedLeaf a = new ScriptedLeaf(RUNNING);
        ScriptedLeaf b = new ScriptedLeaf(SUCCESS);
        FakeParent parent = new FakeParent(a, b);
        Blackboard bb = new Blackboard();

        parent.tick(bb);                            // a RUNNING, entered once
        assertThat(a.onEnterCount).isEqualTo(1);

        parent.halt(bb);                            // parent halts children; a was active → reset
        assertThat(a.haltCount).isEqualTo(1);
        assertThat(b.haltCount).isEqualTo(0);       // b never activated → its halt is a no-op

        parent.tick(bb);                            // re-drive → a re-enters, again for free
        assertThat(a.onEnterCount).isEqualTo(2);
    }
}
