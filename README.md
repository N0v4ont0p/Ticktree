<!-- Badges (JitPack version, CI, docs) land in Phase 9, once a release tag exists. Not faked here. -->

# TickTree

**A behavior-tree decision-making engine for FIRST Tech Challenge (FTC) robotics, in Java.**

TickTree answers the question FTC's existing tooling leaves to ad-hoc student code: *given the
current state of the match, the robot, and the field — which behavior should the robot run right
now, and how does it get preempted the instant that stops being true?* It is a reactive
arbitration layer that sits **above** motion/path libraries (Road Runner, Pedro Pathing) and
command frameworks (FTCLib, SolversLib) — orthogonal to all of them, not a replacement for any.

> **Status: pre-alpha — API unstable.** The engine (core) and FTC bridge are implemented and
> tested off-robot, but 1.0 has not shipped and the API may still change between 0.x releases.
> Not yet published to JitPack (that's the next milestone). Design detail: [PLAN.md](PLAN.md).

## Modules

| Module | Description |
|---|---|
| `ticktree-core` | The pure-Java behavior-tree engine. **Zero** Android/FTC-SDK dependency; fully unit-testable off-robot with JUnit 5. |
| `ticktree-ftc`  | The FTC bridge — neutral functional adapters mapping FTCLib **and** SolversLib `Command`s onto TickTree nodes, plus an `OpModeTreeRunner`. FTC dependencies are `compileOnly`, so neither library is forced on you. |

## Install (30 seconds)

> ⚠️ **Not yet published.** These snippets show the intended shape once the first release is
> tagged on JitPack. Coordinates will be `com.github.N0v4ont0p.ticktree:ticktree-core` /
> `:ticktree-ftc`. Do not use them yet.

Add JitPack, then TickTree, then **make sure your command library is also on the classpath** (see
the warning below):

```groovy
repositories {
    maven { url = 'https://jitpack.io' }
}
```

**SolversLib teams** (recommended — SolversLib is the actively-maintained fork):

```groovy
repositories {
    maven { url = 'https://repo.dairy.foundation/releases' }   // SolversLib
}
dependencies {
    implementation 'com.github.N0v4ont0p.ticktree:ticktree-core:TODO'
    implementation 'com.github.N0v4ont0p.ticktree:ticktree-ftc:TODO'
    implementation 'org.solverslib:core:0.3.4'   // ← YOU must add this yourself (see below)
}
```

**FTCLib teams** (equally supported):

```groovy
dependencies {
    implementation 'com.github.N0v4ont0p.ticktree:ticktree-core:TODO'
    implementation 'com.github.N0v4ont0p.ticktree:ticktree-ftc:TODO'
    implementation 'org.ftclib.ftclib:core:2.1.1'   // ← YOU must add this yourself (see below)
}
```

> ### ⚠️ You must supply FTCLib or SolversLib yourself
> TickTree depends on FTCLib and SolversLib as **`compileOnly`** — on purpose, so it never forces
> one library on a team that uses the other. **`compileOnly` dependencies are NOT transitive**, so
> adding `ticktree-ftc` does **not** pull FTCLib/SolversLib in for you. If you see
> `NoClassDefFoundError: com/arcrobotics/...` or `com/seattlesolvers/...` at runtime, it's because
> the command library line above is missing. Add the one your team already uses. (Most teams
> already have it — this line is usually already in your `build.gradle`.)

## Hello, tree

A tiny TeleOp behavior: auto-score while the driver isn't overriding, otherwise hand control back
to the driver. (`import static io.github.n0v4ont0p.ticktree.TickTree.*;`)

```java
public class MyTeleOp extends OpMode {
    private BehaviorTree tree;

    @Override public void init() {
        Blackboard bb = new Blackboard();
        tree = TickTree.tree("teleop").root(
            reactiveSelector(                                     // re-evaluated every loop; higher branch wins
                guard(() -> !gamepad1.a,                          // while the driver is NOT overriding...
                    sequence(
                        action("alignToGoal", () -> aligned() ? SUCCESS : RUNNING),
                        action("score",       () -> { shooter.fire(); return SUCCESS; })
                    )),
                action("driverControl", () -> { drive.arcade(gamepad1); return RUNNING; })   // fallback
            )
        ).build(bb);
    }

    @Override public void loop() { tree.tick(); }   // tick once per loop
    @Override public void stop() { tree.halt(); }   // stop actuators when the OpMode ends
}
```

For a `LinearOpMode`, use the runner instead of a manual loop — it halts the tree on any exit
(including interruption):

```java
waitForStart();
OpModeTreeRunner.runLinear(tree, this::opModeIsActive);   // ticks until stop; halts on exit
```

## Documentation

Full docs live in [`docs/`](docs/) (mkdocs-material):

- **[Getting started](docs/getting-started.md)** — zero to a ticking tree in ~10 minutes.
- **[Core concepts](docs/core-concepts.md)** — tick/Status, composites vs decorators vs leaves,
  memory vs reactive, the blackboard, halt/preemption.
- **[Node reference](docs/node-reference.md)** — every node type, with semantics and examples.

## Zero-allocation tick

TickTree guarantees **zero heap allocation on the steady-state tick path**: after you build a tree
once, calling `tree.tick()` with no `TreeVisitor` attached allocates nothing — across the full node
catalog (composites, decorators, guards, blackboard reads/writes). This matters on the REV Control
Hub (1 GB RAM, Android 7.1), where per-tick allocation causes GC jitter that shows up as loop-time
spikes. Verified by an allocation harness measuring a full-catalog tree over 200,000 ticks (0 bytes).

It deliberately does **not** cover: building the tree (`build()` / node construction allocates once,
off the hot path) and `TreeVisitor` calls (`activePath()` / `snapshot()` build strings/objects — only
when you actually invoke them). Your own action/condition bodies are your responsibility (e.g. don't
box primitives per tick).

## Building from source

```bash
./gradlew build
```

Requires JDK 17+ (emits Java 8 bytecode). `ticktree-core` needs only a JDK; `ticktree-ftc` is an
Android library module and additionally requires the Android SDK.

## License

[MIT](LICENSE) © 2026 George Hu
