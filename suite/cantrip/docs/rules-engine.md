---
title: "Cantrip Rules Engine"
summary: "Eight elements, unified tags, 19 stats and additive pipeline, 9-step damage function, charges/recharge, events/budgets, curios, and CC clarity."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/engine/**
depends_on:
  - suite/cantrip/docs/architecture.md
---
# Cantrip Rules Engine

Cantrip's rules engine is pure, deterministic logic tested standalone via JUnit (`0.1.0`–`0.3.0`) behind an `Arena` / `Combatant` interface that the playable world layer implements.

## Elements, Game Damage Types & Tags

Cantrip ships eight elements under `data/cantrip/cantrip/element/` paired 1:1 with vanilla damage types (`data/cantrip/damage_type/`): **`fire`, `ice`, `lightning`, `arcane`, `physical`, `dark`, `holy`, `poison`**. Packs may add elements in their own namespaces. Healing is not an element and cannot be resisted.

Each element ships with `default_resistance: 0` (including **Poison**, which affects everything unless a creature's Kind opts out). Cantrip groups its damage types into mod-owned tags added into vanilla, NeoForge, and Apothic tags by reference:

| Cantrip Policy Tag | Default Members | Added Into | Effect |
|---|---|---|---|
| `cantrip:bypasses_cooldown` | All 8 | `minecraft:bypasses_cooldown` | Ignores vanilla hurt invulnerability window |
| `cantrip:no_knockback` | All 8 | `minecraft:no_knockback` | Suppresses vanilla knockback; pieces apply their own |
| `cantrip:cannot_crit` | All 8 | `apothic_attributes:cannot_critically_strike` | Prevents Apothic base 5% crit on spells |
| `cantrip:bypasses_armor` | 7 non-Physical | `minecraft:bypasses_armor` | Only Physical is reduced by armour and shields |
| `cantrip:is_magic` | 7 non-Physical | `neoforge:is_magic` | Marks non-Physical spells as magic |
| `cantrip:is_physical` | Physical | `neoforge:is_physical` | Marks Physical spells as physical |
| `cantrip:panic_causes` | All 8 | `minecraft:panic_causes` | Animals flee when struck (`0.4.0`+) |

Cantrip elements are **never** placed in vanilla elemental tags (`is_fire`, `is_freezing`, `is_lightning`, `is_projectile`, `is_explosion`, `neoforge:is_poison`) so vanilla immunities/multipliers never stack over Cantrip's resistance engine.

### Unified Tag Namespace

Cantrip tags (`data/<ns>/cantrip/tag/`) use one membership-only namespace across spells, woods, frames, triggers, and creatures. Valid tag kinds are `element`, `school` (pack-defined playstyles), `theme`, `delivery` (shipped by Cantrip: `projectile`, `line`, `area`, `zone`, `pool`, `summon`, `movement`, `self`), `creature_kind`, `creature_type`, `species`, and `other`. Each of a spell's `damage_types` must also be listed in its `tags`, or the file is refused.

## Stats & Resolution Pipeline

Cantrip registers 19 spell stats: `damage`, `range`, `radius`, `duration`, `max_charges`, `cooldown`, `recovery`, `num_targets`, `num_projectiles`, `num_summons`, `minion_health`, `minion_damage`, `minion_duration`, `pulse`, `speed`, `knockback`, `cast_time`, `heal`, `ward`.

Bonuses carry a scope (`spell`, `tag`, `global`), a `percent`, and/or a `flat` value (which may be a Heddle quantity evaluated once at loadout resolution). Every stat resolves by one non-compounding formula:

```text
value = base * (100 + sum(percent)) / 100 + sum(flat)
```

Whole-number stats round **up** (`ceil`); `radius`, `speed`, and `knockback` keep `0.01` precision. Floors: `0` by default, `1` for `range`/`duration`/`pulse`/`cast_time` when defined, and **no floor** on `knockback` (negative values pull). Bonuses targeting stats a spell lacks do nothing unless a pair grants a new base stat. Loadout results are cached per player/face and invalidated by version counter on boon changes.

**Resolution pipeline order:**
1. **Spell base** (cut gem on the face).
2. **Pair design** (`data/<ns>/cantrip/pair/` for `(spell, glyph)`): spell-scope stats, merged `settings`/`piece_settings`/`add_children`, face triggers, and `add_tags`/`add_damage_types`. **Only stage that modifies tags.**
3. **Frame & wood** (read against post-stage-2 tags).
4. **Caster statuses.**
5. **Stat resolution** (single formula above).
6. **Enchantment & worn curios** (joining matching sources and results into triggers).
7. **Cast validation** (a real player, alive, awake and no spectator; in creative no charge is needed under `creative_free`; attuned staff held, not silenced, charge available, cooldown & recovery elapsed) → spend charge, start cooldown/recovery, fire `cantrip:cast`.
8. **Delivery** (execute root `cast` piece on server).

## The Damage Function (9 Steps)

Every spell hit runs through one function carrying `(target, amount, element, castRecord, periodic, pieceKey)`. Multi-element spells deal one full hit per element in `damage_types` order (spell's own before glyph's).

1. **Spared:** Drop hits on caster (unless piece permits), invulnerable entities, creative/spectator players, or `#cantrip:spared`.
2. **Cadence & per-target cap:** One hit per piece instance per `pulse` window (each bolt of a volley and each element is its own hit). Cap at `hits_per_target_tick` (`8`) per caster per target per tick, with a player's minions counted separately from the player's spells.
3. **Redirects:** Status/boon redirects pass the hit on while tracking visited entities to prevent loops.
4. **Resistance:** Compute percentage `r` (see [enemies-and-break.md](enemies-and-break.md)). At `r == 100`, stop with `cantrip:resisted` (`resistance`). At `r > 100`, turn into a **heal** of `trunc(amount * (r - 100) / 100)` (toward zero, capped at missing health), fire `cantrip:healed` (`reason: resistance`) if `> 0`, and stop (no `hit_pre`, wards, break fill, `hit`, or anger). Under `100`, pass unrounded to step 5.
5. **`cantrip:hit_pre` & single rounding:** Run pre-hit triggers in fixed order (target statuses → target Kind/Types/Species → caster statuses → caster Kind/Types/Species → pair; curios never run on `hit_pre`). Sum percentage modifiers and round **once**: `amount = ceil(raw * (100 - r) * (100 + sum_pre) / 10000)` (or truncate under optional `rounding = TOWARD_ZERO`), floored at `0`. Cancelled or zeroed hits fire `cantrip:resisted` (`cancelled` / `hit_pre` / `resistance`) and stop.
6. **Wards, break & health floors:**
   - **(a) Wards:** If target has wards and `amount >= 1`, spend 1 ward, fire `cantrip:ward_lost`, and stop (blocks the entire spell hit; fills no break meter).
   - **(b) Break step:** Fill break meter, check threshold before damage lands, fire `cantrip:break` if full, and queue qualifying player break effects for end-of-tick (breaking hit itself stays at unbroken values; skipped if the game refuses the hit).
   - **(c) Floors:** Clamp amount against any status minimum-health floor without undoing a break.
7. **Into Minecraft (`LivingEntity.hurt`):** Apply damage source of the element's type with caster as causing entity, **no direct entity** (avoids Apothic projectile/melee modifiers), and impact/caster origin; incoming handler sets hurt window to `0`.
8. **Post-hit (`cantrip:hit`):** Read actual damage taken from NeoForge post-damage event, fire `cantrip:hit`, and apply piece knockback.
9. **Death (`cantrip:kill`):** Fire `cantrip:kill` for killer plus `assist: true` for players whose Cantrip hits/statuses touched the target within `60` ticks (triggers ignore assists unless `include_assists: true`).

## Charges, Cooldowns & Hybrid Recharge

- **Charges spent on the staff:** Stored per spell as *charges spent* (`current = max(0, max_charges - spent)`), so toggling a max-charge buff never creates free charges and swapping a gem back into a staff retains its spell's spent debt. Cooldowns and recharge timers live beside charges on the staff and rebase across players via `ChargeBook.handOver` on handoff.
- **Tempo on the player:** Global `recovery` (default `10` ticks) between paid casts and `combat_until` (`combat_linger` default `100` ticks after dealing/taking living damage or being targeted within 16 blocks).
- **Recharge profiles (`data/<ns>/cantrip/recharge/`):** Data-driven combination of `time` (`every`, `amount`, `in_combat`), `rest` (full bed sleep), `site` (an attuning stone or `#cantrip:recharge_sites`), `items` (`cantrip:restore_charges` outcome), `triggers`, and `respawn` (`keep` default, `all`, or `empty`).

## Events, Triggers, Curios & Budgets

Cantrip runs 18 events on its bus (no KubeJS mirror is built): `cast`, `hit_pre`, `hit`, `resisted`, `healed`, `kill`, `died`, `break`, `break_ended`, `warded`, `status_applied`, `status_ended`, `summon_made`, `summon_lost`, `ward_lost`, `hurt`, `moved`, `charges`.

- **Inherited marks:** Every cast record propagates `free`, `periodic`, `minion`, `from_break`, and active curio `sources` across bolts, zones, pools, statuses, summons, and queued actions. Triggers ignore `free`, `periodic`, `minion`, and `assist` events unless opted in (`include_*`).
- **Depth & budgets:** Paid casts start at depth `0`; triggered work increments depth and drops past `max_depth` (`4`). Actions enqueue for end-of-tick (`64` queue cap per player), checked against `root_budget` (`48`, held until `600` ticks after last record holder ends), `player_tick_budget` (`24`), and `creature_tick_budget` (`8`, separate root and queue). One volley has at most `bolt_cap` bolts (`64`); one cut short counts as a drop. Cooldowns and `once_per_cast` spend only when admitted. A `range`, `radius`, `speed` or `knockback` that comes from a stat stops where a piece's own setting does (`256`, a blink's `128`; `32`; `10`; `16`, and `-16` for a pull). Pulses (`status.pulse`, a zone's or a pool's `each_pulse`) reject `cast`, `zone`, `pool`, `summon`, and `blink` at load. Non-Cantrip `hurt` links into a recent attacker's chain within `hurt_link_window` (`20` ticks, stripping `periodic`/`minion`) to prevent hurt-bounce loops.
- **Curio pairing:** each worn `curio_source` joins the worn `curio_result`s of its `named_effect` into one trigger ([how worn curios meet](data-formats-staff-and-curios.md#a-curio-source-datanamespacecantripcurio_sourcepathjson)). Each result gets its own piece path, so hits of one element never collide in the cadence ledger. Dropped player actions flicker a HUD indicator (max 1/s) and log to `/cantrip budget`.

## Settled by the Author

Decisions of 2026-12-24:

- **Bolts:** one volley has at most 64 (`bolt_cap`).
- **Zones and pools** are [two things](playable-core.md#zones-and-pools): a zone may hang in the air, a pool always lies on the ground.
- **Targets of a line:** the staff's `num_targets` beats the spell's own `max_targets`.
- **A bonus whose number changes** (a Heddle quantity) is kept as it was read until the staff, the curios worn, a status or the data changes.
- **An area root or silence** that hits everyone (`who: "all"`) also holds teammates, and players where PvP is off.

## Statuses & Crowd-Control Clarity

Statuses (`data/<ns>/cantrip/status/`) tick on game time with provenance (applier's cast record), 4 stacking modes (`refresh`, `extend`, `stack` with `max_stacks`, `replace` — no transform), optional permanent duration, `boon` (each status's resistance/stat boon counts once regardless of stacks), `pulse` (`per_stack` deals one combined hit), mirrored vanilla `mob_effects`, `controls` (`silence`, `root`, `blocks`), and `show` Heddle outcomes invoked **only** at start, stack-count change, and end.

- **Clarity (`data/<ns>/cantrip/control_group/`):** Ships `cantrip:immobilize` → `cantrip:clear_of_holds` and `cantrip:silence` → `cantrip:clear_of_silence` (`100` ticks default, overridable per Species). Any status with `root` or `silence` must declare a control group.
- **No overlapping holds:** Applying a status in a group is refused if the target already holds a status or clarity for any of its groups (rest of the spell still lands). When a hold ends (expiry or removal, not death), the engine unconditionally grants its group's clarity (bypassing budgets, firing no trigger events, immune to `remove_status`). Clarity and break operate independently.
