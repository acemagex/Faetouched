---
title: Photon
summary: "LowDragMC's visual effects library and editor, which Multiblocked2 machines can use for particles and effects."
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/config/photon-client.toml
---

# Photon

**Mod ID:** `photon` `2.2.14` (`photon-neoforge-1.21.1-2.2.14-all.jar`)

## What it adds

- A visual effects library: particle and effect systems authored in an editor, which mods built on it can play.
- It bundles KilaGraph 21.1.0.20, and Multiblocked2 21.1.0.16; the game loads the newer one (seen 2026-12-25).

## Role in the pack

Installed by the author on 2026-11-20 as [Multiblocked2](../core-and-tooling/mbd2.md)'s optional effects library, so factory machines can show particles and effects. No pack effects exist yet.

Beside [Immersive Portals](../performance/immersive_portals.md) none of its effects show without Faetouched Fixes `1.30.0` ([why](../../../../fixes/docs/immersive-portals.md)).

## Dependencies

- **Requires:** [LDLib2](../core-and-tooling/ldlib2.md) (2.2.52 or later). KilaGraph is bundled inside the jar.
- **Required by:** the suite's [Cantrip](../../suite-bridges/suite-cantrip.md), from its 0.17.0 (2.2.13 or later, on servers too).
- **Optional for:** [Multiblocked2](../core-and-tooling/mbd2.md) and Heddle (2.2.14 or later: [its effects](../../../../suite/heddle/docs/scenes-picking-and-effects.md)).

## Config

- [photon-client.toml](../../../../minecraft/config/photon-client.toml): client-side settings.

## Integration points

- [Iris](../performance/iris.md): a shader compatibility bridge (`client/compat/iris`).
- [Heddle's effect files](../../../../suite/heddle/docs/effect-files.md): a layer of a spell's effect may be a Photon effect. What Photon's editor, files and licence allow: [the evidence](../../../../reference/research/2026-12-25-photon-backbone.md); how spell visuals are to be built on it: [Photon as the Effects Backbone](../../photon-effects.md).

## Test pack

`test`: the suite's Cantrip, which is in the test pack, requires it from 0.17.0. Its own file marks it for the client only, so a headless server leaves it out until a mod it loads needs it.

## Open questions

- Whether factory testing in the light pack should keep Photon, once machines use its effects.
- What its lights, trails and beams cost. Sprites are measured, without and with Complementary: [the evidence](../../../../reference/research/2026-12-25-photon-backbone.md), section 5.

## Sources

- Read in `2.2.11.a` and `2.2.12` (2026-12-10); what is newer names its version in the text. Installed version: `reference/modlist.csv`.
- Tracked pack files: `minecraft/config/photon-client.toml`.
