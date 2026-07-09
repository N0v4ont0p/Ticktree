package io.github.n0v4ont0p.ticktree;

/**
 * A built behavior tree: a root {@link Node} plus its {@link Blackboard}, ticked repeatedly
 * (PLAN.md §6.6). Acts as the root's "parent" — it owns the activation lifecycle at the top of
 * the tree: it calls {@link Node#onEnter} once when a fresh activation begins, {@link Node#tick}
 * each cycle, and ends the activation when the root returns a terminal status (so the next tick
 * re-enters). {@link #halt} stops a running tree and resets it.
 */
public final class BehaviorTree {

    private final Node root;
    private final Blackboard blackboard;
    private boolean active = false;   // true between onEnter and the terminal tick / halt

    public BehaviorTree(Node root, Blackboard blackboard) {
        if (root == null) throw new IllegalArgumentException("root must not be null");
        if (blackboard == null) throw new IllegalArgumentException("blackboard must not be null");
        this.root = root;
        this.blackboard = blackboard;
    }

    /** Tick the tree once, returning the root's status. */
    public Status tick() {
        if (!active) {
            root.onEnter(blackboard);
            active = true;
        }
        Status s = root.tick(blackboard);
        if (s != Status.RUNNING) {
            active = false;   // terminal — next tick starts a fresh activation
        }
        return s;
    }

    /** Stop a running tree: halt the root and reset so the next tick is a fresh activation. */
    public void halt() {
        if (active) {
            root.halt(blackboard);
            active = false;
        }
    }

    public String name() {
        return root.name();
    }
}
