---
title: "Lessons: Mod Jars & Sources"
summary: "Path-scoped traps when reading mod jars, class files and source clones: nested jars, false empties, commented JSON, hanging clones."
kind: reference
status: active
updated: 2026-12-31
covers:
  - "tools/jar.js"
  - "tools/hot-paths.js"
  - "knowledge/guides/reading-mod-jars.md"
  - "reference/sources.json"
  - "knowledge/technical/mods/**"
relates_to:
  - knowledge/lessons/index.md
  - knowledge/guides/reading-mod-jars.md
---

# Lessons: Mod Jars & Sources

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). A shell command doesn't load it, so read it yourself first. Remove a lesson only with the author's approval.

- Read mod jars with `node tools/jar.js` (list, read, class, grep): it reads every entry, `grep` also opens nested archives and gzipped `.nbt` files, it finds the JDK itself, and a search always says how much it covered. Filter its hits before any `head`: lang files filled the first 30 and hid six structure tags, so B-035 nearly let Twilight landmarks into the overworld. (2026-11-06, 2026-11-18)
- `node tools/jar.js` patterns are JavaScript regexes, so `(?i)` fails ("Invalid group"): use `[Gg]oal`. `grep` prints only the first match in each entry: read the entry for the rest. Unpatched Minecraft classes are in `libraries/net/minecraft/client/1.21.1-*/client-*-srg.jar` (Mojang names despite the name); NeoForge's client jar holds only the patched ones (an analyst, B-046). (2026-11-23, -24)
- `node tools/jar.js list` doesn't open nested jars: Sodium's showed only its 114-entry outer jar, the real mod sitting in `META-INF/jarjar/` (an analyst, B-042). For a jar-in-jar mod use `grep`, which opens them, or extract the inner jar. `class` doesn't find a class in there either: extract, then `javap`. (2026-11-22, 2026-12-25)
- `tools/jar.js` looks names up in the mods folder only; for NeoForge and vanilla classes give it the full path of the jar under Prism's `libraries`, or run `javap` from Prism's bundled JDK on the jars under Prism's `libraries`, with each classpath entry converted by `cygpath -w`: Git Bash passed POSIX paths joined with `;`, and Windows `javap.exe` answered "class not found" and empty results that looked like missing methods (a Fable researcher, 2026-11-30). (2026-11-30)
- `node tools/jar.js read` of the LDLib2 jar's manifest ran past the 2-minute tool limit (a researcher, 2026-11-21; cause unknown, other reads of the same jar were quick): run a jar read that may be slow in the background, and read the source clone in `reference/source/` where there is one. (2026-11-21)
- `unzip -l <jar> '<dir>/*'` and `unzip -Z1` with a pattern listed 30 entries where the jar held 524 (B-102, twice; `*` does not cross `/`, confirmed 2026-12-23: unpacking `net/minecraft/client/*` left out every subfolder): count a jar's entries with `node tools/jar.js list`. A `grep -r` over all of `reference/source/` ran past the 2-minute limit (cause unknown, probably its size): search a named subfolder, in the background. (2026-12-03; again 2026-12-25, over the two clones of Photon and LDLib2 alone)
- Check a scratch copy of a jar against the jar before correcting a claim from it: an extract in the scratchpad had 633 of 2,075 files by 2026-11-05 (cause unknown; subagents share that folder) and looked like proof that a true claim was wrong. (2026-11-05)
- Some pack JSON holds `//` comments (RU's `common.json`, some biome files in jars), so plain `JSON.parse` fails: drop comment lines first, in a script file (a regex through `sed` in double quotes lost its backslashes). BetterEnd's worldgen JSON, and text PowerShell pipes into Node, start with a byte-order mark (U+FEFF): strip it first. (2026-11-05, -22, -25)
- **Look for one of the game's classes by its Fabric name too:** the pack's Fabric mods run through Connector and hold neutral names (`class_994` is `SheepFurLayer`), so a search by the usual name alone misses them and still looks complete. `node tools/jar.js read <Connector's jar> mappings/mappings.tiny` gives both names side by side. (2027-01-01)
- Plain `javac` on the merged jar: pass an empty `-sourcepath`, or its sources compile too. (2026-12-23)
- `reference/source/c2me/C2ME-fabric` is an empty folder (its submodule was never fetched): read the installed C2ME jar, whose parts are jars inside it. `javap` on Windows ends its lines with CR LF, so splitting its output on two line feeds finds nothing. (2026-12-29)
- Check a fetched source file is the file, not an error page, before citing it: a researcher saved Prism's `PreLaunchCommand.cpp` from the develop branch as a "404: Not Found" body (the file had moved), and a reviewer found it (B-050). Look at its first lines or size. (2026-11-23)
- A shallow sparse clone of a big GitHub repo (`git clone --depth 1 --filter=blob:none --sparse`, GTNH's modpack repo) hung after about 2 MB, cause unknown (a researcher, 2026-11-23): run a clone in the background, and fetch only the files needed with `gh api repos/<owner>/<repo>/contents/<path>` or `git/blobs` instead. (2026-11-23)
- A patch to send a mod developer should match their code style (explicit types, final locals, braced loops, `@SuppressWarnings` casts), not be written short: the Azimuth patch is the example ([Azimuth](../technical/mods/performance/azimuth.md)). (2026-11-25, B-063 audit)
- **A jar can carry the right version number and still lack what that version has:** two branches had each raised Instinct to 0.35.0, and both jars that lay in their folders were built before the other branch was joined. With one of them the pack refused a creature's file, and that creature stood about. The server run even ended with exit 0, since only its rows had failed. Before a run or an install, build from `main`, or ask the jar for a class or a text that the newest change brought (`node tools/jar.js class`). (2026-12-30)
- **Before comparing a built jar with a tried one, build it from scratch** (`node tools/suite.js gradle :<mod>:clean :<mod>:jar`). After a partial rebuild two of Anneal's classes differed from the tried jar though the sources were the same: only the flag of an unnamed method parameter (`synthetic` against `final synthetic`), so an install stopped. The clean build gave the tried bytes. `javap -v -p` of both files shows such a difference. (2026-12-31)
- **How two mods act together is read in both jars before anybody is told:** TerraBlender's list of biomes takes one seed in its life, so the preview of a second seed was called a trap that spoils new worlds, and a way to draw the map was chosen on it. World Preview's own class showed that it reads all data anew for each seed, so that list spoils nothing (found before anything was built). Its map was wrong all the same, for a reason nobody had looked for: Lithostitched never hears of it. Follow the object to the one who hands it over. (2026-12-31)
- **A scan of your own through the mods' jars asks `closedWhy(buf)` of `tools/closed-jars.js` for each one, nested ones too, before it opens a class:** two quick scripts that looked for hooks went through all 497 jars and read classes of Streams Reflowing and JourneyMap, whose licences forbid it. Only the listed tools ask by themselves. What came of those two jars was thrown away. (2026-12-31)
- **`*sources.jar` in `suite/<mod>/build/moddev/artifacts/` also matches `neoforge-<version>-client-extra-aka-minecraft-resources.jar`,** and that one comes first: `unzip` and `jar.js read` then said "no entry" for every class of the game. Write `neoforge-<version>-sources.jar` out. (2026-12-31)
- **Before you write that a mod "does its work again for nothing", look for who changes the method it calls:** `node tools/jar.js grep <mod> <method>` on ModernFix and the callers' neighbours, their mixins included. JEI's and EMI's own classes show no look at whether the creative tabs were just built, so a proposal wanted to add that; ModernFix has had it all along (`perf.memoize_creative_tab_build`), and the build that stayed was Copycats+'s. A stack trace in the log had named it already. (2026-12-31)
