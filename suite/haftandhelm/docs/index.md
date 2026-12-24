---
title: "Haft and Helm Documentation"
summary: "Standalone technical documentation for Haft and Helm (0.2.1): tools of parts that wear through named states, show it, and are mended by hand."
kind: router
status: active
updated: 2026-12-23
covers:
  - suite/haftandhelm/gradle.properties
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/HaftAndHelm.java
---

# Haft and Helm (`0.2.1`)

Tools and armour made of parts, where each part wears in its own visible way and is mended rather than replaced. A standalone NeoForge 1.21.1 mod (`haftandhelm`, `dev.acemagex.haftandhelm`, MIT) that needs Heddle `>= 0.20.0` on both sides.

The mod supplies the item class, a mending bench's block class, the wear and its rules. A pack registers the items and the bench, and writes their parts, symptoms, mends and causes as data. Armour, and tools put together from parts by a player, are not built.

| Doc | Kind | Scope |
|---|---|---|
| [item-class.md](item-class.md) | reference | Registering an item, why nothing uses it up, where wear is kept, commands, what other mods make of it |
| [data-files.md](data-files.md) | reference | The part, tool, mend and cause files, symptoms, and the mod's rule types |
| [mending.md](mending.md) | reference | Mending in the hand and at a bench, what it leaves behind, model properties, the loader for marks laid over a tool, why no tool is lost |
| [testing.md](testing.md) | guide | Plain tests, server rows, faults, the Deployer rows, the test switch |
