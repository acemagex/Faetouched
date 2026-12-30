---
title: "0017 Faetouched Fixes Compat Mod"
summary: House pack-specific NeoForge compatibility mixins in fixes/ (faetouched_fixes), gated to exact tested target mod versions with per-fix toggles.
kind: decision
status: active
updated: 2026-12-30
covers:
  - fixes/build.gradle
  - fixes/src/main/java/net/faetouched/fixes/core/**
  - fixes/src/main/resources/faetouched_fixes.mixins.json
  - tools/fixes.js
relates_to:
  - fixes/docs/index.md
  - fixes/docs/development.md
  - knowledge/decisions/0014-tester-pack-on-packwiz.md
---

# 0017 Faetouched Fixes Compat Mod

## Context

Cross-mod interactions unique to Faetouched's mod list (first hit: Do a Barrel Roll Triple Jump bypassed by Caelus on Icarus wings) cannot always be fixed via configs, KubeJS, or datapacks, and upstream mod patches are premature during active pack development.

## Decision

Maintain one pack-owned compatibility mod (`faetouched_fixes` under `fixes/`, ModDevGradle, Java 21, NeoForge 21.1.265, Mojang names, no refmap; settled 2026-11-28, B-079):

- **Java only as last resort:** Add a fix only when no config, KubeJS script, or datapack can solve it.
- **Single registry & dynamic mixin plugin:** Every fix registers in `Fixes.java` (ID/toggle key, side, exact tested target versions, mixin classes, summary) under its own `fix/` + `mixin/` package. `FixesMixinPlugin.getMixins()` activates a fix only when side matches, all target mods match exact tested versions, and `config/faetouched_fixes.properties` has not set `<id>=false`.
- **Exact tested versions, fail loudly inside them:** Unverified target versions skip cleanly with a log message until re-tested; mismatches inside tested versions crash loudly (`required: true`, `defaultRequire: 1`) so half-applied patches never hide.
- **Chaining-safe mixin style:** Core classes never import Minecraft or target-mod classes; prefer MixinExtras (`@ModifyExpressionValue`, `@WrapOperation`) over `@Redirect`/`@Overwrite`.
- **Delivery (`node tools/fixes.js build|check|install`):** Manifest embeds `fixes/` git tree hash; `tools/testpack.js` ships the jar only when its stamp matches the release commit (`test` tier of the test pack, the author's call of 2026-12-12).

## Alternatives Rejected

- **Version ranges:** Maven orders versions like `7.0.1+1.21.1` wrongly.
- **A mixin config per target mod** (FML's `requiredMods`): the plugin wouldn't run where a target is missing, so server runs wouldn't try it.
- **`required: false`:** a broken fix would go unnoticed.

## Consequences

- **Nothing is reported to any mod's developer until the pack is published** (the author, 2026-12-16: "When the modpack is done, and I am publishing it, we will report all of the fixes we have. Until then, we will not."). Sessions don't ask about single reports and draft none; each fix's page keeps its cause, proof and patch complete enough to report from later (B-222).
- Updating a target mod logs `"skipped (... is not a tested version)"` as an explicit reminder to re-audit and bump the tested version.

## Revisit If

- Target mod updates make maintaining version-pinned mixins heavier than contributing upstream fixes post-launch.

## Sources

- Archived v1 ADR: [0017-faetouched-fixes.md](../archive/decisions-v1/0017-faetouched-fixes.md); [Faetouched Fixes docs](../../fixes/docs/index.md) and [development guide](../../fixes/docs/development.md).
