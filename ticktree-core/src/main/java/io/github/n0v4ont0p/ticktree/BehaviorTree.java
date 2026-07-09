package io.github.n0v4ont0p.ticktree;

/**
 * A built behavior tree: a root {@link Node} plus its {@link Blackboard}, ticked repeatedly
 * (PLAN.md §6.6). It is a "dumb driver" — it just forwards {@link #tick}/{@link #halt} to the root.
 * The activation lifecycle (onEnter once per activation, terminal status ending it, halt resetting)
 * lives in {@link AbstractNode}, which every real node extends.
 */
public final class BehaviorTree {

    private final Node root;
    private final Blackboard blackboard;

    public BehaviorTree(Node root, Blackboard blackboard) {
        if (root == null) throw new IllegalArgumentException("root must not be null");
        if (blackboard == null) throw new IllegalArgumentException("blackboard must not be null");
        this.root = root;
        this.blackboard = blackboard;
    }

    /** Tick the tree once, returning the root's status. */
    public Status tick() {
        return root.tick(blackboard);
    }

    /** Stop a running tree: halt the root and reset so the next tick is a fresh activation. */
    public void halt() {
        root.halt(blackboard);
    }

    public String name() {
        return root.name();
    }
}
