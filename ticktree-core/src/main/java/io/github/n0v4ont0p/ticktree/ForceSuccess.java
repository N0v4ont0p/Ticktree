package io.github.n0v4ont0p.ticktree;

/** Maps the child's terminal status to SUCCESS; RUNNING passes through (PLAN.md §6.3). */
public final class ForceSuccess extends Decorator {
    public ForceSuccess(Node child) {
        super("forceSuccess", child);
    }

    @Override
    protected Status doTick(Blackboard bb) {
        Status s = child.tick(bb);
        return s == Status.RUNNING ? Status.RUNNING : Status.SUCCESS;
    }
}
