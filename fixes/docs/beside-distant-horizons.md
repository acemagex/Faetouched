---
title: "Faetouched Fixes: Land and Threads beside Distant Horizons"
summary: "Unium keeps its land-making shortcuts beside Distant Horizons, and Distant Horizons uses the thread count in its own settings."
kind: reference
status: active
updated: 2026-12-26
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/distanthorizons/**
  - fixes/src/main/java/net/faetouched/fixes/fix/unium/KeptShortcuts.java
depends_on:
  - fixes/docs/architecture.md
---

# Land and Threads beside Distant Horizons

**Measured with both** (2026-12-26, one glide on a quiet computer, 33 and 45 blocks a second): 31 and 44 new chunks a second, against 41 and 53 without Distant Horizons, and 20 and 36 beside it without the fixes. The land is the same: on one seed, kept shortcuts differ from no Distant Horizons by no more than two runs of one set-up differ from each other (about 2% of the blocks below 64, no biome; four server runs, 1,024 chunks).

Both fixes act only while **Distant Horizons makes no far land of its own** (`generatorPlan = "DISABLED"` in `config/DistantHorizons.toml`): that land making is what each of them would otherwise set loose.

## `unium_beside_dh` (both sides)

- **Targets:** `unium 2.1`, `c2me 0.4.0-alpha.0.124+1.21.1`, `distanthorizons 3.5.0`.
- **Problem:** beside C2ME and Distant Horizons, Unium leaves out all but four repairs. Its author measured on another pack that Distant Horizons' land making competes for C2ME's workers; 2.0 had a switch for it, 2.1 has none. The answer stands in `Companion.dhFixes`, which is worked out when first asked.
- **Fix:** `KeptShortcuts`, while Mixin chooses what to apply. It cuts Unium's mixin list down to 22 shortcuts and the four repairs, and answers Unium's question with no. Once every mod's mixins are chosen (`acceptTargets`), it empties the answer, and Unium finds its own again.
- **Kept:** what shortens a lookup or a scan and gives the same answer: biome and climate lookups, tags, game rules, beards of structures without any, fluid flow, rings of strongholds, packing of chunks for saving.
- **Not kept:** Unium's previews of far land (they reach the client as chunks, which Distant Horizons would store as land), its flight zones, resending, and its hooks into maps. The rest of Unium goes on as beside Distant Horizons.
- **Changed while playing:** the choice is made once, at the start. If far land making is switched on in the game later, the shortcuts stay until the next start: the land is the same, and Distant Horizons then competes for the workers as it does without the fix. If it is switched off later, they come with the next start.
- **Guards:** `Unium keeps N of 22 shortcuts` in the log at every start (an error when none). `KeptShortcutsTest` holds the names against Unium's jar when there is one (`UNIUM_JAR`, or the pack's mods folder): CurseForge alone has it, so GitHub skips those tests.
- **Licence:** Unium is under PolyForm Shield 1.0.0. Nothing of it is copied, changed or shipped.
- **Remove when:** Unium gets a switch for this again.

## `dh_threads_from_file` (both sides)

- **Targets:** `distanthorizons 3.5.0`.
- **Problem:** with C2ME and Chunky installed, Distant Horizons lays its own thread count (half the processor's threads, or C2ME's count) over `numberOfThreads` at every start, whatever the file or its settings screen says.
- **Fix:** `ThreadsFromFile`, through its own API: once it says that it is ready (`DhApiAfterDhInitEvent`), the laid-over count is cleared. The number can then be changed in its settings screen too. Its run time ratio of 1.0 stays.
- **Cost:** Distant Horizons does it so that Chunky can't outrun it. With two threads, far land seen in fast flight or made by Chunky is stored later, and can have gaps.
- **Changed while playing:** switching its land making on later leaves the file's number in force until the next start.
- **Guards:** a line in the log at every start; `ThreadsFromFileTest`, `LandMakingTest`.
- **Licence:** Distant Horizons is under LGPL 3; only its published API is called.
- **Remove when:** Distant Horizons lets the file win.
