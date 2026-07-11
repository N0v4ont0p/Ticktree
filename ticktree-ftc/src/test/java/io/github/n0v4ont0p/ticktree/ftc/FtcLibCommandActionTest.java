package io.github.n0v4ont0p.ticktree.ftc;

import java.util.Collections;
import java.util.Set;

import com.arcrobotics.ftclib.command.Command;
import com.arcrobotics.ftclib.command.Subsystem;

import org.junit.jupiter.api.Test;

import io.github.n0v4ont0p.ticktree.BehaviorTree;
import io.github.n0v4ont0p.ticktree.Blackboard;
import io.github.n0v4ont0p.ticktree.Status;
import io.github.n0v4ont0p.ticktree.TickTree;

import static org.assertj.core.api.Assertions.assertThat;

/** Smoke tests for the FTCLib command shim (PLAN.md §9.2, Phase 7). Mirrors SolversLibCommandActionTest. */
class FtcLibCommandActionTest {

    /** A real FTCLib Command, hand-written (not a mock of TickTree's types): finishes once execute()
     *  has run {@code finishAfter} times. Records the lifecycle calls. */
    static final class FakeCommand implements Command {
        private final int finishAfter;
        int initializeCount, executeCount, endCount;
        Boolean lastInterrupted;

        FakeCommand(int finishAfter) { this.finishAfter = finishAfter; }

        @Override public void initialize() { initializeCount++; }
        @Override public void execute() { executeCount++; }
        @Override public boolean isFinished() { return executeCount >= finishAfter; }
        @Override public void end(boolean interrupted) { endCount++; lastInterrupted = interrupted; }
        @Override public Set<Subsystem> getRequirements() { return Collections.emptySet(); }
    }

    private BehaviorTree treeFor(Command command) {
        return TickTree.tree("t").root(TickTree.action("cmd", new FtcLibCommandAction(command))).build(new Blackboard());
    }

    @Test void initializeOnceThenExecutePerTickWhileRunning() {
        FakeCommand cmd = new FakeCommand(5);
        BehaviorTree tree = treeFor(cmd);

        assertThat(tree.tick()).isEqualTo(Status.RUNNING);
        assertThat(tree.tick()).isEqualTo(Status.RUNNING);
        assertThat(tree.tick()).isEqualTo(Status.RUNNING);

        assertThat(cmd.initializeCount).isEqualTo(1);   // initialize once, at onStart — not per tick
        assertThat(cmd.executeCount).isEqualTo(3);      // execute each tick while RUNNING
        assertThat(cmd.endCount).isEqualTo(0);
    }

    @Test void naturalCompletionCallsEndFalseOnceAtFinish() {
        FakeCommand cmd = new FakeCommand(2);            // finishes on the 2nd execute
        BehaviorTree tree = treeFor(cmd);

        assertThat(tree.tick()).isEqualTo(Status.RUNNING);   // execute #1, not finished
        assertThat(tree.tick()).isEqualTo(Status.SUCCESS);   // execute #2 → isFinished → end(false)

        assertThat(cmd.initializeCount).isEqualTo(1);
        assertThat(cmd.executeCount).isEqualTo(2);
        assertThat(cmd.endCount).isEqualTo(1);
        assertThat(cmd.lastInterrupted).isFalse();       // interrupted=false on natural completion
    }

    @Test void preemptionCallsEndTrueOnce_andNotEndFalse() {
        FakeCommand cmd = new FakeCommand(1000);         // never finishes on its own
        BehaviorTree tree = treeFor(cmd);

        assertThat(tree.tick()).isEqualTo(Status.RUNNING);
        tree.halt();                                     // preempt → onHalt → end(true)

        assertThat(cmd.endCount).isEqualTo(1);           // exactly one end() call...
        assertThat(cmd.lastInterrupted).isTrue();        // ...with interrupted=true, not a stray end(false)
    }
}
