---
type: Mod
title: spark
description: A performance profiler for clients and servers (CPU sampling, memory, tick times), read through its reports.
resource: https://modrinth.com/mod/l6YH9Als
tags: [performance, utility]
mods: { spark: "1.10.124" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/spark-1.10.124-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml, read 2026-11-17
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (Modrinth summary, categories, sides)
  - id: worldgen
    resource: /systems/worldgen.md
    title: Worldgen, its performance test plan
---

# What it adds

- Its description: "spark is a performance profiling plugin/mod for Minecraft clients, servers and proxies."[^jar]

# Role in the pack

Installed for performance tests: [Worldgen](/systems/worldgen.md)'s plan profiles with spark during pregeneration.[^worldgen] `tools/spark-report.js` reads its reports, and the [stack limits report](../../../reference/research/2026-11-11-stack-limits.md) plans spark scenarios.

A link made with the client-side `/sparkc` live profiler holds no saved data unless it is stopped with `/sparkc profiler stop`; use `/spark profiler start --thread *` and stop it, so a report is saved. Seen in a session; not checked in the jar. (`README.md` gives start and stop `--save-to-file`.)

# Dependencies

- None besides NeoForge and Minecraft.[^jar]

# Config

Its config lives in the main folder's `minecraft/config/spark/`, not in git yet.

# Integration points

- None.

# Test pack

`full`: adds no blocks, items, fluids or entities. Optional on both client and server.[^meta]

# Open questions

- None yet.

[^jar]: Installed jar `spark-1.10.124-neoforge.jar`, read 2026-11-17.
[^meta]: `reference/mod-meta.json`: Modrinth summary, categories and sides.
[^worldgen]: [Worldgen](/systems/worldgen.md), its performance test section.
