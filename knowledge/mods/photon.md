---
type: Mod
title: Photon
description: LowDragMC's visual effects library and editor, which Multiblocked2 machines can use for particles and effects.
resource: https://modrinth.com/mod/gzevkJbM
tags: [visuals-audio, decoration, utility]
mods: { photon: "2.2.13" }
integrates: [iris]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/photon-neoforge-1.21.1-2.2.12-all.jar
    title: Installed jar, META-INF/neoforge.mods.toml, META-INF/jarjar and compat classes
  - id: modrinth
    resource: https://modrinth.com/mod/photon-editor
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: log
    resource: ../../minecraft/logs/latest.log
    title: Game log of the first launch with Photon (2026-11-20)
files: [../../minecraft/config/photon-client.toml]
---

# What it adds

- A visual effects library: particle and effect systems authored in an editor, which mods built on it can play.[^jar][^modrinth]
- It bundles KilaGraph 21.1.0.15; Multiblocked2 bundles 21.1.0.16,[^meta] and the game loads Multiblocked2's copy.[^log]

# Role in the pack

Installed by the author on 2026-11-20 as [Multiblocked2](/mods/mbd2.md)'s optional effects library, so factory machines can show particles and effects. No pack effects exist yet.

# Dependencies

- **Requires:** [LDLib2](/mods/ldlib2.md). KilaGraph is bundled inside the jar.[^meta]
- **Optional for:** [Multiblocked2](/mods/mbd2.md).[^meta]

# Config

- [photon-client.toml](../../minecraft/config/photon-client.toml): client-side settings.

# Integration points

- [Iris](/mods/iris.md): a shader compatibility bridge (`client/compat/iris`).[^jar]

# Test pack

`full`: an optional effects library; no enabled mod requires it.

# Open questions

- Whether factory testing in the light pack should keep Photon, once machines use its effects.
- Its cost with Iris shaders on, once effects are used.

[^jar]: Installed jar photon-neoforge-1.21.1-2.2.12-all.jar (first read at 2.2.11.a; the Iris classes seen again at 2.2.12 on 2026-12-10): `neoforge.mods.toml` and classes under `client/compat/iris` (found with `node tools/jar.js grep`).
[^modrinth]: Modrinth project summary for photon-editor, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs and compat folders.
[^log]: `minecraft/logs/latest.log`, 2026-11-20 09:44: KilaGraph 21.1.0.16 found with Multiblocked2's jar as its parent. A local file, not tracked in git.
