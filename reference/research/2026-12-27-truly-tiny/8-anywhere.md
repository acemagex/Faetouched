---
title: "Truly tiny 8: anywhere from the start, and the build order"
summary: "Being tiny anywhere: the real dangers, what is refused while tiny, the smallest safe first version, the build order up to a dungeon, and the cost."
kind: reference
status: active
updated: 2026-12-29
---

# Truly Tiny 8: Anywhere From the Start

Part of [Truly tiny](README.md), which explains the marks [C], [P], [W], [G] and holds the author's decisions. Game files are in `net/minecraft/` (NeoForge 21.1.265). Written for a player of 1/16. At 1/32, the size since 2026-12-29, the body is half as long; jump, reach and paces are the same.

**In short**

- **The border is a rule instead of a place:** what isn't mended yet is refused while tiny, and you can always grow back by yourself.
- **The first version has no tiny blocks.** The wide world is the tiny place: your own house and garden, seen from below. The one large piece of work comes after it.
- **Tiny creatures, fights and spells are part of the plan now,** not a wish for later: with the dimension shelved, nothing else would give the dungeons their enemies.
- **The lasting price:** everything new in the pack has to be looked at from 11 cm.

## Real Dangers

A danger costs you your things, your life or your way out. A flaw only looks or feels wrong.

| # | Danger | Why | The answer |
|---|---|---|---|
| 1 | **No way up** | You jump 0.156 block and can't dig, so every step of a full block is a cliff. A hole, a cellar, a hopper or a cauldron holds you for good [W] | Growing back is always in your own hand: no item, no place, no cost. An item could be lost |
| 2 | **No room to grow** | The game never checks for players; you would suffocate in the wall [C `Player.updatePlayerPose`] | Look here, then within 2 blocks where your eye can see, so never through a wall; then the last place where your full-size body fitted; then where you shrank; then your bed. One of them always works |
| 3 | **Something else makes you larger** | Quales, commands and scaled portals change the same size | The room check belongs to the body, not to the spell: it also runs when you grow by another cause |
| 4 | **Buried** | Sand falls on you, a piston pushes you into a wall. In the open the game pushes you out sideways; with four solid sides it can't, you can't dig, and suffocating takes about 10 seconds [W]. That push is 0.1 block a tick at every size, nearly three of your widths: it threw a tiny player off a lift [C `LocalPlayer.moveTowardsClosestSpace`] | You are lifted, still tiny, to the nearest free spot beside or on top of what buried you. The push goes by your size |
| 5 | **Water** | A pond's rim (0.11) is as high as you. The hop out of water is fixed at 0.3 [C `LivingEntity.travel`]: at a quarter of gravity it throws you 2 blocks up, and divided by 6 like the jump it lifts 0.09, **so every pond is a trap** [W]. The thinnest flowing water (0.111) covers your eyes (0.101), so you drown in a puddle [C `Entity.updateFluidOnEyes`]. A pulling bubble column takes 0.03 a tick [C], three times what you can swim against | The hop divided by 4: 0.175. No drowning while the surface is less than 0.2 above your eyes. The column pulls by your size |
| 6 | **Gas** | One thin layer of heavy gas covers you whole, and gas under the ceiling poisons you on the floor [C Effluvia, page 4] | Only the layer you stand in counts. Effluvia is in the pack, so before anybody plays |
| 7 | **Joining the world** | Your own screen learns your size a moment late. Until then your body is full size there and pushes itself out of walls, a tenth of a block each tick [C `LocalPlayer.moveTowardsClosestSpace`] | The server sends the size, then puts you back where you were. It ignores your steps until your computer has confirmed [C `updateAwaitingTeleport`] |
| 8 | **The End, the mod taken out** | A new body copies base values only [C `ServerPlayer.restoreFrom`] | Our own saved state sets the size again. Nothing of ours is saved in the attributes, so without the mod everybody is big. Death makes you big |
| 9 | **Thrown items** | They start 0.2 inside the floor. The game pushes them to the nearest open side, never down [C `Entity.moveTowardsClosestSpace`], so by the code they aren't lost, but may come out sideways | Lift the start. **Never cancel the throw: that destroys the item** [C NeoForge `ItemTossEvent`] |
| 10 | **Unseen and mighty** | If monsters ignore you while your spells stay full size, tiny is the safest way to kill anything in the pack | Nothing to gain: your weapons and spells do full-size creatures no harm at all (the author, question 13) |
| 11 | **Looking through walls** | Ugly in a house; anywhere it also shows caves and other people's chests | The camera draws nearer things while you are tiny, before anybody plays |

Powder snow holds and freezes you as well; growing out of it is the answer, and nobody grows *into* it.

## Who Notices You

**The author's rule, 2026-12-28:** "Monsters that are not designed to notice will not notice, and your spells and weapons are too weak for them to deal damage to full size creatures. There may be creatures like pixies that are full size but smaller, and hunt you for noms when you're small."

- **Unnoticed is the normal case,** for the game's creatures, other mods' and Instinct's. It stays so when you strike one.
- **Some are made to notice.** That is data: one tag for any creature, `heddle:notices_tiny`, Instinct's included. So the author adds hunters as content, without code. Pixies are an example of an idea; none is ordered.
- **No harm means none,** not a small share by the ratio of sizes. Among the tiny, harm stays as it is.
- **Spells do nothing to them at all** (2026-12-29: "Tiny spells don't work on large enemies, period"): no damage, push, slowing or fire. Read as covering those that hunt you too.
- **A full-size player feels a snowball** ("No damage, hit sound, small knockback"), whatever hit them. The game's own snowball is no model: on a player a hit of 0 ends before its sound and its push [C `Player.hurt`]. So the sound and the push are ours.
- **Friends too:** a tiny player's spells do nothing to anyone full size, and what they summoned while big leaves as they shrink ([questions 20 and 22](README.md)).

## What Looked Dangerous, and by the Code Isn't

- **Falling through the world:** a body is moved along its whole path and stops at the first face it meets, however small it is [C `VoxelShape.collideX`].
- **Being built into a wall by a friend:** a block can't be placed where a player stands [C `EntityGetter.isUnobstructed`].
- **Being thrown off the server for flying:** slow falls are allowed for, 16 seconds at a quarter of gravity [C `ServerGamePacketListenerImpl.getMaximumFlyingTicks`].
- **Your grave:** you can't break it, but our settings let you empty it by sneaking in it, at any size [C Gravestone `GraveStoneBlock.entityInside`, `sneak_pickup = true`].
- **Lifts and trains:** Create moves your body along with the machine, whatever its size [C `ContraptionCollider`]. Read only: it gets a look in the first test.

## Not While Tiny

Refused with a sign you can see and hear, from the first version on, until a system gets its turn. Built in step 2; [Dwindle's page](../../../suite/dwindle/docs/tiny.md) says what one sees each time.

| Refused | Why | How |
|---|---|---|
| Digging and placing real blocks, buckets | You would fell a cliff, or set a cube 27 times your width | Three events of NeoForge |
| Bows, crossbows, everything thrown, fishing rods, Nock's arrows | They start in the floor, at full size and strength | One event and a list of items |
| Full-size beds | You lie wrongly. A tiny player who can't sleep holds up everybody's night [C `SleepStatus.update`], so grow first | One event |
| Hang glider, wings | Fixed speeds, drawn too low | The list of items, and a patch for a glider already open; worn wings all glide by the game's own rule, which is ended each tick |
| Wall jump, double jump, faster ladders | Fixed pushes: 0.55 lifts you 5.9 blocks at a quarter of gravity [W] | A small patch each, in Faetouched Fixes |
| Big building tools | Full reach, full blocks | The two Effortless Building mods set blocks themselves and ask no event [C]: a patch each |
| Pollard's carrying, Cantrip's summons | A two-block log on an 11 cm shoulder | One line in each mod |

**Work in the world stays allowed:** veins, sawn logs, the forge, gardens. They are the fun of it.

## The Build Order

| Step | What | Ends with | Work |
|---|---|---|---|
| 1 | **A body that works,** by command only: [the spec](9-spec-a-body-that-works.md) | The author walks ten minutes through a house and garden and sets the pace while walking | 1 medium, 12 small |
| 2 | **Safe anywhere.** *The first version for everybody* | Growing works wherever we try to break it | 1 medium, 10 small |
| 3 | What you meet first, in the order below | It feels right, not only safe | 2 medium, 7 small |
| 4 | **Tiny blocks that stand still,** and the shrink tool | A cottage shrunk to one block, walked through | **1 large,** 1 medium |
| 5 | **Creatures, fights and spells at 1/16** ([page 10](10-tiny-dungeons.md)) | One tiny enemy that hunts you through a tiny room, fairly | **1 medium to large,** 2 medium, 9 small |
| 6 | **The first dungeon:** door, lever, lamp, ladder, chest, a trap, safe from big hands, found in the world | One passage, one hall, one enemy, one person, one chest | 2 medium, 6 small |
| 7 | Building by hand while tiny; towns; hunters made for it; tiny workshops | Each its own piece | open |

Steps 4 and 5 can be worked on side by side: the creatures' map can be tried on real floors before tiny blocks exist. Step 3 may be mixed in anywhere.

**In steps 1 and 2 must be,** piece by piece. All of it is built, but for Better Combat's setting, a file of the pack that waits for the install:

| Step | Must be there | Work |
|---|---|---|
| 1 | Speed, jump, gravity, step, reach and swimming worked out from the size | small |
| 1 | Push in the air and at a sprint jump | small |
| 1 | Fixed pushes: out of water, when hit, by a blast | small |
| 1 | Very slow steps, which the game rounds to nothing and so bends your way | small |
| 1 | The camera's nearest distance; the same number for shaders | 2 small |
| 1 | View from behind, the bob of the view, the width of the view | 3 small |
| 1 | **Room to grow and the last safe place** | **medium** |
| 1 | Saved state; commands; numbers that change while playing | 3 small |
| 2 | Your own way in, and back from anywhere | small |
| 2 | **The list "not while tiny", complete** | **medium** |
| 2 | Monsters don't notice you, struck or not, unless their data says so: the game's, and Instinct's | 2 small |
| 2 | Your weapons and spells do full-size creatures no harm | small |
| 2 | Lifted out when buried | small |
| 2 | Shallow water and bubble columns | small |
| 2 | Gas only in its layer | small |
| 2 | Thrown items start above the floor | small |
| 2 | Aiming past the grass you stand in, everywhere and not only at Trellis | small |
| 2 | Better Combat's setting | small |

## Step 3, by What You Meet First

| When | What you meet | Work |
|---|---|---|
| The first minute | You glide without footsteps: steps by body length, pitch and loudness | small |
| | Things fly to you from 27 body widths away | small |
| | Your name hangs above you in full-size letters | small |
| The first walk | **A fence is a wall, though you see the gaps:** shapes by body size | medium |
| | **A berry bush pricks and a cobweb holds a body's length before you touch it:** test against what is seen | medium |
| | You climb thin air beside a ladder | small |
| | Rivers carry you off: look once, probably keep it | none |
| The first work | Spells, the forge and tools show inside the floor: Cantrip, Anneal, Haft and Helm | 3 small |

**Added by the author on 2026-12-30,** and built first: movement (wings, creative flight, the hang glider, wall and double jump, climbing also on rough walls, bark and curtains), and dust at your size. Then come steps 4 to 6: what you meet once you look behind the skirting board.

## What "Anywhere" Costs Against the First Plan

The first plan let players be tiny only in places made for it.

| | First plan | Anywhere |
|---|---|---|
| Before the first version | **1 large**, 2 medium, about 23 small | **0 large**, 2 medium, 22 small |
| What it holds | A few finished tiny rooms, seen from one place | The whole world from below, no tiny room yet |

It looks cheaper only because the rooms, with their large piece, moved behind the first version. **Work that comes only from "anywhere":**

1. **Four new small mends before the first version:** the fixed pushes, being buried, water, and that a tiny player does full-size creatures no harm.
2. **Two small ones grew to medium:** the room check (a search and remembered places, for every cause of growing) and the list of refusals (complete, since you can carry anything anywhere).
3. **Two medium ones can't be avoided any more:** fences, and hazards by what is seen. In a made house we would simply not have built any.
4. **A lasting one:** a question in the list for new content, "what does a tiny player do here?", with "refused" as a good first answer. This is the true price, and it has no end.

**Won:** something to play sooner, and the large investment only after the author has walked about at that size. **Not known:** how often players get stuck in ways nobody thought of. The one thing that must never fail is growing back, so that is what the tests attack.
