---
title: Generated Reference
summary: Auto-generated machine-synced reference artifacts maintained by tools/gen-docs-index.js and tools/testpack-list.ps1.
kind: router
status: active
updated: 2026-12-20
---

# Generated Reference

Deterministic reference pages generated directly from repository manifests. Do not edit generated pages by hand — run the owning generator after updating `reference/modlist.csv`, curated mod notes, or `reference/testpack-tiers.json`.

| Document | Generator & Purpose |
|---|---|
| [Mod Catalog](mod-catalog.md) | `node tools/gen-docs-index.js --write` — complete index of every enabled and disabled mod from `reference/modlist.csv`, linking custom suite/fixes docs and curated third-party mod notes |
| [Test Pack Drop Lists](testpack-drop-lists.md) | `powershell -ExecutionPolicy Bypass -File tools\testpack-list.ps1 -Write` — enabled jars dropped for the `test` and `light` pack tiers |
