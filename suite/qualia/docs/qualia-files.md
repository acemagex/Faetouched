---
title: "Qualia Data Format: Quale Definitions"
summary: "Schema-validated JSON format for data/<ns>/qualia/quale/ files: shapes, defaults, carriers, combine rules, min_share, and bands."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/qualia/schemas/quale.schema.json
depends_on:
  - suite/qualia/docs/architecture.md
---
# Declaring a quale

For a pack maker. A **quale** is one named property a thing can carry (purity, grit, cut); several are **qualia**. Qualia supplies the machinery; your pack declares the qualia, each in a data file.

## The file

`data/<namespace>/qualia/quale/<path>.json` declares the quale `<namespace>:<path>`. Use your pack's own namespace. A mod that ships qualia puts them under its own namespace in its jar, as any mod ships data; when two packs or mods give the same file, the game's ordinary datapack order decides which wins. Only `minecraft` and `qualia` are refused.

<!-- schema: quale -->
```json
{
  "format": 1,
  "shape": { "type": "levels", "steps": ["rough", "fair", "clean"] },
  "carriers": ["item"],
  "colour": "#B08D57",
  "bands": [ { "to": "rough", "band": "bad" }, { "from": "clean", "band": "good" } ]
}
```

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1`, the file format's version |
| `shape` | yes | The kind of value: a shape's name (`"percentage"`) or an object with its `type` and settings ([shapes](#the-shapes)) |
| `default` | no | The value a thing that stores none is taken to have, written as the shape writes values. Left out: the shape's lowest value |
| `carriers` | yes | What it sits on: any of `"item"`, `"fluid"`, `"gas"`, `"entity"` (since 0.4.0: a mob, an animal, a player; [Qualia on entities](entities.md)) |
| `combine` | for `fluid` and `gas` | How amounts with different values become one ([combine rules](#combine-rules)): a rule's name (`"weighted"`), or `{ "rule": "union", "min_share": 10 }`. A quale on gas takes `"weighted"`, or any rule its shape allows with a `min_share`. A quale on items and entities only may leave it out. `"pick"` and `"pick_each"` are never a combine ([why](#when-a-file-is-refused)) |
| `on_death` | no | Only on a quale that lists `entity`: what a player's death does to its value. `"clear"` (the default), `"keep"`, or `{ "keep": true, "then": <outcome> }`. **A quale on players that should survive death must say `"keep"`** ([players and death](entities.md#players-and-death)) |
| `name` | no | A translation key, or a text component (`{ "text": "Purity" }`). Left out: the key `quale.<namespace>.<path>`, with each `/` in the path turned into `.` (`quale.mypack.ores.iron` for `mypack:ores/iron`). A key is translated on each player's client; a dedicated server, which never loads a pack's lang files, shows the key itself in what it prints (`/qualia lines`) |
| `colour` | no | The colour its **name** is drawn in, to tell qualia apart: `"#RRGGBB"` or a named colour (`"gold"`). Left out: the name is drawn plain grey, but one written as a text component with a colour of its own keeps it. `color` is read as `colour` (since 0.9.2); a file that gives both is refused. It never colours the value, which its band colours (or plain) ([how qualia are shown](display.md)) |
| `bands` | no | Ranges drawn bad (red), middle (yellow) or good (green); only on an ordered shape (not on `labels`) |
| `description` | no | Since 0.8.0: a translation key or a text component, as `name`, shown on the quale's info page in EMI ([Qualia in recipes](recipes.md#emi)). Refused when it is neither |

Any other key is refused, so a typo is caught when the file loads.

**Bands** are a list of `{ "from": <value>, "to": <value>, "band": "bad" | "middle" | "good" }`, each bound inclusive and written as the shape writes values; `from` left out is the lowest value, `to` left out the highest. Ranges may not overlap. A value in no range is drawn in the plain text colour. A quale whose values each have their own use (coarse, fair, fine) declares no bands. How bands are drawn: [how qualia are shown](display.md).

## The shapes

| `shape` | Settings | Stored as | Written in data | Shown |
|---|---|---|---|---|
| `levels` | `steps`: at least 2 names (a-z, 0-9, _); optional `thresholds` | the step's position, from 1 | a step's name: `"fair"` | the step's translated name, key `quale.<namespace>.<path>.<step>` (a `/` in the path becomes `.`, as in the quale's own key) |
| `percentage` | none | a whole number, 0 to 100 | `70`, `"70"` or `"70%"` | `70%` |
| `number` | `min`, `max` (required), `decimals` (0 to 4, default 0) | a whole number of the smallest unit | `2.5` or `"2.5"` | exactly `decimals` places: `2.5`, `10.0` |
| `labels` | `labels`: 1 to 30 names (a-z, 0-9, _); optional `groups`, each 2 or more of the labels from weakest to strongest, a label in at most one | a set of labels (one bit each); the empty set is the default unless `default` says otherwise | a list `["blessed", "strong"]`, one name `"blessed"`, or `[]` | the labels' translated names, joined; the empty set shows "none" (key `qualia.labels.none`) |

**Labels** are not ordered: they are tested with `has`, `lacks` (since 0.8.0) and `exactly`, never `at_least`; they have no way back from a score; they take no `bands`. In each group, a stronger label removes a weaker one: whenever a value is written or combined, only the group's strongest label present is kept. A value written in data that would be stored (`default`, a test's `exactly`, a `replace` or `add`) may not hold two labels of one group, since they could never be stored together; a `remove` or a `has` may name any labels. Labels are read as a number as how many they hold.

<!-- schema: quale -->
```json
{ "format": 1,
  "shape": { "type": "labels", "labels": ["iron", "copper", "blessed", "cursed", "faint", "strong"], "groups": [["faint", "strong"]] },
  "carriers": ["item", "fluid"], "combine": { "rule": "union", "min_share": 10 }, "colour": "#9FB0C8" }
```

- **What is shown is what is stored.** Two things that show the same value are the same, and stack.
- **Landing on a stored value rounds down,** toward the lower value, also below zero. So a score or a blend never gives more than the best that went in.
- A value written in data is exact: `2.55` on a number with one decimal is refused, not rounded.
- **Scores** (0 to 1) land on a shape like this: `levels` gives the highest step whose threshold the score meets, the thresholds even (`0, 1/3, 2/3` for three steps) unless `thresholds` writes them out, the first being 0 (`"thresholds": [0, 0.5, 0.9]` makes the top step rare); `percentage` gives the score times 100; `number` gives the point that far between `min` and `max`.
- **Add `levels` steps and labels only at the end.** Values are stored as positions, so removing or reordering a step or a label changes what every stored value means, and Qualia cannot see that.

## Combine rules

When amounts of the same thing with different values become one (a tank taking a second fluid, a vessel blending, two gas cells joining), the quale's `combine` decides, rounding once over every portion handed in. Each lands on a stored value.

| Rule | Shapes | What it does |
|---|---|---|
| `weighted` | levels, percentage, number | the amount-weighted average, rounded down once |
| `lowest` | levels, percentage, number | the lowest value |
| `highest` | levels, percentage, number | the highest value |
| `union` | labels | a label on any side is on the result |
| `shared` | labels | only labels every side holds survive |

**`weighted` in a holder vs on a stack:** whatever holds a blend (a vessel, a tank) can keep Qualia's remainder tag beside its contents so repeated `weighted` pours keep the exact running figure and do not drift downward (for Qualia's built-in shapes: `levels`, `percentage`, `number`; a mod's own shape keeps its own `weighted` with no remainder). A stack taken out carries only the rounded stored value and no remainder, and merging stacks alone with no holder still rounds down at each merge. Gas in the world keeps [its own finer figure](gases.md#mixing). `lowest`, `highest`, `union` and `shared` keep no remainder.

A side that stores none takes part at the default, with its amount: `shared` with a plain fluid keeps only the labels the default holds too: with an empty default (the usual case) the result is plain.

**A minimum share,** `{ "rule": "union", "min_share": 10 }`, a whole percent from 1 to 50, makes a small side not count, so one bucket cannot relabel or drag down a whole tank. `union`: a label arrives when the amount carrying it is at least the share of the total. `shared`: a label is taken off only when the amount lacking it is at least the share. `lowest`: the lowest value whose amount, with every amount below it, reaches the share (so many small low sides together do count). `highest`: the same from the top. `weighted` takes no share (it already weighs the amounts). With every amount 0, the share is met by every side. A minimum share is judged once over all portions in a merge.

**The limit:** the share is judged at each merge, and the result remembers nothing. A tank filled in many small pours, each under the share of what is already there, never takes the label, even if most of what went in carried it. Design around it: larger pours, or a lower share. In a gas cloud it is the other way round: [a share does not protect it](gases.md#mixing).

More examples:

<!-- schema: quale -->
```json
{ "format": 1, "shape": "percentage", "default": 0, "carriers": ["item", "fluid"], "combine": "weighted", "colour": "#E0C060",
  "bands": [ { "to": 19, "band": "bad" }, { "from": 20, "to": 79, "band": "middle" }, { "from": 80, "band": "good" } ] }

{ "format": 1, "shape": { "type": "number", "min": 0, "max": 10, "decimals": 1 }, "default": 0,
  "carriers": ["item", "fluid", "gas"], "combine": "weighted", "colour": "gray" }
```

## When a file is refused

A refused file declares nothing, and the rest load. Each refusal is one error line in the log naming the file (`mypack:qualia/quale/cut.json: ...`), and `/qualia refused` lists them until the next `/reload`. Refused:

- a missing or newer `format`; the namespace `minecraft` or `qualia`; an unknown key;
- an unknown shape, or settings its shape refuses (a `number` whose bounds, in its smallest unit, pass a Java `int`, for one);
- `carriers` empty, repeated or unknown;
- `on_death` on a quale that does not list `entity`; an `on_death` that is not `"clear"`, `"keep"` or an object with `keep` (true or false) and `then`, or has another key; a `then` that does not read as a Heddle outcome (it is read when the files load, so the refusal carries Heddle's path);
- `"combine": "pick"` or `"pick_each"`. They take one input's value at random, so they are a carry rule's `aggregate` only ([carry rules](carry-rules.md#aggregates)). A quale's combine runs again at every pour and in a merger with no random source, so two identical pours could give different tanks;
- `fluid` or `gas` with no `combine`; `gas` with a rule other than `weighted` and no `min_share`; a rule the shape does not allow; a `min_share` that is not a whole number from 1 to 50, or on `weighted`; an unknown key in the `combine` object;
- a `default` the shape cannot store;
- a `colour` that is not a colour (it may be left out);
- `bands` on an unordered shape (labels); a band with an unreadable bound, `from` above `to`, or overlapping another;
- a shape (a mod's) that offers a test or write mode named like a rule's own setting, or that fails while the file is read.

Try a definition without adding a file: `/qualia check mypack:test {"format":1,...}` ([commands](commands.md)).

## How values are kept

- A value sits on an item stack or a fluid stack, in one data component, `qualia:values`. Only Qualia writes it.
- **On an entity** (since 0.4.0) it sits in one data attachment of the same name and form, saved with the entity and sent to the clients that see it: [Qualia on entities](entities.md#how-values-are-kept).
- **A value equal to its quale's default is never stored.** A thing at every default is a plain thing, and stacks with plain ones.
- A bucket, a fluid placed in the world and any recipe not designed for Qualia give plain results.
- **Gas** in the world has no stack: the gas mod keeps its qualia beside each cell ([Qualia on gases](gases.md)). A quale that should stay with gas in a tank lists `fluid` too.
- **Removing a quale's file** leaves its values on things, untouched, so putting the file back restores them; until then they stack only with each other, and no rule reads them. **Changing a shape** reads old values clamped into the new bounds; they are rewritten on the new form the next time Qualia writes that thing.
- **A value that is now the default.** Since 0.8.2, if you change a quale's `default` or shape so that a stored value now equals the default, it counts as not stored: it shows no line and `stored: true` fails on it. But it stays on the stack until Qualia next writes that stack, so such a stack still does not stack with a plain one.
- **Downgrading Qualia is not supported:** a world saved by a newer Qualia, opened with an older one, loses those values (the things themselves are kept wherever the game's own loading reads them).

Reading and testing values in rules: [rules](rules.md). From scripts: [scripts](scripts.md). Editor completion and validation: [editor schemas](schemas.md).
