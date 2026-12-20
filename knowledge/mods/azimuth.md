---
type: Mod
title: Azimuth API
description: Create addon API library that extends the capability and accessibility of Create's systems.
resource: https://modrinth.com/mod/RpH8tmT1
tags: [library]
mods: { azimuth: "1.4.10" }
integrates: [create]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-29T10:23:49Z }
sources:
  - id: oter
    resource: https://github.com/Aztech-Modding/Azimuth/blob/main/src/main/java/com/cake/azimuth/mixin/fix/RegistrateOTERFix.java
    title: Azimuth source, fix.RegistrateOTERFix (matches the installed 1.4.10 bytecode)
  - id: simurail
    resource: https://github.com/Crystaelix/Create-Simurail/issues/124
    title: Create Simurail issue 124, same crash, 20 listeners for Create's 10 extension items
  - id: tracksplus
    resource: https://github.com/ChiyahaRe/Create-Tracks-Plus/issues/3
    title: Create Tracks+ issue 3, crash fixed by removing the mixin; Azimuth's author explains it
  - id: contrib
    resource: https://github.com/Aztech-Modding/Azimuth/blob/main/CONTRIBUTING.md
    title: Azimuth CONTRIBUTING.md (the same text in Create-Bits-n-Bobs)
  - id: crashes
    resource: ../../minecraft/crash-reports/crash-2026-11-21_10.36.18-client.txt
    title: Pack crash reports of 2026-11-20 20:38 and 2026-11-21 10:36
  - id: jar
    resource: ../../minecraft/mods/azimuth-1.4.10.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/azimuth-api
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/azimuth-client.toml, ../../minecraft/config/azimuth-common.toml]
---

# What it adds

- A library designed to extend the accessibility and capability of Create's systems, primarily for mods from the Aztech group.[^jar]
- Modrinth calls it a Create addon API focused on extending capabilities and improving accessibility.[^modrinth]
- Registers one item and one block.[^meta]
- Ships data under the azimuth and c namespaces, so it also adds to common data.[^meta]

# Role in the pack

Library needed by [Bits n Bobs](/archive/mods-legacy/bits_n_bobs.md).

# Dependencies

- **Required by:** [Bits n Bobs](/archive/mods-legacy/bits_n_bobs.md).[^meta]

# Config

- [azimuth-client.toml](../../minecraft/config/azimuth-client.toml) - Azimuth's client and common settings.
- [azimuth-common.toml](../../minecraft/config/azimuth-common.toml) - Azimuth's client and common settings.

# Integration points

- [Create](/mods/create.md): it is an API for Create addons; its code builds on Create's classes (block edits during Create's registration, Create advancement IDs), though its metadata does not list Create as a dependency.[^jar][^modrinth]

# Known issues

- **Intermittent launch crash** (2026-11-20 and 2026-11-21, then fine on the next launch): "Duplicate client extensions registration for create:cardboard_helmet" while Create handles `RegisterClientExtensionsEvent`.[^crashes] The cardboard helmet is the first of Create's items with a client extension, so it is the first duplicate to be hit.
  - Azimuth's mixin `fix.RegistrateOTERFix` replaces Registrate's one-time flush of `OneTimeEventReceiver.waitingModListeners` (listeners queued before a mod's event bus is set) with a flush per registrate. It tracks flushed registrates in a plain `HashSet` with no lock and never clears the queue.[^oter]
  - Another pack hit the same crash and counted 20 listeners for Create's 10 client-extension items: the whole batch was registered twice. Its reporter blamed this mixin, and later saw 5 clean launches in a row without changing anything.[^simurail] Removing the same mixin fixed a related crash with Tracks+.[^tracksplus]
  - Not proven in this pack: the logs show mod construction on one thread, and Create's content loading after Create's constructor, in both crash launches and good ones. So the exact way the batch gets queued twice is unknown. Construction order does change from launch to launch, which fits a crash that comes and goes.
  - Fix: [Faetouched Fixes](../../fixes/docs/index.md) 1.2.0's `registrate_listener_dedupe` (B-082, the author's go-ahead 2026-11-29) drops a listener Registrate is asked to add twice, without touching this mixin; not yet tested in game. Before it, nothing short of removing Azimuth, which [Bits n Bobs](/archive/mods-legacy/bits_n_bobs.md) requires. Relaunching works. Azimuth 1.4.10 is the latest version (2026-10-04), and its repository had no issue for this on 2026-11-21. Registrate's own `OneTimeEventReceiver` is unchanged on its 1.21 branches since 2024.
  - The proposed patch: in the mixin's flush, take the `OneTimeEventReceiver.class` lock, copy the owner's waiting row, clear it, then register the copy, so a second flush finds nothing. About 10 lines in one file, written in the author's style and saved as the whole patched file in [`prototypes/azimuth-oter-fix/RegistrateOTERFix.java`](../../prototypes/azimuth-oter-fix/RegistrateOTERFix.java) (not compiled or tested). It covers any double flush. It wouldn't cover duplicates from somewhere other than the queue, which the logs don't rule out.
  - The author's plan (2026-11-21): leave it until the crash gets annoying, then patch the jar, play on it for a while, and submit the fix upstream.
  - Contributing: the author asks contributors to ping them on Discord or the AzTech server after opening a pull request, since PRs can go unnoticed. AI-written pull requests are welcome if a person supervises them and the quality is good; otherwise they're rejected.[^contrib]

# Test pack

`test`: adds 1 item, 1 block, no recipe types.

# Open questions

- None recorded.

[^jar]: Installed jar azimuth-1.4.10.jar: mod metadata and class names.
[^modrinth]: Modrinth project summary for azimuth-api, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
[^oter]: Azimuth source `RegistrateOTERFix.java` on GitHub, checked against `javap` of the installed jar: inject at HEAD of `addModListener`, a `HashSet` of flushed owners, and no clear of `waitingModListeners`.
[^simurail]: Create Simurail issue 124 (closed 2026-11-19, not reproducible).
[^tracksplus]: Create Tracks+ issue 3: removing `fix.RegistrateOTERFix` from `azimuth.mixins.json` fixed it; Azimuth's author says the mixin works around Registrate's load-order bug.
[^contrib]: Azimuth's `CONTRIBUTING.md`, read 2026-11-21: pull requests can go unnoticed, so contributors should ping the author on Discord or the AzTech server; AI-written pull requests are fine if supervised and of good quality. Create-Bits-n-Bobs has the same file.
[^crashes]: Crash reports `crash-2026-11-20_20.38.25-client.txt` and `crash-2026-11-21_10.36.18-client.txt`, plus their debug logs (`debug-5.log.gz`, `debug-1.log.gz`), compared with the good launch at 10:37.
