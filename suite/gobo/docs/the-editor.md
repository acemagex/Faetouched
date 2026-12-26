---
title: "Gobo: the Spell Editor"
summary: "Gobo's window, its two elements in Photon's lists, where spell files lie, what isn't opened, how it joins Photon without a mixin, and what is to come."
kind: spec
status: active
updated: 2026-12-26
covers:
  - suite/gobo/src/main/java/dev/acemagex/gobo/Places.java
  - suite/gobo/src/main/java/dev/acemagex/gobo/client/**
depends_on:
  - suite/heddle/docs/spell-files.md
---

# The editor

It is Photon's editor: the same hierarchy, inspector, scene, timeline and resources, and whatever Photon adds to them later. Four things are ours.

## The two elements

**Spell moment**, in the list that adds an object to the hierarchy: `charge`, `release`, `flight`, `impact`, `linger` or `fade`. What lies under it plays in that moment of the cast. It has the most particles it may show, and the ticks it was made for (0: as long as its longest effect goes once). A new spell has all six; one with nothing under it, or only what is switched off, counts as not there. Photon's **New** (right-click in the hierarchy) puts an object beside the one selected: drag it onto its moment.

**Gem or wood**, in the dropdown of every colour setting of an object that may be a gradient, beside Photon's own kinds (not in the timeline's colour tracks, a post effect or an emitter's custom data, where Photon asks nobody): whose colour it is, how white it begins, how opaque it ends, how much it glows. The preview shows the very gradient that Heddle gives a cast, in violet for the gem and light brown for the wood.

Both are also in the lists of Photon's own editor, where they mean nothing: use them in Gobo's window.

## The panel "Spell"

It lies under the hierarchy, in view all the time. Like Photon's panels it can be moved, and LDLib2 keeps the arrangement.

- **The ID** that the open file answers to, or that it isn't saved yet, or that the game never reads it where it lies.
- **Whether the game can play it, and if not, why,** in the words a cast would put in the chat. It is Heddle's own check, looked at once a second while something changes.
- **One moment alone** in the preview, or the whole cast at once. A press begins it anew. Nothing of it is saved. Sounds, signals and post effects of the timeline play all the same: they belong to no object.

## Files

- They lie in `<assets>/<namespace>/heddle_effects/`, at any depth. The assets folders are Heddle's `live_effect_folders`, first of all `kubejs/assets`; a new file goes to the first.
- **They are text**, sorted, so git shows what changed, and saving again without a change writes the same. A save puts the whole file in place in one step: Heddle, which looks at the folder meanwhile, never finds half of one.
- **No file is replaced without a question:** neither another spell, by Save As, nor the open one where another tab, a program or a git pull wrote it since it was opened or saved here.
- **A file is open once,** and its tab is named by its ID. Asked for again, it is shown in the tab that has it, as it was left; if another wrote it since, the editor offers to read it again.
- **Opening the editor turns Heddle's live reading on** until the game is closed, as `/heddle effects live on` does. So a cast shows what was just saved.
- **Open** (also Ctrl+O) begins in those folders, unfolded where the open spell lies. **New** in the File menu has no name yet; Save asks for one. Photon's own file kinds and its Export to `.fx` are not in the menu: Photon alone can't read our elements.
- **A picture from the same namespace** is written by the name that the pack serves it under, since the namespace's folder is its home in LDLib2 from then on. Not so for the game's namespace, a mod's, or one that has files in `ldlib2/assets`: those would be hidden. What a resource pack adds to such a namespace isn't seen in LDLib2's windows until the game is closed; in the game nothing changes.

**What isn't opened:** text that is no spell file, and a file with something in it that this game's Photon doesn't know, as from a newer version. Photon would leave that out without a word, and saving would lose it. A window says what it is. This goes by the kinds of objects, colours, shapes and the like: a new setting of a kind that this Photon knows isn't noticed. A spell that Heddle refuses for another reason does open, to be mended.

**Leaving:** the minimise button goes back to the game and keeps everything until the game is closed; `/gobo` brings it back. The close button asks about unsaved changes. **Two ways lose what wasn't saved, without a word,** as in Photon's own editor: closing the game while the editor is minimised, and another screen that the game puts over the editor, such as the one for a death. In a window of its own (a button in the title bar) it stands beside the game.

## How it is joined to Photon

No mixin, and none of Photon's code. The elements are found by LDLib2's annotation (`@LDLRegisterClient`). For the colour, a maker of rows with a higher priority than Photon's hands Photon's own row a longer list of kinds. The window is a subclass of `FXEditor`, the file kind one of `FXProject`. Photon promised none of these classes, so an update can break the editor; it breaks no spell, since the game plays without Gobo.

LDLib2 ticks only what is in view: a panel that is a tab behind another stands still until it is chosen. So whatever must be up to date lies in the open, or looks anew when it is pressed.

The names of the fields in `SpellMoment` and `SpellColour`, and the names they are registered under, stand in every saved file, and Heddle reads them: they may not change.

**How it is proved:** `Places` by unit tests; the window by the `gobo` scene of [the proofs](../../../prototypes/photon-effects/README.md), which types the commands, presses the buttons, saves a change and casts it, lets another write the open file, and saves over and beside others, in a small hidden client.

## Still to come

A copy of what wasn't saved, kept for the next start.

The Cast panel: a cast from hand to creature in the preview, the gem and wood of real items, the spell's sounds, and what each moment draws beside its cap. Then plain starting points to copy from. The order is in [the design](../../../knowledge/technical/photon-effects.md#build-order).
