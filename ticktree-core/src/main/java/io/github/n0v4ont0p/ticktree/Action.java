package io.github.n0v4ont0p.ticktree;

/**
 * A leaf that does work (PLAN.md §6.1, §6.4). Unlike {@link Condition}, an Action may return
 * RUNNING across many ticks before completing; it inherits the activation lifecycle from
 * {@link AbstractNode} (so {@code onEnter} fires once per activation, not per tick). Concrete
 * Action kinds (instant, stateful) arrive in Phase 3.
 */
public abstract class Action extends AbstractNode {
}
