# Pack Visualizer — Agent Guide (`visualizer/`)

Local Vite + React 19 + TypeScript 7 web app for browsing recipes, biomes, mobs, commands, professions, and lore during pack development.

## Commands

```bash
npm --prefix visualizer run typecheck   # TypeScript check (tsc --noEmit)
npm --prefix visualizer run build       # Production Vite bundle check
npm --prefix visualizer run data        # Rebuild visualizer JSON from local Minecraft exports
npm --prefix visualizer run dev         # Start local dev server
```

## Key Rules

- **Local-only runtime exports:** `visualizer/public/data/` and `minecraft/local/visualizer/` are git-ignored. Never commit exported third-party mod icons (`minecraft/icon-exports-x32/`) or extracted third-party mob models/textures.
- **Commands source of truth:** `visualizer/commands.json` drives both the Commands tab and root `COMMANDS.md` (verified by `node tools/commands.js --check`).
- **Cast & Places:** `visualizer/cast-and-places.json` is tracked publicly as open-book design data; keep edits clean and schema-valid.
