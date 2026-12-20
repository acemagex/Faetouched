---
title: "Heddle MadeEvent Notice"
summary: "Firing and handling MadeEvent so mods and scripts transform crafted, processed, or harvested outputs before delivery."
kind: spec
status: active
updated: 2026-12-20
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/MadeEvent.java
depends_on:
  - suite/heddle/docs/architecture.md
---
# The made notice

A mod that turns inputs into outputs (a process step, a stint's harvest, a recipe run by a mod's plugin) posts a **made notice** before it hands the outputs over. Other mods listen and may change the outputs. That lets, for example, Qualia's carry rules live with Qualia's own data while the process's data never mentions Qualia.

```java
Outputs outputs = Outputs.ofItems(List.of(result));
outputs = MadeEvent.post(processId, consumedItems, consumedFluids, outputs, ctx);
// hand over outputs.items() / outputs.fluids(): same order, same number
```

`MadeEvent` is an ordinary NeoForge event on `NeoForge.EVENT_BUS`, posted on the server, not cancellable. It carries:

| Accessor | What |
|---|---|
| `process()` | an ID for what ran: the process, the stint's sequence, the recipe |
| `consumedItems()`, `consumedFluids()` | the stacks used up (unmodifiable copies) |
| `outputs()` | the stacks about to be given |
| `context()` | the `RuleContext`, with the score when there is one |

## What a listener may do

- **Change a stack** in `outputs()`, or **replace the stack at an index** (`outputs().items().set(i, stack)`).
- **Never add or remove** one: `Outputs`' lists are fixed in size, so `add` and `remove` throw. A poster that maps outputs to slots (a machine's output slots, a crafting result) can always hand them back.

If a real poster ever needs listeners to add stacks, that will be a separate list added beside these, not a change to them.

## Listening

```java
NeoForge.EVENT_BUS.addListener(MadeEvent.class, e -> {
    if (!e.process().equals(MY_PROCESS)) return;
    ItemStack first = e.outputs().items().get(0);
    first.set(MyComponents.GRADE.get(), 3);
});
```

From a KubeJS server script, with no binding from Heddle (read in KubeJS's source; run by the test world's H1 on a headless server, 2026-12-01):

```js
NativeEvents.onEvent(Java.loadClass('dev.acemagex.heddle.api.MadeEvent'), e => {
  if (String(e.process()) == 'mypack:smelt_ore') e.outputs().items().set(0, Item.of('minecraft:iron_ingot', 2))
})
```

## The notice and outcomes

Both are kept. A process's own data can name an outcome directly ("set this quale from this score"), and `Outcome.apply` receives the same `Outputs` a notice would hand over. The notice is for the case where the rule should live with another mod's data. For an outcome run outside a notice, the caller passes its own `Outputs` (`Outputs.none()` when there is nothing to hand over).

`/heddle made <process> with <item>` posts a test notice in game: see [commands](commands.md).
