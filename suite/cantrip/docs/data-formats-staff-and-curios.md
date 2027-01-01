---
title: "Cantrip Data Formats: Staff Parts, Curios & Statuses"
summary: "Schema-validated JSON formats for Cantrip glyph pairs, frames, woods, enchantments, named effects, curios, statuses, control groups, recharge, and boons."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/cantrip/schemas/pair.schema.json
  - suite/cantrip/schemas/frame.schema.json
  - suite/cantrip/schemas/wood.schema.json
  - suite/cantrip/schemas/enchantment.schema.json
  - suite/cantrip/schemas/curio_*.schema.json
  - suite/cantrip/schemas/status.schema.json
depends_on:
  - suite/cantrip/docs/rules-engine.md
---
# Cantrip Data Formats: Staff Parts, Curios & Statuses

## A pair: `data/<namespace>/cantrip/pair/<path>.json`

What one glyph does to one spell. One file for each spell and glyph; a pair with no file does nothing, and the glyph sleeps while that gem is on its face.

<!-- schema: cantrip_pair -->
```json
{
  "format": 1,
  "spell": "cantrip_test:s1",
  "glyph": "cantrip_test:l5",
  "add_children": { "on_hit": [ { "piece": "cantrip:status", "status": "cantrip_test:burning" } ] }
}
```

<!-- schema: cantrip_pair -->
```json
{
  "format": 1,
  "spell": "cantrip_test:s2",
  "glyph": "cantrip_test:l3",
  "triggers": [ { "on": "kill", "as": "caster", "include_free": false, "do": [ { "piece": "cantrip:cast", "spell": "cantrip_test:s2", "from": "target", "aim": "nearest_enemy", "range": 12 } ] } ]
}
```

- `spell`, `glyph`: the spell file and the glyph file (required).
- `stats`: a stat to `{ "percent": n, "flat": n }`, either optional, each a number or a quantity. They apply in this spell's scope only. A flat on a stat the spell lacks becomes its base.
- `settings`: settings for the spell's root piece. Every key must be one the piece opens, and the merged settings must still read.
- `piece_settings`: a piece's path (`cast/on_hit/1`) to settings for that piece, under the same rule.
- `add_children`: `"<path>|<list>"`, or just `"<list>"` for the root piece, to a list of piece calls appended to that child list. The piece must open the list.
- `add_tags`, `add_damage_types`: tag IDs and element IDs the spell gains, before the frame and the wood are read. After adding, the spell's damage types must still all be among its tags, so a pair that adds a type adds its tag too.
- `triggers`: triggers bound to the spell while it sits on this glyph's face (see "A boon and its triggers").

## A frame: `data/<namespace>/cantrip/frame/<path>.json`

What a stave pattern gives: a playstyle's buffs. Every staff has four faces, whatever its frame (0.1.0's `sockets` is refused and says so).

<!-- schema: cantrip_frame -->
```json
{ "format": 1, "pattern": "cantrip_test:stave_1", "bonuses": [ { "scope": "tag", "tag": "cantrip_test:sorcery", "stat": "cantrip:damage", "percent": 50 } ], "resistances": { "cantrip:arcane": 10 } }
```

- `pattern`: the pattern's ID, which Stint's carving defines; not checked at load.
- `bonuses`: each `global`, or on a tag of kind `school`. A bonus on one spell, or on any other kind of tag, refuses the file.
- `resistances`: an element ID to a whole percentage, -1000 to 1000, for whoever bears the staff.

## A wood: `data/<namespace>/cantrip/wood/<path>.json`

What the log a staff is carved from gives.

<!-- schema: cantrip_wood -->
```json
{ "format": 1, "logs": ["minecraft:oak_log", "minecraft:stripped_oak_log"], "bonuses": [ { "scope": "tag", "tag": "cantrip:fire", "stat": "damage", "percent": 25 }, { "scope": "tag", "tag": "cantrip:ice", "stat": "radius", "flat": 1 } ] }
```

- `logs`: block IDs, or one block tag (`["#minecraft:oak_logs"]`). One wood for a log. A log in no wood file makes a staff with no wood bonus.
- `colour`: `#RRGGBB` (0.14.0). What a layer of an [effect](looks-and-sounds.md) takes where it asks for the wood's; without it, the gem's.
- `bonuses`: each `global`, or on a tag. One on a `school` is reported, not refused.
- `resistances`: as a frame's.

## An enchantment: `data/<namespace>/cantrip/enchantment/<path>.json`

A staff's break effect, and nothing else. It fires once for each player on each break: on the hit that breaks a creature, or that player's first hit on it while it is broken, if the hit is of a spell on their staff (a zone's or a pool's pulses and a minion's attacks count; a curio's do not). It runs after that hit, at the broken values, and nothing it causes fires another.

<!-- schema: cantrip_enchantment -->
```json
{ "format": 1, "cooldown": 100, "break_effect": [ { "piece": "cantrip:self", "do": [ { "piece": "cantrip:ward", "amount": 1, "up_to": 2 } ] } ] }
```

- `cooldown`: ticks of the player's own clock before it fires again for them (default 0). One refused by its cooldown or a budget may still fire on their next hit while the creature is broken.
- `break_effect`: the pieces to run, at least one. There is no spell behind them, so a damage piece names its `element` and `amount`, and a heal its `amount`.

## A named effect: `data/<namespace>/cantrip/named_effect/<path>.json`

What a curio effect is on its own, with nothing to do yet.

<!-- schema: cantrip_named_effect -->
```json
{ "format": 1, "deliver": { "piece": "cantrip:chain", "targets": 3, "range": 5 }, "results": "on_hit" }
```

<!-- schema: cantrip_named_effect -->
```json
{ "format": 1, "deliver": { "piece": "cantrip:zone", "radius": 2, "duration": 80, "pulse": 20 }, "results": "each_pulse" }
```

- `deliver`: one delivery piece. Its numbers are written here: a curio has no spell to read them from.
- `results`: the delivery's open child list that worn results go into.

## A curio source: `data/<namespace>/cantrip/curio_source/<path>.json`

A worn item that makes a named effect when its condition holds.

<!-- schema: cantrip_curio_source -->
```json
{
  "format": 1,
  "items": ["minecraft:iron_nugget"],
  "effect": "cantrip_test:chain",
  "on": "cantrip:hit", "as": "caster", "match": { "target_status": "cantrip_test:chill" },
  "include_free": true, "once_per_cast": true, "cooldown": 20,
  "settings": { "targets": 2 }
}
```

- `items`: item IDs, or one item tag.
- `effect`: the named effect it makes.
- Everything a trigger has but its `do` and `any_spell` (see "A boon and its triggers"). It cannot be `on` `hit_pre`.
- `settings`: what this source changes in the effect's delivery, for itself alone, on keys the piece opens. A source with an easy condition makes a smaller effect; nothing scales its results.

**How worn curios meet.** Each worn source becomes one trigger that makes its effect carrying every worn result of it, in the order of the results' IDs. A source with no result of its effect worn does nothing, and neither does a result with no source. Two sources of one effect make two. The same file worn twice counts once.

**One curio setting off another.** What a curio makes is free, so a source hears another's chain only if it says `"include_free": true`. Then it may be set off by it, and the one that began it never fires again in the same chain, whatever the chain reaches.

## A curio result: `data/<namespace>/cantrip/curio_result/<path>.json`

A worn item that adds to every one of a named effect.

<!-- schema: cantrip_curio_result -->
```json
{ "format": 1, "items": ["minecraft:flint"], "effect": "cantrip_test:chain", "do": [ { "piece": "cantrip:damage", "element": "cantrip:lightning", "amount": 3 } ] }
```

- `items`, `effect`: as a source's.
- `do`: the pieces run on each creature the effect reaches, at least one. A damage piece names its `element` and `amount`, and a heal its `amount`.

## A status: `data/<namespace>/cantrip/status/<path>.json`

An effect with a duration that sits on a creature.

<!-- schema: cantrip_status -->
```json
{
  "format": 1,
  "stacking": "stack",
  "max_stacks": 5,
  "duration": 60,
  "pulse": { "every": 20, "per_stack": true, "do": [ { "piece": "cantrip:damage", "element": "cantrip:fire", "amount": 1 } ] }
}
```

<!-- schema: cantrip_status -->
```json
{ "format": 1, "stacking": "refresh", "duration": 40, "controls": ["root"], "groups": ["cantrip:immobilize"] }
```

- `stacking`: what a second application does: `refresh`, `extend`, `stack` or `replace` (default `refresh`).
- `max_stacks`: a whole number, 1 or more (default 1).
- `duration`: ticks, 1 or more, or `"permanent"` (required).
- `boon`: what the bearer gets while the status lasts, counted once however many stacks.
- `pulse`: `every` ticks (required), `per_stack` (every amount a pulse piece reads is multiplied by the stack count, so N stacks make one hit of N; default false), and `do`, the pieces to run on the bearer (required, at least one).
- `mob_effects`: game mob effects mirrored while the status lasts, each `{ "effect": id, "amplifier": 0 to 255 }`; the effect ID is checked.
- `controls`: what the bearer cannot do, a list of `"silence"` (no casting), `"root"` (no moving), `{ "floor": N }` (health stays at N or more) and `{ "blocks": <control group> }` (no status of that group takes). A status's own `controls` and its boon's are read together and kept in one place; a floor written in both is refused.
- `groups`: the control groups this status holds its bearer by. One with `root` or `silence` must name at least one.
- `show`: Heddle outcomes `on_start`, `on_change` (the stack count changed) and `on_end`, each optional.

## A control group and its clarity: `data/<namespace>/cantrip/control_group/<path>.json`

A kind of crowd control. Cantrip ships two: `cantrip:immobilize` and `cantrip:silence`.

<!-- schema: cantrip_control_group -->
```json
{ "format": 1, "clarity": "cantrip:clear_of_holds" }
```

- `clarity`: the status a target is given when a status of this group ends, by its time or taken off (a death gives none). It must hold `{ "blocks": <this group> }` among its controls, name no group itself, and end.

**While a target is held by a group, or clear of it, nothing else of that group takes,** whoever casts it. The rest of the spell still lands, so keep a hold in a status of its own, with no resistance change in it. Cantrip's two clarities last 100 ticks; a pack changes one by overriding its status file (`cantrip:clear_of_holds`, `cantrip:clear_of_silence`), for instance to add a `show`. Clarity fires no event a trigger could answer, and cannot be cleansed.

## A recharge profile: `data/<namespace>/cantrip/recharge/<path>.json`

Which ways a spell's charges come back. Each spell names one.

<!-- schema: cantrip_recharge -->
```json
{ "format": 1, "time": { "every": 40, "amount": 1, "in_combat": false }, "rest": "all", "site": "all", "items": true, "triggers": false, "respawn": "keep" }
```

- `time`: `every` ticks (1 or more) gives back `amount` charges (default 1), counting during combat only if `in_combat` is true (default false). Left out, charges do not come back with time.
- `rest`, `site`: what resting and a site give back: `"all"`, `"none"` or a whole number (default `"none"`). A site is an [attuning stone](workshop.md), or any block in the game's block tag `cantrip:recharge_sites` (`data/cantrip/tags/block/recharge_sites.json`, empty until a pack fills it), used with one's own staff in either hand (0.5.0).
- `items`, `triggers`: whether items and trigger pieces (`cantrip:restore_charges`) restore charges (default false). What a trigger restores belongs to that trigger's chain: the `charges` event carries its record.
- `respawn`: after a death, charges are `keep` (kept), `all` (all back) or `empty` (none); default `keep`.

## A boon and its triggers

A boon is the one kind of object that holds what a status gives its bearer. A pair has `triggers` of its own, and a curio source is a trigger.

- `bonuses`: a list of `{ "scope", "stat", "percent", "flat" }`. `scope` is `spell` (naming `spell`), `tag` (naming `tag`) or `global` (naming neither). `percent` and `flat` are numbers or quantities. A stat's value is the base times (100 plus the percents) over 100, plus the flats.
- `resistances`: an element ID to a whole percentage, -1000 to 1000, added to the bearer's resistance. A status counts once, whatever its stacks. Only the total (base, the staff's frame and wood, statuses) is clamped; for a player, at 100.
- `triggers`: see below.
- `redirect`: `{ "status": id }`; a hit on the bearer passes to the one who applied that status.
- `controls`: as a status's.

A trigger subscribes the bearer to events:

- `on`: the event, in lower case, bare or with the `cantrip:` prefix the contract names it by (`hit` and `cantrip:hit` are the same): `cast`, `hit_pre`, `hit`, `resisted`, `healed` (what a resistance past 100, a heal piece or the game restored; nothing at full health), `kill` (by a Cantrip hit), `died` (any death, after `kill`), `break`, `break_ended`, `warded`, `status_applied`, `status_ended`, `summon_made`, `summon_lost`, `ward_lost`, `hurt`, `moved`, `charges`.
- `as`: which party of the event the bearer must be: `caster` (default), `target`, `owner` or `near` (within `range` of the event, default 8).
- `match`: optional filters, checked before `when`: `spell`, `tag`, `element`, `status` (IDs); `target_status` (a status the target holds, whoever put it there: one ID, or a list of which any will do); `has_stat` (a stat the event's spell has); `reason` (why a summon was lost: `killed`, `expired`, `dismissed`; why a status ended: `ran_out`, `removed`, `death`, `replaced`; what healed: `resistance`, `piece`, `game`; why a break ended: `window`, `death`; and those of `resisted` and `charges`); `fresh`, `by_bearer`, `source_living` (true or false); `relation` (`self`, `ally` or `enemy`: what the event's other party is to the bearer); `broken` (whether the target is broken); `same_species`.
- **A kill is a kill.** A trigger on `kill`, `died` or `summon_lost` answers every one, your own minions' included; one that means a sort says so with `relation`. The other party is, for the event's caster, what it was done to; for its target, who did it; for one `near`, whom it happened to; for the `owner` of a lost summon, who killed it (an own spell is `self`). An ally is never the bearer itself.
- `when`: a Heddle condition.
- `include_free`, `include_periodic`, `include_minions`, `include_assists`: whether events no player's cast made, events from pulses, a minion's attacks (and kills), and assists also answer (each default false). Each mark is inherited by everything its event causes.
- `once_per_cast`: it acts once for each paid cast, whatever the cast leaves behind: its bolts, its zone's or pool's pulses and its free casts together count as one (default false).
- `cooldown`: ticks before it acts again for the bearer (default 0). A cooldown and a once-a-cast are spent only when the action is let through: one dropped for a budget costs nothing.
- `any_spell`: for a pair's trigger, whether it also sees events of other spells (default false).
- `do`: the pieces to run (required, at least one). A `hit_pre` trigger may hold only `cantrip:modify_hit`, which changes or cancels the hit. A hit cancelled, or taken to 0, fires `resisted` with the reason `cancelled` or `hit_pre`. What a creature does at its own death (`died`, as `target`) still runs, but a dead creature casts no spell.
