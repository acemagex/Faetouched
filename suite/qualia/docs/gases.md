---
title: "Qualia on Gases"
summary: "GasGrade and QualiaApi.gas(): how a gas engine keeps, mixes, saves and shows the qualia of gas cell by cell, and how rules read them."
kind: reference
status: active
updated: 2026-12-23
covers:
  - suite/qualia/src/main/java/dev/acemagex/qualia/api/GasGrade.java
  - suite/qualia/src/main/java/dev/acemagex/qualia/api/GasGrades.java
  - suite/qualia/src/main/java/dev/acemagex/qualia/gas/**
depends_on:
  - suite/qualia/docs/architecture.md
---

# Qualia on gases

For the author of a mod that simulates gas in the world, and for a pack maker who declares a quale on gas (since 0.11.0). Qualia does the arithmetic. The gas mod keeps the result beside each cell, moves it with the gas, and saves it.

## A grade

A `GasGrade` is the qualia of the gas in one cell.

- **`null` is plain gas.** Gas that was washed with plain gas for long may keep a hair of a value that no cell shows; it has a grade until its cell is empty.
- **Equal grades are one object**, however they were made and on whatever thread, so `==` compares two cells.
- It never changes. Gas that moves or splits hands on the same reference.
- It holds each value in steps of 1/4096 of a stored value. What a cell shows is a whole stored value, as on a stack.

`QualiaApi.gas()` gives the operations, for the server's side:

| Method | What it does |
|---|---|
| `merge(a, amountA, b, amountB)` | the grade of two amounts that become one |
| `value(grade, quale)` | what the cell shows of a quale |
| `with(grade, quale, written)` | the grade with one quale set as data writes it: how gas gets its first quality |
| `intoTank(grade, stack)`, `fromTank(stack, remainder)` | to and from a fluid stack, with the remainder tag |
| `forRules(grade, stack)` | fills the fluid stack of a rule's context |
| `codec()` | the saved form |

```java
// one layer of gas goes from one cell to the next, which holds the same gas
grades[to] = QualiaApi.gas().merge(grades[to], layers[to], grades[from], 1);
layers[to]++;
if (--layers[from] == 0) grades[from] = null;
```

## Mixing

`merge` reads no world, changes nothing and never refuses, so call it once it is sure that the gas moves. Its amounts are what each side brings: what the cell held before, and what comes in. They are in any unit both sides share, up to `GasGrades.MAX_AMOUNT`; a side of 0 does not count. Each quale mixes by its own [`combine`](qualia-files.md#combine-rules):

- **`weighted`:** the mean by amount, rounded to the nearest 1/4096, halves to the even step. Rounding that has no direction does not add up: in a closed room where single layers wander for 600,000 tries, the mean stays within 0.05 of a stored value. In a stream that flows one way, each cell may stay 1/1024 behind the one before it, which shows after about 60 cells.
- **Any other rule** combines the values the two cells show, and its `min_share` is judged in that one merge. So does `weighted` on a shape that another mod registered: it keeps no finer value, and drifts as that shape rounds.
- **A quale that is not declared**, or no longer lists `gas`, stays where both sides hold the same and is left out otherwise.

What a cell shows is its figure plus 1/16, rounded down. A cloud whose true mean is exactly 40 holds figures a hair to both sides of 40, and this way all of it shows 40.

**While two grades mix, most cells differ;** a cloud that has mixed holds one grade or a few. A list of a chunk's grades is therefore long for a while, longest where the gas nearly fills its room. In a simulated closed room of 1,728 cells, 6 layers in each and 256 moves a tick, 1,490 different grades were left after 7 minutes, 658 after 14 and 23 after 28. Size a saved list for a grade in every cell.

**A share does not protect a cloud.** One layer that joins seven is 12.5% of the eight, and more in an emptier cell, so a higher share protects only the fuller cells. With `{ "rule": "highest", "min_share": 10 }`, one tainted layer taints every cell it enters, and those cells taint the next, until the whole cloud shows the taint. For something that should thin out, use `weighted`.

## Into a tank and out

A tank holds a fluid stack, so what enters it is what lists `fluid` as well as `gas`: a quale for gas alone is left behind, and one for fluids alone is not taken out with the gas.

- `intoTank` writes the shown values on the stack, in place of every quale it held, and returns the remainder tag for the fraction, or `null` when there is none. Keep the tag beside the stack as [a holder of a blend](rules.md#holding-a-blend-remainders) does, under the type `qualia:values`. Tanks then mix through Heddle's merger, which counts the fraction.
- `fromTank` with that tag gives back the very grade that went in, less what the tank could not hold, with one exception: a figure a hair under a whole value enters the tank as the whole value, a gain of at most 1/16. Without the tag it knows the shown value alone.
- An empty stack is left as it is.

## In rules

A gas is in a rule's context as its fluid stack. The gas mod fills one with `forRules`, builds the context with it, and [`qualia:quale` and `qualia:quale_is`](rules.md) read it with `"carrier": "gas"`. With no `carrier` named, a quale that lists gas alone is read off the gas. No rule writes gas: an outcome with `"carrier": "gas"` is refused.

<!-- schema: rule -->
```json
{ "type": "qualia:quale_is", "quale": "mypack:purity", "carrier": "gas", "at_least": 60 }
```

## Saved form

<!-- schema: none: a grade as a gas mod saves it, not a pack file -->
```json
{ "format": 1, "figures": { "mypack:purity": 276480 } }
```

`figures` are 4096ths of the stored value: 276480 is 67.5. The codec needs no definitions and may run on any thread, so a chunk's grades load before or after Qualia's files, and a quale whose file is gone for a while keeps its figure. It has no form for plain gas. A `format` it does not know, an empty `figures` or a figure no stored value could have is an error, never a silent plain gas.
