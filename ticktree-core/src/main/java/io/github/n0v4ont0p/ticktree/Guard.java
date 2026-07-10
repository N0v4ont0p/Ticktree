package io.github.n0v4ont0p.ticktree;

import java.util.function.Predicate;

/**
 * Ticks the child only while {@code condition} holds. If the condition is false — including a flip
 * from true to false while the child is RUNNING — the child is halted and FAILURE is returned that
 * same tick (PLAN.md §6.3). This is the observer-abort primitive the reactive composites rely on
 * conceptually.
 */
public final class Guard extends Decorator {

    private final Predicate<Blackboard> condition;

    public Guard(Predicate<Blackboard> condition, Node child) {
        super("guard", child);
        if (condition == null) throw new IllegalArgumentException("guard requires a condition");
        this.condition = condition;
    }

    @Override
    protected Status doTick(Blackboard bb) {
        if (!condition.test(bb)) {
            child.halt(bb);        // stop a running child when the guard no longer holds
            return Status.FAILURE;
        }
        return child.tick(bb);
    }
}
