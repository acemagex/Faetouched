---
title: Reading Mod Jars & Sources
summary: Inspecting mod jars, nested archives, bytecode and source clones with tools/jar.js; finding work done every tick or frame with tools/hot-paths.js.
kind: guide
status: active
updated: 2026-12-31
covers:
  - tools/prism-data.js
  - tools/test-prism-data.js
  - tools/jar.js
  - tools/test-jar.js
  - tools/hot-paths.js
  - tools/closed-jars.js
  - tools/class-code.js
  - tools/test-hot-paths.js
relates_to:
  - knowledge/guides/refresh-reference.md
  - knowledge/lessons/mod-jars.md
---

# Reading Mod Jars & Sources

Prefer `reference/source/` clones before bytecode whenever a mod has an `exact` or `uncertain+declared` entry in `reference/sources.json` ([Refreshing Reference Data](refresh-reference.md)). When no matching source clone exists — or to prove exact runtime behavior — inspect jars with `node tools/jar.js` (`node tools/test-jar.js`).

> Never inspect jars with Git Bash `tar` (treats `C:` as a remote host and cannot read zip archives) or wildcard `unzip` (`*` does not cross `/` and silently drops nested classes). For extracting whole non-mod jars, use `tools/jar.js read` or Windows `/c/Windows/System32/tar.exe`.

## Core Commands

Pass a jar prefix, filename, or full path (works from `.tasks/` worktrees by automatically falling back to the main checkout's `minecraft/mods/`):

```bash
node tools/jar.js list <mod> [regex]       # List entries in the outer jar
node tools/jar.js read <mod> <entry>       # Print one entry (JSON, TOML, NBT, etc.)
node tools/jar.js class <mod> <a.b.C>      # Disassemble via Prism JDK javap -c -p
node tools/jar.js grep <mod> <regex>       # Search entry names + contents (opens nested jars/zips/gzipped .nbt)
node tools/jar.js grep --all <regex>       # Search every jar in minecraft/mods/
```

Prism's Java, `libraries/` and `meta/` are looked up in the data folder that Prism itself uses: `PRISMLAUNCHER_DATA_DIR` when it is set, else the usual place of the system. `node tools/prism-data.js` prints it. A tool that needs one of these folders asks `prismPath()` in that file and never builds the path itself (`node tools/test-prism-data.js` checks this).

**Jars left closed:** `tools/closed-jars.js` is the one list of mods whose code no tool of ours reads, with the reason for each (Streams Reflowing, JourneyMap). It also closes any jar whose own notice to AI or licence refuses it. `jar.js`, `hot-paths.js`, `missing-assets.js` and `config-drift.js` ask it and name what they left closed; a new tool that goes through classes asks it too. Leave such a jar closed by hand as well. Its other files (models, textures, texts, settings) may be read.

Every search prints a coverage footer (e.g., `0 hits in 303802 entries of 267 jars, 317 nested, 0 skipped, 1 not opened, 2 left closed`). Exit codes: `0` = found, `1` = clean miss, `2` = error or skipped entries (never treat exit `2` as proof of absence).

## Essential Gotchas

More, with what happened each time: [Mod Jars & Sources](../lessons/mod-jars.md).

- **Filename prefix matching:** `<mod>` matches jar **filenames**, not mod IDs (`easy_npc`, `create`, `kubejs`, and `c2me` collide across multiple jars — pass enough of the file name, such as `easy_npc-neoforge`). Ambiguous prefixes exit `2` instead of guessing.
- **Disabled jars in `grep --all`:** `grep --all` scans `.jar.disabled` files too. Confirm a matching jar is enabled in `reference/modlist.csv` before citing it.
- **One hit per entry:** `grep` prints only the **first** match in each entry, and its hit count counts entries, not matches. Alternations like `foo|bar` hide `bar` whenever `foo` appears earlier in the file — grep each term separately or `read` the entry.
- **JavaScript regexes only:** Inline flags like `(?i)` fail with exit `2` (`Invalid group`). Use character classes (`[Uu]uid`) instead.
- **Class-file binary search traps:**
  - Internal class names use slashes (`twilightforest/TwilightForestMod`), not dots.
  - Strings are preceded by length bytes (which can be ASCII letters), so drop leading `\b`.
  - Class and method names are separate constant-pool entries — grep the bare method name (`sameItem`), not `ItemHelper\.sameItem`.
  - Base behavior claims on disassembled **method bodies** (`javap -c -p`), never constant-pool `// String` lines alone.
- **Annotations, Mixins & Method References (`javap -v`):** `jar.js class` (`javap -c -p`) omits annotations and collapses method references (`Foo::bar`) into generic `invokedynamic` interface calls. To inspect `@Mixin`, `@Inject`, `@WrapOperation`, `@RemapForJS`, or `@HideFromJS` — or confirm callers — extract the class and run `javap -v` from Prism's bundled JDK.
- **Nested jars (`META-INF/jarjar/`):** `grep` descends into nested jars, but `list` and `class` inspect only the outer jar (e.g., Sodium). Extract the inner jar first:
  ```bash
  node tools/jar.js read <mod> META-INF/jarjar/<inner>.jar > <scratch>/inner.jar
  node tools/jar.js class <scratch>/inner.jar <a.b.C>
  ```
- **Vanilla & NeoForge classes:** `neoforge-21.1.265-client.jar` holds only NeoForge-patched classes. Read unpatched Mojang-named vanilla classes from Prism's `libraries/net/minecraft/client/1.21.1-*/client-*-srg.jar` and vanilla data/tags from `libraries/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar`. (When calling `javap.exe` from Git Bash with `-cp`, convert every Windows path with `cygpath -w`.)

## Work Done Every Tick or Frame

`tools/hot-paths.js` goes through every enabled jar (nested ones too) and lists what the game calls each tick, each frame or for each chunk, with the costs reached from there: event listeners, mixins, tickers, overrides, a data pack's timed functions, and the threads a mod starts.

```bash
node tools/hot-paths.js                      # One line per mod, highest score first (about half a minute)
node tools/hot-paths.js --mod <text>         # Every entry point of the matching mods, with the way to each cost
node tools/hot-paths.js --threads            # Threads, pools and timers
```

- **A score is a place to read, not a measurement.** The tool cannot see settings, early returns or how often code really runs: read the code before calling a mod slow, and record before changing it.
- **A mod that is not flagged is not proven cheap.** Calls into other mods and reflection are not followed.
- **Of a jar left closed** ([above](#core-commands)) it says nothing; a recording can still show its cost.
- The pack's audit: [2026-12-24](../../reference/research/2026-12-24-tick-and-frame-audit.md).

## Sources

- Promoted from archived v1 snapshot: [knowledge-tools-v1.md](../archive/maintainer/knowledge-tools-v1.md).
