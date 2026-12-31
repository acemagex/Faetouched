---
title: "Haft and Helm Forms: What Lies on One"
summary: "How pieces on a fitting form open to every player are kept, why a crash neither doubles nor loses one, and how half a seam goes with its piece."
kind: reference
status: active
updated: 2026-12-31
covers:
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/form/**
  - suite/haftandhelm/src/main/resources/META-INF/accesstransformer.cfg
depends_on:
  - suite/haftandhelm/docs/mending.md
  - suite/stint/docs/carving-and-tracing.md
---

# What Lies on a Form

A fitting form is a stand on which armour is put together, and anyone may lay a piece there or take one off. **The form itself is not built.** Here is how its pieces are kept, which nobody sees.

## No Crash Doubles or Loses a Piece

The game saves a player every few minutes and a changed chunk within seconds. A piece that goes from the one to the other can be in both after a crash, or in neither. [A tool on the mending bench](mending.md#a-tool-is-never-lost) stays in its owner's own save, but a form is open to all, so it needs another way.

**Each form has a small file of its own:** `data/haftandhelm/forms/<namespace>/<dimension>/<x>.<y>.<z>.dat` in the world's folder. A move is made in this order, within one tick:

1. The form's file is written, with the piece and the number of this move: how many moves this player has made on forms.
2. The piece leaves the hand, or comes into the pack.
3. The player is saved, with the same number (the attachment `haftandhelm:form_moves`).

As the world opens, each move in a form's file is compared with its player's save:

| A crash came | The player's save | So |
|---|---|---|
| Before 1 was done | Without the move | The form's older file stands, and the player has what they had |
| Between 1 and 3 | Has a lower number | The move is taken back: a laid piece is still in the pack, a taken one lies there still |
| After 3 | Has the number | The move is made |
| The player has no save at all | None | The form keeps the piece |

- **In a world of one's own the game reads its owner from `level.dat`** and not from their file, so there both are written.
- **What cannot be written does not move:** a full disk, or a piece the game cannot save. The player keeps it.
- **What cannot be read stays as it is.** A piece whose mod is away keeps its place and cannot be taken until the mod is back. A form whose whole file is broken, or was written by a newer version, cannot be used, and its file is not touched.
- **Work done on a piece** (a seam, a rivet) is saved when the world is, so a crash can cost a few minutes of sewing, but no piece.

`WorldForms` lays and takes for a player, and `Forms.work` changes a piece where it lies.

**What this does not cover:**

- **What a player did elsewhere just before.** The game writes a chest's chunk up to some ten seconds late. A piece taken from a chest and laid on a form at once is on the form and, after a crash in those seconds, in the chest as well.
- **A power cut.** The form's file is on the disk when a move goes on; the player's file is only handed to the system, which may write it a little later.

**Left for the form to do:** what lies in a file whose block is gone (a crash can come before a new form's chunk is saved) has to be given back as its place loads. And what falls to the ground from a broken form is saved by the game, as what falls from a chest is.

## Half a Seam Goes With Its Piece

How far each seam is sewn is on the piece, in the component `haftandhelm:half_seams`: the seam's name, the stretches sewn, and how well. So the piece can be lifted, stored, and laid on another form, and [Stint's trace](../../stint/docs/carving-and-tracing.md#beginning-part-way-0300) goes on where it was left. A seam not begun leaves nothing on the piece, which then stacks with others of its kind.
