---
title: "Heddle JSON Schemas & Validation"
summary: "Using Heddle JSON Schemas for editor validation, embedded jar schemas under META-INF/heddle/schemas/, and doc markers."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/heddle/schemas/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# Editor schemas

Heddle's source holds JSON Schemas (Draft 2020-12) in its `schemas/` folder: one for rules written in data, so an editor can give completion, hover descriptions and red underlines before the game loads the file, and since 0.7.0 two for the saved forms Heddle keeps on a player, for anyone reading a player's data file. The jar also carries them, byte for byte, at `META-INF/heddle/schemas/` (the same paths as `schemas/`; B-161): take them from the jar you run, or from the source. They carry no web address (`$id`) yet, so point your editor at the file on disk.

| Schema | Covers |
|---|---|
| [`schemas/rule.schema.json`](../schemas/rule.schema.json) | Any Heddle rule: conditions (`#/$defs/condition`), quantities (`#/$defs/quantity`) and outcomes (`#/$defs/outcome`) |
| [`schemas/effect.schema.json`](../schemas/effect.schema.json) | An effect file of either format; format 2 is [`layered_effect.schema.json`](../schemas/layered_effect.schema.json), and a layer file [`layer.schema.json`](../schemas/layer.schema.json) ([effect-files.md](effect-files.md)) |
| [`schemas/player_clock.schema.json`](../schemas/player_clock.schema.json) | The saved form of `heddle:player_clock`, the player's own clock (0.7.0): NBT on the player, described as JSON, for anyone reading a player's data file |
| [`schemas/activities.schema.json`](../schemas/activities.schema.json) | The saved form of `heddle:activities`, the running activities and the timed input each holds (0.7.0), in `PlayerData`'s wrapper (`format`, `value`) |

## What it checks

- Every built-in Heddle condition, quantity and outcome type, written with or without the `heddle:` prefix (`"compare"` or `"heddle:compare"`), bare numbers for constant quantities and bare lists for outcome sequences.
- Heddle's reserved keys on every rule: the names `type`, `reason` and `subject`, and any name starting `heddle_`, are Heddle's own. `subject` is checked as 1 to 64 of `a-z`, `0-9` and `_`; `reason` is checked as a translation key or text component on built-in conditions, ignored on quantities and outcomes (stripped unread by Heddle), and left unchecked on unregistered top-level rule types only because the schema cannot tell whether an unregistered type is a condition, a quantity or an outcome (Heddle still reads `reason` on every condition, a mod's or a script's included).
- Any unregistered `type` (a mod's or script's rule type) is accepted with its own settings, matching Heddle's late binding.
- Unknown keys on built-in types are allowed where Heddle's loader ignores them, and refused where the loader refuses them (`fluid_is`'s `amount` object accepts only `min` and `max`).
- What only the game checks at load time: whether a fluid ID is registered, whether `curve` `points` have strictly rising `x` values, and whether a `predicate` or `loot_number` parses against vanilla's registries.

## Referencing it from another mod's schema

Heddle loads no data files of its own; its rules sit inside other mods' files. A mod's schema references the kind of rule each field expects:

- `{ "$ref": "../../heddle/schemas/rule.schema.json#/$defs/condition" }`
- `{ "$ref": "../../heddle/schemas/rule.schema.json#/$defs/quantity" }`
- `{ "$ref": "../../heddle/schemas/rule.schema.json#/$defs/outcome" }`

If your mod registers Heddle rule types of its own, extend those definitions as Qualia does in `suite/qualia/schemas/rules.schema.json`. Because the schemas carry no web address yet, Qualia's `rules.schema.json` refers to Heddle's `rule.schema.json` by relative path (`../../heddle/schemas/rule.schema.json`): when copying both mods' schemas into a pack, keep `heddle/schemas/` and `qualia/schemas/` in the same relative places beside each other (as `suite/heddle/schemas/` and `suite/qualia/schemas/` sit in this repository) so editors can resolve that reference.

## Pointing VS Code at it

If you keep standalone Heddle rule files (or want completion on a rule file during testing), add an entry to `.vscode/settings.json` (paths relative to the repository root):

<!-- schema: none: VS Code json.schemas configuration snippet -->
```json
{
  "json.schemas": [
    {
      "fileMatch": ["**/*.heddle-rule.json"],
      "url": "./suite/heddle/schemas/rule.schema.json"
    }
  ]
}
```

You can also point a single file directly by adding a `"$schema"` key while drafting (remove it before loading in a mod whose own loader refuses unknown keys; Heddle's built-in rule types ignore unknown keys, but strict loaders such as Qualia's do not).

## For maintainers

`tools/suite-schemas.js` lives in this pack's `tools/` folder for maintaining Heddle and Qualia, not for pack makers: it checks the schemas against this pack's own test data files, documentation examples and negative fixtures. From the repository root:

```text
node tools/suite-schemas.js
```

This audits every schema against the validator's 41 supported Draft 2020-12 keywords (explicitly refusing `$id` and wrong keyword value types), validates the pack's data files and every marked fenced `json` example in Heddle's and Qualia's docs (whole files and marked pieces, with the `api-sketch*.md` pages left out), and proves every negative fixture in `tools/suite-schema-fixtures/` is refused at its stated path and keyword.

Every fenced `json` block in `suite/heddle/docs/*.md` and `suite/qualia/docs/*.md` (outside `api-sketch*.md`) carries an HTML comment marker on the line directly above it (`<!-- schema: rule -->`, `<!-- schema: rule#/$defs/outcome -->`, `<!-- schema: rule#/$defs/outcome at /outcome -->`, or `<!-- schema: none: <why> -->`) so the check validates it instead of guessing and never skips a broken example silently. Add one whenever you add a `json` block to these pages.
