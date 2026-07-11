package io.github.n0v4ont0p.ticktree.ftc;

import com.seattlesolvers.solverslib.command.Command;

/**
 * Wraps a SolversLib {@link com.seattlesolvers.solverslib.command.Command} as a TickTree
 * StatefulAction (PLAN.md §9.2). Imports <b>only</b> SolversLib — never the FTCLib Command type — so
 * a pure-SolversLib team never needs FTCLib on the classpath. See {@link CommandAction} for
 * lifecycle + FAILURE semantics.
 *
 * <p>Note: the command's {@code getRequirements()} (subsystem binding) is intentionally ignored —
 * TickTree is not the CommandScheduler and does not arbitrate subsystem ownership; express mutual
 * exclusion through tree structure (e.g. a Selector) instead.
 */
public final class SolversLibCommandAction extends CommandAction {
    public SolversLibCommandAction(Command command) {
        super(require(command, "command")::initialize, command::execute, command::isFinished, command::end);
    }
}
