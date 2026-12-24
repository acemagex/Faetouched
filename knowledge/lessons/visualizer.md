---
title: "Lessons: Pack Visualizer"
summary: "Path-scoped Vite, ELK worker, d3-zoom, React Flow, Tailwind watch, and worktree type-checking traps."
kind: reference
status: active
updated: 2026-12-20
covers:
  - "visualizer/**"
relates_to:
  - knowledge/lessons/index.md
---

# Lessons: Pack Visualizer

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Remove a lesson only with the author's approval.

- elkjs: never run `elk.bundled.js` inside a web worker: it sees no document, becomes the worker end and `new ELK()` fails (`_Worker is not a constructor`). Load `elk-worker.min.js` by URL (Vite `?url`) through `elk-api`. (2026-10-28)
- A worktree has no `visualizer/node_modules`: to type-check there, copy `visualizer/` to a scratch folder, junction its `node_modules` to the main folder's `visualizer/node_modules` (`New-Item -ItemType Junction`) and run `node node_modules/typescript/bin/tsc --noEmit` in it; never `npx tsc`. This lifts the earlier method's limit (`tsc --ignoreConfig` on named files could not check imports of `zod` or `@/` paths); build the app after the merge. (2026-11-12, 2026-11-13)
- d3-zoom on an SVG sized by CSS (`size-full`): give `zoom().extent()` explicitly from `getBoundingClientRect()`; the default reads `width.baseVal`, which throws "Could not resolve relative length" and took the quest book down (B-040). (2026-11-20)
- After code edits and data rebuilds, a long-open preview tab can log "calling ReactDOMClient.createRoot() on a container that has already been passed to createRoot()", even after a reload; a fresh tab showed no errors (2026-11-18, probably hot-reload residue). Read the console in a new tab before treating an error as real. (2026-11-18)
- React Flow has a built-in node type named `group` that it draws as a frame: the visualizer's mod-group nodes use the type `modGroup` (`tree.tsx`, `graph.ts`) to avoid a box inside a box; renaming it `group` would bring the frame back. (2026-11-25, B-063 audit)
- Undoing a failed optimistic save by restoring the previous mark breaks when saves overlap: re-read the file once no save is in flight, since the file on disk is the only real record (the quest catalogue tab, on branch `claude/quest-catalogue-885577`, B-065, not yet merged). (2026-11-25, B-063 audit)
- The visualizer's port 5178 may belong to another session's dev server, which the browser tools can't reach: `preview_start` then fails "Port 5178 is already in use". Add a temporary launch entry with `-- --port 5179 --strictPort` (the preview tool may still move it on), and remove it before committing. (2026-11-22; moved here from `lessons.md`, B-063)
- A file the app saves inside `visualizer/` reloads the page at each save: Tailwind scans every file there, and a change to a scanned file that is no module triggers a full reload, which drops the author's focus and newest typing. Add it, with its temp file, to `server.watch.ignored` in `vite.config.ts`, as for `cast-and-places.json*` (B-198; `biome-picks.json` is not listed there, not checked). Test a tab that filters by what the author types with a filter on. (2026-12-14)
- An editor's save that compares the file, then checks the result, then writes has a gap: a change made by hand during the check (under 0.1 s) was written over, and only a reviewer saw it. Compare once more just before writing. A comparison of texts can't see bytes that are not UTF-8 either, since both sides read them as the same stand-in letter: ask `isUtf8` first. `components/editor/saves.ts` does both, so a new editor uses it. (2026-12-24)
- A dialog's button that is disabled while it waits drops the focus to the page behind, where Ctrl+Z then undoes a step the user can't see. Give it Base UI's `focusableWhenDisabled`, and let a page's own undo keys do nothing while any `[role="dialog"]` is open. (2026-12-24)
