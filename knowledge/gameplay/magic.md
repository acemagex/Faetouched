---
title: Magic (Faetouched Pack Design)
summary: Pack-level magic design over Cantrip: four schools, what may be taken from Rift Wizard 3, sandbox ethos, typed weapons, dungeons, solo towers, Segments 5-7.
kind: proposal
status: draft
updated: 2027-01-01
covers:
  - prototypes/magic/pack-slice.js
depends_on:
  - knowledge/technical/suite-bridges/suite-cantrip.md
relates_to:
  - suite/cantrip/docs/index.md
  - knowledge/gameplay/enchanting-and-mining.md
  - knowledge/gameplay/professions/craft-designs.md
---

# Magic (Faetouched Pack Design)

Faetouched's pack-level magic gameplay design built over **Cantrip** (see [suite/cantrip/docs/index.md](../../suite/cantrip/docs/index.md) for standalone mod rules/schemas and [Cantrip Pack Integration](../technical/suite-bridges/suite-cantrip.md) for live `faetouched:` wiring). Everything below captures pack-specific design intent, progression, IP boundaries, and unbuilt Segments 5–7 scope that stays out of pack-agnostic `suite/cantrip/`.

## Alignment With Built Cantrip (Staff Redesign, 2026-12-15/16)

The original 2026-12-08 brief ([archived suite-magic.md](../archive/proposals/suite-magic.md)) envisioned separate inscription, capstone enchantments, variable 2–4 sockets, and Qualia-backed statuses. The 2026-12-15/16 redesign (`B-203`, shipped in `Cantrip 0.5.0`) replaced that model cleanly:

- **Fixed four-face staff:** Every staff has **4 faces** combining a **Frame** (playstyle stat profile), **Wood** (element bonuses), a re-socketable **Cut Gem** (which **is** the spell itself), a permanent carved **Glyph** modifying that face via explicit `(spell, glyph)` pair effects, an **Enchantment** (solely the **break effect**), and **Curios** linking `curio_source` + `curio_result` through shared `named_effect` triggers.
- **Native elements & statuses:** Cantrip ships all **8 elements** (`Fire`, `Ice`, `Lightning`, `Arcane`, `Physical`, `Dark`, `Holy`, `Poison`) with 1:1 damage types, `cantrip:statuses` (with CC Clarity), Kind/Type/Species, 5-step resistances (`99%` Physical ceiling), and Break Meters natively in Java — using optional pack Heddle outcomes (`show`, `resistance_display`, `break_display`) for Qualia. **In this pack every status and every resistance shows as a quale while it is active** (the author, 2026-12-10); the placeholders do it for three statuses so far.
- **Casting priority & storage:** Spells live in Heddle arbiter band **`10–19` (below Stint's `20–29`)** with Stint holding `InputClaims` priority (`20 > 10`) so aiming at a stint never miscasts. Gem stacks live inside `cantrip:staff` (in its own components, not named to Heddle's stack parts). Active staff swaps and spell changes happen **strictly at the workstation**, today an LDLib2 screen, with the spellbook for reading (known spells stored on player `PlayerData`). The author chose a workshop worked by hand to replace that screen; its split into four blocks is a [draft design](diegetic-ui/staff-station.md).

## Pack Schools, Combat Ethos & What Comes From Rift Wizard 3

- **Four playstyle schools (author call, 2026-12-11):**
  - **Summoning:** summon damage, health, duration, range, quantity, charges.
  - **Sorcery:** projectile damage, range, radius, target count, charges.
  - **Ritualism:** channel/windup time, damage, radius, charges.
  - **Enchanting:** duration, radius, damage, charges.
- **Hybrid charge model (author call, 2026-12-12):** Per-spell charges plus optional cooldowns — workhorse spells recharge out of combat while heavy spells refill on rest, at a workstation or a block of `#cantrip:recharge_sites` (the pack names none yet; shrines are meant), or via items/triggers.
- **Unforgiving sandbox combat ethos (author call, 2026-12-10/11):**
  - **Zero-charge hard lockout:** An empty spell simply cannot cast until recharged (no weak fallback attack).
  - **Tangible, problematic spells:** Spells are not softened to spare the caster's base or pets: one that is cast beside your machines or pets can harm them, and that is on the player. No built-in effect breaks blocks so far. Only `#cantrip:spared` protects Easy NPCs ([Cantrip Pack Integration](../technical/suite-bridges/suite-cantrip.md)).
  - **Full scope (`A + B + C`):** Combat spells, exploration/builder utility spells, and block-moving/breaking world spells are all in scope.
  - **Hurt invulnerability:** Every spell hit ignores the short pause that the game gives a creature after a hit, so many small hits all count.
- **What a pool reaches (the author, 2026-12-25):** "Only on the ground", but "a pool reaches as high as a jump, so hopping doesn't help". Flyers above that stay unhurt. A [zone](../../suite/cantrip/docs/playable-core.md#zones-and-pools) reaches those in the air too. A pool stays where it lies when the ground under it is dug away.
- **The broken staff (the author, 2026-12-25):** it comes with the [staff workshop](diegetic-ui/staff-station.md), not now. Until then the plain placeholder item stays as built.
- **Photon is the effects backbone (the author, 2026-12-25):** "More on photon. Photon should be our effects backbone. The effects editor it has should be what we are making modifications to for our own effects editor, adding functionality for our use-cases." So Heddle's own effects get no new kinds of layers. What is built with them stays and works until a plan for the move is agreed.
- **Rift Wizard 3: its mechanics may be read and mirrored, its content never copied.** "We're basically mirroring the functions defined inside Rift Wizard here" (the author, 2026-12-11): reading the installed game's own scripts to learn how a mechanic works is allowed. No code, names, text, art or lists of its content go into the mod, the pack's data or this repository.
  1. All pack schools, spells, gems, glyphs, curios, and enemies draw exclusively from Faetouched's own themes (Seelie/Unseelie fae, cold iron, gases, seasons, folklore).
  2. The game is named only in the pack's planning pages, never in `suite/cantrip/` or pack data.
  3. Final Segment 7 content is checked against the author's design for anything copied.

## Survival Progression, Dungeons & Solo Versatility Towers

- **NPC unlock questlines (author call, 2026-12-11):** Appropriate pack NPCs grant the questlines that introduce each school/system of magic.
- **Gem & stave crafting loops.** [One staff with one spell](../technical/suite-bridges/cantrip-log-to-cast.md) can be made in survival today, from a tree to a cast, with placeholders for the tool, stations, recipes, glyph and cut. The design:
  - Find and mine raw gems from Lode/Stint **gem veins** (with Qualia clarity/cut grades).
  - Cut gems at the workstation, never by a crafting recipe: a recipe cannot know which cuts a player has learned (the author, 2026-12-16). A cutting stint may come later.
  - Carve staff frames from felled/stripped logs (`stint:carve` chipping around a highlighted staff silhouette; broken staves drop as kindling) and trace permanent face glyphs (`stint:trace` at Stint's [tracing table](../../suite/stint/docs/tracing-table.md)).
- **Once-per-player counter-build dungeons (author call, 2026-12-11):** Spells are revealed **once per player** inside authored dungeons of scaling difficulty whose layouts and enemy Kind/Type/Species rosters counter specific playstyles — rewarding players for rebuilding a staff at the workstation to solve each dungeon.
- **Late-game solo versatility towers (author call, 2026-12-14, `ideas.md`):** Alongside counter-build dungeons, late-game **solo-only towers** test how versatile a single build is against varied counters across floors (open: server solo enforcement, floor structure, and rewards).
- **Non-staff typed weapons (author call, 2026-12-14):** Future smithing, enchanting, and engraving systems ([Craft Designs](professions/craft-designs.md)) will let non-staff weapons deal typed elemental damage and trigger Cantrip combat effects against enemy resistances and Break Meters.

## Unbuilt Pack Content Roadmap (Segments 5–7)

Built Cantrip covers Segments 1–4 (rules engine, playable casting core, LDLib2 workstation & codex, 2-staff preview, worn curios, `pack-slice.js` placeholder pens). Remaining pack work:

- **Segment 5 (Enemies & feel):** Real pack Kinds (`construct`, `living`, `undead`, `elemental`), whose immunities the author still has to set; per-spell Photon/vanilla VFX & audio (named in a spell's or an element's [`look`](../../suite/cantrip/docs/looks-and-sounds.md)).
- **Segment 6 (Survival loops):** Lode/Stint gem veins; dungeon spell-reveal stints; the glyph describer at the tracing station, and real shapes, stations and recipes in place of [the placeholders](../technical/suite-bridges/cantrip-log-to-cast.md); glyph & break-enchantment acquisition (**glyphs are never found in the world**, the author, 2026-12-15; how a player gets one is theirs to design, so ask first); EMI pages.
- **Segment 7 (Final pack roster & balance):** Replace `prototypes/magic/pack-slice.js` placeholders with the real pack roster (initial target ~16 spells, 10 gems, 12 curios, 4 enemy Kinds, scaling up as tested), audited with `node tools/suite.js staves`.

### Author-Owned Art & Audio Checklist (Pending Final Roster)

Staff models (by wood & carved faces), raw & cut gem textures, workstation block/screen & spellbook textures, HUD/codex spell & glyph icons, projectile visuals, Photon effects & particle textures per element/spell, cast/travel/hit/break audio cues, curio textures, EntityJS/GeckoLib summon & enemy models, and veiled spell site structures.

## Open Pack Questions

1. Final immunity profiles for the four pack enemy Kinds (`construct`, `living`, `undead`, `elemental`) and `bypasses_enchantments` policy.
2. `Artifacts` and `Modest Magic` are switched off; whether `Artifacts` comes back as distinct loot rewards beside Cantrip's curios is open ([Enchanting & Mining](enchanting-and-mining.md)).
3. Solo-tower rules: how "solo only" is enforced on multiplayer servers, floor cadence, and tower rewards.
4. Two placeholders in how spells lie and look. They stay as built until the author decides:
   - **How far down a pool looks for ground:** at most 4 blocks. With none so near the spell is refused and costs nothing ([Zones and pools](../../suite/cantrip/docs/playable-core.md#zones-and-pools)).
   - **The motes of a spell being wound up:** in the colours of the wood and the gem, but dim at night (`"glow": false` in `heddle_effects/cantrip_ember.json`). The other way glows at night and is pale by day. The author judges it in the game.

## Sources

- Extracted from archived [suite-magic.md](../archive/proposals/suite-magic.md) (B-134, 2026-12-08..16), [systems-suite.md](../archive/proposals/systems-suite.md#L256), `knowledge/ideas.md` (lines 64, 70), and synced with [suite/cantrip/docs/index.md](../../suite/cantrip/docs/index.md).
