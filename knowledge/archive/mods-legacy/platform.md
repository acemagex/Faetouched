---
type: Mod
title: Platform
description: Cross-platform library based on Architectury for Forge and Fabric APIs.
resource: https://modrinth.com/mod/i6fiqm5y
tags: [library, utility]
mods: { platform: "1.4.2" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Platform-neoforge-1.21.1-1.4.2.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/platform
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/platform-client.toml]
---

# What it adds

- Cross-platform library mod based on Architectury, giving access to both Forge and Fabric APIs.[^jar]
- Has a client config.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Rotten Creatures](/mods/rottencreatures.md).[^meta]

# Dependencies

- **Required by:** [Rotten Creatures](/mods/rottencreatures.md).[^meta]

# Config

- [platform-client.toml](../../../minecraft/config/platform-client.toml): a stale leftover that Platform 1.4.2 doesn't read (no `emissive` in the jar), per the [config drift report](../../../reference/research/2026-11-12-config-drift.md) (2026-11-12); both confirmed in the jar.

# Integration points

- None found.

# Test pack

`test`: required by [Rotten Creatures](/mods/rottencreatures.md), which is in the test pack.

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar Platform-neoforge-1.21.1-1.4.2.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for platform, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
