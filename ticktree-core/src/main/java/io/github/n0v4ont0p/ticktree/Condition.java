package io.github.n0v4ont0p.ticktree;

/**
 * A leaf that tests state and returns only SUCCESS or FAILURE — never RUNNING (PLAN.md §6.1, §6.4).
 *
 * <p>Implement {@link #evaluate}; do not override {@link #tick}. The default {@code tick} enforces
 * the no-RUNNING contract at runtime: a condition that returns RUNNING (or null) throws
 * {@link IllegalStateException} rather than silently corrupting composite arbitration.
 */
public interface Condition extends Node {

    /** Test the condition. MUST return SUCCESS or FAILURE, never RUNNING. */
    Status evaluate(Blackboard bb);

    @Override
    default Status tick(Blackboard bb) {
        Status s = evaluate(bb);
        if (s == null || s == Status.RUNNING) {
            throw new IllegalStateException(
                "Condition '" + name() + "' returned " + s + "; conditions must return SUCCESS or FAILURE");
        }
        return s;
    }
}
