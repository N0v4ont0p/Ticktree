package io.github.n0v4ont0p.ticktree;

import org.junit.jupiter.api.Test;

import static io.github.n0v4ont0p.ticktree.Status.RUNNING;
import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static io.github.n0v4ont0p.ticktree.TickTree.action;
import static io.github.n0v4ont0p.ticktree.TickTree.condition;
import static io.github.n0v4ont0p.ticktree.TickTree.guard;
import static io.github.n0v4ont0p.ticktree.TickTree.inverter;
import static io.github.n0v4ont0p.ticktree.TickTree.parallel;
import static io.github.n0v4ont0p.ticktree.TickTree.reactiveSelector;
import static io.github.n0v4ont0p.ticktree.TickTree.reactiveSequence;
import static io.github.n0v4ont0p.ticktree.TickTree.repeat;
import static io.github.n0v4ont0p.ticktree.TickTree.seconds;
import static io.github.n0v4ont0p.ticktree.TickTree.selector;
import static io.github.n0v4ont0p.ticktree.TickTree.sequence;
import static io.github.n0v4ont0p.ticktree.TickTree.timeout;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * §7.3 zero-steady-state-allocation, verified adversarially on a single tree combining the FULL
 * catalog — every composite, several decorators incl. a FakeClock-driven timeout, and blackboard
 * reads+writes on every tick — with NO TreeVisitor attached. Catches allocation that only emerges
 * from interaction between pieces, which the per-phase isolated tests could miss.
 */
class KitchenSinkAllocationTest {

    static final Key<Boolean> FLAG = Key.of("flag", Boolean.class);

    @Test
    void fullCatalogTickIsAllocationFreeInSteadyState() {
        assumeTrue(AllocationHarness.supported());

        FakeClock clock = new FakeClock();
        Blackboard bb = new Blackboard();
        bb.set(FLAG, Boolean.TRUE);   // pre-set so the guard's first read succeeds

        BehaviorTree tree = TickTree.tree("kitchenSink").root(
            reactiveSelector(                                           // ReactiveSelector (root)
                // Branch 1: guard reads blackboard → ticks a Selector that fails → advance.
                guard(b -> b.getRequired(FLAG),                         // Guard + blackboard READ
                    selector(                                           // Selector
                        condition("c1", () -> false),
                        inverter(condition("c2", () -> true))           // Inverter (true → FAILURE)
                    )),
                // Branch 2: the steadily-RUNNING branch.
                reactiveSequence(                                       // ReactiveSequence
                    action("write", b -> { b.set(FLAG, Boolean.TRUE); return SUCCESS; }),  // blackboard WRITE
                    parallel(Parallel.Policy.REQUIRE_ALL, Parallel.Policy.REQUIRE_ONE,      // Parallel
                        timeout(seconds(100), clock, action("t", () -> RUNNING)),           // Timeout + FakeClock
                        sequence(action("s1", () -> SUCCESS), action("s2", () -> RUNNING)), // Sequence (memory resume)
                        repeat(1_000_000, action("r", () -> RUNNING))                       // Repeat
                    )
                )
            )
        ).build(bb);

        // Advance the fake clock a little each tick (never enough to expire the 100 s timeout) so the
        // time path genuinely moves; then tick. Both are allocation-free operations themselves.
        long allocated = AllocationHarness.bytesOver(() -> { clock.advance(1_000); tree.tick(); });

        assertThat(tree.tick()).isEqualTo(RUNNING);   // sanity: the tree really is in the running steady state
        // Measured 0 bytes locally over 200k ticks (JDK 21). Threshold gives CI headroom.
        assertThat(allocated).isLessThan(AllocationHarness.NOISE_FLOOR_BYTES);
    }
}
