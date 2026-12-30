# Tiny places: every system of the pack, and other mods (2026-12-27)

**Shelved by the author on 2026-12-28,** in favour of [true shrinking](2026-12-27-truly-tiny/README.md); kept as a study ([the decision](2026-12-27-tiny-places-behind-doors.md)).

Part of [Tiny places behind doors](2026-12-27-tiny-places-behind-doors.md). Each system was looked at alone, in its code: does it work inside such a place, and what happens at and through the door? Nothing was run. **Read** means read in code, **page** on a web page or in an issue, **reasoned** worked out from what was read, **unknown** open. Paths are under `suite/<mod>/src/main/java/dev/acemagex/<mod>/`. "IP" is Immersive Portals 6.0.7.

"Crossing" was worked out for a doorway grown to scale 1. In the design as it stood when shelved the player shrinks and passes a portal at scale 16, which gives them their size back, so what they carry and what runs on them crosses in the same way. **Two things differ:** whatever flies or moves through is 16 times as fast inside, and before the hole every system meets a player of 1/16 ([the other study](2026-12-27-truly-tiny/4-suite-systems.md)). "Looking in" means the hole at scale 16.

## In short

1. **Inside, every system works at its ordinary size.** The room is an ordinary dimension of ordinary blocks. Nothing needs scaling.
2. **At a crossing** three things need a mend: Heddle's cues, Cantrip's summons, and the memory of Instinct's creatures.
3. **Spells are the weak spot.** By the code, Photon's effects are drawn nowhere while Immersive Portals is installed: a fault of the pack today, [with or without tiny places](#photon-is-dark-beside-immersive-portals). And no effect is seen through the hole until [three things](#spells-seen-through-a-door) are mended.
4. **No spell, gas or creature of ours goes through a portal by itself.** For a dungeon behind a door that is mostly welcome.

## The systems

| System | Inside | At a crossing | Looking in through the hole | To do |
|---|---|---|---|---|
| **Heddle** | Works | **Mend:** cues and outlines are cleared only at a respawn or logout (`client/HeddleClient.java`), and a crossing is neither. They carry no dimension, so they can show at the same coordinates on the other side | Cues, outlines and picking are skipped, as meant. Scenes are drawn, but only up to 32 blocks from the camera: 2 blocks from the hole (`client/SceneDraw.java`) | The client must notice its own change of world and clear them (our crossing event is posted on the server only); measure the distance through the portal |
| **Heddle's effects** | Works | Running effects end when the level changes (`client/EffectPlayer.java`) | **Mend:** see [below](#spells-seen-through-a-door) | Wrap the message with its dimension; keep runs for each level |
| **Cantrip** | Works | Held spells end. **Summons are dismissed** when they or their owner change dimension (`world/Worlds.java`, `world/World.java`). Statuses stay | A bolt that crosses ends at once (`world/SpellBolt.java`: `landed` isn't saved). Aim, beams and areas stop at the door | Author's choice: do summons come along? |
| **Photon effects** | **Not drawn at all beside IP,** by the code, anywhere in the pack | The same | The same. Its glow and lights with a second world in the picture: **unknown** | **Mend first,** see [below](#photon-is-dark-beside-immersive-portals) |
| **Stint** | Works | Ends the stint cleanly since Fixes 1.26.0 (`run/Sessions.java`). Tested at scale 1 | Guarded (`client/OwnView.java`) | Nothing |
| **Qualia** | Works. Rules that ask for sky light read 0 | State leaves and comes back with its holder (`effect/Effects.java`) | Nothing to see | Nothing |
| **Effluvia** | Works. One cell is one block, so fog in a room looks 1/16 as coarse from outside. No sky and no day, so glimmermist never fades there (`world/WorldSurroundings.java`) | **Gas doesn't pass.** The portal is no block, and gas goes through its plane into what lies behind | Drawing through the hole: **unknown** | Solid blocks behind the inner door. Later a "gas passes this door" rule |
| **Helve** | Works | Works | Its aim box doesn't ask for the dimension, so it can show in the view (`client/WordsDraw.java`) | One line |
| **Haft and Helm** | Works | Works: benches know their dimension | Nothing | Nothing |
| **Hand and Hearth** | Works. A place left alone is caught up by the game's clock at the next visit (`host/HostEntity.java`) | Works | Nothing | Nothing |
| **Anneal** | Works, heat goes by the game's clock | Works | Nothing | Nothing |
| **Trellis** | Works, asks for no sky or season | Needs the crossing event, which is there | Nothing | Nothing |
| **Pollard** | Felling works. Whether Dynamic Trees grow without sky light: **unknown** | Works | Nothing | Grown trees come with the template |
| **Lode** | Lays veins in any dimension whose biome is listed (`gen/Generator.java`) | None | None | A biome outside `#minecraft:is_overworld` |
| **Nock** | Works | At scale 1 an arrow should keep its speed. Through a portal at 16 it would be 16 times as fast | Arrows drawn, **not tried** | A test row |
| **Instinct** | Works. Large bodies are slow to find a way ([giants](2026-12-27-tiny-places-rooms.md#5-giants-inside)) | A creature keeps its mind but **forgets home, land and places** (`world/Life.java`). It never looks for a way through a door, and a target in another dimension counts as gone | Drawn like any mob | At first they stay on their side. Later a "door" as a kind of move |
| **Tendon** | Works | Works | Works: it goes by the world being drawn | A size setting for models built large |
| **Knack** | Probably works | What runs is kept (`run/Kinds.java`). Which behaviours remember a block: **unknown** | Nothing | Read each behaviour |
| **Cotter**, **Gobo** | Work | None | Nothing | Nothing |
| **Snag** | Works | Reported as "came into" the dimension (`client/SnagClient.java`) | Nothing | A line naming the place helps bug reports |

### Other mods of the pack

| System | Finding |
|---|---|
| **Create** | Machines work inside while a player is there or looks in, and stand still otherwise, as anywhere without a chunk loader. A belt, shaft or pipe can't cross. Trains cross only at blocks registered for it (read: `PortalTrackProvider`). A contraption half through is drawn whole on both sides |
| **Flywheel** | Our fix covers portals at scale 1. A scaled view: unknown |
| **Sound** | A sound in the room is heard outside from the hole, but as far in blocks as inside and at normal pitch (read: IP's `CrossPortalSound`). A fight in a mouse hole sounds full size. **Making it small** (quieter, higher) is a cheap touch with great effect: a hook of ours on that call. Sound Physics then treats it as a sound at the hole (reasoned) |
| **JourneyMap** | Maps each dimension apart. All plots share one map, a kilometre apart. The mod knows a permission for surface mapping in each dimension (read: `PermissionProperties`), so mapping can probably be switched off there. Advised |
| **GraveStone** | Puts the grave at the place of death or above it, inside the build height (read: `GraveUtils`). Works |
| **Easy NPC** | An NPC in a room is an ordinary NPC. Nothing special found |
| **Better Combat, ordinary fighting** | Works. Not through the door, as `interactable` is off |
| **Waystones, ender pearls, `/home`** | Leave the room without the door. The way out kept with the player must be cleared then. Compact Machines had this bug ([604](https://github.com/CompactMods/CompactMachines/issues/604), page) |
| **Distant Horizons** | Draws nothing through portals. It would keep far land for the new dimension too: switch it off there |

### Photon is dark beside Immersive Portals

Found on the way, and not a matter of tiny places only.

- Photon hands its effects to the game as particles that name **no world** (`FXObject`: `super(null, 0, 0, 0)`), and keeps the world in a field of its own.
- IP asks each particle for its world before it moves and before it is drawn, and skips all that don't name the one being shown (`MixinParticleEngine`, `RenderStates.shouldRenderParticle`). No world is never that one.
- Both were checked in the installed jars (Photon 2.2.14, IP 6.0.7), and nothing in our fixes touches it. IP's tracker holds the same report, open: "the photon will not run", and all is well without IP ([75](https://github.com/iPortalTeam/ImmersivePortalsModForNeo/issues/75), page).
- Our proofs of Photon ran without IP, and its page lists the two together [as not tried](2026-12-25-photon-backbone.md).

So the looks of our spells that are made with Photon should be missing in the author's game now. **Not seen in the game yet:** one short client start with both mods settles it. The mend is a small one for Faetouched Fixes: for a Photon effect, IP is told the world that Photon keeps.

### Spells seen through a door

The chain, each part read:

1. Heddle sends an effect to all players who have its chunk (`scene/EffectService.java`, through the game's `chunkMap.getPlayers`).
2. IP replaces that list with *everyone who sees the chunk*, those before a portal included (`MixinChunkMap_C`).
3. IP marks the game's own chunk and entity messages with their dimension. It does not mark other mods' messages.
4. The client starts the effect in the world the player stands in (`client/EffectPlayer.java`: `mc.level`).

So a spell cast in the tiny room isn't seen through the hole, and in an unlucky case shows at the same coordinates outside (reasoned). Effects on an entity are the exception: IP does mark those. They do arrive in the right world, but there `EffectPlayer` ends every running effect whenever the world differs from the last one, so spells inside and outside would cut each other off.

**The mend has three parts,** beside Photon's own above:

1. The message names its dimension, as Helve's already do (`surface/SurfaceMessages.java`), or goes through IP's `PacketRedirection`.
2. The client keeps running effects for each world.
3. Heddle's ordinary particles are made past the game's limit: it drops every particle more than 32 blocks from the player's own camera (read: `LevelRenderer.addParticleInternal`), and a plot is always farther away.

This helps every portal in the pack, not only tiny ones.

## Other mods

Read for how they do it. No code or art was taken. A licence matters only if that ever changes.

| Mod | How it does it | What it teaches |
|---|---|---|
| [MiniScaled](https://github.com/iPortalTeam/MiniScaledMod), by IP's author. Fabric, up to 1.20.4, Apache 2.0, no commit since 2024-02 | A box whose inside is a room up to 64 wide, seen and entered through scaled portals. One empty dimension, rooms 512 apart, scales 2 to 64, the player unchanged by default | Nearest to our plan, and proof that it can look right. Record with a generation count. Halves falling speed on entry, no fall damage. Its reports: rooms gone from 6 blocks ([25](https://github.com/iPortalTeam/MiniScaledMod/issues/25)), players outside not seen from inside ([44](https://github.com/iPortalTeam/MiniScaledMod/issues/44)), beds inside ([21](https://github.com/iPortalTeam/MiniScaledMod/issues/21)), slipping into walls when leaving fast ([27](https://github.com/iPortalTeam/MiniScaledMod/issues/27)) |
| [Compact Machines](https://github.com/CompactMods/CompactMachines). NeoForge 1.21.1, MIT, kept up | One dimension, rooms 1,024 apart in a spiral, entered by teleport | The way out is a stack kept with the player, five deep. Whoever is outside any room is put out. Items lost near ceilings ([617](https://github.com/CompactMods/CompactMachines/issues/617)) |
| [Worlds in Glass](https://github.com/freshcoders/worlds-in-glass). NeoForge 1.21.1, MIT, days old | Snow globes with a live miniature outside; a teleport to go in | Closest in feeling. Death inside wakes the player beside the globe. A drawn miniature instead of a portal: a fallback for our view |
| [Dimensional Doors](https://github.com/DimensionalDevelopment/DimDoors). Fabric and NeoForge 1.21.1, GPL 3 | Doors to pockets built from templates, one dimension for each kind | The door remembers the player's way back. Pockets once overwrote each other ([509](https://github.com/DimensionalDevelopment/DimDoors/issues/509)) |
| [Pocket Repose](https://github.com/BennyBoops/PocketRepose). NeoForge 1.21.1, MIT by its page | A suitcase to climb into | Looking for its suitcases each tick took about 37% of the server's time ([38](https://github.com/BennyBoops/PocketRepose/issues/38)): keep a record, never search |
| [Lilliput Unbound](https://github.com/Thiov/lilliput-unbound). NeoForge 1.21.1, all rights reserved, two weeks old | Read by the other study, not here: a hidden world for each size, drawn in place in the normal world with no portal | The same idea as ours without a door. 1/16 is experimental in it, and shaders are not tested |
| [LittleTiles](https://github.com/CreativeMD/LittleTiles). NeoForge 1.21.1, LGPL 3 | True blocks of 1/16 in the normal world | For the other route. It has crashed together with IP |
| TARDIS mods, Dimensional Pockets II | Only their listings were seen | Nothing claimed |

IP's own tracker adds: a large scale box invisible from afar ([880](https://github.com/iPortalTeam/ImmersivePortalsMod/issues/880)), a crash with boxes 32 and larger ([1588](https://github.com/iPortalTeam/ImmersivePortalsMod/issues/1588)), and too short a loading distance through scaled portals ([1108](https://github.com/iPortalTeam/ImmersivePortalsMod/issues/1108), closed). All are for older versions. None was tried here.

**Five lessons**

1. Keep the way out with the player.
2. A door is a view of a saved record, and can be thrown away and made again.
3. Expect everything to get out: falls, beds, pearls, items in walls, mobs. Have a net.
4. Lay the plots far apart from the first day. Moving them later is a migration.
5. Tie loading to somebody looking, never to the door's existence.
