---
title: "Qualia Display, Tooltips & Jade"
summary: "Unified QualiaApi.lines formatter, colourblind bands and triangles, F3+H loss warning, and Jade tank/item/entity display."
kind: spec
status: active
updated: 2026-12-20
covers:
  - suite/qualia/src/main/java/dev/acemagex/qualia/compat/jade/**
depends_on:
  - suite/qualia/docs/architecture.md
---
# How qualia are shown

For a pack maker reading the lines, and for a mod author drawing them. Every value a thing carries is shown: no quale is hidden. The lines come from one place in Qualia, the formatter, which the item tooltip, Qualia's Jade lines, `/qualia lines` and the script binding all call, and which Heddle hands to every other mod, so they never disagree.

## A line

One line per quale a thing carries:

    Purity: 90% ▲

- **The name** (the quale's `name`, or the key `quale.<namespace>.<path>`) in the quale's own `colour`, or plain grey when its file gives none. That colour is for the name alone, to tell qualia apart; it never colours the value.
- **The value,** exactly what is stored (`90%`, `fair`, `2.5`, `a, strong`). In a band it is drawn red (bad), yellow (middle) or green (good); with no `bands`, or in no range, it is grey.
- **A small triangle** beside a good value (▲) or a bad one (▼), in the band's colour, so a band reads without colour; a middle value has none.
- **A value at the default is never stored, so it shows no line,** whatever band it would fall in. A thing at every default shows no lines at all.
- **A value whose quale is not declared** (its file removed or refused), or whose quale no longer lists that kind of carrier, is still shown, after the others, in dark grey: its ID and its raw stored number (`mypack:old_grade: 3`).
- Declared values come in quale ID order.

| Stored | Line |
|---|---|
| purity 90 (bands: bad to 19, middle 20 to 79, good from 80) | `Purity: 90% ▲`, the value and the triangle green |
| purity 50 | `Purity: 50%`, yellow, no mark |
| purity 10 | `Purity: 10% ▼`, red |
| cut fair (levels, no bands) | `Cut: fair`, grey |
| marks a and strong (labels) | `Marks: a, strong`, grey |
| an undeclared `mypack:old_grade` at 3 | `mypack:old_grade: 3`, dark grey |

**Labels** are drawn as one list, in the order of the quale's `labels`; no label has a colour or band of its own in this version. The empty set (on a quale whose default is not empty) shows as `none`.

**Keep lines short.** Jade cuts a dropped item's line wider than 250 pixels to plain uncoloured text. A name and a value of up to about 40 characters fit; a labels quale holding many long labels at once can pass it.

## Where the lines appear

- **The item tooltip,** right under the item's name, wherever a stack's tooltip is built: inventories, recipe viewers, and Jade's view of a dropped item (Jade draws the item's own tooltip there, so it needs no plugin). With advanced tooltips on (F3+H), a graded stack also shows a dim line: "Kept only by the pack's own recipes".
- **A block's tanks, in Jade** (when Jade is installed): for each tank whose fluid carries qualia, the same lines, under Jade's tank bars; when more than one tank has qualia, each group starts with the fluid's name. Jade's plugin settings list it as `qualia:tank_qualia`, to switch it off.
- **An entity, in Jade** (since 0.4.0, when Jade is installed): the same lines, under the entity's name, from the values the client already holds, which are synced with the entity ([Qualia on entities](entities.md#how-values-are-kept)). An entity at every default shows nothing. Jade's plugin settings list it as `qualia:entity_qualia`, to switch it off. **No tooltip exists for an entity,** so Jade is the only place a player sees its lines on screen; `/qualia lines entity <target>` and `Qualia.lines(entity)` give them as text.
- **A recipe's demand** (since 0.8.0): a recipe viewer's example stack for a Qualia ingredient carries a temporary marker, and its tooltip gives one line per requirement, drawn by the same formatter: "Purity: 90 or more ▲", the value in its band's colour, the test in words ("or more", "or less", "exactly", "with", "without", "any grade", "plain"). In EMI, a mark on the recipe lists what it needs and keeps ("Purity: lowest of Iron Ingot"), and each graded item has an info page ([Qualia in recipes](recipes.md#what-the-player-sees)).
- **No world, no lines:** a tooltip drawn in a menu outside any world shows none, since the client holds the quale definitions only while it is in a world.

## For a mod author

```java
List<Component> lines = QualiaApi.lines(RuleContext.of(level).item(stack).build(), Carrier.ITEM);
List<Component> mobLines = QualiaApi.lines(RuleContext.of(level).entity(mob).build(), Carrier.ENTITY);   // since 0.4.0
Component one = QualiaApi.line(QualiaApi.value(ctx, Carrier.FLUID, purity).orElseThrow());
```

- `QualiaApi.lines(ctx, carrier)`: every line for the context's carrier of that kind, declared ones first, unknown ones last; empty for a carrier at every default. It reads through the context like every read, on the client from the synced definitions, on the server from the loaded ones.
- `QualiaApi.line(value)`: one declared value's line (a value at the default gets its line too, since it was asked for).
- **Each line is an unstyled root with coloured children** (name, separator, value, mark), because Jade strips the colour of a line's root and keeps its children's. Add the lines as they are; do not restyle the root.
- **A mod that must not name Qualia** (every suite mod, but for a gas mod's [grades](gases.md)) asks Heddle: `HeddleApi.describers().describe(stack, context, flag, player)` gives these lines among those of every other described component (since 0.10.0, [describers](../../heddle/docs/describers.md)). For a bare component map (a fluid stack's) it gives the values of qualia on items and on fluids, since a map does not say which it came from. As in a tooltip, there are no lines outside a world.

## Colours

Every colour and both triangles are constants in one class of Qualia's (`dev.acemagex.qualia.display.LineStyle`): a name with no `colour`, the separator and plain values grey, the bands red, yellow and green, unknown values dark grey. Explicit colours win over Jade's theme, and the pack's Jade config overrides none.
