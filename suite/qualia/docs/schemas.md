---
title: "Qualia JSON Schemas & Validation"
summary: "Using META-INF/qualia/schemas/ for editor validation and automated Draft 2020-12 schema checks."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/qualia/schemas/**
depends_on:
  - suite/qualia/docs/architecture.md
---
# Editor schemas

Qualia's source holds, in its `schemas/` folder, JSON Schemas (Draft 2020-12) for every data and resource file it loads, so an editor can give completion, hover descriptions and red underlines before the game loads the file. The jar also carries them, byte for byte, at `META-INF/qualia/schemas/` (the same paths as `schemas/`; B-161): take them from the jar you run, or from the source. They carry no web address (`$id`) yet, so point your editor at the files on disk.

| File kind | Pack path | Schema |
|---|---|---|
| Quale definition | `data/<namespace>/qualia/quale/<path>.json` | [`schemas/quale.schema.json`](../schemas/quale.schema.json) |
| Carry rule | `data/<namespace>/qualia/carry/<path>.json` | [`schemas/carry.schema.json`](../schemas/carry.schema.json) |
| Effect file | `data/<namespace>/qualia/effect/<path>.json` | [`schemas/effect.schema.json`](../schemas/effect.schema.json) |
| Look file | `assets/<namespace>/qualia/look/<path>.json` | [`schemas/look.schema.json`](../schemas/look.schema.json) |
| Breeding rule | `data/<namespace>/qualia/breeding/<path>.json` | [`schemas/breeding.schema.json`](../schemas/breeding.schema.json) |
| Spawn rule | `data/<namespace>/qualia/spawn/<path>.json` | [`schemas/spawn.schema.json`](../schemas/spawn.schema.json) |
| Heddle rules with Qualia types | referenced inside `on_death`, `carry`, `effect`, `breeding`, `spawn` | [`schemas/rules.schema.json`](../schemas/rules.schema.json) |
| Shared Qualia definitions | referenced by the schemas above | [`schemas/common.schema.json`](../schemas/common.schema.json) |

## Pointing VS Code at them

Qualia's `rules.schema.json` refers to Heddle's `rule.schema.json` by relative path (`../../heddle/schemas/rule.schema.json`). When you copy the schemas into your pack, keep `heddle/schemas/` and `qualia/schemas/` in the same relative places beside each other (as `suite/heddle/schemas/` and `suite/qualia/schemas/` sit in this repository) so your editor can resolve that reference.

Add this to your workspace's `.vscode/settings.json` (adjust the `./suite/...` path if you copied the `schemas/` folders elsewhere in your pack):

<!-- schema: none: VS Code json.schemas configuration snippet -->
```json
{
  "json.schemas": [
    {
      "fileMatch": ["**/data/*/qualia/quale/**/*.json"],
      "url": "./suite/qualia/schemas/quale.schema.json"
    },
    {
      "fileMatch": ["**/data/*/qualia/carry/**/*.json"],
      "url": "./suite/qualia/schemas/carry.schema.json"
    },
    {
      "fileMatch": ["**/data/*/qualia/effect/**/*.json"],
      "url": "./suite/qualia/schemas/effect.schema.json"
    },
    {
      "fileMatch": ["**/assets/*/qualia/look/**/*.json"],
      "url": "./suite/qualia/schemas/look.schema.json"
    },
    {
      "fileMatch": ["**/data/*/qualia/breeding/**/*.json"],
      "url": "./suite/qualia/schemas/breeding.schema.json"
    },
    {
      "fileMatch": ["**/data/*/qualia/spawn/**/*.json"],
      "url": "./suite/qualia/schemas/spawn.schema.json"
    }
  ]
}
```

Use VS Code's `json.schemas` mapping (or your editor's equivalent, such as JetBrains' *JSON Schema Mappings*) rather than adding a `"$schema"` key inside a Qualia file: Qualia's loaders refuse unknown top-level keys, so a `"$schema"` property in the data file itself would be refused at load time.

## What the schemas check, and what only the game checks

- **Checked in the editor:** `format: 1`, required keys, unknown/misspelt keys on every strict object, built-in shapes (`levels`, `percentage`, `number`, `labels`) and custom mod shapes (`namespace:name`), carrier/combine/gas/`on_death` rules, `from`/`value`/`number` mutual exclusion, `on.entities` vs `on.items`+`slots`, tint modes (`multiply`/`colourise`/`hue_shift`), covered spawn types, and every built-in Heddle and Qualia rule type (`qualia:quale`, `qualia:quale_is`, `qualia:set_quale`, `qualia:set_quale_from_score`, `qualia:set_quale_from_number`).
- **Checked by Qualia at load time:** whether referenced quales, items, fluids, entity types, attributes, mob effects and particles exist in the current load; whether values match a quale's declared steps/labels/bounds/decimals; whether `bands` overlap or `points` have strictly rising `x` values; whether `target` or a quale is duplicated across files; and whether a file's own namespace is `minecraft` or `qualia`.

## For maintainers

`tools/suite-schemas.js` lives in this pack's `tools/` folder for maintaining Heddle and Qualia, not for pack makers: it checks the schemas against this pack's own test data files, documentation examples and negative fixtures. From the repository root:

```text
node tools/suite-schemas.js
```

This audits every schema against the validator's 41 supported Draft 2020-12 keywords (explicitly refusing `$id` and wrong keyword value types), validates every pack file under `<pack>/data/<ns>/qualia/` and `<pack>/assets/<ns>/qualia/` and every marked fenced `json` example in Heddle's and Qualia's docs — both whole files and marked pieces, with the `api-sketch*.md` pages left out — and proves every negative fixture in `tools/suite-schema-fixtures/` is refused at its stated path and keyword.

Every fenced `json` block in `suite/heddle/docs/*.md` and `suite/qualia/docs/*.md` (outside `api-sketch*.md`) carries an HTML comment marker on the line directly above it (`<!-- schema: quale -->`, `<!-- schema: effect#/$defs/attributeEntry -->`, `<!-- schema: rule#/$defs/outcome at /outcome -->`, or `<!-- schema: none: <why> -->`) so the check knows what to validate and never skips a broken example silently. Add one whenever you add a `json` block to these pages.
