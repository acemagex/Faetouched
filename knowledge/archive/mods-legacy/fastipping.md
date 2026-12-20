---
type: Mod
title: Fast IP Ping
description: Skips the slow reverse DNS lookup for server addresses that are literal IPs.
resource: https://www.curseforge.com/projects/904356
tags: [performance]
mods: { fastipping: "1.0.13" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/fast-ip-ping-v1.0.12-mc1.21.1-neoforge.jar
    title: Installed jar, mod metadata
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Removes the laggy reversed DNS lookup done for server addresses that are literal IPs.[^jar]
- Marked as a server-side mod in the pack list.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Config

No config files.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (no Modrinth categories).

# Open questions

- It is a CurseForge mod with no Modrinth page, so only the one-line jar description is known.
- Whether the fix matters for this pack (single player and a private server) is untested.

[^jar]: Installed jar fast-ip-ping-v1.0.12-mc1.21.1-neoforge.jar, mod metadata.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
