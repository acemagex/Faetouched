---
title: "Heddle Input Claims"
summary: "Band-ordered input claims over block/entity places and kinds so stints (band 20) override spells (band 10) without cross-mod coupling."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/claim/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# Input claims: who takes a player's press

Since 0.11.0. When two mods would act on the same press (a stint's vein and a spell's staff), one must step aside. The author's rule (2026-12-12): "I think stint's should take priority over spell, for player inputs. Miscasting a spell when aiming at a garden or vein is much more problematic than the unlikely scenario where you need to cast a spell at the same spot as a garden or stint spot." Heddle keeps one table of the places that take a player's input, so a mod asks the table and never names the mod that claimed.

## Claiming

A **place** (on the server thread; sent to every player in that dimension):

```java
InputClaim claim = HeddleApi.inputClaims().claim(new InputClaimRequest(
        ResourceLocation.fromNamespaceAndPath("mymod", "plot"), level,
        new ClaimPlace.Box(plotBox), InputClaims.STINT_BAND, Set.of(PickButton.ATTACK, PickButton.USE)));
claim.move(new ClaimPlace.Blocks(membersNow));   // the place changes: one change sent
claim.stop();                                     // the place takes input no longer
```

| Place | Limit |
|---|---|
| `ClaimPlace.Blocks(positions)` | 1 to 4,096 positions |
| `ClaimPlace.Box(box)` | at most a watch's volume (64 x 16 x 64 positions), within the build height; any side up to the level's height, so a held zone up to 64 tall with its air above fits |
| `ClaimPlace.OfEntity(uuid)` | an entity, in the claim's dimension |

A **kind** (every block of these blocks, every entity of these types, in every dimension; one set per owner, a later call replaces it, empty sets clear it; on a running server's thread; sent to every player):

```java
HeddleApi.inputClaims().claimKinds(new KindClaim(ResourceLocation.fromNamespaceAndPath("mymod", "veins"),
        InputClaims.STINT_BAND, Set.of(PickButton.USE), spec.claimBlocks(), spec.claimEntities()));
```

`TargetSpec.claimBlocks()` and `claimEntities()` answer what a target spec could be started from (Heddle's `block_blob` and `entity` kinds answer; a zone answers nothing, since it is claimed once staked). Read them with tags bound: on `ServerStartedEvent`, and after each `/reload` (`OnDatapackSyncEvent` with no player). A kind claim of more than 64 blocks, or naming an entity type whose category is not `MISC` (creatures, villagers, golems), is logged once: it keeps spells off much of what a player stands near.

**Bands** are [activities.md](activities.md)'s: a stint claims in 20 (`InputClaims.STINT_BAND`), a spell asks from 10 (`InputClaims.SPELL_BAND`). Where several claims take the button at one place, the highest band answers; a tie goes to the claim made first.

**Not saved:** claims end when their level unloads and when the server stops. Claim again when your server starts, for every place you still hold (a stint's records), as you watch your zones again.

## Asking

```java
Optional<ClaimedInput> c = HeddleApi.inputClaims().under(player, PickButton.USE);        // the crosshair, within reach
Optional<ClaimedInput> d = HeddleApi.inputClaims().atHit(player, myAimRayHit, PickButton.USE); // your own ray, within reach only
if (c.isPresent() && c.get().outranks(InputClaims.SPELL_BAND)) return InteractionResultHolder.pass(stack);
```

- `under(player, button)` asks about the block or entity under the player's crosshair, within reach, as the game picks it. On a client it answers for the local player only, from the frame's crosshair, and a scene's pick volume under the crosshair now that takes that button (the hovered one, or since 0.18.2 one behind it) answers too (source `SCENE`; the picker takes that press whatever asks). On the server it picks from the server's view of the player's look; the use message carries the client's look, so the two differ only by the player's position within a tick.
- `atHit(player, hit, button)` asks about what your own ray hit, only within the player's reach: a bolt aimed at a far vein is never refused.
- `at(level, pos, button)` and `at(entity, button)` ask at any distance.
- `outranks(band)` is strict: an equal band does not outrank.
- A side answers from its own table: the server from the claims made, a client from what it was sent (its own dimension only). Which side is told by the level, never the dist, so in single-player the two tables stay apart.

Read `ClaimedInput.owner()` only for logs; never name the mod that claimed.

## Who claims and who asks

| Mod | Claims | Asks |
|---|---|---|
| Stint (0.3.1, B-168) | kinds: the blocks its target files start from, band 20, use, and no entity types (the author's choice, 2026-12-12: a creature is claimed only while a stint runs on it, so a staff still casts at every other cow); places: each record in play, in its record file and not released (its blocks, its zone and the air above, or its entity), band 20, attack and use; a released record claims nothing | nothing |
| Cantrip | nothing | the staff's item use, and a workshop's recharge site, ask `under(player, USE)` and answer "pass" when claimed above 10, so the click goes on to Heddle's unused right-click and a stint starts; a direct key asks `atHit(player, hit, USE)` and casts nothing when claimed above 10 |
| Knack | nothing | (it steps aside at the unused right-click by its listener order) |

## Sent forms

`heddle:input_claims` (a dimension's claims, the whole set on login, a change of dimension and every respawn, else the changes since the last tick, by claim id) and `heddle:input_kinds` (every owner's kinds, whole, by registry IDs), both to the client. `ClaimPlace` is sent with a type byte; it has no stored form.
