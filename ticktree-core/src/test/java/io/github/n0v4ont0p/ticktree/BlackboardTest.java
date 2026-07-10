package io.github.n0v4ont0p.ticktree;

import java.lang.management.ManagementFactory;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Phase 4: typed Blackboard + Key (PLAN.md §6.5). */
class BlackboardTest {

    private final Blackboard bb = new Blackboard();

    // NEGATIVE COMPILE EXAMPLE (JUnit can't assert non-compilation — documented instead).
    // The following would NOT compile, which is the whole point of Key<T>:
    //
    //     Key<Integer> intKey = Key.of("n", Integer.class);
    //     String s = bb.get(intKey);        // error: get(Key<Integer>) returns Integer, not String
    //     bb.set(intKey, "not an integer"); // error: set(Key<Integer>, Integer) rejects a String
    //
    // Wrong-type access is a compile error in normal (generic) usage; the runtime check below only
    // exists to catch raw-type/reflection misuse that bypasses the compiler.

    @Test void setThenGetRoundTripsPerType() {
        Key<Integer> n = Key.of("n", Integer.class);
        Key<String> s = Key.of("s", String.class);
        bb.set(n, 42);
        bb.set(s, "hello");
        Integer gotN = bb.get(n);   // typed: no cast at call site
        String gotS = bb.get(s);
        assertThat(gotN).isEqualTo(42);
        assertThat(gotS).isEqualTo("hello");
    }

    @Test void hasIsCorrectBeforeAndAfterSet() {
        Key<Integer> n = Key.of("n", Integer.class);
        assertThat(bb.has(n)).isFalse();
        bb.set(n, 1);
        assertThat(bb.has(n)).isTrue();
    }

    @Test void getReturnsNullWhenUnset() {
        assertThat(bb.get(Key.of("missing", String.class))).isNull();
    }

    @Test void getOrDefaultReturnsDefaultOnlyWhenUnset() {
        Key<Integer> n = Key.of("n", Integer.class);
        assertThat(bb.getOrDefault(n, 99)).isEqualTo(99);   // unset → default
        bb.set(n, 7);
        assertThat(bb.getOrDefault(n, 99)).isEqualTo(7);    // set → actual
    }

    @Test void distinctKeysDoNotInterfere() {
        Key<Integer> a = Key.of("a", Integer.class);
        Key<Integer> b = Key.of("b", Integer.class);
        bb.set(a, 1);
        bb.set(b, 2);
        assertThat(bb.get(a)).isEqualTo(1);
        assertThat(bb.get(b)).isEqualTo(2);
    }

    @Test void sameNameDifferentTypeKeysDoNotCollide() {
        Key<Integer> asInt = Key.of("target", Integer.class);
        Key<String> asStr = Key.of("target", String.class);   // same name, different type
        bb.set(asInt, 5);
        bb.set(asStr, "five");
        assertThat(bb.get(asInt)).isEqualTo(5);
        assertThat(bb.get(asStr)).isEqualTo("five");   // no collision despite the shared name
    }

    @Test void keysAreIdentityBased_distinctInstancesAreDistinctSlots() {
        Key<Integer> a = Key.of("x", Integer.class);
        Key<Integer> b = Key.of("x", Integer.class);   // same name+type, but a different instance
        bb.set(a, 1);
        assertThat(bb.has(b)).isFalse();               // b is its own slot
        assertThat(bb.get(b)).isNull();
    }

    @Test void getRequiredReturnsValueWhenSet() {
        Key<Integer> n = Key.of("count", Integer.class);
        bb.set(n, 3);
        assertThat(bb.getRequired(n)).isEqualTo(3);
    }

    @Test void getRequiredThrowsNamingKeyWhenUnset() {
        Key<Integer> n = Key.of("count", Integer.class);
        assertThatThrownBy(() -> bb.getRequired(n))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("count");   // message names the key
    }

    @Test void setRejectsNullValue() {
        assertThatThrownBy(() -> bb.set(Key.of("n", String.class), null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void setRejectsWrongTypedValueViaRawUsage() {
        // Bypass generics with a raw Key (as reflection / raw-type misuse would). The defense-in-depth
        // check turns this into a clear IllegalArgumentException instead of a later ClassCastException.
        assertThatThrownBy(() -> {
            @SuppressWarnings({"rawtypes", "unchecked"})
            Key raw = Key.of("n", Integer.class);
            bb.set(raw, "not an integer");
        }).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void repeatedSetOnExistingKeyIsAllocationFree() {
        com.sun.management.ThreadMXBean tmx =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        assumeTrue(tmx.isThreadAllocatedMemorySupported());
        tmx.setThreadAllocatedMemoryEnabled(true);
        long tid = Thread.currentThread().getId();

        Key<String> k = Key.of("k", String.class);
        String v = "value";                 // pre-allocated; setting it repeatedly does no boxing
        bb.set(k, v);                        // first insert (allowed to allocate)

        final int iters = 200_000;
        for (int i = 0; i < iters; i++) bb.set(k, v);   // warm up the JIT

        long before = tmx.getThreadAllocatedBytes(tid);
        for (int i = 0; i < iters; i++) bb.set(k, v);
        long allocated = tmx.getThreadAllocatedBytes(tid) - before;

        // The existing-key path is HashMap.put(replace) + type check — no allocation. If it allocated
        // even a few bytes per call, 200k iterations would show megabytes; 10 KB cleanly separates
        // "zero-alloc + measurement noise" from any real per-call allocation.
        assertThat(allocated).isLessThan(10_000L);
    }
}
