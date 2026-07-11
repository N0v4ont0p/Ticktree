# TickTree

**A behavior-tree decision-making engine for FIRST Tech Challenge (FTC) robotics, in Java.**

TickTree answers the question FTC's existing tooling leaves to ad-hoc student code: *given the
current state of the match, the robot, and the field — which behavior should the robot run right
now, and how does it get preempted the instant that stops being true?* It is a reactive
arbitration layer that sits **above** motion/path libraries (Road Runner, Pedro Pathing) and
command frameworks (FTCLib, SolversLib) — orthogonal to all of them, not a replacement for any.

> **Status: pre-alpha.** The repository is being bootstrapped (Phase 0). No behavior-tree logic
> is implemented yet. The design is specified in detail in [PLAN.md](PLAN.md).

## Modules

| Module | Description |
|---|---|
| `ticktree-core` | The pure-Java behavior-tree engine. **Zero** Android/FTC-SDK dependency; fully unit-testable off-robot with JUnit 5. |
| `ticktree-ftc`  | The FTC bridge — neutral functional adapters mapping FTCLib **and** SolversLib `Command`s onto TickTree nodes. FTC dependencies are `compileOnly`, so neither library is forced on you. |

## Zero-allocation tick

TickTree guarantees **zero heap allocation on the steady-state tick path**: after you build a tree
once, calling `tree.tick()` with no `TreeVisitor` attached allocates nothing — across the full node
catalog (composites, decorators, guards, blackboard reads/writes). This matters on the REV Control
Hub (1 GB RAM, Android 7.1), where per-tick allocation causes GC jitter that shows up as loop-time
spikes. Verified in CI by an allocation harness that measures a full-catalog tree over 200,000 ticks
(measured 0 bytes).

It deliberately does **not** cover: building the tree (`build()` / node construction allocates once,
off the hot path) and `TreeVisitor` calls (`activePath()` / `snapshot()` build strings/objects — only
when you actually invoke them). Your own action/condition bodies are your responsibility (e.g. don't
box primitives per tick).

## Installation

> ⚠️ **Placeholder — not yet published.** These snippets show the intended shape once the first
> release is tagged on JitPack (PLAN.md §12). The JitPack coordinates will be
> `com.github.N0v4ont0p.ticktree:ticktree-core` / `:ticktree-ftc`. Do not use these yet.

```groovy
// settings.gradle / build.gradle (project)
repositories {
    maven { url = 'https://jitpack.io' }
}
```

**If your team uses FTCLib:**
```groovy
dependencies {
    implementation 'com.github.N0v4ont0p.ticktree:ticktree-core:TODO'  // TODO: real tag
    implementation 'com.github.N0v4ont0p.ticktree:ticktree-ftc:TODO'   // TODO: real tag
    // FTCLib is compileOnly in ticktree-ftc and is NOT pulled in transitively — you already
    // have it. (org.ftclib.ftclib:core, mavenCentral)
}
```

**If your team uses SolversLib:**
```groovy
dependencies {
    implementation 'com.github.N0v4ont0p.ticktree:ticktree-core:TODO'  // TODO: real tag
    implementation 'com.github.N0v4ont0p.ticktree:ticktree-ftc:TODO'   // TODO: real tag
    // SolversLib is compileOnly in ticktree-ftc and is NOT pulled in transitively — you already
    // have it. (org.solverslib:core, https://repo.dairy.foundation/releases)
}
```

## Building from source

```bash
./gradlew build
```

Requires a JDK (built and tested on JDK 17; emits Java 8 bytecode). No Android SDK needed.

## License

[MIT](LICENSE) © 2026 George Hu
