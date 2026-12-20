---
type: Decision
title: 0010 Pack visualizer
description: Proposal: a local web app with four linked tabs (recipe tree, biomes, machines and recipes, mods), fed by a KubeJS dump of the game's final state and filtered to the progression the pack uses; built on React, React Flow, D3, Base UI and TanStack. The author's answers and library choices recorded (2026-10-27); phases 1 and 2 (exporter, data build, app shell, machines tab) built in B-015; phase 3 (the recipe tree) built in B-016; phase 4 (cross-linking: global keys, the links.json index, right-click menus, highlight mode, history) built in B-019; phase 5 (the mods and biomes tabs) built in B-020; phase 6 (polish: the fae theme, data age with rebuild, Ctrl+K search, keys, shared states, an icon fallback) built in B-021; the author's refinements (a two-way recipe web, a start page, the scope following the pack's recipes, a Machine column) built in B-023; biome pictures (captured in game, a pick-and-frame review page, a balance chart) built in B-024; a professions tab (the design as an FTB Quests book, the pair matrix, tier lanes, signature ladders, milestones and materials) built in B-040.
tags: [tooling, recipes, worldgen, visualizer]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-25T21:23:04Z }
sources:
  - id: dumpscript
    resource: ../../minecraft/kubejs/server_scripts/zz_dump_registries.js
    title: The pack's existing registry dump script (JsonIO to minecraft/local/dumps/, re-runs after /reload)
  - id: recipetypes
    resource: /apis/recipe-types.md
    title: Recipe types concept: 55 recipe types, their machines, and the non-recipe machines
  - id: modmeta
    resource: ../../reference/mod-meta.json
    title: Generated metadata for the 254 mods (authors, compat, configs, recipe_types_used)
  - id: dumps
    resource: ../../reference/dumps/
    title: Registry dumps (item, block, fluid, entity_type, recipe_type, recipe_serializer) and tag names
  - id: exporter
    resource: ../../minecraft/kubejs/server_scripts/zz_dump_visualizer.js
    title: The visualizer exporter; results from a world load and two /reloads (2026-10-27)
  - id: visualizer
    resource: ../../visualizer/README.md
    title: The visualizer app (phases 1 and 2, B-015): how to run it, and its files
  - id: research
    resource: ../../reference/research/2026-10-27-visualizer-research.md
    title: "Researcher report (2026-10-27): icon exporters, npm library versions, KubeJS 7 export calls"
  - id: tree
    resource: ../../visualizer/src/tabs/tree.tsx
    title: The recipe tree tab (B-016), with src/lib/graph.ts (the graph from the URL), layout.ts (ELK) and machines.ts
  - id: mods
    resource: ../../visualizer/src/tabs/mods.tsx
    title: The mods tab (B-020), with the mods section of scripts/build-data.ts
  - id: biomes
    resource: ../../visualizer/src/tabs/biomes.tsx
    title: The biomes tab (B-020), with scripts/lib/biomes.ts (biomes.json) and src/shared/biome-index.ts
  - id: links
    resource: ../../visualizer/src/lib/links.ts
    title: The links each right-click menu offers (B-019), with scripts/lib/links.ts (the index) and src/shared/keys.ts (the global keys)
  - id: b040
    resource: ../../visualizer/src/tabs/professions.tsx
    title: The professions tab (B-040), with scripts/lib/professions.ts (professions.json) and src/shared/quest-layout.ts (the quest book)
---

# The author's answers (2026-10-27)

- **Scope by goal items: yes.** The roots fill in as the progression is built.
- **Sharing: none.** A tool for the author only; nothing is published.
- **All four tabs now, biomes included**, knowing they will change as the pack develops. Tabs may start bare; what matters is that each tab's functionality can be verified, then adjusted to the pack as both grow.
- Node.js is installed (v24.22.1).

# Phases 1 and 2 built (B-015, 2026-10-27)

What exists, in `visualizer/`:[^visualizer]

- **Data build** (`npm run data`, Node 24 running TypeScript directly): reads the export, the registry dumps, `reference/modlist.csv`, the English language files of every enabled jar and the vanilla client jar, and the icon folder; normalizes every recipe; validates the seven data files with the Zod schemas in `src/shared/data.ts` before writing any, so a bad build keeps the last good data (the per-namespace raw recipe files for the detail panel are copied as read, without the exporter's `_recipe_type`). About 1.7 s for 23,383 recipes.
- **Adapters:** Create processing (also Create Diesel Generators, same format), sequenced assembly, shaped grids (vanilla, mechanical crafting and look-alikes), shapeless, cooking, stonecutting, smithing, no-field "special" recipes, and the generic fallback, which reads 1,478 recipes (Farmer's Delight cutting 744, Framed Blocks 249, Extended Wrenches 189, Just Enough Breeding 139, and smaller types). Those types are the next adapters to write when the pack uses them.
- **Scope:** `scope.json5` has no roots yet and no `faetouched:` recipes exist, so nothing is in scope and the app shows everything, saying why. Every Compat, Stone Zone and Chipped are excluded from root tracing.
- **Names and icons:** names for 16,615 of the referenced items, fluids and tags; icons for 16,035, served from `minecraft/icon-exports-x32/` at `/icons/` rather than copied. Almost all referenced items and fluids without an icon are Every Compat and Stone Zone variants (8,438 of 8,734), whose language entries are generated at runtime; the app shows a readable form of the ID.
- **App:** Vite 8, React 19, TypeScript 7 (`tsc --noEmit` clean), Tailwind 4, shadcn/ui on Base UI (its `cn` package replaces clsx and tailwind-merge), TanStack Router with code-based routes and Zod-validated search params. Four tabs: the machines tab works; tree, biomes and mods are placeholders. The header shows the export's time and any build warnings.
- **Machines tab:** recipe types grouped by mod with counts (an amber dot marks types the generic fallback read), a recipe table on TanStack Table 9 (`useTable`, `tableFeatures`, `createSortedRowModel`) with TanStack Virtual rows and a word search over IDs and names (a plain filter; MiniSearch, in the library table, is not installed until fuzzy search is needed), and a detail panel: inputs and outputs with icons, quantities and chances, time, the adapter, and the recipe's own JSON. Every view is a URL (`/machines?type=create:crushing&recipe=...`). Checked in the browser on 2026-10-27.

# Phase 3 built (B-016, 2026-10-28)

The recipe tree, in `visualizer/`:[^tree]

- **Libraries:** React Flow (`@xyflow/react` 12.12.0), ELK (`elkjs` 0.12.0) and Motion 14.2.0, each pinned to a release at least two weeks old (elkjs 0.13.0 came out that day). The research's advice to run `elk.bundled.js` inside a worker does not hold: inside a worker it sees no document and turns itself into the worker end, so `new ELK()` fails (`_Worker is not a constructor`). The app loads elkjs's own `elk-worker.min.js` by URL through `elk-api`, so the layout still runs off the main thread.
- **One node per thing.** Items, tags and recipes are keyed by what they are: an input two recipes share is one node with two links, and opening it opens it everywhere. Links follow the material, input to output, so ELK lays both directions out left to right: "made from" ends at the start item on the right, "used in" starts from it on the left. Quantities (count, mB, chance) sit on the links, since a shared item has a different count in each recipe; the "item nodes show count" in "Recipe tree" below moves there.
- **Made from:** an item opens to all its recipes, 12 a page. The chosen one opens with it and shows its inputs; the others are dimmed, each showing small icons of its inputs so alternatives compare without opening them, and clicking one makes it the choice. The default choice, in order: in scope; doesn't take the item itself; isn't un-crafting (iron ingot from its block or nuggets); makes the item as its main, certain output; isn't a faster copy of smelting; comes from the item's own mod; fewest inputs. A tag opens to its members, the tag's own mod and Minecraft first.
- **Used in:** an item opens to the tags it belongs to (those something uses) and the recipes that take it, 12 a page; a recipe node leads with what it makes, its machine as a badge, and opens to its outputs. When an item or tag has more than 6 recipe uses from more than one mod, they gather under one node per mod (the mod of what each recipe makes), most uses first, and a click opens that mod's recipes (the author's request, 2026-10-29): iron ingot shows its 2 tags and 26 mods, Every Compat first with 62.
- **Leaves and loops:** "raw material" (no recipe makes it), "outside scope" (recipes exist, none in scope), "used in nothing", "empty tag". A link back to a node on the current path becomes a loop marker naming it, and clicking the marker pans to it: the precision mechanism's sequenced assembly also yields cogwheels as salvage, so under the precision mechanism it is a cogwheel recipe that loops.
- **Large fan-out:** iron ingot is used in 148 recipes and two tags (136 and 20 more uses). A "more" node shows 12 more per click and all of them on shift-click; the drawing stops at 600 nodes and says so. Sequenced assembly's result chances are weights (the product 120, each salvage 1 to 8), shown as shares (80%).
- **Clicks and moves:** click opens or closes one level; shift-click opens the whole branch, following the chosen recipes (at most 150 nodes and 16 levels in "made from", 80 and 6 in "used in"). After each change the clicked node stays in place while the rest glide to the new layout (Motion, 0.4 s), new nodes grow out of the node that opened them, and the view pans to them if they land off screen.
- **URL** (until B-023, which replaced `dir` with side keys; see "The author's refinements" below): `/tree?item=…&dir=down|up&open=[…]&pick={…}&page={…}&recipe=…&all=…`. Nodes no longer drawn drop out of `open` and `page`, except when the scope switch changes, which only filters. The machines tab's "Show in recipe tree" opens the tree at a recipe's first output with that recipe chosen and its panel open; the shared detail panel (`recipe-detail.tsx`) opens from a recipe node's ⓘ and links back to the machines tab.
- **Machine icons:** `src/lib/machines.ts` maps 35 recipe types and the extruder's serializer to a machine item, every ID confirmed in `reference/dumps/item.txt`; the other types show a cog.
- Checked in the browser by Claude on 2026-10-28 (precision mechanism, andesite casing, iron ingot used in with paging, a loop, the round trip with the machines tab, the scope switch); `tsc --noEmit` and `vite build` clean. Checked by the author on 2026-10-29 (B-016 done).

# Phase 4 built (B-019, 2026-10-29)

Cross-linking, in `visualizer/`:[^links]

- **Global keys:** `src/shared/keys.ts` keeps the key forms the data already used (`item:`, `fluid:`, `block:`, `tag:` for item tags, `fluid_tag:`, `block_tag:`) and adds `recipe:`, `type:` and `mod:`; `biome:` and `mob:` are reserved for phase 5. The tree's own node keys (`group:`, `more:`, `loop:`) are not entries.
- **The index:** the data step writes `links.json` (3.5 MB, 38,945 keys): for each key, counts by link name as [with everything, in scope]: `made`, `used`, `viaTag` (only through a tag it belongs to), `any`, `tags`, `members`; `recipes` for types and mods. Each family of links is one contributor function in `scripts/lib/links.ts`, so the biomes tab adds its own. The counts and the tabs share one rule for which recipes contain a key (`src/shared/recipe-index.ts`, now also behind the recipe tree), so a menu's count is what its link opens: iron ingot, 3 in scope (319 with everything); the precision mechanism, 51.
- **One menu:** any element with `data-entry="<key>"` opens it, the innermost under the pointer winning; elsewhere the browser's own menu shows. It is Base UI's plain `Menu` placed at the pointer, because Base UI's context-menu trigger blocks the browser menu everywhere inside it, text fields included. Entries: every icon; tree item, tag, recipe and mod-group nodes; recipe rows; recipe types; the detail panel's title and type badge. Links (`src/lib/links.ts`): made from and used in (recipe tree), show a recipe in the tree, highlight in machines, open in machines, and copy ID (tags with `#`, as KubeJS writes them). Only links with results show; one with nothing in scope but results outside it says "outside scope" and opens with "Show everything" on. "Open its mod" and "Show biomes" are each one more entry in `LINKS` once phase 5's tabs exist.
- **Highlight mode** (`/machines?hl=<key>`): only recipes containing the key are listed, with a banner, match counts per recipe type (types without one dimmed) and the matching slots outlined, dashed for a match through a tag. It works with the type filter and the search box. Listing only the matches, rather than every recipe with the matches lit, was Claude's call in the approved plan: among 23,494 recipes, lit matches are hard to find.
- **History:** the root route keeps the last 8 jumps (`jumps`, entries `<link>|<key>` with `|all` when the jump lifted the scope) on every navigation, with TanStack Router's `retainSearchParams`. They show as chips in the header, and a chip reopens its view as the jump first opened it. The "show in" buttons on both tabs are recorded too.
- **Copy:** the Claude app's browser pane refuses the Clipboard API, so Copy ID copies through a hidden text field inside the click, with the API as the fallback.
- Checked by Claude in the browser pane on 2026-10-29 on `faetouched:` metals (antimony ingot: made from 6, used in 4), vanilla iron ingot and Create's precision mechanism, with the scope on and off, back and forward, the history chips and both round trips; `tsc --noEmit` and `vite build` clean. Checked by the author on 2026-10-29 (B-019 done).

# Phase 5, the mods tab (B-020, 2026-10-29)

The first half of phase 5, in `visualizer/`:[^mods]

- **The split:** a mod is content when the item or block dump has IDs in its namespace, functional otherwise: of 244 listed mods (one row per jar, under its first mod ID), 79 content and 156 functional (Every Compat and Stone Zone among them) are enabled, and 9 disabled ones are collapsed at the end, marked as not in the game. `scope.json5`'s new `mods.variants` lists Every Compat and Stone Zone, listed as functional though their grids still open. Functional mods are grouped by their concept's first tag. The `faetouched` namespace, the pack's own KubeJS content, has no jar and gets its own entry, listed first with Minecraft.
- **Concepts by `mods` key:** the data build reads every Mod concept's frontmatter and matches it by the IDs in its `mods` key, not its file name (`modular_machinery_reborn` is `modular-machinery-reborn.md`), each concept by its first ID, a later ID filling only a gap (`mmrcreate` is also listed in the MMR concept): 242 of 244 matched, the two without being Minecraft and the pack. A mod shows the concept's description, status, tags and `testpack` tier, its version from `modlist.csv`, the recipe types it adds (each opens the machines tab) and its recipe count, and links to the concept on GitHub (the author's choice: rendered, but as last pushed).
- **The grid:** each namespace's items and blocks without an item go in `public/data/mods/<namespace>.json`, loaded when the mod opens (Every Compat: 18,829 entries, 1.4 MB); their names and icons join the app's, so menus show them too. Scoped by default: an entry is in scope when an in-scope recipe contains it, by the same rule as the links (Create 7 of 752, the pack 65 of 70). A mod with nothing in scope says so and offers "Show all". Virtualized rows; click or right-click a tile for its menu.
- **Links:** `mod:` keys gain an `items` count. "Open its mod" on items, fluids, blocks, tags, recipes and types (the ID's namespace; tags under `c:` have none) opens the mod with the tile outlined and scrolled to, lifting the scope when the entry is outside it; "Open in mods" on `mod:` keys (the recipe tree's mod groups).
- **Names and icons of the pack's metals:** names come from KubeJS startup scripts, which the build can't read, so the app spells their IDs ("Antimony Ingot"); the icon export predates B-017, so their icons are their KubeJS placeholder textures (the icon fallback of phase 6, below) until Icon Exporter is run again.
- Checked by Claude in the browser pane (the pack, Create, Every Compat, JEI, the round trip from the recipe tree); `tsc --noEmit` and `vite build` clean. Checked by the author on 2026-10-29.

# Phase 5, the biomes tab (B-020, 2026-10-29)

The second half of phase 5, built without changing the exporter:[^biomes]

- **Data:** `scripts/lib/biomes.ts` writes `biomes.json` (1.9 MB, loaded at start): 273 biomes, each with its dimensions, tags, base spawns by category (weight, group size), natural materials and Ore Excavation veins; 114 mobs with their drops; 15 veins with what drilling or extracting them gives. Spawns and features are the getters' lists, after biome modifiers. A natural material is a `minecraft:ore`, `scattered_ore` or `disk` feature (the author's default: no trees or flowers), with the blocks it places, its height range as text ("Y -64 to 32, trapezoid", anchors as `bottom+8`, `top-16`) and its count or rarity. Drops flatten each entity loot table's item and tag entries, following referenced tables, with counts and chances: the random-chance conditions on the entry, its parent entries and its pool (without Looting), times its share of the pool's weight when the pool rolls once (the zombie's iron ingot: 2.5% x 1/3, about 0.8%). Other conditions, such as killed by a player, are not shown. A vein generates in a biome when the biome is, or has the tag, in its `biomeWhitelist` and not in its blacklist.
- **Scope:** a biome is in scope when some dimension's biome source places it: 244 of 273. The other 29 (biome mods' biomes their configs leave out) are hidden until "Show everything", then greyed.
- **Disabled zone** (the author's request, 2026-11-18): biomes with a "disable" pick in `visualizer/biome-picks.json` ([decision 0012](/decisions/0012-disabling-biomes.md)) get `disabled: true` in the data and sit in their own top-level zone, apart from the dimensions, shown even without "Show everything". A disabled biome that some biome source still places has a dashed outline and a note in its panel: its pick isn't applied yet. Scope follows the tab (`inScope` in `src/shared/biome-index.ts`): a disabled biome counts as in scope for the menus' counts and the highlight banner, so a count still matches what the link lights up.
- **One rule for the counts and the tab:** `src/shared/biome-index.ts` says which biomes contain a key, and how: a biome itself, a mob (spawns), an item or block (a material, a drop of a mob spawning there, a vein output). The index's `biomes` link and the tab's highlight both use it: deepslate tin ore occurs in 221 generated biomes, bog ore in 24 (4 more generated nowhere), zombies spawn in 207.
- **The view:** circle packing nested dimension, biome mod, biome (sized by spawns plus materials), drawn by React with `d3-hierarchy` 3.1.2 and `d3-zoom` 3.0.0 (with `d3-selection` and `d3-transition`; the type packages for `d3-selection` and `d3-zoom` at the versions React Flow already used); a legend zooms to each dimension. Clicking a biome zooms to it with its neighbours in sight and opens its panel: base spawns (labelled so; In Control's runtime rules are not shown) by category with weight, share and group size, each mob opening to its drops; natural materials; veins. The search dims biomes whose name, mobs, materials or veins don't match.
- **Links:** "Show biomes where it occurs" on items, blocks and fluids (a fluid only from an extracting vein), "Spawns in" on mobs (both `/biomes?hl=<key>`, with a banner saying how each biome has it), "Open in biomes" on biomes, and "Open its mod" on biomes and mobs. Every icon, mob and biome in the panel is an entry.
- **Seen in the data:** Ore Excavation's coal and iron veins could generate in every overworld biome (their whitelist is `minecraft:is_overworld`), though B-017 removed coal and iron ore features from the overworld. Settled the same day: `faetouched_ore_excavation.js` removes every default vein and its drilling and extracting recipes; B-012 adds the pack's own veins.
- Checked by Claude in the browser pane (the bog ore and tin ore highlights, the cinnabar search, Swamp, Plains and Red Rock Peaks, the round trip from the mods tab, a mob's menu); `tsc --noEmit` and `vite build` clean. Checked by the author on 2026-10-29 (B-020 done). In the Claude app's browser pane a zoom can arrive late while the pane is in the background (animation frames are throttled).

# Phase 6 built (B-021, 2026-10-29)

Polish across the four tabs, in the order the author approved (all six groups):[^polish]

- **Measured first.** With the browser cache warm the app is ready in under a second, and the nine data files download, parse and validate in about 0.45 s (`recipes.json` about 190 ms of it, `links.json` 170); tab switches take 64 to 81 ms. So nothing was split or slimmed. The one waste: React StrictMode started the load twice and every file, the 12 MB `recipes.json` included, was downloaded twice; the store now keeps the load under way (`src/lib/data.ts`), and a failed load offers "Try again".
- **Fixes found while looking.** The machines table's recipe IDs ran under "Added by" at narrow widths (`truncate` on an inline span does nothing). B-017's 105 `faetouched:` recipes made the scope non-empty, so the tree is scoped by default and its three suggested start items (Create's precision mechanism, andesite casing, iron ingot) all opened to "outside scope"; it now suggests the in-scope items most in-scope recipes make or take (the pack's tin, lead, antimony and cobalt ingots), falling back to the examples only while nothing is in scope. The tree says "Laying out the tree…" while ELK's worker starts. A biome's veins section says why it is empty when the pack has no veins at all.
- **The fae theme** (`src/index.css`): an engineer's notebook found in the wood. Light is vellum and birch bark with moss ink; dark is the forest at night with parchment text; brass marks what is highlighted in both. Headings and the wordmark are Fraunces (`@fontsource-variable/fraunces` 5.3.0). The 33 hard-coded Tailwind palette classes and 10 hex colours became named colours (`hl`, `tag`, `fluid`, `raw`, `loop`, and one per dimension), so both themes work, the biome bubbles and React Flow's minimap included. A header button cycles light, dark and the system's choice, remembered in the browser (`src/lib/theme.ts`).
- **The data age** (`src/components/data-age.tsx`): the dev server answers `/__data/status` with the export's own `exported_at` and the one the built data came from (`vite.config.ts`), polled every 30 s and on focus. When the game has exported since, the badge turns brass ("the game exported 5 min ago; this data is from 14 h ago") with a Rebuild button that runs `npm run data` through the dev server (`/__data/rebuild`, about 7 s) and reloads; when the data is already rebuilt it only reloads. Older than 3 days, it warns too. **`tools/visualizer.ps1` is dropped** (the author's call, 2026-10-29): `/visualizer` and the Rebuild button cover rebuild-and-open.
- **Consistency.** Shared loading, empty and error states (`src/components/states.tsx`) in every tab; one head for whatever is selected, a recipe, a biome or a mod (`src/components/entry-header.tsx`: the name as an entry, the ID with a copy button, details, a close button); one input height. Keys (`src/lib/shortcuts.ts`): Ctrl+K the search palette, `/` the tab's own search, `1` to `4` the tabs, Esc closes the open panel and then clears the highlight; back and forward stay the browser's.
- **One search across the tabs** (`src/components/palette.tsx`): MiniSearch 7.2.0 over about 40,000 documents (items, fluids and tags from the tree's entry list, recipe types, mods, biomes, mobs, and recipes by ID, ranked below the rest), built on first open; prefix matching, typos forgiven past three letters, ties broken by how connected an entry is. Choosing a result lists the links its right-click menu offers, with their counts, so the palette jumps into any tab the same way, history included. The tabs keep their own filters.
- **The icon fallback** (`scripts/lib/textures.ts`): an item with no Icon Exporter icon gets the texture layers its KubeJS assets name: an item model's layers, a texture named after it, or its block model's layers (an ore is the vanilla stone or deepslate base, read from the client jar, under the pack's overlay). The build copies them to `public/data/textures/` after validation, and `RefIcon` stacks them. 68 of the pack's 70 entries now have icons (65 texture files); quicksilver's fluid block and bucket, tinted at runtime, keep their lettered tiles. Exported icons win once Icon Exporter is run again.
- Checked by Claude in the browser pane in both themes (the mods grid with the new icons, Swamp in light, the tree's suggestions and layout hint, the palette from Ctrl+K through a link to highlight mode, the keys, the stale badge with a faked newer export, a real rebuild); `tsc --noEmit` and `vite build` clean. In the Claude app's browser pane a screenshot can come before the page has drawn (the palette looked unopened after Ctrl+K); the page itself was right. Checked by the author on 2026-10-29 (B-021 done).

# The author's refinements (B-023, 2026-10-30)

The author's requests after using the app, in the plan they approved (start page options A to D and F):[^b023]

- **Why the tree showed so little.** Two causes. The start page offered only the four in-scope items most recipes make or take. And with no roots, the scope held only the 105 `faetouched:` recipes and never followed what they take, so a chain stopped one step in: tin ingot's smelting recipe took crushed raw tin, already "outside scope", because Create's crushing recipe for it is Create's own.
- **The scope follows the pack's recipes** (`scripts/build-data.ts`): an always-in recipe's inputs are traced like a root's, so everything needed to make them is in scope too. In scope went from 105 recipes to 266 on the export of 2026-10-29 23:27Z (the 105 plus Create 89, Minecraft 46 and 26 from eight other mods). Tags stay leaves, so it doesn't pull in every mod's planks.
- **A two-way tree that grows into a web** (the author's clarification: one chain per view, opened in any direction). Every node has two sides, made from (its left) and used in (its right), opened on their own by arrows that show at its edges on hover, each with its count; an open side's arrow stays, filled. A recipe's left side is its inputs and its right side its outputs, by-products included; a mod group has a right side only. Clicking the node itself opens the side away from what drew it, so an input keeps going left and a use right (its other side when that one is empty). The chosen recipe still opens with its item; a dimmed alternative can open its inputs with its own arrow without becoming the choice, and clicking it makes it the choice. The "Made from / Used in" switch is gone.
- **URL:** `open` holds side keys, `<key` for made from and `>key` for used in, and `page` is keyed the same way. Old URLs (`dir` with unmarked entries) still open: their entries take the old direction, and the first change rewrites them. The right-click menu's "Made from" and "Used in" open the start item's one side.
- **Readable as it grows.** Links still follow the material, so the whole web lays out left to right. A link that would close a cycle, even across directions (tin ingot → tin block → the ingot-from-block recipe already drawn as one of tin ingot's alternatives), becomes a loop marker, so inputs always sit left of what they make. Hovering a node brightens its links and fades the rest. The drawing still stops at 600 nodes: a 416-node web builds in 5 ms but takes ELK about 0.8 s to lay out, so the planned raise to 1,000 was not made.
- **The start page** (`src/tabs/tree-start.tsx`): a large search; the goal items from `scope.json5` once there are any; the last 12 start items, remembered in this browser (`src/lib/recent.ts`); and the pack's own items grouped as their recipe IDs are (`faetouched:<section>/<chain>/…`: Metals, 17 chains), ore first, then raw, crushed, ingot, nugget, sheet and block, each with "Open chain", which opens the chain's own ingot both ways (an alloy's, not the ingots it is mixed from), else its most used item (Iron, which so far has only Bog Ore, and Quicksilver). With no pack recipes and no goal items it falls back to the three examples.
- **The machines tab's Machine column**, between "From" and "Recipe ID": the machine's icon and name, and each type in the left-hand list has the same icon. `src/lib/machines.ts` now lists, per type, the machine, what it works with (the basin, for mixing and compacting, shown as a second icon), a note (the encased fan's water or soul fire) and machines that can run it besides (the mechanical crafter for crafting, as Create's `allowRegularCraftingInCrafter` is on in the pack's `create-server.toml`; shown as "+1", named in the tooltip). Types no one machine runs say "no machine" with a cog. BetterEnd's End Stone Smelter (BCLib's alloying) and Infusion Pedestal are added, both confirmed in the item dump.
- Checked by Claude in the browser pane (tin and cobalt both ways, the tin block loop, an old `dir=up` URL for iron ingot, the start page, the Machine column on mixing); `tsc --noEmit` and `vite build` clean. Waiting for the author's check.

# Biome pictures (B-024, 2026-10-30 to 11-04)

The biome bubbles show pictures taken in game and chosen by the author, in the plan they approved.[^b024]

- **Capture** (`minecraft/kubejs/server_scripts/zz_biome_shots.js`, with `client_scripts/biome_shots.js` and `startup_scripts/biome_shots.js`): `/biomeshots start` in a test world visits each biome the game's biome sources can place, as a spectator at noon in clear weather, HUD hidden, in a 960x540 window, and takes four shots: two spots with two directions each, or four directions from a lone spot. The camera faces where the biome continues, above the treetops; caves and the Nether use the most open air nearby, and night vision lights everything but dimensions with a ceiling. The client waits for every chunk within the render distance, then ten stable ticks. The run is resumable; the log is `minecraft/local/visualizer/biome-shots.json` and the images stay in `minecraft/screenshots/`, both git-ignored.
- **Reshoot:** `/biomeshots reshoot <exact IDs>` takes twelve shots of a biome: four at each of three places at least 10,000 blocks apart, searched from rings out to 32,000 blocks, moved from the biome's edge to the middle of its patch, and never over the End's void. New files end `__r<n>.png`; the old entry stays until the new shots are all taken. The chat's 256 characters limit a command to about seven biomes, and a second run started during the first replaces its queue.
- **Fresh worlds:** creating a world loads the server scripts twice, leaving the commands in one copy and the tick loop in the other. So a command only posts a text request in `global.biomeShots`, and the tick loop acts on it, keeping all run state in the copy that ticks (seen in `New World (8)` and `(9)`, 2026-11-05).
- **Far run** (B-028): `/biomeshots far [filter]` takes eight shots of a biome the same way, four at each of two places, in files ending `__f<n>.png`. With no filter it shoots `BS_FAR_LIST`: every Terralith biome and the 15 kept vanilla biomes Terralith changes. It resumes by skipping every biome it has searched, whatever it found, since the same world gives the same answer, so shooting one again takes `reshoot`. Far runs and reshoots do one search per tick: a biome that can't be found costs all 24 searches, six to eight minutes, and in a single tick that froze the game and blocked saving (2026-11-05). A search still stalls the server for seconds, and chat reports progress every six. Only the search is spread out: a biome's chunks load together in the tick the camera goes there, because loading them earlier came with disconnects on unreadable chunk packets (not proven). A biome with no entry and no shots is logged, so it shows under No shots. Picks stay as they are: a picked biome shot again lists under the review's New shots filter, with its old pick shown as "an earlier shot", and its old image stays on disk. The exception is a second run of the same kind: a reshoot reuses `__r` names and far reuses `__f` names, so a pick on one of those files gets the new image under its old crop and isn't listed.
- **Surface run** (B-028): `/biomeshots surface [filter]` is a far run for `BS_SURFACE_LIST`, the 85 biomes with ground of their own that [TerraBlenderFix](/archive/mods-legacy/terrablenderfix.md) had buried, read from each mod's rules. Its files end `__s<n>.png`, it has its own resume marker, and the review's Surface filter lists every biome it shot, those marked for disable too. Biomes that are off can't be shot, and ground hidden by snow or deep water was left out.
- **Review** (`/biome-shots`, `src/tabs/biome-shots.tsx`): one biome at a time, choose a shot, then drag a fixed ring (three quarters of the image's height) to frame what the bubble shows, or mark the biome for disable or for a manual screenshot. "Check again" walks the picked biomes the list shows (from To do, every picked biome). Picks go to `visualizer/biome-picks.json` (in git) through the dev server; a crop is the ring's centre as fractions of the image, so the PNGs stay untouched and the bubble does the cropping (`cropBox` in `src/shared/biome-shots.ts`).
- **Conditions and balance** (`src/shared/biome-conditions.ts`, `src/tabs/biome-balance.tsx`): each biome shows its temperature and moisture bands, read from the `temperature`, `downfall` and `has_precipitation` in its definition, and its landforms, from the shared tags. The `c:is_hot` style tags were dropped for climate: 76 of the 222 overworld biomes have none. The Overworld balance chart counts each condition by what the review decided, marks what the kept biomes have at under half the rate of all of them, and a click on a segment reviews that portion.
- **Result** (2026-11-04): 182 biomes framed, 103 for disable, 25 with no usable shots (no spot found, or no open view: most of them in the Nether). The disable list went on to [0012](/decisions/0012-disabling-biomes.md), which disables it.
- **The Nether's fog:** BCLib's custom fog cancels the vanilla setup, so a client-side override never ran; the author lowered BCLib's `fog_density` to 0.3 ([BCLib](/mods/bclib.md)), which also applies in normal play.
- Checked by the author in game and in the review page; Claude checked the flow, the chart, the crop on a bubble and the data build in the browser pane.

# The professions tab (B-040, 2026-11-20)

A sixth tab, Professions (`/quests`), shows the professions design that the author set aside as a plan on 2026-11-21, kept as [Profession principles](/systems/profession-principles.md): theorycraft with nothing in game, design names only, no registry IDs. Built in the plan the author approved, with a quest-book view added at their request.[^b040]

- **Data:** `scripts/lib/professions.ts` reads `prototypes/professions/` (`palette.json`, `v2/structure.json`, every `v2/primaries-*`, `pairs-*` and `trios-*` file) into `public/data/professions.json`, checked by `src/shared/professions.ts`. It adds where each material is made and used (names matched as `check2.js` matches them, part names included), the gases' mentions in step and reward text, and the chain rewards that modulate each signature. It only reads the design; `check2.js` stays its checker. What it can't place becomes a warning shown in the tab, and an expected file that isn't there is listed as missing, so the tab works on a branch that has only part of the design. `npm run data` builds it, and `npm run data:professions` builds it alone, since the design changes far more often than the pack; `PROFESSIONS_DIR` points it at another copy of the folder. The file is optional: without it the other tabs load as before.
- **Views:** the quest book (below); the 9-by-9 pair matrix, one chain per tier in each cell coloured by reward type, with the trios as triangles on a ring of the nine (a tier at a time); tier lanes, each profession's core, fork question and two paths, with the tier's pair chains as arcs and trio chains as three-pointed lines below; each signature process as a ladder, the base at the bottom and each modulator above it by tier, the chain rewards marked; the milestones as a chain of tiers and milestones with each one's nine parts; and the materials, gases first, with made, used and named counts. One detail panel serves them all: a step (technique, machine, inputs and outputs, what is done), a path with its tradeoff and the other path, a chain with its reward, a core, a signature, a milestone, or a material or gas with every place it is made, used or named.
- **The quest book** (`src/shared/quest-layout.ts`, `src/tabs/professions-book.tsx`): the author asked for a view that looks like the quest book will, structurally. The layout chosen: a hub chapter (The Veil) with the five milestones, each fed by quest links to its nine parts; one chapter per profession, its five tiers left to right (a link to the milestone before, the core, the fork, path A above and path B below, the milestone part); and a chapter per tier for the pair chains and one for the trios, each chain a row from links to its professions' cores to its reward. One chapter per tier with all nine professions would hold about 250 quests; one per profession and tier would make 45 chapters. Positions come from fixed rules in FTB Quests' own units, so the same file can later write the quest files. The settings it uses are in the installed FTB Quests 2101.1.38: its ten shapes, size, quest links, chapter groups, `dependency_requirement` "one completed" (a part needs either path) and the fork's `max_completable_dependents` ([exclusive choices](/proposals/exclusive-choices.md)). A quest link there holds only its shape, size and place, so dependencies always name the real quest in its own chapter; the view draws a line that crosses chapters from the nearest link. In the book the panel also lists what FTB Quests would be told about the clicked quest (its ID rides in the URL as `quest`, since a fork, a part, a reward and a link share their entry's key with other quests).
- **Links:** design entries have keys of their own (`prof:`, `core:`, `path:`, `chain:`, `sig:`, `ms:`, `mat:`), so the right-click menu, Ctrl+K, Esc and the history work as in the other tabs. Where a design material's name is an item's or fluid's English name in the pack (17 today, such as black sand and zinc ore; the metal lead is kept off the leash, also "Lead"), the material links to it, and that item's menu offers "Design materials of this name". These counts are worked out in the app from `professions.json`, not in `links.json`, so rebuilding the design alone never leaves them stale.
- Checked by Claude in the browser pane (every view, the panel for each kind of entry, links both ways through Ctrl+K, Esc, a fresh tab's console), with the full design read from the main checkout's uncommitted files through `PROFESSIONS_DIR`, and with only the committed files (no chains, eight files listed missing); `tsc --noEmit` and `vite build` clean. Steam's counts (made in 15 steps, taken in by 2, named in 18 more places) match the [gas dossier](../../prototypes/professions/gas-dossier.md). After main was merged in (the pair and trio files), the branch's own files build the whole design: 228 chains, nothing missing, no warnings. Waiting for the author's check.

# Research findings (2026-10-27)

Nothing here was run in game; phase 1 confirms it.[^research]

- **Recipe export:** the recipe manager route holds. After load, `server.getRecipeManager().getRecipes()` gives every recipe; each is encoded with `Recipe.CODEC` and registry-aware JSON ops, with a try/catch per recipe. The recipe event's `forEachRecipe` and `r.json` is the fallback; it misses recipes added in that event and types without a schema. Write one file per namespace: a single file would be tens of MB.
- **Biomes, ores, loot:** `Biome.DIRECT_CODEC` gives spawners, climate and placed-feature IDs; ore heights and counts come from the placed features' modifiers, joined in the build step. Loot tables come from the server's reloadable registries (the calls are confirmed under the answers below, "Loot member names"). EMI Ores and EMI Loot read the same data, so EMI is the cross-check.
- **Icons:** Icon Exporter (CyclopsMC, 1.21.1 NeoForge 1.4.2, MIT, a client-side tool; Modrinth lists it and Cyclops Core as required on both sides; it loads on a dedicated server, as every full-tier headless run did, e.g. 2026-11-24, while whether a client with it can join a server without it is untested) batch-exports inventory-style PNGs, isometric for blocks, with a metadata JSON. It skips items not in a creative tab; the flat-texture fallback fills those.
- **Libraries:** all current and fine on Node 24, with four changes since the plan was written: TanStack Table 9 (breaking; most examples online are v8), TypeScript 7 (the native compiler: no `baseUrl`, strict by default, no ESLint integration until 7.1), shadcn/ui now defaulting to Base UI instead of Radix, and Tailwind 4's CSS-first setup.

# Context

The author wants interactive views of the pack: recipe trees, biomes with their mobs and materials, every machine with its recipes, and the mod list split by role, all linked so that any entry can be opened in another tab. Two constraints come with it:

1. **Data-driven.** A recipe added in a KubeJS script or a datapack should appear without anyone editing the visualizer.
2. **Uncluttered.** Show what the pack's progression uses, not all 254 mods' items.

What the pack has today: the KubeJS scripts are still empty placeholders (`main.js`, about 100 bytes each), there are no datapacks, and the progression lives in draft concepts ([materials](/systems/materials.md), [factories](/systems/factories.md)). So the visualizer will mostly show vanilla and mod recipes at first and grow as the pack's own recipes land. The pack already has the right foundation: a KubeJS server script that dumps registries to JSON on world load and after every `/reload`.[^dumpscript]

# Proposal at a glance

A local web app in a new top-level `visualizer/` folder, opened in the browser while the game runs.

```
game (KubeJS server script)          build step (Node)                 web app (Vite + React)
  /reload or world load      -->  normalize + index + filter   -->  4 tabs, linked by right-click
  minecraft/local/visualizer/*.json   visualizer/public/data/*.json      hot-reloads when data changes
```

**Recommendation in one line:** dump the game's *final* state from inside the game (never parse scripts), normalize it once with a small adapter per recipe type, filter it by a short scope file, and render it with established libraries: React Flow for graphs, D3 for bubbles, TanStack for tables and routing, Radix for menus.

# Data: where each tab's facts come from

## Why dump from the game, not parse the scripts

Parsing KubeJS files would catch only what our scripts say, in whatever shape a loop or helper produced, and miss every datapack, every mod's default recipe and every removal. The game already knows the end result: after KubeJS and all datapacks have run, the recipe manager holds exactly the recipes a player can use. A server script that serializes that state is shorter, can't drift from reality, and re-runs on `/reload`, which is what makes the app reactive. This extends the existing dump script's pattern (JsonIO to `minecraft/local/`, a log fallback).[^dumpscript]

The cost: the game must be launched to refresh the data. The app keeps the last dump, so it opens fine without the game; a "data from <time>" badge shows how old it is.

## The exporter (KubeJS, new `zz_dump_visualizer.js`)

| Output file | What it holds | How it is read in game |
|---|---|---|
| `recipes.json` | Every recipe: id, type, the recipe's own JSON (as a datapack would write it) | The recipe manager's recipes, each encoded with its serializer's codec; one encoding per recipe, so all 55 types come out in their native shape.[^recipetypes] |
| `biomes.json` | Every biome: dimension, tags, climate, mob spawns per category, ore features | The biome registry after NeoForge biome modifiers have applied, so mod-added spawns and ores are included |
| `loot.json` | Entity loot tables (drops) | The loot table registry, encoded with its codec |
| `tags.json`, `items.json` | Tags with members; item and block IDs with display names | Extends the current dump; display names come from the client language file instead, see below |

Two facts the server side cannot give:

- **Display names and icons** are client resources. Names: read `assets/*/lang/en_us.json` from the jars at build time. Icons: see Open questions; the fallback is the item's texture from its jar, which covers most items but not 3D blocks.
- **Runtime spawn rules.** In Control changes spawns while the game runs; the biome data shows the base spawns only. The app labels these "base spawns" until we decide otherwise.

## The build step (Node script, `visualizer/scripts/build-data`)

1. **Normalize recipes** into one shape: `{ id, type, machine, inputs[], outputs[], fluids, chance, time, extras }`. Each recipe type gets a small adapter (Create's processing format covers its 17 types in one adapter; vanilla crafting, cooking and smithing another; then Diesel Generators, Ore Excavation, Farmer's Delight, Modest Magic, MMR). A **generic fallback** walks unknown JSON for `item`, `tag`, `fluid` and `id` keys, so a new type shows up roughly right before it gets an adapter. The adapter list is the one hand-written part, and it grows only when the pack adds a recipe type.
2. **Resolve tags** to member items, keeping the tag as one node in the tree (a `#c:ingots/iron` node, expandable to its members).
3. **Build the cross-link index**: for every entity, every place it appears (item: recipes as input and output, biomes that spawn mobs dropping it, biomes with its ore, Ore Excavation veins, its mod). This index is what every right-click menu reads.
4. **Apply the scope** (below) and write compact JSON to `visualizer/public/data/`.
5. **Validate** every file with Zod schemas, so a broken dump fails loudly at build time, not as a blank tab.

## Scope: showing only what the pack uses

One small hand-edited file, `visualizer/scope.json5`, and everything else follows from it:

- **Roots**: the items the progression aims at (stage goals, factory outputs, contract deliveries). The recipe tree includes everything a root needs, transitively, down to raw materials. Adding a recipe for something already in scope makes it appear; adding a new goal is one line.
- **Always in**: every recipe whose ID is in the pack's own namespace. Recommended convention: give pack recipes explicit IDs under `faetouched:` in KubeJS, so the app (and EMI) can tell pack recipes from mod defaults. Once contracts exist in FTB Quests, their deliveries can become roots automatically.
- **Excluded**: namespaces or types to hide (decorative variants from Every Compat, Stone Zone and Chipped, recolouring recipes, the viewer-only types).[^recipetypes]
- **Biomes**: the dimensions and biome mods in use, from the [worldgen](/systems/worldgen.md) choices.
- A **"Show everything" toggle** in the app lifts the scope for debugging.

# The four tabs

## Recipe tree

A collapsible node web: pick an item, see what makes it; expand any input to see what makes that.

- Item nodes show icon, name and count; recipe nodes show the machine icon, so a chain reads *iron ore → crushing wheels → crushed iron → washing fan → ...*.
- Click expands or collapses one level; shift-click expands the whole branch. Alternative recipes for one item appear as sibling recipe nodes, the unused ones dimmed.
- Two directions: "how is this made" (down) and "what uses this" (up).
- Raw materials and items outside scope are leaves, marked as such. Cycles (an item that crafts back into itself) are drawn once with a loop marker instead of expanding forever.
- Layered layout recomputed on every expand, animated so nodes glide rather than jump.

## Biomes

A bubble per biome, grouped by dimension and biome mod (bubbles inside bubbles), sized by the amount of data in each.

- Click a bubble to zoom in: mob spawns (with weights and group sizes) and each mob's drops, natural materials (ore features, with height ranges where the data gives them), and the Ore Excavation veins that can generate there.
- A search filters bubbles live ("which biomes have cold iron?" dims the rest).

## Machines and recipes

A list of every recipe type, grouped by machine (Create's 17 types under Create, MMR under each factory), with recipe counts.

- Open a type to see its recipes in a virtualized table (smooth at thousands of rows), sortable and searchable.
- Click a recipe for a detail panel: inputs, outputs, fluids, chances, time, the machine, and a "show in recipe tree" button.
- Highlight mode: arriving from another tab with an item highlights every recipe containing it, and the type list shows how many matches each type has.

## Mods

Two lists: **content** mods (they register items or blocks) and **functional** mods (performance, UI, libraries).

- The split is data-driven: a mod counts as content if the item or block dump has IDs in its namespace.[^dumps] Exceptions (Every Compat and Stone Zone register others' variants under their own namespace) go in the scope file.
- A content mod opens to a grid of its blocks and items, scoped as above with a toggle for "all".
- Each mod links to its Mod concept in the knowledge base and shows the concept's description, its version from `modlist.csv`, and its `testpack` tier.[^modmeta]

## Linking between tabs

Every entry has one global key (`item:create:andesite_alloy`, `biome:minecraft:plains`, `mob:...`, `recipe:...`, `type:...`, `mod:...`). Right-click opens a menu built from the cross-link index, showing only links that have results, with counts:

- *Show in recipe tree* (made from / used in)
- *Highlight in machines and recipes (14 recipes)*
- *Show biomes where it occurs (3)*
- *Open its mod*
- *Copy ID* (handy for KubeJS)

Every view is a URL (`/recipes?highlight=item:minecraft:iron_ingot`), so the browser's back button works, and a view can be bookmarked or sent to someone. A short history strip lets the author hop back through the last few jumps.

# Libraries

Chosen for being widely used, actively maintained, and doing the hard part themselves. Exact versions are pinned when the build starts.

| Need | Recommendation | Why | Considered instead |
|---|---|---|---|
| App framework and dev server | **React + TypeScript 7 on Vite** | The largest ecosystem for every library below; Vite's dev server reloads the page when the data files change | Svelte (smaller, but fewer ready-made graph and table components) |
| Recipe tree (node graph) | **React Flow (`@xyflow/react`)** | Nodes are ordinary React components, so icons, tooltips and right-click menus need no special code; pan, zoom and minimap built in; smooth at the hundreds of nodes a tree shows | Cytoscape.js (built for huge graphs, but styling nodes is its own language); Sigma.js (tens of thousands of nodes, which we won't need after scoping) |
| Tree layout | **ELK (`elkjs`)** | Layered layouts for directed graphs with crossing reduction; handles alternative recipes and shared inputs well | Dagre (simpler, but unmaintained and worse with shared nodes) |
| Biome bubbles | **D3 (`d3-hierarchy` circle packing, `d3-zoom`)** | Circle packing with nested groups is exactly this; D3 computes positions, React draws them | Force simulation (`d3-force`): livelier but wobbly and harder to read |
| Animation | **Motion (formerly Framer Motion)** | Gliding nodes, bubble zoom and panel transitions with one API | CSS transitions only (fine for panels, not for layout changes) |
| Menus, tabs, dialogs, tooltips | **shadcn/ui on Base UI, with Tailwind 4** | Base UI gives a real right-click context menu with keyboard support and is shadcn's default (the author's choice, Radix the alternative); shadcn/ui gives good-looking defaults we own as code | Mantine, MUI (heavier, harder to restyle into a fae theme) |
| Tables and long lists | **TanStack Table 9 + TanStack Virtual** | Sorting, filtering and grouping without imposed markup; virtual rows keep thousands of recipes smooth | AG Grid (powerful, but heavy and spreadsheet-looking) |
| Routing and URL state | **TanStack Router** | Typed search params make "highlight X" part of the URL | React Router (works, but search params are untyped strings) |
| Shared state | **Zustand** | One tiny store for the loaded data, the highlight and the history | Redux (more ceremony than this app needs) |
| Search | **MiniSearch** | Fuzzy, prefix search over names and IDs, built once at load (installed in phase 6, 7.2.0: the Ctrl+K palette, built on first open) | Fuse.js (simpler, slower on thousands of entries) |
| Data validation | **Zod** | One schema per data file, shared by the build step and the app | Hand-written checks |

All of it runs locally, with no server beyond Vite's. The built app is static files; it stays local, for the author only.

# Phases

Each phase ends usable, and each is one session's work.

1. **Exporter and data build.** The KubeJS dump script, the build step with the vanilla and Create adapters plus the fallback, and the scope file. Done when the JSON files validate and contain known recipes. Needs a game launch to test.
2. **App shell and the machines tab.** Tabs, routing, search, the recipe-type list, recipe table and detail panel. The simplest tab first proves the data.
3. **Recipe tree.** React Flow, ELK, expand and collapse, both directions. Built in B-016 (2026-10-28).
4. **Cross-linking.** The global keys, the index, right-click menus, highlight mode, history. Built in B-019 (2026-10-29).
5. **Mods tab, then the biomes tab.** Biomes is built now against the current biome mods and reworked as the [worldgen](/systems/worldgen.md) choices settle (the author's answer). Built in B-020 (2026-10-29).
6. **Polish.** Theme, icons, the data-age badge, ~~a `tools/visualizer.ps1` that rebuilds and opens it~~ (dropped: `/visualizer` and the badge's Rebuild button do it). Built in B-021 (2026-10-29), with search, keys and shared states.

# Recommendations for the author

1. **Approve dumping from the game** rather than parsing scripts. It is the only way to be data-driven for datapacks and mod defaults too.
2. **Adopt explicit `faetouched:` recipe IDs** in KubeJS from the first real script, so pack recipes are always in scope and easy to find. Adopted by the author (2026-10-28); the rule is in CLAUDE.md.
3. **Keep the scope file short and root-based** rather than listing items, so new recipes appear by themselves.
4. **Build the machines tab before the tree.** It is the quickest proof the data is right, and the tree reuses its detail panel.
5. ~~Leave biomes until the worldgen choices are made~~: the author chose to build it now and accept rework.
6. **Put the app in `visualizer/`** at the repository root with its own `package.json`; its `node_modules/`, build output and copied data stay out of git.

# Open questions

The research's four questions were answered by the author on 2026-10-27, all as recommended: install Icon Exporter and Cyclops Core (client-side dev tools, through Prism so their metadata is tracked); shadcn/ui on **Base UI** (`shadcn init` default); **TanStack Table 9**, written from its own docs, not v8 examples; **TypeScript 7**, type-checked with `tsc --noEmit`, no ESLint for now.

Answered on 2026-10-27 (B-015; the exporter is `zz_dump_visualizer.js`): a world load at 19:36Z failed biomes and loot on two Rhino quirks; after fixes, `/reload` at 20:05Z and 20:21Z ran clean:[^exporter]

- **Recipe encoding in KubeJS 7: works.** `Recipe.CODEC` with registry ops encoded all 23,383 recipes with no failure, in 1 to 2 s, as datapack-shaped JSON including `type` (e.g. `create:crushing` gives `ingredients`, `results` with `chance`, `processing_time`). The recipe event's fallback was captured (23,410 recipes) but never needed. Output is UTF-8 without BOM, tab-indented. The export re-runs on `/reload`.
- **Ore heights and rarity: survive.** Placed features keep their modifiers (`count`, `height_range` with `trapezoid` or `uniform` bounds, `rarity_filter`), and configured `minecraft:ore` features list their target blocks.
- **Loot member names:** `server.reloadableRegistries()` gives a holder with `getKeys(Registries.LOOT_TABLE)` and `getLootTable(ResourceKey)`; encoding uses the server's registry access. 12,283 tables, none failed.
- **Biome modifiers:** NeoForge's `Biome.DIRECT_CODEC` encodes the biome *before* biome modifiers (spawner lists differ in 258 of 273 biomes, feature lists in all 273, carver lists in 248); `getMobSettings()` and `getGenerationSettings()` return the result after them (e.g. plains gains `rottencreatures:undead_miner`). The build reads those two.
- **Recipe types:** a recipe's own `type` is its serializer, not its recipe type: many serializers (`fairylights:crafting_special_*`, `sophisticatedcore:upgrade_next_tier`) are crafted in the crafting table. The exporter adds `_recipe_type` from `recipe.getType()`; the 23,363 recipes that carry a type resolve to 45 of the 55 recipe types in the registry. Create Mechanical Extruder's type ID, `create_mechanical_extruder:extruding_type`, is in the registry dump, but its recipes' type object does not resolve to it (its `ExtrudingRecipe.getType()` returns the mod's own `ExtrudingRecipe$Type.INSTANCE`, not the registered type: read from `create_mechanical_extruder-1.21.1-2.2.2-6.0.10.jar`, not run in game), so its 20 recipes carry no `_recipe_type` and the build groups them by serializer (the 20:21Z run wrote the string "null" for them, before the guard that leaves it out; the guard has run since: the export of 2026-11-23 leaves `_recipe_type` out of all 20).
- **Rhino quirks:** KubeJS's `getDimension()` bean hides vanilla's `level.dimension()`, and `getClass()` is blocked, so diagnostics label each step instead of reflecting.

Still open:

- **Icons.** The author ran a 32 px export (39,034 PNGs) without the metadata file; the app reads the IDs from the file names. The author passed the app with it in the phase 6 check (B-021, 2026-10-29) and asked for no 64 px export, which stays an option; no record says block renders were judged one by one. Still open: run Icon Exporter again so the pack's metals get real icons (phase 4 above).
- **In Control.** Whether to show runtime spawn rules beside the base spawns, or keep "base spawns" only.
- **Every Compat and Stone Zone names:** moot since both mods were disabled (the author, 2026-11-18); `scope.json5` still names them in its exclude and variants lists, which is harmless. Their language entries were generated at runtime, so the build had no names for about 8,400 of their items.
- **The tree's default recipe.** A ranking, overridden by a click (phase 3). Once `scope.json5` has roots, only in-scope recipes are candidates, so the pack's own route decides; until then the ranking can pick an unexpected equal, e.g. iron ingot from smelting deepslate iron ore. Since B-023 (2026-10-30) the scope traces the pack's recipes' inputs, so items in the pack's chains get in-scope candidates first; the unexpected equal remains for items outside them, and `scope.json5`'s roots are still empty.

[^visualizer]: `visualizer/README.md` and the code it lists; the counts are from `npm run data` on the 20:21Z export (2026-10-27).
[^tree]: `visualizer/src/tabs/tree.tsx`, `src/lib/graph.ts`, `src/lib/layout.ts` and `src/lib/machines.ts`; the counts are from the data built 2026-10-28 at 10:55 local time.
[^links]: `visualizer/src/lib/links.ts`, `src/components/entry-menu.tsx`, `scripts/lib/links.ts` and `src/shared/keys.ts`; the counts are from the data built 2026-10-29 from the export of 04:46Z.
[^mods]: `visualizer/src/tabs/mods.tsx`, `scripts/build-data.ts`, `scripts/lib/links.ts` and `src/lib/links.ts`; the counts are from the data built 2026-10-29 from the export of 04:46Z.
[^biomes]: `visualizer/src/tabs/biomes.tsx`, `scripts/lib/biomes.ts`, `src/shared/biome-index.ts` and `src/lib/links.ts`; the counts are from the data built 2026-10-29 from the export of 04:46Z.
[^polish]: `visualizer/src/index.css`, `src/lib/theme.ts`, `src/lib/shortcuts.ts`, `src/components/palette.tsx`, `states.tsx`, `entry-header.tsx` and `data-age.tsx`, `vite.config.ts` and `scripts/lib/textures.ts`; timings measured in the Claude app's browser pane on 2026-10-29, counts from the data built that day from the export of 04:46Z.
[^b024]: `minecraft/kubejs/*/biome_shots.js`, `zz_biome_shots.js`; `visualizer/src/tabs/biome-shots.tsx`, `src/tabs/biome-balance.tsx`, `src/shared/biome-shots.ts`, `src/shared/biome-conditions.ts`, `scripts/lib/biomes.ts`, `vite.config.ts`; counts from `visualizer/biome-picks.json` and the run log, 2026-11-04.
[^b023]: `visualizer/src/lib/graph.ts`, `src/tabs/tree.tsx`, `src/tabs/tree-start.tsx`, `src/lib/recent.ts`, `src/lib/machines.ts`, `src/tabs/machines.tsx` and `scripts/build-data.ts`; counts from the data built 2026-10-30 from the export of 2026-10-29 23:27Z, timings measured in the Claude app's browser pane.
[^b040]: `visualizer/scripts/lib/professions.ts`, `scripts/build-professions.ts`, `src/shared/professions.ts`, `src/shared/quest-layout.ts`, `src/lib/professions.ts`, `src/tabs/professions*.tsx`, `src/components/profession-detail.tsx` and `prof-bits.tsx`; FTB Quests' shapes from `assets/ftbquests/textures/shapes/` and its settings from `assets/ftbquests/lang/en_us.json` in the installed jar, read 2026-11-20; counts from the data built 2026-11-20 from the main checkout's design files.
[^research]: `reference/research/2026-10-27-visualizer-research.md`: icon exporters, npm versions checked 2026-10-27, and KubeJS 7 calls read from the installed jar and upstream branch `2101`.
[^dumpscript]: `minecraft/kubejs/server_scripts/zz_dump_registries.js`: writes JSON to `minecraft/local/dumps/` with `JsonIO.write`, runs on world load and on the first tick after `/reload`.
[^recipetypes]: [Recipe types](/apis/recipe-types.md): 55 types, their machines, which are viewer-only or have no fields, and the machines that are not recipe-driven.
[^dumps]: `reference/dumps/item.txt` and `block.txt`, regenerated after the 2026-10-26 update.
[^modmeta]: `reference/mod-meta.json` and the Mod concepts' `testpack` field, see [mod concepts](/playbooks/mod-concepts.md).
[^exporter]: `minecraft/kubejs/server_scripts/zz_dump_visualizer.js` run by a world load at 2026-10-27T19:36Z (biomes and loot failed) and by `/reload` at 20:05Z and 20:21Z (both clean): `minecraft/logs/latest.log` records all three runs, `minecraft/logs/kubejs/server.log` only the last `/reload`, and `minecraft/local/visualizer/meta.json` only the last run.
