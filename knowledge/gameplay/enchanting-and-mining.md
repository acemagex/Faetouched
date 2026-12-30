---
title: Enchanting Removal & Skill Mining
summary: Vanilla enchanting retirement plan, Enchantment Ledger, Knack mining abilities (Sequenced/Astral deprecated), vein-only tin, Builder's Floor, and B-236 stints.
kind: proposal
status: draft
updated: 2026-12-30
depends_on:
  - knowledge/technical/suite-bridges/suite-knack.md
  - knowledge/technical/suite-bridges/suite-stint.md
  - knowledge/technical/suite-bridges/suite-lode.md
relates_to:
  - knowledge/gameplay/enchantment-ledger.md
  - knowledge/gameplay/materials/metals-and-ores.md
  - knowledge/gameplay/magic.md
  - knowledge/gameplay/suite-roadmap/haft-and-helm.md
---

# Enchanting Removal & Skill Mining

Pack-level design replacing vanilla enchanting with skill-expressive tool abilities ([Knack](../technical/suite-bridges/suite-knack.md)) and hands-on ore extraction ([Stint](../technical/suite-bridges/suite-stint.md) + [Lode](../technical/suite-bridges/suite-lode.md) + [Qualia](../technical/suite-bridges/suite-qualia.md)).

## Vanilla Enchanting Retirement & Enchantment Ledger

Settled direction (author call, 2026-11-30): **vanilla enchanting is removed whole** — enchanting table, enchanted books in loot, anvil combining, enchanted villager trades, enchanted mob gear, Mending, and Unbreaking — replaced by skill-based tool knacks, Cantrip staff magic ([Magic](magic.md)), and physical equipment care ([Haft and Helm](suite-roadmap/haft-and-helm.md)).

- **Do not flip the switch early:** Vanilla enchanting stays enabled until survival Knack acquisition is live, Silk Touch has its knack, and armour and weapon bonuses have replacements too (author call, 2026-12-23) (currently only a debug `faetouched:knack_swapper` exists; survival loop — candidate: Enchanter cords/mastery — is unbuilt).
- **The ledger comes first:** the [Enchantment Ledger](enchantment-ledger.md) lists all 112 enchantments with the fate of each, and what can't be replaced yet. The author accepted it whole on 2026-12-23.
- **Four extra modded anvils:** Better End's and Better Nether's go when their stations are disabled ([Dimensions](../world/worldgen/dimensions.md)).
- **Villager trades look closed already:** No Villager Trades empties every villager's offers once a second (read in its files, not tried in the game).
- **Tooling & candidate mods to disable/rework (author approval required):**
  - `Reliable Remover` (installed) reaches anvils, loot, and trades — verify in game before writing custom removal code.
  - `Easy Anvils` stays (with enchanting blocked) until [Haft and Helm](suite-roadmap/haft-and-helm.md)'s mending bench replaces it.
  - Turned off at the switch (decided, [ledger](enchantment-ledger.md), question 7): `Mending + Infinity`, `Enchantment Descriptions`, `EMI Enchanting` *(note: `Modest Magic` was already disabled on 2026-12-17)*.
  - Ore-viewer EMI cards will mislead once all ores migrate to Lode/Stint veins and must be hidden or replaced with Lode/Stint info pages.

## Scale Mining Abilities (`Knack`)

Author premise (2026-11-30): abilities bolster distinct ways of playing. Using a tool in the game takes almost no skill, so an enchantment has nothing to bolster. First comes a way of using tools that a player can get better at; then one player picks what helps their style, and another picks something else. Nothing that only makes a number go up.

**A knack or a stint?** A knack changes how an ordinary action goes and turns skill into speed. A stint replaces the ordinary action on a chosen target and turns skill into quality.
 A tool holds **at most one `active` knack** (`ToolTypeReader` enforces mutual exclusion) plus optional `passive` slots (`innate`, `conferred`, or `derived`).

| Ability | Status | Mechanics |
|---|---|---|
| **Momentum** (`knack:ramp` / `faetouched:momentum`) | **Built** (Knack) | Mining speed ramps up while holding mine; letting go holds the step, and it falls back after 1 second without mining |
| **Surge** (`knack:burst` / `faetouched:surge`) | **Built** (Knack) | Temporary burst of mining speed on unused right-click activation |
| **Tempo Striking** (`knack:timed_strike` / `faetouched:tempo`) | **Archived** (`0.4.0`, `suite/archive/tempo/`) | Rhythm instant-break overlay; archived 2026-12-13 (`B-181`) |
| **Sequenced Mining** | **Out (author, confirmed 2026-12-30)** | Highlighted combo block widening AoE — dropped from planned scope by author call |
| **Astral Mining** | **Out (author, confirmed 2026-12-30)** | Floating detached tool mining an area — dropped from planned scope by author call |

- **Next Knack work:** Survival knack acquisition loop (Enchanter script/outcomes), balance/feel pass on Momentum & Surge, and worn/nested-part carrier resolution once [Haft and Helm](suite-roadmap/haft-and-helm.md) arrives.

## Ore Veins, Builder's Floor & `B-236` Redesign

- **Unbreakable Lode veins (Lode + Stint):** Ore veins cannot be broken normally and drop their ore only via a resumable, non-player-locked Stint sequence (guarded by Heddle break reservations, since hardness `-1` alone does not stop all modded block removers).
- **Loose tin ore deprecated (author, confirmed 2026-12-30):** Loose underground `faetouched:tin_ore` worldgen is deprecated ([Metals & Ores](materials/metals-and-ores.md)). The author's rule of 2026-11-30 has two floors: loose surface deposits stay normally mineable, and a stint can always be finished with no skill for the full count. The first ended for tin; whether it holds for the ores after it belongs to the later task on materials. The second, the **Builder's Floor**, is kept by guaranteeing that every vein stint's required steps are completable with **zero skill** using the tier's ordinary pickaxe for full base ore count at default Qualia (`rough` Cut / ordinary Richness).
- **Hand veins vs. bulk drills:** Hand-worked Lode veins are **finite and Qualia-graded** (`faetouched:richness` `0–100%` richer than ordinary; `faetouched:cut` `rough`/`fair`/`clean`), while Stage 3–4 Create Ore Excavation drilled veins are **infinite and ordinary-grade** at first. Whether upgrades lift that is picked for each process ([Machines and Handwork](professions/reusable-patterns.md#machines-and-handwork-settled)).
- **Replacing vein memory flashes (`B-236`, author calls 2026-12-18 and 2026-12-23):** Chiseling and spiking feel thematically strong; the memory flash felt arbitrary and is out of every vein. The author selected **sounding the rock (tapping for pitch proximity to flaws) paired with plug-and-feather wedges (kept even by striking the slackest)** as the replacement vein stint for `B-236` (deferred seeds for higher-tier ores: raking light, wetting/heating faces, fire-setting, following streaks, shoring).

## Open Questions

1. How a survival player gets a knack, and how many tools need one before the switch.
2. Remaining unread third-party vein block-remover audits (`suite-stint.md`).

## Sources

- Extracted from archived [systems-suite.md](../archive/proposals/systems-suite.md), [systems-suite-gameplan.md](../archive/proposals/systems-suite-gameplan.md), `knowledge/ideas.md` (line 73), and updated with 2026-12-20 author calls deprecating `Sequenced`/`Astral` mining and loose tin ore.
