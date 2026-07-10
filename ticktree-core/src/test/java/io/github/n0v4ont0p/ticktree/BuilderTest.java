package io.github.n0v4ont0p.ticktree;

import org.junit.jupiter.api.Test;

import static io.github.n0v4ont0p.ticktree.Status.RUNNING;
import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static io.github.n0v4ont0p.ticktree.TickTree.action;
import static io.github.n0v4ont0p.ticktree.TickTree.condition;
import static io.github.n0v4ont0p.ticktree.TickTree.guard;
import static io.github.n0v4ont0p.ticktree.TickTree.inverter;
import static io.github.n0v4ont0p.ticktree.TickTree.reactiveSelector;
import static io.github.n0v4ont0p.ticktree.TickTree.reactiveSequence;
import static io.github.n0v4ont0p.ticktree.TickTree.seconds;
import static io.github.n0v4ont0p.ticktree.TickTree.selector;
import static io.github.n0v4ont0p.ticktree.TickTree.sequence;
import static io.github.n0v4ont0p.ticktree.TickTree.timeout;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Phase 5 Part A: the two §6.7 example trees build and tick through the real fluent API. */
class BuilderTest {

    enum Element { LEFT, CENTER, RIGHT }
    static final Key<Element> ELEMENT = Key.of("element", Element.class);

    @Test
    void teleOpExampleBuildsAndTicks() {
        Blackboard bb = new Blackboard();
        boolean[] endgame = {false};
        boolean[] overriding = {false};

        BehaviorTree tree = TickTree.tree("teleop").root(
            reactiveSelector(                                   // priority arbitration
                guard(() -> endgame[0],
                    sequence(
                        action("driveToPark", () -> SUCCESS),
                        action("engageHang", () -> SUCCESS))),
                guard(() -> !overriding[0],
                    reactiveSequence(
                        condition("hasGamePiece", () -> true),
                        action("alignToGoal", () -> SUCCESS),
                        action("score", () -> SUCCESS))),
                action("driverControl", () -> RUNNING)         // fallback
            )
        ).build(bb);

        assertThat(tree.name()).isEqualTo("teleop");
        // endgame off, not overriding → auto-score branch runs to SUCCESS.
        assertThat(tree.tick()).isEqualTo(SUCCESS);

        // Driver overrides and no endgame → both guards fail → fallback driverControl runs.
        overriding[0] = true;
        assertThat(tree.tick()).isEqualTo(RUNNING);
    }

    @Test
    void autonomousExampleBuildsAndTicks() {
        Blackboard bb = new Blackboard();

        BehaviorTree auto = TickTree.tree("auto").root(
            sequence(
                action("scanElement", b -> { b.set(ELEMENT, Element.LEFT); return SUCCESS; }),  // writes blackboard
                selector(
                    guard(b -> b.get(ELEMENT) == Element.LEFT,   action("scoreLeft",   () -> SUCCESS)),
                    guard(b -> b.get(ELEMENT) == Element.CENTER, action("scoreCenter", () -> SUCCESS)),
                    action("scoreRight", () -> SUCCESS)
                ),
                timeout(seconds(5), action("park", () -> SUCCESS))
            )
        ).build(bb);

        assertThat(auto.tick()).isEqualTo(SUCCESS);
        assertThat(bb.get(ELEMENT)).isEqualTo(Element.LEFT);   // the scan action wrote through
    }

    // ── Build-time structural validation ────────────────────────────────────────────────────────

    @Test void buildWithoutRootFails() {
        assertThatThrownBy(() -> TickTree.tree("x").build(new Blackboard()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("no root");
    }

    @Test void emptyCompositeFailsAtConstruction() {
        assertThatThrownBy(() -> sequence())   // no children — surfaces before build()
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void decoratorWithNoChildFails() {
        assertThatThrownBy(() -> inverter(null))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
