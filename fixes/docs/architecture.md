---
title: "Faetouched Fixes Architecture & Gate Rules"
summary: "Runtime gating, config and JVM toggle precedence, verify mode, Mixin extensions, package layout, and upstream reporting policy for faetouched_fixes."
kind: spec
status: active
updated: 2026-12-30
covers:
  - fixes/src/main/java/net/faetouched/fixes/FaetouchedFixes.java
  - fixes/src/main/java/net/faetouched/fixes/core/**
  - fixes/src/main/resources/faetouched_fixes.mixins.json
depends_on:
  - knowledge/decisions/0017-faetouched-fixes.md
---

# Architecture & Gate Rules

`faetouched_fixes` ships no blocks, items, or settings screens and has no runtime dependencies beyond NeoForge (`21.1.265`). Every target mod is optional at runtime: a fix whose target is absent or at an untested version is skipped cleanly before its mixins load.

## Package Layout

```text
fixes/src/main/java/net/faetouched/fixes/
  FaetouchedFixes.java        @Mod entry: logs armed/total fix count
  core/                       Fix record, Fixes registry, FixesConfig, FixGate, FixSwitches, VerifyCounter, FixesMixinPlugin, MixinRemoval
  fix/<target>/               Plain helper classes (may use Minecraft and target mod classes; fix/signature/ repairs Mixin output)
  mixin/<target>/             Mixin classes only (never referenced directly from non-mixin code)
fixes/src/main/resources/faetouched_fixes.mixins.json   Empty mixin arrays; FixesMixinPlugin supplies active mixins
```

**Core boundary:** `core/` never imports Minecraft or target-mod classes, allowing full plain-JUnit testing of `FixGate`, `FixesConfig`, and `FixesListTest` without bootstrapping Minecraft.

## Gating & Logging (`FixGate` + `FixesMixinPlugin`)

`Fixes.ALL` is the single list read by `FixesMixinPlugin`, startup logging, and `FixesListTest`. For each fix, `FixGate` checks in order:

1. **Toggle enabled:** Not turned off via `config/faetouched_fixes.properties` or `-Dfaetouched.fixes.<id>=false`.
2. **Side match:** `Fix.Side.CLIENT` skips on dedicated servers; `Fix.Side.BOTH` runs on both sides.
3. **Exact target versions:** Every target mod ID in `Fix.testedVersions()` must be loaded at one of its declared FML version strings.

At startup, the plugin logs `Fix <id> armed` or `Fix <id> skipped (<reason>)` for every entry in `Fixes.ALL`, then logs `Applied <mixin> to <class>` when each target class loads. `FaetouchedFixes` logs `Faetouched Fixes: N of M fixes armed`.

## Config & System Properties

- **Optional config file:** `config/faetouched_fixes.properties` (never created or overwritten by the mod). Add `<fix_id>=false` to disable a fix. Unknown keys or invalid values emit warnings and leave fixes enabled. A byte-order mark at the start of the file is skipped.
- **A fix with numbers of its own** keeps them in a NeoForge settings file, registered only when it is armed: `config/faetouched_fixes-server.toml` for [`flight_speed_limit`](flight-speed.md), the only one so far. NeoForge hands such a file to players only as they join, so a fix whose numbers may change while people play sends them itself.
- **JVM property overrides:** `-Dfaetouched.fixes.<fix_id>=false|true` overrides the properties file in either direction, enabling single-jar A/B runs on headless servers (logs `skipped (turned off by -D...)`). A `-D` name that matches no fix changes nothing and logs nothing: check the `armed` and `skipped` lines.
- **Verify mode:** `-Dfaetouched.fixes.<fix_id>.verify=true` enables side-by-side verification on exactness-critical speed/repair fixes (`FixSwitches.verify(id)` + `VerifyCounter`). Mixins whose class name ends in `VerifyMixin` are supplied by `FixGate.activeMixins` **only** when verify mode is on, so normal play pays zero overhead. Mismatches log as `Fix <id> verify MISMATCH ...` (first 10) and summarize at shutdown (`Fix <id> verify: N checks, M mismatches`).

## Mixin-Free Fixes (`Fixes.WITHOUT_MIXINS`)

Fixes that transform Mixin's own output rather than injecting into a single target class (currently `mixin_signature_repair`) declare `List.of()` for mixins and register in `Fixes.WITHOUT_MIXINS` (enforced by `FixesListTest`). `FixesMixinPlugin.onLoad` attaches an `IExtension` directly to Mixin's transformer `Extensions` while Mixin selects configs — before Mixin chooses active extensions — so `postApply` executes **after** Mixin writes merged generic signatures (`TargetClassContext.applyMixins`: apply → `applySignature` → extensions).

## Changing What Another Mod's Mixin Brought In (`MergedMethod`)

A mod's `@Inject` ends up in the game's class under a name that Mixin makes up at every start (`handler$zjd000$aileron$postTick`). A pattern as `method` never finds it, whatever it says: a selector that may match several methods passes over all that a mixin brought in, and the game stops at the start. Our own selector names the mixin and its method:

```java
@Mixin(value = Player.class, priority = 1500) // later than the other mod's, usually 1000
@ModifyExpressionValue(method = "@Faetouched:Merged(com.lodestar.aileron.mixin.PlayerEntityMixin postTick)", at = ...)
```

`FixesMixinPlugin.onLoad` registers it. It knows the method by the mark that Mixin leaves on it (`MixinMerged`), so another mod's method of the same name is no danger.

## Replacing Another Mod's Mixins (`MixinRemoval`)

A mixin of another mod that stops the game cannot be cancelled from a mixin. `FixesMixinPlugin.onLoad` removes the named entries from that mod's config while Mixin selects configs, before any of them is prepared, and only when the fix that replaces them is armed. An entry that is not found is logged. Used by `immersive_portals_sodium`, `immersive_portals_crossing_events` and `chunksfadein_far_land_shaders`.

## Test Pack Tier & Upstream Policy

- **Test tier override (`test`):** The author's call of 2026-12-12: the mod sits in the headless `test` tier, and not in `full`, where a mod without content goes by rule, because `citadel_tick_rate` is required for `/tick rate` to hold beside Citadel during headless test runs.
- **Upstream reporting:** Do not send patches to mod developers fix by fix during development; batch verified diagnoses and patches once the pack publishes ([ADR 0017](../../knowledge/decisions/0017-faetouched-fixes.md)).

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), [FixGate.java](../src/main/java/net/faetouched/fixes/core/FixGate.java), [FixesConfig.java](../src/main/java/net/faetouched/fixes/core/FixesConfig.java), [FixesMixinPlugin.java](../src/main/java/net/faetouched/fixes/core/FixesMixinPlugin.java).
