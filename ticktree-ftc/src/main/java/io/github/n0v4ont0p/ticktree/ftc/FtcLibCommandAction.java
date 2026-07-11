package io.github.n0v4ont0p.ticktree.ftc;

import com.arcrobotics.ftclib.command.Command;

/**
 * Wraps an FTCLib {@link com.arcrobotics.ftclib.command.Command} as a TickTree StatefulAction
 * (PLAN.md §9.2). Imports <b>only</b> FTCLib — never the SolversLib Command type — so a pure-FTCLib
 * team never needs SolversLib on the classpath. See {@link CommandAction} for lifecycle + FAILURE
 * semantics.
 *
 * <p>Note: the command's {@code getRequirements()} (subsystem binding) is intentionally ignored —
 * TickTree is not the CommandScheduler and does not arbitrate subsystem ownership; express mutual
 * exclusion through tree structure (e.g. a Selector) instead.
 */
public final class FtcLibCommandAction extends CommandAction {
    public FtcLibCommandAction(Command command) {
        // require(...) runs first (leftmost arg), so a null command fails cleanly before the
        // remaining method references are evaluated.
        super(require(command, "command")::initialize, command::execute, command::isFinished, command::end);
    }
}
