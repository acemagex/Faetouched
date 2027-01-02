---
title: "Lessons: Suite Builds & Unit Tests"
summary: "Path-scoped engineering traps for suite/ and fixes/ Java builds, JOML math bugs, jar stamps and unit tests. Names the pages for runs, rows and faults."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/**
  - fixes/**
  - tools/headless-test.js
  - tools/suite.js
relates_to:
  - knowledge/lessons/index.md
  - knowledge/guides/testing/headless-server.md
---

# Lessons: Suite Builds & Unit Tests

Loaded automatically when working on `suite/`, `fixes/`, `tools/headless-test.js`, or `tools/suite.js`. More on testing: [Headless Runs & GitHub](headless-runs.md), [Writing Server Rows](server-rows.md), [Stand-Ins, Creatures & Chunks](stand-ins-and-chunks.md), [Shipped Data](shipped-data.md), [Planted Faults](planted-faults.md), [Test Clients](test-clients.md), [Client Scenes](client-scenes.md), [Installs](installs.md).

- **JOML `1.10.5` `Quaterniond.rotationX` is buggy:** Minecraft 1.21.1's bundled JOML `1.10.5` computes a wrong rotation for `Quaterniond.rotationX(angle)` (a quarter turn became a half turn about `x+z`). Use `rotationAxis(angle, 1, 0, 0)` or `rotateX(angle)` (`Quaternionf.rotationX`, `Quaterniond.rotationY`, and `rotationZ` are unaffected). (2026-12-13)
- **Decompiled NeoForge source path:** Untracked decompiled game+NeoForge sources live in the main checkout once built (`suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`), not inside fresh `.tasks/` worktrees until Gradle runs there. Running vanilla classes standalone also requires `fastutil` on the classpath alongside Guava and DataFixerUpper. (2026-12-08, 2026-12-13)
- **Check that Gradle ran before saying tests pass:** `sh ./suite/gradlew ... | tail` on a machine with no JDK 21 on its path stopped with "Cannot find a Java installation" while the command ended with exit 0 (`tail`'s own), and the tests were reported as passed when none had run. Run Gradle through `node tools/suite.js` (it finds Prism's JDK 21) or set `JAVA_HOME` first, keep Gradle's own exit code, and count the results in `build/test-results/`. After a compile error that folder still holds the last run's passes. (2026-12-22)
- **Never build or run mutants beside an active server or open game:** Running Gradle in a worktree while its `--bare` server runs breaks jar reads (`not a zip file`); running builds/mutants while the author's Minecraft client is open competes for CPU/RAM and stalls the game. Check running Java processes (`tools/game-guard.js`) and sequence builds and server runs of one worktree. Build slots (`tools/headless-slots.js`) keep sessions within memory, not off the CPU: rows that time ticks still need the machine to themselves. (2026-12-12, 2026-12-16, 2026-12-22)
- **Source stamp & release ordering:** `suite.js`'s source stamp covers `suite/README.md` (edit it before `suite.js install` so jars stay current). Any edit in `suite/` during a build, pages too, has its jars refused. Before bumping a suite mod version, check open task branches (`git show <branch>:suite/<mod>/gradle.properties`) to avoid version collisions. Never set `notInstalled` on a mod already active in-game (it recycles the installed jar). (2026-12-13)
- **Merge pack data + jar changes atomically:** Do not merge pack data referencing a new suite mod feature onto `main` until the matching suite jar can be installed immediately, or the live instance rejects the new data on next launch. (2026-12-16)
- **Cast the partial tick to `double` before adding it to the game time:** the game hands it out as a `float`, and in Java a `long` plus a `float` is a `float`, even when it is stored in a `double`. From 2^23 ticks (about 5 days of play) the drawing is no longer smooth, and from 2^24 the clock moves in steps of 2. A new test world never shows it. (2026-12-23)
- **Suite tests run in `build/test-run`:** hand folders in from `build.gradle` (`systemProperty`). (2026-12-24)
- **Run a Gradle build in the background when other sessions are active:** it waits for a build slot for up to 4 hours, and two foreground builds hit the 10-minute tool limit in that wait. (2026-12-23)
- **Java calls a diagnostic option nonexistent while it is locked:** `HotSpotDiagnosticMXBean.getVMOption("ReduceAllocationMerges")` throws "does not exist" on Java 25 without `-XX:+UnlockDiagnosticVMOptions`, so that answer does not show the option is missing. (2026-12-23)
- **A build with `CI=true` makes other files than one at home:** ModDevGradle then skips recompiling the game, so `build/moddev/artifacts/` has `neoforge-<version>.jar` and no `-merged.jar`, and rule 5 of `suite.js check` failed on GitHub only (PR 163). A tool that reads Gradle's output is proved by a run on GitHub, not only here. (2026-12-23)
- **Do no work inside `sendSuccess(() -> ...)`:** the game asks for the text only when someone will read it, so with `sendCommandFeedback` off a command that filled its stage in there placed the blocks and left them empty. Do the work first, then build the message. (2026-12-23)
- **A unit test that reads Stint's hammer settings needs the game's registries:** without them it fails with "Not bootstrapped", on GitHub first when nothing is built here. Call `SharedConstants.tryDetectVersion()` and `Bootstrap.bootStrap()` in `@BeforeAll`, with an empty `LoadingModList` before them (Pollard's `ShippedTest`). (2026-12-24)
- **Code pushed without a local compile fails late, on small things:** GitHub is the first to compile it, minutes on, and a run of broken rules started on that commit fails with it. Three of Anneal's pushes did: a missing import, a missing static import, and a record with a part named `wait` (Java also refuses `clone`, `finalize`, `getClass`, `hashCode`, `notify`, `notifyAll` and `toString`). Compare a changed file's names with its imports before the push, and start a mutant run only once the build is green. (2026-12-24)
- **Gradle's green build of a suite mod says nothing about the suite's rules:** Snag's 105 tests passed and its jar flew in the full pack, and GitHub then refused it for naming LWJGL. `node tools/suite.js check` holds the rules, and it had last run before that class came in. Run it on the last jar, before the flight that proves the jar: a class moved for a rule makes another jar. (2026-12-25, 2027-01-01)
- **A unit test that makes a Windows folder link (a junction) takes it away itself in `@AfterEach`:** JUnit cannot delete a `@TempDir` that still holds one, so four tests of Wicket failed with "Failed to close extension context" though every assertion in them had passed. GitHub runs them on Linux with symbolic links and showed nothing: run a test that branches on the system once on Windows too. (2026-12-30)
