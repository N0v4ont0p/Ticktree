package io.github.n0v4ont0p.ticktree;

import org.junit.jupiter.api.Test;

import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Every constructor's argument-validation guard, across the core module — each proves the same
 * real, documented contract: fail fast with a clear exception rather than NPE (or silently
 * misbehave) somewhere downstream. {@link Repeat}'s {@code times<1} and empty-composite guards are
 * already covered elsewhere (DecoratorTest, CompositeTest); this class fills the remaining gaps
 * identified via JaCoCo (Round 15).
 */
class ConstructorValidationTest {

    private final FakeClock clock = new FakeClock();

    @Test void timeoutRejectsNullClock() {
        assertThatThrownBy(() -> new Timeout(1000, null, new ScriptedLeaf(SUCCESS)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void cooldownRejectsNullClock() {
        assertThatThrownBy(() -> new Cooldown(1000, null, new ScriptedLeaf(SUCCESS)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void delayRejectsNullClock() {
        assertThatThrownBy(() -> new Delay(1000, null, new ScriptedLeaf(SUCCESS)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void rateLimitRejectsNullClock() {
        assertThatThrownBy(() -> new RateLimit(1.0, null, new ScriptedLeaf(SUCCESS)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void rateLimitRejectsNonPositiveHz() {
        assertThatThrownBy(() -> new RateLimit(0.0, clock, new ScriptedLeaf(SUCCESS)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RateLimit(-1.0, clock, new ScriptedLeaf(SUCCESS)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void guardRejectsNullCondition() {
        assertThatThrownBy(() -> new Guard(null, new ScriptedLeaf(SUCCESS)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void retryRejectsNonPositiveTimes() {
        assertThatThrownBy(() -> new Retry(0, new ScriptedLeaf(SUCCESS)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void parallelRejectsNullPolicies() {
        assertThatThrownBy(() -> new Parallel(null, Parallel.Policy.REQUIRE_ONE, new ScriptedLeaf(SUCCESS)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Parallel(Parallel.Policy.REQUIRE_ONE, null, new ScriptedLeaf(SUCCESS)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void compositeRejectsNullChildrenArray_viaThePublicFactory() {
        // Reached through the real public API (varargs accepts an explicit null-array cast) —
        // proves the defensive check holds even via the surface a consuming team actually uses.
        assertThatThrownBy(() -> TickTree.sequence((Node[]) null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void keyOfRejectsNullNameOrType() {
        assertThatThrownBy(() -> Key.of(null, String.class)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Key.of("k", null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void blackboardSetRejectsNullKey() {
        assertThatThrownBy(() -> new Blackboard().set(null, "value"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void functionalActionRejectsNullNameOrBody() {
        assertThatThrownBy(() -> new FunctionalAction(null, bb -> SUCCESS))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FunctionalAction("a", null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void functionalConditionRejectsNullNameOrTest() {
        assertThatThrownBy(() -> new FunctionalCondition(null, bb -> true))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FunctionalCondition("c", null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void statefulActionNodeRejectsNullNameOrBody() {
        StatefulAction body = new StatefulAction() {
            @Override public void onStart(Blackboard bb) {}
            @Override public Status onRunning(Blackboard bb) { return SUCCESS; }
            @Override public void onHalt(Blackboard bb) {}
        };
        assertThatThrownBy(() -> new StatefulActionNode(null, body))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new StatefulActionNode("a", null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void behaviorTreeRejectsNullRootOrBlackboard_viaEitherConstructor() {
        Blackboard bb = new Blackboard();
        Node root = new ScriptedLeaf(SUCCESS);

        assertThatThrownBy(() -> new BehaviorTree(null, bb))                 // 2-arg ctor, null root
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BehaviorTree(root, null))               // 2-arg ctor, null blackboard
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BehaviorTree("t", null, bb))            // 3-arg ctor, null root
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BehaviorTree("t", root, null))          // 3-arg ctor, null blackboard
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void behaviorTree3ArgConstructor_nullName_fallsBackToRootName() {
        // The 3-arg constructor (unlike TreeBuilder) tolerates a null name and falls back to the
        // root's name — the same fallback the 2-arg constructor performs, but reached directly.
        Node root = new ScriptedLeaf("myRoot", SUCCESS);
        BehaviorTree tree = new BehaviorTree(null, root, new Blackboard());
        assertThat(tree.name()).isEqualTo("myRoot");
    }

    @Test void treeBuilderRejectsNullName() {
        assertThatThrownBy(() -> TickTree.tree(null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void buildRejectsNullBlackboard() {
        assertThatThrownBy(() -> TickTree.tree("t").root(new ScriptedLeaf(SUCCESS)).build(null))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
