# Effect editor

The visualizer's tab for Heddle's layered effects (`heddle_effects/`, format 2) and the layers they share (`heddle_layers/`), in the pack's `minecraft/kubejs/assets/`. What an effect file says is in [Heddle's guide](../../../suite/heddle/docs/effect-files.md); this page is for whoever changes the code.

The loop it is made for: preview an effect in the running game, turn on **Save as I edit**, and change it here. Each change Heddle can read is written after 0.3 seconds, and the game shows it at its next look. Undo works across saves, so what was better before comes back in the game too. A new file is saved by hand once, through the comparison, as is one that goes.

The fields, their limits and the words under them come from `suite/heddle/schemas/`, read as they are. A field a schema gains shows up by itself, under "Other" until `layers.tsx` gives it a group.

| File | What |
|---|---|
| `rules.ts` | What no schema says (`from`, order, a layer that lets nothing go) and what a moment costs: Heddle's reader written again |
| `state.ts` | The files, the drafts over them with the text each began from, what a save does to the undo history, which paths may be written |
| `disk.ts`, `server.ts` | Reading the files, and what a save may not do; `/__effect-editor`. The writing is [the shared one](../components/editor/README.md#saving) |
| `store.ts` | Drafts, undo, live saving. **Every call to the dev server is here**, in `askForFiles` and `askToSave` |
| `fields.tsx`, `layers.tsx`, `file-view.tsx`, `tab.tsx` | The screens, on [the shared pieces](../components/editor/README.md) |
| `vanilla.ts` | Names of vanilla's particles and their pictures, to suggest |
| `record.ts` | The recording below |

Each run of live saves is one entry under **Last saves**, which leads back to where it began. A save is refused whole where a file changed since it was opened or Heddle would refuse one of its files, and only from the visualizer's own page. A file that changes outside while the editor has no work of its own on it is taken over. A draft begun from a text that is gone, an old one brought back by undo included, is marked and saved only once the author has said which one holds. Live saving also stops at a shared layer whose change would break an effect made from it.

## What holds it to Heddle

`node visualizer/src/effect-editor/record.ts` writes the editor's verdict and costs for a few thousand altered effects into `suite/heddle/src/test/resources/editor/effects.json`. Heddle's `EditorAgreesTest` puts the same ones through the real reader, and `editor.test.ts` fails when the editor no longer says what is recorded. After a change on either side: record again, then run `:heddle:test`. Never edit the recording by hand.

## What it can't do

It shows no picture of the effect: the game does, with its own light and shader pack. Heddle's older effect files (format 1) open with the plain form, without cost or preview. New pictures are not made here: they go to `assets/<namespace>/textures/particle/<path>.png` and are seen after F3+T.
