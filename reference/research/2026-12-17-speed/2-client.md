# The players' computers: drawing, memory, animation

What runs on each player's computer: drawing the world and the creatures, their clips and Tendon's IK, memory. Read on 2026-12-17 by a researcher (Sonnet) through Modrinth's API (`/v2/project/<slug>` and its versions filtered to 1.21.1 and NeoForge), the projects' issue trackers through `gh`, and the source clones in `reference/source/`. **READ:** the page, the API's answer or the code was read. **SAW:** a search result only. Nothing was tried in the game.

## In the pack now

From `reference/modlist.csv` (2026-12-17), with the newest build for 1.21.1 NeoForge where it is newer:

| Mod | Version in the pack | Newer |
|---|---|---|
| Sodium | 0.8.14-beta.3 | 0.8.15, a release, 2026-12-08 |
| Iris | 1.8.14-beta.1 | |
| ImmediatelyFast | 1.6.15 | |
| EntityCulling | 1.12.2 | 1.12.3 |
| ModernFix | 5.27.27 | 5.28.0 |
| FerriteCore | 7.0.3 | |
| Clumps | 19.0.0.1 | |
| Create Better FPS | 1.1.5 | 1.1.6 |
| Dynamic Sound Culling | 2.1.0 | |
| Chunks Fade In | 3.0.26 | |
| EmiAccelerator | 1.1.4 | |
| LambDynamicLights | 4.8.11 | 4.8.12 |
| spark | 1.10.124 | |
| Smooth Loading Screen, Smooth Swapping, Sound Physics Remastered | | |
| **Disabled:** Distant Horizons 3.3.3 (3.4.1 exists; why it was turned off was never written down, `knowledge/mods/distanthorizons.md`), Particle Rain, KilaGraph, C2ME's OpenCL module | | |

- **ModernFix's biggest memory switch is off:** `mixin.perf.dynamic_resources` stays at its default, false, in `minecraft/config/modernfix-mixins.properties` (READ). For a pack of this size it is the one large saving left in a mod already installed. Untried.
- The instance gives the game 12 GB (`instance.cfg`, `MaxMemAlloc=12000`).

## What is missing, and a verdict each

| Mod | What it does | 1.21.1 NeoForge build | Licence | How stable, by its own tracker | Verdict |
|---|---|---|---|---|---|
| **GeckolibBetterFPS** (MoePus) | Makes GeckoLib's clips and drawing cheaper (by its own claim some 25%): less work per bone, clip expressions compiled. No threads | 1.1.0 alpha, 2026-12-13; built for **Sodium 0.8.15**, NeoForge 21.1.262 or later | LGPL | Alpha. A crash with Sodium 0.8.15 was mended; open: a crash with Species and Ars Nouveau, one at start on NeoForge .259, a clash over particles. It **replaces** three of GeckoLib's methods outright (`@Overwrite`), so any other mod that does the same fails at start, and Tendon's render layer must be tried with it | **Try** on a test copy, after Sodium 0.8.15. READ |
| Flerovium (MoePus) | Faster items, particles and vanilla mobs; GeckoLib mobs not touched, by its author's word | 1.2.1 beta, built for Sodium 0.8.14-beta.2 | LGPL-3 | Open: "does not work with Sodium 0.8.14+", "crashes on world load with Sodium 0.8.15" | **Leave** until a build matches the pack's Sodium. READ |
| **More Culling** | Leaves out block faces nobody can see: leaves, fences and such | 1.0.11, 2026-11-01 | GPL-3 | Crashes on NeoForge 21.1.253 and older; the pack's 265 is fine by the reporters. Nothing about GeckoLib | **Add** (the first pick); try once with Iris and Create. READ |
| BadOptimizations | Caches the light map and the sky's colour, skips debug drawing | 3.0.1, 2026-11-28 | ISC | A crash with C2ME and one with Epic Fight, both closed | **Try**: cheap, little risk. READ |
| Dynamic FPS | Draws less and mutes the game when its window is not in front | 3.11.4 | MIT | Mostly closed | **Add**: small gain, safe. READ |
| Sodium Extra | More of Sodium's settings (animations, particles, fog) | 0.9.7 | LGPL-3 | Busy; two open drawing faults | **Try** only if the settings are wanted: settings, not speed. READ |
| Ksyxis | Does not load the spawn chunks when a world opens | 1.4.6 | MIT | Not checked | **Try**: shorter loads. READ (API only) |
| Reese's Sodium Options, Sodium Options API, Cull Leaves, Particle Core | A settings screen; a library; leaf culling (More Culling does it); particles | Yes for each | | | **Leave** |
| Saturn | Shares memory between equal objects | 0.1.5, January 2025 | LGPL-3 | Its notes say to back up your world first | **Avoid**: ModernFix and FerriteCore do more |
| Packet Fixer | Raises limits on packet sizes | 3.3.1 | MIT | | **Leave** until a "packet too large" crash appears |
| Distant Horizons 3.4.1 | Far land drawn simply | Yes | LGPL-3 | Why the pack turned it off is not known | **Not judged**: a question of its own |
| Krypton, Noxesium, Voxy, Nvidium, Exordium, Enhanced Block Entities, ThreadTweak, FastQuit, Memory Leak Fix, DashLoader, Fastload | | **None** for 1.21.1 NeoForge found (guessed addresses of ports also gave nothing, which proves little) | | | **Nothing to install** |

## Can the clips and IK of many creatures run on several cores?

**No mod does it, and GeckoLib is built against it** (READ, GeckoLib's source in `reference/source/geckolib`):

- GeckoLib keeps **one model per kind of creature**, and each creature in turn writes its pose into that model's bones (`AnimationProcessor.tickAnimation` sets each `GeoBone`'s turn, place and size), then draws. Two creatures worked out at once on two cores would write into the same bones.
- To spread them, each creature would need its own copy of the bones, worked out on a pool, then handed to the drawing thread, which alone may build what the graphics card gets. A change to GeckoLib's heart; nobody has done it (MINE, not tried).
- **Tendon** runs inside that same drawing pass, as a layer after the clip has played: about 0.05 ms for one creature, and 0.3 to 0.4 ms for thirty walking, by its own bench (`knowledge/proposals/ik-mod.md`). Its sums are plain arithmetic on copied numbers and could be spread, but at that cost it is not worth it.
- **What does help on the players' side:** GeckolibBetterFPS's cheaper clips; IK only for creatures near enough to see feet (Tendon can skip far ones); fewer bones in far creatures. The one extra thread found in the pack's mods is EntityCulling's, which tests what is visible, not what is drawn.

## Not read

Sodium 0.8.15 with the rest of the pack; Flerovium's crash logs (attachments); CurseForge pages; Reddit, nexusmods and vorpx (unread); GeckolibBetterFPS's gain with Iris on, and with Tendon; Distant Horizons; the open issues of Sodium Extra's newest build, Ksyxis, Packet Fixer and Cull Leaves.
