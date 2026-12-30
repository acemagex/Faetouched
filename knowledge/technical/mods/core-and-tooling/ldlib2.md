---
title: LDLib2
summary: "LowDragMC's library for rendering, GUIs, particles and syncing, behind Multiblocked2 and Photon."
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/config/ldlib2-client.toml
---

# LDLib2

**Mod ID:** `ldlib2` `2.2.52` (`ldlib2-neoforge-1.21.1-2.2.52-all.jar`)

## What it adds

- A library for rendering, GUIs, particles and data syncing, used by LowDragMC's mods.
- Modrinth lists it under the `ldlib` project, which covers both LDLib generations; the 1.21.1 NeoForge files are LDLib2 (`ldlib2-neoforge-1.21.1-*`).
- It bundles Kotlin's standard library and two layout libraries, taffy and yoga.
- It keeps editor projects for the mods built on it under `minecraft/ldlib2/assets/<mod>/` (Multiblocked2's machines among them).

## Role in the pack

Library needed by [Multiblocked2](mbd2.md) and [Photon](../content-and-qol/photon.md). Installed on 2026-11-20, after Multiblocked2 failed to load without it: Modrinth's dependency list for Multiblocked2 21.1.3 leaves it out.

## Dependencies

- **Required by:** [Multiblocked2](mbd2.md) (2.2.46 or later), [Photon](../content-and-qol/photon.md) (2.2.52 or later), the suite's [Cantrip](../../suite-bridges/suite-cantrip.md) (2.2.49 or later, for its screens).
- **Optional / integrates with:** [JEI](../../../archive/mods-legacy/jei.md).

## Config

- [ldlib2-client.toml](../../../../minecraft/config/ldlib2-client.toml): client-side settings.

## Integration points

- [EMI](emi.md): EMI support in its item, fluid and scene widgets and an EMI recipe slot widget (`integration/xei/emi`), plus a mixin into EMI's recipe screen.
- [JEI](../../../archive/mods-legacy/jei.md): JEI support in the same widgets (`integration/xei`).
- [KubeJS](kubejs.md): `LDLibKubeJSPlugin` and KubeJS block UI menus (`integration/kjs`).

## Test pack

`light`: required by [Multiblocked2](mbd2.md), which is in the light pack.

## Open questions

- None recorded.

## Sources

- Read in `2.2.46.a`; what is newer names its version in the text. Installed version: `reference/modlist.csv`.
- Tracked pack files: `minecraft/config/ldlib2-client.toml`.
