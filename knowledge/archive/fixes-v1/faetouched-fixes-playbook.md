---
type: Playbook
title: Faetouched Fixes
description: How to add a fix to the pack's own NeoForge mod, build and check it, test it headless and in game, install it, re-test after a target mod updates, and ship it in the tester pack.
tags: [java, mixin, compat, tooling]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T05:11:06Z }
files: [../../fixes/, ../../tools/fixes.js, ../../tools/test-fixes.js, ../../tools/headless-test.js, ../../tools/testpack.js]
---

# What it is

`fixes/` is a Gradle project (ModDevGradle 2.0.149, Gradle 9.2.1 through the wrapper, Java 21, NeoForge 21.1.265, Mojang names, no refmap) for the mod `faetouched_fixes`. The rules are in [decision 0017](/decisions/0017-faetouched-fixes.md); the fixes themselves in the [Mod concept](/mods/faetouched_fixes.md).

    fixes/src/main/java/net/faetouched/fixes/
      FaetouchedFixes.java        @Mod: logs how many fixes are armed
      core/                       Fix (record), Fixes (the list), FixesConfig (toggles), FixGate (the rules), FixesMixinPlugin
      fix/<target>/               a fix's plain classes (may use Minecraft and the target's classes; fix/signature/: Mixin's own output)
      mixin/<target>/             its mixins (Mixin forbids referring to these classes directly)
    fixes/src/main/resources/faetouched_fixes.mixins.json   lists no mixins: the plugin does

# Adding a fix

1. Confirm no config, KubeJS script or datapack can do it.
2. Read the target in its jar (`node tools/jar.js class <mod> <class>`, or javap) and write down the exact method, descriptor and call to hook.
3. Add the target as `compileOnly "maven.modrinth:<slug>:<version id>"` in `fixes/build.gradle`, the version id in `gradle.properties` (from `minecraft/mods/.index/<mod>.pw.toml`, `[update.modrinth] version`).
4. Add one `Fix` to `Fixes.java`: id (lower_snake_case, also the toggle key), side, `Map.of("<mod id>", List.of("<version as FML reports it>"))` (the `Found mod file` lines in `latest.log` show it), mixin class names relative to `net.faetouched.fixes.mixin`, one line of description. Put the classes in `fix/<target>/` and `mixin/<target>/`.
   A mod that ships as a shell jar with the real mod nested in `META-INF/jarjar/` (Sodium) gives no classes that way: put the shell in its own configuration and compile against the nested jar extracted from it with `zipTree` (see `sodiumShell` in `build.gradle`). When the fix needs none of the target's types, name the target as a string (`@Mixin(targets = "...")`) and skip the dependency (CreateBetterFps).
5. Mixins: prefer MixinExtras (`@ModifyExpressionValue`, `@WrapOperation`, `@WrapWithCondition`) over `@Redirect` and `@Overwrite`; give handlers a `faetouched_fixes$` prefix; never import Minecraft or target classes into `core/`.
6. Add a section for it to the Mod concept, and a key to the toggles list there.

**A fix with no mixin class** (B-233's `mixin_signature_repair`, which mends what Mixin itself writes): give it `List.of()` for mixins, add it to `Fixes.WITHOUT_MIXINS` (the list test refuses an empty list otherwise), and apply it from `FixesMixinPlugin.onLoad`, which runs once Mixin selects the configs and before it picks its active extensions. A Mixin extension (`IExtension`, added to the transformer's `Extensions`, as MixinExtras does) gets `preApply` before a class's mixins and `postApply` after Mixin has written the class's merged signature; a config plugin's own `postApply` comes before that write, so it cannot see or change the signature.

**Seeing what Mixin wrote:** `--jvm-prop mixin.debug.export=true` makes Mixin write every class it transforms to the server's `.mixin.out/class/` (a bare run: `<scratch>/slots/bare/server/`; copy it out before the next run in that slot). Compare one with the original from its jar with javap. With the repair armed, the export shows the mended signature (Mixin exports after the extensions' `postApply`).

**Code that only measures** (B-111's lookup counter, `577e6b7b`) is no fix and is not merged: it lives on its task branch for the run and is taken out again, with the commit named where its result is written. Keep no call stacks in its output: they name every mod on them, Streams Reflowing too, whose notice refuses analysis.

**A fix that must be exact** (a speed fix that replaces a computation, B-111): give it a verify mode. Its plain class reads `FixSwitches.verify(FIX_ID)` once into a `static final` and owns a `VerifyCounter`; in verify mode the original still runs and the fix only compares its own answer with it (`VerifyCounter.check`), so one jar gives the old behaviour, the new one and the proof. A mixin that only compares (it runs the original a second time, say) goes in a class of its own whose name ends in `VerifyMixin`: the plugin lists it only when that fix's verify mode is on (`FixGate.activeMixins`), so a normal run pays nothing for it (`litho_parameter_order`). Keep lambdas out of mixin classes (call a static method of the plain class), and test the plain class against a copy of the original's code, bit for bit, with a control that the copy depends on its inputs (`CellularCellsTest`). A plain class that uses Minecraft's own classes can be unit-tested since `build.gradle` gives the test source set the modding dependencies; one that needs registries cannot (make it generic instead, as `IdentityMemo<K>` is).

# Building and checking

    node tools/fixes.js check

builds (`gradlew build`, which runs the JUnit tests in `fixes/src/test/`), then reads the jar: metadata, mixin config, that every mixin source has its class, the source stamp, and the Caelus version id against `.index`. `node tools/fixes.js build` only builds. The script finds a JDK 21 with `javac` (`--java <JDK folder>` overrides; on this machine Prism's `java-runtime-delta`). Exactly 21: the build's toolchain is 21 and Gradle may neither look for nor download another, so since the author moved the instance to Java 25 (2026-12-17) the script passes over `instance.cfg`'s Java and takes the next JDK 21 it finds; given a newer one with `--java`, it refuses and says to pass a JDK 21. `tools/suite.js` uses the same lookup (it imports `findJdk`), for a build with the same toolchain. The tool's own tests: `node tools/test-fixes.js`.

The source stamp is the git tree hash of `fixes/` (ignored build output left out). A jar built before a commit carries the hash `git rev-parse <commit>:fixes` gives after it, so a jar tested in game needs no rebuild once committed unchanged. The temporary index starts from HEAD: on Windows git ignores file modes, so a fresh index recorded `gradlew` as 100644 instead of the committed 100755 and the stamps never matched (found 2026-11-28; `tools/test-fixes.js` covers it). A new executable file must be marked with `git update-index --chmod=+x` before committing; `fixes/.gitattributes` keeps `gradlew` at LF line endings.

The Gradle wrapper: `gradle-wrapper.jar` is the official MDK's (`NeoForgeMDKs/MDK-1.21.1-ModDevGradle`), which is Gradle 8.14.5's wrapper jar by Gradle's published checksum list (`services.gradle.org/versions/all`); Gradle publishes no separate 9.2.1 wrapper jar (that URL answered with a 309-byte page), though it publishes that jar's checksum (`gradle-9.2.1-wrapper.jar.sha256`, `423cb469...e8d9`): check a jar written by a later `gradlew wrapper` run against it. The wrapper downloads the 9.2.1 distribution and checks it against `distributionSha256Sum`. Updating Gradle: `gradlew wrapper --gradle-version <v>`, then pin the new distribution's SHA-256.

# Testing

- **Headless, before merging** (from the task worktree; the server needs no client fixes, but proves the mod loads and the plugin decides):

      node tools/headless-test.js run --mods <main folder>/minecraft/mods --extra-mod fixes/build/libs/faetouched_fixes-1.0.0.jar --flat

  The scratch server's `logs/latest.log` shows `Fix <id> armed|skipped (...)` and `Faetouched Fixes: N of M fixes armed`. A toggle: `--overlay <dir>` with `<dir>/config/faetouched_fixes.properties`, or, since 1.10.0, `--jvm-prop faetouched.fixes.<id>=false` (a Java system property overrides the file either way, so one jar runs both sides of an A/B). `--jvm-prop faetouched.fixes.<id>.verify=true` turns on a fix's verify mode: the log gets `Fix <id> verify MISMATCH ...` for the first ten differences and `Fix <id> verify: N checks, M mismatches` when the server stops. To leave the installed jar out and test the built one, add `--drop-mod faetouched_fixes` (the benchmark's `b111-*` setups do: `prototypes/unium-bench/README.md`).
- **A fix for C2ME's OpenCL add-on** (B-231's `c2me_opencl_lithostitched`): the add-on's classes are Java 25 (class version 69), so a headless run with it needs `--java <a Java 25 java.exe>`; on Java 21 the server stops before loading with `UnsupportedClassVersionError ... ModWrapper` (2026-12-17). The benchmark's `b231-*` setups take `--java` and add the add-on's jar themselves (`prototypes/unium-bench/run.js`). C2ME writes every world's generated OpenCL source to the server's `cache/c2me-dfc/cl/`, which shows what a translator wrote.
- **Unit tests cannot load a density function class:** initializing one bootstraps Minecraft's registries, and NeoForge's bootstrap needs the mod loader (`FeatureFlagLoader`: `LoadingModList.get()` is null; 2026-12-17). Test against a copy of the target's code that uses Minecraft's own helpers that load without it (`WorldgenRandom`, `Mth`), as `CellularCellsTest` and `CellularOpenClTest` do.
- **A thread race** (B-170's `zombieawareness_data_lock`) can't be made to happen in a game or a headless run; it is proven in a JUnit test that repeats the target's calls from many threads, asserts nothing goes wrong with the fix, records the control without it, and a mutant run (the fix taken out by hand, the check run a few times) that must fail the asserting test. Keep the raced map small: at 5,000 or more keys a thread, an unlocked `HashMap` can loop for ever in its tree code, and B-205's first control counted that stuck round as "every packet lost"; at 200 keys a thread it lost entries in 1,899 of 2,000 rounds and never stuck. `PersistentDataLockTest`'s control uses 20,000, and hit its 60 s timeout once in six builds that day, which fails the check: run it again if that test alone fails.
- **A fix whose effect is something drawn for a player** (B-230's far trees in Unium's previews) can still be measured headless: a probe command behind its own debug switch drives the target's code path directly (there Unium's own preview builders, through reflection, since a headless server has no player to ask for previews), captures what the fix drew, lets the real thing happen and compares the two, with a control that must come out worse and a `paint=unium`-style switch for the baseline from the same jar. Give both runs of a pair the same Java with `--java`: the tool takes the instance's, and the author moved the game from Java 21 to 25 between B-230's two runs. Write the probe's figures to a JSON file under the server's `local/` and collect it with `--collect-dir`. Check what the test area really holds (B-230's first areas sat on biome edges: 12-38% of each area was the named biome; once the probe centred them, 74-98% in three biomes, while two patchy ones stayed at 10% and 21%).
- **A fix a script must reach through Rhino** (B-233's F2): Rhino lets a script's `catch` see only JavaScript, ECMA and evaluator errors; any other Java exception raised inside Rhino itself (its reflection over a class, a KubeJS conversion) runs the `finally` blocks and ends the script, and the test world's runner, whose own `catch` has the same blind spot, loses the test's row and may skip other tests' callbacks in that tick. So read inside `try`/`finally`, set a flag as the last statement of the `try`, and in the `finally` write the row as failed and `return` when the flag is unset: a `return` in `finally` drops the pending error.
- **In game:** after install, the author runs the fix's check from the Mod concept; the client log must show `Applied <mixin> to <class>` once the target class loads (client fixes often on first use) and no mixin warnings. A fix that applies but no longer fits its target stops the game with a mixin error naming the mixin.

# Installing

If `task.js merge` then reports "Filename too long" while removing the task folder (Gradle's `fixes/.gradle/` and `build/` paths are too deep for git's delete; seen 2026-11-29, B-079), main is merged already: recycle the folder with `tools/recycle.ps1`, then `node tools/task.js remove B-NNN --yes` deletes the branch. "Permission denied" there (B-082 and B-083, 2026-11-29) left an empty folder held open, cause unknown (probably the Gradle daemon or a shell whose working directory was the worktree): the same two steps, in either order, cleared it.

After the task branch is merged, in the main folder:

    node tools/fixes.js build
    node tools/fixes.js install

Install refuses in a task worktree (its `minecraft/mods/` holds no jars) and refuses a jar whose stamp isn't `fixes/`'s current tree. It recycles an older `faetouched_fixes-*.jar`, copies the new one, and reruns `tools/modlist.ps1` and `tools/mod-meta.ps1`; then run `tools/testpack-list.ps1 -Write` (the drop lists) and commit `reference/modlist.csv`, `reference/mod-meta.json` and the drop lists. Set the new version in every concept whose `mods` key names `faetouched_fixes`, not only the Mod concept (`node tools/where-said.js 'faetouched_fixes: "'`): the candidates proposal kept 1.2.0 after B-083's install and failed the knowledge check.

# Reporting to the mod's developer

Not before the pack is published, then every fix at once ([decision 0017](/decisions/0017-faetouched-fixes.md), "Consequences"; the author, 2026-12-16). Keep the cause, the proof and the patch on the fix's page; do not ask him fix by fix.

# After a target mod updates

The log says `Fix <id> skipped (<mod> <new version> is not a tested version ...)` and the fix is off. Re-read the target at the new version, adjust the mixins if needed, add the version to the fix's list (keep the old one while both may be in use), bump `mod_version` in `gradle.properties`, check, test in game, install.

# The tester pack

`tools/testpack.js build` ships the installed jar as a plain file in the release's `mods/` only if its stamp equals the release commit's `fixes/` tree; otherwise it stops with "run node tools/fixes.js build and install at that commit". So build and install from the commit being released.

# Open questions

- The first build printed Gradle deprecation warnings ("incompatible with Gradle 10"), probably from ModDevGradle; not yet looked at with `--warning-mode all`.
