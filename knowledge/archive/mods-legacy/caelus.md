---
type: Mod
title: Caelus API
description: API giving developers access to elytra fall-flying mechanics through an entity attribute.
resource: https://modrinth.com/mod/40FYwb4z
tags: [library, game-mechanics, transportation]
mods: { caelus: "7.0.1+1.21.1" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-29T07:23:15Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/caelus-neoforge-7.0.1+1.21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/caelus
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- An API that gives developers access to the elytra's fall-flying mechanics through an entity attribute.[^jar]
- Modrinth calls it a coremod and API for elytra flight mechanics.[^modrinth]
- Ships data under the c namespace.[^meta]

# Role in the pack

A library needed by [Icarus](/mods/icarus.md).[^meta] No pack-specific role decided yet.

# Dependencies

- **Required by:** [Icarus](/mods/icarus.md).[^meta]

# Config

No config files.

# Integration points

- No explicit compat with other pack mods.
- Replaces vanilla's start of gliding on the client: `MixinLocalPlayer` hooks `LocalPlayer.aiStep`'s chest-slot check and `ClientMixinHooks.checkFlight` calls `startFallFlying()` and sends its own flight packet, never `Player.tryToStartFallFlying()`. So mods that gate that method, such as [Do a Barrel Roll](/mods/do_a_barrel_roll.md)'s Triple Jump, have no effect on anything Caelus flies, the elytra included (read in the jar, 2026-11-28; the author saw Triple Jump do nothing with Icarus wings).[^jar] The pack's own [Faetouched Fixes](/mods/faetouched_fixes.md) changes this (`caelus_flight_gate`, B-079, for Caelus `7.0.1+1.21.1` only): an elytra goes through vanilla's path, other Caelus flight through one `tryToStartFallFlying()` call, so those gates apply (works in game, the author, 2026-11-29).

# Test pack

`test`: required by [Icarus](/mods/icarus.md), which is in the test pack.

# Open questions

- Icarus wings with Do a Barrel Roll's Triple Jump work in game through Faetouched Fixes (the author, 2026-11-29); other Caelus flight items are untested.
- Since 2026-11-27 the pack has a second, independent "can glide" attribute: [Apothic Attributes](/mods/apothic_attributes.md)' `apothic_attributes:elytra_flight`, which lets any chest item that doesn't decide for itself glide. No shared mixin target was found between the two; whether every flight item (Icarus wings, the vanilla elytra, gliders, jetpacks) still behaves is untested.

[^jar]: Installed jar caelus-neoforge-7.0.1+1.21.1.jar, mod metadata.
[^modrinth]: Modrinth project summary for caelus, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
