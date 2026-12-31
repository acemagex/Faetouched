---
title: Pack Visualizer Guide
summary: Building normalized pack data, running the local React/Vite visualizer on port 5178, tab routes and data sources, and maintenance rules.
kind: guide
status: active
updated: 2026-12-31
covers:
  - visualizer/README.md
  - visualizer/package.json
  - visualizer/scope.json5
  - visualizer/commands.json
relates_to:
  - knowledge/decisions/0010-pack-visualizer.md
  - knowledge/maintainer/job-board.md
  - knowledge/guides/garden-editor.md
---

# Pack Visualizer Guide

The visualizer (`visualizer/`) is a local-only React/Vite explorer (not deployed publicly; see [ADR 0010](../decisions/0010-pack-visualizer.md)). It consumes live in-game dumps from `minecraft/local/visualizer/` and `minecraft/local/dumps/` (written automatically on world load or `/reload` by `zz_dump_visualizer.js` and `zz_dump_registries.js`).

## Running Locally

Requires Node.js 24+ (used for native TypeScript stripping in `scripts/build-data.ts`):

```bash
npm --prefix visualizer install            # First time only
npm --prefix visualizer run data           # Build normalized JSON into visualizer/public/data/
npm --prefix visualizer run data:professions  # Rebuild professions.json alone (no game export needed)
npm --prefix visualizer run dev            # Start Vite dev server at http://localhost:5178
npm --prefix visualizer run typecheck      # Verify TypeScript cleanly
npm --prefix visualizer run build          # Verify production Vite bundle
```

In dev mode, the header's data-age indicator turns brass whenever the game has exported newer data; its **Rebuild** button calls `/__data/rebuild` (`vite.config.ts`) and reloads automatically.

## Routes & Data Sources

| Tab | Route | Primary Source |
|---|---|---|
| Recipe Tree | `/tree` | `visualizer/public/data/` + `visualizer/scope.json5` (ELK web-worker layout, made-from & used-in graphs) |
| Biomes | `/biomes` | Local biome dumps, `visualizer/biome-picks.json`, local biome screenshots (`minecraft/screenshots/`) |
| Biome Shots | `/biome-shots` | Dev-server review and framing UI for `/biome shots` screenshots (writes `visualizer/biome-picks.json`) |
| Machines | `/machines` | Normalized recipes grouped by recipe type, highlight mode (`/machines?hl=<key>`) |
| Ratios | `/ratios` | `src/shared/create-rates.ts` + `src/shared/ratio-plan.ts` (machine counts, RPM, SU stress) |
| Mods | `/mods` | `reference/modlist.csv`, `minecraft/mods/` jars, curated docs in `knowledge/technical/mods/`, and `reference/testpack-tiers.json` |
| Professions | `/quests` | `prototypes/professions/` (reference design viewer for FTB Quests layouts, pair matrix, ladders, materials) |
| Mobs | `/mobs` | Local mob catalog and baked 3D geometry (local-only, git-ignored) |
| Cast & Places | `/cast` | `visualizer/cast-and-places.json` (open-book worldbuilding/NPC sheets; saved atomically via `/__cast/mutate`) |
| Magic | `/magic` | `visualizer/magic-system.json`, the author's form for the parts of Cantrip, saved through the dev server (`src/tabs/magic.tsx`) |
| Magic editor | `/magic-editor` | `src/magic-editor/` ([README](../../visualizer/src/magic-editor/README.md)): edits Cantrip's data in `minecraft/kubejs/data/*/cantrip/` and the names in the pack's `en_us.json`, by Cantrip's own schemas |
| Effect editor | `/effect-editor` | `src/effect-editor/` ([README](../../visualizer/src/effect-editor/README.md)): Heddle's layered effects and shared layers as forms |
| Garden | `/garden` | `minecraft/kubejs/data/faetouched/trellis/` (Trellis's plants: a form, a plot preview by the mod's own rules, saves after a comparison through `/__garden/save`; see [Garden Plant Editor](garden-editor.md)) |
| Commands | `/commands` | `visualizer/commands.json` (single source shared with root `COMMANDS.md`) |
| Board | `/board` | Maintainer-only local `.board/` viewer (`tools/board-page.js` at `/__board`; see [Job Board](../maintainer/job-board.md)) |

## Saving in the Magic Editor

**How this works** in the tab is its help. It reads the repository's files itself, so it needs no `run data`, and it writes into the checkout whose dev server is running.

- **Before a save** it checks Cantrip's schemas and loader rules and shows every line that changes. A save writes all its files or none.
- **Last saves** takes a whole save back, as long as nothing has changed those files since ([how](../../visualizer/src/components/editor/README.md#saving)).
- **In a running game** `/reload` reads the data again. Names need a restart: F3+T hangs this pack with a world open ([Dev Loop](testing/dev-loop-and-author-checks.md)).

## Adding a Tab

1. **The page:** a component in `visualizer/src/tabs/<name>.tsx`. It reads the built data with `usePack()` of `src/lib/data.ts`. An editor of a suite mod's files gets a folder of its own instead ([shared pieces](../../visualizer/src/components/editor/README.md)).
2. **The route,** all in `visualizer/src/router.tsx`: import the component, add a `createRoute` with its `path`, and put that route into `routeTree`.
3. **The header:** a line in `TABS` of the same file. The order there is the order in the header, and the first nine get the keys `1` to `9`. A page without that line opens by its URL alone, as `/biome-shots` does.
4. **New data,** if it needs any: write it in `scripts/build-data.ts`, with its Zod schema in `src/shared/data.ts`.
5. **Links from other tabs:** `LINKS` in `src/lib/links.ts`, and the counts in `scripts/lib/links.ts`.
6. **Check** with `typecheck` and `build`, then look at it in a fresh browser tab. A worktree has no `node_modules` ([lessons](../lessons/visualizer.md)).
7. **Name it** in the table above.

## Maintenance Rules

- **Commands sync:** Edit `visualizer/commands.json` and run `node tools/commands.js` to regenerate `COMMANDS.md`. `node tools/verify.js` fails if `COMMANDS.md`, `commands.json`, or server command registrations drift.
- **Editing `cast-and-places.json` directly:** Increment both the edited entry's `rev` and the file's top-level `revision`, or an open browser tab will overwrite the edit without seeing a conflict.
- **No third-party asset commits:** Keep `minecraft/icon-exports-x32/`, `visualizer/public/data/`, `visualizer/node_modules/`, and `visualizer/dist/` out of git.
- **Build-data source paths:** `visualizer/scripts/build-data.ts` reads curated mod metadata recursively from `knowledge/technical/mods/` and test-pack tiers from `reference/testpack-tiers.json`.

## Sources

- Full visualizer usage, shortcuts, and tab mechanics: [visualizer/README.md](../../visualizer/README.md).
- Historical Phase 1–6 build diary: [0010-pack-visualizer-build-log.md](../archive/decisions/0010-pack-visualizer-build-log.md).
