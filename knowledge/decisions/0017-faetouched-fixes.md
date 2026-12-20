---
type: Decision
title: 0017 The pack's own fix mod
description: Pack-specific compat patches that no config, script or datapack can make go into Faetouched Fixes, the pack's own NeoForge mod in fixes/; each fix applies only when its target mods are loaded at the exact versions it was tested with, has its own toggle, and stops the game with a mixin error if it breaks inside those versions.
tags: [java, mixin, compat, tooling]
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-17T05:55:43Z }
files: [../../fixes/build.gradle, ../../fixes/src/main/java/net/faetouched/fixes/core/Fixes.java, ../../fixes/src/main/java/net/faetouched/fixes/core/FixesMixinPlugin.java, ../../fixes/src/main/resources/faetouched_fixes.mixins.json, ../../tools/fixes.js, ../../tools/testpack.js, ../../tools/headless-test.js]
---

# Context

Do a Barrel Roll's Triple Jump had no effect on Icarus wings, because Caelus starts flight itself and skips the method Do a Barrel Roll gates ([Caelus](/archive/mods-legacy/caelus.md), "Integration points"). No config, KubeJS script or datapack reaches that code, and an upstream fix wasn't wanted: the problem exists only because of this pack's mix of mods. So the pack needed a place for small Java patches that stays safe as mods update. The plan went through two drafts and a review by Gemini Neon XHigh (2026-11-28), which caught a double gate call for elytras, a single-player thread race and an install that would have wiped `modlist.csv` from a worktree.

# Decision

The author's go-ahead, 2026-11-28 (B-079):

- **One mod, `faetouched_fixes`, built from `fixes/`** (a Gradle project on ModDevGradle, Java 21, NeoForge 21.1.265, Mojang names, no refmap). A fix gets Java only when no config, KubeJS script or datapack can do it.
- **One list.** Every fix is one `Fix` entry in `Fixes.java`: id (also its toggle key), side, the mods it needs mapped to the exact versions it was tested with, its mixin classes, one line of description. One package per fix under `fix/` and `mixin/`.
- **One mixin config, chosen by a plugin.** `faetouched_fixes.mixins.json` lists no mixins itself; `FixesMixinPlugin.getMixins()` returns the mixins of the fixes that apply: side matches, every target loaded at a tested version, toggle not off. A fix whose target is missing or at another version is skipped before Mixin sees it, with one log line saying why.
- **Exact tested versions, not ranges.** A target update skips the fix (logged) until it is re-tested and the new version added.
- **Fail loudly inside the tested versions** (the author's call, 2026-11-28): the config is `required: true` with `defaultRequire 1`, so a fix that applies but no longer matches its target stops the game with a mixin error naming the fix, never a silent half-applied patch.
- **Toggles** in `config/faetouched_fixes.properties`, read if present, never written by the mod (`<fix id>=false` turns a fix off).
- **Rules for code:** core classes (`net.faetouched.fixes.core`) never import Minecraft or target-mod classes, since they run while Mixin is still choosing; prefer MixinExtras wrappers (`@ModifyExpressionValue`, `@WrapOperation`) over `@Redirect` and `@Overwrite`, so other mods' patches to the same spot still chain; target mods are compile-only dependencies, fetched by Modrinth version id.
- **Delivery:** `node tools/fixes.js build|check|install`. The jar's manifest carries a source stamp (the git tree hash of `fixes/`); install runs only in the main folder and reruns `modlist.ps1` and `mod-meta.ps1`; the tester pack ships the jar as a plain file only when its stamp equals the release commit's `fixes/` tree (decision [0014](/decisions/0014-tester-pack-on-packwiz.md) otherwise takes every mod from Prism's metadata).
- **Test pack tier `full`** by the test-pack rule (a gameplay tweak with no content).

# Consequences

- **Nothing is reported to any mod's developer until the pack is published** (the author, 2026-12-16, asked about Lithostitched's load order: "When the modpack is done, and I am publishing it, we will report all of the fixes we have. Until then, we will not."). Sessions do not ask him about single reports and draft none unasked; each fix's page keeps its cause, its proof and its patch complete enough to report from later (backlog B-222).
- New fixes follow [the playbook](/playbooks/faetouched-fixes.md); the [Mod concept](/mods/faetouched_fixes.md) lists every fix with its targets, tested versions and in-game check.
- A target mod update shows in the log as "skipped (... is not a tested version)": re-read the target, re-test, add the version.
- The first build downloads about 1 GB of Gradle and NeoForge files into `~/.gradle` (the author's OK, 2026-11-28).
- Rejected: Maven version ranges (they mis-order versions like `7.0.1+1.21.1`); per-mod mixin configs with FML's `requiredMods` (the plugin then wouldn't run where a target is missing, so headless runs wouldn't exercise it); `required: false` (a broken fix would go unnoticed).
