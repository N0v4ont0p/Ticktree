package io.github.n0v4ont0p.ticktree;

/**
 * A behavior-tree node — the driver-facing contract (PLAN.md §6.1).
 *
 * <p>A driver (a composite for its children, or {@link BehaviorTree} for the root) only ever calls
 * {@link #tick} and {@link #halt}; it does <em>not</em> manage activation bookkeeping. Nodes
 * normally extend {@link AbstractNode}, whose {@code tick} invokes the {@code onEnter} hook exactly
 * once per activation automatically and whose {@code halt} resets it — so drivers stay "dumb".
 * (This mirrors BehaviorTree.CPP, where {@code tick()} self-manages {@code onStart} — PLAN.md §3.2.)
 */
public interface Node {

    /**
     * Execute one tick. Returns SUCCESS, FAILURE, or RUNNING. For {@link AbstractNode}s this also
     * drives the activation lifecycle (first tick of an activation runs {@code onEnter}).
     */
    Status tick(Blackboard bb);

    /** Preempt a RUNNING node: stop its side effects and reset it. Safe no-op if not running. */
    void halt(Blackboard bb);

    /** Stable identity for telemetry/introspection. */
    String name();
}
