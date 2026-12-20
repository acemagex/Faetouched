# Cantrip's data files

For pack makers, at Cantrip 0.5.0. Every Cantrip file lives under `data/<namespace>/cantrip/<kind>/<path>.json`, carries `"format": 1`, and has a JSON Schema in `suite/cantrip/schemas/`, which also travels in the jar at `META-INF/cantrip/schemas/` (`suite/README.md`, rule 7). A file that fails to read is refused whole, with one line in the log naming it and why; every file that names a refused file is refused in turn and says so, round after round, until nothing more changes. Why each thing is as it is stands in [Cantrip's contract](../../../knowledge/apis/suite-cantrip.md), section 2.

**A staff's parts and their files.** The frame (`frame/`) buffs a playstyle and the wood (`wood/`) elements and the like. Each of the four faces holds a gem, which is a spell (`gem/` for the gem type, `spell/` for its cuts), and a glyph (`glyph/`), which changes that spell (`pair/`). The enchantment (`enchantment/`) is the break effect. Curios worn are sources (`curio_source/`) and results (`curio_result/`) that meet through a named effect (`named_effect/`).

**An enemy's parts and theirs.** Every creature but a player and a player's summon has one Kind (`kind/`: what it is immune to), any number of Types (`type/`: resistances that add), and at most one Species (`species/`: the whole answer for its entity types, with what is its own). Damage fills its break meter; broken, its resistances are halved and its weaknesses doubled for a time, and the enchantment of whoever strikes it fires. How a meter shows is the break display (`break_display/`).

**How a load goes.** Cantrip first lists every file's ID by kind, then reads each body with every ID known, then removes whatever names something that was refused. Two files for one thing are refused, naming both, and the one with the lower ID stays: two designs for one spell and glyph, two Species for one entity type, two break displays, two gem types sharing a raw or a cut item, two woods of one log. The log line for each is `refused <kind> <id>: <why>`, and the load ends with `Cantrip: loaded <counts>; <n> file(s) refused`.

**What is reported and let stand.** Some things are the writer's to judge, so the loader warns and reads the file all the same:

- a second result of one named effect that deals damage;
- a result that applies the status, ward or heal a source of the same effect waits for;
- a named effect with no source, or with no result;
- a source with neither `once_per_cast` nor a `cooldown`;
- a wood with a bonus on a tag of kind `school`;
- a permanent hold that a spell, a pair, an enchantment, a curio or a creature's reaction applies;
- a Species that names behaviours, since nothing acts on them yet;
- a status that mirrors Slowness at amplifier 6 or more (which stops a creature) and names no control group;
- a file left in a folder an earlier version read (`gem_effect/`, `trinket/`, `inscription/`, `creature_kind/`, `creature/`): one line for the folder, and nothing in it is read.

Each load also says the deepest weakness the files can reach, unbroken and broken, since neither a weakness nor its doubling has a floor: the element's default, a creature's Types and Species, and every status in the data that lowers it. A quantity counts as 0 there, and a creature that two lists reach through two different names is not added up.

**IDs.** An ID carries its namespace (`cantrip:fire`, never `fire`). Two places take a bare name: a piece's own name in a piece call (`"piece": "bolt"` means `cantrip:bolt`) and a stat's name (`damage` means `cantrip:damage`). Item, block, entity type and mob effect IDs are checked against the game; a tag of the game's, written with a leading `#`, is not. Every other ID must name a file Cantrip read, except a frame's `pattern` and a glyph's `paths`, which are Stint's.

**Numbers.** Where a bonus, or a Type's or a Species' resistance, takes a number, it may instead take a Heddle quantity (an object with a `type`), read each time it is used. Stats are rounded to 0.01 when read.

**Trying your parts out.** `node tools/suite.js staves --data <folder>` draws random staves from a data folder's frames, woods, cuts, glyphs, enchantments and curios, fights each for ten seconds, and lists those past your limits on damage, charges, time held and effects made by one cast, worst first (a cast that kills its caster's own minions, which is allowed play, has a limit of its own), with their parts named. It sees runaway numbers, never whether a staff is dull.

## An element: `data/<namespace>/cantrip/element/<path>.json`

A kind of damage. Cantrip ships eight under `cantrip:` (Fire, Ice, Lightning, Arcane, Physical, Dark, Holy, Poison), each with a game damage type of the same name; a pack may add more in its own namespace, and may override one of Cantrip's with a file of the same ID in a pack loaded later.

<!-- schema: cantrip_element -->
```json
{ "format": 1, "damage_type": "cantrip:fire", "colour": "#E8743A", "default_resistance": 0 }
```

- `damage_type`: the game damage type a hit of this element is dealt as, so armour, other mods and death messages see an ordinary typed hit.
- `colour`: `#RRGGBB`, for tints and the HUD. Cantrip's eight carry placeholder colours.
- `default_resistance`: the whole percentage every resistance to it starts from, before a creature's Types, Species and statuses add to it. 100 is immunity, a negative number a weakness (−100 doubles a hit); past 100 a hit heals the creature by the same formula. **A hit is rounded once,** up, after its resistance and every percentage on it (3 at 50% lands 2); a heal rounds toward zero (3 at 150% heals 1); the server setting `rounding` can make hits round toward zero too. There is no clamp by default: the server settings `resistance_floor` and `resistance_ceiling` can set one. A player, and a player's summon, are held at `player_resistance_ceiling` (100).

An element needs a tag of kind `element` under the same ID (see the next section), or it is refused.

## A tag: `data/<namespace>/cantrip/tag/<path>.json`

A name a spell can carry. Cantrip ships the eight element tags and seven delivery tags (`projectile`, `line`, `area`, `zone`, `summon`, `movement`, `self`).

<!-- schema: cantrip_tag -->
```json
{ "format": 1, "kind": "school" }
```

- `kind`: what the tag is for, one of `element`, `school`, `theme`, `delivery`, `creature_kind`, `creature_type`, `species`, `other`. A frame's bonuses may sit on `school` tags only. Every element needs a tag of kind `element` and every Kind, Type and Species one of kind `creature_kind`, `creature_type` or `species`, each under its own ID.

## A gem type: `data/<namespace>/cantrip/gem/<path>.json`

A raw gem is cut into one spell its type allows. The cuts of a type are the spells that name it, so a pack adds a cut without editing the gem.

<!-- schema: cantrip_gem -->
```json
{ "format": 1, "raw": ["minecraft:diamond"], "cut": "minecraft:echo_shard", "colour": "#6FC3E8" }
```

- `raw`: the items that are this gem uncut: item IDs, or one item tag (`["#c:gems/diamond"]`).
- `cut`: the one item a cut gem of this type is; which spell it holds is on the stack.
- `colour`: `#RRGGBB`.

## A spell: `data/<namespace>/cantrip/spell/<path>.json`

<!-- schema: cantrip_spell -->
```json
{
  "format": 1,
  "gem": "cantrip_test:j4",
  "tags": ["cantrip_test:ritualism", "cantrip:zone", "cantrip:poison"],
  "damage_types": ["cantrip:poison"],
  "level": 2,
  "stats": { "damage": 3, "range": 16, "radius": 2.5, "duration": 160, "pulse": 20, "max_charges": 4, "cooldown": 60, "recovery": 10 },
  "recharge": "cantrip_test:heavy",
  "cast": { "piece": "cantrip:zone", "each_pulse": [ { "piece": "cantrip:damage" } ] }
}
```

- `gem`: the gem type this spell is a cut of. Left out, no gem can be cut into it: it exists only for a trigger's free cast.
- `tags`: tag IDs, each a tag file (required; the list may be empty).
- `damage_types`: element IDs the spell deals. Each must also be in `tags`. A `cantrip:damage` piece with no `element` hits once for each of them, in this order.
- `level`: a whole number, 0 to 100; 1 if left out.
- `stats`: the spell's base stats, a stat to a number. The stats are `damage`, `range`, `radius`, `duration`, `max_charges`, `cooldown`, `recovery`, `num_targets`, `num_projectiles`, `num_summons`, `minion_health`, `minion_damage`, `minion_duration`, `pulse`, `speed`, `knockback`, `cast_time`, `heal` and `ward`. Any other name refuses the file. A stat the spell does not list does not exist on it: a bonus to it does nothing, and a source that asks for it (`has_stat`) does not answer. So write an area's `radius` here, not in its piece, if a wood or a curio should find it. Every stat is rounded up to a whole number once the staff's bonuses are summed, but `radius`, `speed` and `knockback`, kept to 0.01.
- `recharge`: the recharge profile file that says how its charges come back (required).
- `cast`: the root of the spell's tree (required). See "A piece call" below.
- `channel`: how a spell with the stat `cast_time` is held (0.5.0). `"windup"`, the default: the button or key is held for `cast_time` ticks and the spell is then cast; let go before, nothing happens and nothing is spent. `"stream"`: it is cast at once and again every `pulse` ticks for as long as it is held, `cast_time` at most (60 by 10 is six times), for one charge; it needs the stat `pulse`, and its tree may hold nothing a pulse may not ("Pulses" below). Its first pulse is an ordinary hit, the later ones count as a zone's pulses do for `include_periodic`. Without `cast_time` the key is refused. A pair that gives a spell a `cast_time` makes it a wind-up.

## A piece call

A spell is a tree of pieces: a delivery (a bolt, a line, a burst, a zone, a summon, a blink) at the root and the effects it runs on what it reaches. One call is an object with `"piece"` (the piece's ID), the piece's settings as further keys, and the child lists the piece runs, each a list of piece calls.

<!-- schema: cantrip_spell -->
```json
{
  "format": 1,
  "gem": "cantrip_test:j3",
  "tags": ["cantrip_test:sorcery", "cantrip:area", "cantrip:ice"],
  "damage_types": ["cantrip:ice"],
  "stats": { "damage": 7, "range": 20, "radius": 3, "max_charges": 5, "cooldown": 40 },
  "recharge": "cantrip_test:workhorse",
  "cast": { "piece": "cantrip:burst", "on_hit": [ { "piece": "cantrip:damage" }, { "piece": "cantrip:status", "status": "cantrip_test:chill" } ] }
}
```

A piece reads its settings once, at load, and refuses the file with its own message and the call's place in the tree if a setting is wrong or unknown. A call's place is its path: the spell's root is `cast`, its second `on_hit` child is `cast/on_hit/1`, a trigger's first action is `trigger/0/do/0`, a status's first pulse piece is `pulse/do/0`, and a curio result's first is `<its file's ID>#do/0`. A setting written in a call is used as written; where a piece leaves one out, it reads the spell's stat of the same meaning.

Cantrip's built-in pieces, with the settings they read and the child lists they run (a setting marked * and a list marked + are open: a pair, and for a named effect's delivery a curio source, may change the one and a pair or a curio's results add to the other):

| Piece | Settings | Lists |
|---|---|---|
| `cantrip:bolt` | `speed`*, `range`, `gravity`*, `pierce`*, `spread`* | `on_hit`+ |
| `cantrip:line` | `range`, `width`*, `max_targets`, `who` | `on_hit`+ |
| `cantrip:burst` | `range`, `radius`, `needs_surface`, `who` | `on_hit`+ |
| `cantrip:zone` | `range`, `radius`*, `duration`*, `pulse`*, `who` | `each_pulse`+, `on_end` |
| `cantrip:chain` | `targets`* (default 3), `range`* (blocks a jump, default 5) | `on_hit`+ |
| `cantrip:summon` | `entity` (required), `element`, `max_active` | none |
| `cantrip:blink` | `range` | none |
| `cantrip:self` | none | `do`+ |
| `cantrip:damage` | `element`, `amount`, `hits_caster`, `to` (`target`, or `source`: in a trigger's action, whoever caused the event, a retaliation), `knockback` (how hard a hit that lands pushes; below 0 it pulls; left out, the spell's `knockback` stat, and nothing for a pulse or a triggered hit), `from` (`impact`, or `caster`: where the push comes from). A blow in several elements pushes once, with its first | none |
| `cantrip:status` | `status` (required), `extra_duration`* | none |
| `cantrip:remove_status` | `status` (required): ends it, as removed; never one that blocks a control group | none |
| `cantrip:ward` | `amount`, `up_to` (gives only as many as bring the bearer to this number) | none |
| `cantrip:heal` | `amount` | none |
| `cantrip:cast` | `spell` (required), `aim`, `range`, `from` | none |
| `cantrip:restore_charges` | `spell` or `tag`, `amount` | none |
| `cantrip:outcome` | `outcome` (required), `subject` | none |
| `cantrip:modify_hit` | `percent`, `cancel` | none |

**Whom an area reaches: `who`.** `"all"` (the default, and what harm uses: whatever is in the way), `"allies"`, `"enemies"`, or a list of `"self"`, `"ally"` and `"enemy"`. To a player, allies are their own summons and tamed animals and every other player with theirs. **Allies never mean the caster:** a piece for both says `["self", "ally"]`.

**A chain** starts at the event's target and each time takes the nearest enemy within its jump that it has not reached. Like any aim that picks for itself, it passes over allies, what is spared, and a creature at peace: one that hunts neither the player nor theirs and that the player has not struck, by spell or weapon, in the last three seconds. It needs a target to start from, so it is for named effects and triggers, not a spell's own cast.

**One at a time: `max_active`.** At most this many of a summon's creature stand for one player, whichever spell made them. One more takes the oldest's place, which is lost as `dismissed`.

**Pulses.** A pulse spends none of the engine's budgets, so the pieces `cantrip:cast`, `cantrip:zone`, `cantrip:summon` and `cantrip:blink` are refused inside a status's `pulse.do`, a zone's `each_pulse`, the whole `cast` of a spell whose `channel` is `"stream"`, and the results of a named effect that pulses, at any depth below them.

## A glyph: `data/<namespace>/cantrip/glyph/<path>.json`

The symbol carved in a face, for good. It holds no bonus: what it does is always a pair's.

<!-- schema: cantrip_glyph -->
```json
{ "format": 1, "paths": "cantrip_test:glyph_1" }
```

- `paths`: the path set traced, which Stint's tracing defines; not checked at load.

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
- `bonuses`: each `global`, or on a tag. One on a `school` is reported, not refused.
- `resistances`: as a frame's.

## An enchantment: `data/<namespace>/cantrip/enchantment/<path>.json`

A staff's break effect, and nothing else. It fires once for each player on each break: on the hit that breaks a creature, or that player's first hit on it while it is broken, if the hit is of a spell on their staff (a zone's pulses and a minion's attacks count; a curio's do not). It runs after that hit, at the broken values, and nothing it causes fires another.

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
- `rest`, `site`: what resting and a site give back: `"all"`, `"none"` or a whole number (default `"none"`). A site is the workstation, or any block in the game's block tag `cantrip:recharge_sites` (`data/cantrip/tags/block/recharge_sites.json`, empty until a pack fills it), used with one's own staff in either hand (0.5.0).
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
- `once_per_cast`: it acts once for each paid cast, whatever the cast leaves behind: its bolts, its zone's pulses and its free casts together count as one (default false).
- `cooldown`: ticks before it acts again for the bearer (default 0). A cooldown and a once-a-cast are spent only when the action is let through: one dropped for a budget costs nothing.
- `any_spell`: for a pair's trigger, whether it also sees events of other spells (default false).
- `do`: the pieces to run (required, at least one). A `hit_pre` trigger may hold only `cantrip:modify_hit`, which changes or cancels the hit. A hit cancelled, or taken to 0, fires `resisted` with the reason `cancelled` or `hit_pre`. What a creature does at its own death (`died`, as `target`) still runs, but a dead creature casts no spell.

## A Kind: `data/<namespace>/cantrip/kind/<path>.json`

What a creature is immune to. A creature has one Kind, or none if no file names it. Needs a tag of kind `creature_kind` under the same ID.

<!-- schema: cantrip_kind -->
```json
{ "format": 1, "entities": ["minecraft:silverfish", "#minecraft:skeletons"], "priority": 0, "immunities": { "cantrip:poison": 100 }, "triggers": [] }
```

- `entities`: entity type IDs, checked against the game, or entity type tags with a leading `#`, not checked. They count for a creature no Species names.
- `priority`: which Kind an entity type has when two files name it: the higher, then the lower ID (default 0).
- `immunities`: an element ID to a whole percentage that **stands in place of the creature's whole resistance** to it, its Types' and its statuses' included. 100 is immunity, past 100 heals, less than 100 fixes it there. Only a break gets past one: 100 counts as 50 while the creature is broken.
- `triggers`: what every creature of the Kind does in answer to an event. There is no spell behind them, so a damage piece names its `element` and `amount`, and a heal its `amount`. A creature's reactions have a budget of their own (`creature_tick_budget`) and never spend a player's.

**A creature's Physical is held at 99** (the settings `physical_ceiling` and `physical_elements`), so a weapon always gets through.

## A Type: `data/<namespace>/cantrip/type/<path>.json`

Weaknesses, resistances and reactions. A creature may have any number, and their resistances add. Needs a tag of kind `creature_type` under the same ID.

<!-- schema: cantrip_type -->
```json
{ "format": 1, "entities": ["minecraft:ravager"], "resistances": { "cantrip:lightning": -50 }, "statuses": [], "triggers": [] }
```

- `entities`: as a Kind's.
- `resistances`: an element ID to a whole percentage, -1000 to 1000, or to a Heddle quantity read for the creature.
- `statuses`: statuses a creature is given when it first joins the world, each for as long as its own file says.
- `triggers`: as a Kind's.

## A Species: `data/<namespace>/cantrip/species/<path>.json`

The whole answer for its entity types: a Kind's or a Type's own `entities` are not asked about them. Needs a tag of kind `species` under the same ID.

<!-- schema: cantrip_species -->
```json
{
  "format": 1,
  "entities": ["minecraft:iron_golem"],
  "kind": "cantrip_test:k2", "types": ["cantrip_test:y1"],
  "resistances": { "cantrip:holy": 10 },
  "break": { "share": 10, "window": 100, "lockout": 100 },
  "clarity": { "cantrip:immobilize": 200 }
}
```

- `entities`: entity type IDs, checked (required, at least one), never a tag. One Species for each entity type.
- `kind`: its Kind (required). `types`: its Types.
- `resistances`: its own, added to its Types'.
- `break`: its meter's `share` of its maximum health in percent, the `window` it stays broken and the `lockout` after it in ticks, each in place of the server's setting (`break_share` 25, `break_window` 100, `break_lockout` 100).
- `clarity`: a control group to the ticks it stays clear of that group after a hold, in place of the clarity's own.
- `statuses`, `triggers`: as a Type's. A permanent status with `blocks` makes it immune to a group of holds.
- `behaviours`: how it acts, each `{ "behaviour": id, ...its settings }`. Read and kept; nothing acts on them yet.

## A break display: `data/<namespace>/cantrip/break_display/<path>.json`

How a break meter shows on its creature. One for the pack; the slice has none.

<!-- schema: cantrip_break_display -->
```json
{ "format": 1, "steps": 4, "on_fill": [], "on_break": [], "on_end": [] }
```

- `steps`: how many equal steps it shows in (default 4).
- `on_fill`: a Heddle outcome run on the creature when its fill crosses a step, with the number `cantrip:break_step`, never at each hit.
- `on_break`, `on_end`: outcomes run when it is broken and when that ends.

## A resistance display: `data/<namespace>/cantrip/resistance_display/<path>.json`

How a creature's resistance to an element is shown to the player. The slice has none; the first playable staff uses them.

<!-- schema: cantrip_resistance_display -->
```json
{ "format": 1, "element": "cantrip:fire", "show": [] }
```

- `element`: the element file.
- `show`: a Heddle outcome run to show the resistance (here an empty sequence; a pack writes its own).
