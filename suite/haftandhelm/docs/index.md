---
title: "Haft and Helm Documentation"
summary: "Standalone technical documentation for Haft and Helm (0.1.0): tools made of parts, each wearing through named states from data."
kind: router
status: active
updated: 2026-12-23
covers:
  - suite/haftandhelm/gradle.properties
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/HaftAndHelm.java
---

# Haft and Helm (`0.1.0`)

Tools and armour made of parts, where each part wears in its own visible way and is mended rather than replaced. A standalone NeoForge 1.21.1 mod (`haftandhelm`, `dev.acemagex.haftandhelm`, MIT) that needs Heddle `>= 0.20.0` on both sides.

The mod supplies the item class, the wear and its rules. A pack registers the items and writes their parts, states and causes as data. A worn part changes only its words so far: symptoms and mending are not built, nor is armour.

| Doc | Kind | Scope |
|---|---|---|
| [item-class.md](item-class.md) | reference | Registering an item, why nothing uses it up, where wear is kept, commands, what other mods make of it |
| [data-files.md](data-files.md) | reference | The part, tool and cause files, and the mod's rule types |
| [testing.md](testing.md) | guide | Plain tests, server rows, faults, the Deployer rows, the test switch |
