package io.github.n0v4ont0p.ticktree;

import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static io.github.n0v4ont0p.ticktree.Status.FAILURE;
import static io.github.n0v4ont0p.ticktree.Status.RUNNING;
import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static org.assertj.core.api.Assertions.assertThat;

/** Phase 2 Part A: Sequence / Selector, memory + reactive (PLAN.md §6.2). */
class CompositeTest {

    /** The four composites, each tagged with the status that "advances" to the next child and the
     *  opposite terminal that short-circuits. Lets one matrix cover all four uniformly. */
    enum Kind {
        SEQUENCE(Sequence::new, SUCCESS, FAILURE),
        REACTIVE_SEQUENCE(ReactiveSequence::new, SUCCESS, FAILURE),
        SELECTOR(Selector::new, FAILURE, SUCCESS),
        REACTIVE_SELECTOR(ReactiveSelector::new, FAILURE, SUCCESS);

        final Function<Node[], Node> factory;
        final Status advanceOn;      // status a child returns to pass to the next
        final Status shortCircuit;   // opposite terminal that ends the composite immediately

        Kind(Function<Node[], Node> factory, Status advanceOn, Status shortCircuit) {
            this.factory = factory; this.advanceOn = advanceOn; this.shortCircuit = shortCircuit;
        }
        Node of(Node... children) { return factory.apply(children); }
    }

    // ── Matrix: uniform propagation across all four composites ──────────────────────────────────

    @ParameterizedTest
    @EnumSource(Kind.class)
    void allChildrenAdvance_returnsAdvanceStatus(Kind kind) {
        ScriptedLeaf a = new ScriptedLeaf("a", kind.advanceOn);
        ScriptedLeaf b = new ScriptedLeaf("b", kind.advanceOn);
        Node c = kind.of(a, b);

        assertThat(c.tick(new Blackboard())).isEqualTo(kind.advanceOn);
        assertThat(a.tickCount).isEqualTo(1);
        assertThat(b.tickCount).isEqualTo(1);   // both children were reached
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void firstChildShortCircuits_returnsAndSkipsRest(Kind kind) {
        ScriptedLeaf a = new ScriptedLeaf("a", kind.shortCircuit);
        ScriptedLeaf b = new ScriptedLeaf("b", kind.advanceOn);
        Node c = kind.of(a, b);

        assertThat(c.tick(new Blackboard())).isEqualTo(kind.shortCircuit);
        assertThat(a.tickCount).isEqualTo(1);
        assertThat(b.tickCount).isEqualTo(0);   // short-circuited before reaching b
    }

    // ── Memory: resume at the running child, onEnter once ───────────────────────────────────────

    @Test
    void memorySequence_resumesRunningChild_withoutReEntering() {
        ScriptedLeaf a = new ScriptedLeaf("a", RUNNING, SUCCESS);
        ScriptedLeaf b = new ScriptedLeaf("b", SUCCESS);
        Sequence seq = new Sequence(a, b);
        Blackboard bb = new Blackboard();

        assertThat(seq.tick(bb)).isEqualTo(RUNNING);   // a running; b untouched
        assertThat(b.tickCount).isEqualTo(0);

        assertThat(seq.tick(bb)).isEqualTo(SUCCESS);   // resume a → SUCCESS, then b → SUCCESS
        assertThat(a.onEnterCount).isEqualTo(1);       // a entered once across both ticks
        assertThat(a.tickCount).isEqualTo(2);
        assertThat(b.tickCount).isEqualTo(1);
    }

    @Test
    void memorySelector_resumesRunningChild_thenFallsThrough() {
        ScriptedLeaf a = new ScriptedLeaf("a", RUNNING, FAILURE);
        ScriptedLeaf b = new ScriptedLeaf("b", SUCCESS);
        Selector sel = new Selector(a, b);
        Blackboard bb = new Blackboard();

        assertThat(sel.tick(bb)).isEqualTo(RUNNING);   // a running
        assertThat(sel.tick(bb)).isEqualTo(SUCCESS);   // resume a → FAILURE → fall to b → SUCCESS
        assertThat(a.onEnterCount).isEqualTo(1);
        assertThat(b.tickCount).isEqualTo(1);
    }

    // ── Reactive: re-evaluate earlier children, preempt on guard flip ───────────────────────────

    @Test
    void reactiveSequence_reEvaluatesGuardEachTick_andHaltsAbandonedChildOnce() {
        // guard is a condition-like leaf (terminal every tick); action runs throughout.
        MutableLeaf guard = new MutableLeaf("guard", SUCCESS);
        ScriptedLeaf action = new ScriptedLeaf("action", RUNNING);
        ReactiveSequence seq = new ReactiveSequence(guard, action);
        Blackboard bb = new Blackboard();

        assertThat(seq.tick(bb)).isEqualTo(RUNNING);   // guard S, action RUNNING
        assertThat(seq.tick(bb)).isEqualTo(RUNNING);   // guard re-ticked (S), action RUNNING
        assertThat(guard.tickCount).isEqualTo(2);      // proof: guard re-evaluated every tick

        guard.status = FAILURE;                        // the guard flips
        assertThat(seq.tick(bb)).isEqualTo(FAILURE);   // → FAILURE, action abandoned
        assertThat(action.haltCount).isEqualTo(1);     // abandoned running child halted exactly once
        assertThat(guard.tickCount).isEqualTo(3);

        seq.tick(bb);                                  // (guard still FAILURE) — no double halt
        assertThat(action.haltCount).isEqualTo(1);
    }

    @Test
    void reactiveSelector_higherPriorityChildPreemptsRunningLowerPriorityChild() {
        // high-priority child not viable (FAILURE) until it flips to RUNNING; low runs until then.
        MutableLeaf high = new MutableLeaf("high", FAILURE);
        ScriptedLeaf low = new ScriptedLeaf("low", RUNNING);
        ReactiveSelector sel = new ReactiveSelector(high, low);
        Blackboard bb = new Blackboard();

        assertThat(sel.tick(bb)).isEqualTo(RUNNING);   // high F → low RUNNING
        assertThat(sel.tick(bb)).isEqualTo(RUNNING);   // high F → low RUNNING
        assertThat(low.haltCount).isEqualTo(0);

        high.status = RUNNING;                         // high becomes viable
        assertThat(sel.tick(bb)).isEqualTo(RUNNING);   // high RUNNING → preempts low
        assertThat(high.tickCount).isEqualTo(3);
        assertThat(low.haltCount).isEqualTo(1);        // preempted lower-priority child halted once
    }

    @Test
    void externalHalt_haltsTheRunningChild() {
        ScriptedLeaf a = new ScriptedLeaf("a", RUNNING);
        Sequence seq = new Sequence(a);
        Blackboard bb = new Blackboard();

        assertThat(seq.tick(bb)).isEqualTo(RUNNING);
        seq.halt(bb);
        assertThat(a.haltCount).isEqualTo(1);
    }

    @Test
    void emptyCompositeIsRejected() {
        org.assertj.core.api.Assertions.assertThatThrownBy(Sequence::new)
            .isInstanceOf(IllegalArgumentException.class);
    }

    /** Distinct from the guard-flip-triggered internal halt above: an EXTERNAL .halt(bb) call while
     *  a reactive composite is still mid-activation (e.g. the whole tree being halted at OpMode
     *  stop) — exercises ReactiveComposite's own doHalt(), not the halt inside doTick(). */
    @Test
    void reactiveSequence_externalHalt_haltsTheRunningChild() {
        ScriptedLeaf a = new ScriptedLeaf("a", RUNNING);
        ReactiveSequence seq = new ReactiveSequence(a);
        Blackboard bb = new Blackboard();

        assertThat(seq.tick(bb)).isEqualTo(RUNNING);
        seq.halt(bb);
        assertThat(a.haltCount).isEqualTo(1);
    }

    @Test
    void reactiveSelector_externalHalt_haltsTheRunningChild() {
        ScriptedLeaf a = new ScriptedLeaf("a", RUNNING);
        ReactiveSelector sel = new ReactiveSelector(a);
        Blackboard bb = new Blackboard();

        assertThat(sel.tick(bb)).isEqualTo(RUNNING);
        sel.halt(bb);
        assertThat(a.haltCount).isEqualTo(1);
    }
}
