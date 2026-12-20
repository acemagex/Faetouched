---
type: Mod
title: Sodium
description: Rendering engine replacement that improves frame rates and reduces lag spikes.
resource: https://modrinth.com/mod/AANobbMI
tags: [performance, optimization]
mods: { sodium: "0.8.15+mc1.21.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/sodium-neoforge-0.8.14-beta.3+mc1.21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/sodium
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../minecraft/crash-reports/crash-2026-01-03_22.15.38-fml.txt
    title: Crash report crash-2026-01-03_22.15.38-fml.txt (not in git)
  - id: cl
    resource: https://modrinth.com/mod/sodium/changelog
    title: Sodium 0.8.14-beta.1 and beta.2 changelogs, read 2026-11-26
files: [../../minecraft/config/sodium-fingerprint.json, ../../minecraft/config/sodium-mixins.properties, ../../minecraft/config/sodium-options.json]
---

# What it adds

- A rendering engine for Minecraft that improves frame rates and reduces lag spikes.[^jar]
- Modrinth calls it a high-performance rendering engine replacement that greatly improves frame rates and reduces micro-stutter; client-side only.[^modrinth]
- Bundles parts of the Fabric API (base, block view, renderer and rendering-data-attachment APIs) alongside its own mod jar.[^meta]

# Role in the pack

Required by [CreateBetterFps](/mods/createbetterfps.md). No pack-specific role decided yet.

**On a beta since 2026-11-26:** the update moved it from the 0.8.13 release to 0.8.14-beta.2, which prefixes its mixin members with `sodium$`, a change its developers warn can break other mods. [Iris](/mods/iris.md) stayed on 1.8.14-beta.1. The author's call that day: it seems fine, so it stays.[^cl] That rename does break [CreateBetterFps](/mods/createbetterfps.md) 1.1.5 (a `NoSuchMethodError` on `VertexBufferWriter.push`, seen in Ponder on 2026-11-28; beta.3 still has only `sodium$push`): see its concept; [Faetouched Fixes](../../fixes/docs/index.md) patches it for beta.3 (B-080; works in game, the author, 2026-11-29).

# Dependencies

- **Required by:** [CreateBetterFps](/mods/createbetterfps.md).[^meta]
- **Bundled in the jar** (plain text): fabric_api_base, fabric_block_view_api_v2, fabric_renderer_api_v1, fabric_rendering_data_attachment_v1, and Sodium's own nested sodium jar.[^meta]

# Config

- [sodium-fingerprint.json](../../minecraft/config/sodium-fingerprint.json) - Sodium's own config files.
- [sodium-mixins.properties](../../minecraft/config/sodium-mixins.properties) - Sodium's own config files.
- [sodium-options.json](../../minecraft/config/sodium-options.json) - Sodium's own config files.

# Integration points

- None found, including in its nested mod jar under META-INF/jarjar. The four Fabric API modules it bundles jar-in-jar (listed under Dependencies) are bundled libraries, not integrations.[^meta][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization).

# Open questions

- Loading was refused: Sodium and Embeddium together. Its jar paths point to another Prism instance (Rawr goes the dinosaur xd), so it came from that instance's mod set. Not possible with the current mod list: Embeddium is not in the pack.[^crash]

[^jar]: Installed jar sodium-neoforge-0.8.13+mc1.21.1.jar, mod metadata and code (including its nested mod jar).
[^modrinth]: Modrinth project summary for sodium, as stored in reference/mod-meta.json.
[^cl]: Sodium 0.8.14-beta.1 and beta.2 changelogs on Modrinth, read 2026-11-26.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
[^crash]: `minecraft/crash-reports/crash-2026-01-03_22.15.38-fml.txt`, read 2026-11-03.
