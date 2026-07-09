package io.github.n0v4ont0p.ticktree;

/**
 * ReactiveSelector ("OR", memoryless) — the flagship priority-arbitration-with-preemption node
 * (PLAN.md §2.2, §6.2). Re-ticks from the highest-priority child every tick; when a
 * higher-priority child becomes viable, whatever lower-priority child was running is halted and
 * the higher one takes over.
 */
public final class ReactiveSelector extends ReactiveComposite {
    public ReactiveSelector(Node... children) {
        super("reactiveSelector", Status.FAILURE, children);
    }
}
