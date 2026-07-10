package io.github.n0v4ont0p.ticktree;

import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The fluent, code-first entry point (PLAN.md §6.7). Static factories build a {@link Node} tree by
 * plain nesting (no reflection, no string-based lookup — fully compile-checked); {@link #tree(String)}
 * names it and {@link TreeBuilder#build} binds a {@link Blackboard} into a {@link BehaviorTree}.
 *
 * <pre>{@code
 * import static io.github.n0v4ont0p.ticktree.TickTree.*;
 * BehaviorTree tree = TickTree.tree("teleop").root(
 *     reactiveSelector(
 *         guard(() -> matchTimer.inEndgame(), sequence(action("park", parkAction))),
 *         action("driverControl", driverControlAction)))
 *     .build(blackboard);
 * }</pre>
 *
 * <p><b>TimeSource threading (decision — PLAN.md §6.7):</b> the time-based factories default to the
 * shared {@link SystemTimeSource#INSTANCE} for real usage, and each also has an overload taking an
 * explicit {@link TimeSource}. So a deterministic test drives them with a FakeClock through the same
 * fluent API — e.g. {@code timeout(seconds(5), fakeClock, child)} — and every node returned here is a
 * plain {@link Node}, so a raw {@code new Timeout(dur, fakeClock, child)} can also be dropped in
 * anywhere a child is expected. No post-build tree-walking/clock-rebinding machinery is needed
 * (rejected as unnecessary complexity); the "tests never sleep" invariant is preserved via the
 * explicit-clock overloads.
 */
public final class TickTree {

    private TickTree() {}

    public static TreeBuilder tree(String name) {
        return new TreeBuilder(name);
    }

    // ── Composites ──────────────────────────────────────────────────────────────────────────────
    public static Node sequence(Node... children) { return new Sequence(children); }
    public static Node reactiveSequence(Node... children) { return new ReactiveSequence(children); }
    public static Node selector(Node... children) { return new Selector(children); }
    public static Node reactiveSelector(Node... children) { return new ReactiveSelector(children); }
    public static Node parallel(Parallel.Policy success, Parallel.Policy failure, Node... children) {
        return new Parallel(success, failure, children);
    }
    public static Node parallelAll(Node... children) { return Parallel.all(children); }
    public static Node parallelRace(Node... children) { return Parallel.race(children); }

    // ── Decorators ──────────────────────────────────────────────────────────────────────────────
    public static Node inverter(Node child) { return new Inverter(child); }
    public static Node forceSuccess(Node child) { return new ForceSuccess(child); }
    public static Node forceFailure(Node child) { return new ForceFailure(child); }
    public static Node repeat(int times, Node child) { return new Repeat(times, child); }
    public static Node repeatForever(Node child) { return new RepeatForever(child); }
    public static Node retry(int times, Node child) { return new Retry(times, child); }
    public static Node runOnce(Node child) { return new RunOnce(child); }
    public static Node subtree(String name, Node child) { return new Subtree(name, child); }

    // Time-based: default SystemTimeSource, plus explicit-clock overloads for deterministic tests.
    public static Node timeout(long durationNanos, Node child) { return new Timeout(durationNanos, SystemTimeSource.INSTANCE, child); }
    public static Node timeout(long durationNanos, TimeSource clock, Node child) { return new Timeout(durationNanos, clock, child); }
    public static Node cooldown(long durationNanos, Node child) { return new Cooldown(durationNanos, SystemTimeSource.INSTANCE, child); }
    public static Node cooldown(long durationNanos, TimeSource clock, Node child) { return new Cooldown(durationNanos, clock, child); }
    public static Node delay(long durationNanos, Node child) { return new Delay(durationNanos, SystemTimeSource.INSTANCE, child); }
    public static Node delay(long durationNanos, TimeSource clock, Node child) { return new Delay(durationNanos, clock, child); }
    public static Node rateLimit(double hz, Node child) { return new RateLimit(hz, SystemTimeSource.INSTANCE, child); }
    public static Node rateLimit(double hz, TimeSource clock, Node child) { return new RateLimit(hz, clock, child); }

    // Guards: 0-arg BooleanSupplier ( () -> ... ) or 1-arg Predicate<Blackboard> ( bb -> ... ).
    public static Node guard(BooleanSupplier condition, Node child) { return new Guard(bb -> condition.getAsBoolean(), child); }
    public static Node guard(Predicate<Blackboard> condition, Node child) { return new Guard(condition, child); }

    // ── Leaves ──────────────────────────────────────────────────────────────────────────────────
    public static Action action(String name, Supplier<Status> body) { return new FunctionalAction(name, bb -> body.get()); }
    public static Action action(String name, Function<Blackboard, Status> body) { return new FunctionalAction(name, body); }
    public static Action action(String name, StatefulAction body) { return new StatefulActionNode(name, body); }
    public static Action run(String name, Runnable body) { return new FunctionalAction(name, bb -> { body.run(); return Status.SUCCESS; }); }
    public static Condition condition(String name, BooleanSupplier test) { return new FunctionalCondition(name, bb -> test.getAsBoolean()); }
    public static Condition condition(String name, Predicate<Blackboard> test) { return new FunctionalCondition(name, test); }

    // ── Duration helpers (→ long nanos, per §8.4) ────────────────────────────────────────────────
    public static long seconds(double s) { return (long) (s * 1_000_000_000L); }
    public static long millis(double ms) { return (long) (ms * 1_000_000L); }

    /** Names a tree and binds its root + blackboard (PLAN.md §6.7). Structural validation at build(). */
    public static final class TreeBuilder {
        private final String name;
        private Node root;

        TreeBuilder(String name) {
            if (name == null) throw new IllegalArgumentException("tree name must not be null");
            this.name = name;
        }

        public TreeBuilder root(Node root) {
            this.root = root;
            return this;
        }

        public BehaviorTree build(Blackboard blackboard) {
            if (root == null) {
                throw new IllegalStateException("tree '" + name + "' has no root; call root(...) before build()");
            }
            if (blackboard == null) {
                throw new IllegalArgumentException("blackboard must not be null");
            }
            return new BehaviorTree(name, root, blackboard);
        }
    }
}
