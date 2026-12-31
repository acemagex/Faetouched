# Faetouched visualizer

Local, author-only views of the pack: [decision 0010](../knowledge/decisions/0010-pack-visualizer.md).

## Use

1. In game, load a world or run `/reload`. `minecraft/kubejs/server_scripts/zz_dump_visualizer.js` writes `minecraft/local/visualizer/` (the KubeJS server log ends with `[visualizer] export done`).
2. Here, from the instance folder:

   ```
   npm --prefix visualizer install      (first time only)
   npm --prefix visualizer run data     (after every export or scope change)
   npm --prefix visualizer run dev      (opens on http://localhost:5178)
   ```

From Claude Code here, `/visualizer` does step 2 for you: it rebuilds the data when the export is newer (or with `/visualizer data`) and opens the app in the browser pane (`.claude/commands/visualizer.md`).

The header's data age turns brass when the game has exported since the data was built ("the game exported 5 min ago; this data is from 14 h ago"); its Rebuild button runs `npm run data` through the dev server and reloads (`vite.config.ts`, `/__data/status` and `/__data/rebuild`; dev server only).

## Keys

| Key | What |
|---|---|
| Ctrl+K | Search every tab: items, fluids, tags, recipes (by ID), recipe types, mods, biomes, mobs, and the professions design's entries. Enter shows a result's links, Enter again follows one; Backspace goes back |
| `/` | The tab's own search box |
| `1`–`9` | The first nine tabs, in header order |
| Alt+Up, Alt+Down | Previous and next entry on the Cast & places tab (works while typing too; `[` / `]` or `j` / `k` when outside a field) |
| Esc | Close the open panel (recipe, biome, professions entry), else clear the highlight |
| Alt+Left, Alt+Right | Back and forward: every view is a URL |

The sun and moon button in the header switches light, dark and the system's choice (remembered in this browser).

`npm run typecheck` runs TypeScript 7 (`tsc --noEmit`); `npm run build` type-checks and builds `dist/`.

## Files

| Path | What |
|---|---|
| `scope.json5` | What the progression uses: goal items (roots), always-in namespaces (whose recipes' inputs are traced like a root's), excluded mods and types, and the mods tab's variant generators |
| `scripts/build-data.ts` | Export → `public/data/*.json`, validated; run by Node 24's type stripping |
| `scripts/lib/adapters.ts` | One adapter per recipe format, and the generic fallback |
| `scripts/lib/biomes.ts` | `biomes.json`: biomes with base spawns, natural materials (ore and disk features with heights) and Ore Excavation veins; mobs with their drops |
| `scripts/lib/links.ts` | The cross-link index (`links.json`): for each key, where it appears, as counts; one contributor per family of links |
| `src/components/editor/` | The shared pieces of the data editors: forms drawn from the suite's own schemas, errors at the field, undo, the comparison before saving ([its README](src/components/editor/README.md)) |
| `src/magic-editor/` | The Magic editor tab (`/magic-editor`): Cantrip's spells, gems, glyphs, pairs, staff parts and curios as forms, and a staff bench ([its README](src/magic-editor/README.md)). The Magic tab beside it stays free text |
| `magic-staves.json` | The staves kept on the editor's bench (made by the first one kept; in git; the game doesn't read it) |
| `src/effect-editor/` | The Effect editor tab (`/effect-editor`): Heddle's layered effects and shared layers as forms, saved while the game plays them ([its README](src/effect-editor/README.md)) |
| `scripts/try-magic-editor.ts` | Tries the Magic editor in a real browser and takes its pictures |
| `src/garden-editor/` | The Garden tab (`/garden`): an editor for Trellis's plants with a plot to try them on ([its guide](../knowledge/guides/garden-editor.md)). `rules.ts`, `readers.ts` and `looks.ts` are the mod's own rules a second time, held to cases that the mod recorded; `garden.ts` is what a save writes, `problems.ts` what is wrong in plain words, `plot.ts` and `why.ts` the preview, `disk.ts` and `server.ts` the dev server's part (`/__garden`) |
| `src/shared/data.ts` | Zod schemas for the data files, shared by the build and the app |
| `src/shared/keys.ts` | The global keys (`item:`, `tag:`, `recipe:`, `type:`, `mod:`, …), one per entry in every tab |
| `src/shared/biome-index.ts` | Which biomes contain a key (a biome, mob, item or block), and how: the one rule for the index and the biomes tab |
| `src/shared/recipe-index.ts` | Which recipes contain a key, and how: the one rule the index counts by and the tabs list by |
| `src/tabs/` | One file per tab: machines, the recipe tree, mods, biomes, ratios, professions, mobs, cast and places, magic, commands, board (the garden's is in its own folder) |
| `commands.json` | The pack's command reference, hand-kept (B-201): the source of the Commands tab (`src/tabs/commands.tsx`, `/commands`) and of `COMMANDS.md` at the repository's root; `node tools/commands.js` writes that file and `--check` compares both with the code that registers commands (it runs in `node tools/verify.js`) |
| `src/tabs/cast.tsx` | The Cast & places tab (`/cast`): structured planning sheets per faction, rule, boss, mob, NPC, structure, biome and feature |
| `src/tabs/board.tsx`, `src/shared/board.ts` | The Board tab (`/board`, B-215): the jobs that the author, Claude and Antigravity give each other. Data and actions come from `tools/board-page.js` at `/__board`; what is done there is the author's word, so agents only look ([job board guide](../knowledge/maintainer/job-board.md)) |
| `src/shared/cast.ts` | Entry kinds, stable field definitions, Zod schemas, progress rules and mutation helpers for Cast & places |
| `src/lib/cast-store.ts` | Per-entry serialized auto-save queue, conflict detection and unload flush for Cast & places |
| `cast-and-places.json` | The author's cast and places entries and answers (in git; saved atomically by the dev server) |
| `magic-system.json` | The author's form for the parts of Cantrip, filled in on the Magic tab (in git; saved by the dev server) |
| `src/tabs/biome-shots.tsx` | The biome shots review page (`/biome-shots`): the pick flow and the list |
| `src/tabs/biome-balance.tsx` | Its Overworld balance chart |
| `src/shared/biome-shots.ts` | The shots' run log and the picks: schemas, file names, the crop |
| `src/shared/biome-conditions.ts` | A biome's worldgen conditions: temperature and moisture bands, landforms |
| `biome-picks.json` | The author's picks: biome ID → `{ file, crop }`, `"manual"` or `"disable"` (in git; saved by the dev server) |
| `src/lib/graph.ts` | The recipe tree's graph, built from the URL: what each node's two sides open to, the default recipe, paging, loops |
| `src/tabs/tree-start.tsx` | The tree's search and start page (goal items, recent start items, the pack's chains) |
| `src/lib/recent.ts` | The recently opened start items, kept in this browser |
| `src/lib/layout.ts` | ELK's layered layout, in elkjs's own web worker |
| `src/lib/machines.ts` | The machines for each recipe type (icons in the tree and the machines tab's Machine column): the machine, what it works with, others that can run it |
| `src/components/recipe-detail.tsx` | The recipe detail panel both tabs use |
| `src/lib/links.ts` | The links a right-click menu offers, with their counts and targets; the history format |
| `src/lib/jump.ts` | Following a link and recording it in the history |
| `src/components/entry-menu.tsx` | The one right-click menu, for any element with `data-entry="<key>"` |
| `src/components/history-strip.tsx` | The recent jumps in the header |
| `src/components/palette.tsx` | The Ctrl+K search (MiniSearch), whose results offer their menu's links |
| `src/components/states.tsx` | The loading, empty and error states every tab uses |
| `src/components/entry-header.tsx` | The head of a selected recipe, biome or mod: name, ID with copy, close |
| `src/components/data-age.tsx` | The header's data age, staleness and Rebuild button |
| `src/lib/shortcuts.ts` | The keys above |
| `src/lib/theme.ts` | Light, dark or system; `src/index.css` has the fae colours, with named ones for highlight, tag, fluid, raw material, loop and the dimensions |
| `scripts/lib/professions.ts` | `professions.json`: the professions design from `prototypes/professions/`, with where each material is made and used; `scripts/build-professions.ts` builds it alone |
| `src/shared/professions.ts` | Its schema, keys (`prof:`, `core:`, `path:`, `chain:`, `sig:`, `ms:`, `mat:`) and lookups |
| `src/shared/quest-layout.ts` | The design laid out as FTB Quests chapters and quests (positions, shapes, dependencies), by fixed rules |
| `src/tabs/professions*.tsx` | The professions tab: the shell, the quest book, the matrix and lanes, the ladders, milestones and materials; `src/components/profession-detail.tsx` is its panel, `prof-bits.tsx` its shared pieces, `src/lib/professions.ts` its helpers |
| `scripts/lib/textures.ts` | The icon fallback: items without an exported icon get the texture layers their KubeJS model names (an ore: vanilla base plus the pack's overlay), copied to `public/data/textures/` |

## The recipe tree

The start page has a search, the goal items from `scope.json5`, the start items you opened recently (remembered in this browser), and the pack's own items grouped by chain as their `faetouched:` recipe IDs are; "Open chain" opens the chain's own ingot (else its most used item) both ways. "Show in recipe tree" in a recipe's panel on the machines tab starts here too.

One item starts a web that grows either way. Hover a node for its arrows: ‹ what it is made from (to its left) and what it is used in › (to its right), each with its count. Click an arrow to open or close that side, shift-click to open the whole branch that way; clicking the node itself keeps going the way it was reached. An item opens on its left to its recipes: the chosen one (the default, or the one you clicked) opens with it, the others are dimmed until you click one (or open one's inputs with its own arrow). A recipe opens on its right to what it makes. A link that would close a cycle shows as a loop marker; hovering a node brightens its links. Quantities are on the links. The URL holds the whole web (`open`: `<key` made from, `>key` used in), so back, bookmarks and links work.

## The mods tab

Content mods (they register blocks or items; the pack's own `faetouched:` content and Minecraft first) and functional ones, grouped by their Mod concept's first tag; mods in `scope.json5`'s `mods.variants` are listed as functional but their grid still opens (it names Every Compat and Stone Zone, neither of them installed). A mod shows its concept's description, version, test-pack tier and a link to the concept on GitHub (as last pushed), the recipe types it adds, and a grid of its blocks and items: those in an in-scope recipe, or all with "Show everything". Each mod's grid is `public/data/mods/<namespace>.json`, loaded when opened. Click or right-click a tile for its links; "Open its mod" on any entry opens here with the tile outlined.

## The biomes tab

A bubble per biome, nested by dimension and biome mod (`d3-hierarchy` circle packing, `d3-zoom`), sized by how much data it has. The biomes the author disabled (a "disable" pick in `biome-picks.json`, decision 0012) sit in a Disabled zone of their own, always shown; a dashed outline marks one that still generates because its pick isn't applied yet (by hand: [biomes and injectors](../knowledge/world/worldgen/biomes-and-injectors.md); `tools/apply-biome-picks.js` only checks). Other biomes no dimension generates are hidden until "Show everything". Click a bubble to zoom to it and open its panel: base spawns by category with weight, share and group size (click a mob for its loot-table drops), natural materials with height range and frequency, and the Ore Excavation veins whose biome filter lets them generate there. Spawns are the biome's own lists after biome modifiers; In Control's runtime rules are not shown. The search box dims biomes whose name, mobs, materials or veins don't match; "Show biomes where it occurs" on an item or block, and "Spawns in" on a mob, light up the biomes that have it (`/biomes?hl=<key>`).

## Biome pictures

Taken in game (B-024, decision 0010). In a test world with cheats on, un-maximized, render distance about 10:

```
/biome shots start [filter]      resume the run (filter: parts of biome IDs, comma-separated)
/biome shots stop | status
/biome shots redo <filter>       shoot the matching biomes again
/biome shots restart             forget every result and start over
/biome shots reshoot <ids>       twelve shots of each biome (exact IDs): four at each of three places 10,000+ blocks apart;
                                 about seven IDs fit in one command, and a new run replaces one still going
/biome shots far [filter]        eight shots of each biome: four at each of two such places; no filter means Terralith's biomes and the 15 kept vanilla ones it changes
/biome shots surface [filter]    the same for the biomes whose ground TerraBlenderFix had buried (BS_SURFACE_LIST); review them with the Surface filter
```

The images stay in `minecraft/screenshots/` (git-ignored). A fresh clone has picks but no images, so its bubbles stay plain.

Review them at `/biome-shots` (the "Review shots" link on the biomes tab; it needs the dev server, as saving goes through it). **Pick** goes through the biomes left to do: press a shot's key or click it, drag the ring, Enter. **D** marks the biome for disable and **M** flags it for a manual screenshot; save that as the file name the page gives, in `minecraft/screenshots/`, and it comes back for framing. **Check again** walks the picked biomes the list shows (from To do, every picked biome), with **K** to keep each; the **New shots** filter lists the picked biomes shot again since their pick, whose pick shows as "an earlier shot" (not when a second reshoot or far run replaced the very file picked). Rebuild to see the pictures on the bubbles.

The Overworld balance chart counts each condition by what the review decided; clicking a segment reviews that portion. ▲ marks a condition the kept biomes have at under half the rate of all the overworld's biomes.

## The ratios tab

Pick an item, a rate and a rotation speed; it sizes every step of the item's recipe chain: machines, cycle time, slowest sufficient RPM and stress. Timing is in `src/shared/create-rates.ts` (Create 6.0.10, from its code), the chain arithmetic in `src/shared/ratio-plan.ts`; the tab builds its own graph from the recipes, with everything no recipe makes as a raw material. Its limits stand at the top of `src/shared/create-rates.ts`; check it with `node tools/test-create-rates.js`.

## The professions tab

The [professions](../knowledge/gameplay/professions/index.md) design (set aside as a plan on 2026-11-21, kept as reusable principles), theorycraft with nothing in game yet (B-040, decision 0010). Its data is `public/data/professions.json`, built from `prototypes/professions/` by `npm run data`, or alone, without the game's export, by:

```
npm --prefix visualizer run data:professions
```

Set `PROFESSIONS_DIR` to read another copy of that folder (a branch without the pair and trio files can try the main checkout's this way). A design file that isn't there is listed as missing in the tab's header, and anything the build can't place (a material in no palette) as a design warning; neither stops the build.

- **Quest book:** the design as FTB Quests would hold it. The Veil (the milestones, each fed by links to its nine parts), one chapter per profession (its five tiers left to right: core, the fork ◆ marked 1 since only one path can be done, path A above, path B below, the milestone part) and the crossings, a chapter of pair chains and one of trio chains per tier. Shapes follow the role (legend in the sidebar); dashed outlines are quest links, which double-click opens in their own chapter. Drag to pan, wheel to zoom. A selected quest's panel lists its FTB settings (shape, size, x and y, dependencies, the fork's `max_completable_dependents`).
- **Pair matrix:** above the diagonal each pairing's chain per tier, coloured by reward; below, how many trios share both professions. Beside it the trios of a tier as triangles on a ring of the nine; hover a profession to light its trios.
- **Tier lanes:** each tier's nine cores, fork questions and paths, with the tier's pair chains as arcs and trio chains as lines below.
- **Signatures:** each signature process as a ladder, the base at the bottom, its modulators above by tier (chain rewards marked).
- **Milestones** and **Materials** (gases first, with how many steps make, use and name each).

Click anything for the panel; a material in a step opens where it is made and used. A design material named like an item or fluid in the pack links to it, and that item's right-click menu offers "Design materials of this name".

## The cast and places tab

The author's working sheets for the pack's factions, shared rules, bosses, mobs, NPCs, structures, biomes and world features (B-198), seeded from `reference/research/2026-12-14-author-cast-and-places.md` with each entry's original note kept word for word and read-only beside the fields. Field definitions live in `src/shared/cast.ts` with stable IDs; answers live in `visualizer/cast-and-places.json` (in git), so an agent can read an entry straight from the file without opening the app.

Entries can carry more than one kind (for example Mob + Tameable / Mount, Boss + Event, or Faction + NPC) and show only the sections that apply to those kinds; changing kinds never deletes answers stored in other kinds' fields, which stay in the file and appear under a collapsible review block at the bottom. Progress is tracked as Untouched, Part filled, or Ready to build (which only the author sets), with filters by progress, kind, open questions and search text, all held in the URL. Adding, renaming, re-kinding, linking, noting open questions and removing (with confirmation) all save through the dev server (`GET /__cast`, `POST /__cast/mutate` in `vite.config.ts`), one entry's changed fields at a time, written atomically via temp file and rename with per-entry revision checks so a stale browser tab cannot overwrite newer edits. The open entry stays open when an edit or a filter takes it out of the list, and a half-typed question or name waits on its entry (a pencil in the list) until it is added or cancelled.

Editing `cast-and-places.json` by hand (an agent, say): raise the entry's `rev` and the file's `revision` with each change, or an open browser tab neither shows the change nor sees the conflict and saves over it. Keys the schema doesn't know are dropped at the next save, except inside an entry's `fields`.

## Links between tabs

Right-click any entry (an icon, a tree node, a recipe row, a recipe type) for its links, each with how many results it has: the recipe tree (made from, used in), highlight in machines, open in machines, copy ID. Only links with results are listed; one with nothing in scope but results outside it says so and opens with "Show everything" on. Highlight mode (`/machines?hl=<key>`) lists only the recipes containing the item, fluid or tag, with match counts per type, and outlines the matching slots (dashed: through a tag it belongs to). The last 8 jumps show in the header (`jumps` in the URL); click one to go back to it.

A new tab adds its links to `LINKS` in `src/lib/links.ts`, their counts as a contributor in `scripts/lib/links.ts`, and `data-entry` on its entries. The professions tab is the exception: its counts come from `professions.json` at view time, since that file is rebuilt on its own.

Not in git: `node_modules/`, `dist/` and `public/data/` (built from the export). Icons are served from `minecraft/icon-exports-x32/` (git-ignored) at `/icons/`. To make them, run `/iconexporter export 32` in the game (Icon Exporter), again after new items came in; where it has none, the pack's own items fall back to their KubeJS textures (`scripts/lib/textures.ts`), and anything else shows a lettered tile.
