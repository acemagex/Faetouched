---
title: "Nock Documentation"
summary: "Standalone technical documentation for Nock (0.6.0): bows carved from a stave and made by the bend, and arrows put together and tapped true."
kind: router
status: active
updated: 2026-12-25
covers:
  - suite/nock/gradle.properties
  - suite/nock/build.gradle
---

# Nock (`0.6.0`)

Bow and arrow making by hand for NeoForge 1.21.1 (`nock`, `dev.acemagex.nock`, MIT). A stave is set up in the world and carved to a rough bow, which goes on a tillering stick. Its string is drawn down by hand, the limbs bend, and a part that stays flat is scraped with a knife until the whole bow bends alike. Then it is strung on the same stick, and how heavy and how even it is decides how it shoots. Worn out, it loses only its string and is strung again.

An arrow is put together from a head, a wood and feathers on a fletching table. It turns there on two rests, and a part that swings is tapped until it stands still. There is no menu screen.

Requires Heddle `>= 0.26.1` and Stint `>= 0.14`. With EMI there are pages for each step and for what each part of an arrow does.

**Every number, material, model and sound is a placeholder.**

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [architecture.md](architecture.md) | spec | The bend rule, a pull as a function of time, stringing, the longbow, the stick and its picks, what is saved and sent, commands, art and sound files |
| [arrows.md](arrows.md) | spec | The turning arrow and its taps, the stint, what each part does in flight, art and sound files |
| [staves.md](staves.md) | spec | Where each part comes from in survival, carving a stave, the grades and what each step keeps, the pages in EMI |
| [testing.md](testing.md) | guide | JUnit tests, server rows and their faults, and what only a client shows |

The design is [Bows by the Bend](../../../knowledge/gameplay/professions/bows-by-the-bend.md).
