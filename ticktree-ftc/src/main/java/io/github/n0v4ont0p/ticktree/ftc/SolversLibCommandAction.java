package io.github.n0v4ont0p.ticktree.ftc;

import com.seattlesolvers.solverslib.command.Command;

/**
 * Wraps a SolversLib {@link com.seattlesolvers.solverslib.command.Command} as a TickTree
 * StatefulAction (PLAN.md §9.2). Imports <b>only</b> SolversLib — never the FTCLib Command type — so
 * a pure-SolversLib team never needs FTCLib on the classpath. See {@link CommandAction} for
 * lifecycle + FAILURE semantics.
 *
 * <p><b>⚠ No subsystem mutual-exclusion:</b> this adapter ignores {@code getRequirements()} and does
 * no resource arbitration — if the same hardware is also driven via {@code CommandScheduler} or via
 * a second TickTree leaf, both paths run at once. Drive a subsystem entirely through TickTree OR
 * entirely through the scheduler, not both. See {@link CommandAction} for the full note.
 */
public final class SolversLibCommandAction extends CommandAction {
    public SolversLibCommandAction(Command command) {
        super(require(command, "command")::initialize, command::execute, command::isFinished, command::end);
    }
}
