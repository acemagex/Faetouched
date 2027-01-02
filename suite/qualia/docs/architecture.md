---
title: "Qualia Architecture & Settled Invariants"
summary: "Core terminology, shape/combine/remainder contracts, storage defaults, unified formatter, EMI/Jade hooks, entities, effects, and client looks."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/qualia/src/main/java/dev/acemagex/qualia/api/**
---
# Qualia Architecture & Settled Invariants

Qualia (`qualia`, package `dev.acemagex.qualia`, current version `0.15.0`, network version `"5"`) gives items, fluids, gases, and entities pack-defined properties (**qualia**; singular **quale**). Qualia supplies the storage, shape registry, combining, carry/breeding/spawn/effect/look engines, recipe ingredients, and display formatting; packs declare all qualia and rules as data.

## Core Principles & Terms

- **Terminology:** A **quale** is one named property (`purity`, `grit`, `fineness`; `"Quality"` stays free for pack use). A **shape** defines the stored value kind, bounds, ordering, combining, and formatting. A **carrier** is `item`, `fluid`, `gas`, or `entity`.
- **Pack-owned declarations:** Qualia live under `data/<namespace>/qualia/quale/<path>.json` in the pack's or third-party mod's namespace (`minecraft:` and `qualia:` are refused). Unknown keys fail loading with the file named.
- **Public API & isolation:** Only `dev.acemagex.qualia.api` is public (`QualiaApi.install`, `Services`, and `Quale` constructors are `@ApiStatus.Internal` with caller-module validation). Other suite mods never require Qualia: they reach it through Heddle's registries, merger, describer, and `MadeEvent`. Gas in the world has no such route, so a gas mod calls [`QualiaApi.gas()`](gases.md) itself, and a mod that moves blocks calls [`liftPlaced` and `layPlaced`](placed-blocks.md#for-a-mod-that-moves-blocks). Optional compat (`kubejs`, `jade`, `emi`) lives solely under `compat/<mod>/`.
- **Config safety rule (suite-wide):** Never pass `List.of` / `Set.of` directly to NeoForge config validators (they throw on `null` during first-launch default generation). Every mod config requires a first-load unit test, since no server run shows the fault: a headless server registers no client config. In the game NeoForge loads no client config after the bad one, and the crash report names whichever mod reads its own next.

## Shapes, Combining & Storage Invariants

- **Shape contract (`RegisterShapesEvent`):** Every shape supplies a bounded whole-number stored form, ordering (or unordered), numeric reading, score/number landing, allowed combine rules, display formatting, and data parser.
  - **What is shown is what is stored:** Two stacks displaying identically have identical stored values; shapes never hide extra precision. (Gas in the world is no stack: its cells keep [a finer figure](gases.md).)
  - **Landing rounds down:** Numeric/score conversions and combines round down so combining never produces a higher value than the best input.
  - **Reserved names (`Shape.reserved`):** Combines Heddle's reserved names (`type`, `reason`, `subject`, `heddle_*`) with Qualia's (`quale`, `carrier`, `mode`, `value`, `score`, `outputs`, `stored`); shapes and recipe requirements cannot use them as custom test/write names.
- **Built-in shapes:**
  - `levels`: Ordered named steps (stored from `1`); score thresholds are **even by default** unless overridden.
  - `percentage`: Always a **whole number** `0`–`100` (score × 100 rounded down).
  - `number`: Required lowest/highest bounds + decimal places (`0` default); a score maps onto it in a straight line. The shape has no curve setting: a curve goes in the rule that gives the score ([rules.md](rules.md)).
  - `labels`: Unordered bitset stored in one integer (capped at **30 labels** per quale; append new labels at the end only). Supports **strength groups** (after every write/combine, a stronger label in the same group removes weaker ones) and combine rules `union` (non-exclusive merge keeping both) or `shared` (keep only labels present on all sides). Rejects ordered tests (`at_least`/`at_most`), `set_quale_from_score`, and bands.
- **Combining & minimum share:**
  - Combine rule is **required** whenever `carriers` includes `fluid` or `gas`. Gas carriers allow `weighted` or any allowed combine carrying a **`min_share`** (`1`–`50` percent, rejected on `weighted`).
  - `min_share` keeps a trace from dragging down or relabelling a tank on `lowest`, `highest`, `union`, and `shared`. Sides that agree are added together first, so many small ones that reach the share do count ([combine rules](qualia-files.md#combine-rules)). A gas cloud it [does not protect](gases.md#mixing).
  - `pick` / `pick_each` exist only as carry/breeding aggregates — never as a quale's combine rule (merges have no random source).
  - **Many-portion merges & holder remainders:** Qualia's Heddle merger rounds **once** across all portions, reads `MergeContext.side()`, and returns bounded rational remainder tags (`{format: 1, qualia: {"<id>": {total, over, shown}}}`) for `weighted` blends so repeated small pours do not drift downward while stacks taken out still display exact stored values.
- **Storage & defaults:**
  - Values live in a single data component (`qualia:values`) on item/fluid stacks and attachment (`qualia:values`) on entities, all versioned `{format: 1, values: {...}}`. Only Qualia writes them.
  - **Defaults are never stored;** empty components/attachments are removed so default-value stacks stay plain and stack with ordinary items. Unset qualia always read as their default, never `0` (except an unmatched named input in a carry formula, which yields Heddle's `0` stand-in).
  - **Gas:** In the world, each cell's qualia are one shared, immutable `GasGrade` that the gas mod keeps; `null` is plain gas. In a tank gas is a fluid stack and mixes as one (`MergeKind.GAS` changes nothing), and in a rule's context it is a fluid stack read with `"carrier": "gas"`. See [gases.md](gases.md).
  - **No hidden qualia:** Every stored value is shown (including undeclared qualia dimmed at the end as `<id>: <raw>`).

See [qualia-files.md](qualia-files.md), [shapes.md](shapes.md), and [rules.md](rules.md).

## Display, Tooltips & Recipe Viewers

- **Single formatter (`QualiaApi.lines`):** Item tooltips, Jade, commands, and Heddle's `Describers` (for mods that must not name Qualia) share one formatter so displays never disagree. Lines sort by quale ID; values at default emit no line.
- **Colour & colourblind cue:** Each quale declares an optional `colour` applied to the **quale's name only** (never overriding value colours; labels inside a `labels` quale get no individual colours). Optional pack-defined `bands` colour values red (bad), yellow (middle), or green (good) with a **small triangle mark beside good (▲) and bad (▼) values and no mark beside yellow**.
- **Loss warning:** Shown on graded item tooltips **under advanced tooltips (`F3+H`) only** (`"Kept only by the pack's own recipes"`).
- **Jade integration:** Dropped items display item tooltips automatically (formatter tolerates null player and uses an unstyled root with coloured children; Jade cuts a line over 250 pixels to plain text, and the formatter does not shorten one); block fluid tanks show qualia lines below tank bars; entities display synced qualia.
- **Recipes & EMI (`0.8.0`+):**
  - Any recipe type may demand a grade via `qualia:quale` (item) and `qualia:fluid_quale` (fluid) ingredients using shape tests, `stored`, and `lacks`. Unmodified recipes still accept graded inputs and output plain results unless a carry rule applies.
  - Example stacks carry unsaved `qualia:demand` markers for tooltip display.
  - Optional client **EMI plugin** (EMI only; JEI deferred) renders a corner mark (`Needs` / `Keeps`) in an open slot-free spot and per-item info pages (`qualia:carry_files` sync channel; gated by `recipe_viewer` config).

See [display.md](display.md), [carry-rules.md](carry-rules.md), and [recipes.md](recipes.md).

## Entities, Effects & Client Looks

- **Entities & player death:** Entity qualia survive mob conversion and dimension changes (and End exit). Player death behaviour is declared per quale via `on_death`: **`clear` (default)**, `keep`, or either followed by a respawn rule. Entity changes fire `QualeChangedEvent` / `QualiaEvents.entityChanged`; **stacks emit no change event** (avoiding preview noise).
- **Breeding & spawning:** `breeding/` (`parent_a`, `parent_b`, `offspring`, `inherit`) and `spawn/` (mob + nearest player, `player_within`, 128 blocks by default) support conditional mutations via Heddle rules. **No rule runs by itself** for worldgen mobs, `/summon` with data, or a baby from a spawn egg used on a grown mob: a script must call `Qualia.breed` or `Qualia.spawned` ([by hand](spawning.md#by-hand)). A villager's child gets spawn rules (type `breeding`, no parents), not breeding rules.
- **Effects (`effect/`):** Transient attribute modifiers (via curve or Heddle `number` formula, sampled on reconcile), infinite mob effects that milk does not remove unless `cures` lists it (`qualia:effects`, `{format: 1}`), and server particles. Max-health modifiers preserve health share and save true health in `qualia:health` (`{format: 1}`). Client tooltips compute item `number` formulas only when `answersOnClient()` is true (otherwise omitting bonus and logging once per file).
- **Client looks (`assets/<ns>/qualia/look/`):** Three tint modes — **`multiply`**, **`colourise`**, and **`hue_shift`** — all drawn via cached recoloured texture copies (`0.7.0` removed the z-fighting colour wash and `by: vertex`, falling back to passed model colour only when texture copying is unavailable), plus cutout/translucent/emissive overlays, a sheep's fleece by its colour, texture and thickness, client glow colour (winning over team colour), particles, and name tags. Items use per-quale/per-value item model properties (no item tint). Client switches live in `config/qualia-client.toml` (`mixins = false` hard off-switch).

See [entities.md](entities.md), [breeding-spawning.md](breeding.md), [effects.md](effects-attributes.md), and [look.md](look-tints.md).

- **Placed blocks (`placed/`):** A block keeps the qualia of the item it was placed from, in the chunk beside its blocks (`qualia:placed`, `{format: 1}`), and its drop has them again ([placed-blocks.md](placed-blocks.md)).

## Open / Deferred Items

- **Deferred features:** Server-backed rule-watch tooltips for server-only item formulas; Create filter/gauge compatibility ("at least X") and fluid-slot tooltip lines (compat mod); JEI plugin (if needed externally); item tinting (a registered colour handler replaces the item's own, so wrap `ItemColors.getColor` in a client mixin; it shows only on model layers with a `tintindex`); GeckoLib model tint and overlay (in a compatibility mod, not in Qualia: the author's call); values that change over time (proposed for qualia on items alone); Curios effect slots; periodic formula refresh intervals.
