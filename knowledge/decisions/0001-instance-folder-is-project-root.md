---
title: "0001 Instance Folder Is Project Root"
summary: Keep the Prism Launcher instance folder as the git repository root rather than moving the pack to D: with a directory junction.
kind: decision
status: active
updated: 2026-12-20
---

# 0001 Instance Folder Is Project Root

## Context

The modpack runs as a Prism Launcher instance. Moving the repository to `D:\Modding\Faetouched` and leaving a directory junction inside Prism's instances folder was considered.

## Decision

Keep the instance where Prism created it and use the instance folder directly as the git repository root (settled 2026-10-09). Project folders (`AGENTS.md`, `CLAUDE.md`, `knowledge/`, `reference/`, `suite/`, `fixes/`, `tools/`, `.git/`) sit beside `instance.cfg` and `minecraft/`, and Prism ignores them.

## Consequences

- One git repository covers both the pack files and documentation/tooling, letting agents read live logs and crash reports in place.
- Deleting the instance inside Prism would delete the local repo — push branches to GitHub regularly.
- Pack exports must exclude non-Minecraft project folders and `.git/`.

## Revisit If

- Drive space on `C:` runs short, or all modding repos need to consolidate on `D:`.

## Sources

- Archived v1 ADR: [0001-instance-folder-is-project-root.md](../archive/decisions-v1/0001-instance-folder-is-project-root.md).
