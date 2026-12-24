---
title: "Qualia Heddle Rule Types"
summary: "Schema-validated Heddle conditions, quantities, and outcomes registered by Qualia for reading, testing, and setting qualia."
kind: reference
status: active
updated: 2026-12-23
covers:
  - suite/qualia/schemas/rules.schema.json
depends_on:
  - suite/qualia/docs/architecture.md
---
# Rules over qualia

For a pack maker, and for a mod author whose mod reads rules through Heddle. Qualia registers five rule types and a merger into [Heddle](../../heddle/docs/rules-writing.md), so any data a suite mod reads as Heddle rules can read, test and set qualia, and no mod has to name Qualia.

## Which thing a rule reads or writes

Every rule below takes an optional `"carrier": "item"`, `"fluid"` or `"entity"` (`"entity"` since 0.4.0: [Qualia on entities](entities.md)). The quantity and the condition also take `"gas"` (since 0.11.0), which reads the context's fluid stack as [a gas mod fills it](gases.md#in-rules).

- **The quantity and the condition**, with `carrier` left out, read:
  1. the one kind the quale lists, gas counting only for a quale that lists nothing else;
  2. otherwise, among the kinds it lists, the first the context has, in the order item, fluid, entity;
  3. and when neither applies (a context with none of its kinds), as in 0.3.0: the context's item when it has one, else its fluid.

  **The entity is never chosen for a quale that does not list `entity`,** so every quale written for 0.3.0 answers exactly as before, on every context. Under a `"subject"` focused on an entity the item and the fluid are empty, so a quale on entities reads the entity.
- **The outcomes**, with `carrier` left out, write the outputs of every stack kind the quale lists, **and also the context's entity** when the context has one and the quale lists `entity`. Focused on an entity, an outcome has no stack outputs and writes the entity alone. `"carrier": "entity"` writes the entity alone.
- **`outputs`** (a list of positions: `[0]`) picks which stack outputs; for a quale on both items and fluids it needs `carrier` named. **It names stack outputs only:** it is refused together with `"carrier": "entity"`.

**A loot table is the case to watch.** In a loot table the context holds whatever entity the table hands over as `this_entity` (a dying mob, a player breaking a block, and so on) as well as the drops. An unfocused outcome on a quale that lists both items and entities writes **both**; name `"carrier": "item"` to write only the drops (Heddle 0.5.0's `heddle:outcome` loot function, [Heddle's rules](../../heddle/docs/rules-vanilla-bridge.md#a-loot-table-uses-a-rule-heddlerule-and-heddleoutcome)):

<!-- schema: rule#/$defs/outcome at /outcome -->
```json
{ "function": "heddle:outcome", "outcome": {
  "type": "qualia:set_quale_from_number", "quale": "mypack:purity", "carrier": "item",
  "number": { "type": "qualia:quale", "quale": "mypack:toughness", "subject": "this_entity" } } }
```

A full example: [Qualia on entities](entities.md#reading-and-writing-an-entity-in-rules).

## `qualia:quale`, a quantity

<!-- schema: rule -->
```json
{ "type": "qualia:quale", "quale": "mypack:purity" }
```

The quale's value as a number: a percentage 0 to 100, a level's position (1, 2, 3), a number's value. A thing that stores none reads as the quale's default, never as zero. A context with no stack (or entity) of the kind reads the default. On a named subject it reads that subject: `{ "type": "qualia:quale", "quale": "mypack:vigour", "subject": "parent_a" }`. Answers on a client from the carrier's synced values and synced definitions.

## `qualia:quale_is`, a condition

<!-- schema: rule -->
```json
{ "type": "qualia:quale_is", "quale": "mypack:cut", "at_least": "fair" }
```

One test, written as the rule's one key besides `quale`, `carrier` and Heddle's own keys (`type`, `reason`, `subject` and any `heddle_` key), with the value written as the shape writes values. The tests a shape offers: `at_least`, `at_most`, `exactly` on the ordered shapes (levels, percentage, number); `exactly` (the whole set), `has` (one label, or a list meaning all of them) and, since 0.8.0, `lacks` (one label, never a list, so `has x` and `lacks x` cover every value between them) on labels:

<!-- schema: rule -->
```json
{ "type": "qualia:quale_is", "quale": "mypack:vein", "has": ["iron", "blessed"] }
```

Compared exactly, on stored values. A no says which quale, what was wanted and what was found (or carries the rule's own Heddle `reason`). A context with no stack (or entity) of the kind says no. On a missing subject it says no too, which is what an `if` on it relies on ([carry rules](carry-formulas-and-hooks.md#a-named-input-that-matched-nothing-reads-0)). Answers on a client from the carrier's synced values and synced definitions.

## `qualia:set_quale_from_score`, an outcome

<!-- schema: rule -->
```json
{ "type": "qualia:set_quale_from_score", "quale": "mypack:cut" }
{ "type": "qualia:set_quale_from_score", "quale": "mypack:purity", "outputs": [0], "carrier": "item",
  "score": { "type": "curve", "input": { "type": "score" }, "points": [[0, 0], [0.5, 0.2], [1, 1]] } }
```

Sets the quale on the outputs from a score, through the shape (refused on a labels quale, which has no way back from a score). The score is the context's, unless `score` names a Heddle quantity (Heddle's `curve` bends it); its answer is held between 0 and 1. With no score at all, nothing changes and the log gets one warning per rule.

## `qualia:set_quale_from_number`, an outcome

Since 0.4.0. Sets the quale from any Heddle quantity, not only a score from 0 to 1:

<!-- schema: rule -->
```json
{ "type": "qualia:set_quale_from_number", "quale": "mypack:toughness",
  "number": { "type": "curve", "input": { "type": "mypack:progress", "subject": "player" }, "points": [[0, 1], [50, 4], [100, 8]] } }
{ "type": "qualia:set_quale_from_number", "quale": "mypack:purity", "carrier": "item",
  "number": { "type": "random", "min": 30, "max": 80, "whole": true } }
```

- **`number`** is required: any Heddle quantity (a bare number is a constant). Heddle never hands a quantity's caller infinity or NaN.
- **The answer lands on the shape:** it goes through the shape's way back from a number, rounded down and held in the shape's bounds. 12.7 on a number from 0 to 10 with one decimal stores 10.0; 3.79 stores 3.7.
- Refused on a shape with no way back from a number (labels): when read if the quale is declared by then, else at the rule's first answer, as `set_quale_from_score` is.
- It takes `carrier` and `outputs` as the other outcomes do, and writes the context's entity as they do.

**Why a type of its own:** `set_quale`'s `value` is exact (a value the shape cannot hold is refused when read, `2.55` on one decimal included), while a number *lands*: it rounds and clamps. Two contracts, two types, so each keeps simple refusals.

## `qualia:set_quale`, an outcome

<!-- schema: rule -->
```json
{ "type": "qualia:set_quale", "quale": "mypack:cut", "value": "clean" }
```

Sets the quale on the outputs to a value. Writing the default's own value clears it. An optional `"mode"` picks how the value meets what the output already holds: `replace` (the default), and on labels `add` and `remove`, each landed after (adding `strong` to an output holding `faint` of the same group leaves `strong`; a `remove` may name both of a group, taking off whichever it holds):

<!-- schema: rule -->
```json
{ "type": "qualia:set_quale", "quale": "mypack:vein", "mode": "add", "value": "strong" }
{ "type": "qualia:set_quale", "quale": "mypack:vein", "mode": "remove", "value": ["faint", "strong"] }
```

## Mistakes, and when they are caught

A rule is read before Qualia's quale files are loaded whenever the file holding it loads first: vanilla's data (recipes, tags, functions, advancements) always does, and so does a mod's data that is read while preparing. So:

- **checked when the rule is read**, if the quale is declared by then and no data load is under way (a load begins at server start, and on `/reload` and `/datapack enable|disable`, typed or through `/execute ... run`, before any loot table is read; not seen: a `reload` or `datapack enable|disable` line inside a function, and a reload another mod starts by code): a test or write mode the shape does not offer, a value it cannot read, a score or a number on a shape with no way back from one, `outputs` positions with no `carrier` on a quale of both kinds. The owning mod refuses its file;
- **otherwise checked at the rule's first answer**: one error line in the log, and the rule answers as Heddle's stand-ins do (no, 0, nothing) until the next `/reload`;
- **an undeclared quale** is never an error at read time (its file may load later); a rule naming one answers as a stand-in, logged once per load.

Always caught when read: a missing or malformed `quale` ID, a `carrier` that is not item, fluid, gas or entity, an outcome with `"carrier": "gas"`, `outputs` together with `"carrier": "entity"`, no test or two tests in `quale_is`, a `set_quale` with no `value`, a `set_quale_from_number` with no `number` or one that is not a quantity.

## Blending: the merger

Heddle's merger for `qualia:values` blends any number of portions of the same item, fluid or gas whose qualia differ (or where any holder carries a remainder; [Heddle's merging](../../heddle/docs/merging.md)): each quale is combined once over all portions by its own `combine` (and its minimum share; [combine rules](qualia-files.md#combine-rules)), a side that stores none taking part at the default, with no random source. It reads the definitions of `MergeContext.side()` (never the calling thread), and `MergeKind.GAS` changes nothing: gas in a tank mixes as a fluid does. Gas in the world mixes through [`QualiaApi.gas()`](gases.md#mixing) instead. Values that differ are kept apart (the merge is refused) when the quale has no `combine` (a quale on items and entities only may have none) or is not declared. A result at every default is a plain stack. A caller with no holder blends with `HeddleApi.mergers().mergeFluids(a, b)` or `mergeItems(a, b)` and never names Qualia.

### Holding a blend: remainders

A mod that holds a blend (a vessel, a tank) calls `HeddleApi.mergers().merge(prototype, ctx, portions)` with each portion's `HeldPortion` and follows a holder's duties as stated on [Heddle's merging page](../../heddle/docs/merging.md#what-a-remainder-is-and-a-holders-duties):

- keep the remainder tags `MergeResult.Joined.remainders()` returns beside its contents, and save them with its own data;
- drop them when the holder empties, and whenever anything other than a merge writes its contents (a rule, a command, a script);
- when dividing its contents between two holders, give each a copy of the remainder (a stack taken out carries only the rounded patch and no remainder);
- when taking in more of what it already holds, still call the merger even if the incoming stored value equals its own (skipping the merge leaves the old remainder undiluted).

Qualia's remainder tag for `qualia:values` has this form (kept only for `weighted` quales on Qualia's built-in shapes `levels`, `percentage` and `number`; omitted when exact; may ride on `Merged.Absent` when every quale landed on its default while the running total is not exact):

```
{format: 1, qualia: {"mypack:purity": {total: "<whole number as text>", over: <amount as a long>, shown: <stored value>}}}
```

- `total` is the whole-number sum of value times amount over everything that went in, scaled to the amount `over` held when the tag was written, and `shown` is the stored value it gave. On the next merge, each portion's figure is `total * amount / over` rounded to nearest in exact whole-number arithmetic (`BigInteger`), then held between `shown * amount` and `(shown + 1) * amount - 1` (exactly `shown * amount` at the shape's highest value), so small parts of one holder poured together never store more than it showed; the new stored value is `floor(newTotal / totalAmount)`, landed by the shape. Two limits follow from whole-number figures: that hold costs a part of at most half the holder one unit of figure when it binds, so a small part split off and poured back again and again lowers the carried mean by up to half a unit (the stored value does not change); and a holder of fixed size taking very small pours and venting back keeps a carried mean about half a unit off the true mean, on the side it came from.
- **Unusable remainders are ignored, never an error** (at most one log line per load): a `shown` that differs from the portion's stored value, a `format` other than `1`, a malformed tag, an undeclared quale, a non-`weighted` combine, or a mod's own shape (which keeps its own `weighted` in `Shape.combine` and gets no remainder).
- **The limit:** if something outside a merge overwrites a holder's contents to the same `shown` value without dropping its remainders, the stale remainder still matches `shown`, leaving an error under one stored unit that does not grow. That bound rests on the built-in shapes' `land`, which only holds a value between its bounds: a shape whose `land` snaps (to steps of 5, say) would let a stale remainder pass with an error of up to a whole step. A mod's own shape gets no remainder at all (above), so this cannot happen today; it is the check to add if remainders ever reach mod shapes.

## A worked example: another mod sets a quale from a score

Stint knows only Heddle. Its data names the outcome:

<!-- schema: rule#/$defs/outcome at /on_complete -->
```json
{
  "on_complete": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut" }
}
```

and its harvest runs it:

```java
Outcome onComplete = HeddleApi.rules(registries).outcome(json.get("on_complete")).getOrThrow();
Outputs yield = Outputs.ofItems(List.of(new ItemStack(Items.RAW_IRON, 6)));
onComplete.apply(RuleContext.of(level).position(vein).actor(player).score(0.72).build(), yield);
// yield.items().get(0) carries mypack:cut = clean (0.72 meets 2/3). With Qualia absent the type is unknown to Heddle,
// the outcome does nothing, and the ore comes out plain.
```
