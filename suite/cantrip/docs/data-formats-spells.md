---
title: "Cantrip Data Formats: Elements, Gems, Spells & Glyphs"
summary: "Schema-validated JSON formats for Cantrip elements, tags, gem types, spells, effect piece calls, and glyphs."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/cantrip/schemas/element.schema.json
  - suite/cantrip/schemas/tag.schema.json
  - suite/cantrip/schemas/gem.schema.json
  - suite/cantrip/schemas/spell.schema.json
  - suite/cantrip/schemas/glyph.schema.json
depends_on:
  - suite/cantrip/docs/architecture.md
---
# Cantrip's data files

For pack makers. Every Cantrip file lives under `data/<namespace>/cantrip/<kind>/<path>.json`, carries `"format": 1`, and has a JSON Schema in `suite/cantrip/schemas/`, which also travels in the jar at `META-INF/cantrip/schemas/` (`suite/README.md`, rule 7). A file that fails to read is refused whole, with one line in the log naming it and why (for text that is not JSON, the line and column); every file that names a refused file is refused in turn and says so, round after round, until nothing more changes. See [architecture.md](architecture.md) and [rules-engine.md](rules-engine.md) for engine invariants.

**Spelling.** `color`, `behavior` and `behaviors` are read as `colour`, `behaviour` and `behaviours` (since 0.5.1); a file that gives both spellings of one key is refused.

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
- `look`: how its spells look and sound ([looks-and-sounds.md](looks-and-sounds.md)).
- `default_resistance`: the whole percentage every resistance to it starts from, before a creature's Types, Species and statuses add to it. 100 is immunity, a negative number a weakness (−100 doubles a hit); past 100 a hit heals the creature by the same formula. **A hit is rounded once,** up, after its resistance and every percentage on it (3 at 50% lands 2); a heal rounds toward zero (3 at 150% heals 1); the server setting `rounding` can make hits round toward zero too. There is no clamp by default: the server settings `resistance_floor` and `resistance_ceiling` can set one. A player, and a player's summon, are held at `player_resistance_ceiling` (100).

An element needs a tag of kind `element` under the same ID (see the next section), or it is refused.

## A tag: `data/<namespace>/cantrip/tag/<path>.json`

A name a spell can carry. Cantrip ships the eight element tags and eight delivery tags (`projectile`, `line`, `area`, `zone`, `pool`, `summon`, `movement`, `self`).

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
  "tags": ["cantrip_test:ritualism", "cantrip:pool", "cantrip:poison"],
  "damage_types": ["cantrip:poison"],
  "level": 2,
  "stats": { "damage": 3, "range": 16, "radius": 2.5, "duration": 160, "pulse": 20, "max_charges": 4, "cooldown": 60, "recovery": 10 },
  "recharge": "cantrip_test:heavy",
  "cast": { "piece": "cantrip:pool", "each_pulse": [ { "piece": "cantrip:damage" } ] }
}
```

- `gem`: the gem type this spell is a cut of. Left out, no gem can be cut into it: it exists only for a trigger's free cast.
- `tags`: tag IDs, each a tag file (required; the list may be empty).
- `damage_types`: element IDs the spell deals. Each must also be in `tags`. A `cantrip:damage` piece with no `element` hits once for each of them, in this order.
- `level`: a whole number, 0 to 100; 1 if left out.
- `stats`: the spell's base stats, a stat to a number. The stats are `damage`, `range`, `radius`, `duration`, `max_charges`, `cooldown`, `recovery`, `num_targets`, `num_projectiles`, `num_summons`, `minion_health`, `minion_damage`, `minion_duration`, `pulse`, `speed`, `knockback`, `cast_time`, `heal` and `ward`. Any other name refuses the file. A stat the spell does not list does not exist on it: a bonus to it does nothing, and a source that asks for it (`has_stat`) does not answer. So write an area's `radius` here, not in its piece, if a wood or a curio should find it. A volley has at most `bolt_cap` bolts, a setting of `cantrip-server.toml` (`64`), whatever `num_projectiles` comes to, and `range`, `radius`, `speed` and `knockback` reach no further than a piece may write them (256, or 128 for a blink; 32; 10; 16, or -16 for a pull). Every stat is rounded up to a whole number once the staff's bonuses are summed, but `radius`, `speed` and `knockback`, kept to 0.01.
- `recharge`: the recharge profile file that says how its charges come back (required).
- `cast`: the root of the spell's tree (required). See "A piece call" below.
- `look`: how it looks and sounds, else as its element does ([looks-and-sounds.md](looks-and-sounds.md)).
- `channel`: how a spell with the stat `cast_time` is held (0.5.0). `"windup"`, the default: the button or key is held for `cast_time` ticks and the spell is then cast; let go before, nothing happens and nothing is spent. `"stream"`: it is cast at once and again every `pulse` ticks for as long as it is held, `cast_time` at most (60 by 10 is six times), for one charge; it needs the stat `pulse`, and its tree may hold nothing a pulse may not ("Pulses" below). Its first pulse is an ordinary hit, the later ones count as a zone's do for `include_periodic`. Without `cast_time` the key is refused. A pair that gives a spell a `cast_time` makes it a wind-up.

## A piece call

A spell is a tree of pieces: a delivery (a bolt, a line, a burst, a zone, a pool, a summon, a blink) at the root and the effects it runs on what it reaches. One call is an object with `"piece"` (the piece's ID), the piece's settings as further keys, and the child lists the piece runs, each a list of piece calls.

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
| `cantrip:zone`, which lies where it is laid, in the air or not; `cantrip:pool`, always [on the ground](playable-core.md#zones-and-pools) | `range`, `radius`*, `duration`*, `pulse`*, `who` | `each_pulse`+, `on_end` |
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

**A free cast** (`cantrip:cast`) comes `from` the `target` this piece acts on, from the `point` where it happened (a burst's middle) or from the `caster`. Its `aim` is `nearest_enemy` (left out: that), `away` (the farthest) or `random`, each within `range` blocks (1 to 128; left out: 12) of where it comes from, with a clear way there, and never the one this piece acts on, whom its bolt or line goes through (a burst reaches it like anyone); or `at_target`: just that one, however far, but never the caster. Left out, `from` is `target`, and `caster` for a cast `at_target`.

**Pulses.** A pulse spends none of the engine's budgets, so the pieces `cantrip:cast`, `zone`, `pool`, `summon` and `blink` are refused inside a status's `pulse.do`, an `each_pulse`, the whole `cast` of a spell whose `channel` is `"stream"`, and the results of a named effect that pulses, at any depth below them.

## A glyph: `data/<namespace>/cantrip/glyph/<path>.json`

The symbol carved in a face, for good. It holds no bonus: what it does is always a pair's.

<!-- schema: cantrip_glyph -->
```json
{ "format": 1, "paths": "cantrip_test:glyph_1" }
```

- `paths`: the path set traced, which Stint's tracing defines; not checked at load.
