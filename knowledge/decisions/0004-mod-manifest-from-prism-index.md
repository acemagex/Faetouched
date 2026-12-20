---
title: "0004 Mod Manifest From Prism Metadata"
summary: Track Prism's mods/.index/*.pw.toml metadata and a generated reference/modlist.csv instead of committing 500 MB of mod jars.
kind: decision
status: active
updated: 2026-12-20
covers:
  - tools/modlist.ps1
  - reference/modlist.csv
relates_to:
  - knowledge/decisions/0014-tester-pack-on-packwiz.md
---

# 0004 Mod Manifest From Prism Metadata

## Context

Mod jars total ~500 MB and cannot live in git, yet contributors, CI, and ID validators need an exact, diffable record of every installed mod ID, version, and enabled state.

## Decision

- Track `minecraft/mods/.index/` (Prism's packwiz-format `.pw.toml` metafiles holding source, version, and hashes).
- Track `reference/modlist.csv`, generated from the installed jars by `tools/modlist.ps1`, capturing mod IDs, enabled state, and manually added jars.
- Defer full packwiz adoption until distribution builds are needed (subsequently fulfilled for tester builds by [ADR 0014](0014-tester-pack-on-packwiz.md) via `tools/testpack.js`).

## Consequences

- Rerun `tools/modlist.ps1` after every mod addition, removal, or version bump so git diffs stay exact.
- Any manually installed jar without a `.pw.toml` blocks `tools/testpack.js` until metadata is added.

## Revisit If

- Public modpack releases require switching directly to upstream `packwiz` CLI exports.

## Sources

- Archived v1 ADR: [0004-mod-manifest-from-prism-index.md](../archive/decisions-v1/0004-mod-manifest-from-prism-index.md).
