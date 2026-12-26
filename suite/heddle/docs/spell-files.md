---
title: "Heddle Spell Files: a Spell's Visuals Made in Photon"
summary: "Spell files (.spellfx, 0.28.0): Photon projects with a cast's moments and gem and wood colours, how Heddle plays them, and the plain mark."
kind: spec
status: active
updated: 2026-12-25
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/effect/SpellFile.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/effect/SpellColour.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/effect/SpellEffects.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/compat/photon/client/PhotonSpells.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/client/SpellFiles.java
depends_on:
  - suite/heddle/docs/effect-files.md
---
# Spell files

A spell file is one spell's effects, made in Photon: `assets/<namespace>/heddle_effects/<path>.spellfx`. It is a project of Photon's editor saved as text (SNBT), with two elements of its own, and Heddle plays it in Photon. **The editor that writes them is [Gobo](../../gobo/README.md)**; without it Photon's own editor doesn't know the two elements, and loses them when it saves. A game that only plays spells needs no Gobo. Layers, which need no Photon, are in [effect-files.md](effect-files.md).

## What is in it

**A Spell moment** (`type: "spell_moment"`) is an object at the top of the project that says when in a cast everything under it plays. Its own place, turn and size count for all of it.

| Key of its `data` | Means | Left out |
|---|---|---|
| `moment` | `charge`, `release`, `flight`, `impact`, `linger` or `fade`, as in a layered file | refused |
| `most` | the most particles at once, shared among its emitters | 200 |
| `length` | the ticks it was made for | as long as its longest emitter, light, fog volume or timeline goes once |

**A Spell colour** (`type: "spell_colour"`) stands wherever Photon takes a colour over a life:

| Key of its `data` | Means | Left out |
|---|---|---|
| `of` | `gem` or `wood`: the colour the spell is cast in. No gem is white, no wood is the gem's | refused |
| `white` | how far it begins towards white, 0 to 1; it ends in the colour itself | 0 |
| `fade` | how opaque it ends, 0 to 1; it begins at 1 | 1 |
| `glow` | brightness; above 1 it blooms | 1 |

**How it is made to fit:** a moment points up (+Y), which Heddle turns to the place's direction, or to where a `flight` moves. Between two points it is made one block long, and is stretched to the distance: what is stretched is where its sprites begin, and they keep the size they were made in. An emitter in Photon's scaling mode `Local` takes neither the stretch nor the scale. The effect's scale makes the whole moment larger; one in the mode `Shape` then covers more ground with sprites of the same size. A light's range grows along.

## How it plays

- **By ID, as a layered file:** `x:firebolt/impact` plays the `impact` of `x/heddle_effects/firebolt.spellfx`. A plain effect file under the very ID goes first, then the spell file, then a layered file of the same name. One file answers for the whole spell: a moment it leaves out, or has empty, shows nothing, and no word is said. A file in which every moment is empty can't be played.
- **`charge`, `flight` and `linger`** are held for as long as the caller says, and `fade` follows by itself after the `linger`, or after the `impact` where there is no `linger`. What is in the air at the end lives out its life, for 20 seconds at most: Photon would keep a sprite that a file has frozen for ever.
- **A `charge` with a `length`** is played faster or slower, so that it is full as the wind-up ends.
- **Timeline tracks** go with the moment of the object they move, in a control track each clip by its own object. A sound, a post effect or a signal moves none, so it lies in a track group named after its moment, which the file must have.
- **Far from the world's origin** it stands exactly where the caller says, and moves without a jitter: Photon 2.2.14, the least that Heddle takes, gives each effect an origin of its own there.
- **After a resource reload,** which throws every particle away, a held moment begins again.
- `photon_colour` has no say over spell files.

## When it can't be played

A spell never shows nothing without a word. In place of a moment that can't be played there is **the plain mark**, `heddle:plain_mark`: a small layered effect in the cast's colour, which a resource pack may replace. The chat and the log name the file and the reason, once until the files are read again (the author's decision, 2026-12-25). With `effect_sprites` at 0 only the words are left.

| Reason | |
|---|---|
| The file is not there | An ID that ends in a moment's word, with no file of any kind. A plain ID with no file is one line in the log |
| Photon is not there, or is older than the one that saved the file | An older file is brought up to date by Photon as it is read |
| Photon does not know something in it | Photon alone would leave the object out, or take the value as 0 |
| Photon fails as it starts | It isn't tried again until the files are read again |
| It holds what it may not | Below |

While files are read live, one that was read before and can't be now plays on in its last good form, and the chat says why.

**What a spell file may not hold:** an object under no Spell moment; two Spell moments for one moment, or one under another object; another effect placed inside it, also in a sub-emitter, since that would play past the spell's colours; anything that points at an object of another moment; a track that moves the whole project; sections or a release point of the timeline, which belong to the whole project. What is switched off or muted counts as not there, and so does a moment that holds nothing else.

## Making and looking

The commands of [effect-files.md](effect-files.md) work for both kinds: `/heddle effects preview <namespace>:<name>` shows a spell file over and over and reads it again when it is saved, `list` names its moments, `cost` its most particles. The line above the hotbar counts its sprites.

**Not yet:** the cap over all effects together (`effect_sprites`), the thinning by distance and the game's Particles setting count and touch layers only. A spell file is held by its own `most`; lights, trails and beams are not counted.

## For code

**An editor of spell files** asks `HeddleClientApi.spellFiles()` (`SpellFiles`, 0.29.0), so that it warns of what a cast would be refused for and shows the colours a cast is given: `parse` a text, `refusal` and `unread` of a project, `colour` in place of every Spell colour, the `folders` that are read live, and `readLive` to begin.

Nothing changes for a caller of effects: `EffectCall` with the gem's colour and `withSecond` for the wood's, a timed `EffectRun` for what lasts. `SpellFile` and `SpellColour` read and colour a file without Photon, and are tested so. Only `compat/photon/client/PhotonSpells` names Photon's and LDLib2's classes; what it throws ends in `SpellEffects`. What Photon throws **while** it plays comes from the game's own particle engine and stops the game, as for any particle.
