---
title: "Dwindle: Growing Back"
summary: "How a player who grows finds room and never ends in a block or behind a wall, what is saved, and what death and other worlds do."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Room.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/body/LevelGround.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/body/Sizes.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/body/Small.java
depends_on:
  - suite/dwindle/docs/body.md
---

# Growing Back

**Growing never fails for anybody alive.** The body changes in one tick, after room was found for it: one that grew over a second could walk under a bed meanwhile. The game's camera glides to the new height by itself.

## Finding Room

**Room** is a place where the standing body to come meets no block and nothing solid, no lava, fire, lit campfire or powder snow, lies inside the world's border and its loaded land, and has a floor or water within one block below. Whom the air carries needs no floor: who flies in creative, who glides on open wings, and who has been in the air for a second and a half without falling, with no wall in reach. So whatever holds them up, a hang glider, a jetpack or a spell, they grow there. Who climbs or falls is not carried.

The search takes the first of these:

| Step | Where | Why it leads through no wall |
|---|---|---|
| 1 | Here, or moved aside by at most half the grown body's width, as little as will do | The grown body still holds the spot it grew from |
| 2 | The nearest place within two blocks, in the middle of a block, that a straight line from the small eyes reaches (its middle, its head or its feet) | It is in sight |
| 3 | The newest place with room | They stood there themselves |
| 4 | Where they shrank | They were big there |
| 5 | Where they would wake after a death: bed, anchor or the world's spawn, or the first room above it. An anchor keeps its charge. If no height there will do, as outside the world's border, the first place with a floor above the world's spawn | |

For 3 to 5 the land is loaded first, since the game calls solid rock free where nothing is loaded. If something forbids the way to another world, the next step counts, and after the last one the first room above them in their own.

A ride ends before the search, and so does sleep. Afterwards speed and fall are nothing; open wings stay open, and take up speed again by themselves. **Whom steps 3 to 5 moved** reads which of them it was: where there last was room, or where they would wake.

**The newest place with room** is looked for once a second while a small player stands on the ground, by step 1 with a coarser grid.

**Grown by something else.** If Dwindle made a player small, and their size grows by another cause where there is no room, the same search moves them in that tick. On a ride, and after joining on one, the look comes once they are off it. A player whom Dwindle never made small is left alone.

**Buried while tiny.** Who is in a block for four ticks is lifted out as small as they are: the nearest free spot beside it or on top of it, within two blocks up and less than one aside, so never through a whole block, though behind a door that closed on them it may be. Else the places 3 to 5 above.

## Shrinking

Refused while riding, asleep, dead or a spectator. The place where a player shrinks is kept; making them smaller still doesn't change it. A command to a larger size that is still small is growing, and looks for room.

After each change, and as they join, a player's own computer is told the attributes first and then where they stand. It takes over the new box before its next step, and its speed ends.

## What Is Saved

Heddle's player data `dwindle:small`, form 1: `{ size, newest: { dimension, at }, shrank: { dimension, at } }`. `size` is Dwindle's own part, whatever else acts on the player. The modifiers themselves are never saved, so without the mod everybody is as big as ever, wherever they stand.

| Moment | What happens |
|---|---|
| Joining | The size is set from the state, and the player is stood at their own saved spot. If something is in the way there by now, even of crawling, the search finds room for them as they are; a spectator stays |
| Death | The state is empty and they wake big. The game looked for the place with the small body, so Dwindle looks again: if there is no room, the first above it. With `stay_tiny_after_death` they wake as small, without the two places |
| Back from the End | A new body: the state comes with it, and the size is set again |
| The Nether, other ways between worlds | The same body, nothing changes. Growing may lead back to a place in another world |
