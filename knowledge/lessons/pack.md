---
title: "Lessons: Modpack & Registry Traps"
summary: "Always-loaded pack pitfalls covering modlist.csv quoting, CRLF dumps, visualizer data paths, biome tags, and EMI cache reloads."
kind: reference
status: active
load: always
updated: 2026-12-31
relates_to:
  - knowledge/lessons/index.md
---

# Lessons: Modpack & Registry Traps

Always loaded into every agent session. One line per lesson: rule, why, and date learned.

## Pack

- Before passing an existing flag from a new caller, read everything that flag does: `/biome shots far` with no filter passed `fresh`, which with no filter forgets the whole shot log; only a reread caught it. (2026-11-05)
- Before telling the author whether a mod is installed, or naming a mod or addon, search `reference/modlist.csv` for `"<id>"`, never go by a note or memory: B-040's plan said FTB Quests wasn't installed (it had been since 2026-11-04), and the AStages bridge is `astages_ftbquests`, not FTB XMod Compat. (2026-11-20, 2026-11-25)
- Every field in `reference/modlist.csv` is quoted, so `^astages,` matches nothing and looks like a missing mod: search for `"astages"` (a reviewer, 2026-11-17). Its `enabled` field is `"True"`/`"False"`, capitalised: `grep -c '"true"'` counted 0 of 271 enabled mods. `"neoforge"` fills the loader column of every line: anchor an ID as the 2nd field. (2026-11-17, -27, 2026-12-17)
- `reference/dumps/item.txt` and most of `minecraft/config/` have CRLF line endings, so a search anchored with `$` matches nothing and looks like a missing ID: drop the anchor or strip the CR. Count line endings with Node: Git Bash `grep` miscounted CRs both ways. (2026-11-05, 2026-11-19)
- For current data read `minecraft/local/visualizer/`, not `visualizer/public/data/`: that copy waits for a rebuild, and hid all 95 Terralith biomes from a script. `/biome share` also rewrites its file while the game runs, so regenerate reports built on it just before committing. Removed mods' files linger (Feywild): check `meta.json`'s namespaces. (2026-11-05, -21)
- Disabling a jar (renaming it `.jar.disabled`) keeps its modified time on Windows, so file dates can't tell you when a mod was turned off: Every Compat, Stone Zone and Chipped show Oct 26 dates but still loaded on 2026-11-17. Compare the logs' `Reloading ResourceManager` mod lists instead. (2026-11-18)
- `/spark profiler stop` uploads the recording (mod list and stacks) to spark's website; `stop --save-to-file` keeps it on the computer and `cancel` drops it (read in spark 1.10.124). A research page had proposed the plain `stop` as a test step. (2026-12-24)
- The game's export in `minecraft/local/visualizer/` names the pack's own recipes `kubejs:shaped` and `kubejs:shapeless`: a search for `minecraft:crafting_*` in `type` found none of them, so read `_recipe_type`. And a biome lists placed features, while a block may sit in one nested deeper: a search by block said amethyst grows nowhere, by feature name (`minecraft:amethyst_geode`) in 99.9% of the overworld. Try such a search on something known to be there first. (2026-12-31)
