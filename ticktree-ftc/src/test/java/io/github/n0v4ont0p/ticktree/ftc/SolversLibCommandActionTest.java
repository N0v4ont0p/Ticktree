package io.github.n0v4ont0p.ticktree.ftc;

import java.util.Collections;
import java.util.Set;

import com.seattlesolvers.solverslib.command.Command;
import com.seattlesolvers.solverslib.command.Subsystem;

import org.junit.jupiter.api.Test;

import io.github.n0v4ont0p.ticktree.BehaviorTree;
import io.github.n0v4ont0p.ticktree.Blackboard;
import io.github.n0v4ont0p.ticktree.Status;
import io.github.n0v4ont0p.ticktree.TickTree;

import static org.assertj.core.api.Assertions.assertThat;

/** Smoke tests for the SolversLib command shim (PLAN.md §9.2, Phase 7). Mirrors FtcLibCommandActionTest. */
class SolversLibCommandActionTest {

    /** A real SolversLib Command, hand-written: finishes once execute() has run {@code finishAfter} times. */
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
        return TickTree.tree("t").root(TickTree.action("cmd", new SolversLibCommandAction(command))).build(new Blackboard());
    }

    @Test void initializeOnceThenExecutePerTickWhileRunning() {
        FakeCommand cmd = new FakeCommand(5);
        BehaviorTree tree = treeFor(cmd);

        assertThat(tree.tick()).isEqualTo(Status.RUNNING);
        assertThat(tree.tick()).isEqualTo(Status.RUNNING);
        assertThat(tree.tick()).isEqualTo(Status.RUNNING);

        assertThat(cmd.initializeCount).isEqualTo(1);
        assertThat(cmd.executeCount).isEqualTo(3);
        assertThat(cmd.endCount).isEqualTo(0);
    }

    @Test void naturalCompletionCallsEndFalseOnceAtFinish() {
        FakeCommand cmd = new FakeCommand(2);
        BehaviorTree tree = treeFor(cmd);

        assertThat(tree.tick()).isEqualTo(Status.RUNNING);
        assertThat(tree.tick()).isEqualTo(Status.SUCCESS);

        assertThat(cmd.initializeCount).isEqualTo(1);
        assertThat(cmd.executeCount).isEqualTo(2);
        assertThat(cmd.endCount).isEqualTo(1);
        assertThat(cmd.lastInterrupted).isFalse();
    }

    @Test void preemptionCallsEndTrueOnce_andNotEndFalse() {
        FakeCommand cmd = new FakeCommand(1000);
        BehaviorTree tree = treeFor(cmd);

        assertThat(tree.tick()).isEqualTo(Status.RUNNING);
        tree.halt();

        assertThat(cmd.endCount).isEqualTo(1);
        assertThat(cmd.lastInterrupted).isTrue();
    }
}
