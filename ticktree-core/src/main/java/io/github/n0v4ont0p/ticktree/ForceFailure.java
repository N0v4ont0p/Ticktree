package io.github.n0v4ont0p.ticktree;

/** Maps the child's terminal status to FAILURE; RUNNING passes through (PLAN.md §6.3). */
public final class ForceFailure extends Decorator {
    public ForceFailure(Node child) {
        super("forceFailure", child);
    }

    @Override
    protected Status doTick(Blackboard bb) {
        Status s = child.tick(bb);
        return s == Status.RUNNING ? Status.RUNNING : Status.FAILURE;
    }
}
