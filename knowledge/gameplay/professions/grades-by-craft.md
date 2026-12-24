---
title: Grades by Craft
summary: Design for what a grade does in use, one short table each for the bow and arrow, blade, tool head, felled log and staff.
kind: proposal
status: draft
date: 2026-12-24
updated: 2026-12-24
depends_on:
  - knowledge/gameplay/professions/grades-in-use.md
  - knowledge/gameplay/professions/reusable-patterns.md
relates_to:
  - knowledge/gameplay/professions/bows-by-the-bend.md
  - knowledge/gameplay/professions/smithing-by-colour.md
  - knowledge/gameplay/professions/felling-by-the-lean.md
  - knowledge/gameplay/suite-roadmap/haft-and-helm.md
  - knowledge/gameplay/magic.md
---

# Grades by Craft

What a well-made thing does better than a poor one, craft by craft. A vein's Cut comes first and has [its own page](grades-in-use.md). **Every number is a placeholder, and nothing here is built** except where a table says so.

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

**Missing for both:** [Haft and Helm](../suite-roadmap/haft-and-helm.md) gives every edge of a kind the same life. It needs a way for a grade on the item to stretch a part's life and to change its damage or speed. Until heads are put on hafts, the grades sit on the finished tool.

## Felled Log

| What the feller did | What the log is (`Soundness`) | What it is good for |
|---|---|---|
| Chopped it as always, or sawed the hinge away | **Plain** | Planks, firewood, charcoal. A stave cut from it makes an ordinary bow |
| Notch, back cut and hinge as they should be | **Sound** | Also one whole timber for the Carpenter |
| The same, with both cuts of the notch true to their line | **Clear** | A stave whose limbs start closer to even, so tillering takes fewer scrapes and keeps more strength |

- **The amount of wood never changes,** as settled: felling by hand gives as much as chopping.
- The grade pays off in the **next** craft. That is the point of it: a clear log is something to sell to a bowyer.
- It waits for the felled log itself, which is not built.

## Staff

**Carving has no grade.** A stave is finished or it is ruined, and that stays. The act with a score is **tracing a glyph** on a face.

| What the carver did | What the caster feels | From poorest to best |
|---|---|---|
| Kept to the line (`Line`: rough, fair, clean), for each face | The spell on that face gets its charges back sooner | Rough: as the spell's file says. Fair: 10% sooner. Clean: 20% |

- **A rough glyph works in full.** Its effect on the spell is a matter of building the staff, not of a steady hand.
- **Only for spells that recharge with time.** A heavy spell that refills at rest or at a workstation gains nothing from it yet.
- **It never touches damage,** so a staff's strength stays with its parts, and spells can be balanced without asking who carved them.
- **Missing:** the tracing station, and a way for Cantrip to read a grade from a face.

## Machines

By [the settled rule](reusable-patterns.md#machines-and-handwork-settled) the author picks for each process. **None of these is picked yet.** The right-hand columns are suggestions.

| Process | May a machine take it over? | First machine stops at | What could lift it |
|---|---|---|---|
| Bars and plates for the smith | Not picked yet | No grade to stop at | |
| Forging a head or a blade | Not picked yet | Forging 60% | A steadier hammer frame, then a heat gauge |
| Tempering | Not picked yet | One colour, set beforehand | A module that watches the colour |
| Sheaves of arrows | Not picked yet | A little crooked | A module that taps |
| Tillering a bow | Not picked yet | Suggested to stay by hand | |
| Felling with a whole log | Not picked yet | Plain | A saw frame that leaves a hinge |
| Tracing glyphs | Not picked yet | Suggested to stay by hand | |

## Questions for the Author

1. **Which comes after the vein's Cut?** The bow and arrow arrive by themselves. A: the blade and the tool head, since both read the same anvil (recommended). B: the felled log. C: the staff.
2. **Does a felled log get a grade?** A: yes, and it pays off in the bow made from it (recommended). B: no; a log felled by hand is simply whole, and a chopped one is not.
3. **Does a staff get a grade at all?** A: yes, from the traced glyph, on how soon charges return (recommended). B: no, its parts are enough.
4. **What may the first machines make?** A: stock, heads, blades and arrows, each up to the limit in the table; bows, glyphs and whole logs stay by hand for now (recommended). B: stock only. C: everything, up to a limit.
