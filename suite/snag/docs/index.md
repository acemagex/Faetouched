---
title: "Snag Documentation"
summary: "Standalone technical documentation for Snag (0.1.1): the hitch recorder that says in plain words what stuttered, and the table of what each mod costs."
kind: router
status: active
updated: 2026-12-28
covers:
  - suite/snag/gradle.properties
  - suite/snag/src/main/java/dev/acemagex/snag/**
---

# Snag (`0.1.1`)

Notices every hitch while you play and says afterwards what the game was doing, and which mod it was, when the evidence shows it.

It records by itself from the start of the game. **After a freeze type `/snag`:** it shows the last five standstills and a link to the page with all of them, `minecraft/logs/snag/latest.html`. `/snag costs` adds what each mod costs ([all commands and files](../README.md#in-the-game)). It runs on the player's side only, so not on a dedicated server, and only the `full` test pack has it. The causes known so far: [What Makes the Pack Hitch](../../../knowledge/technical/hitches.md).

| Page | Contents |
|---|---|
| [How Snag Sees Late Pictures](late-pictures.md) | The small steady stutter: when a picture is late, where its extra time went, what stays unknown, the list for scripts |
| [How Snag Finds and Judges a Hitch](how-it-judges.md) | What counts as a standstill, what is looked at, when a mod is named, the phrase list, the cost table and its limits, and how it was proved |

## Where It Lives, and Why

Snag is a suite mod of its own and needs no other (`standalone` in `tools/suite.js`). The other places were:

- **Faetouched Fixes:** holds repairs of other mods, each tied to exact versions ([ADR 0017](../../../knowledge/decisions/0017-faetouched-fixes.md)). A recorder repairs nothing and must go on working when any mod changes.
- **The profiling scripts (`prototypes/performance/`):** made for scripted runs and read by a script afterwards. They have no command in the game, no page for a player, and the automatic checks don't build them. They stay the tool for measuring; Snag took over what they taught.
- **A profiler from outside (spark):** shows where time goes on average. It doesn't say what happened at 21:43:10, and its reports are for people who read code.

As a jar of its own it can be put in and taken out without touching anything else.

## Packages

- **`look/`:** the beat of a thread, the pace of the pictures, how long a thread ran, the watcher that looks at it when it is late, Java's memory pauses and its count of stops, and the sampler behind the cost table. Plain Java, no Minecraft.
- **`judge/`:** whose code a stack shows, the verdict, where the extra time of a late picture went, the words, the list of the session and the page. Plain Java too.
- **`Recorder`:** both together. A test runs it on a made-up computer (`look/Senses`).
- **`client/`:** the only part that knows the game: four events, the names of the mods, the command and the files.
