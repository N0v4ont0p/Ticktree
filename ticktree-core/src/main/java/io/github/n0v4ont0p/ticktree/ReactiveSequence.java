package io.github.n0v4ont0p.ticktree;

/**
 * ReactiveSequence ("AND", memoryless) — re-ticks from the first child every tick, so earlier
 * guard children are always re-evaluated; if a guard flips and abandons a running child, that
 * child is halted (PLAN.md §6.2).
 */
public final class ReactiveSequence extends ReactiveComposite {
    public ReactiveSequence(Node... children) {
        super("reactiveSequence", Status.SUCCESS, children);
    }
}
