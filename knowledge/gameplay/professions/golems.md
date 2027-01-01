---
title: Golems That Repeat a Stint
summary: "Design of golems: a player's recorded stint repeated at one station; what the author settled, recording, luck, items, hearth, and work done by handles."
kind: proposal
status: draft
date: 2026-12-22
updated: 2027-01-01
depends_on:
  - suite/stint/docs/acts-and-replay.md
  - suite/stint/docs/golems.md
  - suite/heddle/docs/activities.md
relates_to:
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/gameplay/factories.md
  - knowledge/world/creatures/guardians.md
---

# Golems That Repeat a Stint

A player wears a curio and makes one good piece at a station. A golem kindled from a hearth beside that station is shown the recording, and makes the same piece again and again: the same steps in the same order, at a steady pace of its own, with the same result. It takes its materials from a chest and lays its work there. Anyone near sees it work ([issue 54](https://github.com/acemagex/Faetouched/issues/54)).

**What stands so far:** the charm, recordings, the hearth and a golem with a placeholder body, which works at one station ([Stint's golems](../../../suite/stint/docs/golems.md), Stint 0.32.0). It is switched off as shipped, and its things have no recipe.

## Settled by the Author

1. **Quality:** the golem's work comes out at the recorded quality, never better.
2. **Where:** at stations only, not at veins or trees.
3. **Its place:** the hearth it was kindled from holds it.
4. **Its cost:** the hearth's fuel, and no other upkeep.
5. **Recordings** may be given or sold, and copied freely, like a book. One recording teaches any number of golems.
6. **No mod of its own:** golems are a part of Stint that can be switched off. Off means no cost, and nothing of it to be seen in play.
7. **A hearth of its own,** a small block.
8. **It burns fuel whenever it is lit,** so an idle golem costs too, and the player puts it out by hand. In land that is not loaded nothing burns and nothing works: time away spoils nothing.
9. **When the hearth goes out in the middle of a piece** the golem stops, and goes on with the same piece once it burns again.
10. **The curio keeps the last ten finished pieces,** and the player picks one. The picking belongs in the world or in the hand, not in a menu ([hands instead of menus](../diegetic-ui/index.md)); a plain list is enough for the first version.
11. **At a station that shuts out machines a golem counts as a player,** and its work there comes out as recorded, the finest grade included. The price is known: taught one perfect piece, it makes the finest thread for as long as its hearth burns. This is for the later version with [handles](#work-done-by-handles).
12. **A golem has no words.** One learns what it lacks from how it stands and where it looks ([its stances](../../../suite/stint/docs/golems.md#how-it-stands)).
13. **The stations' small words for each tap** ("Nearer", "True") are for players only. A golem's taps are only heard and seen.

14. **A golem repeats the steps, never the pauses.** "A golem should not replicate pauses, only steps, at a fixed rate which matches the task. If something is time dependent it always completes steps at the pace appropriate for the outcome." So it may be faster than its teacher, and is never better.

Answers 6 to 13 and the copying are of 2026-12-30, answer 14 of 2027-01-01.

## What "Exactly" Means

A replay hands the station every act of the recorded stint in its order, and the station's rules judge each as they judge a player's. Two things keep the result the same:

- **The luck is the recorded one.** Every draw of a stint comes from one number in its record. A replay begins with the recorded number, so the arrow over the table is glued just as crooked as the teacher's was, and the same taps true it.
- **The score is the recorded one.** A step that passes gets the score the teacher got, even if a pack has changed the scoring since. One that fails never gets a better one.

The golem is therefore never better than its teacher.

## Its Pace and the Right Moment

**Each kind of work has one fixed rate,** in a data file ([the files](../../../suite/stint/docs/acts-and-replay.md#its-pace-0320)): a tap on an arrow every 12 ticks, a line at 40 ticks a block. The rates are placeholders. Nothing of the teacher's time is read, so recordings made earlier work on.

**Where time decides the outcome,** the golem does the step at the moment that gives the outcome it was shown. The mechanism stands; no work that golems can be taught needs it yet. Meant for later:

| Work | It waits until |
|---|---|
| A blow at the anvil | The metal has the colour it had at that blow |
| Taking a piece from the hearth, and the quench | The same heat |
| Tempering | The same colour has run up the blade |
| Retting, bleaching | The fibre stands as it did when it was lifted |

Past that moment it stops and leaves the piece. What it does after its teacher's own mistake (a blow struck too cold) is open until smithing can be taught.

## What Can Be Taught

| Work | Taught? | Why |
|---|---|---|
| Arrows at the fletching table | Yes | The luck is the step's own, and is kept |
| Carving a workpiece | Recorded, but no golem can do it yet | It starts the same each time. But a golem lays no workpiece down and holds no tool ([limits](../../../suite/stint/docs/golems.md#limits)) |
| Tracing at a station | Yes | A stroke turns with its table |
| Smithing: strikes and quench | Not yet | The result lives in the hot piece, which is never as hot twice, so a replay could come out better or worse than its teacher. It needs hearth and anvil taught as one chain |
| Tillering and stringing a bow | No | They are no stints of Stint's |
| Veins, trees | No | Settled above: each has a shape of its own |

A new step type says how its acts are kept, or a stint with that step can't be recorded, and the curio says so.

## The Recording

- **Only a finished piece is recorded.** One that failed, was cut short, or that somebody else had a hand in gives nothing.
- **It is a file of the server,** one for each recording, in the world's own data folder. The item names it, and says which craft it is, who made it, what it needs and how good the work is. A carving is some 200 KB, too much for an item.
- **A client never hands one in.** A player's game can only ask for things a player may do anyway: use the curio, show a golem the recording.
- **A lost item leaves its file.** A command that lists files nobody has asked for in a long time is still to be built; nothing is deleted by itself but the piece that falls out of the ten and was never recorded.

**When a pack changes a craft,** a recording whose steps no longer match is refused before anything is taken. The golem stands idle with a hand at its head, and an operator can read why.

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
- **Fuel:** the hearth burns the game's own fuels as long as it is lit. When it is out, the golem stands still. Anyone can put it out.

## What Others See

The station's own effects come from the server's record, so a golem's work shows them to everyone near: chips, sounds, the arrow turning on its rests. The ghost previews and the outline under the crosshair are each player's own, and nothing of them is played back. The golem's arms are to follow the work: a short swing at each act. A golem that can't work shows why by its stance, never in words.

## Where It Lives

In Stint, as a part with its own switch ([how it behaves when off](../../../suite/stint/docs/golems.md#the-switch)). It uses only what Stint offers every mod, and adds nothing that Stint requires.

## Work Done by Handles

Spinning, scutching and hackling are to be Hand and Hearth's own blocks with handles and no stint on them, so nothing of them is recorded today. **Agreed with the textiles work, not built;** for a later version of both mods:

- **A recording of moves,** each of one kind: lay an item into a slot, turn a handle, lift something off a slot. It begins with the first thing laid into an empty station and ends with the lift that empties it.
- **What a slot shows** is a short text the station gives: `<process>/<stage>/<too_little|right|too_much>`, or nothing for a free slot. It is one for each slot, since a frame of eight layers with eight timers never stands the same way twice. What a lift gives follows from it and from the piece that went in.
- **A run of turns is one move:** "turn this handle until that slot stands so", which is what the slot showed at the next lay or lift. The golem waits on the station, not on the clock, so the thread comes off right however the ticks fall.
- **The station judges each move** by its own rules and pace, and answers done, not yet, or never with the reason. A slot that is past what was wanted, or in another process, is never: stages don't go back. The golem then stops, shows it, and leaves the piece where it is.
- **While it waits it asks** more often than the shortest stage lasts.
- **An item laid in** is matched by its ID; grade and quality differ from piece to piece.
- **The first version covers** stacks, surfaces and sites. Sending a thing on to the next station by the arrow, filling with fuel, pouring a fluid, lids and vessels (so the retting vat too) are left out.

Hand and Hearth would tell Stint of each move that did something, and Stint would ask it to make one. Neither would need the other.

**A golem's hand is no machine** (settled, 11 above). Hand and Hearth takes every stand-in player for a machine today, so it has to learn to tell a `Worker` apart; any other stand-in stays shut out.

## Beside Create and the Factories

A golem makes one piece at a time at about the pace of a hand, and keeps the maker's quality. [Factories](../factories.md) and Create make goods in bulk; their first machines make [only stock](grades-by-craft.md#machines), and upgrades lift that ([Machines and Handwork](reusable-patterns.md#machines-and-handwork-settled)). A golem's own place is that it needs one good recording and no factory.

## Cost

Fifty stand-ins that carve at a player's pace take 1.35 ms of the server's 50 ms tick, and one takes 0.09 ms: [what many cost](../../../suite/stint/docs/acts-and-replay.md#what-many-cost). Their bodies and what a client pays to draw them are not measured. The heaviest part is what a player who sees them all is sent, 778 KB a second for fifty carvings at once; few crafts are carvings.

## Later

Picking one of the ten pieces in the world; several stations and walking between them, with [Instinct](../suite-roadmap/deferred-and-compat.md) finding the way; smithing as a chain of stints with a hot piece carried between them; the golem's final body, clips and sounds, which are the author's.

## Risks

- **It could empty the crafts of play.** Taught once, a craft need never be played again, and copies are free. The fuel and the teacher's own score as the ceiling both push against that; only play will show whether they are enough.
- **Recordings freeze the crafts.** Once players own recordings, changing a sequence's steps breaks them.
