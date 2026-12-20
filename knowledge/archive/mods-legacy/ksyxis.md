---
type: Mod
title: Ksyxis
description: Speeds up world loading by removing chunks it judges unneeded; its mixins target spawn preparation.
resource: https://modrinth.com/mod/2ecVyZ49
tags: [performance]
mods: { ksyxis: "1.4.6" }
integrates: [modernfix]
testpack: full
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:42:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Ksyxis-1.4.6.jar
    title: Installed jar, META-INF/neoforge.mods.toml, the manifest, ksyxis.mixins.json and CompatHacks (string constants), read 2026-12-17
  - id: index
    resource: ../../../minecraft/mods/.index/ksyxis.pw.toml
    title: Prism's index file for the mod (Modrinth project ID)
---

# What it adds

- By VidTu, MIT; the jar describes it as speeding up world loading by removing unneeded chunks.[^jar]
- Mixins on the server, the server level, the level, entities and the two spawn-preparation tasks (`PrepareSpawnTaskPreparingMixin`, `PrepareSpawnTaskReadyMixin`), and one on the client; loaded as a core plugin from its manifest. No blocks, items or entities.[^jar]
- One jar for several loaders (it also carries `fabric.mod.json` and an older `mods.toml`).[^jar]

# Role in the pack

Added by the author in his mod revamp of 2026-12-17; no pack-specific role recorded.

# Dependencies

- **Requires:** nothing beyond the loader.[^jar]

# Config

No config file found for it in `minecraft/config/`.

# Integration points

- [ModernFix](/mods/modernfix.md): `CompatHacks` has a compatibility hack for ModernFix's own spawn-chunk option (`perf.remove_spawn_chunks`), logged as "Enabled compatibility hack with ModernFix" when used.[^jar]

# Test pack

`full`: an optimization with no blocks, items, fluids, entities or worldgen (only modernfix and ferritecore are pinned to light for launch time).

# Open questions

- Which chunks it removes was not read from the classes. If it is the spawn chunks, anything the pack leaves running near world spawn (Create contraptions, farms) would stop while no player is near; untested.
- The launch of 2026-12-17 logged it starting and speeding up the world load, but neither of its compat-hack lines, so whether the ModernFix hack ran is unknown.[^log]

[^jar]: Installed jar `Ksyxis-1.4.6.jar`: neoforge.mods.toml (authors, licence, description), `META-INF/MANIFEST.MF` (`FMLCorePlugin`, `MixinConfigs`), ksyxis.mixins.json, and the string constants of `ru/vidtu/ksyxis/CompatHacks`.
[^log]: `minecraft/logs/latest.log` of the launch at 2026-12-17 19:22 (not in git): "Ready to remove unneeded chunks" and "Speeding up the world loading...".
