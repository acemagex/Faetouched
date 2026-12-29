---
title: "Hunting Together: Packs, Turns & the Hound"
summary: How creatures that hunt together decide who strikes, when, and what the others do; the Leshy and its placeholder hounds are the first to use it.
kind: spec
status: draft
updated: 2026-12-29
date: 2026-12-24
depends_on:
  - knowledge/world/creatures/leshy-design.md
  - suite/instinct/docs/index.md
relates_to:
  - knowledge/world/creatures/guardians.md
  - knowledge/world/folklore/creatures-celtic-british.md
---

# Hunting Together

[Instinct](../../../suite/instinct/docs/groups.md) plays the rules in the game; `minecraft/kubejs/data/faetouched/instinct/leshy.group.json` holds the numbers for the Leshy and its hounds. The five rules are the author's call (2026-12-24, "A" to the proposal they answer). Any creature with an [Instinct](../../../suite/instinct/docs/index.md) tree can use them; the first are the Leshy, as leader, and a new hound (author call, 2026-12-24). Every number here is a placeholder and lives in a data file.

## The Five Rules

1. **Who strikes:** whoever has the best opening. The player is turned away, in mid-swing, healing, or holds a shield towards another. A better placed creature may take another's turn, but never once its attack has begun.
2. **When:** the second blow lands about half a second after the first, as the player finishes dodging. Then nobody strikes for 2 to 3 seconds.
3. **The others never just wait.** They get behind the player, feint, cut off the way out, or drive the player towards the Leshy.
4. **How many:** each attack has a weight, and only so much fits round one player. Hounds may strike in pairs; the Leshy fills the room alone. Smarter or angrier groups have more room.
5. **How it breaks:** the hounds howl and answer, so the player can hear the plan. When the leader dies, they fall into disorder. Simple creatures, such as zombies, don't work together at all.

## Turns

| Number | Value | Meaning |
|---|---|---|
| Room round one player | 8 | shared by every group that hunts them |
| Room when angry | 12 | while the leader has less than half its health |
| Hound's bite | 4 | so two fit, or three when angry |
| Leshy's gore | all | needs the room empty, and lets nobody else in |
| Between two blows | 10 ticks | from blow to blow, not from start to start |
| Pause after the last blow | 40 to 60 ticks | drawn anew each time |
| Openings | turned away 3, healing 3, in mid-swing 2, shield towards another 2 | added up; the nearer of two equals goes first |

- **Blows are timed, not starts.** The body file says when each attack strikes, so the group works out when the second must begin. A bite shows itself for 12 ticks: the second hound begins about 10 ticks after the first.
- **The Leshy asks early:** about 15 ticks before its head goes down, so its lane is clear by then. It reckons in time, not in blocks: it gains on one who runs so slowly that a turn asked for by distance would lapse unused, over and over, with the hounds held off meanwhile.
- **A turn is given, then begun.** Until it begins, a better opening takes it. Once begun, it is kept to its end. One not begun within 20 ticks goes back. A better opening that is only too early makes the worse ones wait.
- **The Leshy's hold is safe.** Whoever is gored is held for 30 ticks, and the shortest pause is 40, so no hound bites a player who can't move.
- **Its grab is an attack like its gore:** it takes a whole round, which lasts until it has thrown them and stands again, or they are free. If that is more than 30 ticks after its hand closed, the pause begins then, else with the hand. So no hound bites while it lifts, carries or throws someone, nor within 10 ticks of their getting free.
- **A bite pushes nobody,** not even as much as the game lets every blow do. Else the first would throw the player clear of the second.
- **A blow from behind is always heard.** Openings favour a player who looks away, so each bite begins with a growl.
- **With no group, it is always its turn.** The same Leshy tree works with and without hounds.
- **Nobody hogs the player.** After a gore the hounds go first, and whoever lets a turn lapse goes last.
- **Breaking an attack earns the pause,** as if it had landed.

## What the Others Do

The group gives each member on its hunt one part, and looks again every 10 ticks. One alone has no part and does as its own tree says. A part is kept for at least 30, so that nobody dithers.

| Part | How many | What it does |
|---|---|---|
| Drive | 1 | stands on the player's far side from the leader and comes closer in short rushes |
| Cut off | 1, while the player runs | goes to a place 6 blocks ahead of where they run; not when they run to the Leshy |
| Behind | up to 2 | goes to the player's back, 5 blocks off |
| Feint | 1, whoever has not for longest | runs in to 3 blocks, snaps and runs off again; no damage |
| Circle | the rest | goes round, a place at a time; 8 blocks off when the inner places are full |

- **Many groups at once:** one looks in a tick, whichever has waited longest, so a crowd of packs costs no more than one.
- **What it costs:** a Leshy and six hounds in a fight take 0.4 to 0.5 ms of a server tick with the group and 0.3 to 0.4 ms without it, for all that Instinct does for them; the group itself adds 0.1 ms (M9, two runs on the author's PC, 200 ticks a round).
- **Places:** eight round the player, 5 blocks off. Two members never share one.
- **The gap is on purpose.** The places on the leader's side stay empty, so the open way leads to the Leshy.
- **The gore's lane is kept clear:** as soon as the Leshy has its turn, hounds in its way step aside, and none is sent into it until the gore is over.
- **A feint looks different from a bite:** head high, and a bark in place of the growl. Whoever learns that isn't fooled.
- **Nowhere to stand:** a place in a wall, over a drop or without a way to it is passed over.

## Howl and Answer

| Call | By | Means |
|---|---|---|
| Long howl | leader, or the first hound to sense the player | the hunt begins; each hound answers once, 5 to 20 ticks apart |
| Short howl | the hound that cuts off | the way out is closed |
| Growl | whoever bites | a bite, 12 ticks later |
| Bark | whoever feints, as it snaps | no bite |
| Whine | all | the leader is dead |

**The Leshy howls for them** (author call, 2026-12-25): as it begins a new hunt, with no more than one hound left, it stands, crouches, rises to its full height and howls. A little over a second later its hounds come, one after another. Each answers as it runs, so the player hears from where. Where they come has three tiers (author call, 2026-12-25):

1. **Near, out of everybody's sight:** behind trees and hills, at the back of whoever looks elsewhere, and in the open behind one of the Leshy's legs. They are in the hunt at once.
2. **Else from farther off,** out of everybody's sight too, and they run in. Before two players who both watch it nothing near is hidden: so it waits a second for one to look away, and then calls from there.
3. **Else out of the ground,** near it and in plain sight: a short rise, with earth flying up round the hound and the sound of digging. Until it is out it neither bites nor follows. Out of any solid block (author call, 2026-12-25), so out of a floor that somebody laid too: level, two blocks deep, and under open sky or a tree. Not out of leaves, slabs, panes, paths or water, and not in a house, though a roof of logs passes for a tree.

A howl brings fewer or none only where it finds no fit ground either. Every number is a placeholder (`howl_…` in `leshy.tree.json`):

| Number | Value |
|---|---|
| Hounds that come to one howl (`howl_brings`) | 3 |
| The most it ever has, those that strayed counted | 4 |
| Hounds it may have left and still howl | 1 |
| Time without hunting anybody after which a hunt is over | 200 ticks, 10 seconds. A gore, a grab or a stagger is still hunting |
| From one howl to the next | at least 600 ticks, half a minute: a hunt that begins sooner has no howl |
| From the howl to the first hound, and from one to the next | 24 and 8 ticks |
| Where they come up (`howl_near`, `howl_within`, `howl_clear`) | 10 to 20 blocks from it, no nearer to a player than 12, with a straight way to it. Of the places out of sight first those no farther from the player than the Leshy is |
| From how far off they come, with no such place (`howl_far`) | 20 to 36 blocks, also no nearer to a player than 12. Keep it below 48: twice the `together` of `leshy.group.json`, and the hound's `follow_range` in `startup_scripts/faetouched_hound.js` |
| How long one takes to come up out of the ground (`howl_rise`) | 20 ticks, 1 second |
| How far from every player one that runs off is gone, once none sees it | 24 blocks |
| How long it runs at the most | 400 ticks, 20 seconds |

- **They run off once the hunt is over,** and it has to howl again for each new one (author call, 2026-12-25). They run away from the nearest player, hunt nobody on the way, and are gone out of sight. One still watched at the end of its time goes in a puff of smoke. If the Leshy is dead they first scatter and hunt each for itself, and run off when that is over.
- **Only those that came to a howl leave.** One that was put there by a command stays, and so does one that a player named or leads by a rope.
- **Calls can't pile up:** those that run off count no more, the most it may have and the time between two howls hold together, and called hounds don't come back once their land has been unloaded. A Leshy that comes back with its land has none left, and may howl at once.

**Disorder:** when the leader dies, every turn not begun is taken back and the hounds scatter for 100 ticks. After that each hunts for itself: no parts, no calls, and one bite at a time. They choose no new leader. Hounds that hunt the same player within 48 blocks of it scatter too, though they had lost it or not caught up with it yet. Hounds that never had a Leshy are led by one of their own, and the same happens when it dies. If a leader only leaves, the next one leads.

## In Data

The group has a file of its own beside the trees; the names are Instinct's and hold for any creature.

- **`<name>.group.json`:** the members by entity ID with their attacks' weights, who leads, the room, the times, the openings' points, the parts and the calls' sounds.
- **Facts for a tree:** whether it is its turn, its part, its place, the leader, how many are left, and the ticks since the leader died.
- **A task that holds the turn** for as long as the attack's state lasts, so that a turn ends however the state ends.

The tree still decides what each creature does; the group only answers its questions. A creature with no group file costs nothing more than today.

## The Hound

`faetouched:hound` is a working name. It says nothing of its lore: the Cù-sìth and the Cŵn Annwn are [candidates](../folklore/creatures-celtic-british.md), and the choice is the author's.

- **Comes only to a Leshy's howl,** or by `/leshy hounds [count]` beside one, `/summon` and the test world; `/leshy alone` keeps a Leshy from howling. It never spawns naturally. Ordinary wolves don't change.
- **Placeholder numbers:** 20 health, 4 damage (two hearts), runs at 0.32 blocks a tick, a little faster than a player's sprint of 0.28. No drops. The bite's are under `numbers` in `minecraft/kubejs/data/faetouched/instinct/hound.tree.json`: the player no farther off than 1.4 blocks as the teeth shut (`bite_range`), or 1.9 from a spring (`spring_range`); also `bite_reach`, `bite_damage`, `bite_rest`. After a change run `node tools/lone-hound.js --write`.
- **Its way** is [Instinct's own](../../../suite/instinct/docs/way-finding-walk.md), not the game's: `way` in `hound.body.json`. **The author's word, 2026-12-28:** "Yes, switch them". It goes [along the bottom of deep water](../../../suite/instinct/docs/way-finding-walk.md#along-the-bottom-of-deep-water) where that is shorter. Measured on 13 trips over the pack's land, two rounds each: it reaches 12, as by the game's way-finding, in 62 seconds and not 76, and one at the bottom of a pond in 10.4 and not 13.4. It goes into water with sheer banks too, and rises out over any bank no higher than the water. Where all are higher it can't get out: while it hunts it runs to and fro in there.
- **In a group** it runs to its place, faces the player and springs from there. Whoever outruns it for 3 seconds, it runs straight at, and goes on with that once the Leshy's gore is over.
- **Alone** it runs at a player it senses, bites as it runs past and circles before it comes again. Its bite shows itself 12 ticks before. Where it finds no room for that run (a small pond, a room of 3 by 3, a dead end), it runs about for 8 seconds, then goes up to them and bites from where it stands, shown as long before; after that whenever it has circled for 2 seconds, until it has room again (author call, 2026-12-28). It guards 48 blocks round where it was put down.
- **Tied to its leader:** 24 blocks off it leaves the hunt and goes back to it, and hunts on once it is within 16; with nobody to hunt, 14 blocks off.

Placeholders to replace; none is copied from the game or another mod. The model, clips and texture are plain grey boxes; the Blockbench file and the sounds don't exist yet:

| What | Path |
|---|---|
| Model source | `art/blockbench/mobs/hound.bbmodel` |
| Model | `minecraft/kubejs/assets/faetouched/geo/entity/hound.geo.json` |
| Clips: stand, walk, run, bite, feint, howl | `minecraft/kubejs/assets/faetouched/animations/entity/hound.animation.json` |
| Texture | `minecraft/kubejs/assets/faetouched/textures/entity/hound.png` |
| Clip: the bite from standing | `animation.hound.bite_standing` in the same file, 20 ticks, the jaws shut from 12 to 14 and the feet on their spot: now the running bite without its legs |
| Clip: coming up out of the ground | `animation.hound.rise` in the same file, 18 ticks and the 2 it is blended in for; and `"rise": { "ticks": 20, "marks": {} }` under `clips` in `minecraft/kubejs/data/faetouched/instinct/hound.body.json`: from then on it is played. Code lifts the body, so the clip only moves its limbs |
| Effect: what covers it as it comes up | `cover()` in `suite/instinct/src/main/java/dev/acemagex/instinct/world/Rising.java`: now the game's own particles and digging sound of the block it comes through |
| Sounds: howl, short howl, growl, bark, whine, digging | `minecraft/kubejs/assets/faetouched/sounds/entity/hound/{howl,howl_short,growl,bark,whine,dig}.ogg` |

The Leshy's howl has neither a clip nor a sound of its own: it plays the clip of a landing on its feet, which drops low and rises, and the wolf's howl. The author's go to `animation.leshy.howl` in `minecraft/kubejs/assets/faetouched/animations/entity/leshy.animation.json` and `minecraft/kubejs/assets/faetouched/sounds/entity/leshy/howl.ogg`.

Until the sound files exist, the group file names the game's own wolf sounds.

## Cost

Speed comes first. The group thinks once for all its members, every 10 ticks, and only while it hunts. Openings are read only for a creature that could strike now. Each hound looks for a way by itself; one shared map of arrows for the pack is the cure if the measurement asks for it.

**The measurement:** server time per tick of a Leshy and six hounds, beside the same seven creatures hunting with no group, in the same place, in one run.

## Build Order

1. The group with no game: turns, parts and the file's checks, tested on made-up fights. **Built.**
2. The hound: placeholder body, its own simple hunt and bite, the command. **Built.**
3. The group in the game: openings, places round the player, turns. **Built.**
4. The Leshy as leader: driving, howls and answers, disorder. **Built;** test M9 makes the measurement.
5. The Leshy howls for its hounds. **Built;** test M12.

## Open Questions

- The hound's name, look, sounds and drops.

## Sources

- [Creature movement research](../../../reference/research/2026-12-24-creature-movement.md), "Packs that surround, drive and take turns": budgets by weight, encircling, driving.
- [Author's notes on herds and flocks](../../../reference/research/2026-12-17-state-tree-survey/12-author-notes.md), section 3: groups with a leader and a shared target.
