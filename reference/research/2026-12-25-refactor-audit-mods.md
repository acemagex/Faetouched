# What the mod pages took with them

**Asked** on 2026-12-25, as a second part of [the comparison of the guides](2026-12-25-refactor-audit-guides.md): 258 mod pages (730 KB) went to `knowledge/archive/mods-legacy/` before the repository's first public state. Do they hold warnings, settings, conflicts or decisions of yours that no living page has? **Compared only,** nothing was changed. Archived pages don't count as living, because no agent reads them.

**Acted on, 2026-12-30** (the author: put back what is lost and still true, check what changed its meaning, ask only the real questions). Every finding ends with what became of it: 15 restored, 3 corrected, 8 asked, 2 left. The author answered every question the same day; those marks now give the answer. The text of the findings is as it was on 2026-12-25.

## The answer in short

- **Archiving them was right.** 180 of the 212 pages for mods still in the pack hold nothing that is missed: a description, dependencies, "no role decided yet".
- **28 things are worth your eye:** 3 where a living page now says something else, 21 lost and still true, 4 plain questions.
- **The three that matter most are about trusting our own tests and worlds:** Neruina (M2), Ksyxis (M3) and the OpenCL add-on (M1).
- **Open questions were the real loss.** The old pages of Neruina, Ksyxis, Particle Rain and Let Me Despawn asked "does this mod hide or stop something?". Each time a look into the jar said yes.

## Group by group

"Nothing missed" counts pages without a finding. Mod pages that were still living at that time are in the audit of the systems pages.

| Mods, by the old file names | Pages | Old size | Meaning changed | Lost | Question | Nothing missed | Findings |
|---|---|---|---|---|---|---|---|
| Addons Lib to Create: Mobile Packages | 56 | 139.9 KB | 1 | 5 | - | 50 | M5, M6, M7, M17, M18, M19 |
| Create: Power Loader to Gravestone | 51 | 132.4 KB | 1 | 5 | 2 | 42 | M4, M8, M9, M14, M15, M20, M21, M22 |
| Gravestone Curios Compatibility to Particle Rain | 51 | 135.8 KB | - | 4 | 1 | 45 | M2, M3, M10, M13, M23 |
| Patchouli to ZFastNoise | 51 | 132.0 KB | - | 6 | 1 | 40 | M11, M12, M16, M24, M25, M26, M27 |
| Connector, Kotlin for Forge, MezzConfig | 3 | 6.6 KB | - | - | - | 3 | - |
| Mods that left or are switched off | 46 | 183.5 KB | 1 | 1 | - | - | M1, M28 |

For the mods that left, only the reason was looked for. The rest of those pages is rightly gone.

## Findings, most harmful first

Old places are in `knowledge/archive/mods-legacy/`.

**M1. Why the OpenCL add-on is off: it hangs the world.** *(meaning changed)* Old: beside Structure Generation Improver no land near a structure can be made, "the world hangs", and "No fix of ours exists" (`c2me-ocl.md:43`). Today "why OpenCL stays disabled" gives only slightly different caves and a small gain (`fixes/docs/worldgen-and-c2me.md:62`), and the open issue B-231, which wants the add-on on, does not mention the hang. The error stands in a log of 2026-12-18, and both versions are the same today. **Put back** as the first reason, and in the issue. **Now: corrected in the mod note ([493](https://github.com/acemagex/Faetouched/pull/493)); `fixes/docs/` and the issue are left to the session that owns them.**

**M2. Neruina hides crashes of our own mods.** Neruina catches a crash inside a block or creature, writes one warning, and freezes that block or creature. The old page asked whether our tools would still notice (`neruina.md:60`); no page says it today. They would not: `.claude/game-watch.json` does not look for the line, and `headless-test.js` only counts warnings. So a full-pack run can look clean while a machine of ours stands still. **Put back** in `dev-loop-and-author-checks.md`: "search `latest.log` for `Neruina caught an exception` before calling a run clean". Better: let both tools look for it. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).**

**M3. Nothing near the world spawn stays loaded.** The old page asked whether Ksyxis removes the spawn chunks (`ksyxis.md:49`). It does; I read it in the jar. Three living places say the opposite, among them `prototypes/test-world/README.md:131` ("whose chunks stay loaded"). A test written by that rule finds no creature in the full pack, and Create machines at spawn stop when nobody is near. **Put back** there: "force-load the chunks first", and correct the two test scripts. **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).**

**M4. Gravestone is called disabled, but it is on.** *(meaning changed)* Old: you switched Gravestone and its Curios addon back on in your revamp of 2026-12-17 (`gravestone.md:56`). Today `keeper_wisps.md:38` and `:68` still call both disabled. The page that knew better was archived, the outdated one stayed. All three mods are on now, and nobody has tried who gets the items when a player dies. **Ask:** A. keep both and test one death (my pick). B. Gravestone only. C. Keeper Wisps only. **Now: left: Keeper Wisps left the pack on 2026-12-29, so Gravestone alone keeps what a player loses.**

**M5. Caves are larger on purpose.** Old: the pack overrides one file of Better Caves to make caves about half again larger, your choice of 2026-11-21 (`bettercaves.md:33`). Today no living page explains that file. It looks like a stray copy, and deleting it would shrink the caves without a word. I compared it with the jar: only the two values differ. **Put back** one line in `tuning-ladder.md`. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).**

**M6. An addon that does AgriCraft's work a second time.** Old: AgriCraft already contains the Create Compat addon's code; with both, a crop can be handled twice. "Recommended: remove it (the author's call)" (`agcraftcompat.md:33`). You never answered, and today nobody asks. Read in both jars, not tried in the game. **Ask:** A. remove the addon (my pick). B. keep it. **Now: answered 2026-12-30: with the session that does the pack's files.**

**M7. A recommended command that clears the ground.** Old: `/spawnpieces` "first overwrites the whole area" with air over a barrier floor (`command_structures.md:41`). Today the guide recommends it without that (`structure-dev/wiring-and-testing.md:46`). The same mod also hides one kind of world generation warning from the log. **Put back:** "run it on empty land only". **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).**

**M8. Settings files nothing reads any more.** Old: Sophisticated Building changed its internal name, so the three `sophisticatedbuilding-*.toml` in git are dead (`effortlessbuildingexpanded.md:40`). Today nowhere. The files it does read are only on your computer, so testers never get your settings; there, balanced breaking is now on, and the limit per action went from 10,000 to 1,000,000 blocks. **Ask:** A. put the new files in git and remove the old ones (my pick). B. leave it. **Now: answered 2026-12-30: with the session that does the pack's files.**

**M9. One person's port, and the wrong source beside it.** Old: Dynamic Trees for The Twilight Forest is an unofficial port that Prism cannot update (`dttwilightforest.md:33`). Today nowhere, and `reference/sources.json:1711` points at the official code for another Minecraft version. **Put back** one line in `twilightforest.md`, and correct the source entry. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).**

**M10. Fog you switched off is on.** Old: Particle Rain's mist and haze were off in `particlerain.json` (`particlerain.md:53`). Version 4 never reads that file: today's log shows all 16 effects loaded, fog included. It may be the ground fog you once hunted; that is my guess. **Ask:** A. switch the fog off in `config/particlerain/particles.json`, which this version does read (my pick). B. leave it on. Either way the old file can go. **Now: answered 2026-12-30: with the session that does the pack's files.**

**M11. ModernFix has to stay.** Old: ShetiPhianCore and MultiBeds do something at the wrong moment of the launch; ModernFix says this causes random crashes without ModernFix (`shetiphiancore.md:60`). Both errors are in today's log. Today nowhere. Whoever takes ModernFix out to look for a fault may meet a new one. **Put back** in `modernfix.md`. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).**

**M12. Two switches that say "force" and don't.** Old: the world types Default and BetterX give the same worlds; the two "force" settings of WorldWeaver only choose what is preselected (`wover.md:70`). Today nowhere. Someone could throw away a good test world over it. Read in saves of 21.0.32; now 21.0.37 is installed. **Put back** in `tuning-ladder.md`. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).**

## Small questions

**M13. Neruina's "Report Issue" button.** It files a report with the mod's developer, against your "nothing until we publish". **Ask:** A. one sentence in the tester guide: tell us instead (my pick). B. raise the level it needs. C. leave it. **Now: answered 2026-12-30: one passage in the [tester guide](../../knowledge/guides/tester-pack.md).**

**M14. Chunk loaders.** Whether to limit Create: Power Loader was open and is asked nowhere now. **Ask:** A. limit by recipe or stage. B. by range. C. no limit. **Now: answered 2026-12-30: no limit, unless playtests show the need ([progression](../../knowledge/gameplay/progression/stage-gating.md)).**

**M15. Twelve doors nobody can make.** Dramatic Doors has 12 doors for woods the pack lacks. **Ask:** A. hide them in EMI (my pick). B. leave them. **Now: answered 2026-12-30: with the session that does the pack's files.**

**M16. Surveyor.** It serves map mods, and none here seems to use it (JourneyMap's jar does not name it; not every jar was searched). **Ask:** A. remove it after a full search (my pick). B. keep it for a map mod you plan. **Now: answered 2026-12-30: with the session that does the pack's files.**

## Small findings

| No. | What, and what I suggest |
|---|---|
| M17 | Athena stays for the connected textures of FramedBlocks (your call, 2026-11-20), though no mod requires it. Put back in `builder-guidelines.md`, or a clean-up removes it. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).** |
| M18 | Better Days: switching `enableInterpolatedTime` on in an open world probably crashes it (read in the code). Leave out unless you tune the length of the day. **Now: left: it matters only to someone who changes the length of the day.** |
| M19 | *(meaning changed)* Three mods bring the same heat file for scripts; the open question names only two (`create-and-mod-hooks.md:76`). Add Diesel Generators. **Now: corrected ([493](https://github.com/acemagex/Faetouched/pull/493)).** |
| M20 | Log lines that are normal here: about 90 "Just prevented a crash" (Feature Recycler), 12 door recipes, one `dtbop:aspen`. Put back in the "Harmless" table of `client-resources.md`. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).** |
| M21 | GeckolibBetterFPS replaces parts of GeckoLib's animation; whoever hunts a wrong pose should switch it off first. Put back in `geckolib.md`. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).** |
| M22 | A condition on a dialog button locks it; you saw it work on 2026-11-21, while the page on choices lists only an untested way. Put back in `contracts-and-choices.md`. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).** |
| M23 | Let Me Despawn: creatures from spawners vanish even when told to stay, unless they have a name. Put back in `incontrol.md`. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).** |
| M24 | Smooth Loading Screen brings a hidden mod that saves screenshots a few frames later; a failure never reaches the script. Put back in `kubejs.md`. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).** |
| M25 | Four things in git that nothing reads: `walljump.json`, `platform-client.toml`, `SoundPhysicsPerfected.json5` and the `adeptcraft_machines` data pack. Delete them, if you say yes. **Now: answered 2026-12-30: with the session that does the pack's files.** |
| M26 | A harmless Paxi error at every launch. Put back in the same "Harmless" table. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).** |
| M27 | `/wits` names the structure you stand in, and World Preview shows a seed before the world is made; no page names them as tools. Put back. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).** |
| M28 | Why Every Compat, Stone Zone and Chipped are off: launch time and clutter in EMI, enough blocks already (your call, 2026-11-18). Put back in rule 2 of `mod-scout.md`, or they get proposed again. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).** |

How to make the visualizer's icons (Icon Exporter) was lost here too; it is counted in the guides report.

## Patterns

1. **Open questions went out with their page.** Nobody had answered them, so nobody noticed.
2. **The page with the newest state was archived, an older one stayed** (M4). Worth a look wherever two mods replaced each other.
3. **Files and settings without a reason beside them** (M5, M8, M10). JSON holds no comments, so the reason needs a page.
4. **"This log line is normal" had no common home.** `client-resources.md` has the right table, but only for missing pictures and sounds.
5. **Advice waiting for your yes was filed away** (M6).

The five rules in the guides report cover these too. Rule 4 there is the one that would have caught most of them.

## Why mods left: reasons with no living place

You may want these the next time such a mod is proposed. One line each in `mod-scout.md` would do.

- **Crafting Recipes For Create:** none of its recipes load; it uses a folder the game no longer reads.
- **StructureOverlapless:** repeats Structurify, and forgets every structure on each save.
- **Yukami Backpack Tab:** a crash beside Sophisticated Backpacks (likely cause, not confirmed).
- **Zombies Break & Build:** its defaults let every walking monster dig through player bases. Why it left is not written down. Its settings file is still in git.

## How far to trust this

Four reading helpers and a fifth for the mods that left read all pages whole; I read the last three myself. I checked every finding of the first section again in the jars, settings, logs or pages. The small ones rest on the helper's reading. Nothing was tried in the game.

Also seen, and not the refactor's doing: `prototypes/caves/build.js:33` names an old Better Caves jar, so the script can't rebuild the file of M5. The settings of Neruina, Let Me Despawn and More Culling exist only on your computer, not in git.
