---
description: Show every Claude Code session on a zoomable timeline (or as a journal, or blocks by day), a one-line summary on hover and a summary for each day; summarises new sessions and days first
argument-hint: "[nosum] - open without summarising new sessions"
---

Open the session history chart (`tools/histogram.js`, B-084, B-085 and B-087; it opens on the timeline; this command was `/histogram` until B-088; [session analytics](knowledge/maintainer/session-analytics.md), "Session Timeline Chart") for the author. Keep it quick: no task list, and a one-line reply.

Summaries are written automatically (B-093): every session start runs `node tools/histogram.js auto --background`, at most once an hour, and each day is summarised once it is over. This command only catches up on what came since.

1. Unless the argument is `nosum` (it is: "$ARGUMENTS"), run `node tools/histogram.js auto` in Bash with a 10-minute timeout. It summarises the sessions and finished days still missing a summary through Haiku itself (no subagents) and prints one line per round and a last line with the counts. It may answer "skipped": another run is summarising (the background one: say so; its results show on the chart's next load), or the meters are at the overflow line (say so; the summaries wait for the reset). Don't pass `--force` unless the author asks.
2. Open the chart with the Browser pane's `preview_start`, name `histogram` (from `.claude/launch.json`; it serves http://localhost:5179 and rebuilds from the transcripts on each load). If the server was already running, navigate to http://localhost:5179 to reload it.
3. Reply in one line: how many sessions the chart shows, how many sessions and days were summarised this time (or why none were), and any problems the run listed.
