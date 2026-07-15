package io.github.n0v4ont0p.ticktree;

import org.junit.jupiter.api.Test;

import static io.github.n0v4ont0p.ticktree.Status.RUNNING;
import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static io.github.n0v4ont0p.ticktree.TickTree.action;
import static io.github.n0v4ont0p.ticktree.TickTree.guard;
import static io.github.n0v4ont0p.ticktree.TickTree.reactiveSelector;
import static io.github.n0v4ont0p.ticktree.TickTree.subtree;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Phase 5 Part B: introspection — lastStatus, active-path line, snapshot, zero-cost when unused. */
class IntrospectionTest {

    /** reactiveSelector where a guard fails and a named subtree runs — a known active path. */
    private BehaviorTree runningTree() {
        return TickTree.tree("teleop").root(
            reactiveSelector(
                guard(() -> false, action("parkRoutine", () -> SUCCESS)),      // fails
                subtree("autoScore", action("alignToGoal", () -> RUNNING))     // runs
            )
        ).build(new Blackboard());
    }

    @Test void lastStatusReflectsMostRecentTickWithoutReTicking() {
        Action a = action("x", () -> SUCCESS);
        assertThat(a.lastStatus()).isNull();          // never ticked
        a.tick(new Blackboard());
        assertThat(a.lastStatus()).isEqualTo(SUCCESS);
        assertThat(a.lastStatus()).isEqualTo(SUCCESS); // querying again doesn't tick
    }

    @Test void activePathLineFollowsTheRunningBranch() {
        BehaviorTree tree = runningTree();
        tree.tick();
        assertThat(TreeVisitor.activePath(tree))
            .isEqualTo("teleop ▸ autoScore ▸ alignToGoal [RUNNING]");
    }

    @Test void snapshotCapturesNameTypeStatusActiveAndChildren() {
        BehaviorTree tree = runningTree();
        tree.tick();
        NodeSnapshot root = TreeVisitor.snapshot(tree);

        assertThat(root.name).isEqualTo("reactiveSelector");
        assertThat(root.type).isEqualTo("ReactiveSelector");
        assertThat(root.lastStatus).isEqualTo(RUNNING);
        assertThat(root.active).isTrue();
        assertThat(root.children).hasSize(2);

        assertThat(root.children.get(0).active).isFalse();          // the failed guard branch
        NodeSnapshot autoScore = root.children.get(1);
        assertThat(autoScore.name).isEqualTo("autoScore");
        assertThat(autoScore.active).isTrue();
        assertThat(autoScore.children.get(0).name).isEqualTo("alignToGoal");
        assertThat(autoScore.children.get(0).lastStatus).isEqualTo(RUNNING);
    }

    @Test void nodeSnapshotToString_reflectsTypeNameStatusAndActiveFlag() {
        BehaviorTree tree = runningTree();
        tree.tick();
        NodeSnapshot autoScore = TreeVisitor.snapshot(tree).children.get(1);   // active: subtree("autoScore", ...)

        assertThat(autoScore.toString()).isEqualTo("Subtree(autoScore)=RUNNING *");   // active -> trailing " *"

        NodeSnapshot idleBranch = TreeVisitor.snapshot(tree).children.get(0);         // the failed guard branch
        assertThat(idleBranch.toString()).doesNotContain(" *");                       // inactive -> no marker
    }

    @Test void tickWithNoVisitorAttachedIsAllocationFree() {
        assumeTrue(AllocationHarness.supported());

        // A representative tree: reactive selector, two guards, a running fallback. No visitor calls.
        BehaviorTree tree = TickTree.tree("teleop").root(
            reactiveSelector(
                guard(() -> false, action("a", () -> SUCCESS)),
                guard(() -> false, action("b", () -> SUCCESS)),
                action("driverControl", () -> RUNNING)
            )
        ).build(new Blackboard());

        // Steady-state tick, nobody watching: only enum returns + a lastStatus field write per node.
        long allocated = AllocationHarness.bytesOver(tree::tick);
        assertThat(allocated).isLessThan(AllocationHarness.NOISE_FLOOR_BYTES);
    }
}
