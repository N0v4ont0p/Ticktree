package io.github.n0v4ont0p.ticktree;

/**
 * Test leaf whose returned status is a mutable field the test sets directly — models a guard /
 * condition reading changing world state. Unlike {@link ScriptedLeaf}, its value is independent of
 * activation, so it correctly represents a leaf that returns a (possibly changing) TERMINAL status
 * every tick (which re-enters every tick under AbstractNode). Counts onEnter / tick / halt.
 */
final class MutableLeaf extends AbstractNode {
    private final String name;
    Status status;
    int onEnterCount = 0, tickCount = 0, haltCount = 0;

    MutableLeaf(String name, Status initial) { this.name = name; this.status = initial; }

    @Override protected void onEnter(Blackboard bb) { onEnterCount++; }
    @Override protected Status doTick(Blackboard bb) { tickCount++; return status; }
    @Override protected void doHalt(Blackboard bb) { haltCount++; }
    @Override public String name() { return name; }
}
