---
type: Mod
title: EmiAccelerator
description: Caches EMI's stack list on disk to cut reload time.
resource: https://modrinth.com/mod/tcEn0k7K
tags: [recipe-info, optimization, utility]
integrates: [emi]
testpack: full
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/emi_accelerator-1.1.4.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/emiaccelerator
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/emi-accelerator/]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.1.4, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

- Caches the EMI item stack list to disk and defers search index building to a background thread, which reduces EMI reload time.[^modrinth]
- Provides diagnostics and command control for managing the cache.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Known issue: the cache hides new items

The cache key is only a SHA-256 of the sorted `modId:version` list, and on a hit it cancels EMI's own reload, so EMI's index stays a snapshot (`EmiStackCache.computeModHashBytes` and `EmiStackListMixin.onReloadHead`, read in the jar on 2026-11-21).[^jar] Anything registered without a mod change (Multiblocked2 machine files, KubeJS startup blocks and items) is missing from EMI until the cache is rebuilt, although `/give` and creative tabs show it. Seen 2026-11-21: the cache dated from 00:35, `mbd2:new_machine` was made at 18:20, and the next launch logged `CACHE HIT, cancelling reload, 14792 stacks` (`minecraft/logs/latest.log`).

- Rebuild it in game with `/emiacc reload --force` (it clears the cache, then reloads; plain `/emiacc reload` reuses the cache). The argument layout is read from the command's literals, not yet run.
- Or recycle `minecraft/config/emi-accelerator/stack-cache.emic` with `tools/recycle.ps1` before launching.
- `cache.enabled=false` in `emi-accelerator.txt` ends the problem at the cost of the faster reload; not changed (the author's call to make).
- **Fixed in the pack** (B-082, 2026-11-29; not yet tested in game): [Faetouched Fixes](/mods/faetouched_fixes.md) 1.2.0's `emi_accelerator_registry_key` adds every item and block id to the cache key, so a new registration rebuilds the cache once by itself.

# Dependencies

- **Requires:** [EMI](/mods/emi.md).[^jar]

# Config

- [emi-accelerator/](../../../minecraft/config/emi-accelerator/), holding emi-accelerator.txt and generated files (reload-timings.json, stack-cache.emic)

# Integration points

- [EMI](/mods/emi.md): an EMI addon that caches EMI's item stack list and builds its search index in the background.[^modrinth][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization, utility).

# Open questions

- Does `/emiacc reload --force` bring `mbd2:new_machine` into EMI? (The fix above, untested.)
- Its Modrinth project `tcEn0k7K` answered 404 on 2026-11-29 (`mod-meta.ps1` kept its old Modrinth data): removed or hidden, cause unknown. The installed 1.1.4 jar is unaffected; check before relying on updates from Modrinth.

[^jar]: Installed jar `emi_accelerator-1.1.4.jar`, META-INF/neoforge.mods.toml (description, dependencies); bytecode of `EmiStackCache`, `EmiStackListMixin` and `EmiAcceleratorCommand` (2026-11-21).
[^modrinth]: Modrinth project summary for `emiaccelerator`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
