package io.github.n0v4ont0p.ticktree.ftc;

import com.arcrobotics.ftclib.command.Command;

/**
 * Wraps an FTCLib {@link com.arcrobotics.ftclib.command.Command} as a TickTree StatefulAction
 * (PLAN.md §9.2). Imports <b>only</b> FTCLib — never the SolversLib Command type — so a pure-FTCLib
 * team never needs SolversLib on the classpath. See {@link CommandAction} for lifecycle + FAILURE
 * semantics.
 *
 * <p><b>⚠ No subsystem mutual-exclusion:</b> this adapter ignores {@code getRequirements()} and does
 * no resource arbitration — if the same hardware is also driven via {@code CommandScheduler} or via
 * a second TickTree leaf, both paths run at once. Drive a subsystem entirely through TickTree OR
 * entirely through the scheduler, not both. See {@link CommandAction} for the full note.
 */
public final class FtcLibCommandAction extends CommandAction {
    public FtcLibCommandAction(Command command) {
        // require(...) runs first (leftmost arg), so a null command fails cleanly before the
        // remaining method references are evaluated.
        super(require(command, "command")::initialize, command::execute, command::isFinished, command::end);
    }
}
