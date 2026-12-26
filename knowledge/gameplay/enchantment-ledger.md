---
title: Enchantment Ledger
summary: "All 112 enchantments in the pack: where each comes from, its fate when enchanting is removed, and which cannot be replaced yet."
kind: spec
status: active
updated: 2026-12-24
date: 2026-12-22
depends_on:
  - knowledge/gameplay/enchanting-and-mining.md
relates_to:
  - knowledge/technical/suite-bridges/suite-knack.md
  - knowledge/gameplay/suite-roadmap/haft-and-helm.md
  - knowledge/gameplay/magic.md
---

# Enchantment Ledger

> **Status: accepted whole by the author (2026-12-23).** Enchanting is still on, and this page doesn't switch it off. The switch waits until armour and weapons have their replacements too, and it is asked about again before it happens.

The pack has **112 enchantments**: 42 from the game and 70 from nine mods.

## Decisions of the Author

| # | Question | Decided |
|---|---|---|
| 1 | Silk Touch | **A knack**, so a pick is either fast or careful. It needs new code in Knack first |
| 2 | Fortune and Looting | **Gone.** Extra yield comes from veins and processing |
| 3 | The 70 modded ones | **All gone.** Alex's Caves loses most, with 51. |
| 4 | Gear that is made already enchanted | **Made plain**, like everything else |
| 5 | Wall jump and double jump | **Stay free for everyone**, as they are now. Only their enchantments go |
| 6 | Renaming items | **Stays on the anvil** until the mending bench exists |
| 7 | Mods with nothing left to do | **Turn off at the switch:** Mending + Infinity, EMI Enchanting and Enchantment Descriptions |

## What Can't Be Replaced Yet

| What is lost | Why it matters | What it waits for |
|---|---|---|
| **Any of it, in survival** | Knacks are the replacement, and a player can't get one: only a test item gives them | A way to earn knacks, not designed yet |
| **Silk Touch** | 554 blocks drop themselves only to it, and 279 of those drop nothing otherwise, among them plain and stained glass, packed and blue ice, coral plants and the game's sculk blocks | Knack has no way to change what a block drops |
| **Mending, Unbreaking** | Tools wear out for good, or are repaired on an anvil | Haft and Helm: wear and mending are built, with three test tools |
| **Armour and weapon bonuses** | Armour, swords and bows only get weaker | Haft and Helm: linings and dyes are built, [with placeholders](../technical/suite-bridges/suite-haftandhelm.md#what-stands-in-for-armours-enchantments) on one test doublet; typed weapon damage |
| **Trident and mace abilities** | A trident no longer returns or carries its thrower | Nothing is planned |

**So the switch waits for three things (the author, 2026-12-23):** a way for survival players to get knacks, a knack for Silk Touch, and replacements for the armour and weapon bonuses. Mending tools comes with the last.

## The Game's Own 42

| Enchantments | What they do | Fate |
|---|---|---|
| `silk_touch` | Takes blocks whole | **A knack** (decision 1) |
| `fortune`, `looting` | More drops | **Gone** (decision 2) |
| `efficiency` | Faster mining | **Replacement built** for pickaxes (Momentum and Surge), but survival players can't get it yet. Other tools have none |
| `mending`, `unbreaking` | Tools last | **Replaced later** by equipment care |
| `protection`, `blast_protection`, `fire_protection`, `projectile_protection`, `thorns` | Tougher armour | **Replaced later** by linings and dyes |
| `sharpness`, `smite`, `bane_of_arthropods`, `impaling`, `power`, `sweeping_edge`, `breach`, `density` | More damage | **Gone** as plain numbers. Typed damage comes later |
| `fire_aspect`, `flame`, `knockback`, `punch`, `channeling` | Effects on a hit | **Replaced later** by typed weapons |
| `multishot`, `piercing`, `quick_charge`, `infinity` | Better bows and crossbows | **Gone** |
| `loyalty`, `riptide`, `wind_burst` | Trident and mace abilities | **Gone**, unless the author wants one as a knack |
| `aqua_affinity`, `respiration`, `depth_strider` | Working underwater | **Gone.** Create's diving helmet still gives Aqua Affinity by itself |
| `feather_falling`, `frost_walker`, `soul_speed`, `swift_sneak` | Moving better | **Gone** |
| `lure`, `luck_of_the_sea` | Better fishing | **Gone** |
| `binding_curse`, `vanishing_curse` | Curses | **Gone** |

**Where they come from today.** The enchanting table gives 35 of them. The other seven never come from it: Mending, Frost Walker, Soul Speed, Swift Sneak, Wind Burst and the two curses. Better End has recipes for books of the first four. Across the pack, 99 loot tables can give enchanted things, and mobs can carry them. Many of those tables belong to structures the pack has switched off ([ADR 0016](../decisions/0016-structure-keep-list.md)).

## The 70 from Mods

All are **gone** at the switch (decision 3).

| Mod | Enchantments | Where they come from today |
|---|---|---|
| Alex's Caves | `arrow_inducting`, `astral_transferring`, `bonking`, `bouncing_bolt`, `bouncy_ball`, `charting_call`, `chomping_spirit`, `crystallization`, `dark_nock`, `dazing_sweep`, `detonating_death`, `double_stab`, `energy_efficiency`, `enveloping_bubble`, `explosive_flavor`, `far_flung`, `ferrous_haste`, `field_extension`, `flinging`, `gamma_ray`, `heavy_slam`, `herd_phalanx`, `humungous_hex`, `impending_stab`, `lasting_morale`, `multiple_mint`, `peppermint_punting`, `plummeting_flight`, `precise_volley`, `rapid_possession`, `relentless_darkness`, `sated_blade`, `sea_swing`, `seapairing`, `second_wave`, `seekcandy`, `shaded_respite`, `sharp_cane`, `sightless`, `soak_seeking`, `solar`, `spell_lasting`, `straight_hook`, `swiftwood`, `targeted_ricochet`, `taxing_bellow`, `triple_splash`, `triple_split`, `tsunami`, `twilight_perfection`, `x_ray` | Enchanting table, and rarely a Deep One's barter. Each improves one of its own weapons or tools, which still work without it |
| Twilight Forest | `chill_aura`, `destruction`, `fire_react`, `renewal` | Chests in its own dimension, which is due to close |
| Wall-Jump | `double_jump`, `speed_boost`, `wall_jump` | No source of its own; only a Deep One's barter can roll them. The pack's settings already give everyone the wall jump and one double jump |
| Supplementaries | `carousel`, `stasis`, `whimsy` | End city, dungeon and outpost chests, all switched off |
| Aileron | `cloudskipper`, `smokestack` | End city chests, which are switched off |
| Better End | `end_veil`, `resonance` | Resonance: the table and a recipe. End Veil: only a Deep One's barter |
| Better Nether | `obsidian_breaker`, `ruby_fire` | Built into its own gear |
| Create | `capacity`, `potato_recovery` | Table and loot |
| Farmer's Delight | `backstabbing` | Table and loot |

## Notes for the Switch

- **Gear made enchanted:** 24 Twilight Forest recipes make ironwood, steeleaf, yeti and naga gear with enchantments. Better Nether's flaming ruby gear comes with Rubys' Fire. That pickaxe also has Mending, and Better Nether's better pickaxes have Obsidian Breaker.
- **Better End has 39 recipes** that make enchanted books. They close with its infusion ritual, or need removing.
- **Some loot ignores every list.** 15 loot tables name no enchantments the game can read, so they can roll any of the 112. Alex's Caves' Deep One barters look like the only ones still in play.
- **Keep the IDs of Silk Touch and Aqua Affinity in the game.** Create's diving helmet asks for Aqua Affinity by name and would fail without it. A careful pick will probably work by handing the drop roll a Silk Touch tool, so a rule that strips that ID everywhere would break it.
- **Knack needs a new hook** for that: its behaviours can change mining speed, not drops.
- **Reliable Remover** has code for the enchanting table, loot, trades, anvils and items. No rule is active, and nobody has tried it on enchantments here.
- **Experience keeps only a small use:** Waystones charges up to 27 points a trip, about three levels from zero.

## Sources

- Every enabled jar, jars inside them included, and the game's data, read on 2026-12-22. The IDs are in `reference/dumps/extra-ids-enchantments.txt`. This is what the files say; no running game was asked, and no barter was tried.
- Source of Create, Better Nether and Wall-Jump; the pack's `walljump.json5`, `waystones-common.toml` and `structurify.json`; Knack's [behaviour hooks](../../suite/knack/docs/behaviours.md).
- The block count reads each block's own drops. A block another mod's code drops in its own way would be missed.
