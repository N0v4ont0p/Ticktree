package io.github.n0v4ont0p.ticktree;

/**
 * Base for nodes with multiple children (PLAN.md §6.2). Holds the children in a plain array set
 * once at construction (build-time allocation is fine; only the tick() hot path must be
 * allocation-free — §7.3). Subclasses drive the children as dumb drivers: they call only
 * {@code child.tick(bb)} / {@code child.halt(bb)}, never anything else on a child's lifecycle
 * (Round 5 invariant — activation bookkeeping lives in {@link AbstractNode}).
 */
abstract class Composite extends AbstractNode {

    protected final Node[] children;
    private final String name;

    protected Composite(String name, Node[] children) {
        if (children == null || children.length == 0) {
            throw new IllegalArgumentException(name + " requires at least one child");
        }
        this.name = name;
        this.children = children;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    Node[] children() {
        return children;   // introspection walk (§6.8); read-only by convention
    }
}
