package io.github.n0v4ont0p.ticktree.ftc;

import org.firstinspires.ftc.robotcore.external.Telemetry;

import io.github.n0v4ont0p.ticktree.BehaviorTree;
import io.github.n0v4ont0p.ticktree.TreeVisitor;

/**
 * Writes TickTree introspection to the SDK {@link Telemetry} (PLAN.md §9.3, §6.8). Minimal this
 * round — one method; richer overlays/formatting are Phase 8.
 */
public final class TreeTelemetry {

    private TreeTelemetry() {}

    /**
     * Add the tree's active-path line (e.g. {@code "teleop ▸ autoScore ▸ alignToGoal [RUNNING]"}) to
     * telemetry under {@code caption}. Does NOT call {@code telemetry.update()} — batch it with your
     * other telemetry and update once per loop as usual.
     */
    public static void addActivePath(Telemetry telemetry, String caption, BehaviorTree tree) {
        if (telemetry == null) throw new IllegalArgumentException("telemetry must not be null");
        telemetry.addData(caption, TreeVisitor.activePath(tree));
    }
}
