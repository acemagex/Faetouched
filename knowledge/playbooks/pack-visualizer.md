---
type: Playbook
title: Pack visualizer guide
summary: How to build data, run, and maintain the local React/Vite pack visualizer in visualizer/.
tags: [tooling, visualizer, recipes, worldgen]
status: stable
updated: 2026-12-19
files: [../../visualizer/README.md, ../../visualizer/package.json, ../../visualizer/scope.json5, ../../visualizer/commands.json]
---

# Running Locally

Requires Node.js 24+ and local game exports under `minecraft/local/visualizer/` and `minecraft/local/dumps/` (written automatically on world load or `/reload` by `zz_dump_visualizer.js` and `zz_dump_registries.js`).

```bash
npm --prefix visualizer install         # First time only
npm --prefix visualizer run data        # Build normalized JSON into visualizer/public/data/
npm --prefix visualizer run dev         # Start local Vite dev server
npm --prefix visualizer run typecheck   # Verify TypeScript cleanly
npm --prefix visualizer run build       # Verify production Vite bundle
```

# Tabs & Data Sources

| Tab | Route | Primary Source |
|---|---|---|
| Recipe Tree | `/tree` | `visualizer/public/data/` + `visualizer/scope.json5` (ELK web-worker layout, made-from & used-in) |
| Machines | `/machines` | Normalized recipes grouped by recipe type, highlight mode (`/machines?hl=<key>`) |
| Ratios | `/ratios` | `src/shared/create-rates.ts` + `ratio-plan.ts` (machine counts, RPM, stress) |
| Mods | `/mods` | `reference/modlist.csv` + `reference/mod-meta.json` |
| Biomes | `/biomes` | Local biome dumps, `visualizer/biome-picks.json`, local biome shots |
| Mobs | `/mobs` | Local mob catalog and baked 3D geometry (local-only, git-ignored) |
| Commands | `/commands` | `visualizer/commands.json` (shared single source with root `COMMANDS.md`) |
| Cast & Places | `/cast` | `visualizer/cast-and-places.json` (open-book worldbuilding/NPC tracker) |
| Professions | `/professions` | `prototypes/professions/` (reference design view) |
| Board | `/board` | Maintainer-only local `.board/` viewer (`tools/board-page.js`) |

# Maintenance Notes

- **Commands sync:** Edit `visualizer/commands.json` and run `node tools/commands.js` to regenerate `COMMANDS.md`; `node tools/verify.js` fails if they drift.
- **No third-party asset commits:** Keep `minecraft/icon-exports-x32/`, `visualizer/public/data/`, and `visualizer/dist/` out of git.
- **Historical context:** Architectural decision in [0010 Pack visualizer](/decisions/0010-pack-visualizer.md); full Phases 1–6 build log in [archive/decisions/0010-pack-visualizer-build-log.md](/archive/decisions/0010-pack-visualizer-build-log.md).
