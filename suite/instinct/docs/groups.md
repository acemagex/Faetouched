---
title: "Instinct: Groups in the Game"
summary: "Creatures that hunt together: who belongs to a group, whom it hunts, how a tree strikes in turn, what a leader's death does, and calling others in."
kind: reference
status: active
updated: 2026-12-26
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Packs.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Summons.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Rising.java
depends_on:
  - suite/instinct/docs/in-the-game.md
  - suite/instinct/docs/engine.md
  - suite/instinct/docs/data-formats.md
---

# Groups in the Game

## Hunting together

[A group file](data-formats.md#a-group) makes its members one group; what turns and parts are is on [the engine's page](engine.md#groups). With no group file nothing here costs anything, `my_turn` is always yes and `my_part` is `none`, so one tree serves both.

- **Who belongs:** whoever is within `together` blocks of a leader of its kind of group, looked at as it arrives and every 20 ticks. It leaves at twice that. Those with no leader near are led by one of their own until one comes; where two such groups meet, the smaller goes over to the larger.
- **Whom they hunt:** a state says so with `"hunts": "prey"`. The group hunts whom its leader does, else whomever one of it has found. For those who follow, `player_near` gives the group's prey first, within the larger of `stands` and `keeps_within` and inside their area. A hunt is over once nobody has hunted for 40 ticks.
- **To strike:** the door into an attack asks `my_turn` **last**, since asking is wishing: `gap < 5 and since_bite > 40 and turn`. A `rest` is no substitute for that `since_state`, as a door is asked before its state's rest is looked at. The state runs `hold_turn` beside `play` and `hit`. A tree that asks for a turn and holds `hunts` nowhere is refused.
- **When a blow falls:** the turns count it at its clip's mark. A `hit` that lasts until a later mark may land up to that much later, so two blows can come closer together by it.
- **While it waits:** `my_part` and `my_place`. A place is where the widest of the followers can stand, looked for up to 4 blocks above or below the prey; one to run off or step aside to, above or below the creature. Only those have a part that hunt the group's prey, and nobody has one alone.
- **What it may take:** one group looks who does what in a tick, however many hunt: first one whose way is to be cleared, then whichever has waited longest, each every 10 ticks at the most. At most 4 ways are searched for in one look, out of the five that all creatures share; past that a place counts as reachable.
- **Openings:** the prey looks away from it, eats or drinks, swings, or blocks towards another.
- **The leader dies:** `leader_lost` counts from then. They scatter, then each hunts for itself, and no other leader takes them. So does a group with no such leader that hunted the same prey within twice `together` of it: they were about to join it, or had lost it. That is forgotten when they are unloaded or the files change.

## Calling others in

The task `summon` brings creatures into the world for whoever does it: `{ "type": "summon", "kind": "examplemod:hound", "many": 3, "most": 4, "after": 24 }`. The `play` beside it that has `"call": "hunt"` is the howl, heard and seen `after` ticks before the first of them.

With every setting, as a creature might use it in a state's `do`:

<!-- schema: none: one task of a tree file -->
```json
{ "type": "summon", "kind": "examplemod:hound", "many": 3, "most": 4, "after": 24, "every": 8,
  "near": 10, "within": 20, "clear_of": 12, "farther": 36, "rises": 20,
  "leave_after": 200, "leave_beyond": 24, "leave_most": 400 }
```

- **Who comes:** a kind that its own group names and that has a tree. A kind that no mod has is a fault, and one that is in no group with it a warning: then nobody comes.
- **Where, first:** `near` to `within` blocks from it, on ground from which they could walk to it in one straight line, no nearer to a player than `clear_of`, where no player sees them at that moment. Of these places the ones no farther from a player than whoever calls go first, so that nobody comes up behind it and is late for its hunt. On open ground before a player who watches it nothing is out of sight but what its own body hides, and they come up behind that: behind one of its legs, where its body file names a [`front`](data-formats.md#the-body), and only while it is turned to whoever watches or away from them. Blocks hide one only whole: behind a trunk that covers no more than its middle it does not come up. Where nothing hides them, such as before two players who both watch it, side by side or on two sides, it waits a second for one to look away.
- **Else from farther off,** if the task says `farther`: from between `within` and so many blocks off, where no player sees them, behind land or trees or at everybody's back, and with a way to it that the game's own way-finding knows. From there they run in: they are its own from up to twice the `together` of the group, so keep `farther` below that, and the kind's `follow_range` above the length of such a way.
- **Else out of the ground,** if the task says `rises`: before anybody's eyes, `near` to `within` blocks off, in so many ticks. Any solid blocks will do, the land's own or a floor that somebody laid: whole ones that hold a body up, and so not leaves, slabs, paths, panes or water. They must lie level, as wide as the beast is long and deep enough to hide it, with nothing above but the crown of a tree: leaves, and what the tag `instinct:no_roof` names, which is logs. So never in a house, unless its roof is of logs, nor nearer to a player than `clear_of`.
- **One that comes up** is moved by code. Until it is out it has no mind, no group and no turn, so it neither bites nor goes anywhere; it can be hurt, and a blow that throws it aside in the ground doesn't bury it. The block it comes through flies up round it and sounds as it is dug. A body file with a clip `rise` has that played meanwhile; make it as long as `rises`. `/instinct rise <creature>` has one do it where it stands, to look at.
- **When:** the first after `after` ticks, the others `every` so many. With no place left the task is done, and fewer came: with `farther` and `rises`, only where it found neither a place out of sight nor fit ground. Where there is one way only they come along it, each a little nearer than the one before; where there is one place only, once whoever came before is off it.
- **Let them answer as they run:** one that stops to howl where it came up is left behind by whoever called it. A door such as `called_answer < 5 and leader_gap < 8` stops only those already beside it.
- **What it may take:** in one tick it looks along one way of 16, and makes one creature. From when one is due until it comes, each place is asked at most once a tick for each player whether they see it. With `farther` or `rises` it also asks two places a tick, while it waits, and has the game search for one way at most, out of the five that all creatures share: 16 looks for either in a whole call.
- **They are its own:** each answers as it joins (the group's call `answer`), and its home is that of whoever called it.
- **The fact `helpers`** counts whom it has: its group, and those that came to its call and still live, however far off, until they run off. A door that asks `helpers <= 1`, a `rest` on the state and `most` in the task keep calls from piling up. The rest of a caller that `comes_back: fresh` ends as its land is unloaded: it may call again at once, but has nobody left either.
- **They leave** once the hunt is over: neither they nor whoever called them have hunted anybody for `leave_after` ticks. The fact `since_hunted` counts the same for a door of the caller's, so that it calls anew for the next hunt and not before. One that is dead, unloaded or in another world hunts nobody.
- **They run off by their own tree:** the fact `dismissed` is yes from then on, they belong to no group and are nobody's helpers. A door of `anytime` leads to a state that goes to `way_off`, a place away from the nearest player: `{ "to": "leave", "when": "dismissed" }`. Without one they stay where they are.
- **They are gone** as soon as no player sees them or is within `leave_beyond` blocks, at the latest after `leave_most` ticks of leaving. Whoever watches that sees a puff of smoke. Nobody is taken out of the world that did not come to a call.
- **One that a player named or leads by a rope is theirs:** it stays for good, comes back with its land, and no longer counts as a helper once it strays.
- **They don't come back with their land.** Whoever was called in is gone once it is unloaded; whoever called it may call again.
- **One howl, not two:** a group calls `hunt` as its hunt begins. A leader that has just called it itself is not heard again, and the others answer.
