# Multiblocked2 machine specs

This folder holds the source of every Multiblocked2 (MBD2) machine in the pack: one JSON spec per machine in
`machines/<name>.json`. No machine is made by hand in MBD2's editor (the author's call, 2026-11-21).
`tools/mbd2-gen.js` turns each spec into the plain NBT file MBD2 loads. The file format, every key, enum and
default, and what MBD2 fails on silently are in [MBD2 machine file format](../knowledge/technical/mbd2/mbd2-file-format.md);
kinetic machines in [MBD2 kinetic machines](../knowledge/technical/mbd2/mbd2-kinetic.md).

## A spec

```json
{
  "kind": "create_machine",
  "name": "gas_vent",
  "comment": "optional, ignored",
  "definition": { "id": "faetouched:gas_vent", "kineticMachineSettings": { "torque": { "f": 4 } } }
}
```

- `kind`: `create_machine` (a Create kinetic machine, `.cm`) or `machine` (a single machine, `.sm`).
- `name`: the spec's own file name without `.json`; also the output's file name.
- `definition`: the `data.definition` tree, keys in the order they are written.

JSON to NBT: a string is TAG_String; `true`/`false` TAG_Byte 1/0; an integer TAG_Int; `{"f": n}` TAG_Float;
`{"d": n}` TAG_Double; `{"b": n}` TAG_Byte; `{"l": n}` TAG_Long (a string for values past 2^53); an array TAG_List
(one element type; an empty array is a list of TAG_End, as the editor writes it); an object TAG_Compound. A bare
non-integer number is an error: write `{"f": n}` or `{"d": n}`. An object with exactly one key `f`, `d`, `b` or `l`
holding a number is always read as a typed number, never as a compound.

The generator wraps the definition in the editor's envelope (`meta {suffix, version: "1.0", name}`, `data
{definition}`) and writes uncompressed big-endian NBT to `minecraft/ldlib2/assets/mbd2/<create_machine|machine>/<name>.<cm|sm>`.

## Running it

```
node tools/mbd2-gen.js                 validate every spec, then write every output
node tools/mbd2-gen.js --check         validate and compare each output byte for byte; writes nothing
node tools/mbd2-gen.js --decode <file> print any .sm/.cm/NBT file as a tree with tag types
```

- Every spec is validated before anything is written; one error in any spec writes nothing. Each error is named
  (`ERROR CM_ROTATION_TRAIT machines/gas_vent.json: ...`): the id (format, namespace, one of the pack's own
  namespaces from `.claude/knowledge.json` so it can't clash with another mod's block, confirmed in
  `reference/dumps/`, unique across the specs and the machine files already on disk), sound and creative tab ids
  (confirmed like any id: MBD2 silently drops an unknown one), enum names, trait types and
  names, toggles without `_enable`, renderer types, model and texture files, fluid filter tags, forbidden keys, the
  keys every machine must write, and the `.cm` rules. A new machine's id is confirmed by adding it to
  `reference/dumps/extra-ids.txt` with a comment naming its spec.
- Only `minecraft/ldlib2/assets/mbd2/create_machine/` is in git (`.gitignore` re-includes nothing else under
  `minecraft/ldlib2/`). A `kind: machine` spec writes to `machine/`, which is still ignored: the generator warns, and
  `machine/` must be added to the `.gitignore` chain before the first `.sm` is committed (it also holds the editor's
  test file `new.sm`, which must stay out).
- `--check` exits 1 if an output is missing or differs from what its spec gives (the first differing byte is
  printed); use it before committing and in review.
- `--decode` reports a gzipped file, which MBD2 skips silently. Decoding an editor-saved file and comparing it with
  a generated one catches format changes after an MBD2 update.
- Tests: `node tools/test-mbd2-gen.js` (round trip, the format concept's minimal `.cm`, one failing spec per
  validation rule, `--check`, decoding the editor's `new.sm`). They run in a temporary folder
  (`$MBD2_GEN_TEST_DIR`, or the system temp folder), never in `machines/`.

## In game

MBD2 loads `minecraft/ldlib2/assets/mbd2/`. A new machine, a removed one or a changed id needs a full restart;
edits to states, renderers, traits and kinetic settings reload with `/mbd2 reload_machine_projects` (singleplayer,
permission level 2); `blockProperties` need a restart. New machine items show in EMI only after
`/emiacc reload --force`.
