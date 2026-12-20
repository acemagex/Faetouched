# Second research pass: how creatures behave and find their way in a world of blocks

Research only. Change no file but your own report, design nothing, install nothing, and write nothing about us into any search or form.

## What it is for

We are designing one system for the creatures of a Minecraft 1.21.1 modpack (NeoForge, Java, the server ticks 20 times a second, players change the land at any time). It has two halves:

- **Behaviour as a file.** Each creature's states, what it knows, when it changes its mind, in one text file that is checked before the game starts. The files are written, tested and debugged mostly by AI agents, which read text and cannot watch the game.
- **Finding the way for any body.** Walkers on two or four legs, climbers, flyers. The first is a boss 1.9 blocks wide, 4.95 high standing and 3.4 on all fours, at 7 blocks a second. It should go in straight or curved legs and not block by block, straight up slopes of one-block steps, haul itself up ledges of up to three blocks by its hands, leap gaps, and choose among these by the land. Inverse kinematics on the player's screen already places its feet.
- **Guardians.** Such a boss holds a sphere round its home, where players cannot build until it is beaten. Before it is placed, the place is judged: can this body move about there well enough?

A first pass of research is done. We could not open Reddit at all, and many other pages refused our tools. You are to find what it missed.

## What is already found: do not find it again

The folder is `reference/research/2026-12-17-state-tree-survey/`. Its `README.md` sums up; the numbered files hold the detail.

- **States:** Unreal's StateTree and behaviour trees, SCXML, XState, GOAP, HTN, utility AI in outline, Souls-like goals from one modder's account, NextBot, RimWorld, Bedrock, Cataclysm, MineColonies' state machine, Mowzie's abilities, Twilight Forest's grab, Vitae, AzureCortex, SmartBrainLib's issues (files 1 to 4).
- **What helps language models** write structured files, and static checks of state machines (file 5, corrected by file 6).
- **The way:** the game's own path finder, MineColonies and Citadel, Baritone, mineflayer, AzureCortex, Mowzie's swept box, SmartBrainLib's navigation, Alex's Caves and Alex's Mobs, Dynamic Trees' shapes, Nyfaria's wall climber, TheCymaera's spider, Ice and Fire's flight, Wyrmroost (files 8 and 9). Supplementaries' licence forbids re-implementation: leave it out.
- **Elsewhere:** Theta* and its kin, Recast, engines' jump links, Horizon's faults, Hybrid A*, regulated pure pursuit, Warframe's octree, context steering, legged robots; Veloren, Creatura and mobkit (Luanti), Vintage Story, Terasology, Pathcrafter, Foothold-Core's ledge finder, Unreal's motion warping, AzerothCore's leash (files 7 and 10).

## Open questions, the most important first

1. **Large bodies on one-block slopes and stairs.** Who has made a creature two or more blocks wide go smoothly and straight over block steps, on the server, in any version or fork, as a mod, a plugin or a data pack? We found nobody whose straight legs work on slopes: Mowzie's and SmartBrainLib's give up at any change of height, and Alex's Caves' dinosaurs stick on slopes (its issue 1579). What did people try, and what went wrong?
2. **What players hate and love in boss fights with leaps, charges, grabs and throws** in Minecraft mods (Cataclysm, Mowzie's Mobs, Alex's Caves, Twilight Forest, Bosses of Mass Destruction, Ice and Fire, Saint's Dragons and others) and in Souls-likes: grabs that cannot be escaped, stun locks, being thrown out of the world or through walls, bosses that get stuck, that are cheesed from a pillar or a hole, that lose interest or heal.
3. **Guardians of an area in shipped games and mods:** how far they follow, what resets them, what they do when shot from outside their area, and which of these players call fair. Also: what became of "you cannot build here until the boss is dead" in mods and servers that have it (Twilight Forest's progression, dungeon mods, raid plugins).
4. **Judging an area before a boss is placed there:** anyone's way to test that a big creature can move about in generated land: reachability floods, arena finders, "valid boss arena" code, map generators in roguelikes.
5. **Ledge climbing by creatures,** not players, in block or voxel worlds: mantling mobs, and how the clip was fitted to one, two or three blocks.
6. **Frameworks like ours that we have not met:** data-driven creature behaviour for Minecraft of any version (Fabric, Forge, Paper, data packs, Bedrock add-ons), small or abandoned ones too. MythicMobs, ModelEngine, Epic Fight's JSON, L_Ender's Cataclysm, Touhou Little Maid, GeckoLib users' own state machines: what do their authors and users say after a year?
7. **Language models writing behaviour files:** reports since 2025 from people who let models write state machines, behaviour trees or mob AI for real games. What broke, what format held?
8. **The server and the client of a fast creature:** rubber-banding, hits that miss because the drawn creature is behind or ahead of the real one, clips out of step with damage, with more than one player. How did mods deal with it?
9. **A player carried by a creature** (held, ridden against their will, swallowed): desync, logging out while held, getting stuck, motion sickness.
10. **Dynamic Trees and big mobs:** creatures stuck in thin branches or on roots, and what people did.
11. **Flyers:** which Minecraft dragons or birds are said to fly well, and why; what makes the others feel bad.
12. **Cost:** real figures from servers for custom path finding or boss AI (spark reports, "my boss lags the server").

## Pages that refused us

- Reddit, whole. CurseForge's project pages. nexusmods.com. Most forum pages at ludeon.com.
- Epic's own pages on StateTree's utility selectors and its debugger; Epic's talks on StateTree.
- Dave Mark's talks on utility AI; the GDC 2025 talk on Hazelight's "capabilities" (by Ylva Werner, as an interview announced it). We found no readable account of what a capability is.
- The slides of Horizon Zero Dawn's and Forbidden West's navigation talks, in full; Killzone 3's on jump links.
- How Monster Hunter, Shadow of the Colossus, Dragon's Dogma or Assassin's Creed move large bodies: nothing primary.
- Hytale's posts on its creatures: only an unofficial mirror.

## Where we think something is being missed

Reddit, by subject:

- r/feedthebeast, r/Minecraft, r/allthemods: bosses that feel good or cheap; "boss stuck", "cheese the boss", "boss arena", "dragon AI", "pathfinding mod", "large mobs stuck".
- r/fabricmc, r/Forge, r/ModdedMinecraft, r/admincraft, r/minecraftdevs: "custom pathfinding", "large mob", "wide entity", "node evaluator", "multipart entity", "boss AI state machine", "mob climbs walls".
- r/gamedev, r/gameai, r/unrealengine, r/Unity3D, r/godot: "state tree vs behaviour tree", "voxel pathfinding", "large agent navmesh", "jump links", "state machine written by AI".
- r/VoxelGameDev: paths over voxels for agents of different sizes, changing worlds, flyers.
- r/Eldenring, r/darksouls, r/MonsterHunter: grabs, leaps and tells that are called fair or unfair.
- r/VintageStory, r/valheim, r/7daystodie, r/Minetest: big creatures on block land, bosses tied to a place.

Also: Discord logs that are published, YouTube devlogs with their descriptions and comments, itch.io write-ups, Chinese and Japanese Minecraft modding sites (mcmod.cn, Bilibili), Planet Minecraft, SpigotMC threads, theses.

## The form of the answer

One file. Start with the ten finds that would change a design most, one or two lines each. Then every finding under the question it answers, each with:

- **what it is,** its link, and the date it was written;
- **what it solves,** and how, in enough detail to judge it;
- **what its users ran into;**
- **its licence,** where it is code (ideas are free, code mostly is not; some licences forbid even rewriting it: say so);
- **read, or only seen in a search.** For Reddit: how many people said it, and whether others disagreed.

Then: which questions you could not answer, and where you looked. Quote no more than a line or two from anyone. If something here is wrong, say that first.
