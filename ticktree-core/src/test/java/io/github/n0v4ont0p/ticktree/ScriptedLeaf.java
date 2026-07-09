package io.github.n0v4ont0p.ticktree;

/**
 * Shared test leaf: returns a scripted sequence of statuses (last one repeats), and counts
 * onEnter / tick / halt calls. Extends AbstractNode, so its activation lifecycle is driven
 * automatically — tests never call onEnter themselves.
 */
final class ScriptedLeaf extends AbstractNode {
    private final String name;
    private final Status[] script;
    private int i = 0;
    int onEnterCount = 0, tickCount = 0, haltCount = 0;

    ScriptedLeaf(Status... script) { this("leaf", script); }
    ScriptedLeaf(String name, Status... script) { this.name = name; this.script = script; }

    @Override protected void onEnter(Blackboard bb) { onEnterCount++; i = 0; }
    @Override protected Status doTick(Blackboard bb) {
        tickCount++;
        return script[Math.min(i++, script.length - 1)];   // clamp: last status repeats
    }
    @Override protected void doHalt(Blackboard bb) { haltCount++; }
    @Override public String name() { return name; }
}
