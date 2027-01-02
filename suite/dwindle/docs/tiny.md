---
title: "Dwindle: Among the Large"
summary: "Life while tiny: the way in and back, what is refused and how one sees it, who doesn't notice, why nobody larger is harmed, and mended lengths."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/tiny/**
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/net/GrowMessage.java
  - suite/dwindle/src/main/resources/data/dwindle/tags/**
depends_on:
  - suite/heddle/docs/body-size.md
  - suite/dwindle/docs/growing.md
---

# Among the Large

**Tiny** is a size of a quarter or less, whatever made it so ([`SmallBodies.TINY`](../../heddle/docs/body-size.md#between-the-tiny-and-the-large)). Everything here holds for tiny players in every game mode, and stops the moment they have grown.

## In and Back

| | How |
|---|---|
| **In** | Drinking or eating anything in the item tag `dwindle:makes_tiny`. In it stands `dwindle:draught`, the Dwindling Draught: a stand-in with one of the game's own pictures and no recipe, in the creative tab for food. A pack puts its own item in the tag |
| **Back** | The key **Grow Back** (Home, in the game's list of controls), or `/dwindle grow`, which anybody may type for themselves. No item, no cost, wherever they are and whatever they do: [room is always found](growing.md) |

Who shrinks, and who joins while tiny, is told both in the chat. The draught is not used up by somebody who is tiny already or riding: they read why. Who sits down while drinking puts it down and keeps it.

## Refused While Tiny

Tiny blocks are [theirs to set down and take up](tiny-hands.md), and plain full blocks [theirs to carve](tiny-carving.md). The rest is refused, each with words over the hotbar that name the key to grow back, and a dull knock; at most one sign in a second and a half.

| Refused | What one sees | How |
|---|---|---|
| Breaking real blocks, but for [carving](tiny-carving.md) | In survival no cracks appear, and the sign comes after a third of a second of holding the button. In creative the click does nothing | The digging speed is 0; in creative the click is cancelled |
| Breaking boats, minecarts, paintings, item frames, armor stands, end crystals | The blow does nothing | `AttackEntityEvent` |
| Stripping, tilling, making paths | The tool does nothing | `BlockToolModificationEvent` |
| Placing blocks that [can't stand there tiny](tiny-hands.md#what-can-be-set-down), lily pads, buckets, boats, armor stands, paintings, fire | Nothing is placed or used up | The item's own use on a block, after the block had its turn. What is laid from afar: `RightClickItem` |
| Bows, crossbows, tridents, whatever is thrown, pearls, fishing rods | They can't be drawn or thrown, but for a rocket on open wings, which pulls a tiny glider along. A bow drawn before is let down, a line in the water is gone | `RightClickItem`, by the item's kind |
| Beds | "Too small to sleep here" | `CanPlayerSleepEvent` |
| Clicks that end in a blast: a bed or a charged respawn anchor in the wrong world, TNT and a flame | Nothing goes off | `UseItemOnBlockEvent`, before the block has its turn, since the game names nobody for that blast |
| Items in the tag `dwindle:not_while_tiny` | "Too small to use that" | For a pack's own: boats, building tools |
| Carrying logs (Pollard), calling summons (Cantrip) | Each says so in its own words | One line in each mod |

**Summons called before shrinking leave** as they shrink (Cantrip), or one could hide unnoticed while they fight.

**What stays open:** wings and flight in creative, at [a pace of their own](body.md#the-numbers); doors, levers, chests and everything else a block does by itself; eating, also what could be planted; and work that the suite offers, such as a forge, a tree being felled or a garden. A click on a block in survival is never cancelled, since a stroke on an anvil is one.

**The last word** has a touch guard of Heddle's, `dwindle:not_while_tiny`: it hears of blocks that other mods break or place in a player's name, past every click. It lets through what a mod of the suite asks for by name, and blocks in the tag `dwindle:light_enough`, which hold work pieces that are lifted by hand. A mod that sets blocks without NeoForge's events is not heard, and needs a patch of its own.

## Nobody Notices

A creature passes a tiny player over unless it is tiny itself or stands in the entity type tag `heddle:notices_tiny`, which is empty. So a pack makes a hunter by one line of data.

- **It can't see them** (`LivingVisibilityEvent`), can't be set on them (`LivingChangeTargetEvent`), and an enderman doesn't mind their look.
- **It forgets them.** Every ten ticks all within 64 blocks lose a tiny player as their target, their grudge or their last attacker. So one who shrinks in the middle of a chase is let go within half a second.
- **Two bosses ask nobody whom they shoot at.** The side heads of a wither lose a tiny target with the rest. The dragon is sent back to its rounds in the tick it sets out to spit at one.
- **Struck or not,** since a tiny blow comes to nothing.
- **Instinct's creatures** ask the same question in their own senses.

**Known:** a creature looks for the nearest player first and is then refused, so within two blocks of a tiny player it may miss a full-size one until they part. What hurts by its touch alone still does: a slime they walk into, a cactus, a cloud of dragon's breath. If the dragon chose somebody who then shrinks, and another player is nearer to its fountain, it spits at them once more.

## No Harm to the Large

Nothing that comes from a tiny player harms, pushes, burns or angers a living body that isn't tiny: a blow, whatever else names them as its cause, a blast's push, a bad potion effect. Good effects count. A cloud of a potion counts as whoever threw it.

**A full-size player feels a snowball:** the sound of a hit, a tilt of the view, a small push, no damage, at most twice a second, whatever hit them. A creature feels nothing, and those near hear that the blow did nothing.

Among the tiny every blow is as ever, but a sword doesn't sweep and a mace makes no smash: both would push the large who stand near.

## Lengths That Were Too Long

| What | Now |
|---|---|
| **Buried:** sand falls on them, a piston pushes a wall over them | After four ticks inside a block they are lifted out, still tiny: to the nearest free spot beside it or on top, else to [a place that is known](growing.md) |
| **Pushed out of a block they touch,** a fixed 0.1 a tick | By their size |
| **Things on the ground** fly to them from a block away, and so do experience orbs | Only what lies within 0.15 blocks |
| **A berry bush pricks and a web holds** in all of its block | Only where its two crossed planes are drawn. The block tag `dwindle:crossed` names them |
| **Drowning in a puddle:** the thinnest water covers their eyes | They breathe while the surface is less than 0.2 blocks above them |
| **Bubble columns** | Pull by the pace of a small swimmer |
| **Flying into a wall** hurts by the speed that is lost | By the share that a fall has: as shipped, not at all |
| **A ladder** is a whole block of thin air | They climb [what they touch](climbing.md), and rough walls too |
| **What they throw or drop** would begin inside the ground | It begins just above it |
| **Aiming:** grass and flowers around the eyes stop every look | A plant without a body that the eyes are in is looked through |
| **Gas:** a thin layer counts for its whole block | Effluvia asks where the body is, for everybody small |
