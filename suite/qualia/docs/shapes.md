---
title: "Qualia Built-In Shapes & Custom Shape Registry"
summary: "Built-in shapes (levels, percentage, number, labels with strength groups) and registering custom shapes via RegisterShapesEvent."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/qualia/src/main/java/dev/acemagex/qualia/shape/**
depends_on:
  - suite/qualia/docs/architecture.md
---
# Adding a shape

For a mod author. A shape is the kind of value a quale holds; Qualia has four (`qualia:levels`, `qualia:percentage`, `qualia:number`, `qualia:labels`), and a mod adds more through the public `dev.acemagex.qualia.api` package.

```java
modBus.addListener(RegisterShapesEvent.class, e ->
        e.register(ResourceLocation.fromNamespaceAndPath("mymod", "origin"), OriginShape::parse));
```

- `RegisterShapesEvent` is a mod-bus event, posted once during common setup to each mod in turn. The ID must be in your mod's namespace; a second registration of an ID throws; afterwards the shapes are fixed.
- Register on both sides: clients read the synced quale files with the same shape types. A quale whose shape the client lacks is left out on that client, with one log line.
- A pack then writes `"shape": { "type": "mymod:origin", ... }`.

## What a shape supplies

A `ShapeType` reads the quale file's `shape` object (its `type` included) into a `Shape`, or gives an error naming the bad setting. It is called when the file loads on the server and again on each client, so it must depend on nothing but the settings. If it (or any member of the shape) throws while a file is read, that file is refused, never the whole load.

| `Shape` member | Promise |
|---|---|
| `type()`, `settings()` | Its type's ID and the settings it was read from |
| `min()`, `max()` | The stored values: whole numbers between them, both included |
| `ordered()` | Whether a higher stored number is "more". An unordered shape takes no `bands`, and by default offers only the `exactly` test |
| `read(stored)` | The value as a number, for Heddle's quantities |
| `fromNumber(n)`, `fromScore(s)` | A number, or a score from 0 to 1, back onto the stored values, rounded down; `OptionalInt.empty()` when the shape has no way back (the score outcome is then refused on it) |
| `land(stored)` | What every write and combine passes a value through. The default clamps into `min()` to `max()`; override it when some values in the bounds are still not allowed (labels: one label per group) |
| `combines()` | The names of the combine rules it accepts. Qualia's built-in names: `weighted`, `lowest`, `highest` (ordered values), `union`, `shared` (sets); a shape may accept names of its own |
| `allowsMinShare(rule)` | Whether a rule takes a minimum share: by default every accepted rule but `weighted` |
| `combine(combining, portions)` | Combines **any number** of portions (each a stored value and its amount) in one call, under the rule and its share (`Combining.minShare()`, 0 for none), and returns a landed value. One call for the whole list, so a rule that rounds rounds once. The public `Combines` has `weighted`, `lowest`, `highest` and the share's comparison `meetsShare` for you to reuse. A mod's own shape keeps its own `weighted` here and receives no holder remainder (Qualia keeps remainders only for its built-in shapes, whose `weighted` is `Combines.weighted` over stored values) |
| `display(quale, stored)` | The value's text, exactly what is stored, and nothing around it |
| `parse(written)` | A value as data writes it onto the stored values, exactly, or an error |
| `written(stored)` | A stored value as data writes it; `parse(written(v))` is `land(v)` |
| `namedValues()` | Since 0.9.0: the stored values a picker offers by name, in order (for `levels`, each step; for `labels`, one value per label). Empty by default, for shapes whose values are a range. A shape that also offers the `has` test gets one item property per named value, named from its `written(v)` form (never `display`), skipped with one log line if not a valid resource path |
| `summary(quale)` | Since 0.9.0: the shape in words for an info page, unstyled. The default lists `namedValues()` when there are any ("rough, fair, clean"), else every value when there are at most eight ("0, 1, 2"), else the range from `min()` to `max()` ("from 0% to 100%"), counting in `long` arithmetic; override it if your shape can say it better |
| `tests()`, `test(name, written)` | The test names a condition may use, and a test's written value read once into a predicate on stored values. By default `at_least`, `at_most`, `exactly` (only `exactly` when unordered) |
| `writes()`, `write(mode, written)` | The write modes (`replace` by default), and a written value read once, knowing the mode, into the change it makes to a stored value (Qualia lands the result). A mode may take values a stored value could never hold (labels' `remove`) |

**Reserved names.** A test or write mode may not be named any of Qualia's own reserved names (`quale`, `carrier`, `mode`, `value`, `score`, `outputs`, `stored`, `subject`: `Shape.RESERVED`; `stored` since 0.8.0, `subject` since 0.9.0, with `type` and `reason` moved to Heddle) or Heddle's (`type`, `reason`, `subject`, and every name starting with `heddle_`: `RuleReader.RESERVED` and `RuleReader.RESERVED_PREFIX`, since Heddle 0.6.0). Check both with `Shape.reserved(name)`. A quale file whose shape offers one is refused.

**The two rules every shape keeps.** What is shown is what is stored: never store more precision than `display` shows, so two values that read the same are the same. Landing on the stored values rounds down, toward the lower number, never toward zero (use `Math.floor` or `Combines`, never a cast). Qualia's own shapes guard floating point noise before the floor: a number of smallest units within a millionth, or a few ulps, of a whole number is that number (`0.29 * 100` is 28.999999999999996 as a double and must land on 29; 10.1 less 10 is 0.09999999999999964 and must land on 0.1).

**Test them.** Qualia's JUnit tests hold its own shapes to both rules; do the same for yours: for every stored value `v`, `parse(written(v))` is `land(v)`, and for an ordered shape `fromNumber(read(v))` is `v`; and the edges of `fromScore` (a score just under and exactly at each threshold). `ShapesTest.writtenRoundTripsForEveryStoredValue` and `LabelsTest` in Qualia's sources are the patterns.
