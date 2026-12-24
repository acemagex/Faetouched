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

## Editors

An editor lets the author change one mod's data files as forms. All of them share `src/editor/` (page) and `server/` (dev server); a new one adds only what is its own.

- **The mod's schemas are the only rules.** `suite/<mod>/schemas/` (with `kinds.json`) decides which fields there are, their limits, choices and help text, through the same validator `tools/suite-schemas.js` uses (`tools/lib/json-schema.mjs`). Never write a field, a limit or a list of choices into an editor: put it in the schema. The header of `src/editor/schema.ts` says how a schema steers the form (`description`, `title`, a definition named `<kind>Id`, `anyOf` of described constants, `if`/`then` on a choice).
- **Its source:** a `DataFiles` in `EDITORS` in `vite.config.ts`: a name, the mod, the layers (lowest first, one with `write: true`) and each kind's folder.
- **Its page:** `createEditor(name)` once, outside React; `useEditorPage`, then `EditorBar`, `FileList`, `NewFile` and `FileView` from `src/editor/parts.tsx`. `useOwnChoices` fills the lists for fields that point at the editor's own files; pass more lists (items, creatures) from `reference/dumps/`. `FileView`'s `row` lets a page draw its own control at a place, `skip` leaves one out of the form, `children` puts anything above it. A box that holds text the editor doesn't (a search) carries `data-own-undo`, so Ctrl+Z stays its own.
- **A `Judge`** (`server/data-files.ts`) asks the mod's own loader, for what no schema can say. A save the judge refuses isn't written, and none is written while a source that has one can't ask it. A judge that has to be built first gives `ready` in the source's `extra`: it answers at once with `busy` and a `why` in plain words, and the page looks again until it is ready.
- **Saving:** drafts live in the browser (undo, redo, kept over a reload) until "Compare and save" writes them, all or none, and only over the files they were begun from. What a save replaced stays in `visualizer/.saves/` (not in git), so it can be taken back.
- **Content is the author's:** a new file starts with empty fields ("Fill this in."), never with a guess. Examples are marked as such.
- **Tests:** `node tools/test-editor.js` (in `verify.js`) runs `src/editor/*.test.ts`, `server/*.test.ts` and any `*.editor.test.ts` with no npm package, so what they import may import none; `store.test.ts` needs zustand and is skipped where it isn't installed (GitHub's checks), so run it here after a change to the store.
