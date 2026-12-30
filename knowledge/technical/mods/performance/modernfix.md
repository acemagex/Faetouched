---
title: ModernFix
summary: "All-in-one mod that improves performance, reduces memory use and fixes many bugs."
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/config/modernfix-common.toml
  - minecraft/config/modernfix-mixins.properties
---

# ModernFix

**Mod ID:** `modernfix` `5.29.1+mc1.21.1`

## What it adds

- An all-in-one mod that improves performance, reduces memory usage and fixes many bugs.
- The jar describes it as egregious, yet effective, performance improvements for modern Minecraft.
- Modrinth says it is compatible with other performance mods; both sides are optional.

## Role in the pack

**It has to stay.** ShetiPhianCore and MultiBeds register a reload listener on the wrong thread at every launch; ModernFix catches it, and says that this causes random crashes where ModernFix is missing (`registerReloadListener at the wrong time`, twice in the log of 2026-12-29). Whoever takes ModernFix out to look for a fault may meet a new one.

## Dependencies

- **Optional / integrates with:** [JEI](../../../archive/mods-legacy/jei.md) (an optional dependency in the jar; see also [EMI](../core-and-tooling/emi.md), which covers JEI's role in this pack).

## Config

- [modernfix-common.toml](../../../../minecraft/config/modernfix-common.toml) - ModernFix's general settings and per-patch mixin toggles.
- [modernfix-mixins.properties](../../../../minecraft/config/modernfix-mixins.properties) - ModernFix's general settings and per-patch mixin toggles. Own lines stand at its end. `mixin.perf.thread_priorities=false` (the author's call, 2026-12-24) keeps ModernFix from lowering the server thread and Minecraft's workers to rank 4: they keep the game's own 8 and 5 ([why](index.md#settings-kept-for-smoothness)). The switch covers these two and nothing else (read in the jar).

## Integration points

- [Patchouli](../../../archive/mods-legacy/patchouli.md): mixin `perf/patchouli_deduplicate_books/ClientBookRegistryMixin` patches Patchouli's client book registry (the `patchouli_deduplicate_books` patch, on by default).
- [TerraBlender](../worldgen/terrablender.md): mixin `perf/optimize_surface_rules/NamespacedSurfaceRuleSourceMixin` patches TerraBlender's namespaced surface rules, as part of the `optimize_surface_rules` patch (on by default).
- JEI is only an optional dependency, with no JEI compat code or data found in the jar.
- Also has compat for Spark, and for Connected Textures Mod (CTM), which is not in the pack.

## Test pack

`light`: cuts launch and load time.

## Open questions

- **If the server refuses a joining singleplayer player, the game hangs for good.** Left as it is by the author until it happens again ("Leave it until it reoccurs.", 2026-12-16); then the small fix is for [Faetouched Fixes](../../../../fixes/docs/index.md) to mark the client as joined when `placeNewPlayer` throws. (Read in the code and matching the log of 2026-12-16; not reproduced on purpose). `perf.suspend_integrated_server_during_load` treats the world's own server as paused until the client answers a packet it sends when `PlayerList.placeNewPlayer` returns. An exception in there (that day, Icarus's lost packet, B-205) skips the packet. The client is disconnected and waits in `Minecraft.disconnect` for the server to stop; the server, still "paused" while the client has a player, never checks its connections, so it never notices and never stops. Closing the window doesn't end the wait either: the debug log shows 191 stop requests, one a frame, until the game was killed. Why the window was black, and not the disconnect screen that had been made, is not known. Turning the option off should avoid the hang, at the cost of the server ticking while the client loads (not tried).
- latest.log (2026-10-30): ModernFix's watchdog (`IntegratedWatchdog`) reported 2 server ticks over 40 seconds, each with a thread dump. Traced in the logs of 2026-11-25: both 2026-10-30 dumps show the server thread in a KubeJS server tick handler blocked in `Level.getChunk`, and the 2026-11-05 and 2026-11-19 ones are KubeJS too (a tick handler; a script command sampling `getBaseHeight`), so the cause is pack KubeJS scripts loading or sampling chunks on the server thread. Last seen 2026-11-19, none in latest.log of 2026-11-23 (the dumps of 2026-11-04, 11-05-2 and -3 and 11-19-4 were not read).

## Sources

- Read in `5.27.27` (its mixins and their defaults), not reread since; installed version: `reference/modlist.csv`.
- Tracked pack files: `minecraft/config/modernfix-common.toml`, `minecraft/config/modernfix-mixins.properties`.
