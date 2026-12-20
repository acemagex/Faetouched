# Visualizer research (2026-10-27)

Researcher report for [decision 0010](../../knowledge/decisions/0010-pack-visualizer.md), session c383fe48. Nothing here was run in game.

## 1. Icons

**Recommendation: Icon Exporter (CyclopsMC, Modrinth `icon-exporter`), 1.21.1 NeoForge 1.4.2** (released 2026-08-30; MIT; client-side). Requires Cyclops Core (1.21.1 NeoForge 1.30.0, 2026-09-11, MIT). Neither is in the pack.

- `/iconexporter export [size]` writes transparent PNGs to `icon-exports-x<size>/`, named `<modid>__<itemid>__<n>.png`; fluids as `fluid__<id>.png`. `/iconexporter exportmetadata` writes JSON with an `image_file` field. Filters by mod ID or regex.
- Renders through the inventory item renderer, so block items come out as isometric inventory icons (1.4.2 fixes block shading, issue #41).
- Limits: only items in creative tabs (`CreativeModeTab.getDisplayItems()`; issue #29), so fill gaps from the fallback; needs a loaded world; a one-off run, repeated when mods change.
- Rejected: BlockExporter (no 1.21.1 build), Item Icon Exporter (All Rights Reserved, per held item), Isometric Renders Forked (no batch export), browser renderers (`deepslate` 0.27.2 needs a hand-built asset pipeline; `minecraft-blocks-render` last updated 2022; `prismarine-viewer` 2025-02).
- No icon export found in EMI, JEI or a KubeJS addon.
- Fallback: flat icons from the jars, resolving `assets/<ns>/models/item/<id>.json` through `parent` to `layer0`; top and side textures for blocks; a plain tile otherwise.

Sources: https://modrinth.com/mod/icon-exporter, https://github.com/CyclopsMC/IconExporter (branch `master-1.21-lts`), https://modrinth.com/mod/cyclops-core

## 2. Libraries (npm registry, 2026-10-27)

| Library | Latest | Released | Note |
|---|---|---|---|
| react | 19.3.1 | 2026-10-14 | |
| vite / @vitejs/plugin-react | 8.3.5 / 6.1.2 | 2026-10-21 / 2026-10-05 | Node `^20.19 \|\| >=22.12` |
| typescript | 7.0.2 | 2026-07-08 | Native compiler; see below |
| @xyflow/react | 12.12.0 | 2026-09-24 | 13 is pre-release only |
| elkjs | 0.12.0 | 2026-07-17 | Use `elkjs/lib/elk.bundled.js` in a worker |
| d3-hierarchy / d3-zoom | 3.1.2 / 3.0.0 | 2022 / 2021 | Stable, ESM; add `d3-selection` and `@types/d3-*` |
| motion | 14.7.1 | 2026-10-27 | Import from `motion/react`; 13 and 14 change nothing for the plan |
| radix-ui | 1.8.1 | 2026-10-12 | Context menu 2.4.1 |
| shadcn (CLI) | 4.23.0 | 2026-10-27 | Defaults to Base UI since 2026-07; `init -b radix` keeps Radix |
| @base-ui/react | 1.9.0 | | Stable since 2025-12-11 |
| tailwindcss + @tailwindcss/vite | 4.3.3 | 2026-07-16 | CSS-first: `@import "tailwindcss"`, no config file |
| @tanstack/react-table | 9.3.1 | 2026-10-12 | v9 stable 2026-08-04, breaking vs v8 (8.21.3) |
| @tanstack/react-virtual | 3.14.23 | 2026-10-26 | |
| @tanstack/react-router | 1.170.46 | 2026-10-22 | router-plugin 1.168.48 supports Vite 8 |
| zustand | 5.0.16 | 2026-10-22 | |
| minisearch | 7.2.0 | 2025-09-16 | Slow cadence, stable API |
| zod | 4.6.7 | 2026-10-12 | |

- **TanStack Table v9:** `useReactTable` becomes `useTable`; a `features` option from `tableFeatures()` is required and row models move into it; `createColumnHelper<typeof features, Row>`. Most examples online are v8. Source: https://tanstack.com/table/latest/docs/framework/react/guide/migrating
- **TypeScript 7:** no programmatic API until 7.1 (typescript-eslint needs `@typescript/typescript6`); `strict` defaults to true; `baseUrl` and `moduleResolution: node10` are errors, so use `paths: {"@/*": ["./src/*"]}` without `baseUrl` (shadcn's Vite guide still says `baseUrl`). Vite needs no compiler API; `tsc --noEmit` works. Source: https://devblogs.microsoft.com/typescript/announcing-typescript-7-0/
- **shadcn/ui:** https://ui.shadcn.com/docs/changelog/2026-07-base-ui-default
- **Motion:** https://github.com/motiondivision/motion/blob/main/CHANGELOG.md
- If a Dagre fallback is ever needed: `@dagrejs/dagre` 3.1.3, not `dagre` 0.8.5 (2019).
- No engine conflicts with Node 24.

## 3. KubeJS 7 (2101.7.2) export

Read from the installed jar `kubejs-neoforge-2101.7.2-build.377.jar`, upstream https://github.com/kube-mods/kubejs (branch `2101`), and the NeoForge 21.1.265 client jar's class files.

- **Recipes (recommended):** in `ServerEvents.loaded` or the first tick, `server.getRecipeManager().getRecipes()` gives `RecipeHolder`s (`id()`, `value()`). Encode each with `Recipe.CODEC` and `RegistryOps.create(JsonOps.INSTANCE, server.registryAccess())`; the output includes `type`. Wrap each in try/catch.
- **Recipes (fallback):** `ServerEvents.recipes`, `event.forEachRecipe('*', r => ...)`, `r.json`. Covers only `originalRecipes` (not recipes added in that event) and skips types without a schema.
- **Writing:** `JsonIO.write(path, JsonElement)` creates folders and pretty-prints; the existing dump script already uses it. Split recipes by namespace or type, since one file would be tens of MB.
- **Biomes:** `registryOrThrow(Registries.BIOME)`; NeoForge's `getMobSettings()` and `getGenerationSettings()` return the modifier-applied data (inferred from `modifiableBiomeInfo`; confirm with a mod-added spawn). Simplest: encode with `Biome.DIRECT_CODEC` (spawners, spawn costs, climate, 11 feature stages of placed-feature IDs).
- **Ores:** `Registries.PLACED_FEATURE` with `PlacedFeature.DIRECT_CODEC`, `Registries.CONFIGURED_FEATURE` with `ConfiguredFeature.DIRECT_CODEC`; ore types `minecraft:ore` and `scattered_ore`; heights and counts in the `count`, `rarity_filter` and `height_range` modifiers. Join by ID in the build step.
- **Loot:** `server.reloadableRegistries()` (member names unconfirmed, not in the client jar), `LootTable.DIRECT_CODEC` with ops from its lookup; entity to table via `EntityType.getDefaultLootTable()`, with per-variant tables (sheep colours) from the key listing.
- `/kubejs export debug` does not export recipes. `emi_ores` and `emi_loot` read the same data client-side, which makes a useful cross-check.
