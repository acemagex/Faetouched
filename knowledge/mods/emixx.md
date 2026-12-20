---
type: Mod
title: EMI++
description: An EMI addon that extends the item and recipe viewing experience with extra features.
resource: https://modrinth.com/mod/AWMWYMwC
tags: [recipe-info, utility]
mods: { emixx: "2.1.0" }
integrates: [emi]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-29T18:33:31Z }
sources:
  - id: emi
    resource: ../../minecraft/mods/emi-1.1.24+1.21.1+neoforge.jar
    title: Installed EMI jar, search classes
  - id: jar
    resource: ../../minecraft/mods/emixx-2.1.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/emixx
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/emixx/emixx-client.toml]
---

# What it adds

- An addon for EMI that enhances and extends the item and recipe viewing experience with additional features and improvements.[^jar]
- The Modrinth summary says only that it adds many features to EMI; the specific features are not listed in the sources.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Known issue: fast typing leaves the search unfiltered

Typing quickly into EMI's search can leave the whole index showing (the author: "igno" typed fast gave 53 pages instead of two entries; typed slowly it worked; recorded 2026-11-29). Cause, read in the jars:[^jar][^emi]

- EMI runs every keystroke's search on its own thread; `EmiSearch.apply` publishes a result only from the newest worker, under a lock.
- EMI++'s `SearchWorkerMixin.afterSearch` is injected at `@At("TAIL")` of `SearchWorker.run()`, so it runs after every worker that finishes its loop, stale ones included. It reads the shared `EmiSearch.stacks`, regroups it (filtering with `List.contains` on the whole search source, slow for a big list) and writes `EmiSearch.stacks` back, with no lock and no check that its worker is still the newest.
- So an early keystroke's regrouping (a one-letter query matches nearly everything and takes longest) can finish after the last keystroke's and overwrite the right result. No search error is logged.
- EMI++ 2.1.0 (2026-07-19) is the newest release on Modrinth (checked 2026-11-29); no fix upstream. Fixed in the pack by [Faetouched Fixes](../../fixes/docs/index.md) 1.3.0's `emi_search_order` (B-083, 2026-11-29; not yet tested in game).

# Dependencies

- **Requires:** [EMI](/mods/emi.md).[^jar]

# Config

- [emixx/emixx-client.toml](../../minecraft/config/emixx/emixx-client.toml): a stale leftover: EMI++ 2.1.0 knows none of its keys, per the [config drift report](../../reference/research/2026-11-12-config-drift.md) (2026-11-12).

# Integration points

- [EMI](/mods/emi.md): an EMI addon with an EMI plugin class that extends EMI's interface.[^meta][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: utility).

# Open questions

- Which features it adds is not documented in the sources. Check in game.

[^jar]: Installed jar `emixx-2.1.0.jar`, META-INF/neoforge.mods.toml (description, dependencies); bytecode and annotations of `concerrox/minecraft/emiplusplus/mixin/SearchWorkerMixin` (2026-11-29).
[^emi]: Installed jar `emi-1.1.24+1.21.1+neoforge.jar`, bytecode of `dev/emi/emi/search/EmiSearch` and `EmiSearch$SearchWorker` (2026-11-29).
[^modrinth]: Modrinth project summary for `emixx`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
