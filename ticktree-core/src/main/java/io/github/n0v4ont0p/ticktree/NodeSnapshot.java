package io.github.n0v4ont0p.ticktree;

import java.util.Collections;
import java.util.List;

/**
 * An immutable, structured snapshot of one node (and, recursively, its subtree) — the data a
 * Dashboard-style overlay or visualizer would render (PLAN.md §6.8). Produced by {@link TreeVisitor};
 * TickTree does not build the Dashboard integration itself, just this data.
 */
public final class NodeSnapshot {

    public final String name;
    public final String type;          // node kind, e.g. "ReactiveSelector", "Timeout", "FunctionalAction"
    public final Status lastStatus;    // most recent status, or null if never ticked
    public final boolean active;       // is this node mid-activation right now?
    public final List<NodeSnapshot> children;

    NodeSnapshot(String name, String type, Status lastStatus, boolean active, List<NodeSnapshot> children) {
        this.name = name;
        this.type = type;
        this.lastStatus = lastStatus;
        this.active = active;
        this.children = Collections.unmodifiableList(children);
    }

    @Override
    public String toString() {
        return type + "(" + name + ")=" + lastStatus + (active ? " *" : "");
    }
}
