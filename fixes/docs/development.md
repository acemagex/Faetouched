---
title: "Faetouched Fixes: Development, Building & Testing"
summary: "How to add, build, check, unit-test, headless-test, update, install, and release-stamp patches in fixes/."
kind: guide
status: active
updated: 2027-01-01
covers:
  - fixes/build.gradle
  - fixes/gradle.properties
  - tools/fixes.js
  - tools/test-fixes.js
depends_on:
  - fixes/docs/architecture.md
relates_to:
  - knowledge/guides/tester-pack.md
---

# Development, Building & Testing

`fixes/` is a standalone Gradle 9.2.1 / ModDevGradle 2.0.149 project targeting **Java 21** and **NeoForge `21.1.265`** (Mojang names, no refmap). All compile-only target mod dependencies resolve from Modrinth Maven, so clean clones and Linux CI build without local Prism jars.

## Adding a Fix

1. Confirm no mod config, KubeJS script, or datapack solves the problem.
2. Inspect the target class in its jar (`node tools/jar.js class <mod> <class>`) and record the exact method descriptor and hook point.
3. If the fix needs target types at compile time, pin the immutable Modrinth version ID from `minecraft/mods/.index/<mod>.pw.toml` as `<mod>_modrinth_version` in `fixes/gradle.properties` and add `compileOnly "maven.modrinth:<slug>:${<mod>_modrinth_version}"` in `fixes/build.gradle`.
   - **Shell jars (nested mods in `META-INF/jars/` or `META-INF/jarjar/`):** Put the shell in a non-transitive configuration and extract the nested jar with `zipTree` (see `c2meShell` in `fixes/build.gradle`).
   - **Mods outside the pack's list:** Name the pin differently (`<mod>_version_id`); `fixes.js check` compares every `*_modrinth_version` with a `.index` file.
   - **No target types needed:** Reference `@Mixin(targets = "...")` as a string and skip adding a Gradle dependency.
4. Add a `Fix` entry to `Fixes.java` (lower_snake_case ID, side, `Map.of("<modid>", List.of("<fml-version>"))`, mixin names relative to `net.faetouched.fixes.mixin`, one-line summary) and place code in `fix/<target>/` and `mixin/<target>/`.
   - Prefer MixinExtras (`@ModifyExpressionValue`, `@WrapOperation`, `@WrapWithCondition`) over `@Redirect`/`@Overwrite`.
   - Prefix handler methods with `faetouched_fixes$`; keep lambdas out of mixin classes (delegate to static helpers in `fix/<target>/`).
   - Where a class has several constructors or methods of one name, write the target with its full descriptor: a bare `method = "<init>"` means only the one that stands first, and the mixin then finds nothing and stops the class (World Preview's `SampleUtils`, 2026-12-31).
   - For mixin-free Mixin extensions, pass `List.of()`, register in `Fixes.WITHOUT_MIXINS`, and install from `FixesMixinPlugin.onLoad`.
   - For exactness-critical speed fixes, add a verify mode (`FixSwitches.verify`, `VerifyCounter`, optional `*VerifyMixin` class) and bit-for-bit unit tests against a copy of the original logic.
5. Document the fix in [runtime-and-ui.md](runtime-and-ui.md), [worldgen-and-c2me.md](worldgen-and-c2me.md), [world-preview.md](world-preview.md), [immersive-portals.md](immersive-portals.md), [item-losses.md](item-losses.md), [small-players.md](small-players.md) or [flywheel-helpers.md](flywheel-helpers.md) and add its row to [status.md](status.md): `FixesListTest` fails for a fix without one.
6. Raise `mod_version` in `fixes/gradle.properties`, and with it the version and the counts of fixes in [index.md](index.md) (its summary too) and [the README](../README.md). Then run `node tools/gen-docs-index.js --write`, since `llms.txt` holds that summary.

## Building & Checking

```bash
node tools/fixes.js check     # Build + JUnit + verify jar metadata, mixin config/classes, source stamp, Modrinth pins
node tools/fixes.js build     # Compile + JUnit only
node tools/fixes.js stamp     # Print current fixes/ git tree hash
node tools/test-fixes.js      # Unit tests for tools/fixes.js
```

- **JDK 21 toolchain:** `tools/fixes.js` requires an exact JDK 21 with `javac` (passing over Java 25 runtime installations). Override with `--java <jdk21-dir>`.
- **Source stamp (`Faetouched-Source-Tree`):** Computed via a temporary git index seeded from `HEAD` (preserving `gradlew`'s `100755` mode on Windows; mark any new executable with `git update-index --chmod=+x`). `tools/testpack.js build` refuses to ship a jar whose stamp does not match `<ref>:fixes`.
- **Gradle wrapper:** `gradle-wrapper.jar` is one of Gradle's own (its SHA-256 stands under "Wrapper JAR" on [Gradle's page of checksums](https://gradle.org/release-checksums/), looked up on 2026-12-30). After a `gradlew wrapper` update compare the jar with that entry. The checksum in `gradle-wrapper.properties` is another file's, the distribution's, and Gradle compares that one itself.

## Testing Patterns

- **Headless server:** Run from a worktree against the main mods folder with `--drop-mod faetouched_fixes --extra-mod fixes/build/libs/faetouched_fixes-<ver>.jar` and inspect `logs/latest.log` for `Fix <id> armed` and `Applied <mixin> to <class>`. Toggle A/B runs with `-Dfaetouched.fixes.<id>=false` or `-Dfaetouched.fixes.<id>.verify=true`.
- **Every new mixin on a small server first:** `node tools/headless-test.js run --bare --extra-mod <jar>...` with Fixes, the target mods and what they need (`node prototypes/truly-tiny/needs.js <folder>` names what is missing). Mixins of both sides are applied there within a minute. No unit test and no `fixes.js check` sees one that finds nothing; a client does, after its wait for the whole computer. With Forgified Fabric API among the jars the run ends with "FAIL Only the given mods are loaded": its modules lie in `META-INF/jars/`, which the tool does not count. Judge such a run by its other rows and the log.
- **Mixin bytecode export:** Pass `--jvm-prop mixin.debug.export=true` to inspect Mixin's transformed classes in `.mixin.out/class/` with `javap`.
- **A fix whose effect is drawn for a player** can be measured on a server too: a probe command behind its own debug switch calls the target's own code and compares what was drawn with what then really comes. It needs a control that must come out worse, from the same jar, and the same Java for both runs (`--java`; the tool takes the instance's, which changes). `unium_dt_preview` is the example.
- **Unit tests vs. Minecraft bootstrap:** Plain helpers using `WorldgenRandom`/`Mth` unit-test cleanly, while loading density functions or registry-backed classes crashes without FML bootstrap (`LoadingModList.get() == null`). Test against standalone copies or generic interfaces (`IdentityMemo<K>`, `CellularCellsTest`, `CellularOpenClTest`).
- **Lost items:** the same mod shows mods deleting items with `-Dfaetouched.loss` ([item-losses.md](item-losses.md)).
- **Fault injection:** `gradlew faultJar` builds `build/faultmod/faetouched_faults.jar` (`src/faultmod/`), a mod for test servers only. It counts what the registries hold of what Create's list was asked to take (`RACE` lines, no use of that list or of Fixes), and `-Dfaetouched.fault` names a fault: `race` (two threads about to write to the list wait up to 1 ms for each other, so the loss that is rare by chance comes in nearly every start), `absent` (one entry is never registered), `tail` (all from one on), `broken` (a tail whose repair fails), `lost` (an item vanishes after the early check, when its holder is next asked: the game must crash, with a record; items Create reaches through their blocks never set it off) or `quiet` (it vanishes there and nothing asks: `checkAll` must stop the start). `-Dfaetouched.fault.item` and `-Dfaetouched.fault.kind` pick the entry: try `create:brown_toolbox`, whose block asks for its item early, and a kind that crashes nothing, such as `minecraft:menu`. `-Dfaetouched.fault.stop=true` ends the game after the count, for many starts in a row. Run it with `headless-test.js run --bare --extra-mod <create> --extra-mod <createdeco> --extra-mod <faults> --jvm-prop faetouched.fault=race`, with and without Fixes, and with `--jvm-prop faetouched.fixes.registrate_table_lock=false`. Never install it.
- **Thread races:** Show with multi-threaded JUnit tests that the lock closes the race, with an unlocked control and one build without the lock. That proves the lock, not that this race was what a player met (`PersistentDataLockTest`, `PacketQueueTest`). Keep raced `HashMap` sizes small (~200 keys/thread) so unlocked controls drop entries instead of spinning indefinitely in tree buckets.
- **A mixin's place without a game:** `HelperThreadsTest` loads the target class anew with ASM, puts the mixin's calls where its annotations name them, and runs the target's own threads; one test holds those names against the jar.
- **Java 25 & Rhino scripts:** C2ME OpenCL tests require `--java <java25>`; C2ME writes the OpenCL code that it generates to `cache/c2me-dfc/cl/`. In KubeJS test scripts catching Java exceptions raised inside Rhino reflection, use `try`/`finally` with a completion flag and `return` in `finally` (Rhino's `catch` only sees JS/ECMA/evaluator errors).
- **Client checks:** Confirm `Applied <mixin> to <class>` in `latest.log` with zero mixin warnings once the target loads.

## Updating Target Mods & Installing

When a target mod updates, `FixGate` logs `Fix <id> skipped (<mod> <ver> is not a tested version)` and disables the fix safely. Re-audit the new jar, update mixins if needed, add the version to `Fixes.java`, and bump `mod_version` in `fixes/gradle.properties`. Then see the fix applied before the pull request is merged (`Applied <mixin> to <class>`): a client fix in a game, any other in a server run.

After merging to `main` (in the main instance folder, with the game closed):

```bash
node tools/fixes.js check
node tools/fixes.js install
```

`install` recycles the previous jar, copies the stamped jar to `minecraft/mods/`, and reruns `tools/modlist.ps1` and `tools/mod-meta.ps1`. Commit the updated `reference/modlist.csv` and `reference/mod-meta.json` through a pull request of their own (and rebuild `tools/testpack.js` when publishing a tester release).

## Sources

- [tools/fixes.js](../../tools/fixes.js), [fixes/build.gradle](../build.gradle), archived playbook [faetouched-fixes-playbook.md](../../knowledge/archive/fixes-v1/faetouched-fixes-playbook.md).
