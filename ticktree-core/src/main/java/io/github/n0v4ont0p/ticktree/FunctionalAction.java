package io.github.n0v4ont0p.ticktree;

import java.util.function.Function;

/** An {@link Action} leaf whose per-tick logic is a captured function (PLAN.md §6.4, §6.7). */
final class FunctionalAction extends Action {
    private final String name;
    private final Function<Blackboard, Status> body;

    FunctionalAction(String name, Function<Blackboard, Status> body) {
        if (name == null) throw new IllegalArgumentException("action name must not be null");
        if (body == null) throw new IllegalArgumentException("action body must not be null");
        this.name = name;
        this.body = body;
    }

    @Override protected Status doTick(Blackboard bb) { return body.apply(bb); }
    @Override public String name() { return name; }
}
