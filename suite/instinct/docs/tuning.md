---
title: Tuning a Creature in the Game
summary: "Turn every number of a creature's files while it lives: the panel and the full screen, what holds when, saving, and what is refused."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/core/tune/**
  - suite/instinct/src/main/java/dev/acemagex/instinct/client/tune/**
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Tuner.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/TuneNet.java
  - suite/instinct/src/main/resources/dev/acemagex/instinct/core/tune/dials.json
depends_on:
  - suite/instinct/docs/debug-view.md
  - suite/instinct/docs/data-formats.md
---

# Tuning a Creature in the Game

Turns the numbers of a creature's files while it lives, switches parts of what it does off, and has it do something now. For operators (level 2). The numbers need Instinct 0.36.0 on both sides; the marks in the debug view need 0.37.0, and the switches 0.38.0.

## Using it

| Key | What |
|---|---|
| F6 | the numbers at the side, then over all of the screen, then off |
| F4 | gives the panel at the side the mouse, and the game again |
| Escape | back to the game; the panel at the side stays |
| Left, Right | a step down or up for the number last pointed at; ten with Shift |

Both keys can be changed under Instinct in the key settings. The game goes on in either. The panel lies at the lower right, clear of the hotbar, of the [debug view's](debug-view.md) Choices and of a minimap at the upper right. The keys for looking back, else over the hotbar, stand at the top of the screen while it is shown.

It begins with the kind of the nearest creature that has a mind, within 64 blocks. A number has a slider and its value: drag the one, or click the other and type. A value past the slider's ends can be typed. What is turned is amber, with its old value before it, and a mark on the slider stays where the file has it. The full screen shows the words of every number, a search over all of them, and a list of what is turned and by whom, each with a way back.

## Joined to the debug view

Pin a creature of the kind with F7, and the [debug view](debug-view.md) and the numbers show each other. While you play with the panel open, Choices is hidden, since it would hide the creature too: it is back with the mouse (F4), while stopped (F8), and without the panel.

- **On the ground:** the number last pointed at has an amber ring if it is a distance, and the ring moves while the slider does. It lies round the creature, behind it for what counts there alone, or round its home for its area. Without a pin it is round the nearest of the kind. No ring means that the number is no distance, or that its home isn't known: the Senses layer tells that.
- **On its slider:** a green tick is what the creature has just now of what the tree holds the number against, such as its gap to its prey, and the words say it. Drag the number across the tick, and the condition turns.
- **In Choices:** each door that asks for the number has an amber edge, and the comparison is underlined.
- **From Choices back:** with the mouse free (F4), click a door there, and the panel shows its numbers, those of the facts in it, and the door's own switch.
- **While stopped with F8,** the ticks and the marks are those of that moment. The words say what the number was then, if it is another now.

## Trying it without, and now

"What it does" lists the creature's states, and a click on one unfolds its doors. A state's own topic has them over its numbers.

- **The green box switches a state or a door off.** No creature of the kind enters it any more, by any door; one that is in it finishes it. In Choices such a door says that it is switched off. A state that ends must lead somewhere, so what is switched off is entered all the same once nothing else is left for it (the others rest, or need what isn't there). The words name such states, and Choices shows it open then.
- **"Now" has one creature do it:** the one that the debug view looks at, else the nearest. It leaves what it does at once and goes there, whatever its doors, rests and needs say. If the state asks for what isn't there, such as someone to hit, it ends as it always does then. Its doors decide from there on: to keep it out of the next state, switch that off.
- **Neither is ever saved.** "All back" switches everything on again too. `/reload` keeps what is off, and leaving the world does not.

## What can be turned

- **The tree:** all its `numbers`, and what a state says as a bare number: `most`, `rest`, and the settings of its tasks and of `while`. A bare number inside a fact is not shown: name it under `numbers`, and it is.
- **The body, the group's file and the guardian's:** the numbers that `core/tune/dials.json` lists, with name, unit, words and ends. **A new number in one of these formats needs a line there.** Paces belong to the clips that are played at them, and their words say so: another pace alone makes feet slide.

They are sorted by what they do: a number of the tree by the state whose doors and tasks use it, and what decides whom it notices by itself. The explanation is the number's `says`, and its unit is the first word of that where it is one ("blocks", "ticks").

## What holds when

- **From the next tick on, for every living creature of the kind.** Its mind goes on: state, memory and clocks stay. A task that runs already keeps the bare numbers it began with until its state begins again; named numbers hold at once. One on its way walks on by the new body. The edge of a guardian that is there already stays where it was settled, though the tree's doors and the ring go by a new radius at once: call it anew to see the whole of it.
- **The checker judges first** (`Trees.tune`): all files that the number touches are checked again. If anything is wrong, nothing is changed, and the panel says what in the checker's own words. Nothing goes below 0 that is not below 0 in its file. While a file is refused by `/reload`, its creatures go on by what it said before, and none of its numbers can be turned until it is mended.
- **Nothing is kept until it is saved.** What is turned is gone when the world is left. `/reload` keeps it, on top of the files as they are then; what no longer fits them is dropped, and the game's log says so.
- **The game's log says who turned what,** once a number has rested for a second. A creature's own log holds a line for each value ([the log](data-formats.md#the-log)), so it plays again to the same end.

## Saving

Save writes each number into the file it came from: the letters of the number, and no others. A file is looked for where the game read it: in `kubejs/data`, or as a folder in the world's `datapacks` or in the game's; one in a jar or a zip cannot be written. If the file on the disk is another than the one the game read, it is left alone and the panel says so: `/reload` first.

## Cost

While nobody has it open, the server's tick asks two things whether they are empty, and nothing is sent. Opening it sends one kind's numbers once. A dragged slider sends a value every second tick at the most; each is a check of the files it touches, about 1.2 ms for the Leshy's tree, the pack's largest.

On the screen, in one run in the pack (1920 by 1080, shaders on): the panel took 0.15 ms of a frame, and the full screen about 0.7 ms (4.4 beside 3.7). The full screen has the game allocate twice as much as without it (408 beside 207 MB a second); no frame took longer than 10 ms by it. The server's tick showed no difference.

## How it is held

`TuneTest`: only the number changes in the text, a mind goes on, a log plays again and doesn't without its line, every number of the pack's creatures can be turned, and what is switched off is not entered. The rows `tune`, `tune-save` and `tune-try` do it on a server, refused values and one who may not included; `tune-load` loads other files under it, some that can't be read.
