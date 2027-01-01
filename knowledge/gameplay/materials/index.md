---
title: Materials & Ores
summary: Cold-iron spine, live 15-metal / 13-ore B-017 slice, coal-less overworld, Lode/Stint veins with Qualia, and eight proposed Factorio backbone chains.
kind: router
status: active
updated: 2026-12-31
---

# Materials & Ores

Canonical home for Faetouched's metals, ores, coal-less overworld rules, Lode/Stint ore veins, and long-term material backbone chains.

| Doc | Kind | Status | Read when you need... |
|---|---|---|---|
| [Metals, Ores & Live Veins](metals-and-ores.md) | spec | active | Live 15-metal / 13-ore B-017 slice, 112 recipes, coal-less overworld, 151-biome worldgen, Lode/Stint tin veins + Qualia (`cut`, `richness`, `vein_memory`), dowsing rod, deprecated loose tin ore, and KubeJS 7 traps |
| [Backbone Chains & Catalogue](chains-and-catalogue.md) | proposal | draft | Cold-iron folklore spine, 7-step tool ladder, 8 backbone chains, 184-entry catalogue summary, dropped Ore Growth note, Create Heat JS tiers, and open rework questions |

## The Author's Calls on Materials

- **Real materials keep their real names (2027-01-01):** a material that exists in reality carries its everyday modern name, in the game and in its ID. Only an invented one gets a fanciful name. "We don't need to rename materials that exist in reality, that's harder to parse." The author's picks among the names from before the rule (2027-01-01): Firedamp is now Methane, Vitriol is Sulfuric Acid with its Sulfuric Acid Mist, and Reek is Sulfur Dioxide. Argent, Quicksilver and Bog Miasma "can stay as they are", and so do the four ores Tinstone, Kupfernickel, Kobold Ore and Starfall Iron ("Keep them"). The IDs changed with the names; `startup_scripts/faetouched_gases.js` keeps the old ones as aliases, so what a world saved under them loads as the new.
- **Folklore-first palette:** Fae folklore first, then classical/adjacent myth — nothing science fiction.
- **Cold-iron spine & bog iron:** The realm's native iron is soft bog iron; true iron and steel are human-world cold iron. Accepted for now, and may change later (author calls, 2026-10-24 & 2026-10-28).
- **Coal-less overworld:** Vanilla coal and iron `underground_ores` are removed from `#minecraft:is_overworld`.
- **Start barebones, deepen incrementally:** Every recipe starts simple, and the author decides which ones get deeper. Existing items keep their names and IDs for now, and no new item stands in for a renamed one; steel starts as a plain blast-furnace step before expanding later. Today one iron ingot gives one `faetouched:steel_ingot` in 100 ticks (`faetouched:metals/steel/steel_ingot_from_iron_ingot_blasting`, in `minecraft/kubejs/server_scripts/faetouched_metals.js`; `.cookingTime(ticks)` changes the time). No steel tool exists. Raw iron smelts by the game's own recipe, and [Anneal](../../../suite/anneal/docs/index.md) makes a test blade from it, no ingot.
- **No third-party Ore Growth:** Third-party `oregrowth` was dropped (2026-12-20); Faetouched will build its own ore-growth system if needed.
- **Cross-dimension materials stay open:** BetterNether and BetterEnd crafting stations are disabled, while all their items, materials, crops, and mobs remain open for pack chains ([Dimensions](../../world/worldgen/dimensions.md)).

## Related Docs

- [Processing Techniques](../processing/index.md) — The 43 active techniques that chains draw from.
- [Enchanting & Mining](../enchanting-and-mining.md) — Vein skill stints, Builder's Floor, and upcoming `B-236` rock-sounding/wedge mining.
- [Lode](../../technical/suite-bridges/suite-lode.md), [Stint](../../technical/suite-bridges/suite-stint.md), and [Qualia](../../technical/suite-bridges/suite-qualia.md) — Pack integration contracts for live ore veins and ore qualia.
