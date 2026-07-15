# TickTree — Project Plan (Round 1: Research & Planning)

> **Status:** Draft for George's review. This is a planning document only — no library
> code, no Gradle scaffold, no source files exist yet. Round 2 will scaffold based on the
> decisions signed off here.
>
> **Working name:** "TickTree" — a behavior-tree decision-making engine for FIRST Tech
> Challenge (FTC) robotics, in Java.
>
> **Author of this draft:** Claude Code (Opus 4.8), 2026-07-08.
>
> **Research method note:** Six research workstreams were dispatched as parallel subagents;
> they were interrupted by a session/rate limit mid-run. The current-state external facts in
> this document were therefore re-verified directly via web search by the orchestrator and are
> cited inline. Claims I could **not** verify live are explicitly tagged
> **`[UNVERIFIED — needs manual confirmation]`** with a note on what to check. Nothing in this
> document should be treated as researched fact unless it carries a citation or is a matter of
> software-design reasoning rather than external state.

---

## ✅ TOP-OF-DOCUMENT DECISIONS (resolved — read first)

All of the Round 1 open decisions have been resolved by George (2026-07-08). They are recorded
here because they gate everything downstream; §19 carries the full detail.

1. **NAME — RESOLVED: "TickTree"** (decided by George, 2026-07-08). The name directly describes
   what the library is — a **tree** that is **ticked** — and it is distinctive and searchable
   (unlike the Round 1 working name "Branching," which collided in every search index with *git
   branching*). The GitHub repo `github.com/N0v4ont0p/ticktree` is available; there is no direct
   namespace collision with an existing Java behavior-tree library. All repo, package, and
   artifact identifiers in this plan now use `ticktree` / `TickTree` / `io.github.n0v4ont0p.ticktree`
   / `com.github.N0v4ont0p.ticktree`. See §5.

2. **FTCLib vs SolversLib docs framing — ✅ RESOLVED (Round 12): docs lead with SolversLib**, FTCLib
   shown as an equal alternative immediately after. Both stay equally supported in code (one neutral
   adapter, a distinct shim per library); SolversLib goes first because it is the actively-maintained
   fork while FTCLib core hasn't published since ~2022. See §19 for the full reasoning.

3. **License — CONFIRMED: MIT.** The community-expected, contributor-friendly choice for an FTC
   library. Copyright holder "George Hu", year 2026. See §12.

4. **Also CONFIRMED** (previously open, now closed — see §19): package namespace
   `io.github.n0v4ont0p.ticktree`; JitPack at launch with Maven Central as a post-1.0 upgrade
   path; v1 scope guardrails (no XML tree format, no GUI editor, no blackboard port-remapping in
   v1); coverage bar ≥90% line / ≥85% branch on the core module (bridge exempt); and the release
   timeline (preseason 0.x soft-launch → v1.0 at the September 12, 2026 kickoff).

---

## Table of Contents

1. Executive Summary
2. Problem Statement & Motivation
3. Prior Art & Literature Review
4. Competitive Landscape Within FTC
5. Naming & Branding Decision
6. Core Architecture & Design Philosophy
7. FTC-Specific Engineering Constraints
8. Module & Package Architecture
9. FTCLib / SolversLib Bridge Design
10. Testing Strategy & Quality Bar
11. Versioning & Release Strategy
12. Distribution & Packaging Plan
13. Documentation Plan
14. Go-To-Market / Adoption Plan
15. Risk Register
16. Alternatives Considered & Rejected
17. Glossary of Terms
18. Phase-by-Phase Execution Roadmap
19. Open Questions Requiring George's Sign-off
20. Sources & References

---

## 1. Executive Summary

**TickTree** is a small, pure-Java behavior-tree (BT) library that gives an FTC team a
principled way to express robot *decision logic* — "given the current state of the match,
the robot, and the field, what should the robot do next, and how do interruptions preempt
what it is currently doing?" — as a composable, testable tree rather than as a sprawling
`if/else` block or a hand-rolled enum state machine inside `loop()`.

It is deliberately **orthogonal** to the libraries FTC teams already use. Road Runner and
Pedro Pathing answer *"how do I physically drive this trajectory?"* FTCLib's and SolversLib's
command schedulers answer *"how do I bind a unit of robot behavior to a subsystem and run it?"*
TickTree answers a different question that sits *above* all of them: *"which behavior, out of
many, is appropriate right now, and what happens the instant that stops being true?"* This is
the reactive-arbitration layer that FTC tooling currently leaves to ad-hoc student code.

The design commitments:

- **Core module (`ticktree-core`): zero Android/FTC-SDK dependency, pure Java 8, fully
  testable off-robot under JUnit 5.** The tree, the tick engine, composites, decorators,
  leaves, the blackboard, the fluent builder, and the introspection interfaces all live here
  and can be exercised on a laptop with no robot present.
- **Bridge module (`ticktree-ftc`): a neutral functional adapter** that lets leaves be
  written against plain Java functional interfaces (`BooleanSupplier`, a tick function),
  with *optional* thin shims that map FTCLib **and** SolversLib `Command`s onto BT nodes.
  Both FTCLib and SolversLib are `compileOnly`, so **neither is a hard runtime dependency** —
  a team pulls in only what it already uses.
- **Correctness-first tick semantics.** The hard part of a BT on a real robot is not the happy
  path; it is **halt/interrupt propagation** — when a higher-priority branch preempts a
  running action, the running action's actuators *must* be stopped deterministically. Most of
  TickTree's design budget goes here (§6.6, §7).
- **Allocation discipline for the Control Hub.** The REV Control Hub is a quad-core ARM
  Cortex-A53 with **1 GB of RAM** running **Android 7.1**
  ([REV docs](https://docs.revrobotics.com/duo-control/control-system-overview/control-hub-basics)).
  A tree that allocates on every tick will produce GC jitter that shows up as loop-time
  spikes. TickTree builds the tree **once** and ticks it with **zero steady-state heap
  allocation** in the hot path (§7).
- **Distribution via JitPack** as `com.github.N0v4ont0p.ticktree:ticktree-core` and
  `:ticktree-ftc`, with a documented upgrade path to the Maven Central / Sonatype Central
  Portal (`io.github.n0v4ont0p`) if adoption warrants it (§12).

The strategic goal is not merely "publish a library" but "become a small standard the way
Pedro Pathing did." §14 turns that into a specific, dated plan anchored to the 2026-2027 FTC
season kickoff on **September 12, 2026**.

---

## 2. Problem Statement & Motivation

### 2.1 The actual gap in FTC tooling

FTC's software ecosystem is mature in two layers and empty in a third:

- **Layer 1 — motion / path following:** *very* well served. Road Runner (trajectory
  generation and following, `acmerobotics/road-runner`) and Pedro Pathing (reactive
  vector-based path follower, `Pedro-Pathing/PedroPathing`) are both strong and widely used.
- **Layer 2 — subsystem binding / scheduling:** well served. FTCLib and SolversLib provide a
  command-based framework (subsystems, commands, a scheduler) ported from WPILib/FRC.
- **Layer 3 — decision / arbitration:** **essentially unserved by any library.** Teams write
  their match logic as one of:
  1. a giant `if/else` (or `switch`) ladder inside `loop()`;
  2. a hand-rolled `enum`-based finite state machine (FSM);
  3. a chain of FTCLib `SequentialCommandGroup` / `ParallelCommandGroup` for autonomous —
     which is a *command sequence*, not a *reactive decision structure*.

Each of these breaks down as robot behavior gets more conditional and more reactive:

- The **`if/else` ladder** has no notion of priority, preemption, or "currently running";
  every branch re-runs from scratch every loop, so any behavior that takes multiple loops
  (drive to a point, spin up a shooter) has to be manually reps(re-entrancy) managed with
  flags. Interrupt handling is copy-pasted and buggy.
- The **hand-rolled FSM** is the standard step up, and it works, but it suffers the classic
  problem the BT literature was invented to solve: **transitions scale quadratically**. Every
  new state can, in principle, need a transition to/from every other state; adding a "if the
  intake jams, back off and retry, but only if we still have time" behavior touches many
  states. FSMs are also poor at *hierarchical preemption* ("abandon whatever sub-behavior is
  running and go score if the endgame buzzer is near").
- The **command-group approach** is fundamentally a *scripted sequence*, not a *reactive
  policy*. It answers "do A then B then C," not "continuously choose among A, B, C based on
  changing conditions, and preempt cleanly."

Behavior trees are the well-established answer to exactly this class of problem — reactive
arbitration among many behaviors with clean, composable preemption — and there is **no
FTC-native, off-robot-testable BT library** filling Layer 3. That is the gap.

### 2.2 Why this matters specifically in FTC

- **TeleOp is increasingly semi-autonomous.** Modern FTC TeleOp mixes driver control with
  automated routines (auto-align, auto-score, auto-intake) that must yield instantly to driver
  override. That is precisely reactive arbitration with preemption — a BT's home turf.
- **Autonomous is increasingly conditional.** Randomization / "audience" elements and
  sensor-driven branching (did we detect the element? is the path blocked?) push autonomous
  from "run this script" toward "decide as you go."
- **Students are the maintainers.** FTC code is written and maintained by high-schoolers, often
  re-learned each season as members graduate. A structure that *reads like the strategy*
  ("Selector: try to score; else, defend; else, park") is a large readability and onboarding
  win over a 400-line `loop()`.

### 2.3 Why a *library*, not a snippet

BTs are easy to implement badly and subtly hard to implement correctly (halt propagation,
memory vs. reactive semantics, allocation discipline, blackboard type safety — see §3.5).
Every team re-implementing them re-hits the same bugs. A single, tested, documented library
with correct semantics is exactly the kind of thing the FTC ecosystem has repeatedly adopted
(Road Runner, Pedro, FTCLib) once someone did the work properly and documented it well.

---

## 3. Prior Art & Literature Review

### 3.1 Academic grounding — Colledanchise & Ögren

The canonical reference is Michele Colledanchise and Petter Ögren, **"Behavior Trees in
Robotics and AI: An Introduction,"** available on arXiv as **arXiv:1709.00084** (the living
version is v6, 25 Oct 2022; also published as a CRC Press book, 2018)
([arXiv PDF](https://arxiv.org/pdf/1709.00084)). Key formal points this design rests on:

- **A BT is a directed rooted tree** ticked from the root at some frequency. A **tick** is an
  enabling signal that propagates down the tree; a node executes only while ticked.
- **Return statuses.** A ticked node returns one of **Success**, **Failure**, or **Running**.
  A node not currently ticked is conceptually **Idle/Invalid** — this is the "fourth value"
  the brief refers to; it is a *lifecycle state*, not something a tick returns. TickTree
  models exactly these (§6.1): a `Status` enum of `SUCCESS/FAILURE/RUNNING` returned from
  `tick()`, plus an internal notion of "not currently active" surfaced through `halt()`/reset.
- **BTs generalize earlier switching structures.** The book shows BTs subsume and generalize
  the **Subsumption architecture**, **Decision Trees**, and crucially **Finite State
  Machines / Hierarchical FSMs** — a BT can express any FSM, but adds *modularity* the FSM
  lacks. This is the formal backing for the §2.1 "FSMs scale badly" argument.
- **Modularity & composability guarantees.** The paper's central theoretical contribution is
  that BT subtrees are **modular**: a subtree's external behavior is fully described by its
  return status, so subtrees compose without the internal-coupling explosion of FSM
  transitions. It further analyzes how **safety and robustness properties are preserved under
  composition**. This is *the* reason to prefer a BT for growing, student-maintained code.
- **Reactivity.** Because the tree is re-ticked from the root, condition changes are
  re-evaluated continuously and higher-priority branches can preempt lower-priority ones
  *without explicit transitions*. Reactivity is the property FTC most needs (§2.2) and is the
  main axis on which BTs beat FSMs.

### 3.2 BehaviorTree.CPP — the robotics reference implementation

**BehaviorTree.CPP** (`BehaviorTree/BehaviorTree.CPP`, [behaviortree.dev](https://behaviortree.dev/))
is the dominant robotics BT library, used across ROS 2 and as the backbone of **Nav2**'s
navigation behavior. What to learn from it, and what to deliberately *not* copy:

**Node taxonomy (adopt this shape):**
- `ControlNode` — composites: **Sequence**, **Fallback** (a.k.a. Selector), **Parallel**,
  plus reactive and "with-memory" variants (`ReactiveSequence`, `SequenceWithMemory`, etc.).
- `DecoratorNode` — single-child modifiers: `Inverter`, `RetryUntilSuccessful`, `Repeat`,
  `Timeout`, `ForceSuccess`, `ForceFailure`, etc.
- `ConditionNode` — leaf that returns Success/Failure only (never Running).
- `ActionNode` — leaf that does work; may be synchronous or **asynchronous/stateful**
  (`StatefulActionNode` with `onStart`/`onRunning`/`onHalted`; historically the
  coroutine-based `CoroActionNode`). **The async action lifecycle is the most important thing
  to steal** — it is the correct model for "an action that spans many ticks and must be
  halted cleanly." TickTree's leaf model (§6.4) is directly informed by
  `StatefulActionNode`'s `onStart/onRunning/onHalted` triad.

**Blackboard + ports (adopt a simplified version):** BehaviorTree.CPP couples the blackboard
to a **typed port** system — each node declares input/output ports, values are stored in a
typed blackboard, and ports can be **remapped** at the tree level (so a subtree's port
`{target}` binds to a caller-chosen blackboard key). This is powerful and is the right idea
for **type safety** (a documented BT pitfall — §3.5). TickTree adopts a **typed blackboard
with typed keys** (§6.5) but *not* the full port-remapping indirection in v1 (it's authoring
overhead that a code-first API doesn't need — subtrees are just Java objects that can be
handed their keys directly).

**XML tree definition + Groot2 editor — DO NOT copy for FTC (strong opinion).**
BehaviorTree.CPP's headline feature is **defining trees in XML** and editing them in the
**Groot2** visual editor. This is the right call for its audience (large robotics teams,
runtime-loadable behaviors, non-programmer behavior designers, ROS 2 tooling). It is the
**wrong** call for a solo/small FTC team, and I want to be explicit about why, because the
brief asked me to pressure-test this:

- **The FTC author is the FTC programmer.** There is no separate "behavior designer" persona
  to hand an XML file to. Splitting logic between `.java` and `.xml` just means two places to
  look and a stringly-typed seam between them.
- **Type safety inverts.** A code-first fluent API gets *compile-time* checking of node
  wiring, action references, and blackboard key types. XML pushes all of that to
  *runtime parse errors on the robot* — the single worst place for an FTC team to discover a
  typo (mid-match, on the field, minutes before a qualifier).
- **Tooling burden.** XML's value is unlocked by the visual editor; shipping/maintaining a
  Groot-equivalent is a huge scope the brief already (correctly) rules out for v1 (§16).
  Without the editor, XML is pure cost.
- **The counter-argument, considered:** XML enables *runtime* tree swapping and
  designer/programmer separation. Neither applies to FTC: trees are fixed at compile time for
  a match, and the author is the programmer. **Verdict: code-first fluent builder for v1**
  (§6.7). A declarative text/visual format is explicitly deferred, not rejected forever (§16).

### 3.3 py_trees — API ergonomics lessons

**py_trees** (the Python BT library common in ROS) contributes ergonomics ideas worth stealing:

- **A crisp behaviour lifecycle:** `setup()` (one-time, expensive resource acquisition) →
  `initialise()` (called each time the behaviour transitions from not-running to running) →
  `update()` (called every tick, returns status) → `terminate(new_status)` (called when the
  behaviour finishes or is interrupted). This maps almost 1:1 onto what a stateful FTC action
  needs, and it cleanly separates **"first tick of this activation"** (reset state, start
  motors) from **"subsequent ticks"** (keep going) from **"we're being stopped"** (halt
  motors). TickTree's leaf contract (§6.4) mirrors this.
- **Blackboard *clients* with registered read/write keys** — each behaviour declares which
  keys it reads and writes, which enables introspection ("who touches this key?") and catches
  typos. TickTree adopts a lighter version (typed keys + optional access declaration for
  telemetry).
- **The visitor pattern for introspection** — py_trees walks the tree with visitors to render
  status, produce dotgraphs, and log. This directly informs TickTree's telemetry/introspection
  design (§6.8): the tree is walkable and each node exposes a stable name + last status.

### 3.4 Game-AI behavior trees — Unreal & Unity, and what transfers

The game-AI lineage (where BTs are arguably more mainstream than in robotics) does several
things differently:

- **Unreal Engine Behavior Trees** are **event-driven**, not polled-every-frame. The
  distinctive features:
  - **Blackboard-decorator conditions with "observer aborts."** In Unreal, a **Decorator**
    can act as a guard condition on a branch and register to *observe* a blackboard value;
    when that value changes, it can **abort** a currently-running lower-priority (or self)
    subtree. This is the game-AI name for **reactive preemption**.
  - **Services** attached to composite nodes run on a timer to periodically update the
    blackboard (e.g. "refresh the target every 0.5 s").
  - **Tasks** are the leaves.
- **Unity** offers the newer first-party **Behavior** package (formerly Muse Behavior) and the
  long-standing third-party **Behavior Designer**, both graph-editor-first.

**What transfers to FTC, and what doesn't:**
- **Event-driven ticking does *not* transfer.** FTC's `OpMode.loop()` is already a polling
  loop that runs every cycle; the natural and correct model for FTC is a **polled BT ticked
  once per `loop()`**. We get "reactivity" for free because we re-tick from the root each loop.
- **Observer-abort / guard-condition preemption *does* transfer**, and is one of the most
  valuable ideas to bring over. TickTree expresses it as a **`Guard` / `Precondition`
  decorator** (§6.3) combined with **reactive composites** (§6.2): a condition re-checked each
  tick that, when it flips, causes the running subtree to be **halted** (actuators stopped) and
  a higher-priority branch to take over. This is the FTC equivalent of "the endgame buzzer just
  went off — abandon whatever you were doing and go park."
- **Services transfer as an optional idea**, but for v1 they collapse into "a Condition/Action
  that updates the blackboard," ticked as part of the normal traversal. A dedicated timed
  Service node is a candidate for a later version, not v1.

### 3.5 Documented pitfalls → design constraints

These are the failure modes the literature and practitioners repeatedly report. Each becomes a
**hard design constraint** for TickTree:

| # | Pitfall (documented) | Design constraint it forces on TickTree |
|---|---|---|
| 1 | **Tree state leaks across ticks** — a node holds state from a previous activation and behaves wrongly when re-entered. | Every stateful node MUST fully reset its state on `halt()`/first re-activation. The "first tick of this activation" (`initialise`/`onStart`) hook is mandatory, not optional (§6.4, §6.6). |
| 2 | **Improper halt of async actions** — a preempted running action is not told to stop, so motors keep running / the robot keeps executing stale behavior. **The #1 FTC correctness risk.** | `halt()` MUST propagate to exactly the currently-running descendant(s), synchronously, before control passes elsewhere; composites MUST halt the previously-running child when they switch children. Enforced by tests (§10). (§6.6, §7.4) |
| 3 | **Blackboard type-safety failure** — untyped `Map<String,Object>` causes `ClassCastException` at runtime. | Typed blackboard keys (`Key<T>`) so reads/writes are checked at compile time; no raw `Object` map in the public API (§6.5). |
| 4 | **Reactive composite re-runs side effects** — a reactive Sequence re-ticks earlier children every tick, re-firing their side effects (e.g. re-scheduling a motion) if `onStart` logic isn't separated from `onRunning`. | Strict separation of `onStart` (once per activation) from `onRunning` (every tick), and clear docs on **when to choose reactive vs. memory composites** (§6.2). |
| 5 | **Memory vs. memoryless confusion** — author expects a Sequence to resume at the running child but gets restart-from-top (or vice versa). | Both variants provided as **distinct, explicitly named** nodes (`sequence` vs `reactiveSequence`), never a hidden flag; documented with a decision table (§6.2). |
| 6 | **Tick-rate / wall-clock assumptions** — time-based decorators assume fixed `dt` or call `System.nanoTime()` directly, making them untestable and wrong when loop time varies. | All time-dependent nodes take an injected `TimeSource`/`Clock`; no direct `System.nanoTime()` in node logic. Enables deterministic tests with a `FakeClock` (§6.3, §10). |
| 7 | **Allocation on the tick path** → GC jitter → loop spikes on constrained hardware. | Build-once/tick-repeatedly; zero steady-state allocation in `tick()`; no per-tick lambdas/iterators/boxing (§7). |

---

## 4. Competitive Landscape Within FTC

The core claim to defend is that TickTree is **orthogonal, not redundant**, to each existing
library *individually*. Below is a feature matrix followed by a specific per-library argument.

### 4.1 Feature matrix

| Capability | Road Runner | Pedro Pathing | FTCLib | SolversLib | **TickTree** |
|---|---|---|---|---|---|
| Primary concern | Trajectory gen + following | Reactive path following | Subsystem/command framework + utils | Same (maintained FTCLib fork) + Pedro integ. | **Reactive decision arbitration** |
| Answers the question | "How do I drive this path?" | "How do I follow this path reactively?" | "How do I structure subsystems & run commands?" | Same | **"Which behavior now, and how does it preempt?"** |
| Motion profiling / kinematics | ✅ core | ✅ core | ➖ (has some controllers) | ➖ | ❌ (out of scope, by design) |
| Path/trajectory representation | ✅ | ✅ | ❌ | ❌ | ❌ |
| Command scheduler | ❌ | partial (control-flow) | ✅ | ✅ | ❌ (bridges *to* it) |
| Hierarchical priority + preemption | ❌ | ❌ | ➖ (command interrupts, not hierarchical arbitration) | ➖ | ✅ **core** |
| Reactive re-evaluation of conditions each loop | ❌ | ➖ (for pathing only) | ❌ | ❌ | ✅ **core** |
| Off-robot unit-testable (no SDK) | ➖ (Kotlin, coupled) | ➖ | ➖ | ➖ | ✅ **core module, zero SDK dep** |
| Blackboard / shared typed state | ❌ | ❌ | ❌ | ❌ | ✅ |
| Tree introspection / telemetry of *decisions* | ❌ | ❌ | ❌ | ❌ | ✅ |

**Legend:** ✅ first-class · ➖ partial/incidental · ❌ not a goal.
*(Matrix reflects each library's stated scope; see §20 for sources. Specific ➖ cells for
FTCLib/SolversLib command-interruption behavior are **`[UNVERIFIED — needs manual
confirmation]`** at the level of exact API semantics.)*

### 4.2 Orthogonality argument, per library (specific, not generic)

- **vs. Road Runner** — Road Runner is a *motion-planning* library: it builds trajectories
  (splines, motion profiles) and runs a feedforward+feedback follower to execute them; its
  1.0 line rewrote the tuning and API (`rr.brott.dev`), and many teams still run 0.5.6
  ([Road Runner docs](https://rr.brott.dev/docs/v1-0/installation/),
  [learnroadrunner.com](https://learnroadrunner.com/)). It has **no concept of choosing
  *whether* to run a trajectory, of priority among behaviors, or of preemption by an unrelated
  condition.** TickTree sits above Road Runner: a TickTree leaf action might *command* a
  Road Runner trajectory and return `RUNNING` until it completes, while a TickTree guard
  decides *whether that trajectory should still be running at all*. They compose; they do not
  overlap.

- **vs. Pedro Pathing** — Pedro is a **reactive vector-based path follower** (FTC team 10158),
  actively maintained, published as `com.pedropathing:ftc`
  ([pedropathing.com](https://pedropathing.com/), [GitHub](https://github.com/Pedro-Pathing)).
  Its "reactivity" is *within the pathing domain* — it continuously corrects the robot toward
  a path. It does not arbitrate among *different behaviors*. TickTree's reactivity is at the
  *strategy* level: "stop following that path entirely and do something else." A team can (and
  ideally would) use Pedro as the follower invoked by a TickTree action leaf. Orthogonal.

- **vs. FTCLib** — FTCLib is a broad utility + **command-based** framework (subsystems,
  commands, a scheduler, gamepad/hardware wrappers, controllers), published as
  `org.ftclib.ftclib:core` on Maven Central
  ([FTCLib docs](https://docs.ftclib.org/ftclib/installation)). Command groups
  (`Sequential`/`Parallel`) are *scripted composition*, not *reactive arbitration*: they
  answer "run A then B," and interruption is per-command, not hierarchical-priority-based.
  TickTree provides the **arbitration layer above commands** — and explicitly **bridges to**
  FTCLib by wrapping a `Command` as a leaf (§9), so it *extends* rather than competes.

- **vs. SolversLib** — SolversLib is *"an updated and maintained fork of FTCLib"* (FTC 23511,
  Seattle Solvers) that keeps the command framework current and adds Pedro Pathing integration
  ([SolversLib site](https://ftc-23511.github.io/),
  [docs](https://docs.seattlesolvers.com/)). Everything said about FTCLib applies: same command
  paradigm, same orthogonality, same bridge strategy (TickTree wraps a SolversLib `Command`
  as a leaf). Because SolversLib is API-compatible with FTCLib by design, a **single neutral
  adapter parameterization** covers both (§9).

**One-line summary:** Road Runner/Pedro = *how to move*; FTCLib/SolversLib = *how to structure
and run units of behavior*; **TickTree = which unit of behavior to run right now, and how it
gets preempted.** Different layer. It consumes them; it does not replace them.

---

## 5. Naming & Branding Decision

**RESOLVED — the name is "TickTree"** (decided by George, 2026-07-08). This section records the
verification behind that choice and why the Round 1 working name "Branching" was rejected.

### 5.1 The decision

The library is named **TickTree**. Package/repo/artifact identifiers:
`github.com/N0v4ont0p/ticktree`, package root `io.github.n0v4ont0p.ticktree`, JitPack group
`com.github.N0v4ont0p.ticktree`, modules `ticktree-core` and `ticktree-ftc`.

**Why "TickTree":** it names the two literal mechanics of the library — a **tree** that is
**ticked** — so it directly reflects what the thing does (the naming philosophy from the brief,
the way *PedroPathing* names path-following). It scores well on every axis that mattered:
clarity to anyone who knows behavior trees, distinctiveness, memorability, and — critically —
**discoverability**, because it does not collide with a saturated generic term.

### 5.2 Why the Round 1 working name "Branching" was rejected

- **Confirmed SEO / discoverability failure.** A web search for the working name (e.g.
  "branching java", "branching FTC") returned almost exclusively **git branching** content
  (git-scm, GitHub Docs on branches, branching-strategy tutorials). The bare word is saturated
  by version-control usage, so the library would never rank and students would never find it.
- **Ambiguity.** "Branching" evokes *branches* only generically; it does not signal
  "behavior tree" or "decision engine."
- Both problems are exactly the axes on which *PedroPathing* / *RoadRunner* succeed — they are
  distinctive coinages that don't collide with a common term. "TickTree" is in that mold;
  "Branching" was not.

### 5.3 Verification behind "TickTree"

- **Repo availability:** `github.com/N0v4ont0p` exists with ~24 repositories; **none named
  `ticktree`** — the repo path is available (direct fetch of the account page, 2026-07-08).
- **No direct namespace collision (Java BT space):** the prominent Java behavior-tree libraries
  are **gdx-ai** (`com.badlogic.gdx.ai.btree`), **jbt** ("Java Behaviour Trees", gaia-ucm), and
  small projects like `paasovaara/behavior-trees`
  ([GitHub Topics: behavior-tree, Java](https://github.com/topics/behavior-tree?l=java));
  **none is named "TickTree."**
- **Discoverability:** "ticktree" is not a saturated term — it does not collide with git/version-
  control vocabulary the way "branching" did, so the library can own its search results.
- **`[UNVERIFIED — needs manual confirmation]`**: I did not exhaustively scan Maven Central for an
  unrelated `ticktree` artifact under a different group; risk is low because the JitPack group is
  namespaced to the GitHub account (`com.github.N0v4ont0p.ticktree`). Worth a 30-second check
  before the first public release, not a blocker for Phase 0.

### 5.4 Assessment (for the record)

| Axis | Verdict on "TickTree" |
|---|---|
| Availability (repo/namespace) | ✅ Clear — available, no hard collision |
| Clarity ("does it say behavior-tree / decision?") | ✅ Good — literally "a tree you tick" |
| Discoverability / SEO | ✅ Good — distinctive, no generic-term collision |
| Memorability | ✅ Good — short, pronounceable, on-theme |
| Collision risk | ✅ Low — no competing BT library by this name |

---

## 6. Core Architecture & Design Philosophy

**Design philosophy in one sentence:** *A behavior tree is a value you build once and a
function (`tick`) you call repeatedly; correctness lives in what happens when you stop calling
part of it.*

Guiding principles:
- **Code-first, compile-checked.** Trees are built with a fluent Java builder; wiring errors
  are compile errors, not runtime XML parse failures (§3.2).
- **Immutable structure, mutable execution state.** The tree *shape* is fixed after `build()`;
  only per-node execution state changes at tick time, and it lives in a bounded, resettable form.
- **Explicit over clever.** Memory vs. reactive is two named nodes, not a flag. Halt is a
  first-class part of the contract, not an afterthought.
- **Zero steady-state allocation** in the tick path (§7).

### 6.1 Node model — `Status` and the `Node` contract

```
enum Status { SUCCESS, FAILURE, RUNNING }   // the three tick-return values (§3.1)
```

The `Node` interface is the **driver-facing** contract — a driver (a composite for its children,
`BehaviorTree` for the root) only ever calls `tick`/`halt` and never manages activation
bookkeeping itself:

```
interface Node {
    // Called every tick. Returns SUCCESS / FAILURE / RUNNING.
    // For AbstractNode, this ALSO drives the activation lifecycle (see below).
    Status tick(Blackboard bb);

    // Preempt a RUNNING node: stop actuators/side effects and reset it. Safe no-op if idle.
    void halt(Blackboard bb);

    // Stable identity for telemetry/introspection.
    String name();
}
```

**`onEnter` is NOT on the public `Node` contract — it is an internal hook auto-invoked by
`tick`.** Activation bookkeeping ("is this a fresh activation or a continuing RUNNING one?") lives
in ONE place, the `AbstractNode` base class, via a template-method `tick`. This is deliberate
(resolved Round 5): if each of the five Phase-2 composites had to re-implement onEnter/active
bookkeeping at its call sites, that would multiply pitfall #1 (§3.5, tree state leaking across
ticks) by five. Instead every real node extends `AbstractNode` and every driver stays "dumb" —
calling `tick()` alone yields correct once-per-activation semantics for free. This mirrors
BehaviorTree.CPP, whose `tick()` self-manages `onStart` (§3.2).

```
abstract class AbstractNode implements Node {
    private boolean active = false;

    final Status tick(Blackboard bb) {                 // fixed entry point
        if (!active) { onEnter(bb); active = true; }    // onEnter exactly once per activation
        Status s = doTick(bb);                          // subclass's real logic
        if (s != RUNNING) active = false;               // terminal → next tick re-enters
        return s;
    }
    final void halt(Blackboard bb) {
        if (active) { doHalt(bb); active = false; }      // resets so next tick is fresh
    }
    protected void onEnter(Blackboard bb) {}            // hook: reset per-activation state
    protected abstract Status doTick(Blackboard bb);    // subclass implements this
    protected void doHalt(Blackboard bb) {}             // hook: stop actuators on preempt
}
```

Leaves and composites implement `doTick` (+ `name`), never the lifecycle plumbing. `Condition`
and `Action` extend `AbstractNode`; `Condition.doTick` wraps a `evaluate()` and enforces the
no-RUNNING rule. `halt()` stays **externally invoked** by whichever driver decides to preempt
(the root's `BehaviorTree`, or a composite abandoning a child) — only the driver knows when
abandonment happens — but the *reset* it triggers is handled inside `AbstractNode`.

**Contract invariants (enforced by tests, §10):**
- Calling `tick()` on a node that returned `SUCCESS`/`FAILURE` last activation automatically runs
  `onEnter` again first (no stale state — pitfall #1); the caller does nothing special.
- `onEnter` fires **once per activation, not once per tick** (a node RUNNING across N ticks enters
  once).
- `halt()` on a node that is not active is a safe no-op; after `halt()`, the node is back to its
  pre-activation state and the next `tick()` re-enters.
- A `Condition` MUST return only `SUCCESS`/`FAILURE`, never `RUNNING` (a RUNNING/null return throws
  `IllegalStateException`).
- **Nesting proof:** a dumb driver that only decides *when* to `tick()`/`halt()` its children —
  with zero activation bookkeeping of its own — gets correct per-child activation semantics for
  free (tested with a hand-written fake parent ahead of the real Phase 2 composites).

### 6.2 Composite nodes — Sequence, Selector, Parallel (full policy matrix)

Composites tick children left-to-right (Sequence/Selector) or together (Parallel). The
**memory vs. reactive** axis is the single most error-prone concept, so it is expressed as
**distinct named nodes**, never a hidden boolean (pitfall #5).

**Sequence** ("AND" — succeed only if all children succeed):
| Variant | On re-tick after a child returned RUNNING | Re-checks earlier children each tick? | Use when |
|---|---|---|---|
| `sequence` (**with memory**) | Resumes at the remembered RUNNING child | **No** | Steps that should not be re-evaluated once passed (e.g. "close gripper" then "lift" — don't re-open the gripper). |
| `reactiveSequence` (**memoryless**) | Re-ticks from the first child every tick | **Yes** | Earlier children are **guard conditions** that must stay true (e.g. "while has-game-piece → drive to goal"). Flip the guard → running child gets **halted** and Sequence fails/re-evaluates. |

Semantics (both): return `FAILURE` on the first child that fails; `RUNNING` on the first child
that returns RUNNING; `SUCCESS` only when all children have succeeded. On switching away from a
previously-RUNNING child (reactive case, when an earlier guard flips), the previously-running
child is **halted** before the composite returns.

**Selector / Fallback** ("OR" — succeed if any child succeeds):
| Variant | On re-tick after a child returned RUNNING | Re-checks higher-priority children each tick? | Use when |
|---|---|---|---|
| `selector` (**with memory**) | Resumes at the remembered RUNNING child | **No** | Try options in order; once one is running, commit to it. |
| `reactiveSelector` (**memoryless**) | Re-ticks from the highest-priority child every tick | **Yes** | **Priority arbitration with preemption** — the flagship FTC use. Higher-priority branch becomes viable → running lower-priority branch is **halted**, higher takes over. This is the "endgame buzzer → go park" pattern. |

Semantics (both): return `SUCCESS` on the first child that succeeds; `RUNNING` on the first
child that returns RUNNING; `FAILURE` only when all children fail. Preemption in the reactive
case halts the abandoned running child.

**Parallel** — ticks all (non-terminal) children each tick, arbitrating on thresholds. This is
the "full 2×2 policy matrix" the brief asks for, expressed as two independent thresholds:

Let `S` = number of children that have returned SUCCESS, `F` = number that returned FAILURE,
`N` = total children. Two policies, each configurable:

| Success policy | Failure policy | Resulting node behavior |
|---|---|---|
| `REQUIRE_ALL` (S = N) | `REQUIRE_ONE` (F ≥ 1) | Succeeds only if **all** children succeed; fails as soon as **any** fails. ("Do all of these; abort all if any fails.") |
| `REQUIRE_ALL` (S = N) | `REQUIRE_ALL` (F = N) | Succeeds if all succeed; fails only if all fail; else RUNNING. |
| `REQUIRE_ONE` (S ≥ 1) | `REQUIRE_ONE` (F ≥ 1) | First terminal child decides (race). |
| `REQUIRE_ONE` (S ≥ 1) | `REQUIRE_ALL` (F = N) | Succeeds as soon as **any** succeeds ("do these until one works"); fails only if all fail. |

The public API exposes it as `parallel(successPolicy, failurePolicy, children...)` with the
policies as an enum, plus convenience factories (`parallelAll`, `parallelRace`, etc.). On any
terminal decision, **all still-RUNNING children are halted** before the Parallel returns
(critical for FTC — a Parallel that decides "done" must stop the losers' actuators).

*Design note:* Colledanchise & Ögren define Parallel with a single success threshold **M**;
the two-threshold formulation above is a superset that also captures BehaviorTree.CPP's
`success_count`/`failure_count`. We adopt the two-threshold form because FTC race/monitor
patterns need independent control of both.

### 6.3 Decorator nodes — full catalog with precise semantics

A decorator wraps exactly one child and modifies its status, timing, or execution. Full v1
catalog (name → semantics → halt behavior):

| Decorator | Semantics | Halt behavior | Notes / pitfalls |
|---|---|---|---|
| `inverter` | `SUCCESS`↔`FAILURE`; `RUNNING` passes through. | delegates to child | Classic. |
| `forceSuccess` | Child `FAILURE`→`SUCCESS`; `RUNNING` passes through. | delegates | For "try but don't fail the parent." |
| `forceFailure` | Child `SUCCESS`→`FAILURE`; `RUNNING` passes through. | delegates | |
| `repeat(n)` | Re-runs child `n` times; `RUNNING` while iterating; `SUCCESS` after n successes; a child `FAILURE` aborts to `FAILURE`. | delegates | State (count) reset on `onEnter`. |
| `repeatForever` | Re-runs child indefinitely; only `FAILURE` (or halt) exits. | delegates | For always-on TeleOp loops. |
| `retry(n)` (`retryUntilSuccess`) | On child `FAILURE`, re-runs up to `n` times; `SUCCESS` short-circuits. | delegates | |
| `timeout(duration)` | Passes child status through until `duration` elapses (measured via injected `TimeSource`); on expiry returns `FAILURE` and **halts** the child. | halts child on expiry | **Must use injected clock** (pitfall #6). |
| `cooldown(duration)` | After child returns terminal, blocks re-runs (returns `FAILURE`) until `duration` passes. | delegates | Uses injected clock. |
| `rateLimit(hz)` / `throttle` | Ticks child at most at a rate; between allowed ticks returns last status or `RUNNING`. | delegates | Uses injected clock. |
| `runOnce` | Ticks child once; caches and returns its terminal status forever after. | delegates | For init-style behaviors. |
| `guard(condition)` / `precondition(condition)` | Ticks child only while `condition` holds; if it flips false while child is RUNNING, **halts** child and returns `FAILURE`. | **halts child on guard flip** | The **observer-abort** import from game-AI (§3.4); the key reactive-preemption primitive. |
| `delay(duration)` | Waits `duration` (RUNNING) before first ticking child. | — | Injected clock. |
| `subtree(node)` | Wraps a reusable subtree with its own name for telemetry. | delegates | Enables named, reusable strategy fragments. |

*Every* time-based decorator takes a `TimeSource` at build time; none calls `System.nanoTime()`
directly (pitfall #6, testability §10).

### 6.4 Leaf nodes — Action and Condition

Leaves are where the tree meets the robot. Two kinds:

- **`Condition`** — pure predicate. Returns `SUCCESS`/`FAILURE` (never `RUNNING`). Built from a
  `BooleanSupplier` in the neutral API: `condition("hasGamePiece", () -> intake.hasPiece())`.
  No side effects expected.

- **`Action`** — does work, possibly across many ticks. Two flavors:
  - **Instant action** — completes within one tick. Built from a `Runnable` or a
    `Supplier<Status>`: `action("resetEncoders", () -> drive.resetEncoders())` → `SUCCESS`.
  - **Stateful/async action** — spans ticks. Modeled on BehaviorTree.CPP's `StatefulActionNode`
    and py_trees' lifecycle (§3.2–3.3):
    ```
    interface StatefulAction {
        void onStart(Blackboard bb);            // once, first tick of activation — start motors
        Status onRunning(Blackboard bb);        // every tick — SUCCESS/FAILURE/RUNNING
        void onHalt(Blackboard bb);             // preempted while RUNNING — STOP motors  ★
    }
    ```
    ★ `onHalt` is the single most safety-critical method in the library. Its omission is
    pitfall #2 (motors left running after preemption). The library makes it a required method
    (no default that silently does nothing for actions that own actuators), and the docs lead
    with it.

The neutral functional API means **a leaf never needs FTCLib, SolversLib, or the FTC SDK to
exist** — it is defined in terms of `BooleanSupplier`, `Runnable`, `Supplier<Status>`, and the
`StatefulAction` interface, all pure Java. The bridge module (§9) provides adapters *from*
FTCLib/SolversLib `Command`s *to* these interfaces, but the core never depends on them.

### 6.5 Blackboard design — typed storage, key conventions

The blackboard is the tree's shared memory: how a condition reads what an action wrote, without
coupling nodes to each other. **Type safety is a documented pitfall (#3); the API is typed:**

```
final class Key<T> { final String name; final Class<T> type; ... }   // typed handle
interface Blackboard {
    <T> void set(Key<T> key, T value);
    <T> T   get(Key<T> key);              // typed — no cast at call site
    <T> T   getOrDefault(Key<T> key, T dflt);
    boolean has(Key<?> key);
}
```

- Keys are **typed handles** (`Key<Double> HEADING = Key.of("heading", Double.class)`), created
  once (typically `static final`), so reads/writes are compile-checked and there is **no raw
  `Map<String,Object>`** in the public surface.
- **Key conventions:** namespaced dotted names (`"drive.heading"`, `"intake.hasPiece"`), keys
  declared as constants in a per-robot `Keys` holder class. Docs will prescribe this.
- Backing store is a single `HashMap` created at build time; `set` on an existing key does not
  allocate. **No per-tick allocation** for reads/writes of already-present keys (§7).
- Optional **access declaration** (a node can declare which keys it reads/writes) purely to
  power introspection/telemetry (§6.8) — inspired by py_trees blackboard clients (§3.3). Not
  required to use the blackboard.

*Deliberately deferred (not in v1):* full BehaviorTree.CPP-style **port remapping**. In a
code-first API, a reusable subtree is a Java object that can be handed its keys via constructor,
which covers the real need without the indirection (§3.2). Revisit if a text/visual format
arrives (§16).

### 6.6 Tree lifecycle — build-once / tick-repeatedly, halt & interrupt (the critical section)

This is where the FTC-specific correctness risk concentrates. It gets the most detail.

**Lifecycle:**
1. **Build** (once, in `OpMode.init()`): the fluent builder produces an immutable `BehaviorTree`
   object — all nodes constructed, all blackboard keys allocated, all lambdas captured. **All
   allocation happens here**, off the hot path.
2. **Tick** (every `loop()`): `tree.tick()` propagates from the root, returns the root's
   `Status`. No allocation in steady state.
3. **Halt / interrupt**: `tree.halt()` stops the currently-running branch cleanly — every
   RUNNING node on the active path receives `halt()` (leaves stop actuators), bottom-up.
4. **Teardown** (`OpMode.stop()`): `tree.halt()` is called to guarantee actuators are stopped.

**Halt propagation rules (the heart of the design):**
- At any instant, the tree has an **active path** from the root to the currently-executing
  leaf/leaves (a set, for Parallel). Only nodes on the active path hold live execution state.
- When a composite **switches which child is active** (reactive Selector preempts, reactive
  Sequence's guard flips, Parallel reaches a terminal decision), it MUST call `halt()` on the
  **previously-active child subtree** *before* ticking/returning the new one. `halt()`
  recurses so the actual RUNNING leaf's `onHalt` runs and motors stop.
- `halt()` is **synchronous and complete** before control passes on — there is no "halt in
  progress" state that could let a preempted action get one more tick of motor command.
- Halting an already-idle subtree is a **safe no-op** (so callers never need to track what's
  running).
- **The `guard`/`precondition` decorator and reactive composites are the two mechanisms that
  *trigger* preemption**; the halt machinery above is what makes preemption *safe*.

**Interrupt semantics tied to OpMode (see §7.4):** TickTree exposes a single top-level
`halt()`; the OpMode wrapper calls it when `opModeIsActive()` becomes false (Stop pressed, or
the 30-second auto/2-minute-plus-endgame TeleOp window ends). This guarantees that when the
match ends or the driver hits Stop, **every actuator the tree owns is commanded to stop in the
same loop**, without the student having to remember to do it.

**Why not rely on the SDK to stop motors at OpMode end?** The SDK zeroes motor power on OpMode
stop, but (a) that is a blunt, whole-robot cut with no chance for graceful behavior, and (b)
mid-match preemption (endgame buzzer, driver override) is *not* an OpMode stop — it's an
in-tree transition that only TickTree's halt path handles. So the library must own halt
semantics itself. **`[UNVERIFIED — needs manual confirmation]`**: exact SDK end-of-OpMode
actuator-zeroing behavior across SDK 11.x — verify against the FtcRobotController source before
documenting it as a guarantee.

### 6.7 API ergonomics — fluent builder (final API)

Trees are built by nesting **static factory functions** (static-imported from `TickTree`) — pure
code, compile-checked, no reflection or string lookup — then naming and binding the tree with
`TickTree.tree(name).root(node).build(blackboard)`. These are the **actual** built-and-tested
API (Round 9), not sketches:

```java
import static io.github.n0v4ont0p.ticktree.TickTree.*;

// TeleOp: driver-controlled, with an auto-score behavior that yields to the driver,
// and an endgame park that preempts everything.
BehaviorTree tree = TickTree.tree("teleop").root(
    reactiveSelector(                              // priority arbitration, re-evaluated each loop
        // Highest priority: endgame park (guard preempts everything below when true)
        guard(() -> matchTimer.inEndgame(),
            sequence(
                action("driveToPark", parkAction),     // a StatefulAction wrapping a RR/Pedro follower
                action("engageHang",   hangAction)
            )
        ),
        // Next: auto-score, but only while the driver is NOT overriding
        guard(() -> !gamepad.isDriverOverriding(),
            reactiveSequence(
                condition("hasGamePiece", intake::hasPiece),   // guard: stays true or we bail
                action("alignToGoal",  alignAction),
                action("score",        scoreAction)
            )
        ),
        // Fallback: hand control to the driver
        action("driverControl", driverControlAction)
    )
).build(blackboard);

// In loop():
tree.tick();     // zero-arg — the Blackboard was bound at build()
// In stop():
tree.halt();
```

```java
// Autonomous: conditional on a detected element, with a timeout safety net.
BehaviorTree auto = TickTree.tree("auto").root(
    sequence(
        action("scanElement", bb -> { bb.set(ELEMENT, scan()); return SUCCESS; }),  // writes blackboard
        selector(
            guard(bb -> bb.get(ELEMENT) == LEFT,   action("scoreLeft",   scoreLeftAction)),
            guard(bb -> bb.get(ELEMENT) == CENTER, action("scoreCenter", scoreCenterAction)),
            action("scoreRight", scoreRightAction)          // default
        ),
        timeout(seconds(5), action("park", parkAction))
    )
).build(blackboard);
```

Ergonomic commitments (all met): node factories read like the strategy; memory/reactive is
visible in the method name (`sequence`/`reactiveSequence`, `selector`/`reactiveSelector`); guards
read as `guard(condition, child)` — the condition is a `BooleanSupplier` (`() -> ...`) or a
`Predicate<Blackboard>` (`bb -> ...`), distinguished by arity; leaves take an optional name plus a
functional body (`Supplier<Status>`, `Function<Blackboard,Status>`, `StatefulAction`, or `run(name,
Runnable)`); structure is validated at build/construction (empty composite → construction-time
`IllegalArgumentException`; missing root → `build()`-time `IllegalStateException`).

**Decision — Blackboard threading (§6.7 tension 2):** `Node.tick(Blackboard)` stays as-is
internally; **`BehaviorTree` is the seam** — it binds the Blackboard once at `build()` and exposes
zero-argument `tick()`/`halt()` that forward to `root.tick(boundBlackboard)`. OpMode code never
passes the blackboard per tick.

**Decision — TimeSource threading (§6.7 tension 1):** the time-based factories default to the
shared `SystemTimeSource.INSTANCE`, and **each also has an explicit-`TimeSource` overload**
(`timeout(dur, clock, child)`, etc.). Rejected: a `build()`-time pass that walks the tree and
rebinds a clock into every time decorator — unnecessary machinery. Because every factory returns a
plain `Node`, a deterministic test either uses the explicit-clock overload or drops a raw
`new Timeout(dur, fakeClock, child)` in as a child; either way the Phase 3 "tests never sleep,
always FakeClock" invariant holds through the fluent API. Real robot code uses the default and
never thinks about clocks.

### 6.8 Debug / telemetry introspection design

FTC teams debug via the Driver Station telemetry and **FTC Dashboard** (a near-universal
companion tool). TickTree's introspection is designed to feed both:

- **Walkable tree + stable names.** Every node has a `name()` and a `lastStatus()`. A
  `TreeVisitor` (py_trees-style, §3.3) walks the tree post-tick to produce:
  - a **compact status line** for Driver Station telemetry (e.g. the active path:
    `teleop ▸ autoScore ▸ alignToGoal [RUNNING]`);
  - a **structured snapshot** (node name, type, last status, active?) that a Dashboard overlay
    or a future visualizer can render.
- **Active-path highlighting.** Because the library already tracks the active path for halt
  purposes (§6.6), exposing "which branch is live right now" is nearly free and is the single
  most useful debugging view ("why is the robot doing *that*?").
- **Zero-cost when off.** Introspection is opt-in; if no visitor is attached, the tick path
  does no telemetry work and no allocation.
- **`[UNVERIFIED — needs manual confirmation]`**: exact current FTC Dashboard API surface
  (`acmerobotics/ftc-dashboard`) for custom overlays — confirm before promising a Dashboard
  integration in docs. The core introspection is SDK-independent regardless.

---

## 7. FTC-Specific Engineering Constraints

Grounded in the hardware and SDK facts verified below.

### 7.1 Control Hub hardware budget

The REV Control Hub compute board specs
([REV documentation](https://docs.revrobotics.com/duo-control/control-system-overview/control-hub-basics)):
- **CPU:** Rockchip **RK3328, quad-core ARM Cortex-A53** (plus a separate TI ARM Cortex-M4 for
  the Lynx I/O microcontroller).
- **RAM:** **1 GB LPDDR3.**
- **Storage:** 8 GB eMMC (some units observed with 16 GB), SD-expandable.
- **OS:** Android **7.1** (Nougat). *(One REV source and community notes cite Android 7.1;
  treat the exact point version as **`[UNVERIFIED — needs manual confirmation]`**.)*

**Implications:** 1 GB RAM shared with the Android OS and the Robot Controller app is tight.
The ART runtime on Android 7 does concurrent GC, but GC *still* introduces pauses, and on a
1 GB device under memory pressure those pauses are longer and more frequent. **Any per-tick
allocation is a latency hazard.** This is the dominant constraint on the tick-path design.

### 7.2 OpMode loop timing

FTC SDK lifecycle (verified: current SDK line is **v11.x**, released for the 2025-2026 DECODE
season — [FtcRobotController releases](https://github.com/FIRST-Tech-Challenge/FtcRobotController/releases)):
- **Iterative `OpMode`:** `init()` → `init_loop()` (looped until Start) → `start()` →
  `loop()` (looped until Stop) → `stop()`.
- **`LinearOpMode`:** `runOpMode()` with `waitForStart()` then a `while (opModeIsActive())`
  loop the author writes.
- **`loop()` is called as fast as the app can dispatch it** — there is **no fixed tick rate**.
  Loop time is dominated by hardware I/O (motor/sensor reads over the Lynx bus). Typical loop
  times range from a few milliseconds (with **bulk caching**) to tens of milliseconds (naive
  per-call hardware reads). **`[UNVERIFIED — needs manual confirmation]`**: precise typical
  loop-time distributions vary by robot; cite team measurements rather than a hard number in
  docs.

**Implications for TickTree:**
- The tree must be **`dt`-agnostic** — never assume a fixed loop period. Time-based decorators
  use an injected `TimeSource` reading real elapsed time (§6.3), not a tick count.
- The tree ticks **once per `loop()`**; the library adds negligible work beyond the user's own
  node logic, so it does **not** meaningfully change loop time on its own.
- TickTree is **agnostic to bulk caching** (e.g. `LynxModule.BulkCachingMode`, or the Photon
  library) — that's the user's hardware layer, below the leaves. Docs will recommend teams
  enable bulk caching, but TickTree neither requires nor provides it.

### 7.3 GC / allocation discipline (the core performance contract)

**Contract: after `build()`, a `tick()` performs zero heap allocation in steady state.**
Concretely, the implementation avoids:
- per-tick lambda creation / capturing closures (all lambdas captured at build time);
- autoboxing of primitives (blackboard primitive accessors avoid `Integer`/`Double` boxing
  where hot — provide `getDouble`/`getInt` specializations if profiling shows boxing pressure);
- iterator allocation in composite traversal (index-based `for` loops over array-backed child
  lists, not enhanced-for over `List` where it allocates an iterator);
- varargs array creation on the hot path (varargs only in the *builder*, resolved to a fixed
  array at build time);
- `String` concatenation in telemetry unless introspection is explicitly attached (§6.8).

`Status` values are enum singletons (no allocation to return them). This contract is
**verifiable** via an allocation-profiling test (e.g. JOL or an allocation-counting harness) in
CI on the core module (§10).

### 7.4 Abort semantics tied to the OpMode lifecycle

- The bridge provides an `OpMode` integration helper that calls `tree.halt()` when
  `opModeIsActive()` transitions to false, guaranteeing actuators stop at match end / Stop
  press (§6.6).
- Mid-match preemption (guards, reactive composites) is handled entirely within the tree's halt
  machinery and does **not** depend on the OpMode lifecycle.
- The library **must not** swallow `InterruptedException` — the SDK uses thread interruption to
  stop `LinearOpMode`s; any blocking the library does (it should do none in the tick path) must
  propagate interruption correctly. **Design rule: the tick path never blocks and never
  sleeps.**

---

## 8. Module & Package Architecture

### 8.1 Gradle multi-module layout

```
ticktree/                       (root Gradle project; git repo N0v4ont0p/ticktree)
├── settings.gradle              (includes the two modules)
├── build.gradle                 (shared config, versions, publishing scaffolding)
├── jitpack.yml                  (JDK selection + build config for JitPack, §12)
├── ticktree-core/              (pure Java 8, ZERO Android/FTC dependency)
│   └── build.gradle             (java-library; JUnit5 + jqwik test deps; no SDK)
└── ticktree-ftc/               (the bridge; Android library; compileOnly FTCLib + SolversLib + FTC SDK)
    └── build.gradle             (com.android.library; depends on ticktree-core; compileOnly the rest)
```

**Note (resolved Round 4): `ticktree-ftc` is an Android library module (`com.android.library`),
not a plain `java-library`.** FTCLib (`org.ftclib.ftclib:core`), SolversLib (`org.solverslib:core`),
and the FTC SDK (`org.firstinspires.ftc:*`) are all published as Android **AAR** artifacts, which
only the Android Gradle Plugin can resolve — a plain `java-library` cannot `compileOnly` against an
AAR. So the bridge is Android-typed (namespace `io.github.n0v4ont0p.ticktree.ftc`, `compileSdk 34`,
`minSdk 24`) and produces an `.aar`. **`ticktree-core` is unaffected** — it remains a pure
`java-library` producing a `.jar` with zero Android/FTC deps, fully off-robot-testable. That
off-robot-testability claim was always specific to the core; the bridge's entire job is binding to
Android-native FTC libraries, so it was never off-robot-testable in the same sense.

### 8.2 Dependency graph

```
ticktree-core   →  (nothing but the JDK + test-scope JUnit5/jqwik/AssertJ)              [java-library → .jar]
ticktree-ftc    →  api      ticktree-core                                              [com.android.library → .aar]
                    compileOnly  FTCLib (org.ftclib.ftclib:core:2.1.1)     [AAR, not runtime]
                    compileOnly  SolversLib (org.solverslib:core:0.3.4)    [AAR, not runtime]
                    compileOnly  FTC SDK (org.firstinspires.ftc:RobotCore/Hardware/FtcCommon:11.0.0) [AAR, not runtime]
consumer (team)  →  implementation ticktree-core (transitively via -ftc)
                    implementation ticktree-ftc
                    + the team's OWN existing FTCLib OR SolversLib OR SDK (they already have it)
```

**Why `compileOnly` for all three third-party deps in the bridge:** the bridge needs FTCLib/
SolversLib/SDK types *at compile time* to write the adapters, but must not *impose* any of them
at runtime — a team using only FTCLib should not be forced to have SolversLib on the classpath,
and vice versa; and every FTC team already has the SDK. `compileOnly` expresses exactly "I need
this to compile but I will not ship or force it." **Critical consequence (verified JitPack
behavior):** `compileOnly` dependencies are **not transitive** — consumers must supply
FTCLib/SolversLib themselves (they already do). This must be **loudly documented** (§12.1).

### 8.3 Package structure (within `ticktree-core`)

**Actual layout (as built through Phase 5): a single flat package** `io.github.n0v4ont0p.ticktree`.
The Round 1 sketch proposed subpackages (`composite/`, `decorator/`, …); in practice a flat package
has been simpler and keeps the base-class machinery (`AbstractNode`, `Composite`, `Decorator`,
`MemoryComposite`, `ReactiveComposite`) package-private without cross-package visibility ceremony.
Public surface is deliberately small; the base classes and functional leaf adapters are
package-private.

```
io.github.n0v4ont0p.ticktree   (one flat package)
├── Status                                   enum (public)
├── Node                                     public interface (tick/halt/name)
├── AbstractNode                             public base: activation lifecycle + lastStatus()/isActive()
├── Condition, Action                        public abstract leaf bases
├── StatefulAction                           public interface (onStart/onRunning/onHalt)
├── BehaviorTree                             public: built tree; zero-arg tick()/halt()
├── TickTree                                 public: static node factories + tree(name).root(..).build(bb)
├── Composite (pkg), MemoryComposite (pkg), ReactiveComposite (pkg)
├── Sequence, ReactiveSequence, Selector, ReactiveSelector, Parallel   (public composites)
├── Decorator (pkg) + Inverter, ForceSuccess, ForceFailure, Repeat, RepeatForever, Retry,
│                       Timeout, Cooldown, RateLimit, Delay, RunOnce, Guard, Subtree   (public)
├── FunctionalAction (pkg), StatefulActionNode (pkg), FunctionalCondition (pkg)   (leaf adapters)
├── Blackboard, Key                          public: typed store + typed handle
├── TimeSource, SystemTimeSource             public clock (FakeClock lives in test sources)
└── TreeVisitor, NodeSnapshot                public introspection (§6.8)
```

*(“(pkg)” = package-private, not part of the public API. Package root: `io.github.n0v4ont0p.ticktree`.)*

### 8.4 Bytecode target rationale

- **Java 8 bytecode (`sourceCompatibility`/`targetCompatibility = 1.8`)** for both published
  modules. Rationale: FTC's Android/Gradle toolchain and the range of Android devices in the
  field expect Java 8-level bytecode; FTCLib and the SDK target this era. There is nothing in
  TickTree's design that needs Java 9+ language features. **Confirmed as a locked decision;**
  the only nuance is that we may *build/test* on a newer JDK (e.g. 17) while emitting Java 8
  bytecode via `--release 8` (cleaner than `source/target`), which CI will use (§10).
- **`[UNVERIFIED — needs manual confirmation]`**: whether the FTC Android build enables core-
  library desugaring for any Java 8 APIs we use (`java.time`, `java.util.function` are fine;
  avoid `java.time` in the *bridge* if desugaring is uncertain — the core can use
  `System.nanoTime`-backed `TimeSource` and avoid `java.time` entirely to be safe). Design
  rule: **core uses only universally-available Java 8 APIs**; no `java.time` dependency in the
  tick path (use `long` nanos via `TimeSource`).

---

## 9. FTCLib / SolversLib Bridge Design

### 9.1 The neutral functional adapter (the load-bearing idea)

The core defines leaves in terms of **plain Java functional interfaces**:
`BooleanSupplier` (conditions), `Runnable` / `Supplier<Status>` (instant actions), and the
`StatefulAction` triad `onStart/onRunning/onHalt` (§6.4). **Nothing in the core knows FTCLib or
SolversLib exists.** This is what makes the core pure and off-robot testable.

The bridge module's job is to provide **adapters from FTCLib/SolversLib constructs into those
neutral interfaces**, as *optional* conveniences.

### 9.2 The two shims (Command → Node)

Both FTCLib and SolversLib expose the WPILib-style `Command` interface. **Ground truth (Round 7,
via `javap` of the resolved AARs):** the two live in **distinct packages** —
`com.arcrobotics.ftclib.command.Command` vs `com.seattlesolvers.solverslib.command.Command`
(SolversLib is a fork but re-namespaced, so they are genuinely different types). Both have the
identical lifecycle surface — `initialize()`, `execute()`, `isFinished()`, `end(boolean)` are all
**`default`** methods; the only abstract method is `Set<Subsystem> getRequirements()`. The adapter
maps this onto the `StatefulAction` triad:

```
Command lifecycle          →  TickTree StatefulAction
command.initialize()       →  onStart()
command.execute();            onRunning():  execute(); if isFinished() { end(false); return SUCCESS } else RUNNING
  command.isFinished()
command.end(true)          →  onHalt(): end(true)          ★ preemption stops the command cleanly
```

`end(...)` is called **at most once per activation** with the correct `interrupted` flag — natural
completion → exactly one `end(false)` at the finishing tick; preemption → exactly one `end(true)`;
never both. The `★` line is the halt-safety guarantee (§6.6) expressed through the Command's own
interrupt contract.

**FAILURE semantics (decision — Round 7, the §9.2 gap):** a Command has **no native failure
signal** (only `isFinished()` + `end(interrupted)`), so the shim is **structurally RUNNING/SUCCESS
only** — `onRunning` never returns FAILURE. A "failed" command is expressed through **tree
structure**: wrap it in a `Timeout` (a command that never finishes → the timeout returns FAILURE
and halts it via `end(true)`), or gate it with a `Guard`/`Condition`. Inventing a failure signal in
the adapter would mean guessing a policy that belongs in the tree, not the adapter. (Also:
`getRequirements()`/subsystem binding is intentionally ignored — TickTree is not the
CommandScheduler; express mutual exclusion via a `Selector`.)

**Structure — shared base referencing neither type (Round 7, verified by imports):**
- `CommandAction` (base): implements the lifecycle against `java.util.function` views only —
  imports **neither** Command type.
- `FtcLibCommandAction extends CommandAction` — imports **only** `com.arcrobotics.ftclib.command.Command`.
- `SolversLibCommandAction extends CommandAction` — imports **only** `com.seattlesolvers.solverslib.command.Command`.

Because both are `compileOnly` and no shared class references either concrete type, a team using
pure FTCLib never triggers class-loading of the SolversLib shim, so SolversLib need not be on the
classpath — and vice versa. **Design rule (holds): no core or shared class statically references
either `Command` type.**

### 9.3 Other bridge conveniences (v1) — as built (Round 7)

- `Conditions.gamepad(name, gamepad, g -> g.a)` and `Conditions.trigger(name, gamepad, g -> g.right_trigger, 0.5)`
  — build a `Condition` that reads **live** gamepad state each tick (SDK `Gamepad`, `compileOnly`).
  Two representative helpers, not an exhaustive wrapper.
- `OpModeTreeRunner.runLinear(tree, keepRunning)` — the LinearOpMode loop (§7.4). Takes a
  `BooleanSupplier` (typically `opMode::opModeIsActive`), **not** a concrete `LinearOpMode` — which
  keeps it SDK-decoupled and unit-testable. It ticks until `keepRunning` is false or the thread is
  interrupted, and **halts the tree on ANY exit** (a `finally`), and **does not swallow
  `InterruptedException`** (§7.4) — on interruption it clears the flag and throws IE (after halting),
  propagating to the caller's `runOpMode()`.
  - **Iterative `OpMode`: no library hook exists** — the SDK calls the team's own `stop()`, which
    TickTree cannot intercept (composition, not inheritance). So the documented pattern is
    `loop() → tree.tick()` and `stop() → tree.halt()`; no wrapper is provided because it would only
    forward to `BehaviorTree`'s own zero-arg methods.
- `TreeTelemetry.addActivePath(telemetry, caption, tree)` — writes the active-path line (§6.8) to
  SDK `Telemetry` (does not call `update()`; the team batches that).

### 9.4 Why a bridge module instead of putting this in core

Keeping the core SDK-free is the whole value proposition of off-robot testability (§10) and the
orthogonality story (§4). The bridge isolates every Android/FTC dependency behind `compileOnly`
seams so the core stays a pure, JUnit-testable jar. **This is a deliberate, load-bearing
separation, not incidental packaging.**

### 9.5 Known limitation — no subsystem mutual-exclusion (Command shims)

The command shims (`FtcLibCommandAction` / `SolversLibCommandAction`) **do not consult
`Command.getRequirements()`** and provide **no resource arbitration**. FTCLib/SolversLib's
`CommandScheduler` uses `getRequirements()` to guarantee that two commands needing the same
subsystem never run at once; TickTree is **not** a scheduler and deliberately does not replicate
that. Consequences a team must understand:

- If a subsystem is driven **both** through TickTree (a wrapped `Command`) **and** through the
  `CommandScheduler` elsewhere on the robot, nothing prevents both from commanding the same
  actuator in the same loop.
- If the same hardware is wrapped in **two different TickTree leaves** that can be active
  simultaneously (e.g. under a `Parallel`), nothing prevents both from driving it.

**Rule for teams:** drive any given subsystem **entirely through `CommandScheduler` OR entirely
through TickTree, never both.** Within TickTree, express mutual exclusion structurally — put the
competing behaviors under a `Selector`/`ReactiveSelector` so only one is active at a time. This
limitation is surfaced in the shim Javadoc and gets a prominent warning callout in the docs
(core-concepts + node-reference).

---

## 10. Testing Strategy & Quality Bar

### 10.1 The central testing primitive: scripted mock leaves

Testing a tick-based system means asserting a **sequence** of outcomes, not one call. The key
primitive is a **`MockAction`** (and `MockCondition`) that:
- returns a **scripted sequence** of statuses (e.g. `RUNNING, RUNNING, SUCCESS`);
- **counts** how many times it was ticked;
- records whether/when `onStart` and `onHalt` were called;
- optionally records the tick order relative to siblings.

With this, tests read as: "tick the tree three times; assert the mock was ticked 3×, returned
RUNNING twice then SUCCESS, and was never halted." This mirrors how BehaviorTree.CPP tests its
async actions.

### 10.2 JUnit 5 structure

- **`@Nested`** classes group scenarios per node type ("`SequenceTests` › `WithMemory` ›
  `resumes at running child`").
- **`@ParameterizedTest` + `@MethodSource`** drive the **composite policy matrix** — one
  parameterized test over {Sequence, Selector} × {memory, reactive} × {child status
  sequences}, and over the Parallel success/failure policy grid (§6.2). This is where
  parameterization pays off enormously: the policy matrix is exactly a table.
- **Fluent assertions** — a small `assertThat(status).isRunning()` / custom AssertJ conditions,
  plus `assertAll(...)` for multi-fact tick assertions.
- **`FakeClock` implementing `TimeSource`** — every time-based decorator test injects a fake
  clock and advances it explicitly; **no test ever sleeps** (pitfall #6 payoff). Deterministic
  and fast.
- **Property-based tests with jqwik** for invariants that should hold over *arbitrary* trees /
  status sequences:
  - "a `halt()`ed tree resets all node state" (re-ticking behaves as a fresh activation);
  - "`Sequence` returns SUCCESS iff all children returned SUCCESS";
  - "`Selector` returns SUCCESS iff at least one child returned SUCCESS";
  - "no node is ticked after it returned a terminal status without an intervening `onEnter`";
  - "every preemption calls `onHalt` on exactly the previously-running leaf/leaves."

### 10.3 Invariant checklist (the test rubric)

- [ ] Tick determinism (same inputs → same outputs).
- [ ] Status propagation correct for **every** composite policy combination (matrix).
- [ ] Memory composites resume at the RUNNING child; reactive composites re-evaluate from the
      top and **halt** the abandoned child.
- [ ] `halt()` resets state and calls `onHalt` on **exactly** the running leaf/leaves (not
      idle ones, not more than once).
- [ ] No side-effect leakage across ticks (`onStart` fires once per activation).
- [ ] Blackboard read/write correctness and **type safety** (wrong-type access is a compile
      error; runtime absence handled).
- [ ] Every decorator's precise semantics (Inverter, Repeat, Retry, Timeout, Cooldown, Guard,
      RunOnce, RateLimit, Delay) including their halt behavior.
- [ ] Guard/precondition flip mid-RUNNING halts the child (observer-abort).
- [ ] Parallel terminal decision halts all still-running children.
- [ ] **Zero steady-state allocation** on the tick path (allocation-counting test, §7.3).

### 10.4 BehaviorTree.CPP as a test-suite reference

BehaviorTree.CPP's `tests/` directory (gtest-based) is organized roughly per-node-type
(sequence/fallback/parallel/decorator test files), plus dedicated async-action tests (the
historically-named coroutine action tests) and XML-parsing tests. Transferable structure for
TickTree: **one test class per node type**, a **shared mock-leaf toolkit**, and a dedicated
**preemption/halt test class** (our analog of their async-action tests — the hardest area). We
skip their XML-parsing tests entirely (no XML — §3.2). *(py_trees similarly has per-behaviour
and composite test modules; same lesson.)* **`[UNVERIFIED — needs manual confirmation]`**: exact
current file organization of both suites — confirm by browsing the repos when writing tests.

### 10.5 CI and coverage bar

- **GitHub Actions**: on push/PR, run `./gradlew build` with a **JDK matrix** (build/test on
  JDK 17 emitting Java 8 bytecode via `--release 8`; optionally also verify on JDK 11). The
  bridge module compiles against the `compileOnly` deps resolved from their repos.
- **JaCoCo** coverage report; **coverage bar: ≥ 90% line / ≥ 85% branch on `ticktree-core`.**
  Rationale: the core is pure decision logic with no I/O and no untestable surface, so a high
  bar is both achievable and appropriate — the entire value of the library is that its
  semantics are *correct*, and coverage is the cheapest proxy for "we exercised every branch of
  every composite policy." The **bridge module is exempted from the numeric bar** (its adapters
  need the SDK/robot to exercise meaningfully; smoke-level tests only).
- **Gate PRs on the core bar** once past the initial churn (turn the gate on at ~v0.3, not
  day one, to avoid fighting it during rapid early design).

**Status (Phase 9, Round 14): wired and LIVE.** `ticktree-core`'s `jacocoTestCoverageVerification`
runs as part of `check`/`build`, so both local builds and CI fail if coverage drops below the bar.

**Update (Round 15): the gap is closed — 100.00% line, 100.00% branch, gate passes.** The Round 14
gap (89%/80%) was closed with real, targeted tests, not padding: a dedicated `StatefulActionNode`
test class (the previously-0%-covered `StatefulAction` leaf adapter — the safety-critical path
§6.4 documents), full dogfooding of every `TickTree.*` public factory not yet exercised through the
real API, every constructor's argument-validation guard, and the remaining decorator/composite
branch gaps (external-halt-while-still-running on `Parallel`/`ReactiveComposite`, `Retry`/`Cooldown`
with a genuinely-`RUNNING` child, etc.) identified precisely from the JaCoCo report line-by-line.
Two branches (`MemoryComposite`/`ReactiveComposite`'s `doHalt` null-index guards) were proven
unreachable given `AbstractNode`'s own active-flag invariant and simplified away as dead code
rather than faked with a contrived test — see the Round 15 report for the full reasoning.

---

## 11. Versioning & Release Strategy

- **Semantic Versioning (SemVer 2.0).** `MAJOR.MINOR.PATCH`.
- **0.x during API instability.** In 0.x, MINOR may break the API (documented in release
  notes). Tag every release; JitPack builds from tags (§12).
- **Release cadence:** tag early and often in 0.x (each coherent feature set), so JitPack has
  buildable tags and early adopters can pin a version.
- **Explicit 0.x → 1.0 promotion criteria (all must hold):**
  1. **API frozen** — the fluent builder, `Node`/`Status`/`Blackboard` contracts, and the full
     node catalog (§6.2–6.4) are stable; no known breaking changes planned.
  2. **Full node catalog shipped** — all composites (incl. reactive + parallel policy matrix),
     all v1 decorators (§6.3), both leaf flavors.
  3. **Both bridges shipped and validated on a real robot** — FTCLib and SolversLib Command
     adapters work end-to-end (an actual OpMode ticks a tree and halts cleanly).
  4. **Halt/preemption correctness proven** — the full invariant checklist (§10.3) passes,
     including the allocation and preemption tests.
  5. **Coverage bar met** (≥90% line core).
  6. **Docs complete** — getting-started, full node reference, at least two runnable example
     OpModes (TeleOp arbitration + conditional auto).
  7. **Used in at least one real match / scrimmage** by at least one team (dogfooding — even if
     that's George's own team). "Battle-tested once" is the honesty bar for calling it 1.0.
- **Post-1.0:** breaking changes require MAJOR bump + migration notes; additive nodes are MINOR.

---

## 12. Distribution & Packaging Plan

### 12.1 JitPack (primary, v1)

- **Coordinates:** consumers add `maven { url 'https://jitpack.io' }` and depend on
  `com.github.N0v4ont0p.ticktree:ticktree-core:TAG` and
  `com.github.N0v4ont0p.ticktree:ticktree-ftc:TAG`. (Verified JitPack multi-module rule:
  group = `com.github.User.Repo`, artifact = the module name;
  [JitPack building docs](https://docs.jitpack.io/building/).)
- **`jitpack.yml`** pins the JDK (e.g. `jdk: openjdk17`) so JitPack builds with a known
  toolchain while we emit Java 8 bytecode.
- **`maven-publish` plugin** configured in each module so JitPack finds publishable artifacts;
  JitPack publishes all modules of a multi-module build
  ([JitPack docs](https://docs.jitpack.io/)). For `ticktree-core` (java-library) this is the
  standard `from components.java`; for `ticktree-ftc` (Android library) it uses the AGP release
  variant — `android { publishing { singleVariant('release') } }` plus an `afterEvaluate`
  `release(MavenPublication) { from components.release }` (the shape JitPack actually builds).
- **JitPack + Android (verified Round 4):** JitPack's build image ships the Android SDK with
  `ANDROID_HOME` preset, so an Android library module builds with no extra `jitpack.yml` setup —
  the `jdk: openjdk17` pin is the only requirement (AGP needs JDK 17+)
  ([JitPack Android docs](https://docs.jitpack.io/android/)).
- **Known multi-module gotcha (verified):** consumers of multi-module JitPack projects have hit
  "can't resolve classes" when inter-subproject dependencies aren't declared as `api`
  (JitPack issues [#4922](https://github.com/jitpack/jitpack.io/issues/4922),
  [#3792](https://github.com/jitpack/jitpack.io/issues/3792)). **Mitigation:** `ticktree-ftc`
  depends on `ticktree-core` via **`api`** (not `implementation`) so the core is exposed
  transitively to consumers. Test the JitPack build against a scratch consumer project **before
  announcing** any tag.
- **`compileOnly` non-transitivity (verified, critical to document):** JitPack (and Gradle
  generally) does **not** propagate `compileOnly` deps to consumers. So a team pulling
  `ticktree-ftc` will **not** automatically get FTCLib/SolversLib/SDK — which is exactly what
  we want (they already have their chosen one), **but it must be loudly documented** in the
  README install section, with copy-paste snippets for "using FTCLib" vs "using SolversLib."
- **Pre-tag testing:** JitPack has a "build log" per tag; also test locally with
  `./gradlew publishToMavenLocal` + a scratch consumer before pushing the tag.

### 12.2 Maven Central / Sonatype Central Portal (upgrade path)

- The newer **Sonatype Central Portal** (`central.sonatype.com`) supports self-service
  publishing with a verified namespace. For a solo maintainer on GitHub, the natural namespace
  is **`io.github.n0v4ont0p`** (GitHub-account-based verification), with GPG-signed artifacts,
  published via the Portal API or a Gradle plugin such as `com.vanniktech.maven.publish`.
  **`[UNVERIFIED — needs manual confirmation]`**: exact current Central Portal steps and plugin
  versions as of mid-2026 — verify at publish time.
- **When to switch:** JitPack is the right choice at launch (zero setup, tag-and-go, the FTC
  community already knows how to add the JitPack repo). Switch to (or add) Central when **either**
  (a) adoption is high enough that JitPack's build-on-first-request latency / occasional flakiness
  becomes a real support burden, **or** (b) teams ask for it / a downstream library wants to
  depend on TickTree transitively (Central is more robust for transitive deps and gets free
  `javadoc.io` hosting). Realistic trigger: **post-1.0, if the library gets traction.** Not a
  launch requirement.

### 12.3 Reference cases (how the neighbors publish)

- **FTCLib:** migrated to **Maven Central** (`org.ftclib.ftclib:core:2.1.1`) after Bintray's
  sunset ([FTCLib docs](https://docs.ftclib.org/ftclib/installation)). Precedent that a mature
  FTC lib ends up on Central.
- **SolversLib:** publishes to a **custom Maven repo** (`repo.dairy.foundation`), e.g.
  `org.solverslib:core`, with hosted Javadoc ([SolversLib docs](https://docs.seattlesolvers.com/)).
  Precedent that a self-hosted repo also works.
- **Pedro Pathing:** `com.pedropathing:ftc` on a Maven repo
  ([pedropathing.com](https://pedropathing.com/)). **`[UNVERIFIED]`**: exact host (Central vs.
  custom) — the mvnrepository page 403'd during research; verify.
- **Photon** (bulk-caching / loop-speed library): **`[UNVERIFIED — needs manual confirmation]`**
  — I could not confirm its current publishing host in this session; check its GitHub before
  citing it as a template.
- **Takeaway:** JitPack-at-launch → Maven-Central-when-mature is the well-trodden FTC path.

### 12.4 Javadoc hosting

- JitPack auto-hosts Javadoc at `https://javadoc.jitpack.io/com/github/N0v4ont0p/ticktree/...`.
- If/when on Central, `javadoc.io` hosts it automatically. Either way, Javadoc is published;
  the **prose docs** (§13) are separate and more important for adoption.

---

## 13. Documentation Plan

Docs are not an afterthought — for FTC libraries, **docs quality is the single biggest adoption
driver** (§14). Plan:

### 13.1 Docs-site tooling recommendation: **mkdocs-material**

Comparison for a **solo maintainer of a Java library**:

| Option | Setup cost | Maintenance | Authoring | Search | Verdict |
|---|---|---|---|---|---|
| Plain **Jekyll** (GitHub Pages native) | Low | Low | Markdown, but themes fiddly | Weak (needs plugins) | Serviceable but dated; weak search. |
| **mkdocs-material** | Low | **Low** | **Excellent Markdown**, admonitions, code tabs | **Excellent built-in** | **Recommended.** |
| **Docusaurus** | Medium | Medium (Node/React churn) | MDX (powerful, heavier) | Good | Overkill for a solo Java lib; React maintenance tax. |

**Recommendation: mkdocs-material**, deployed to GitHub Pages via a GitHub Actions workflow.
Rationale: best Markdown ergonomics (code tabs are perfect for "FTCLib vs SolversLib" install
snippets and Java examples), excellent zero-config search, low maintenance (Python + a config
file, no JS build churn), and it's the de-facto standard for exactly this kind of developer
docs. It matches what the successful FTC libs use (Road Runner and Pedro both run polished docs
sites; SolversLib uses GitBook — mkdocs-material gives comparable polish self-hosted and free).

### 13.2 Information architecture

- **Landing / "Why TickTree"** — the §2 problem statement, condensed; the "which behavior
  now?" pitch; the orthogonality-to-Road-Runner/Pedro/FTCLib one-liner.
- **Getting Started (≤10 minutes)** — add the dependency (FTCLib *and* SolversLib snippets),
  build a 5-node tree, tick it in an OpMode, see it work. This page is the highest-leverage
  artifact in the whole project (§14).
- **Core Concepts** — tick semantics, Status, memory vs. reactive (with the decision table),
  halt/preemption (with the endgame-park example).
- **Node Reference** — one entry per node with a **fixed format**: name, signature, precise
  semantics, halt behavior, a minimal example, common mistakes. (Consistency here is what makes
  a reference trustworthy.)
- **Cookbook** — runnable recipes: "auto-score that yields to the driver," "conditional
  autonomous," "endgame preemption," "retry with timeout," "wrap a Road Runner trajectory as a
  leaf," "wrap an FTCLib/SolversLib Command."
- **Bridge guide** — FTCLib vs SolversLib adapters; the OpMode runner; telemetry.
- **Testing your tree** — how to use the mock leaves + FakeClock to unit-test *your* strategy
  off-robot (a differentiator no other FTC lib offers).
- **Migrating from an FSM / if-else** — meets teams where they are.

### 13.3 README structure

Badge row (JitPack version, license, CI, docs link) → one-sentence pitch → 30-second install →
20-line "hello tree" example → link to full docs → orthogonality note → contributing/license.
The README must let a skeptical student see a working tree in under a minute of reading.

---

## 14. Go-To-Market / Adoption Plan

### 14.1 What actually drove adoption for the libraries that won (evidence-based)

- **Road Runner** (`acmerobotics/road-runner`, by Ryan Brott) became a de-facto standard on the
  back of: a **turnkey quickstart repo** (a full Android Studio project with Road Runner + FTC
  Dashboard + tuning OpModes preinstalled), an **exceptional tuning guide** (the community
  `learnroadrunner.com` and later official `rr.brott.dev` docs), and tight **FTC Dashboard**
  integration for live tuning/visualization
  ([road-runner-quickstart](https://github.com/acmerobotics/road-runner-quickstart),
  [learnroadrunner.com](https://learnroadrunner.com/), [rr.brott.dev](https://rr.brott.dev/)).
  The lesson: **the quickstart + the tuning docs were the product** as much as the library.
- **Pedro Pathing** (FTC team 10158) grew as a Road Runner *alternative* by attacking Road
  Runner's pain points: **easier tuning, a visual path generator/visualizer, strong docs, and
  an active Discord support presence**, plus a clean quickstart
  ([pedropathing.com](https://pedropathing.com/), [GitHub](https://github.com/Pedro-Pathing)).
  The lesson: **a newcomer wins by being easier to get started with and better supported**, not
  by having more features.
- **Common thread across Road Runner, Pedro, FTCLib, SolversLib:** (1) a **copy-paste-runnable
  starting point**, (2) **docs a student can follow alone**, (3) **a responsive community
  channel** (Discord / Chief Delphi), (4) **visible use/endorsement by respected teams**, and
  (5) **integration with the tools teams already use** (FTC Dashboard).

**`[UNVERIFIED — needs manual confirmation]`**: precise adoption timelines and the specific
Discord/Chief-Delphi threads that catalyzed each library — the workstream that would have nailed
these dates was interrupted. The *drivers* above are well-supported by the docs/repos I did
verify; the *dates* should be confirmed before quoting them publicly.

### 14.2 TickTree's tactical GTM (specific, not "post on Discord")

1. **Ship the quickstart, not just the jar.** A `ticktree-quickstart` repo: a full FTC project
   with TickTree preinstalled and **two working example OpModes** (TeleOp arbitration +
   conditional auto) that a team can clone and run *today*. This is the Road Runner lesson
   applied directly. **Highest priority GTM artifact.**
2. **Docs a lone student can follow** (mkdocs-material, §13) — the ≤10-minute getting-started is
   the make-or-break page.
3. **Lead with the unique differentiator no other FTC lib has: off-robot unit testing.** "Write
   your match strategy and *test it on your laptop with no robot*." This is a genuinely novel
   pitch in FTC and should headline the launch.
4. **Own the "FTC behavior tree" search term** (helps regardless of the §5 naming decision).
5. **Chief Delphi launch thread + FTC Discord presence.** A well-written CD thread with the
   problem framing (§2), a GIF/video of the endgame-preemption example, and the quickstart link;
   then be responsive to questions. (This is where FTC library discovery actually happens.)
6. **Get one respected team to dogfood it** (starting with George's own team) and show a real
   match clip. Visible use by a competitive team is the strongest social proof (Pedro lesson).
7. **A short demo video** of a tree preempting cleanly (driver override, endgame park) — the
   "why this is better than my if-else" moment in 60 seconds.

### 14.3 Launch timing relative to the 2026-2027 season

The 2026-2027 FTC season kicks off **September 12, 2026** (per the brief). FTC season rhythm:
kickoff (Sept) → league/qualifiers (Nov–Jan) → regional/state championships (Feb–Mar) → World
Championship (April). Teams are **most experimental in preseason and early season** and
**freeze code by championships.**

**Recommended timeline:**
- **Now → early Sept 2026 (preseason):** build to a solid **0.x**, ship the quickstart and
  docs, do a **soft launch** (a "feedback wanted" CD post) to get a few teams kicking the tires
  during the low-stakes off-season. Iterate the API based on real use *before* it's frozen.
- **At / just before kickoff (Sept 12, 2026):** the **v1.0 push** — polished docs, the demo
  video, the main Chief Delphi launch thread, Discord announcement. This is when the largest
  number of teams are choosing their season's tooling and are open to adopting. Landing v1.0
  right as build season starts is the strategically ideal window.
- **Sept–Nov (early season):** heavy support responsiveness; fix rough edges fast; collect
  example trees from early adopters for the cookbook.
- **Avoid:** launching *for the first time* mid-championship-season (Feb–Mar) — teams have
  frozen their code and won't adopt a new decision framework weeks before regionals.

**Rationale for a preseason soft launch + kickoff 1.0:** the worst outcome is freezing the API
at 1.0 *before* real teams have stressed it, then discovering the ergonomics are wrong once
they can't easily change. The soft-launch window buys real-world API validation at low stakes;
the kickoff window buys maximum adoption attention. This mirrors how Road Runner and Pedro
matured docs/API in lower-stakes periods before big seasonal adoption waves.

---

## 15. Risk Register

| # | Risk | Type | Likelihood | Impact | Mitigation |
|---|---|---|---|---|---|
| R1 | **Halt/preemption bug leaves actuators running** (motors don't stop on preempt/stop). | Technical (safety) | Med | **High** | Halt is a first-class contract (§6.6); dedicated preemption test class; `onHalt` mandatory on actuator-owning actions; OpMode runner auto-halts on stop (§7.4). |
| R2 | **GC jitter from per-tick allocation** causes loop-time spikes on the 1 GB Control Hub. | Technical (perf) | Med | Med | Build-once/zero-alloc-tick contract (§7.3); allocation-counting CI test; no per-tick lambdas/boxing/iterators. |
| R3 | **Wrong default bridge target** (FTCLib vs SolversLib) alienates half the audience. | Adoption | Med | Med | Support **both** via one neutral adapter; `compileOnly` so neither is forced; ship install snippets for both (§9, §12.1). Confirm community trend (§19). |
| R4 | **Low name recognition early on** — a new name nobody has heard of yet. (The Round 1 git-branching SEO risk is *resolved* by choosing the distinctive, searchable name "TickTree" — §5.) | Adoption | Low-Med | Low-Med | Own the "FTC behavior tree" search phrase in docs; consistent branding; the quickstart + demo-video GTM (§14) builds recognition. |
| R5 | **Nobody adopts it** — teams stick with if-else/FSM. | Adoption | Med | High | Killer quickstart + off-robot-testing differentiator + demo video + respected-team dogfood (§14). |
| R6 | **Solo maintainer bandwidth** — support/maintenance overwhelms one person, especially in-season. | Maintenance | Med | Med | Keep scope tight (no XML/GUI in v1, §16); excellent docs to deflect support load; realistic cadence; MIT license invites contributors. |
| R7 | **API frozen too early**, ergonomics turn out wrong post-1.0. | Technical/adoption | Med | Med | Preseason soft-launch to validate API before 1.0 (§14.3); explicit 1.0 criteria incl. real-match use (§11). |
| R8 | **FTC SDK / FTCLib / SolversLib breaking change** across seasons breaks the bridge. | Technical (external) | Med | Low-Med | `compileOnly` isolates the surface; core is SDK-free so most of the library is immune; bridge is thin and easy to patch per season. |
| R9 | **JitPack multi-module / compileOnly resolution surprises** for consumers. | Distribution | Med | Med | `api` dependency on core; test against a scratch consumer before every announced tag; document compileOnly non-transitivity loudly (§12.1). |
| R10 | **Blackboard type-safety or memory/reactive misuse** by users → subtle bugs blamed on the lib. | Adoption/quality | Med | Low-Med | Typed keys (§6.5); named memory/reactive nodes + decision table (§6.2); "common mistakes" in every node-reference entry (§13). |

---

## 16. Alternatives Considered & Rejected

- **Build on an existing Java BT library (gdx-ai, jbt) instead of writing our own.** Rejected.
  gdx-ai's BT module (`com.badlogic.gdx.ai.btree`) is coupled to the libGDX game ecosystem and
  its lifecycle/allocation model isn't tuned for a 1 GB Android robot controller ticked from
  `OpMode.loop()`; jbt and small implementations are game-character-oriented, unmaintained, and
  not off-robot-test-designed for FTC. None gives us the **FTC-specific halt/OpMode integration,
  the zero-alloc tick contract, or the FTCLib/SolversLib bridge** — which are the entire point.
  Writing a small, focused core (a few hundred lines) that we fully control is cheaper than
  bending a foreign library to FTC's constraints, and it keeps the dependency graph clean
  (core depends on *nothing*). ([gdx-ai](https://github.com/libgdx/gdx-ai/wiki/Behavior-Trees),
  [jbt](https://github.com/gaia-ucm/jbt).)
- **XML/JSON tree-definition format for v1.** Rejected for v1 (§3.2). Pushes type errors to
  runtime-on-the-field, adds a stringly-typed seam, and only pays off with a visual editor we
  won't build yet. The FTC author *is* the programmer; a code-first fluent builder gives
  compile-time safety and better ergonomics. **Deferred, not forbidden** — a text/visual format
  is a plausible post-1.0 direction if demand appears.
- **A GUI tree editor for v1.** Rejected. Enormous scope (BehaviorTree.CPP needs the separate
  Groot2 app for this), wrong sequencing (build/prove the engine first), and unnecessary when
  trees are authored in code. Candidate for a much later version, gated on real demand.
- **Just extend FTCLib's / SolversLib's `CommandScheduler` instead of a new abstraction.**
  Rejected as the *core*, embraced as a *bridge*. The command scheduler is **scripted
  composition with per-command interruption**, not **hierarchical reactive arbitration with
  priority-based preemption** (§4.2). Retrofitting reactive-selector/guard semantics onto the
  scheduler would fight its design and would drag the whole library into a hard SDK dependency
  (killing off-robot testability). Instead, TickTree stays SDK-free at the core and **wraps**
  FTCLib/SolversLib Commands as leaves (§9) — teams keep their subsystems/commands and gain an
  arbitration layer above them. Best of both.
- **Event-driven ticking (Unreal-style) instead of polled.** Rejected (§3.4). FTC's `loop()` is
  already a polling loop; a polled BT ticked once per loop is simpler, matches the platform, and
  gets reactivity for free. Event-driven adds machinery with no FTC payoff.
- **Full BehaviorTree.CPP-style port remapping for the blackboard.** Deferred (§6.5). Typed keys
  + constructor-injected subtrees cover the real need in a code-first API without the
  indirection.

---

## 17. Glossary of Terms

- **Behavior Tree (BT):** a rooted tree that structures switching among tasks; ticked from the
  root, each node returns Success/Failure/Running.
- **Tick:** the signal propagated from the root each cycle that causes nodes to execute; in FTC,
  once per `OpMode.loop()`.
- **Status:** the value a node returns from a tick — `SUCCESS`, `FAILURE`, or `RUNNING`.
- **Composite / Control node:** a node with multiple children that arbitrates among them
  (Sequence, Selector/Fallback, Parallel).
- **Sequence:** succeeds only if all children succeed (logical AND over children).
- **Selector / Fallback:** succeeds if any child succeeds (logical OR over children).
- **Parallel:** ticks all children each tick; arbitrates on success/failure thresholds.
- **Memory (composite):** remembers and resumes at the previously-RUNNING child.
- **Reactive (composite):** re-evaluates from the top every tick; enables preemption.
- **Decorator:** a single-child node that modifies its child's status/timing/execution
  (Inverter, Timeout, Guard, …).
- **Leaf:** a node with no children — an **Action** (does work) or **Condition** (tests state).
- **Guard / Precondition:** a decorator that only runs its child while a condition holds; the
  reactive-preemption primitive (game-AI "observer abort").
- **Blackboard:** the tree's shared, typed key-value memory.
- **Halt / Preemption:** stopping a currently-RUNNING branch cleanly (actuators stopped) when a
  higher-priority branch takes over or the tree is stopped.
- **onStart / onRunning / onHalt:** the stateful-action lifecycle (start once, run each tick,
  stop on preempt).
- **TimeSource / Clock:** injected time abstraction so time-based nodes are testable with a fake
  clock.
- **Bridge / neutral adapter:** the layer mapping FTCLib/SolversLib Commands onto TickTree's
  functional leaf interfaces without making them hard dependencies.
- **compileOnly:** a Gradle dependency scope — needed to compile, not shipped/forced at runtime,
  not transitive to consumers.
- **OpMode / LinearOpMode:** the FTC SDK's program lifecycle types.
- **Control Hub:** the REV robot controller (RK3328 quad A53, 1 GB RAM, Android 7.1).
- **FTCLib / SolversLib:** command-based FTC frameworks (SolversLib is a maintained FTCLib fork).
- **Road Runner / Pedro Pathing:** FTC motion/path-following libraries (orthogonal to TickTree).

---

## 18. Phase-by-Phase Execution Roadmap

Each phase lists **objective**, an **atomic requirements checklist** (specific, testable),
**acceptance criteria** (self-verifiable by a future session), and **dependencies**. This is
written to be used as an eval rubric, not a loose TODO.

### Phase 0 — Decisions & Repo Bootstrap
**Objective:** lock the open decisions and create an empty, correctly-configured multi-module
repo. **Depends on:** George's §19 sign-off.
**Requirements checklist:**
- [ ] Final name chosen (§5); repo created at `github.com/N0v4ont0p/<name>`.
- [ ] License file = MIT with correct author/year.
- [ ] Root Gradle multi-module skeleton (`settings.gradle` includes `-core` and `-ftc`).
- [ ] `-core` `build.gradle`: `java-library`, `--release 8`, JUnit5 + jqwik + AssertJ test deps,
      **no** Android/SDK deps.
- [ ] `-ftc` `build.gradle`: **`com.android.library`** (AAR deps require AGP — resolved Round 4),
      `api project(':ticktree-core')`, `compileOnly` FTCLib + SolversLib + FTC SDK (all AARs).
- [ ] `jitpack.yml` with JDK pinned (openjdk17 — AGP needs 17+).
- [ ] CI workflow: build on Temurin 17 **+ Android SDK setup** (`android-actions/setup-android`).
**Acceptance criteria (met Round 2 bootstrap + Round 4 fix):** `./gradlew build` succeeds on a
clean checkout producing `ticktree-core-*.jar` and `ticktree-ftc-*.aar`; CI green; `-core` has zero
non-test dependencies (`./gradlew :ticktree-core:dependencies`); `-ftc` resolves FTCLib/SolversLib/
SDK on `releaseCompileClasspath` but **not** on `releaseRuntimeClasspath` (compileOnly).

### Phase 1 — Core Node Model & Status
**Objective:** the type foundation. **Depends on:** Phase 0.
**Requirements checklist:**
- [ ] `Status` enum {SUCCESS, FAILURE, RUNNING}.
- [ ] `Node` interface with `onEnter/tick/halt/name` contract (§6.1).
- [ ] `Condition` and `Action` subtypes; `Condition` cannot return RUNNING (enforced).
- [ ] `StatefulAction` interface (`onStart/onRunning/onHalt`).
- [ ] `BehaviorTree` wrapper with `tick()` / `halt()` entry points.
**Acceptance criteria:** unit tests prove the contract invariants for a trivial single-leaf tree
(onEnter fires once per activation; halt resets; Condition returning RUNNING is rejected).

### Phase 2 — Composites (full policy matrix)
**Objective:** Sequence/Selector (memory + reactive) and Parallel (policy matrix). **Depends on:**
Phase 1.
**Requirements checklist:**
- [ ] `sequence`, `reactiveSequence`, `selector`, `reactiveSelector` with exact §6.2 semantics.
- [ ] Reactive variants **halt** the abandoned child on preemption.
- [ ] `parallel(successPolicy, failurePolicy, …)` covering all four policy combinations;
      terminal decision halts remaining RUNNING children.
- [ ] Array-backed children, index-based traversal (no iterator alloc).
**Acceptance criteria:** `@ParameterizedTest` matrix over {Sequence,Selector}×{memory,reactive}×
{status sequences} passes; Parallel policy grid passes; a preemption test proves the abandoned
child's `onHalt` fires exactly once.

### Phase 3 — Decorators
**Objective:** full v1 decorator catalog (§6.3). **Depends on:** Phase 1 (Phase 2 for guard-in-tree
tests).
**Requirements checklist:**
- [ ] All decorators in the §6.3 table implemented with stated semantics **and** halt behavior.
- [ ] All time-based decorators take an injected `TimeSource`; none calls `System.nanoTime()`
      directly.
- [ ] `guard`/`precondition` halts its child when the condition flips false mid-RUNNING.
**Acceptance criteria:** per-decorator tests pass, including `FakeClock`-driven Timeout/Cooldown/
Delay/RateLimit with **no sleeping**; guard-flip preemption test passes.

### Phase 4 — Blackboard & TimeSource
**Objective:** typed shared state + clock abstraction. **Depends on:** Phase 1.
**Requirements checklist:**
- [ ] `Key<T>` typed handles; `Blackboard` get/set/has/getOrDefault; no raw `Object` map in the
      public API.
- [ ] `TimeSource` interface + `SystemTimeSource` (nanos) + test `FakeClock`.
- [ ] Optional read/write access declaration for introspection.
**Acceptance criteria:** type-safety test (wrong-type access is a compile error — verified via a
compile-fail test or documented negative example); blackboard read/write correctness tests pass;
no allocation on repeated `set` of an existing key (allocation test).

### Phase 5 — Fluent Builder & Introspection
**Objective:** the authoring API + telemetry. **Depends on:** Phases 1-4.
**Requirements checklist:**
- [ ] `TickTree.tree(name)` fluent builder producing an immutable `BehaviorTree`.
- [ ] Build-time structural validation (decorator-without-child is a build error, etc.).
- [ ] `TreeVisitor` + `NodeSnapshot`; active-path status line; zero-cost when no visitor attached.
**Acceptance criteria:** the two §6.7 example trees build and tick correctly in tests; an
introspection test renders the active path; an allocation test proves zero steady-state tick
allocation with introspection **off**.

### Phase 6 — Allocation & Performance Hardening
**Objective:** prove the §7.3 contract. **Depends on:** Phases 1-5.
**Requirements checklist:**
- [ ] Allocation-counting test harness (e.g. JOL / allocation instrumentation) over a
      representative tree ticked N times.
- [ ] Remove any incidental per-tick allocation found (lambdas, boxing, varargs, iterators).
**Acceptance criteria:** CI test asserts **0 bytes** allocated per steady-state tick of the
reference tree (post-warmup); documented in the README as a guarantee.

### Phase 7 — FTC Bridge (both shims)
**Objective:** FTCLib + SolversLib adapters + OpMode runner. **Depends on:** Phases 1-5.
**Requirements checklist:**
- [ ] `FtcLibCommandAction` and `SolversLibCommandAction` mapping Command lifecycle → StatefulAction
      (§9.2), each a separate class (no shared static reference to either Command type).
- [ ] `OpModeTreeRunner` for iterative `OpMode` and `LinearOpMode`, auto-halting on stop.
- [ ] Gamepad/Telemetry conveniences.
- [ ] Bridge compiles against `compileOnly` FTCLib + SolversLib + SDK (Android library module;
      compileOnly deps confirmed resolvable since Round 4 — revisit `compileSdk` for the live
      season SDK here).
**Acceptance criteria:** bridge compiles with both deps resolved; a smoke test (with a fake
Command) proves the lifecycle mapping incl. `end(true)` on halt; **manual on-robot check**: a
real OpMode ticks a tree and halts cleanly on Stop (recorded as the dogfood milestone).
*Note: `ticktree-ftc` unit tests, if any, run as Android `test` (local JVM) rather than the core's
plain JUnit — its whole purpose is bridging Android-native FTC types, so deep off-robot testing
lives in the core, not here.*

### Phase 8 — Docs, Quickstart & Examples
**Objective:** the adoption artifacts (§13-14). **Depends on:** Phases 1-7.
**Requirements checklist:**
- [ ] mkdocs-material site: landing, ≤10-min getting-started (FTCLib **and** SolversLib snippets),
      core concepts, full node reference (fixed format), cookbook, testing-your-tree, migration.
- [ ] `ticktree-quickstart` repo: full FTC project + two runnable example OpModes.
- [ ] README with badges, 30-second install, hello-tree example.
- [ ] GitHub Actions deploy of docs to GitHub Pages.
- [ ] compileOnly non-transitivity documented loudly.
**Acceptance criteria:** a fresh reader can go from zero to a ticking tree in ≤10 minutes
following only the docs; the quickstart clones and runs; every node in §6 has a reference entry.

### Phase 9 — Release Engineering & 0.x Launch
**Objective:** ship 0.x on JitPack; soft launch. **Depends on:** Phases 1-8.
**Requirements checklist:**
- [ ] `maven-publish` configured; `publishToMavenLocal` verified against a scratch consumer.
- [ ] First tag builds cleanly on JitPack; scratch consumer resolves **both** modules (verify
      the `api`/compileOnly behavior end-to-end).
- [ ] SemVer + release-notes process in place; coverage gate turned on for core.
- [ ] Chief Delphi "feedback wanted" soft-launch post; FTC Discord presence.
**Acceptance criteria:** an external project can add the JitPack repo + `ticktree-core`/`-ftc`
and compile against them; ≥1 external team (or George's team) has ticked a tree from the
published artifact.

### Phase 10 — 1.0 Promotion
**Objective:** freeze and launch 1.0 at/near the Sept 12, 2026 kickoff. **Depends on:** Phases 1-9
+ real-use feedback.
**Requirements checklist:** all §11 1.0 criteria met (API frozen, full catalog, both bridges
validated on-robot, invariant checklist green, coverage bar met, docs complete, used in ≥1 real
match).
**Acceptance criteria:** the §11 checklist is fully checked; `v1.0.0` tagged; launch thread +
demo video published; docs live.

---

## 19. Decisions Log (Round 1 open questions — now resolved)

All Round 1 open questions were resolved by George on 2026-07-08. Recorded here as a decision
log rather than a to-do list.

1. **NAME — ✅ RESOLVED: "TickTree".** Chosen over the Round 1 working name "Branching," which
   had a confirmed git-branching SEO collision and didn't self-describe "behavior tree."
   "TickTree" names exactly what the library is (a tree that is ticked) and is distinctive and
   searchable. Baked into repo (`N0v4ont0p/ticktree`), package
   (`io.github.n0v4ont0p.ticktree`), and JitPack coordinates (`com.github.N0v4ont0p.ticktree`).
   (§5)
2. **FTCLib vs SolversLib docs framing — ✅ RESOLVED (Round 12): lead with SolversLib, FTCLib as
   an equal alternative immediately after.** Both remain equally supported in code (one neutral
   adapter, distinct shim per library). The docs *lead* every getting-started/install snippet with
   **SolversLib first**, with the FTCLib variant shown right after at genuinely equal coverage (not
   a footnote). Reasoning from the evidence gathered: FTCLib core (`org.ftclib.ftclib:core:2.1.1`)
   has not been published since ~2022 (Round 2), while SolversLib is the actively-maintained fork
   (Seattle Solvers, FTC 23511) with ongoing releases and Pedro Pathing integration; Round 7's
   `javap` confirmed both `Command` interfaces are API-compatible in shape but distinct types, so
   leading with the maintained one costs the FTCLib user nothing. The editorial note is stated in
   the getting-started page intro. (§2, §4.2, §9, §13)
3. **License — ✅ CONFIRMED: MIT** (copyright "George Hu", 2026). FTC-standard, contributor-
   friendly. (§12)
4. **Package namespace — ✅ CONFIRMED: `io.github.n0v4ont0p.ticktree`.** GitHub-based reverse-DNS,
   forward-compatible with a future Maven Central move. (§8.3)
5. **JitPack now, Maven Central later — ✅ CONFIRMED.** Launch on JitPack (zero setup, tag-and-go);
   add/move to Central post-1.0 if adoption warrants. No GPG-signing overhead up front. (§12.2)
6. **v1 scope guardrails — ✅ CONFIRMED: no XML tree format, no GUI editor, no blackboard
   port-remapping in v1.** Deferred to keep v1 shippable and correct. (§16)
7. **Coverage bar — ✅ CONFIRMED: ≥90% line / ≥85% branch on core; bridge exempt; gate turned on
   at ~v0.3** (not day one, to avoid fighting it during rapid early design). (§10.5)
8. **Timeline — ✅ CONFIRMED: preseason 0.x soft-launch → v1.0 at the Sept 12, 2026 kickoff.**
   (§14.3)
9. **Remaining `[UNVERIFIED]` external facts (informational, not blockers).** A few facts from
   Round 1 are still tagged inline for later confirmation: exact Control Hub Android point-
   version, precise loop-time distributions, Pedro/Photon publishing hosts, current Sonatype
   Central Portal steps, and the exact FTCLib-vs-SolversLib community trend. None blocks
   Phase 0–6 (pure-core) work; all should be confirmed before the docs (Phase 8) quote them. The
   exact FTCLib/SolversLib/FTC-SDK dependency coordinates were re-verified in Round 2 Step 2 (see
   the build files and the Round 2 report).

---

## 20. Sources & References

**Behavior-tree theory & reference implementations**
- Colledanchise & Ögren, "Behavior Trees in Robotics and AI: An Introduction," arXiv:1709.00084
  (v6, 2022) — https://arxiv.org/pdf/1709.00084
- BehaviorTree.CPP — https://behaviortree.dev/ · https://github.com/BehaviorTree/BehaviorTree.CPP
- awesome-behavior-trees — https://github.com/BehaviorTree/awesome-behavior-trees
- gdx-ai Behavior Trees — https://github.com/libgdx/gdx-ai/wiki/Behavior-Trees
- jbt (Java Behaviour Trees) — https://github.com/gaia-ucm/jbt
- Behavior-tree GitHub topic (Java) — https://github.com/topics/behavior-tree?l=java
- *(py_trees, Unreal BT, Unity Behavior: referenced from general knowledge; the workstream that
  would have deep-linked them was rate-limited — treat specific API claims as `[UNVERIFIED]`.)*

**FTC ecosystem**
- FTC SDK (FtcRobotController) releases (v11.x, DECODE 2025-2026) —
  https://github.com/FIRST-Tech-Challenge/FtcRobotController/releases
- REV Control Hub specs (RK3328 quad A53, 1 GB LPDDR3, Android 7.1) —
  https://docs.revrobotics.com/duo-control/control-system-overview/control-hub-basics
- FTCLib — https://github.com/FTCLib/FTCLib · https://docs.ftclib.org/ftclib/installation
- SolversLib — https://github.com/FTC-23511/SolversLib · https://ftc-23511.github.io/ ·
  https://docs.seattlesolvers.com/
- Road Runner — https://github.com/acmerobotics/road-runner ·
  https://github.com/acmerobotics/road-runner-quickstart · https://rr.brott.dev/ ·
  https://learnroadrunner.com/
- Pedro Pathing — https://pedropathing.com/ · https://github.com/Pedro-Pathing

**Distribution / packaging**
- JitPack docs — https://jitpack.io/ · https://docs.jitpack.io/ · https://docs.jitpack.io/building/
- JitPack multi-module resolution issues — https://github.com/jitpack/jitpack.io/issues/4922 ·
  https://github.com/jitpack/jitpack.io/issues/3792
- Sonatype Central Portal — https://central.sonatype.com/ (steps `[UNVERIFIED]` at mid-2026)

**`[UNVERIFIED — needs manual confirmation]` items** are flagged inline in §3.4, §4.1, §6.6,
§6.8, §7.1, §7.2, §8.4, §10.4, §12.2, §12.3, and §14.1, each with what to check.

*Research note: six parallel research subagents were dispatched (BT prior art, FTC ecosystem,
distribution mechanics, go-to-market, naming, testing patterns); they were interrupted by a
shared session/rate limit mid-run, so the orchestrator re-verified the load-bearing external
facts directly via web search (citations above) and clearly tagged everything it could not
re-confirm. The design/architecture content (§6, §7, §9, §10) is engineering reasoning and does
not depend on the interrupted searches.*
