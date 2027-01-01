---
title: Grades by Craft
summary: Design for what a grade does in use, one short table each for the bow and arrow, blade, tool head and felled log. A staff has none.
kind: proposal
status: draft
date: 2026-12-24
updated: 2027-01-01
depends_on:
  - knowledge/gameplay/professions/grades-in-use.md
  - knowledge/gameplay/professions/reusable-patterns.md
relates_to:
  - knowledge/gameplay/professions/bows-by-the-bend.md
  - knowledge/gameplay/professions/smithing-by-colour.md
  - knowledge/gameplay/professions/felling-by-the-lean.md
  - knowledge/gameplay/suite-roadmap/haft-and-helm.md
---

# Grades by Craft

What a well-made thing does better than a poor one, craft by craft. A vein's Cut comes first and has [its own page](grades-in-use.md). **Every number is a placeholder, and nothing here is built** except where a table or a line says so.

## Settled

The author's choices of 2026-12-24:

- **The blade and the tool head come next,** after the vein's Cut. Both read the same anvil. The bow and arrow arrive by themselves.
- **A felled log gets a grade,** and it pays off in the bow made from it.
- **A staff gets no grade.** Its parts are enough.
- **The first machines make only stock,** the raw shapes. Everything finished stays handmade.

## Four Rules for All of Them

1. **Felt, not only read.** A grade changes something the player notices while using the thing. The tooltip names it, and that is all the tooltip is for.
2. **The poorest grade still does the job.** It may be worse than the game's plain item, never useless. Nobody has to master a craft to dig, hunt or build.
3. **One grade, one job.** Two grades on one item change two different things.
4. **A choice is not a grade.** Where a craft offers styles, such as a light or a heavy bow, none is better.

## Bow and Arrow

Closest to done: the bow and the arrow are being built with these effects ([Bows by the Bend](bows-by-the-bend.md)).

| What the maker did | What the archer feels | From poorest to best |
|---|---|---|
| Limbs bend alike (`Trueness`) | The arrow goes where it is aimed | Strays twice as far as the game's bow, down to a quarter |
| Sheaf is straight (true, a little crooked, crooked) | As above, added to the bow's own | Crooked 3 times a true arrow's stray, a little crooked 1.75 times |
| Stiffness left in the bow (`Draw weight`) | **A choice:** fast arrow and slow draw, or the reverse | 80% speed in 16 ticks, to 110% in 26 |

**Nothing more is needed here.** Resist a damage bonus: a heavy bow's faster arrow hits harder already.

## Blade

| What the smith did | What the fighter feels | From poorest to best |
|---|---|---|
| Few heats, no cracks, a clean quench (`Forging`) | How long the edge stays keen | 75% to 150% of a plain edge's life |
| Colour the piece was lifted at (`Temper`) | **A choice:** a hard edge bites, a tough one lasts | Straw: 10% more damage, wears a quarter sooner. Blue: 5% less, lasts a third longer |
| Pure iron from the bloomery (`Purity`) | Nothing by itself: it sets the best Forging the piece can reach | Poor iron stops at 60%, pure iron at 100% |

An untempered blade is hard and brittle: straw's bite, and it wears twice as fast. Purity works on the smith, not the fighter, so three grades still give the fighter only two things to feel.

## Tool Head

The same three grades from the same anvil, read by a pickaxe, axe or shovel.

| Grade | What the player feels | From poorest to best |
|---|---|---|
| `Forging` | How long the edge stays keen, and how long the head sits tight on its haft | 75% to 150% of a plain head's life |
| `Temper` | **A choice:** a hard edge digs faster, a tough one lasts | Straw: 10% faster, wears a quarter sooner. Blue: 5% slower, lasts a third longer |

**Never a deeper mining level.** What a tool can break stays with its metal, so a grade never locks anyone out of an ore.

## Blade and Head: What Is Built

**Both tables work on the pack's test tools** ([Haft and Helm in the pack](../../technical/suite-bridges/suite-haftandhelm.md#how-well-a-blade-or-a-head-was-made)). The grades stay on the blade or the head, and the tool reads them there: a new blade in an old hilt brings its own.

- **Forging runs evenly** from 75% at 0% to 150% at 100%, so a piece forged at a third is as good as a plain one.
- **Between straw and blue** (a placeholder): bronze bites 5% more and wears an eighth sooner, purple is in every way plain.
- **A piece with no grade** is plain. So is one that was forged at 0% and never tempered, since neither leaves a mark on it.
- **The tooltip says it in words,** a line for each grade: "well forged, stays keen longer", "tempered to straw, hits harder, dulls sooner".

**Missing:** the anvil makes a blade and no tool head, so graded heads come only from `/haftandhelm kit graded`.

**What Anneal needs for it:** today one blank leads to one work, and a second work file for the same blank is refused.

- **A choice** of what a lump becomes, made by the smith before the first blow. How it is made is open, and the author's to settle.
- **Both heads as works,** each with the `finish` of `plain_blade.json`, which writes the three grades.
- **An item tag for the forged heads** in the pack's pieces, as `#faetouched:smith_blades` is for the sword. The grades' own files need nothing.

## Felled Log

| What the feller did | What the log is (`Soundness`) | What it is good for |
|---|---|---|
| Chopped it as always, or sawed the hinge away | **Plain** | Planks, firewood, charcoal. A stave cut from it makes an ordinary bow |
| Notch, back cut and hinge as they should be | **Sound** | Also one whole timber for the Carpenter |
| The same, with both cuts of the notch true to their line | **Clear** | A stave whose limbs start closer to even, so tillering takes fewer scrapes and keeps more strength |

- **The amount of wood never changes,** as settled: felling by hand gives as much as chopping.
- The grade pays off in the **next** craft. That is the point of it: a clear log is something to sell to a bowyer.
- **Built** in [Pollard](../../../suite/pollard/docs/felled-log.md#how-good-the-wood-is): the three grades, on the log and on the wood that comes off it. **A clear stave starts closer to even** ([Bows by the Bend](bows-by-the-bend.md#the-stave-and-its-wood)). The Carpenter's timber is not built, so sound wood does nothing more than plain yet.

## Staff

**No grade.** A stave is carved free or it is ruined, a glyph is traced or it is not, and neither act leaves a score on the staff. What a staff can do comes from its parts, so spells are balanced without asking who carved them.

## Machines

The general rule is [settled](reusable-patterns.md#machines-and-handwork-settled): the author picks for each process. The first pick is **only stock**.

| Process | At first |
|---|---|
| Bars and plates for the smith | A machine may make them. They are raw shapes and carry no grade |
| Forging and tempering a head or a blade | By hand |
| Sheaves of arrows | By hand |
| Tillering a bow | By hand |
| Felling with a whole log | By hand |
| Tracing glyphs | By hand |

**Not picked yet:** which other raw shapes a machine may make, and whether an upgraded machine later takes over any row that is by hand now, up to which grade.
