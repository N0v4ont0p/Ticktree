package io.github.n0v4ont0p.ticktree.ftc;

import com.qualcomm.robotcore.hardware.Gamepad;

import org.junit.jupiter.api.Test;

import io.github.n0v4ont0p.ticktree.Blackboard;
import io.github.n0v4ont0p.ticktree.Condition;
import io.github.n0v4ont0p.ticktree.Status;

import static org.assertj.core.api.Assertions.assertThat;

/** Phase 7 Part B: gamepad-backed Condition factories read LIVE gamepad state each tick (§9.3). */
class ConditionsTest {

    private final Blackboard bb = new Blackboard();

    @Test void gamepadButtonReadsLiveState() {
        Gamepad gp = new Gamepad();
        Condition c = Conditions.gamepad("aPressed", gp, g -> g.a);

        gp.a = false;
        assertThat(c.tick(bb)).isEqualTo(Status.FAILURE);
        gp.a = true;
        assertThat(c.tick(bb)).isEqualTo(Status.SUCCESS);   // same Condition, updated gamepad → different result
    }

    @Test void triggerCrossesThreshold() {
        Gamepad gp = new Gamepad();
        Condition c = Conditions.trigger("boost", gp, g -> g.right_trigger, 0.5);

        gp.right_trigger = 0.2f;
        assertThat(c.tick(bb)).isEqualTo(Status.FAILURE);
        gp.right_trigger = 0.8f;
        assertThat(c.tick(bb)).isEqualTo(Status.SUCCESS);
    }
}
