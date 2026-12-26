---
title: Technical Reference
summary: Pack scripting APIs, Multiblocked2 formats, custom suite integration bridges, and curated third-party mod technical notes.
kind: router
status: active
updated: 2026-12-20
---

# Technical Reference

Implementation-level reference for writing KubeJS scripts, authoring Multiblocked2 machines, wiring custom suite mods into Faetouched, and integrating curated third-party mods.

| Subdomain | Scope |
|---|---|
| [Scripting & Recipe APIs](scripting/index.md) | KubeJS 7 events, recipes, blocks/GUIs, Create/mod hooks (incl. Create Heat JS), and live pack recipe types |
| [Multiblocked2 (MBD2)](mbd2/index.md) | Machine design, KubeJS events/testing, JSON-to-NBT generator format, NBT compound reference, and Create kinetic machines |
| [Suite Pack Bridges](suite-bridges/index.md) | Thin Faetouched integration bridges linking to standalone docs in `suite/<mod>/docs/` |
| [Photon as the Effects Backbone](photon-effects.md) | Draft design: spell visuals made in an editor that extends Photon's, played by Heddle, with the build order |
| [What Makes the Pack Hitch](hitches.md) | The measured causes of frames and ticks that stand still, rules for our own mods and scripts, how to measure a change |
| [Curated Third-Party Mods](mods/index.md) | Deep-dive integration, config, and compatibility notes for 51 pillar and customized pack mods |

For the complete auto-generated table of all 280+ enabled and disabled mods, see [Generated Reference](../generated/index.md). For runtime compatibility patches, see [Faetouched Fixes](../../fixes/docs/index.md).
