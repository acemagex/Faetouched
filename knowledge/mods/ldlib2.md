---
type: Mod
title: LDLib2
description: LowDragMC's library for rendering, GUIs, particles and syncing, behind Multiblocked2 and Photon.
resource: https://modrinth.com/mod/B1CBVXHX
tags: [library, utility]
mods: { ldlib2: "2.2.51" }
integrates: [emi, jei, kubejs]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/ldlib2-neoforge-1.21.1-2.2.49-all.jar
    title: Installed jar, META-INF/neoforge.mods.toml, META-INF/jarjar and integration classes
  - id: modrinth
    resource: https://modrinth.com/mod/ldlib
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/ldlib2-client.toml]
---

# What it adds

- A library for rendering, GUIs, particles and data syncing, used by LowDragMC's mods.[^jar]
- Modrinth lists it under the `ldlib` project, which covers both LDLib generations; the 1.21.1 NeoForge files are LDLib2 (`ldlib2-neoforge-1.21.1-*`).[^modrinth]
- It bundles Kotlin's standard library and two layout libraries, taffy and yoga.[^meta]
- It keeps editor projects for the mods built on it under `minecraft/ldlib2/assets/<mod>/` (Multiblocked2's machines among them).[^jar]

# Role in the pack

Library needed by [Multiblocked2](/mods/mbd2.md) and [Photon](/mods/photon.md).[^meta] Installed on 2026-11-20, after Multiblocked2 failed to load without it: Modrinth's dependency list for Multiblocked2 21.1.3 leaves it out.

# Dependencies

- **Required by:** [Multiblocked2](/mods/mbd2.md) (2.2.46 or later), [Photon](/mods/photon.md) (2.2.43 or later).[^meta][^deps]
- **Optional / integrates with:** [JEI](/archive/mods-legacy/jei.md).[^meta]

# Config

- [ldlib2-client.toml](../../minecraft/config/ldlib2-client.toml): client-side settings.

# Integration points

- [EMI](/mods/emi.md): EMI support in its item, fluid and scene widgets and an EMI recipe slot widget (`integration/xei/emi`), plus a mixin into EMI's recipe screen.[^jar]
- [JEI](/archive/mods-legacy/jei.md): JEI support in the same widgets (`integration/xei`).[^jar]
- [KubeJS](/mods/kubejs.md): `LDLibKubeJSPlugin` and KubeJS block UI menus (`integration/kjs`).[^jar]

# Test pack

`light`: required by [Multiblocked2](/mods/mbd2.md), which is in the light pack.

# Open questions

- None recorded.

[^jar]: Installed jar ldlib2-neoforge-1.21.1-2.2.46.a-all.jar: `neoforge.mods.toml`, and classes under `integration/xei`, `integration/kjs` and `core/mixins/emi` (found with `node tools/jar.js grep`, test classes left out).
[^modrinth]: Modrinth project summary for ldlib, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs and compat folders.
[^deps]: The version ranges are from `neoforge.mods.toml` in the Multiblocked2 and Photon jars.
