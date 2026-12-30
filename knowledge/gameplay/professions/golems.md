---
title: Golems That Repeat a Stint
summary: "Design of golems: a player's recorded stint repeated at one station; recording, luck, items, hearth, interruptions, and what is asked of the author."
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-30
depends_on:
  - suite/stint/docs/acts-and-replay.md
  - suite/heddle/docs/activities.md
relates_to:
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/gameplay/factories.md
  - knowledge/world/creatures/guardians.md
---

# Golems That Repeat a Stint

A player wears a curio and makes one good piece at a station. A golem kindled from a hearth beside that station is given the recording, and makes the same piece again and again: the same movements, at the same pace, with the same result. It takes its materials from a chest and lays its work there. Anyone near sees it work ([issue 54](https://github.com/acemagex/Faetouched/issues/54)).

**What stands so far:** recording and replaying (Stint 0.25.0) and the worker that is no player (Heddle 0.32.0). The charm, the recording, the hearth and a golem with a placeholder body work at one station ([Rote](../../../suite/rote/docs/index.md), a working name). Nothing of it is in the game.

## Settled by the Author

1. **Quality:** the golem's work comes out at the recorded quality, never better.
2. **Where:** at stations only, not at veins or trees.
3. **Its place:** the hearth it was kindled from holds it.
4. **Its cost:** the hearth's fuel, and no other upkeep.
5. **Recordings** may be given or sold.

## What "Exactly" Means

A replay hands the station every act of the recorded stint at its own tick, and the station's rules judge each as they judge a player's. Two things keep the result the same:

- **The luck is the recorded one.** Every draw of a stint comes from one number in its record. A replay begins with the recorded number, so the arrow over the table is glued just as crooked as the teacher's was, and the same taps true it.
- **The score is the recorded one.** A step that passes gets the score the teacher got, even if a pack has changed the scoring since. One that fails never gets a better one.

The golem is therefore never better than its teacher and never faster. The teacher's pauses are part of the recording.

## What Can Be Taught

| Work | Taught? | Why |
|---|---|---|
| Arrows at the fletching table | Yes | The luck is the step's own, and is kept |
| Carving a workpiece | Yes | It starts the same each time |
| Tracing at a station | Yes | A stroke turns with its table |
| Smithing: strikes and quench | Not yet | The result lives in the hot piece, which is never as hot twice, so a replay could come out better or worse than its teacher. It needs hearth and anvil taught as one chain |
| Tillering and stringing a bow | No | They are no stints of Stint's |
| Veins, trees | No | Settled above: each has a shape of its own |

A new step type says how its acts are kept, or a stint with that step can't be recorded, and the curio says so.

## The Recording

- **Only a finished piece is recorded.** One that failed, was cut short, or that somebody else had a hand in gives nothing.
- **It is a file of the server,** one for each recording, in the world's own data folder. The item names it, and says which craft it is, who made it, what it needs, how long it takes and how good the work is. A carving is some 200 KB, too much for an item.
- **A client never hands one in.** A player's game can only ask for things a player may do anyway: use the curio, lay the recording in.
- **A lost item leaves its file.** Files whose recording no item or golem has asked for in a long time are listed by a command for the server's owner, never deleted by themselves.

**When a pack changes a craft,** a recording whose steps no longer match is refused before anything is taken: "The steps of this craft have changed since it was recorded." The golem stands idle and shows it, and the recording stays an item.

## Items In and Out

The golem works for one chest within its reach. In one tick it takes exactly what the recording used, and each step takes its part from the golem's hands as it begins. So at every moment each item is in one place that is saved: the chest, the station's stint, or the golem's hands.

| What happens | What becomes of the items |
|---|---|
| The chest lacks something | Nothing is taken. The golem waits and looks again each second |
| The station is taken, or a stint already lies there | Nothing is taken. It waits |
| The chest is full when the piece is done | The piece stays in the golem's hands, saved with it, and it begins nothing new |
| The golem is killed | What is in its hands drops. The work at the station stays, and anyone may finish it |
| The server stops half-way | The stint, how far it is played and the golem's hands are saved, and it goes on at the next act. After a crash they may be of different moments |
| Another player works on the piece | The golem lets go. The piece is theirs |
| The station is broken | As for a player: what was laid in drops there |
| The chunk unloads | Everything stands still, and goes on later |

## The Worker

Stint and Heddle want a player for a stint: somebody who holds it, whose inventory is drawn from and paid into. A golem has a stand-in player for this, invisible and with no client. Heddle refuses such stand-ins, since any machine could then play a player's part. **It makes one exception, the `Worker`** ([activities](../../../suite/heddle/docs/activities.md)), which a mod uses for beings that work as they were taught, never for machines.

## The Hearth

The hearth answers place, cost and stopping with one object that everyone understands at a glance.

- **Kindling:** a golem's body is laid before a lit hearth and wakes. It belongs to that hearth from then on.
- **Place:** it works at a station and a chest within a few blocks of the hearth. The first golem stands at its station and never walks.
- **Fuel:** the hearth burns the game's own fuels. When it is out, the golem stands still. Anyone can put it out.
- **Which hearth, when it burns, and what becomes of a piece half done** are [asked](#asked-of-the-author).

## What Others See

The station's own effects come from the server's record, so a golem's work shows them to everyone near: chips, sounds, the arrow turning on its rests. The ghost previews and the outline under the crosshair are each player's own, and nothing of them is played back. The golem's arms are to follow the work: a short swing at each act. A golem that can't work says why to whoever looks at it: no fuel, no feathers, no room.

## Where It Lives

**A mod of its own,** which requires Heddle and Stint. Stint is a library and holds no beings, blocks or curios. Hand and Hearth is about building, and a pack may want either without the other. The name is asked.

## Beside Create and the Factories

A golem makes one piece at a time at the pace of a hand, and keeps the maker's quality. [Factories](../factories.md) and Create make goods in bulk; their first machines make [only stock](grades-by-craft.md#machines), and upgrades lift that ([Machines and Handwork](reusable-patterns.md#machines-and-handwork-settled)). A golem's own place is that it needs one good recording and no factory.

## Cost

Measured with stand-ins that carve, with no body: [what many cost](../../../suite/stint/docs/acts-and-replay.md#what-many-cost).

## Asked of the Author

| Question | My pick, and what is built until it is answered |
|---|---|
| The mod's name | Rote; also free: Drudge, Understudy |
| Which hearth | A small block of the mod's own |
| When it burns fuel | Only while the golem works |
| The hearth goes out in the middle of a piece | The golem stops, and goes on when it is lit again |
| How a recording is taken | The curio holds the last finished piece; using a blank on it keeps it |
| May recordings be copied | No: one recording, one golem |

## Later

Several stations and walking between them, with [Instinct](../suite-roadmap/deferred-and-compat.md) finding the way; smithing as a chain of stints with a hot piece carried between them; the golem's final body, clips and sounds, which are the author's.

## Risks

- **It could empty the crafts of play.** Taught once, a craft need never be played again. The fuel and the teacher's own score as the ceiling both push against that; only play will show whether they are enough.
- **Recordings freeze the crafts.** Once players own recordings, changing a sequence's steps breaks them.
