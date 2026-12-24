# Shared pieces for data editors

What an editor of the suite's data files needs, whatever the mod: a form drawn from the mod's own JSON Schemas, errors in plain words at the field, undo, a comparison before saving, and a save that can be taken back. Nothing here knows a mod. An editor keeps its own code in `visualizer/src/<name>-editor/`.

| File | What |
|---|---|
| `schema.ts` | Reads the schemas: `validate` (problems with their places; `tools/suite-schemas.js` checks the suite's files on GitHub with it too), `shapeAt` (what a place may hold), `startValue`, `startForm` (one of several forms), `unsupported` |
| `pointer.ts` | Places in a value; `setAt` changes one and keeps the rest and the order of the keys |
| `json-text.ts` | The text to write: a file's own indent and line endings are kept; `BrokenText`, what stands in a JSON box that does not parse |
| `diff.ts` | A comparison by lines and by places |
| `history.ts`, `history-hook.tsx` | Undo and redo: `useHistory`, `UndoButtons`, `undoKeys` |
| `controls.tsx` | `Field` (label, help, errors) and the inputs: text, number, choice, yes or no, text with suggestions, JSON |
| `form.tsx` | `SchemaForm`: every field a schema names; `Place` and `Fields` for an editor that lays out its own |
| `problem-list.tsx` | Everything wrong in one list; a click leads to the field |
| `compare.tsx` | `Compare` and `SaveDialog`: the files a save changes, line by line, before it writes |
| `saves.ts`, `server.ts` | Saving on the dev server: `saveFiles`, `keptSaves`, `takeBack`, and `editorPlugin` for the addresses the page asks |
| `saves-view.tsx` | `LastSaves`: the button that lists the last saves and takes one back |

## A form

```tsx
const files = { 'trellis/schemas/plant.schema.json': …, 'heddle/schemas/rule.schema.json': … } // paths from suite/, so $refs resolve
const at = locate(files, 'trellis/schemas/plant.schema.json')
const file = useHistory<Json>(startValue(files, [at]))
const problems = [...validate(files, at, file.value), ...whatOnlyThisEditorKnows(file.value)]

<div onKeyDown={undoKeys(file)}>
  <UndoButtons {...file} />
  <ProblemList problems={problems} />
  <SchemaForm files={files} at={at} value={file.value} problems={problems}
    onChange={(path, next, what) => file.set((v) => setAt(v, path, next), what, toPointer(path))}
    suggest={(path) => (path.at(-1) === 'item' ? itemIds : undefined)}
    draw={(place, shape) => (shape.defs.includes('growth') ? <GrowthRows {...place} /> : undefined)} />
</div>
```

- Read the schema files as they are (over the dev server); never copy a rule out of one.
- A check that no schema holds is a `Problem` too: `{ path, rule: 'my-check', message }`. It then shows at its field and in the list.
- What is allowed and still worth a word goes in as `notes`, of the same form: it shows at its field without stopping a save.
- `start` says what a new entry of a list holds at first, where the schema's own first choice would pass for the author's.
- `words` gives a definition or a pattern better words than its code: `{ defs: { quantity: 'a Heddle quantity' } }`.
- A box that is emptied keeps its place: an entry of a list, a row of a map and the box of a chosen form then hold `''`, and their error says that something is needed. Only the clear button takes a field out.
- Text that is no JSON yet is in no value. Keep what `onBroken` hands over, give it back with `broken`, and take only what `stillBroken` returns as problems.
- An input whose text is in no value (a search, a name being typed) stands in an element with `data-own-undo`, so that Ctrl+Z there is the browser's own.
- A value that no form can draw stays visible as JSON, and an unknown key stays with its error: nothing in a file is ever hidden or dropped.

## Saving

```ts
// <name>-editor/server.ts; visualizer/vite.config.ts takes the plugin in with one line
const desk: Desk = { root, name: 'garden', mayWrite: (file) => …, judge: (changes) => …, warn: () => … }
export const gardenEditor = () => editorPlugin({ at: '/__garden', desk, load: () => …, saved: () => … })
```

- The page posts `{ changes: FileChange[] }`: each file with the text it began from and the text it would have. All of them are written, or none.
- Refused are a file `mayWrite` doesn't name, one that is no longer the text the page began from (`stale` in the answer names it), and whatever `judge` finds. Check there what the page checked, over the files as they are now.
- What a save replaces is kept in `visualizer/.saves/<name>/` (not in git; the last 100). `LastSaves` shows the last 20. A save is taken back as long as nothing has changed its files since, and to the byte (a file that is not UTF-8 is not saved over at all), so `judge` is not asked: `warn` says beforehand what would be wrong then. Taking back is a save too, and can be taken back.
- A page that saves at each edit posts `live: true` as well. Such saves of the same files, less than ten minutes apart, are kept as one, so taking it back leads to where that work began.
- A file that another program holds open, as the running game does for a moment, is tried again for half a second.
- Only the page the dev server gives out may post, and only at this computer's own address (`localhost`): another site, another port and a plain form get a 403.

## Tests

`node tools/test-editors.js` runs every `*.test.ts` here and in each `<name>-editor/` folder; it is a check of `node tools/verify.js`, so GitHub runs it on every pull request. `schema.test.ts` takes every data file and every broken sample of the suite through `validate` as a form asks it; `tools/suite-schemas.js` does the same with `places: 'schema'`. The tests need no `node_modules`: they import only Node's own modules and relative `.ts` files.
