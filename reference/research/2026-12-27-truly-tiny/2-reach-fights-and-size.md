---
title: "Truly tiny 2: reach, fights and changing size"
summary: What a 1/16 body reaches, how it is hit and hits, and what happens when it grows, dies, logs out or crosses a portal.
kind: reference
status: active
updated: 2026-12-28
---

# Truly Tiny 2: Reach, Fights and Changing Size

Part of [Truly tiny](README.md), which explains the marks [C], [P], [W], [G]. Files are in the game's `net/minecraft/` (NeoForge 21.1.265).

## 3. Reaching

| Point | Today at 1/16, and what breaks | How to adapt | Work | May stay as it is? |
|---|---|---|---|---|
| Aiming | From the eyes, 0.10 above the floor, with the full reach of 4.5 blocks (3 for creatures) [C `Player.java:231, 2212-2231`]. That is 72 tiny blocks. The top of any real block is out of sight from the floor | `block_interaction_range` and `entity_interaction_range`. Every suite mod reads these two, so one change covers claims, picking and world actions; Better Combat and the beginning of a Trellis garden need a mend of their own ([5](5-rest-of-the-pack.md), [4](4-suite-systems.md)) [C, Heddle's `InputClaimsImpl`, `Picker`, `PlayerActionsImpl`]. **Pick: 1 block**: the foot of a door yes, a button at eye height only after a climb | small | yes at first |
| Mining real blocks | Full speed: an 11 cm digger fells a cliff | `block_break_speed` down, or no breaking of real blocks while tiny (NeoForge's `BreakSpeed` event). **Pick: none at first**, so nobody wrecks a big house by mistake | small | no |
| Placing real blocks | Works. You place a cube 27 times your width, and may shut yourself in | Refuse while tiny; the hand places tiny blocks | small | no |
| Items on the ground | A dropped item is a 0.25 cube, over twice your height, drawn full size. The pickup box is your body plus **1 block to each side** and half a block up and down [C `Player.java:563`], so things fly to you from 27 body widths away | Smaller pickup box by one patch. As play: big items are *carried* overhead, one at a time, which suits the diegetic rule; Pollard's log carrying is the pattern | small; medium for carrying | yes at first |
| Dropping, throwing | Dropped items start 0.3 below the eyes, so 0.2 **inside the floor** [C `Player.java:716`]; thrown things and arrows 0.1 below, at the floor [C `ThrowableProjectile.java:21`, `AbstractArrow.java:115`] | Lift the start in the spawn event | small | no |
| Containers | Opening works within reach plus 4 [C `Container.java:91`]. A chest gives a menu of full-size things | Allow with a size rule: tiny containers for tiny players, real chests closed or "you can crawl in" later. The inventory itself stays | small | yes |
| Doors, levers, buttons | Work by aim. **A closed door has no gap**; the block has only open and closed | A gap or a cat-flap is built from tiny cells. Dropping reach to 1 decides which handles are in range | none | yes |
| Pressure plates | They test for a body in the box, so 11 cm of player presses one. Farmland isn't trampled [C NeoForge `canTrample`] | Too light: ignore bodies below a size | small | yes |
| Beds | The sleeping box is a fixed size [C `LivingEntity.java:3345`], and the camera moves 0.3 | Full-size beds refuse; a tiny bed is its own thing ([tiny blocks](3-tiny-blocks.md)) | small | off |

## 4. Being Hit and Hitting

| Point | Today at 1/16, and what breaks | How to adapt | Work | May stay? |
|---|---|---|---|---|
| Damage | None of it knows size: a zombie takes 3 of 20 health from you, and your sword takes the same from the zombie | A share by the ratio of sizes, in `LivingIncomingDamageEvent`. Tiny against tiny stays as normal | small | yes, if monsters ignore you |
| Knockback | Fixed push, up to 0.4 upward: 16 times as far in body lengths. The Leshy's throw (1.8) sends you across the map in body terms | Times the victim's size to some power, in `LivingKnockBackEvent` | small | no |
| Being noticed by ordinary mobs | At full range; size isn't asked [C `getVisibilityPercent`] | NeoForge's `LivingVisibilityEvent` takes a factor. At 1/16 of the range a zombie sees you at 2 blocks | small | no |
| Being reached by them | A melee box is 0.83 wider than the mob and reaches the floor [C `Mob.java:1439`], so they hit | none. A miss chance by size is a design choice | none | yes |
| Trampling | None. Bodies push each other by a fixed 0.05 | A stomp rule: a walker over 4 times your size whose foot lands on you hurts. A real danger with little code | small | yes at first |
| Leshy, hounds | Sense by distance alone, through walls: 30 blocks, 10 if you crouch, 5 if you crouch behind them [C Instinct `world/Senses.java:173-190`]. Bites and grabs connect when level; a victim more than 0.11 below their feet is **missed** [C `world/Tasks.java:580-595`]. The grab works at any size | Sense by size and sight, let them reach downward, scale the throw. Or let them ignore tiny players first. See [the systems page](4-suite-systems.md) | small | off at first |
| You hit big things | Works | A tiny blow does little by the ratio rule | none | yes |
| Big players hit you | The crosshair needs your true box: 0.0375 wide, about 10 screen pixels at 3 blocks [W]. A Better Combat weapon sweeps a box instead and hits you easily [C `TargetFinder`] | none | none | yes |
| Arrows and bolts hit you | Every shot grows its target by 0.3 [C `ProjectileUtil.java:22`], so you count as 0.64 wide | Margin times size, one patch | small | yes |
| Your own shots | A full-size arrow at full damage from an 11 cm archer, starting in the floor | Off at first; later a tiny arrow | medium | off |
| Drowning, burning, hunger, potions | Same as full size | none. One layer of heavy gas drowns you whole, see Effluvia | none | yes |

**The simplest safe start:** while tiny, monsters don't notice you, you take normal damage from what does reach you, and real blocks and bows are out of use. Danger comes from things made for it (a cat, a spider, a stream). Then switch rules on one by one.

## 5. Becoming Tiny and Big Again

| Point | Today, and what breaks | How to adapt | Work |
|---|---|---|---|
| The change itself | Setting the attribute resizes the box the same tick, and the eyes follow within a quarter of a second [C `Camera.java:76`]; the server sends it to everybody [C `LivingEntity.java:2513`] | Glide over about a second: the size in small steps, or only the camera. Sound and light by Heddle. **Every step re-sizes the box**, so steps must be few | small |
| **No room to grow** | The game doesn't check for players. If not even the crawling pose fits, it leaves the pose and you suffocate in the wall [C `Player.updatePlayerPose`, `refreshDimensions`] | Before growing, test the full box; else search the nearest free spot within 2 blocks, on your side of the walls; else the last place where a full-size body fitted; else refuse, with a visible reason (the light gutters) ([the spec](9-spec-a-body-that-works.md)) | medium |
| Where it may happen | Anywhere | Anywhere from the start (the author, 2026-12-28): [what that asks for](8-anywhere.md) | - |
| Several players of different size | Each has its own attribute, so it works. Pushing is fixed, and a tiny player can stand on a big one's block but not on the player | Riding a friend's shoulder is an easy later wish: the game's passengers already place a scaled rider [C `LivingEntity.java:3654`] | none |
| Logging out | Lasting modifiers are saved with the player [C] | On joining, check that the place still allows tiny and that there is room | small |
| Death, and coming back from the End | A new body is made and **only base values are copied** [C `ServerPlayer.restoreFrom`, `assignBaseValues`]: every modifier is lost, so you come back big, possibly inside a tiny home | Keep the state in our own saved data and set it again at `PlayerEvent.Clone` and on respawn. **Pick: death makes you big**, at a real bed; a tiny bed keeps you tiny | small |
| Nether and other portals | The body is kept, so the size stays | The room check on arrival | small |
| Immersive Portals | A portal may scale you too, with a modifier of its own, `iportal:scaling`, on the same attribute, saved with the player [C `ScaleUtils`]. Both multiply, and the floor of 1/16 holds. Body, eyes and third-person distance follow. **Reach, speed, step and jump don't**; it only allows a longer arm through an enlarging portal, and multiplies the speed you have at the moment of crossing [C `BlockManipulationServer.canPlayerReach`; the crossing by the sister study] | Our bundle (speed, step, jump, gravity, reach, near plane) is worked out from `getScale()` and renewed when it changes. A fixed "tiny" bundle would leave you slow and weak inside, where you are size 1. **Never let the shrinking end behind such a door:** the portal's times 16 would stay, and you would be a giant in there [the sister study, `ScaleUtils`]. It lasts until you are out | small |
| Qualia | Quales may set the same attribute (three showcase files do) [C]; a doubling quale would half undo tiny | Forbid scale quales on tiny players, or let them stack on purpose | none to small |

**How our code should ask.** One helper in the shared library, "how big is this body", that returns `getScale()`, and one factor per kind of number (length, speed, push, strength). Every mod in the suite asks it. Nothing stores its own copy.

## Who Owns the Body

Vanilla's attributes are enough, so no scaling library is needed. Pehkui would be a second scale beside the game's own and Immersive Portals', and its NeoForge version is a beta from June 2024. Gulliver Unbound does nearly everything on these two pages today, but its rules (eating, grabbing, breath) come with it, and its licence allows no copying. See [other mods](6-other-mods.md).
