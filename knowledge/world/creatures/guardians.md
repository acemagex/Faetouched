---
title: Territorial Boss Guardians
summary: Author design spec (B-227) for boss and miniboss area guardians — spawn validation, 48-block block-edit lock, depth caps, persistence, and anti-cheese rules.
kind: spec
status: draft
updated: 2026-12-26
relates_to:
  - knowledge/world/creatures/leshy-design.md
  - knowledge/world/creatures/index.md
---

# Territorial Boss Guardians

> **Status: unbuilt ([issue 44](https://github.com/acemagex/Faetouched/issues/44)).** The invariants are the author's calls. The defaults below them are proposals that wait for the author's yes. Every boss and miniboss spec binds to this page.

## Invariants (Author Calls, 2026-12-17)

- **Validated placement, never random pack spawns:** Bosses and minibosses (such as [The Leshy](leshy-design.md)) first select a candidate location matching biome/world conditions, validate that the creature can actually navigate the local terrain, and only then spawn. Never place a guardian where players have already built or spent significant time.
- **Spherical defended territory (default radius ~48 blocks for Leshy):** Wider than aggro sensing (30 blocks), with a clear player message on entering and leaving the territory.
- **Anti-cheese block & machine lock:** While the guardian lives, **no player** may place blocks, break blocks, use buckets, trigger explosions, or operate machines inside the territory. Doors and chests remain usable.
- **Outside-the-ring immunity:** Attacks or projectiles hitting the guardian from *outside* its defended area deal **zero damage**, with a feedback message explaining why.
- **Vertical depth caps:**
  - **Surface guardians:** Protected volume extends only **10–20 blocks below the surface** (initial default: `15`, configurable) so underground mining is not arbitrarily blocked.
  - **Underground guardians:** Protected volume excludes the **top 5 layers of surface blocks**.
  - **What the surface is (author call, 2026-12-26):** the land as it really is, read from its blocks once, as the guardian is placed: no trees, the lowest within 8 blocks. Chosen over asking the world generator because it matches the ground, streams and land raised by structures too. What was built there before counts as land, and nothing built later does. [How it is read](../../../suite/instinct/docs/area.md#the-surface).
- **Guardian tree-felling:** A guardian may fell trees inside its own territory using standard breaking behaviour; felled trees do not auto-replant.
- **Permanent liberation on defeat:** Once the guardian is killed, the territory is unlocked permanently for all players.
- **Chunk persistence & leash:** Unloading chunks stores the guardian's **last standing position** (not merely its home origin). On chunk reload, it respawns at that last valid spot (falling back to home if obstructed) at **full health**. It never leaves its territory, and quickly de-aggros and regenerates whenever no player remains inside.
- **Never out, not even to pursue (author call, 2026-12-26):** a chase past the edge would feel better, but out there players can build and break, and would cheat the fight with it. The chase is given up for that reason, in the author's words "unfortunately that's the reason for that sacrifice". It is no oversight to mend: the edge stops the guardian, whoever it hunts.

## Defaults to Approve or Change

These fill every point the author left open. **All numbers are placeholders to be tuned in play.**

| # | Question | Proposed default |
|---|---|---|
| 1 | When is a place chosen? | **Once, when its land is first explored.** Land explored before guardians exist never gets one. A place is refused if anyone has spent more than 5 minutes in any part of the area |
| 2 | How many? | **At most one in each square of 1,024 blocks**, only where its biome fits (a large forest, for the Leshy). None within 1,000 blocks of world spawn. Two areas never touch |
| 3 | How is the edge shown? | **A message on crossing, and a faint shimmer within 8 blocks of it.** Nothing from far away |
| 4 | What does a refused action feel like? | **A short sound, a spark and a few words**, for a refused block and for a hit from outside |
| 5 | What still works inside? | **Doors, gates, trapdoors, chests, barrels and graves.** Every other block that is used by clicking counts as a machine |
| 6 | What if a player dies there? | **Their grave appears and gives everything back**, while the guardian lives |
| 7 | What if its land is spoiled, and it can stand nowhere? | **The area opens until it can stand again.** An operator command frees an area for good, so no lock outlives its guardian |
| 8 | Do wards keep it away? | **No.** A ward stops ordinary spawns only. Claim raids, when designed, can't take land inside a guardian's area |

**Two more, from Instinct's design:** it heals after 5 seconds with no player in its area, and is whole in 10. Pets don't count as players. A place is also refused if it has spots the guardian can't reach a player on, or pits a player can't climb out of.

## What the Lock Can and Can't Stop

Most of the lock can be built on Heddle's touch guards. Nothing below has been tested for guardians.

| Change | Stopped? | How |
|---|---|---|
| A player breaking or placing | Yes | Heddle asks its guards already |
| Explosions, from inside or outside | Yes | The same: blocks in the area are spared |
| Buckets and machines, by hand | Yes, new work | The click is refused; Heddle does not ask about it today |
| Pistons | Yes, new work | The game has an event that stops them. One outside pushing in must be checked by where its blocks land |
| Lava or water making stone at the edge | Yes | Heddle asks already |
| **Water and lava flowing in** | **No** | The game has no event for it, and the author ruled out changing the server's own code for it (2026-12-11) |
| **Fire spreading in** | **No** | None found in the game's fire code |
| **Dispensers outside** | **No** | They are not asked |
| **Create drills and moving builds** | **No** | A drill breaks blocks with no player, so the game asks nobody |

**Proposed for the holes:** live with them, and undo nothing. The guardian treats a changed block as new land and finds another way. If players use one to cheat in play, that one gets its own fix.

## Notes for the Build

- **Home:** Instinct, which already needs the area's shape for the guardian's routes. The lock, the messages and the creature all ask that one shape.
- **Time spent in a place** is kept by the game for each chunk (`getInhabitedTime`).
- **Graves:** the Gravestone Mod places a grave without asking, and crouching on it returns the items without a player's break. Breaking one by hand would be refused, so the guard lets `gravestone:gravestone` through.
- **The record of a guardian is the truth, not the creature.** It is never saved with the land, so a crash can't leave two or none.
- **Order:** the lock and its messages first, with an area set by command; then choosing places, which needs Instinct's judging of the land.

## Sources

- Defaults: [Instinct's design](../../archive/proposals/state-tree.md), section 7 and its notes on other games; Heddle's [touch guards](../../../suite/heddle/docs/actions-and-guards.md); Minecraft 1.21.1, Create 6.0.10 and Gravestone Mod 1.0.40 source.
- Rescued verbatim from [mobs.md](../../archive/pilot-v1-world/mobs.md) (`## Guardians`, author answers 171A, 172, 173A, 180 on 2026-12-17).
