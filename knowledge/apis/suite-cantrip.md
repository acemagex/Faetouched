---
type: Scripting API
title: Cantrip (Suite Magic Mod)
summary: Present-tense index and Faetouched pack notes for Cantrip (0.5.0), the suite's magic mod, linking its canonical modular docs under suite/cantrip/docs/.
tags: [java, magic, cantrip, suite, architecture]
mods: { apothic_attributes: "2.11.0", bettercombat: "2.4.0+1.21.1", curios: "9.6.1+1.21.1", ldlib2: "2.2.51", photon: "2.2.13", ftbteams: "2101.1.12", keeper_wisps: "1.0.4+1.21.1+neoforge", easy_npc: "7.22.2", entityjs: "1.5.3", kubejs: "2101.7.2-build.381" }
status: active
generated: { by: antigravity/gemini-neon-xhigh, at: 2026-12-20T03:20:26Z }
files: [../../suite/cantrip/README.md, ../../suite/cantrip/docs/architecture.md, ../../suite/cantrip/docs/rules-engine.md, ../../suite/cantrip/docs/enemies-and-break.md, ../../suite/cantrip/docs/playable-core.md, ../../suite/cantrip/docs/slice-and-roadmap.md]
---

# Cantrip

Cantrip (`cantrip`, package `dev.acemagex.cantrip`, version `0.5.0`, requiring Heddle `>= 0.11.0` and LDLib2 `>= 2.2.49`) is the systems suite's real-time magic mod. Players wield a carved four-faced staff with swappable spell gems, permanent carved glyphs, a playstyle frame, an elemental wood, a permanent break-effect enchantment, and worn curios joined through named effects, against enemies with Kind/Type/Species resistances and universal break meters.

> **Canonical technical documentation lives beside the code** in [suite/cantrip/README.md](../../suite/cantrip/README.md) and `suite/cantrip/docs/`.
> **Historical Phase M0/B-203 paper contract, full author transcripts (Choices 1–25, Q120–Q158, Q170), and detailed slice arithmetic:** preserved verbatim in [archive/apis/suite-cantrip-legacy.md](/archive/apis/suite-cantrip-legacy.md).

## Canonical Documentation Map (`suite/cantrip/docs/`)

| Area | Canonical Doc | Scope |
|---|---|---|
| Architecture, bounds & storage | [architecture.md](../../suite/cantrip/docs/architecture.md) | 6-part staff & curio model, engine invariants & authoring rules, stored components/attachments, sync channels, network v2 payloads, configs & public API |
| Rules engine | [rules-engine.md](../../suite/cantrip/docs/rules-engine.md) | 8 elements & policy tags, unified tags, 19 stats & additive pipeline, 9-step damage function, charges spent & hybrid recharge, 18 events/budgets, curio pairing, statuses & CC clarity |
| Enemies, break & State Alchemy | [enemies-and-break.md](../../suite/cantrip/docs/enemies-and-break.md) | Kind/Type/Species taxonomy, 5-step resistance order & 99% Physical ceiling, break meter/window/lockout, enchantment break effects, player weapon hits, relations, creature bearers & coat-flip triggers |
| Playable core & client UX | [playable-core.md](../../suite/cantrip/docs/playable-core.md) | Staff/gem/spellbook items, attunement, controls/buffering/prediction, stint input priority, windup/stream held spells, targeting & 17 pieces, summons, LDLib2 workstation/codex, curios & HUD |
| Test slice, Stint handoffs & roadmap | [slice-and-roadmap.md](../../suite/cantrip/docs/slice-and-roadmap.md) | Built-in `-Dcantrip.test=true` slice, `RandomLoadoutTest` & `tools/suite.js staves` limits, Stint `carve`/`trace` Heddle outcomes, shipped `0.1`–`0.5` & Segments `5`–`7` |
| Data formats, tests & UI mockup | [data-formats.md](../../suite/cantrip/docs/data-formats.md), [testing.md](../../suite/cantrip/docs/testing.md), [station-mockup.html](../../suite/cantrip/docs/station-mockup.html) | Datapack JSON schemas (`data/<ns>/cantrip/`), JUnit/mutant/server test suites, compact workstation UI layout |

## Faetouched Pack Integration Notes

- **Pack-defined schools & Kinds:** Cantrip ships no schools or Kinds in code. Faetouched declares its four playstyle school tags (`Summoning`, `Sorcery`, `Ritualism`, `Enchanting`) and four enemy Kinds (`construct`, `living`, `undead`, `elemental`; final immunity profiles await author definition in Segment 5).
- **Spared entities (`#cantrip:spared`):** Populated from the start with Keeper Wisps (`keeper_wisps`) and Faetouched's custom NPCs (`easy_npc`) so area spells do not scatter death wisps or kill merchants; teammates follow the server's PvP setting.
- **Third-party mod interactions:**
  - **Apothic Attributes (`2.11.0`):** Physical spells and weapons follow Apothic's configured armour formula; `cantrip:cannot_crit` disables Apothic's base 5% critical strike on spells; non-Physical spells use `neoforge:is_magic` to avoid Apothic melee/elemental procs.
  - **Better Combat (`2.4.0`):** `StaffItem` carries attack damage and takes the one-handed `wand` forward-stab preset (keeping the door open for melee-staff builds). Never put `battlestaff` in a pack staff item ID, or Better Combat assigns its two-handed preset and blocks the off hand.
  - **Curios (`9.6.1`):** Magic curios use ordinary Curios slots with no hard cap (functional cap is governed by authored curio count and available slots).
  - **EntityJS (`1.5.3`):** Summons and custom enemies are authored via EntityJS, consuming Cantrip's ownership attachment and Species data.
  - **LDLib2 (`2.2.51`):** Required by Cantrip `0.5.0+` (already required in the pack by Multiblocked2 and Photon).
- **Stint carving & broken staff:** Cantrip registers the broken staff item dropped via `stint:carve`'s `remains` on ruin; Faetouched supplies its furnace fuel value ("kindling") and its `faetouched:` crafting recipe turning one broken staff into 4 sticks.
- **Acquisition & final roster:** Players enter each magic system via an NPC questline (TBD), learn spell cuts once per player in scaling dungeons (sites are not consumed), and swap gems only at the workstation (spellbook is reading-only). All `-Dcantrip.test=true` content is structural placeholder only—Faetouched's real spells, glyphs, frames, woods, enchantments, and curios will be authored from scratch in Segment 7 and audited with `node tools/suite.js staves`.
