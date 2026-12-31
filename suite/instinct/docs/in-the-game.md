---
title: "Instinct: The Mind in the Game"
summary: "Where a creature's files go in a data pack, what a tree takes over, how facts, tasks and aspects are done, saving, faults, the commands and the cost."
kind: reference
status: active
updated: 2026-12-27
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/**
depends_on:
  - suite/instinct/docs/engine.md
  - suite/instinct/docs/data-formats.md
---

# The Mind in the Game

## Files

A data pack holds trees at `data/<namespace>/instinct/**.tree.json`, each with its body and declarations beside it, as the command line reads them. `creature` names the entity type the tree drives; a type has one tree. They load with the data and again on `/reload`.

- A file with a fault is refused whole, with every fault in the log. The tree it gave before goes on.
- What the shelf names and the game cannot do yet is a fault too, so a tree never runs without a part of itself. **Done so far:** the facts in the table below; the tasks `go_to`, `wander`, `stroll`, `face`, `play`, `hit`, `cross`, `hold_turn`, `summon`, `reach_for`, `throw`, `float_ahead`; the aspects `pace`, `box`, `ways` (`walk`, `leap` and `climb`), `labels`, `hunts`, `untouchable`, `heals`, `glow`, `own_goals`, `grip`. [The rest](not-built.md).
- A `*.group.json` there says who hunts together. It is refused as a tree is, and also when a kind of its members is in another group already.
- A warning refuses nothing and is logged with its file. One is a rule whose name no mod has: Heddle takes it, and answers no.
- Living creatures take up changed files where they are, as [the engine's page](engine.md) says of a reload. Creatures whose files are unchanged notice nothing. A tree that is gone gives its creatures back to the game, and what they remember is kept in case it returns.

## What a tree takes over

- One goal, first in rank and never interrupted, holds every flag of the creature's goals, so none of its own runs beside the mind, but while a state says `own_goals`: then they run as if no tree drove it, which is how a script moves it for a while. As that state ends they are stopped. **A goal that takes no flag still runs**: the game asks nothing of it. The log names those once for each type.
- **A creature that thinks with the game's Brain** (villagers, piglins, axolotls, wardens and others) is left alone, and so is the ender dragon. The log says so once.
- No mob may ride a creature with a mind, and it boards no boat: the game would stop its goals. Who rode it before it had one (the game's jockeys) is set down a tick later. Players may ride it.

## Facts

Read when a door asks, and at most every so many ticks; between readings the last one stands.

| Fact | Every | Note |
|---|---|---|
| `player_near` | 4 | the nearest whom it may sense; it keeps the one it has while they are within `keeps_within`. Nobody in creative, watching or invulnerable, and nobody [tiny](../../heddle/docs/body-size.md#between-the-tiny-and-the-large) unless the creature's type is in `heddle:notices_tiny`. Walls do not hide |
| `light` | 10 | |
| `home` | 20 | where it first joined this world: another one has a home of its own, and [one that was carried](area.md#one-that-was-carried) |
| `depth`, `rule` | 2 | a `rule` is read by Heddle as the file loads, so one written wrongly refuses the file |
| `distance`, `closing`, `rise`, `facing_off`, `told`, `caller`, `airborne`, `fell`, `own_speed`, `health_share`, `since_hurt`, `since_struck`, `since_hunted`, `going` | 1 | |

`area_empty` 1, from a look for players every 10. `clear_ahead` 2. `ahead` 1: `open` on a straight way, `steep` within so many blocks of a steep stretch of one, `round` where the game's way-finding leads, or before the edge of what it means to cross. `crossing`, `stage`, `landed` 1. `my_turn`, `my_part`, `my_place`, `leader`, `group_size`, `helpers`, `leader_lost`, `since_call`, `dismissed` 1. `way_off` 10: the same place until it is nearly there, no way leads there, or a player has come nearer to it. `in_hand`, `hurt_by` 1. `spot`, `find` 20: [a page of their own](places-near-by.md). `wall_near` 20: the foot of the nearest wall so high that it can walk up to in a straight line, of the six nearest.

**[The area a creature keeps to](area.md)** has its own page: its shape, where its surface comes from, what its edge and floor do, and where one that comes back `fresh` stands.

## Tasks and aspects

- **`go_to` is another for a creature whose body file has a `way`:** [that page](way-finding-walk.md) says how it goes, and [this one](way-finding-air.md) how one flies (since 0.33.0), whose `wander` and `stroll` are others too. For every other one, `go_to` goes in one straight line where the creature's whole body can: no step higher than it takes, no gap, no water, nothing its kind is harmed by. Else it uses the game's way-finding, which slows it at every corner, and looks at no more places than 16 times its follow range, so a wall of some 40 blocks stops it. It looks again every 10 ticks, sooner where its straight way is about to end short of a goal that moves on, and every 20 where no way leads all the way. There it goes to the nearest place it can get to, and then says `no_way`. `going` is `arrived` within the distance asked and less than 2 blocks above or below, or at the nearest point below or above. Once there, it stays so until they are a block further off.
- `face` turns the whole body, slower the wider it is: 4 degrees a tick at two blocks wide. While it runs nothing else turns it.
- `pace` is in blocks a tick over plain ground. Soul sand, potions and the like still slow or speed it; what quickens the game's children does not.
- `play` tells everyone who sees the creature the clip's name and when it began (the synced attachment `instinct:look`); what draws the creature plays it. It moves nothing, unless its body file says how far it `carries`: then the creature goes that many blocks a tick straight ahead, the way it faced as the clip began. Before a wall, an edge or what harms it, it stands while the clip runs out. Its `call` is one of its group's calls, heard as the clip begins.
- `hit` strikes one creature once, between two marks of the clip its state plays. It reaches whoever comes within `within` blocks, from its middle to theirs, anywhere on its way since the last tick, at the height of its box and with no block between; with `wide` nobody behind its body. The damage is the game's for a mob's attack, so difficulty, armour and shields count. A blow that is blocked is spent. What it hurts is pushed `knockback` the way the creature faces, on top of the push the game gives with every blow; a written 0 takes that one away too, so that a second blow can land. And `then` runs with them as the rule's entity. An outcome whose name no mod has does nothing.
- `box` is laid after the creature's own tick on both sides, and is never grown into a block. Way-finding goes by the size the creature was registered with. Under a roof that the low box fits, it does not suffocate.
- `untouchable` stops every damage but what the game lets through to the invulnerable (the void, `/kill`).

## Crossings

A pack's script or another mod says how a type leaps or climbs, by `InstinctApi.crosses(type, look, move)`; without that a creature only walks.

- **When it looks** (one with a `way` [otherwise](way-finding-moves.md)): a state allows `leap` or `climb`, a straight line is cut, and walking leads nowhere or half as far again. It keeps to the line up to the edge and calls `look` 5 ticks after the last one ended. `ahead` stays `open` while there is room to keep its stride. After six looks in vain at the edge, or where its last steps ended just short of it, or offers that no door takes, it gives up: it takes the way round if one leads there, however long, or says `no_way`. Right under whom it goes to, it is not `arrived` until it has given up. It tries again after 100 ticks, if walking leads nowhere and it or its goal has moved 3 blocks.
- **An offer holds for one tick.** `look` gives a plan of its own by `ask.offer(way, plan, x, y, z)`, refused where it would land outside the area. A door that asks `crossing == 'leap'`, or `'climb'`, takes it into a state that commits and does `cross`.
- **A long look is spread over ticks:** all creatures' looks together have 5 ms of a tick (a placeholder), in equal shares. `look` makes one small step after another, and once `ask.late()` is true calls `ask.later(stand)` and keeps what it has: it is asked again in the next tick on the ground, up to 100 of them, and `ask.goesOn()` is true. Meanwhile the creature stands, or runs on along the same line, so a look can be made for the place it runs to: `ask.stepX()` and `ask.stepZ()` say how far it comes in a tick. When its goal moves 3 blocks aside of that line it turns to it, and the next look is a new one, as when its goal comes over.
- **For a crossing that begins from standing,** `look` calls `ask.halt()` while the creature is too fast: it stands where it is, and the next look finds it slower. It is held once, and again each time it has come 1.5 blocks nearer the edge, so never for good.
- **`move` is called each tick from that one on** with the plan and its age. It moves the creature, tells the `stage`, and ends with `done("hands")`, `done("feet")` or `fail(why)`. However it ends, death and reload too, one more call has `over()` true.
- **Its box is laid by `move` as well:** the state's is not, until it is over.
- A script that throws fails the crossing and is logged once for its type.

## Hunting together

Creatures with [a group file](data-formats.md#a-group) hunt together, and one can call others in: [groups in the game](groups.md).

## Holding and throwing

- **`reach_for`** ends well if its creature is alive and within reach at the clip's mark, else it fails. The aspect **`grip`** then holds them, for as long as states with it follow each other; `from` and `until` name marks of the clip.
- **They sit on a seat nobody sees, and the seat rides the creature.** Were they its first rider themselves, the game or another mod could let them steer it. Where the hand is, the creature's own `positionRider` says; without one they sit where any rider would.
- **They cannot climb down:** the holder takes back their sneaking before the game asks for it, and the game's line about the key for that doesn't show. They can strike whoever holds them, wherever they look: Instinct's one client class sends that blow, since the game lets nobody hit what they ride, and while the button stays down after it, another as soon as their weapon is ready. A weapon that Better Combat handles swings by that mod's own rules, at what is before them, which the holder is. `hurt_by` counts them all.
- **Their look is turned to the holder's eyes** for as long as it holds them, always and with no setting, eased over about 7 ticks; their mouse turns nothing meanwhile. It is their look itself, not the picture alone, so what they shoot or cast goes where they see it go, and everyone sees them face it. When they are let go or thrown, their own look is given back as softly, and what they turn by then adds to it; one who dies, or is taken to another world or more than 16 blocks off, has the look they arrive with. Whoever leaves the game in its hand is saved with their own look. All of it is `InstinctClient` and the sums in `way.View`.
- **A hold ends** with its states, or when they die, leave the game, change worlds or can no longer be hurt; the state then goes its `otherwise`. They are set down where they are, or at its feet where there is no room. A seat that was saved with its creature is taken away as it loads.
- **`throw`** lets go at the clip's mark, towards a wall or straight ahead. Whoever a wall then stops takes `wall_damage`, once and past any armour, if they still flew half a block a tick into it, along x or along z: what goes along a wall does not count, so a graze is no blow. The ground does them only the harm of a fall. If the thrower is gone meanwhile, the wall does nothing.

## For scripts and other mods

`dev.acemagex.instinct.api.InstinctApi`: `drives`, `state` and `leader` (whom it follows in its group, by UUID) of a creature, `tell`, `told` and `call` as the commands do, and on both sides `clip` (`<number> <world time> <name>`, empty for none) and `boxed`. `keepsAway` says where [wards](places.md#wards) are.

- **`drives` and `tell` stay as they are:** Cantrip builds on both. A change to either is a break for it, and is made in both mods together.
- **A told word is a level, not an event.** It is kept with the creature until whoever told it takes it back; no tree and nothing in Instinct clears it. A word on for less than 20 ticks can be missed by a creature that thinks every tenth.
- **`tell` does nothing, and says nothing, while no tree drives the creature.** So a word cannot be taken back after a reload took its tree away: it stays saved with the creature, and is there again with the tree. A creature that joins the world has its mind from the end of the join event on (`EntityJoinLevelEvent`, at `LOWEST`), so a listener that runs earlier in that event is too soon. Take a word back once `drives` is true.

## How often it thinks

Each tick. With no player within 64 blocks, every tenth, unless it is in a state that commits, does a task that ends, or is being logged. Its tasks still run each tick, and every time still holds.

## Saving

The attachment `instinct:mind` holds the mind as the engine saves it, its world and home, what it was told and who called it. One that `comes_back: fresh` also keeps where it last stood well, and one with an area that place and the heights of its land. The first is healed and [put back](area.md#where-it-stands-when-it-comes-back) as its land loads. In another world it forgets every place.

## When something goes wrong

A fault of the host's (a task that throws) is logged with the last changes, and the creature begins again. At the third within a minute, or where it cannot begin again, it stands still until its files or its land load again. Nothing else in the game is stopped by it.

## Commands

For operators (level 2):

| Command | What |
|---|---|
| `/instinct info <creature>` | its state and since when, what holds, what it does, its last changes in words |
| `/instinct log <creature>` | begins its log in `logs/instinct/`, with its files beside, or ends it. Its mind is put away and begun again for it, as over an unloading; `node tools/instinct.js replay` and `ask` read it |
| `/instinct show` | [the debug view](debug-view.md): its thoughts, senses, pack and route, drawn while it goes on |
| `/instinct tell <creature> <word> [true\|false]` | tells it a word, for a `told` fact, or takes it back |
| `/instinct call <creature> [true\|false]` | whoever gives the command is its `caller`, or nobody is |
| `/instinct groups <true\|false>` | whether creatures hunt together, until the server stops |
| `/instinct rise <creature>` | it comes up out of the ground where it stands ([calling others in](groups.md#calling-others-in)) |
| `/instinct guard …` | makes one a guardian, and frees its land ([the land of a guardian](guardians.md)) |
| `/instinct cost` | what all minds took of the server's time in the last ten seconds, how many look for a way, and how much land is kept for it |

## Cost

Meant to stay under 0.03 ms of a tick for a common creature and 0.3 ms for a boss. On a bare server, 40 husks that all hunt one player take about 1.2 ms of a tick together: 0.03 ms each, way-finding within it. In the worst tick, when all set out at once, they took 18 ms before looks for a way were shared: now five creatures look in one tick at the most, straight lines and strolls included, and the others wait a tick or more in the order they asked.

## Tests

`-Dinstinct.test=true` adds the test creatures' files and `/instinct test <row>`. The fox among them hunts by a copy of the rules of the pack's hound: `node tools/lone-hound.js --write` makes it again after a change to those, and `verify.js` refuses an older one. `testing/rows.json` runs every row on a bare server; `testing/world-faults.json` holds a fault for each behaviour, which its row must catch (`node tools/suite.js world-faults --bare --only <name>`).
