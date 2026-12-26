---
title: "Gobo: the Spell Editor"
summary: "Gobo's window, its two elements in Photon's lists, where spell files lie, what isn't opened, how it joins Photon without a mixin, and what is to come."
kind: spec
status: active
updated: 2026-12-25
covers:
  - suite/gobo/src/main/java/dev/acemagex/gobo/Places.java
  - suite/gobo/src/main/java/dev/acemagex/gobo/client/**
depends_on:
  - suite/heddle/docs/spell-files.md
---

# The editor

It is Photon's editor: the same hierarchy, inspector, scene, timeline and resources, and whatever Photon adds to them later. Four things are ours.

## The two elements

**Spell moment**, in the list that adds an object to the hierarchy: `charge`, `release`, `flight`, `impact`, `linger` or `fade`. What lies under it plays in that moment of the cast. It has the most particles it may show, and the ticks it was made for (0: as long as its longest effect goes once). A new spell has all six; one with nothing under it counts as not there.

**Gem or wood**, in the dropdown of every colour over a life, beside Photon's own kinds: whose colour it is, how white it begins, how opaque it ends, how much it glows. The preview shows the very gradient that Heddle gives a cast, in violet for the gem and light brown for the wood.

Both are also in the lists of Photon's own editor, where they mean nothing: use them in Gobo's window.

## The panel "Spell"

- **The ID** that the open file answers to, or that it isn't saved yet, or that the game never reads it where it lies.
- **Whether the game can play it, and if not, why,** in the words a cast would put in the chat. It is Heddle's own check, looked at once a second while something changes.
- **One moment alone** in the preview, or the whole cast at once. A press begins it anew. Nothing of it is saved.

## Files

- They lie in `<assets>/<namespace>/heddle_effects/`, at any depth. The assets folders are Heddle's `live_effect_folders`, first of all `kubejs/assets`; a new file goes to the first.
- **They are text**, sorted, so git shows what changed, and saving again without a change writes the same. A save puts the whole file in place in one step: Heddle, which looks at the folder meanwhile, never finds half of one.
- **Opening the editor turns Heddle's live reading on** until the game is closed, as `/heddle effects live on` does. So a cast shows what was just saved.
- **Open** (also Ctrl+O) begins in those folders. **New** in the File menu has no name yet; Save asks for one. Photon's own file kinds and its Export to `.fx` are not in the menu: Photon alone can't read our elements.
- **A picture from the same namespace** is written by the name that the pack serves it under, since the namespace's folder is its home in LDLib2 from then on. Not so for the game's namespace, a mod's, or one that has files in `ldlib2/assets`: those would be hidden.

**What isn't opened:** text that is no spell file, and a file with something in it that this game's Photon doesn't know, as from a newer version. Photon would leave that out without a word, and saving would lose it. A window says what it is. A spell that Heddle refuses for another reason does open, to be mended.

**Leaving:** the minimise button goes back to the game and keeps everything; `/gobo` brings it back. The close button asks about unsaved changes. If the game puts another screen over the editor, such as the one for a death, what wasn't saved is gone; so it is in Photon's. In a window of its own (a button in the title bar) it stands beside the game.

## How it is joined to Photon

No mixin, and none of Photon's code. The elements are found by LDLib2's annotation (`@LDLRegisterClient`). For the colour, a maker of rows with a higher priority than Photon's hands Photon's own row a longer list of kinds. The window is a subclass of `FXEditor`, the file kind one of `FXProject`. Photon promised none of these classes, so an update can break the editor; it breaks no spell, since the game plays without Gobo.

The names of the fields in `SpellMoment` and `SpellColour`, and the names they are registered under, stand in every saved file, and Heddle reads them: they may not change.

**How it is proved:** `Places` by unit tests; the window by the `gobo` scene of [the proofs](../../../prototypes/photon-effects/README.md), which types the commands, presses the buttons, saves a change and casts it, in a small hidden client.

## Still to come

The Cast panel: a cast from hand to creature in the preview, the gem and wood of real items, the spell's sounds, and what each moment draws beside its cap. Then plain starting points to copy from. The order is in [the design](../../../knowledge/technical/photon-effects.md#build-order).
