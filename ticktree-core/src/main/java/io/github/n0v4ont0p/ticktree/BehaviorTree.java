package io.github.n0v4ont0p.ticktree;

/**
 * A built behavior tree: a named root {@link Node} bound to a {@link Blackboard} (PLAN.md §6.6, §6.7).
 * It is the seam between OpMode code and the node contract: it binds the Blackboard ONCE at build
 * time, so its public {@link #tick()} / {@link #halt()} are zero-argument (what {@code loop()} /
 * {@code stop()} call), while internally forwarding to {@code root.tick(blackboard)}. It stays a
 * "dumb driver" — the activation lifecycle lives in {@link AbstractNode}.
 */
public final class BehaviorTree {

    private final String name;
    private final Node root;
    private final Blackboard blackboard;

    /** Names the tree after its root (kept for tests/direct construction). */
    public BehaviorTree(Node root, Blackboard blackboard) {
        this(root != null ? root.name() : null, root, blackboard);
    }

    public BehaviorTree(String name, Node root, Blackboard blackboard) {
        if (root == null) throw new IllegalArgumentException("root must not be null");
        if (blackboard == null) throw new IllegalArgumentException("blackboard must not be null");
        this.name = name != null ? name : root.name();
        this.root = root;
        this.blackboard = blackboard;
    }

    /** Tick the tree once, returning the root's status. Zero-argument — the Blackboard is bound. */
    public Status tick() {
        return root.tick(blackboard);
    }

    /** Stop a running tree: halt the root and reset so the next tick is a fresh activation. */
    public void halt() {
        root.halt(blackboard);
    }

    public String name() {
        return name;
    }

    /** The root node, for the introspection walk (§6.8). */
    Node root() {
        return root;
    }
}
