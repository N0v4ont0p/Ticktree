package io.github.n0v4ont0p.ticktree;

/**
 * A thin naming wrapper for telemetry (PLAN.md §6.3): delegates tick/halt to the child but reports
 * a caller-chosen {@link #name()}, so a reusable strategy fragment shows up under its own label.
 */
public final class Subtree extends Decorator {
    public Subtree(String name, Node child) {
        super(name, child);
    }

    @Override
    protected Status doTick(Blackboard bb) {
        return child.tick(bb);
    }
}
