---
description: Open the pack visualizer in the browser pane, rebuilding its data first if the game's export is newer
argument-hint: "[data] - force a data rebuild"
---

Open the pack visualizer (`visualizer/`, see its `README.md` and decision 0010) for the author. Keep it quick: no task list, no wrap-up beyond one line.

1. If `visualizer/node_modules/` is missing, run `npm --prefix visualizer install`.
2. Rebuild the data with `npm --prefix visualizer run data` when any of these holds:
   - the argument is `data` (it is: "$ARGUMENTS");
   - `visualizer/public/data/meta.json` is missing;
   - any file under `minecraft/local/visualizer/` is newer than `visualizer/public/data/meta.json` (the game exported since the last build).
   If the export folder `minecraft/local/visualizer/` doesn't exist, say the author needs to load a world or run `/reload` in game first, and open the app with whatever data it has.
   If the build fails, show its error lines and stop.
3. Start the dev server with the Browser pane's `preview_start`, name `visualizer` (from `.claude/launch.json`; it reuses a running server). It serves http://localhost:5178.
4. Reply in one line: opened, and whether the data was rebuilt (with the export's age) or reused.
