package io.github.n0v4ont0p.ticktree;

/**
 * A leaf that does work (PLAN.md §6.1, §6.4). Unlike {@link Condition}, an Action may return
 * RUNNING across many ticks before completing. Marker subtype of {@link Node}; concrete Action
 * kinds (instant, stateful) arrive in Phase 3.
 */
public interface Action extends Node {
}
