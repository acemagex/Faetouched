---
title: "Gobo Documentation"
summary: "Standalone technical documentation for Gobo (0.1.0): the spell editor, which extends Photon's own and saves what Heddle plays."
kind: router
status: active
updated: 2026-12-25
covers:
  - suite/gobo/gradle.properties
  - suite/gobo/src/main/java/dev/acemagex/gobo/Gobo.java
---

# Gobo (`0.1.0`)

The spell editor: Photon's own effects editor with a cast's moments, the colours of its gem and wood, and files as text.

| Page | Contents |
|---|---|
| [The Editor](the-editor.md) | The window and its panel, the two elements, where files lie, what isn't opened, how it is joined to Photon, and what is still to come |
| [Spell files](../../heddle/docs/spell-files.md) (Heddle) | What stands in a file, how a cast plays it, and why one is refused |
| [Photon as the Effects Backbone](../../../knowledge/technical/photon-effects.md) (pack) | Why Gobo is a mod of its own, its licence, and the packages that follow |

## Packages

- **`Places`:** which file answers to which ID, and which folder may be the home of its namespace. Plain Java, tested without a game.
- **`client/`:** everything else. It names Photon's and LDLib2's classes, and of Heddle the api alone.
