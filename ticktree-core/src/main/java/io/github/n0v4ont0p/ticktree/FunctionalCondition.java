package io.github.n0v4ont0p.ticktree;

import java.util.function.Predicate;

/** A {@link Condition} leaf backed by a captured predicate (PLAN.md §6.4, §6.7). */
final class FunctionalCondition extends Condition {
    private final String name;
    private final Predicate<Blackboard> test;

    FunctionalCondition(String name, Predicate<Blackboard> test) {
        if (name == null) throw new IllegalArgumentException("condition name must not be null");
        if (test == null) throw new IllegalArgumentException("condition test must not be null");
        this.name = name;
        this.test = test;
    }

    @Override protected Status evaluate(Blackboard bb) {
        return test.test(bb) ? Status.SUCCESS : Status.FAILURE;
    }

    @Override public String name() { return name; }
}
