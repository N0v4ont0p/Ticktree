package io.github.n0v4ont0p.ticktree;

/**
 * Base for nodes that wrap exactly one child (PLAN.md §6.3). Like composites, decorators are dumb
 * drivers: they call only {@code child.tick(bb)} / {@code child.halt(bb)}. Their own per-activation
 * bookkeeping (elapsed time, counters, cached results) lives in fields reset in their {@code onEnter}
 * hook, which is not a lifecycle violation (same as Parallel's childResult array — Round 6).
 *
 * <p>The default {@link #doHalt} delegates to the child, which is every decorator's external-halt
 * behaviour (safe no-op when the child is idle). Decorators that must halt the child mid-tick
 * (timeout on expiry, guard on flip) do so explicitly inside their {@code doTick}.
 */
abstract class Decorator extends AbstractNode {

    protected final Node child;
    private final String name;
    private final Node[] childArray;   // {child}, built once for the introspection walk (§6.8)

    protected Decorator(String name, Node child) {
        if (child == null) {
            throw new IllegalArgumentException(name + " requires a child");
        }
        this.name = name;
        this.child = child;
        this.childArray = new Node[]{child};
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    Node[] children() {
        return childArray;
    }

    @Override
    protected void doHalt(Blackboard bb) {
        child.halt(bb);
    }
}
