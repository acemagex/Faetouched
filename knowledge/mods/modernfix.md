---
type: Mod
title: ModernFix
description: All-in-one mod that improves performance, reduces memory use and fixes many bugs.
resource: https://modrinth.com/mod/nmDcB62a
tags: [performance, optimization, utility]
mods: { modernfix: "5.28.0+mc1.21.1" }
integrates: [patchouli, terrablender]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/modernfix-neoforge-5.27.27+mc1.21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/modernfix
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../minecraft/config/modernfix-common.toml, ../../minecraft/config/modernfix-mixins.properties]
---

# What it adds

- An all-in-one mod that improves performance, reduces memory usage and fixes many bugs.[^modrinth]
- The jar describes it as egregious, yet effective, performance improvements for modern Minecraft.[^jar]
- Modrinth says it is compatible with other performance mods; both sides are optional.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [JEI](/archive/mods-legacy/jei.md) (an optional dependency in the jar; see also [EMI](/mods/emi.md), which covers JEI's role in this pack).[^meta]

# Config

- [modernfix-common.toml](../../minecraft/config/modernfix-common.toml) - ModernFix's general settings and per-patch mixin toggles.
- [modernfix-mixins.properties](../../minecraft/config/modernfix-mixins.properties) - ModernFix's general settings and per-patch mixin toggles.

# Integration points

- [Patchouli](/archive/mods-legacy/patchouli.md): mixin `perf/patchouli_deduplicate_books/ClientBookRegistryMixin` patches Patchouli's client book registry (the `patchouli_deduplicate_books` patch, on by default).[^jar]
- [TerraBlender](/mods/terrablender.md): mixin `perf/optimize_surface_rules/NamespacedSurfaceRuleSourceMixin` patches TerraBlender's namespaced surface rules, as part of the `optimize_surface_rules` patch (on by default).[^jar]
- JEI is only an optional dependency, with no JEI compat code or data found in the jar.[^meta][^jar]
- Also has compat for Spark and Connected Textures Mod (CTM), which are not in the pack.[^jar]

# Test pack

`light`: cuts launch and load time.

# Open questions

- **If the server refuses a joining singleplayer player, the game hangs for good.** Left as it is by the author until it happens again ("Leave it until it reoccurs.", 2026-12-16); then the small fix is for [Faetouched Fixes](/mods/faetouched_fixes.md) to mark the client as joined when `placeNewPlayer` throws. (Read in the code and matching the log of 2026-12-16; not reproduced on purpose). `perf.suspend_integrated_server_during_load` treats the world's own server as paused until the client answers a packet it sends when `PlayerList.placeNewPlayer` returns. An exception in there (that day, Icarus's lost packet, B-205) skips the packet. The client is disconnected and waits in `Minecraft.disconnect` for the server to stop; the server, still "paused" while the client has a player, never checks its connections, so it never notices and never stops. Closing the window doesn't end the wait either: the debug log shows 191 stop requests, one a frame, until the game was killed. Why the window was black, and not the disconnect screen that had been made, is not known. Turning the option off should avoid the hang, at the cost of the server ticking while the client loads (not tried).[^suspend]
- latest.log (2026-10-30): ModernFix's watchdog (`IntegratedWatchdog`) reported 2 server ticks over 40 seconds, each with a thread dump. Traced in the logs of 2026-11-25: both 2026-10-30 dumps show the server thread in a KubeJS server tick handler blocked in `Level.getChunk`, and the 2026-11-05 and 2026-11-19 ones are KubeJS too (a tick handler; a script command sampling `getBaseHeight`), so the cause is pack KubeJS scripts loading or sampling chunks on the server thread. Last seen 2026-11-19, none in latest.log of 2026-11-23 (the dumps of 2026-11-04, 11-05-2 and -3 and 11-19-4 were not read).[^latestlog]

[^jar]: Installed jar modernfix-neoforge-5.27.27+mc1.21.1.jar: mod metadata and mixin classes (with their defaults, as listed in modernfix-mixins.properties).
[^suspend]: ModernFix 5.27.27 jar, `mixin.perf.suspend_integrated_server_during_load`: `IntegratedServerMixin.preventTicks` (wraps `Minecraft.isPaused` in `IntegratedServer.tickServer`, true until `mfix$hasPrimaryClientJoined`) and `PlayerListMixin` (sends `ClientLoadFinishedPayload` at `placeNewPlayer`'s RETURN); NeoForge 21.1.265 client: `IntegratedServer.tickServer` (paused and `Minecraft.getConnection() != null`: only `tickPaused`), `Minecraft.disconnect` (loops on `isShutdown()`, and clears `player` after it), javap, 2026-12-16. Log: `debug.log` of the launch of 2026-12-16 01:05, with no "lost connection" or "Stopping singleplayer server" line; the three earlier disconnect screens (2026-11-05 and -06) have both.
[^modrinth]: Modrinth project summary for modernfix, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
