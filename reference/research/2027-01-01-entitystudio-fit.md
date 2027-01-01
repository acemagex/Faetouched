# Entity Studio beside everything we use (2027-01-01)

The author's questions: "Would this be useful for us? Do we have the capacity to integrate our custom systems and add MCP integration?" and "how well we can actually integrate everything we use with entity studio". This page follows [the first reading](2026-12-10-entitystudio.md) of 2026-12-10, which knew one alpha and no code of ours beside it.

**Verdict.** Entity Studio fits us as a **body**: skinned models, blended movement and feet that find the ground, worn by a creature that Instinct goes on driving. It does not fit as an engine: its own AI, way-finding, movement and player body would stay unused or switched off. The way there is a set of small bridges and one builder, and no mixin that stops the game was found. It should not go into the pack yet, because it is an alpha by one developer, it forces a Photon and LDLib2 update that switches off our fix for effects beside portals, and its file formats mostly carry no version. Recommended: one creature in a copy of the pack ([the trial](#the-trial)), and a decision from its figures.

**Nothing of it was installed or run.** All of this is read. Each claim has a mark: **C** read in code, **D** said in its documents, **I** inferred, **?** not known. Every line count for something we would build is an estimate.

**Read:** Entity Studio 21.0.0.5.alpha (`2135267`), Photon 2.2.14, 2.2.15 and 3.0.0 (tag commits `09fef42c`, `ae136575`, `c4738736`), LDLib2 2.2.54.a (`c8e1f65a2`), and from the pack EntityJS 1.5.5, GeckoLib 4.9.6, Immersive Portals 6.0.7, NeoForge 21.1.268 and our own mods. Entity Studio's classes are named from `com/lowdragmc/entitystudio`. No code is copied here.

# 1. System by system

| System | Answer | What it takes, or what it costs |
|---|---|---|
| Instinct: mind, ways, areas, groups | Fits as it is | It never learns that a body is worn |
| Instinct: clips and marks | Small bridge | A client player that reads `instinct:look`, 150 to 250 lines |
| EntityJS and KubeJS: registering, saving, joining late | Fits as it is | One data file per creature |
| GeckoLib: drawing | **Small bridge, needed first** | Without it every creature of ours shows its old model. 40 to 100 lines |
| Tendon | Fits as it is, unused on such a body | Entity Studio has leg, foot and aim solvers of its own |
| Heddle and Cantrip: spells on a bone | Small bridge | Ask the drawn body where a bone is |
| Qualia: tint, glow, looks by quality | Small bridge | Material values set from the look, 80 to 150 lines. The outline glow is lost at first |
| Photon and our portal fix | **Collides** | The newer Photon switches our fix off until it is adapted and seen again |
| Gobo | Fits as it is, after a rebuild | All it overrides is still there in Photon 3.0.0 |
| Dwindle: size | Fits as it is | The body follows `generic.scale` |
| Dwindle: standing on a creature | Large bridge, doubtful | The server has no walking pose |
| Players: playerAnimator, Nock, Helve, Knack | **Collides by default**, fits once switched off | One setting, before anybody's first join |
| Haft and Helm in a creature's hand | Fits as it is | An item renderer on the hand's bone. Worn armour: small bridge |
| Immersive Portals, other dimensions | **Collides** | The body never arrives on the client. 50 to 100 lines in our Fixes, which our own looks need too |
| The castle's door | Not known | Likely drawn; two servers in one game is what it does not expect |
| Iris and shader packs | Fits as it is | Made for, not seen by us |
| Sodium, EntityCulling, Flywheel, Lithium, C2ME | Fits as it is | No collision found |
| Jade, Easy NPC, loot, spawning | Fits as it is | The creature stays the same entity |
| JourneyMap | Not known | Its code may not be read |
| Making the content | **Large bridge** | A converter and a builder, 850 to 1,250 lines together |
| Licences | Fits for a free pack | Photon 2 is non-commercial. Photon 3 is LGPL |

# 2. The reasons

## Instinct

- **The mind goes on untouched (C).** A worn prefab takes flags (`ESMountFlags`). `skin` only hides the host's model. Taking over the host's AI or movement is a flag of its own that we leave off. Instinct has no mixins.
- **Clips (C).** Instinct tells every client a clip's name and the world time it began (`Look`, `InstinctApi.clip`). On the other side `MontagePlayer.play(…, startAt, …)` starts anywhere in a montage, and the client alone may seek. So our player works out `(now − began) / 20` and starts there. Somebody who comes late sees the right moment.
- **Marks stay ours.** `hit`, `reach_for`, `throw` and `carries` are acted on by our server at ticks of our body file. Entity Studio's own hit marks are not needed. Its marks in a clip are still good for steps, dust and sound.
- **The server poses nothing while a creature walks (C, `ServerPoseEvaluation`).** At most it lays a montage over the rest pose. A hand that holds a player therefore keeps to our tracks worked out beforehand.
- **Climbing, flying and leaping** move the creature itself, so the body follows (I). **The debug view** draws by the creature, not by its model (I).
- **What we gain:** the script that draws the Leshy is 613 lines, mostly work around GeckoLib's clock: eight copies of each gait, tables for blending. Blend spaces, blending by inertia and seeking do that in Entity Studio (I).
- **What its unused half costs (C).** Small things for everybody: two listeners for every entity and tick, a few lookups for every changed block, 256 heights read for every loaded chunk, all block states sorted at every data load, an extra ray for a player's hit. Once any body has a collider, also a ray for every successful look from one creature to another. None of it is measured.

## EntityJS, KubeJS and GeckoLib

- **Putting it on (C).** The data map `es:default_mounts` names a prefab for an entity type. It is put on as the creature joins the world, saved with it, settled again on `/reload`, and sent to whoever comes later. A client without the prefab sees the old model.
- **Drawing (C).** `ESMountRenderer` draws a worn body, and hides the host, only on NeoForge's `RenderLivingEvent`. That event comes from `LivingEntityRenderer`. EntityJS draws every living creature with GeckoLib's `GeoEntityRenderer`, which is no such renderer. The body would be built and moved and never seen; its own comment says so.
- **The bridge (C for each piece, not tried).** GeckoLib's `GeoRenderEvent.Entity.Pre` can be cancelled. We cancel it and call the public `ESMountRenderer.drawMounts`. The name tag still comes. Entity Studio applies the size itself, so GeckoLib's own scaling must not come on top. Many alike are then not drawn in one go, which only its own renderer allows.
- **Side by side (C).** It acts only on those who wear something. Old and new creatures can share a world. GeckoLib stays for the old ones, and a stub model stays for each new one.

## Looks, spells and effects

- **Qualia's** tints and textures reach no GeckoLib creature today; those read the value in their script. A worn body needs the same value as a material value (I).
- **The outline glow is lost (C: no use of it found; effect I).** A spell or an arrow that outlines creatures would leave this one out.
- **Photon.** Entity Studio asks for LDLib2 2.2.53 and Photon 2.2.15 or newer and is built against 2.2.15 (C). The pack has 2.2.52 and 2.2.14, so the game would not start without the update.

| | Photon 2.2.15 | Photon 3.0.0 |
|---|---|---|
| State | Release, 2026-12-27 | Beta, 2027-01-01 |
| Licence | CC BY-NC-SA 4.0 with extra terms | LGPL-3.0 |
| LDLib2 it asks for | 2.2.52 in its source, 2.2.53 in its release notes | 2.2.54 |
| The classes that our Fixes, Gobo, Heddle and Entity Studio name (C) | All there | All there |
| The six places our portal fix changes in Photon and LDLib2 (C) | All there | `DynamicLightRenderer.copyRegion` is gone, now `takeSnapshot` |
| Effects drawn twice with a second view in a frame | Photon has its own mending, beside ours | The same |

- **Our fix `immersive_portals_photon`** names its versions. With any newer Photon or LDLib2 it goes silent. Nothing crashes, and Photon's effects then neither move nor show beside Immersive Portals. It has to be reread, perhaps shortened, and seen again in the game. This comes with any Photon update, Entity Studio or not.
- **Multiblocked2** accepts the newer versions by its own numbers (C). Whether it runs with them: ?

## Size

- The body, its colliders and its paths follow `generic.scale` (C, `PrefabInstance.hostScale`). Dwindle shares no changed instruction with it (C).
- **Standing on a large creature when tiny:** a body can carry solid surfaces that Minecraft walks on (C). But only the client knows where a walking leg is, so client and server would disagree (I). A back that hardly moves might do. This needs a trial of its own.

## Players

- **The trap (C):** `players.wearBuiltInPlayerOnFirstJoin` is **on** by default. Everybody who joins gets Entity Studio's own player body, once, and it is saved. The game's model is then no longer drawn, and with it go armour, held items, playerAnimator's poses, Better Combat's swings and Qualia's looks (I). The pack would ship this setting off, set before the first start with the mod.
- With it off, its hooks on players ask whether it drives this player and leave (C). They cannot be taken out: its mixin file is required and has no switch.
- **Items in a creature's hand (C):** a component draws the host's hand slot with the game's item renderer on any bone. So pieces of Haft and Helm should look as they do elsewhere (I). Worn armour drawn that way is stiff. Armour that bends with the body has to be part of the prefab.

## Portals, shaders and speed

Entity Studio has 84 mixins. They were held against our Fixes, our own mods and the performance mods. **None was found that stops the start (C).** The real findings:

| What meets | What happens | Sure |
|---|---|---|
| Entity Studio's body is a synced attachment. NeoForge looks the creature up in `player.level()`, Immersive Portals switches only the game's world | **A creature in another dimension, seen through a portal, never gets its body.** Nor after the player walks through (I) | C |
| A queue for late drawing, one for the whole game | A second view empties it. Glass-like materials are missing in the outer view. Without a shader pack only | C |
| Its shaders do not know Immersive Portals' cutting plane | Half in a portal, a body is drawn whole on both sides, or not at all on some drivers | C, driver ? |
| Two servers in one game, as at the castle's door | When one ends, the other loses Entity Studio's navigation. Harmless for a body alone | C |
| F3+E, F3+R, F3+V | Taken | C |

- **Through the castle's door** each world has its own player, so the body should arrive (I). Only the world in front has its bodies moved ahead of each picture; others catch up as they are drawn, without their marks (C). What its tables do when one of two sessions leaves: ?
- **Shaders:** the shadow pass goes through the ordinary way of drawing, and there is code for Iris (C). In views through portals it draws one by one (C).
- **Lithium, C2ME, Sodium, EntityCulling, Flywheel, ImmediatelyFast, ModernFix, Better Combat, Pollard, Wicket:** they change other instructions, or nest (C).

**The first row is ours as well.** Instinct's `instinct:look` is sent by the same way, so a creature of ours behind a portal into another dimension most likely stands without its clips today. Read, not seen.

## Other mods that look at creatures

The creature keeps its type, box, loot table and spawn rules (C). Jade asks the entity and its box (C). Easy NPC draws with the game's own renderers, so its people could wear a body without the bridge (I). JourneyMap's classes are closed to us; it most likely draws an icon by type (I).

## Making the content

- **In:** glTF or OBJ. Neither Blockbench's nor GeckoLib's own files (C). No more than four weights to a point, and morph targets do not move (C).
- **From Blockbench:** `tools/bbmodel-to-cascadeur-gltf.js` already writes the skinned model. Missing are the clips, baked to turns: 250 to 350 lines. Our four creatures have 65 clips.
- **From Cascadeur:** its files carry helper bones and a JPEG texture that Entity Studio would store under a PNG's name, and the game then most likely refuses it (I). So they go through the same converter.
- **Its files are binary (C).** All of them can be written from Java without its editor. So **git keeps our text and the GLB, and its files are built from them.** A builder for clips, montages, blend spaces, sockets and prefabs: 600 to 900 lines. Work done by hand in its editor would be lost at the next build.
- **When a format changes (C):** a prefab from a newer version is refused with an error. An older material turns into the default one, with a warning. Clips, montages and state trees carry no version, so a change there would pass in silence. The cure is to pin the version and build everything anew after an update.

## Licences

- **Entity Studio** LGPL-3.0, **LDLib2** LGPL-3.0, **KilaGraph** and **MineBox3D** MIT. A mod of ours may call and extend it under our own licence, and the pack may name it as a mod to download. We may learn from its code; copied code would bring the LGPL along.
- **Photon 2** binds whoever uses or builds on Entity Studio to non-commercial use; its notice says so. We carry that today through Photon itself. **From version 3 on Photon is LGPL-3.0**, and its text names mod packs and commercial use as allowed. Versions before it keep their old licence.
- This is a reading of the texts, not legal advice.

# 3. An MCP link

**Recommended: write no server.** A builder fed by our text, and LDLib2's own live test client for the pictures.

LDLib2 2.2.54 has a test client that stays open hidden and takes orders over local HTTP: run a scenario, run commands, take pictures from given cameras at given moments, reload, quit. It listens on this computer only, turns away calls that come from a web page, and runs only in a development start with its own switch (C). It is a few days old.

| Way | Size beside the builder | For | Against |
|---|---|---|---|
| Our own small server | 400 to 600 lines | Exactly our operations | Port, threads and protection are ours to get right |
| ModDevMCP | 150 to 250 | Much is there | It is no MCP any more but plain HTTP, still since March 2026, without a release. It does not check where a call comes from, so a web page could send commands (I) |
| Builder and our hidden test game | 200 to 300 | Nothing new to trust | A start of the game for every look |
| **The same, through LDLib2's live client** | the same, plus the wiring | One client for many looks | Young. Not in the full pack, so no shaders there |

| Operation | What it calls | Runs |
|---|---|---|
| Import a model | `ModelImport.scan`, `SourceCache.ensureParsed` | Client |
| Set up a clip or montage | `MontageCodec.write`, `AssetFile.write` | Either side |
| Mark a hit | `NotifyEvent.state`, `AttackNotify` | In the builder |
| Put the body on | `ESMount.mountPrefab`, or `/es mount` | Server |
| Take a picture | The live client's `/shots` | Client |
| Read back errors | The import's list, `RigValidation`, and the log | Both |

- **Where it lives:** in a developer-only mod of ours that is never in the pack. Start the client for one task and end it with `/quit`: any program on the computer could use the port meanwhile.
- **Errors lie in several places,** and some are logged once in a game's life. A second build in the same client can look clean and not be.
- An agent needs only the command line for this. If real MCP tools are wanted, a Node wrapper of some 150 lines does it.
- Final pictures still come from the full pack in our hidden game.

# The trial

Waits for a go-ahead. One creature, **the hound**: its drawing script is the shortest of the walking ones, and its bite has marks to check against. A copy of the pack, never the author's game.

**Step 1, no code of ours.** The copy gets Entity Studio, Photon 2.2.15 and an LDLib2 from 2.2.53 on, with the player's body switched off. A zombie wears the prefab that Entity Studio brings along. It is looked at directly, with shaders, through a portal within a dimension, through one into the Nether, and through the castle's door. This alone can break the plan, and it costs two starts of the game or so.

**Step 2, the hound.** The drawing bridge, the clip player, the converter for its clips and a first small builder: about 800 lines, throwaway. Instinct drives it as always. An old hound stands beside it.

| Measured | How | Breaks the verdict if |
|---|---|---|
| Start of the pack, and memory | With and without, once each | It does not start, or takes over 15 seconds more |
| One creature in a picture | 1, 10 and 30 hounds, old against new, with and without shaders | 30 new ones cost clearly more than 30 old ones |
| One creature in a tick | The same hounds, on the server | It shows above the noise |
| Clip against mark | The bite's picture at the tick of its `hit` | More than one tick apart |
| Joining late | A second player comes during a clip | No body, or the clip from its start |
| Portals and door | Pictures of both sides | No body through the castle's door |
| Photon's effects beside a portal | One effect, before and after | Our fix cannot be brought along |

**What the trial leaves open:** how steady its formats are over months, and standing on a creature.

# What is not known

- Everything that only a running game shows: speed, memory, how it looks, shaders with portals.
- Whether Entity Studio works with Photon 3.0.0. All 65 classes of Photon's that it names are there; how they behave now was not read.
- Whether our portal fix is still right on Photon 2.2.15: its places are there, the drawing around them has changed.
- How it does beside JourneyMap, and beside a second client session that leaves.
- When it leaves alpha. One developer writes it, LDLib2, Photon and Multiblocked2, and the pack already leans on three of these.
