package io.github.n0v4ont0p.ticktree.ftc;

import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Test;

import io.github.n0v4ont0p.ticktree.BehaviorTree;
import io.github.n0v4ont0p.ticktree.Blackboard;
import io.github.n0v4ont0p.ticktree.StatefulAction;
import io.github.n0v4ont0p.ticktree.Status;
import io.github.n0v4ont0p.ticktree.TickTree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Phase 7 Part B: the LinearOpMode run loop and its halt / InterruptedException guarantees (§7.4). */
class OpModeTreeRunnerTest {

    /** A running action that counts ticks, records halt, and can interrupt the thread on a chosen tick. */
    static final class CountingAction implements StatefulAction {
        int ticks;
        boolean halted;
        int interruptOnTick = -1;   // set >0 to self-interrupt the thread on that tick

        @Override public void onStart(Blackboard bb) {}
        @Override public Status onRunning(Blackboard bb) {
            ticks++;
            if (ticks == interruptOnTick) Thread.currentThread().interrupt();
            return Status.RUNNING;
        }
        @Override public void onHalt(Blackboard bb) { halted = true; }
    }

    private BehaviorTree treeWith(CountingAction body) {
        return TickTree.tree("t").root(TickTree.action("a", body)).build(new Blackboard());
    }

    @Test void runsUntilKeepRunningFalse_thenHaltsOnce() throws InterruptedException {
        CountingAction body = new CountingAction();
        BehaviorTree tree = treeWith(body);
        int[] calls = {0};
        BooleanSupplier keepRunning = () -> calls[0]++ < 3;   // true 3 times, then false

        OpModeTreeRunner.runLinear(tree, keepRunning);

        assertThat(body.ticks).isEqualTo(3);   // ticked while active
        assertThat(body.halted).isTrue();      // halted on normal exit
    }

    @Test void interruptionThrows_haltsTheTree_andDoesNotSwallowIt() {
        CountingAction body = new CountingAction();
        body.interruptOnTick = 1;              // interrupt the thread during the first tick
        BehaviorTree tree = treeWith(body);

        // keepRunning always true — only the interrupt ends the loop.
        assertThatThrownBy(() -> OpModeTreeRunner.runLinear(tree, () -> true))
            .isInstanceOf(InterruptedException.class);

        assertThat(body.ticks).isEqualTo(1);
        assertThat(body.halted).isTrue();                              // halted despite the exception
        assertThat(Thread.currentThread().isInterrupted()).isFalse(); // flag cleared when IE was thrown
    }

    @Test void nullArgumentsRejected() {
        BehaviorTree tree = treeWith(new CountingAction());
        assertThatThrownBy(() -> OpModeTreeRunner.runLinear(null, () -> false))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OpModeTreeRunner.runLinear(tree, null))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
