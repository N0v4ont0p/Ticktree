package io.github.n0v4ont0p.ticktree;

/**
 * Selector / Fallback ("OR", with memory) — SUCCESS on the first child that succeeds; FAILURE only
 * if all children fail; RUNNING while a child runs, resuming there next tick (PLAN.md §6.2).
 */
public final class Selector extends MemoryComposite {
    public Selector(Node... children) {
        super("selector", Status.FAILURE, children);
    }
}
