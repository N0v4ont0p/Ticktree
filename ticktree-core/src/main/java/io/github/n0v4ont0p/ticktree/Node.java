package io.github.n0v4ont0p.ticktree;

/**
 * A behavior-tree node (PLAN.md §6.1).
 *
 * <p>Lifecycle contract, enforced by the node's parent (a composite, or {@link BehaviorTree} for
 * the root):
 * <ul>
 *   <li>{@link #onEnter} is called once at the start of each activation — the first tick after the
 *       node is (re)entered. Reset all per-activation state here.</li>
 *   <li>{@link #tick} is called every tick while the node is active; it returns SUCCESS, FAILURE,
 *       or RUNNING.</li>
 *   <li>{@link #halt} is called when the node is preempted while RUNNING. It MUST stop any
 *       actuators / side effects the node owns, and return the node to its pre-activation state.</li>
 * </ul>
 */
public interface Node {

    /** Called once per activation, before the first {@link #tick}. Default: no-op. */
    default void onEnter(Blackboard bb) {}

    /** Execute one tick. Returns SUCCESS, FAILURE, or RUNNING. */
    Status tick(Blackboard bb);

    /** Preempt a RUNNING node: stop its side effects and reset it. Safe no-op if not running. */
    default void halt(Blackboard bb) {}

    /** Stable identity for telemetry/introspection. */
    String name();
}
