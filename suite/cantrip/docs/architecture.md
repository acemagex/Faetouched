---
title: "Cantrip Architecture & Invariants"
summary: "Six-part staff and curio model, engine invariants, components/attachments, sync channels, network v6 payloads, configs, and public API."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/**
---
# Cantrip Architecture, Bounds & Storage

Cantrip (`cantrip`, package `dev.acemagex.cantrip`, version `0.25.0`) is the systems suite's real-time magic mod built on **Heddle** (`>= 0.31.0`), **Helve** (`>= 0.7.0`), **LDLib2** (`>= 2.2.49`) and **Photon** (`>= 2.2.13`). A player wields a carved four-faced staff whose gems cast spells, whose permanent glyphs customize those spells, whose frame and wood shape build focus, whose enchantment triggers on breaking enemies, and whose worn curios compose bounded event chains through named effects.

## The Staff & Curio Model

Every staff has **four faces**, regardless of frame or wood. Each component has one distinct responsibility:

| Part | Role | Mutable? | Notes |
|---|---|---|---|
| **Frame** | Carved stave pattern heavily buffing a playstyle (school tags) | No (permanent) | Sets bonuses and optional bearer resistances; never changes face count. |
| **Wood** | Carved log type buffing elements, themes, or non-playstyle stats | No (permanent) | Multiple damage bonuses allowed; a log with no wood file yields a plain wood bonus of none. |
| **Gem** | **Is the spell.** A raw gem is cut into one learned spell of its gem type, at a workstation or a cutting block | Yes (swapped at a workstation or a staff stand) | Each spell belongs to at most one gem type; a cut is final. **Decided, not built:** a better gem grade improves the spell in the one way its spell file names (no key for it yet). |
| **Glyph** | Modifies the spell on its face via a freely designed `(spell, glyph)` pair file | No (carved permanently) | Occupies the 4 long sides (ends hold none). Same glyph allowed on multiple faces. Sleeps harmlessly if no pair exists for the socketed gem. |
| **Enchantment** | Grants the staff's **break effect** and nothing else | No (permanent) | Cantrip data file (not a vanilla enchantment); staff with none still breaks enemies normally. |
| **Curios** | Worn in ordinary Curios slots (via Heddle hook, no hard cap) | Yes (equipped/unequipped) | Split into **sources** (triggers creating a named effect) and **results** (actions appended to that effect). Active whenever worn, staff in hand or not. |

## Engine Invariants & Authoring Bounds

Cantrip separates hard engine invariants from authoring discipline: a flaw visible in one data file alone is the author's to tune; cross-part or multiplayer runaways are guarded in the engine.

**Always enforced in the engine:**
1. **Single rounding per hit:** Resistance and `cantrip:hit_pre` percentages multiply together and round once (`ceil` by default).
2. **Per-player hit cap:** `hits_per_target_tick` (default `8`) counts per player (and per creature); a player's minions have a separate count so co-op allies and summons never cancel a caster's spells.
3. **Crowd-control clarity:** Every control group (`cantrip:immobilize`, `cantrip:silence`) blocks overlapping holds while active and grants a clarity immunity status upon expiry.
4. **Chain depth & budgets:** `max_depth` (`4`), `root_budget` (`48`), `player_tick_budget` (`24`), `creature_tick_budget` (`8`), queue cap (`64`), non-recursive curio source chains, and no break-effect chaining.

**Opt-in per-part throttles:** `once_per_cast`, `cooldown`, `include_minions` on triggers/sources; `cooldown` on enchantments; `max_active` on summon pieces.

**Data authoring guidelines (non-blocking warnings + `node tools/suite.js staves`):**
1. Multiplying bonuses (shots x damage, summons x damage, duration x pulse) should carry a compensating cost.
2. Each named effect should have at most one damaging result; other results apply utility or debuffs.
3. A result should never satisfy the trigger condition of a source for its own named effect (especially via indirect vanilla game events).
4. Under round-up arithmetic, multi-hit spells should deal at least `3` per hit, and penalties should be flat or at least `25%` so small reductions do not vanish.
5. Prefer shared non-stacking resistance-cut statuses (refreshing across players) and `ward` pieces with `up_to` caps.

## Stored Forms, Sync & Config

Every stored form and datapack file carries `"format": 1` with JSON Schemas shipped under `META-INF/cantrip/schemas/` (see [data-formats.md](data-formats-spells.md)). Only a staff and a cut gem write back fields they don't know. A staff of a newer format is kept whole and does nothing; a creature's statuses of a newer format are kept whole and not taken up.

| Form | Storage | Persistence & Sync |
|---|---|---|
| `cantrip:caster` | Heddle `PlayerData` (kept on death) | Known spell cuts, attuned staff UUID, selected face (`0`–`3`), recovery end, `combat_until`. Synced to owning player on change. |
| `cantrip:staff` | Item stack component (immutable updates) | `id`, `frame`, `wood`, `enchantment`, `faces[4]` (`glyph`, nested `gem` stack preserving all components), `charges` (spent map + last bearer clock). Synced with item stack; selected face stays on player so switching faces never resets mining. |
| `cantrip:cut_gem` | Item stack component | `{ format: 1, spell }`, preserved alongside foreign components (e.g., Qualia grades). |
| `cantrip:statuses` | Entity attachment (`LivingEntity`) | Active status stacks (applier record + ticks left), clarity, ward count, break fill/window/lockout/triggered players. Times stored as ticks remaining so chunk unloads pause timers. Not synced directly (rendered via mirrored mob effects & `show`/break outcomes). |
| `cantrip:summon` | Entity attachment | Owner UUID only; unloaded/reloaded summons are dismissed on reload. |
| `spell_bolt`, `spell_zone`, `spell_pool`, `wind_up` | Cantrip entities | **Not saved**; vanilla entity sync only. |

- **Definition sync channels (Heddle, `< 64 KiB` guidance):** Four channels (`cantrip:parts`, `cantrip:pairs`, `cantrip:curios`, `cantrip:making`) sent on join and `/reload`.
- **Network payloads (version `6`):** Client→Server: `cantrip:cast`, `cantrip:select`, `cantrip:release`, `cantrip:station`. Server→Client: `cantrip:cast_answer`, `cantrip:charges`, `cantrip:loadout`, `cantrip:dropped` (at most 1/s), `cantrip:preview`.
- **Configs:** `config/cantrip-server.toml` (budgets, caps, `hits_per_target_tick`, `combat_linger`, `cast_buffer`, summon cap, creative casting, `rounding`, `break_*`, `physical_ceiling`, `physical_elements`, `resistance_floor`/`ceiling`) and `config/cantrip-client.toml` (HUD position & scale, `bolts_at_once`, `recipe_viewer`).

## Public API & Suite Boundaries

- **Public surface (`dev.acemagex.cantrip.api`):**
  - `RegisterCantripEvent`: lets addon mods register custom `EffectPiece` implementations (each taking a single context object, declaring `openSettings` and `openChildren`), and `SpeciesBehaviour`s: `bolt` answers a bolt about to strike, `struck` a blow, each given an `Answering` (the creature, who did it, which way it came, and the free ground about it).
  - `api.item.StaffItem`, `api.item.CutGemItem`, `api.item.SpellbookItem`, `api.block.WorkstationBlock`, `api.block.StaffStandBlock`, `api.block.CuttingBlock`, `api.block.AttuningBlock` and `api.block.ReadingBlock`: classes registered by packs under their own item/block IDs. `StaffStandBlock.takesOver` gives a workstation's name to a [stand](workshop.md#a-workstation-that-is-given-up).
  - Items registered by Cantrip: `cantrip:broken_staff` alone.
  - Heddle rule hooks registered by Cantrip: outcomes `cantrip:restore_charges` and `cantrip:give_status`, the five that [make staves and gems](data-formats-making.md), conditions `cantrip:broken`, `cantrip:staff_takes` and `cantrip:knows_spell`, quantities `cantrip:break_step` and `cantrip:resistance`, and `cantrip:staff` item describer.
- **Dependencies:** Requires **Heddle** (`>= 0.31.0`, `dev.acemagex.heddle.api` only), **Helve** (`>= 0.7.0`, `dev.acemagex.helve.api` only, required from `0.19.0`: the parts of the [workshop](workshop.md)), **LDLib2** (`>= 2.2.49`, required from `0.5.0` for workstation/codex screens; LDLib2 client classes remain strictly in client packages) and **Photon** (`>= 2.2.13`, required from `0.17.0`: it draws the spells, and Heddle plays them, so nothing here names it, by `tools/suite.js check`). A dedicated server needs Photon too: one without it turns away every client that has it. **Jade** is optional: `compat/jade/` alone names it, and asks `world.CreatureView`. **EMI** is optional: `compat/emi/client/` alone names it, and [its pages](recipe-viewer.md) are `station.Pages`. **Instinct** (`>= 0.2`) is optional too: `compat/instinct/` alone names its `api`, as the `world.Driver` that `world.DriverHook` finds by `META-INF/cantrip/common-hooks.properties` when Instinct is there. Instinct names nothing of Cantrip's.
- **Suite isolation:** Cantrip **never names** Qualia, Stint, or Curios in code. It queries worn equipment through `HeddleApi.worn()`, respects stint input claims through Heddle `InputClaims`, and delegates status/resistance/break visuals to pack-configured Heddle outcomes.
- **Future non-staff weapon room:** Hit records identify an abstract **effect source** (item + enchantment) rather than assuming a staff, weapon hits accept a multi-element list, and bearer triggers key on source IDs—keeping future smithing/engraving weapon effects additive.
