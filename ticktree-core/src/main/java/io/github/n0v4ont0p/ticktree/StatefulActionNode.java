package io.github.n0v4ont0p.ticktree;

/**
 * Adapts a {@link StatefulAction} (onStart/onRunning/onHalt) into an {@link Action} node
 * (PLAN.md §6.4): onEnter→onStart, doTick→onRunning, doHalt→onHalt. The activation lifecycle from
 * {@link AbstractNode} guarantees onStart fires once per activation and onHalt fires on preemption.
 */
final class StatefulActionNode extends Action {
    private final String name;
    private final StatefulAction body;

    StatefulActionNode(String name, StatefulAction body) {
        if (name == null) throw new IllegalArgumentException("action name must not be null");
        if (body == null) throw new IllegalArgumentException("action body must not be null");
        this.name = name;
        this.body = body;
    }

    @Override protected void onEnter(Blackboard bb) { body.onStart(bb); }
    @Override protected Status doTick(Blackboard bb) { return body.onRunning(bb); }
    @Override protected void doHalt(Blackboard bb) { body.onHalt(bb); }
    @Override public String name() { return name; }
}
