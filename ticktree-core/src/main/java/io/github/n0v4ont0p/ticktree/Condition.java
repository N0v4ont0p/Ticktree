package io.github.n0v4ont0p.ticktree;

/**
 * A leaf that tests state and returns only SUCCESS or FAILURE — never RUNNING (PLAN.md §6.1, §6.4).
 *
 * <p>Implement {@link #evaluate}. The no-RUNNING contract is enforced at runtime: a condition that
 * returns RUNNING (or null) throws {@link IllegalStateException} rather than silently corrupting
 * composite arbitration. Activation lifecycle is inherited from {@link AbstractNode}.
 */
public abstract class Condition extends AbstractNode {

    /** Test the condition. MUST return SUCCESS or FAILURE, never RUNNING. */
    protected abstract Status evaluate(Blackboard bb);

    @Override
    protected final Status doTick(Blackboard bb) {
        Status s = evaluate(bb);
        if (s == null || s == Status.RUNNING) {
            throw new IllegalStateException(
                "Condition '" + name() + "' returned " + s + "; conditions must return SUCCESS or FAILURE");
        }
        return s;
    }
}
