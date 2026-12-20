---
title: Enchanting Removal & Skill Mining
summary: Vanilla enchanting retirement plan, Enchantment Ledger, Knack mining abilities (Sequenced/Astral deprecated), vein-only tin, Builder's Floor, and B-236 stints.
kind: proposal
status: draft
updated: 2026-12-20
depends_on:
  - knowledge/technical/suite-bridges/suite-knack.md
  - knowledge/technical/suite-bridges/suite-stint.md
  - knowledge/technical/suite-bridges/suite-lode.md
relates_to:
  - knowledge/gameplay/materials/metals-and-ores.md
  - knowledge/gameplay/magic.md
  - knowledge/gameplay/suite-roadmap/haft-and-helm.md
---

# Enchanting Removal & Skill Mining

Pack-level design replacing vanilla enchanting with skill-expressive tool abilities ([Knack](../technical/suite-bridges/suite-knack.md)) and hands-on ore extraction ([Stint](../technical/suite-bridges/suite-stint.md) + [Lode](../technical/suite-bridges/suite-lode.md) + [Qualia](../technical/suite-bridges/suite-qualia.md)).

## Vanilla Enchanting Retirement & Enchantment Ledger

Settled direction (author call, 2026-11-30): **vanilla enchanting is removed whole** — enchanting table, enchanted books in loot, anvil combining, enchanted villager trades, enchanted mob gear, Mending, and Unbreaking — replaced by skill-based tool knacks, Cantrip staff magic ([Magic](magic.md)), and physical equipment care ([Haft and Helm](suite-roadmap/haft-and-helm.md)).

- **Do not flip the switch early:** Vanilla enchanting stays enabled until survival Knack acquisition is live (currently only a debug `faetouched:knack_swapper` exists; survival loop — candidate: Enchanter cords/mastery — is unbuilt).
- **Mandatory Enchantment Ledger (pre-switch checklist):** Before removing enchanting, settle every vanilla enchantment's replacement, starting with:
  - **Silk Touch** (highest priority: where does intact-block harvesting move?).
  - **Fortune & Looting** (dropped outright, or replaced by Qualia / vein cut / mob interactions?).
  - **Plain item renaming** (new home once anvil screens are retired).
  - **Four extra modded anvils:** BetterEnd and BetterNether anvils (already covered by disabling BetterNether/BetterEnd stations per [Dimensions](../world/worldgen/dimensions.md)).
- **Tooling & candidate mods to disable/rework (author approval required):**
  - `Reliable Remover` (installed) reaches anvils, loot, and trades — verify in game before writing custom removal code.
  - `Easy Anvils` stays (with enchanting blocked) until [Haft and Helm](suite-roadmap/haft-and-helm.md)'s mending bench replaces it.
  - Candidate mods losing purpose on switch-off: `Mending Rework`, `Mending + Infinity`, `Enchantment Descriptions`, `EMI Enchanting` *(note: `Modest Magic` was already disabled on 2026-12-17)*.
  - Ore-viewer EMI cards will mislead once all ores migrate to Lode/Stint veins and must be hidden or replaced with Lode/Stint info pages.

## Scale Mining Abilities (`Knack`)

Author premise (2026-11-30): abilities should bolster distinct ways of playing rather than grant flat stat inflation. A tool holds **at most one `active` knack** (`ToolTypeReader` enforces mutual exclusion) plus optional `passive` slots (`innate`, `conferred`, or `derived`).

| Ability | Status | Mechanics |
|---|---|---|
| **Momentum** (`knack:ramp` / `faetouched:momentum`) | **Built** (`Knack 0.4.0`) | Mining speed ramps up while holding mine; releasing ends the ramp |
| **Surge** (`knack:burst` / `faetouched:surge`) | **Built** (`Knack 0.4.0`) | Temporary burst of mining speed on unused right-click activation |
| **Tempo Striking** (`knack:timed_strike` / `faetouched:tempo`) | **Archived** (`0.4.0`, `suite/archive/tempo/`) | Rhythm instant-break overlay; archived 2026-12-13 (`B-181`) |
| **Sequenced Mining** | **Deprecated (2026-12-20)** | Highlighted combo block widening AoE — dropped from planned scope by author call |
| **Astral Mining** | **Deprecated (2026-12-20)** | Floating detached tool mining an area — dropped from planned scope by author call |

- **Next Knack work:** Survival knack acquisition loop (Enchanter script/outcomes), balance/feel pass on Momentum & Surge, and worn/nested-part carrier resolution once [Haft and Helm](suite-roadmap/haft-and-helm.md) arrives.

## Ore Veins, Builder's Floor & `B-236` Redesign

- **Unbreakable Lode veins (`Lode 0.2.3` + `Stint 0.13.0`):** Ore veins cannot be broken normally and drop their ore only via a resumable, non-player-locked Stint sequence (guarded by Heddle break reservations, since hardness `-1` alone does not stop all modded block removers).
- **Loose tin ore deprecated (author call, 2026-12-20):** Loose underground `faetouched:tin_ore` worldgen is deprecated ([Metals & Ores](materials/metals-and-ores.md)). The **Builder's Floor** is preserved by guaranteeing that every vein stint's required steps are completable with **zero skill** using the tier's ordinary pickaxe for full base ore count at default Qualia (`rough` Cut / ordinary Richness).
- **Hand veins vs. bulk drills:** Hand-worked Lode veins are **finite and Qualia-graded** (`faetouched:richness` `0–100%` richer than ordinary; `faetouched:cut` `rough`/`fair`/`clean`), while Stage 3–4 Create Ore Excavation drilled veins are **infinite and ordinary-grade**.
- **Replacing vein memory flashes (`B-236`, author call 2026-12-18, `ideas.md`):** Chiseling and spiking feel thematically strong, whereas the `stint:recall` memory flash feels arbitrary. The author selected **sounding the rock (tapping for pitch proximity to flaws) paired with plug-and-feather wedges (kept even by striking the slackest)** as the replacement vein stint for `B-236` (deferred seeds for higher-tier ores: raking light, wetting/heating faces, fire-setting, following streaks, shoring).

## Open Questions

1. Final Enchantment Ledger assignments (especially Silk Touch, Fortune/Looting, and plain renaming).
2. Exact approval to disable `Mending Rework`, `Mending + Infinity`, `Enchantment Descriptions`, and `EMI Enchanting` when survival Knack acquisition ships.
3. Remaining unread third-party vein block-remover audits (`suite-stint.md`).

## Sources

- Extracted from archived [systems-suite.md](../archive/proposals/systems-suite.md), [systems-suite-gameplan.md](../archive/proposals/systems-suite-gameplan.md), `knowledge/ideas.md` (line 73), and updated with 2026-12-20 author calls deprecating `Sequenced`/`Astral` mining and loose tin ore.
