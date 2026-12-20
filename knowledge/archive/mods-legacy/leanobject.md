---
type: Mod
title: Lean Object
description: Deduplicates the immutable objects Minecraft and mods recreate, to speed up lookups and cut memory (removed 2026-10-28).
resource: https://www.curseforge.com/projects/1703183
tags: [performance]
status: deprecated
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/leanobject-1.21.1-26.9.2-neoforge.jar.disabled
    title: Installed jar, mod metadata
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/leanobject.toml]
---

# What it adds

- Deduplicates immutable objects that Minecraft and mods create over and over, so one shared instance replaces thousands of copies.[^jar]
- With each value stored once, equality checks become reference compares and hashing becomes an identity hash, which the jar says makes registry, tag and recipe lookups cheaper.[^jar]
- Covers resource keys, tag keys, resource locations, ingredients, NBT compound and list tags, and the client model bakery; an Applied Energistics 2 key feature is skipped without that mod.[^jar]
- Every feature is written to its config on first launch and can be switched off there.[^jar]
- While its resource-location feature is on, it turns off FerriteCore's model-resource-location cache, because both would redirect the same call.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [Ferrite Core](/mods/ferritecore.md); Applied Energistics 2 (not in the pack).[^jar][^meta]
- **Bundled in the jar** (plain text): a FastCollection jar.[^meta]

# Config

- [leanobject.toml](../../../minecraft/config/leanobject.toml) - Per-feature on/off switches, as described in the jar.

# Removed

Removed from the instance on 2026-10-28 by the author, cleaning up the pack; it was already disabled. The jar and its `.index` entry are gone, so the `jar` source in the frontmatter no longer exists.

# Why it's disabled

Reason not recorded. It was one of the nine mods disabled in commit 5eb630f, whose message lists the mods but gives no reason.

# Open questions

Lean Object was disabled in commit 5eb630f (2026-10-09, reason not recorded) and removed on 2026-10-28: these lines stay as the record and won't be checked.

- Why it is disabled: reason not recorded.
- Whether it conflicts with FerriteCore or other mods is unknown.

[^jar]: Installed jar leanobject-1.21.1-26.9.2-neoforge.jar.disabled, mod metadata.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
