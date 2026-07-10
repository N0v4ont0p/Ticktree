package io.github.n0v4ont0p.ticktree;

/**
 * Runs the child to completion exactly ONCE over the decorator's lifetime, caches that terminal
 * status, and returns it forever after without ticking the child again (PLAN.md §6.3).
 *
 * <p><b>"Once ever", not "once per activation"</b> (PLAN's one-liner is ambiguous — decision, see
 * report): the cached result is intentionally NOT reset in onEnter, so re-activations of this
 * decorator replay the cached status rather than re-running the child. ("Once per activation" would
 * make the decorator a no-op, since a plain child re-runs each activation anyway.) While the child
 * is still completing its single run it returns RUNNING and nothing is cached yet.
 */
public final class RunOnce extends Decorator {

    private Status cached = null;   // terminal result once the child has run; persists across activations

    public RunOnce(Node child) {
        super("runOnce", child);
    }

    @Override
    protected Status doTick(Blackboard bb) {
        if (cached != null) {
            return cached;
        }
        Status s = child.tick(bb);
        if (s != Status.RUNNING) {
            cached = s;
        }
        return s;
    }
}
