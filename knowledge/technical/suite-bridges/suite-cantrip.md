---
title: "Cantrip (Faetouched Pack Integration)"
summary: "Faetouched pack integration notes for Cantrip (0.25.0): pack schools/Kinds, #cantrip:spared, Apothic/Better Combat/Curios/EntityJS interactions."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/cantrip/gradle.properties
  - minecraft/kubejs/startup_scripts/faetouched_cantrip.js
  - prototypes/magic/pack-slice.js
depends_on:
  - suite/cantrip/docs/index.md
---

# Cantrip (Pack Integration)

Cantrip (`cantrip`, package `dev.acemagex.cantrip`, version `0.25.0`, requiring Heddle `>= 0.31.0`, Helve `>= 0.7.0`, LDLib2 `>= 2.2.49` and Photon `>= 2.2.13`) is the suite's real-time carved-staff magic and enemy-break mod.

> **Canonical standalone technical docs:** [suite/cantrip/docs/index.md](../../../suite/cantrip/docs/index.md) ([README](../../../suite/cantrip/README.md)).
> **Historical Phase M0/B-203 contract & build diary:** [archive/apis/suite-cantrip-legacy.md](../../archive/apis/suite-cantrip-legacy.md) and [archive/suite-v1-mods/cantrip.md](../../archive/suite-v1-mods/cantrip.md).

## Canonical Documentation Map (`suite/cantrip/docs/`)

| Area | Canonical Docs |
|---|---|
| Architecture & gameplay | [architecture.md](../../../suite/cantrip/docs/architecture.md), [rules-engine.md](../../../suite/cantrip/docs/rules-engine.md), [enemies-and-break.md](../../../suite/cantrip/docs/enemies-and-break.md), [playable-core.md](../../../suite/cantrip/docs/playable-core.md), [slice-and-roadmap.md](../../../suite/cantrip/docs/slice-and-roadmap.md) |
| Data formats & tests | [data-formats-spells.md](../../../suite/cantrip/docs/data-formats-spells.md), [data-formats-staff-and-curios.md](../../../suite/cantrip/docs/data-formats-staff-and-curios.md), [data-formats-enemies.md](../../../suite/cantrip/docs/data-formats-enemies.md), [data-formats-making.md](../../../suite/cantrip/docs/data-formats-making.md), [recipe-viewer.md](../../../suite/cantrip/docs/recipe-viewer.md), [testing.md](../../../suite/cantrip/docs/testing.md) |

## Faetouched Pack Integration Notes

- **Pack-defined schools & Kinds:** Faetouched declares three playstyle school tags (`Summoning`, `Sorcery`, `Ritualism`) and three placeholder Kinds (`k1` to `k3`). `Enchanting` and the four real Kinds (`construct`, `living`, `undead`, `elemental`) come with Segment 5, where the author defines their immunities.
- **Spared entities (`#cantrip:spared`):** Includes custom NPCs (`easy_npc`), so area spells do not harm merchants; teammates follow the server's PvP setting.
- **Third-party mod interactions:**
  - **Apothic Attributes (`2.11.0`):** Physical spells and weapons follow Apothic's armour formula; `cantrip:cannot_crit` disables Apothic's 5% base crit on spells; non-Physical spells carry `neoforge:is_magic`. Its extra melee hits name the player as what struck, so each would count as another sword swing and fill the break meter: the pack keeps them in `#cantrip:not_weapon_hits`. Add any new damage type that a player deals beside their swing.
  - **Better Combat (`2.4.0`):** `StaffItem` uses the one-handed `wand` preset. Never include `battlestaff` in a pack staff ID, or Better Combat assigns its two-handed preset and blocks the off-hand.
  - **Curios (`9.6.1`):** Magic curios use ordinary Curios slots with no hard cap.
  - **EntityJS (`1.5.3`):** Summons and custom enemies are authored via EntityJS + scripts, consuming Cantrip's ownership attachment and Species data.
  - **LDLib2 (`2.2.52`):** Required by Cantrip `0.5.0+` (already required by Multiblocked2 and Photon).
  - **Photon (`2.2.14`):** Required by Cantrip `0.17.0+`, on servers too, by the author's choice: [Photon as the Effects Backbone](../photon-effects.md).
- **Stint carving & broken staff:** [From a log to a cast](cantrip-log-to-cast.md) is the pack's placeholder way to make one staff in survival. The pack's sequences make staves, glyphs and enchantments through Cantrip's five [making outcomes](../../../suite/cantrip/docs/data-formats-making.md). Cantrip registers the broken staff item (`cantrip:broken_staff`) dropped via `stint:carve`'s `remains`; in the pack it burns for 400 ticks (`data/neoforge/data_maps/item/furnace_fuels.json`) or crafts into 4 sticks (`faetouched:staff_making/sticks_from_broken_staff`).
- **Staff workshop:** `startup_scripts/faetouched_cantrip.js` registers `faetouched:cantrip_staff_stand`, `faetouched:cantrip_cutting_block`, `faetouched:cantrip_attuning_stone` and `faetouched:cantrip_reading_stand` from Cantrip's own block classes, as [the workshop](../../../suite/cantrip/docs/workshop.md) describes, and each only while the installed Cantrip has its class. So the pack's files and the jar may arrive in either order. The stand needs Cantrip `0.19.0`, the cutting block `0.20.0`, the attuning stone `0.21.0` and the reading stand `0.24.0`; sending a gem needs `0.22.0`, the stand's page `0.23.0`, and turning an old station into a stand `0.25.0`. Their recipes, pages, looks and textures are placeholders. What each is for is in the [design](../../gameplay/diegetic-ui/staff-station.md). The staff station stays beside them until the author has played them. `/cantrip test workshop` sets up two stands with staves, a cutting block with raw gems, an attuning stone and a reading stand.
- **Placeholder slice & final roster:** Current `faetouched:` test staves/gems/creatures (generated by `prototypes/magic/pack-slice.js`, tested with `/cantrip test pens` and `/cantrip test staff <1-3>`) are structural placeholders only: the fire bolt, the poison pool and the summons have a `look` of their own, S7 has one effect for all its moments and is shown as it is wound up, the oak staff has a colour (both need Cantrip `0.14.0`), E1 blinks away from a blow and E4 turns bolts of fire aside. No other creature of the game is given a Kind, a Type or a Species. The script keeps what it wrote (`pack-slice.json`), leaves alone every file changed or taken out since, and names it. Jade shows what a creature resists, so the pack has no `resistance_display`. Final pack spells, glyphs, frames, woods, enchantments, and curios will be authored from scratch in Segment 7 and audited with `node tools/suite.js staves`.
- **Smithing/engraving forward note:** Non-staff weapon-hit hooks are built to accept typed damage and effect triggers for future smithing/engraving systems.
