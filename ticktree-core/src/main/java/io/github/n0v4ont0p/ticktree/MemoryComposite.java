package io.github.n0v4ont0p.ticktree;

/**
 * Shared logic for the WITH-MEMORY composites (Sequence, Selector) — PLAN.md §6.2.
 *
 * <p>Remembers the running-child index and RESUMES there each tick (does not re-check earlier
 * children). Children are walked left-to-right; {@code advanceOn} is the single status that makes
 * the composite move to the next child (SUCCESS for Sequence, FAILURE for Selector). Any other
 * terminal short-circuits the whole composite; RUNNING is returned with the index remembered;
 * running past the last child returns {@code advanceOn}.
 */
abstract class MemoryComposite extends Composite {

    private final Status advanceOn;
    private int current = 0;   // remembered running-child index; reset in onEnter

    MemoryComposite(String name, Status advanceOn, Node[] children) {
        super(name, children);
        this.advanceOn = advanceOn;
    }

    @Override
    protected void onEnter(Blackboard bb) {
        current = 0;
    }

    @Override
    protected final Status doTick(Blackboard bb) {
        while (current < children.length) {
            Status s = children[current].tick(bb);
            if (s == advanceOn) {
                current++;        // this child is done — advance (memory: never re-checked)
                continue;
            }
            return s;             // RUNNING (remembered at current) or the opposite terminal
        }
        return advanceOn;         // every child advanced
    }

    @Override
    protected void doHalt(Blackboard bb) {
        // AbstractNode only calls doHalt() while active==true, which requires the last doTick() to
        // have returned RUNNING — and doTick() only returns RUNNING from `return s` while
        // current < children.length (the while-loop guard). So current is always in bounds here;
        // no defensive check needed (confirmed: Round 15 coverage analysis found the old guard's
        // false branch was unreachable without breaking that invariant).
        children[current].halt(bb);
    }
}
