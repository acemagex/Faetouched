# Magic editor

The visualizer's tab for Cantrip's data files: spells, gems, glyphs, pairs, frames, woods, enchantments, curios, statuses, recharge profiles and tags. For the author, the page **How this works** in the tab is the help. This page is for whoever changes the code.

It holds no rule of its own where Cantrip writes one down. The fields, their limits and the words under them come from `suite/cantrip/schemas/`, read as they are when the page opens. What no schema can say (a spell must name a gem that is there, damage types stand among the tags) is in `rules.ts`, and how a staff's numbers add up is in `bench.ts`. Those two are Cantrip's Java written again, so tests on both sides compare them.

| File | What |
|---|---|
| `data.ts`, `tree.ts` | The kinds of file and where they lie; the tree of pieces, with a pair laid over a spell |
| `rules.ts` | Every problem Cantrip's loader would report, and who names whom |
| `bench.ts`, `staff.ts` | What a staff's faces cast; the staff as the item component and the `/give` command; the outcomes that make it, which are shown from Cantrip 0.7.0 on |
| `state.ts`, `disk.ts`, `server.ts` | The files on disk and what a save writes; `/__magic-editor`, the dev server's part |
| `drafts.ts`, `notes.ts`, `examples.ts` | Unsaved work and undo over a save; a note of the Magic tab as a draft; the three examples |
| `store.ts`, `tab.tsx`, the other `.tsx` | The screens, on [the shared pieces](../components/editor/README.md) |
| `altered.ts`, `record.ts` | The recordings below |

## What holds it to Cantrip

`node visualizer/src/magic-editor/record.ts` writes what the editor says into `suite/cantrip/src/test/resources/editor/`: its verdict on thousands of files of every kind with one thing altered (each limit and just past it, and a number past them all where the schema has none), what 86 staves come to, and a gem, a spell, a glyph, their pair, a frame, a wood and a staff made in it. Cantrip's `Editor*Test` classes put the same files through the real loader, engine and codec. `record.test.ts` fails when the editor no longer says what is recorded.

- **Cantrip changed** (a rule, a limit, a schema, a new setting): its `SchemasMatchTheCodeTest` or an `Editor*Test` fails. Put the schema right, then `rules.ts` or `bench.ts` if it is one of their rules, and record again.
- **The editor changed**: `node tools/test-editors.js` fails. Record again and run `:cantrip:test`: it says whether Cantrip agrees.
- Never edit a recorded file by hand.

A new kind of file or a new field in a schema shows up by itself; a new kind needs its name and words in `data.ts`.

## In the browser

`node visualizer/scripts/try-magic-editor.ts` makes those same files through the real forms, saves them into a temporary folder and compares them with the recorded ones. It also types over old values letter by letter, and tries undo, a file changed by another program, a language file that can't be read, two windows at once, a note as a draft, and a request from another site. It is not part of `tools/verify.js`, because it needs a browser: run it after a change to the screens. With `--shots visualizer/src/magic-editor/pictures` it takes the pictures below again.

| Light | Dark |
|---|---|
| ![The staff bench, light](pictures/bench-light.jpg) | ![The staff bench, dark](pictures/bench-dark.jpg) |
| ![A spell with an error at its field, light](pictures/spell-light.jpg) | ![A spell with an error at its field, dark](pictures/spell-dark.jpg) |
| ![The comparison before a save, light](pictures/compare-light.jpg) | ![The comparison before a save, dark](pictures/compare-dark.jpg) |

## What it leaves alone

- A file the editor can't read as JSON, or one with comments (the game reads past those, and a save would lose them): it is read for the others where that is possible, and not opened. The same goes for the pack's language file: no name is written until it is put right.
- A file that changed since its draft was begun: the author says which one holds.
- A save is all or nothing. Where a file can't be written, those before it are put back, and the message says if one could not be. **Last saves** takes a whole save back ([how](../components/editor/README.md#saving)).

## What it can't do

Cantrip has no file for a whole staff, for looks beyond a frame's pattern and a glyph's lines, or for what a part costs, so the editor has no field for those; a kept staff is a note in `visualizer/magic-staves.json`. Heddle rules and named effects' conditions are edited as JSON. Elements, control groups and the enemy side (Kinds, Types, Species and the displays) are read, so that a name in another file is checked, but not edited here.
