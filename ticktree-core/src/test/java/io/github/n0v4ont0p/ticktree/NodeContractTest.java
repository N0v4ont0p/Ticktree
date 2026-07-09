package io.github.n0v4ont0p.ticktree;

import org.junit.jupiter.api.Test;

import static io.github.n0v4ont0p.ticktree.Status.FAILURE;
import static io.github.n0v4ont0p.ticktree.Status.RUNNING;
import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Phase 1 contract invariants on a trivial single-leaf tree (PLAN.md §18 Phase 1). */
class NodeContractTest {

    /** A leaf returning a scripted status sequence, counting lifecycle calls. */
    static final class ScriptedLeaf implements Action {
        private final Status[] script;
        private int i = 0;
        int onEnterCount = 0, tickCount = 0, haltCount = 0;

        ScriptedLeaf(Status... script) { this.script = script; }

        @Override public void onEnter(Blackboard bb) { onEnterCount++; i = 0; }
        @Override public Status tick(Blackboard bb) {
            tickCount++;
            return script[Math.min(i++, script.length - 1)];   // clamp: last status repeats
        }
        @Override public void halt(Blackboard bb) { haltCount++; }
        @Override public String name() { return "scripted"; }
    }

    @Test
    void onEnterFiresOncePerActivation_notPerTick() {
        ScriptedLeaf leaf = new ScriptedLeaf(RUNNING, RUNNING, SUCCESS);
        BehaviorTree tree = new BehaviorTree(leaf, new Blackboard());

        assertThat(tree.tick()).isEqualTo(RUNNING);
        assertThat(tree.tick()).isEqualTo(RUNNING);
        assertThat(tree.tick()).isEqualTo(SUCCESS);   // activation ends here

        assertThat(leaf.onEnterCount).isEqualTo(1);   // once for the whole 3-tick activation
        assertThat(leaf.tickCount).isEqualTo(3);

        // The terminal status ended the activation; the next tick is a fresh one.
        assertThat(tree.tick()).isEqualTo(RUNNING);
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
            @Override public Status evaluate(Blackboard bb) { return RUNNING; }
            @Override public String name() { return "bad"; }
        };
        assertThatThrownBy(() -> bad.tick(new Blackboard()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("RUNNING");

        Condition badNull = new Condition() {
            @Override public Status evaluate(Blackboard bb) { return null; }
            @Override public String name() { return "badNull"; }
        };
        assertThatThrownBy(() -> badNull.tick(new Blackboard()))
            .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void wellBehavedConditionPassesStatusThrough() {
        Condition ok = new Condition() {
            private boolean flag = true;
            @Override public Status evaluate(Blackboard bb) { return flag ? SUCCESS : FAILURE; }
            @Override public String name() { return "ok"; }
        };
        assertThat(ok.tick(new Blackboard())).isEqualTo(SUCCESS);
    }
}
