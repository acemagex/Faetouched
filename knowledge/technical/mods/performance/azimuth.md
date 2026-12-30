---
title: Azimuth API
summary: "Create addon API library that extends the capability and accessibility of Create's systems."
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/azimuth-client.toml
  - minecraft/config/azimuth-common.toml
---

# Azimuth API

**Mod ID:** `azimuth` `1.4.10` (`azimuth-1.4.10.jar`)

## What it adds

- A library designed to extend the accessibility and capability of Create's systems, primarily for mods from the Aztech group.
- Modrinth calls it a Create addon API focused on extending capabilities and improving accessibility.
- Registers one item and one block.
- Ships data under the azimuth and c namespaces, so it also adds to common data.

## Role in the pack

Library needed by [Bits n Bobs](../../../archive/mods-legacy/bits_n_bobs.md).

## Dependencies

- **Required by:** [Bits n Bobs](../../../archive/mods-legacy/bits_n_bobs.md).

## Config

- [azimuth-client.toml](../../../../minecraft/config/azimuth-client.toml) - Azimuth's client and common settings.
- [azimuth-common.toml](../../../../minecraft/config/azimuth-common.toml) - Azimuth's client and common settings.

## Integration points

- [Create](../core-and-tooling/create.md): it is an API for Create addons; its code builds on Create's classes (block edits during Create's registration, Create advancement IDs), though its metadata does not list Create as a dependency.

## Known issues

- **Intermittent launch crash** (2026-11-20 and 2026-11-21, then fine on the next launch): "Duplicate client extensions registration for create:cardboard_helmet" while Create handles `RegisterClientExtensionsEvent`. The cardboard helmet is the first of Create's items with a client extension, so it is the first duplicate to be hit.
  - Azimuth's mixin `fix.RegistrateOTERFix` replaces Registrate's one-time flush of `OneTimeEventReceiver.waitingModListeners` (listeners queued before a mod's event bus is set) with a flush per registrate. It tracks flushed registrates in a plain `HashSet` with no lock and never clears the queue.
  - Another pack hit the same crash and counted 20 listeners for Create's 10 client-extension items: the whole batch was registered twice. Its reporter blamed this mixin, and later saw 5 clean launches in a row without changing anything. Removing the same mixin fixed a related crash with Tracks+.
  - Not proven in this pack: the logs show mod construction on one thread, and Create's content loading after Create's constructor, in both crash launches and good ones. So the exact way the batch gets queued twice is unknown. Construction order does change from launch to launch, which fits a crash that comes and goes.
  - Fix: [Faetouched Fixes](../../../../fixes/docs/index.md) 1.2.0's `registrate_listener_dedupe` (B-082, the author's go-ahead 2026-11-29) drops a listener Registrate is asked to add twice, without touching this mixin. The pack has run with it since; the crash came in about one launch of many, so a clean launch proves little. Before it, nothing short of removing Azimuth, which [Bits n Bobs](../../../archive/mods-legacy/bits_n_bobs.md) requires. Relaunching works. Azimuth 1.4.10 is the latest version (2026-10-04), and its repository had no issue for this on 2026-11-21. Registrate's own `OneTimeEventReceiver` is unchanged on its 1.21 branches since 2024.
  - The proposed patch: in the mixin's flush, take the `OneTimeEventReceiver.class` lock, copy the owner's waiting row, clear it, then register the copy, so a second flush finds nothing. About 10 lines in one file, written in the author's style and saved as the whole patched file in [`prototypes/azimuth-oter-fix/RegistrateOTERFix.java`](../../../../prototypes/azimuth-oter-fix/RegistrateOTERFix.java) (not compiled or tested). It covers any double flush. It wouldn't cover duplicates from somewhere other than the queue, which the logs don't rule out.
  - The author's plan (2026-11-21): leave it until the crash gets annoying, then patch the jar, play on it for a while, and submit the fix upstream.
  - Contributing: the author asks contributors to ping them on Discord or the AzTech server after opening a pull request, since PRs can go unnoticed. AI-written pull requests are welcome if a person supervises them and the quality is good; otherwise they're rejected.

## Test pack

`test`: adds 1 item, 1 block, no recipe types.

## Open questions

- None recorded.

## Sources

- Installed jar `azimuth-1.4.10.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/azimuth-client.toml`, `minecraft/config/azimuth-common.toml`.
