---
title: Felling by the Lean (Notch, Back Cut, Wedges)
summary: Short design for felling Dynamic Trees by hand, read by how each tree leans: notch the side it should fall, saw until it creaks, wedge it over.
kind: proposal
status: draft
date: 2026-12-23
updated: 2026-12-25
depends_on:
  - suite/pollard/docs/index.md
relates_to:
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/gameplay/professions/bows-by-the-bend.md
  - knowledge/gameplay/professions/grades-by-craft.md
  - knowledge/gameplay/professions/vein-by-ear.md
---

# Felling by the Lean

A feller reads a tree by how it leans, then puts it down where they want it. Three acts do it ([issue 52](https://github.com/acemagex/Faetouched/issues/52)): the **notch**, the **back cut** and the **wedges**. The mod is called **Pollard** (`pollard`).

**Settled** marks what the author has said. **Everything else is a default,** and every figure and sound is a placeholder.

## Settled

- The three acts: "Carving the notch, the back cut, and felling wedges are the targets" (2026-12-18).
- The lean is **given** to each tree, since the pack's trees have none of their own (1% of 12,197 are half a block off their base, [measured](../../../prototypes/woodcutting/README.md)). It is shown by changing how Dynamic Trees draws the tree (2026-12-18).
- Trees visibly lean before they are felled: "Yes, up to 7 degrees" (2026-12-24).
- "All branches on the fallen side should break" (2026-12-10).
- A tree is felled at its base and finished on the ground; the felled log can be worked itself (2026-12-10).
- All of it is done by hand in the world, with no menu. Anyone may finish half-done work, and it is remembered.

## The Lean

Each tree leans one way by 0 to 7 degrees, worked out from where it stands. The same tree always leans the same way, and nothing is saved.

| Lean | Trees | What it asks |
|---|---|---|
| Upright, under 1 degree | about 4 in 10 | Falls any way it is cut |
| Slight, 1 to 3 | 3 in 10 | Falls most ways; wedges against the lean |
| Marked, 3 to 5 | 2 in 10 | A good notch, or wedges |
| Hard, 5 to 7 | 1 in 6 | Fell it with its lean, or work for it |

**How a player reads it:**

1. **The tree stands tilted,** by the drawing. The blocks stay where they are ([how it is built](../../../suite/pollard/docs/leaning.md)).
2. **A plumb line.** Hung on a trunk it drops straight, and the gap at its foot shows which way the tree leans and how hard. It works without the drawing, and for players who can't judge a slope by eye.
3. **A strip on the ground** once the notch is begun: it lies where the trunk will lie, as long as the tree is tall. If the lean may still win, a second, fainter strip shows where it would pull the tree. The faint one fades as the notch gets better.

## The Three Acts

Sneak and right-click a trunk with an axe to begin. Trunks thinner than 10 pixels are too slight for it.

**1. The notch, on the side the tree should fall.** The player walks to that side and chops: a level cut, and a sloping one down to meet it. The side chosen is the way it falls. The closer both cuts keep to their line, the better the notch **holds** the tree against a lean to the side.

**2. The back cut, from the opposite side.** Hold to saw. The strip of wood left between the two cuts is the **hinge**, and it steers the fall.
- The trunk **creaks** as the hinge gets thin. Let go there.
- **Too little,** and the tree stands. Saw on.
- **Too far,** and the hinge is gone: the tree falls the way it leans, whatever the notch says.

**3. The wedges, when it leans the wrong way.** A tree that leans away from the notch stands on after the back cut. The player sets wedges in it and drives them **evenly**: always the one that rings slackest, as in [the vein](vein-by-ear.md). It takes two to four, more the further it leans away, and tips once all are home.

**Then it falls,** and creatures under it are hurt, as Dynamic Trees does today.

## Which Way It Falls

A tree falls one of four ways, as Dynamic Trees fells them. With the hinge whole:

| The lean, seen from the notch | What happens |
|---|---|
| Towards it, or no more than 1 degree away | Tips by itself after the back cut |
| Further away than that | Stands until the wedges have lifted the difference |
| To the side, no more than the notch holds (2 degrees when rough, 6 when true) | Falls where it was aimed |
| Further to the side than that | Pulled round to that side |

On paper, over every lean: aiming anywhere with a rough notch and no wedges lands the tree where it was meant 59% of the time. A true notch with wedges does it 98% of the time. The rest lean hard to the side and want another aim.

## What Breaks and What Is Left

- **Underneath** (within 45 degrees of the fall): every branch breaks into sticks and leaves. Settled.
- **On top and at the sides:** branches stay on the log. A side branch whose tip lands inside a solid block breaks as well.
- **The log** lies flat where the tree came down, solid, until somebody deals with it: chopped to pieces with an axe, or worked up. Broken branches drop as sticks, eight to a log. All of it together is as much as chopping gives.
- **A bad fall** costs only the place: it may land on a fence, a pond or a friend. No block breaks.
- **The ground:** no stump is left, and the soil becomes ordinary dirt again, as now.
- **Half done:** a notched or half-sawn tree stands until somebody goes on with it. It never falls by itself. Chopped the ordinary way it falls as today, and the work on it is over.
- **Ordinary chopping** stays as it is.

## The Log on the Ground

Sneak and right-click it with an axe, as with the tree. It is held and cut in the world, and a cut let be waits for whoever goes on.

1. **Limbing.** Hold on a branch until it drops, then go on along the log in the same hold. All branches come off before the stem is cut.
2. **Cutting to length.** Hold on the stem where it should come in two, at whole blocks. Each length is a log of its own.
3. **Splitting.** The same hold with a felling wedge in the other hand splits the whole length along its grain into staves, and the wood left over drops. What a stave is, a file of the pack names.

**How it was felled decides how good its wood is,** never how much there is: plain, sound or clear, by the hinge and the notch ([grades by craft](grades-by-craft.md#felled-log)). The grade stays with every length, log and stave.

[How it is built](../../../suite/pollard/docs/felled-log.md).

## What It Uses and What Is Missing

**Uses:** Stint's record, sessions, traced strokes and even wedges; Heddle's target kinds, picks, props and drawings; Dynamic Trees' own fall and drops.

**Pollard brings:** a tree as a target, the lean, the branch rule, an outcome that fells a tree a given way, the plumb line and the strip on the ground.

**Missing:**

1. Stint's carving on a standing tree. It works only on its own workpiece, so the notch is two traced strokes with the cut drawn dark, not chips taken out.
2. One held step for all crafts. Pollard's back cut is its own, as [tillering a bow](bows-by-the-bend.md) is. If the two come out alike, Stint may take them over.
3. Moving a length by hand (question 7).

## Smallest Version First

**The rules and a command,** then **the three acts with the plumb line and the strip**, then **the log on the ground**, then **the trees drawn tilted**: all [built](../../../suite/pollard/docs/index.md). Test clients have shown all four; no player has tried them yet.

## Tests Without the Author

- **Rules (JUnit):** the same place gives the same lean, all directions come equally often, every row of the tables above at its edges, and which branches break for all four falls.
- **Two scripted fellers:** one reads the lean and wedges, one does not. Each must land near its share above.
- **Server rows** with Dynamic Trees: a grown tree felled each of four ways, a thick trunk, a tree changed while half cut, two players in turn, and as much wood as chopping gives.
- **Frame time** of a forest, with and without the tilt.

**Only the author can judge:** whether the tilt can be seen and looks right, and whether the creak comes in time.

## Sounds and Art Needed

- **Models** (`suite/pollard/src/main/resources/assets/pollard/models/item/`): `plumb_line.json`, `felling_wedge.json`, with textures of the same names.
- **Sounds** (`suite/pollard/src/main/resources/assets/pollard/sounds/`): `chop.ogg`, `saw.ogg`, `creak.ogg`, `wedge.ogg`.
- **Stand-ins:** the game's string and stick models; `minecraft:item.axe.strip`, `minecraft:block.wood.hit`, `minecraft:item.crossbow.loading_middle`, `minecraft:block.lantern.hit`. Dynamic Trees brings the fall's own sounds.

## Questions for the Author

1. **Four ways to fall, or any angle?** Default: four. Any angle would need a fall of our own in place of Dynamic Trees', and the branch rule and the felled log would have to work at every angle.
2. **Which tool saws?** Default: the axe in hand, so one tool does it all. A saw of its own would be one more thing to make and carry.
3. **What do badly driven wedges cost?** Default: nothing but the ring that says so. They could split and be lost, or let the tree slip round to its lean.
4. **Do the wedges come back?** Default: yes, all of them, when the tree falls.
5. **Does ordinary chopping stay for big trees?** Default: yes. If big trees may only be felled by hand, their trunks need a guard against axes, saws and machines.
6. **How long does a log lie?** Default: until somebody works on it. It could rot away after some days, so a forest does not fill up with them.
7. **How is a length moved?** Not built. Suggestion: a length of 1 or 2 blocks goes on the shoulder and slows whoever carries it, and a longer one is dragged.
8. **Do cut branches give all their wood?** Default: yes, while the ones that broke in the fall give sticks. So a fall that spares the branches pays.
