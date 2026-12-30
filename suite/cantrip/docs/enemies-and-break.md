---
title: "Cantrip Enemies, Break Meter & Reactions"
summary: "Kind/Type/Species taxonomy, 5-step resistance order with 99% Physical ceiling, break meters, enchantment break effects, and weapon hits."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/engine/**
depends_on:
  - suite/cantrip/docs/rules-engine.md
---
# Enemies, Break Meter & State Alchemy

Cantrip's enemy model (`0.3.0`) assigns every non-player, non-player-summon living entity a structured resistance and reaction profile plus a universal **break meter**. Players and player summons have no Kind, Types, Species, or break meter; enemy-owned summons count as enemies.

## Taxonomy: Kind, Type & Species

| File (`data/<ns>/cantrip/`) | Tag Kind | Cardinality | Responsibilities |
|---|---|---|---|
| `kind/<path>.json` | `creature_kind` | **At most 1** per enemy (`priority` tiebreak, then lowest ID) | Hard `immunities` (override total resistance) and Kind-wide `triggers`. Pack-defined (Cantrip ships none). |
| `type/<path>.json` | `creature_type` | **0 or more** per enemy | Additive `resistances` (numbers or Heddle quantities), starting `statuses` on join, and Type `triggers`. |
| `species/<path>.json` | `species` | **At most 1** per entity type (explicit entity IDs only, no tags) | Overrides Kind/Type `entities` lookup by declaring required `kind` and `types`, plus extra `resistances`, per-species `break` (`share`, `window`, `lockout`), `clarity` overrides, starting `statuses`, `triggers`, and [`behaviours`](data-formats-enemies.md) (turning bolts aside, blinking away). |

Legacy `0.1.0` folders (`creature_kind/`, `creature/`) are ignored with a one-time load warning.

## Resistance Resolution Order

Computed on every hit in five strict steps:

1. **Additive sum:** Element `default_resistance` + all Types' values + Species' value + each active status (counted **once** per status regardless of stacks) + player's attuned staff frame/wood resistances.
2. **Kind immunity override:** If the creature's Kind names the element in `immunities`, that value replaces the entire sum (including weakness statuses). **Breaking is the sole way to bypass a Kind immunity.**
3. **Creature Physical ceiling (`99%`):** For enemies only, elements in `physical_elements` (`["cantrip:physical"]`) cap at `physical_ceiling` (`99`). Under default `UP` rounding, any weapon hit (`<= 100`) still lands and fills `1`, guaranteeing every mob can be broken even with zero charges and a plain weapon. *(Note: under optional `TOWARD_ZERO` rounding, servers must lower `physical_ceiling` to preserve this guarantee.)*
4. **Broken modifier:** While broken, resistances **`> 0` halve toward zero** (`99 -> 49`, `100 -> 50`, `150 -> 75`, `200 -> 100`) and weaknesses **`< 0` double** (`-50 -> -100`, `-100 -> -200`) with no default floor.
5. **Clamp:** Optional `resistance_floor` / `resistance_ceiling` (open by default for enemies). **Players and player summons** cap at `player_resistance_ceiling` (`100`) on the **total only** (so `125` from gear minus `25` from a debuff remains `100`; players never heal from elements).

At load time, the engine works out and logs the one deepest weakness any creature can reach across all distinct statuses, so packs catch runaway vulnerability stacks before play.

## The Break Meter & Broken Window

- **Meter size:** `ceil(maxHealth * share / 100)` (at least `1`), read dynamically against current max health. Pack default `break_share = 25`, overridable per Species.
- **Filling:** Any spell hit or player weapon hit reaching step 6b with `amount >= 1` fills the meter by its amount (weapon hits after armour round up to fill while keeping fractional health loss). Hits on an unbroken weakness (`resistance < 0` after steps 1–3) fill `ceil(amount * (100 + break_weakness_fill) / 100)` (default `+100%`, double fill).
- **What never fills:** Heals (`resistance > 100`), zeroed/cancelled/resisted hits, ward-blocked hits, hits refused by the target itself (e.g., invulnerable shields or mod cancels), hits while already broken or in lockout, and non-player/non-spell damage.
- **No default decay:** `break_decay = 0` (meter persists until broken or dead; configurable).
- **Judgment before damage (one-shot safe):** Step 6b judges whether the hit fills the meter **before** applying damage (once the game accepts the hit). If full, the creature breaks immediately, `cantrip:break` fires, and qualifying break effects queue—even if the hit kills the creature. **The breaking hit itself lands at unbroken values**; halved resistances and doubled weaknesses start on the very next hit (including the queued break effect's own hits).
- **Window & lockout:** Broken state lasts `break_window` (`100` ticks / `5s`, Species-overridable), firing `cantrip:break_ended` (`window` or `death`, after `cantrip:died`). After a window ends, `break_lockout` (`100` ticks / `5s`, Species-overridable) prevents refilling, holding sustained co-op boss uptime under ~50%. Afterwards, the meter refills to the **same size** (no escalating threshold).

## Staff Break Effects (`enchantment/`)

An enchantment file (`data/<ns>/cantrip/enchantment/`) carries a list of effect pieces (`break_effect`) and an optional per-player `cooldown` (ticks, default `0`).

- **Once per player per break:** Fires on each player's first qualifying hit against the broken creature. In co-op, every player fires their own staff's break effect independently.
- **Qualifying hits:** Any hit (`>= 1`) from a spell currently socketed on the player's attuned staff—including paid casts, free casts, the pulses of zones, pools and statuses, and minion attacks. Excludes curio hits, non-staff hits, weapon hits (until weapons carry enchantments), and anything marked `from_break`.
- **Execution order:** Admitted at step 6b (after `cantrip:break` triggers), adding the player to the break's triggered set and queueing the pieces for end-of-tick at the broken creature's position (at **broken** resistance values). Refusal due to cooldown, depth, or budget leaves the player eligible to trigger on their next qualifying hit.
- **Small creatures:** they break on the first hit, and an area spell fires the effect once for each creature it breaks: give an effect that wards, heals or summons a `cooldown`. If the breaking hit killed the creature, pieces aimed at it do nothing: write a burst on death as a trigger on `died` with `match: { broken: true }`.
- **No break chaining:** Everything caused by a break effect inherits `from_break` and can never fire another break effect (though its hits may still fill and break nearby enemies for the player's next qualifying hit).

## Player Weapon Hits & Hurt Cooldown Policy

- **Spell hurt cooldown:** All Cantrip elements bypass vanilla `invulnerableTime`, and Cantrip's incoming handler sets a spell hit's invulnerability window to `0` (so melee swings or other mods' hits immediately after a spell land in full, and spells follow Cantrip's cadence instead of vanilla ticks). Vanilla/other damage retains standard 20-tick invulnerability against non-spell hits.
- **Player weapon hits:** Damage whose causing entity is a player, whose direct entity is that player or an owned projectile (sword swing, staff stab, arrow, trident), and whose damage type is neither a Cantrip element nor in `#cantrip:not_weapon_hits` (pack tag for thorns, potions, or indirect extras) is intercepted (a machine's stand-in player, such as a deployer's, deals none) at NeoForge's pre-damage event (after cooldown, shield, and armour):
  1. Resolves its element list (`[cantrip:physical]` today; open for future typed weapons).
  2. Applies Cantrip resistance (rounded up once; heals if `> 100`).
  3. Runs step 6b break fill and may break the creature (`cantrip:break` with `weapon: true`).
  4. Never spends wards (spell hits only), never runs `hit_pre`/cadence/`hit`, and never fires a staff's break effect (leaving an open `effect_source` slot for future enchanted weapons).
- **All other damage** (mob attacks, falls, fire, gases, tamed wolves) is untouched by Cantrip resistances and the break meter.

## Relations, Creature Bearers & State Alchemy

Wherever triggers or pieces test `relation` or `who`, `self`, `ally`, and `enemy` are strictly disjoint (**`ally` never includes `self`**):

| Bearer | `self` | `ally` | `enemy` |
|---|---|---|---|
| Player | The player | Summons, tamed pets, and other players with theirs | All other living entities |
| Player's summon | The summon | Owner + owner's allies | Owner's enemies |
| Creature | The creature | Other creatures (`same_species` narrows further) | Players, their summons, and tamed pets |

Auto-targeting effects (`cantrip:chain`, `nearest_enemy`) select `enemy` only, skip `#cantrip:spared`, and ignore creatures **at peace** (not hunting the player, their summons or their pets, nor struck by the player in the last 3 seconds; one that hunts only another player counts as at peace).

- **Creature bearers:** Kind, Type, and Species triggers execute on an isolated `creature_tick_budget` (`8`) and separate root (carrying incoming depth `+1` so chains still terminate at `max_depth`), never draining a player's budgets or queue. `as: near` queries active chunk sections within the maximum loaded trigger range per event.
- **State Alchemy via triggers:** Cantrip adds no universal enemy state layer. Elemental reactions (such as quenching a protective coat status with Ice into a timed weakness status, then restoring the coat on `status_ended`, or undead Kinds gaining a debuff on Holy hits) are authored directly as Kind/Type/Species `triggers` using `target_status`, `cantrip:remove_status`, `cantrip:status`, and starting `statuses` (applied once on first spawn). The restoring trigger needs `include_free`, `include_periodic` and `include_minions`, or the coat never comes back; the quenching one wants a `cooldown` and leaves free hits out.
- **Qualia display decoupling:** `resistance_display` (a creature's own resistance, without statuses; run at join, on a player's loadout change and after a reload; [not rewritten on break](data-formats-enemies.md)) and `break_display` (`steps: 4`, firing `on_fill` with `cantrip:break_step`, `on_break`, and `on_end`) invoke pack-configured Heddle outcomes (at most `steps + 2` writes per break cycle) without Cantrip referencing Qualia.
