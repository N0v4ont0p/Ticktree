package io.github.n0v4ont0p.ticktree;

/**
 * Sequence ("AND", with memory) — SUCCESS only if all children succeed; FAILURE on the first
 * child that fails; RUNNING while a child runs, resuming there next tick (PLAN.md §6.2).
 */
public final class Sequence extends MemoryComposite {
    public Sequence(Node... children) {
        super("sequence", Status.SUCCESS, children);
    }
}
