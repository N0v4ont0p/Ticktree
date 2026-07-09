package io.github.n0v4ont0p.ticktree;

/**
 * The lifecycle of an action that spans multiple ticks (PLAN.md §6.4), modelled on
 * BehaviorTree.CPP's StatefulActionNode and py_trees' behaviour lifecycle.
 *
 * <p>All three methods are required — {@link #onHalt} deliberately has NO default. §6.4's rule:
 * halt must never silently do nothing for an action that owns actuators (leaving motors running
 * after preemption is the #1 FTC correctness risk). An adapter wrapping this as an {@link Action}
 * node arrives in Phase 3.
 */
public interface StatefulAction {

    /** Called once at the start of the activation — start motors / acquire resources. */
    void onStart(Blackboard bb);

    /** Called every tick while running. Returns SUCCESS, FAILURE, or RUNNING. */
    Status onRunning(Blackboard bb);

    /** Called when preempted while RUNNING — STOP motors / release resources. */
    void onHalt(Blackboard bb);
}
