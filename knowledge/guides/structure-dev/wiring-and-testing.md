---
title: Structure Pool Wiring, Testing & Roadmap
summary: CLI commands for layout, validation, export, and pool wiring, in-game placement tests, open tooling slices, and release exclusions.
kind: guide
status: active
updated: 2026-12-24
covers:
  - tools/structure-dev.js
  - tools/test-structure-dev.js
  - minecraft/kubejs/data/faetouched/worldgen/structure/fae_treehouse_village.json
relates_to:
  - knowledge/guides/structure-dev/authoring-and-spec.md
  - knowledge/world/structures/tools-and-rules.md
---

# Structure Pool Wiring, Testing & Roadmap

## CLI Workflow (`tools/structure-dev.js`)

Run all commands from the repository root (or target worktree):

```bash
node tools/structure-dev.js layout structures/<name>/spec.json
node tools/structure-dev.js check structures/<name>/spec.json
node tools/structure-dev.js export structures/<name>/spec.json --world "<save-folder>"
node tools/structure-dev.js wire structures/<name>/spec.json
node tools/test-structure-dev.js
```

- **`layout`:** Generates the dev functions (`layout`, `fill`, `build`) and any missing placeholder `.nbt` files. Keeps existing pieces; `--force-placeholders` writes them again, except pieces marked `author` in `manifest.json`. Stops immediately if `manifest.json` is unreadable.
- **`check`:** Validates `spec.json` (box dimensions `<= 48`, jigsaws sitting on the faces they exit through, known connectors, valid targets), verifies the exploded plan (opposing jigsaws, matching parent target / child name, no overlapping boxes), checks that dev functions are current, and runs `wire --check`.
- **`export --world "<folder>"`:** Reads `<world>/generated/faetouched/structures/<name>/` (also checking `structure/`, with `structures/` taking precedence). Skips pieces whose block IDs and jigsaw data still match their placeholder (ignoring block-state-only differences such as rotated stairs). Copies matching builds into the pack, marks them `author` in `manifest.json`, and prints block diffs (`-x,y,z=block`, `+x,y,z=block`) so accidental world changes (such as dropped lanterns) stand out. Exits `1` without copying if size or jigsaw connectors changed — update `spec.json` or re-run with `--accept` once confirmed.
- **`wire`:** Re-run after every export or spec edit. Reads jigsaws directly from the `.nbt` files (including author builds) and verifies:
  - Every referenced pool exists and is used.
  - Every piece in a pool can join every jigsaw drawing from it (`up` ↔ `down`, any horizontal side ↔ any horizontal side, matching target name).
  - Every piece is reachable from `start_pool` within `size` steps.
  - Child pieces joining inside a parent's box (e.g., houses on deck pads) fit completely inside the parent under at least one rotation (errors if no piece in the pool fits; logs a note if only some fit).
  - Enforces two stricter invariants than vanilla: one pool per connector target, and no external pool references.
  - Writes nothing if any check fails; reports stale generated files for removal via `tools/recycle.ps1` without deleting them.

## Testing Structures in Game

`/place structure` pastes into already-generated chunks, testing layout, YUNG's engine, terrain adaptation, and biome checks — but **not** real worldgen order or Structurify placement gates. Test in stages:

1. **Multi-terrain `/place` sweeps:** Run `/place structure faetouched:<name>` repeatedly on slopes, riverbanks, and dense forest (Biomes O' Plenty / Terralith with Dynamic Trees). `/place` checks the structure's `biomes` list and fails outside matching biomes.
   - **Command Structures** (`command_structures` in [Mod Catalog](../../generated/mod-catalog.md), permission level 2): `/spawnpieces <path> [location] ...` lays out all piece variants in rows; `/fillstructurevoid <radius>` fills empty box volume with `structure_void`. Do **not** use `/spawnstructure` for YUNG-engine structures — it calls vanilla's jigsaw engine (reach 80, no terrain adaptation, skips YUNG settings/pieces).
2. **Dynamic Trees clearance check:** Set `debug = true` under `[debug]` in `minecraft/config/dynamictrees-server.toml` to mark tree spawn attempts with concrete circles and verify clearing filters.
3. **Real worldgen check (once a structure set exists):** Pregenerate chunks with Chunky, `/locate`, and fly copies. Enable `/structurify debug enable` (`debug_mode flatness|biome|overlap`) to visualize placement check samples.
4. **Log & performance audit:** Search `latest.log` for `"Detected setBlock in a far chunk"` and `"Couldn't find template pool"`, and capture a Spark profile if chunkgen slows.

## Pending Tooling Slices & Release Checklist

- **Structure sets:** Intentionally omitted while pieces are placeholders. When promoting a structure to natural generation, assign a unique salt and minimum distance from `0, 0`.
- **Per-piece terrain adaptation & processors in `wire`:** Add YUNG's `enhanced_terrain_adaptation` (`yungsapi:none` on elevated pieces) and per-piece processor lists.
- **Offline assembly simulator (Slice 3):** Monte Carlo assembly checking piece distributions, dead ends, `max_distance_from_center`, and cross-piece collisions.
- **Large pieces & per-biome palettes (Slice 4):** Huge Structure Blocks (`hugestructureblocks` in [Mod Catalog](../../generated/mod-catalog.md)) raises structure-block bounds to `512`, so `tools/structure-dev.js check` needs its 48-block cap updated when big pieces are authored. Note that YUNG's jigsaw reach stays capped at `128` (and chunks only scan 8 chunks out for structure starts).
- **Before public release:** Exclude `minecraft/config/paxi/datapacks/faetouched_structure_dev/` and `minecraft/kubejs/server_scripts/structure_dev.js` from player-facing release builds so Paxi does not advertise the Structure Dev world type to players.

## Open Questions

- Resolving terrain-seating quirks observed on first village `/place` passes (rigid tree decks over uneven terrain, `beard_thin` 4–6 block fill limit, water-crossing paths, and forest canopy/Dynamic Trees branch intrusion — candidate fixes ranked in `reference/research/2026-11-24-structure-generation.md`).
- Whether Structurify placement checks run during manual `/place structure` calls.

## Sources

- Archived v1 snapshot: [structure-dev.md](../../archive/v1-snapshots/playbooks/structure-dev.md).
