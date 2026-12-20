---
type: Decision
title: 0001 Instance folder is the project root
description: The Prism instance folder doubles as the git repository; no move to D:.
tags: [setup, git, prism]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-09T00:00:00Z }
verified: { by: human:acemagex, at: 2026-10-09T19:31:43Z }
---

# Context

The pack lives as a Prism Launcher instance. Moving it to `D:\Modding\Faetouched` and leaving a directory junction in Prism's instances folder was considered.

# Decision

Keep the instance where Prism put it and use the instance folder as the project root. Project files (`CLAUDE.md`, `knowledge/`, `reference/`, `tools/`, `.git/`) sit beside `instance.cfg` and `minecraft/`, and Prism ignores them.

# Consequences

- One git repository and one Claude Code folder cover both the knowledge base and the pack files.
- Claude can read logs and crash reports in place.
- Using Prism's **Delete** on this instance would delete the project too. GitHub holds the backup, so push after each session.
- When exporting from Prism, check the file list. Project files and `.git/` shouldn't ship with the pack.

# Revisit if

- C: runs short on space, or the author wants all modding work on D:.
