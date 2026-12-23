---
title: "Heddle Component Describers"
summary: "Registering and querying per-DataComponentType describers so mods display another mod components without coupling."
kind: spec
status: active
updated: 2026-12-20
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/describe/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# A describer per data component type (0.9.0)

A **describer** turns one data component type's value into lines a player reads. The mod that owns the type registers it, and any other mod can then show that value, in a tooltip or a Jade line, in the owner's own words and colours, with neither mod naming the other.

## Registering one

```java
modBus.addListener(RegisterHeddleEvent.class, e -> e.describer(MY_COMPONENT, d -> List.of(
        Component.translatable("mymod.purity", d.value().purity()).withStyle(ChatFormatting.AQUA))));
```

- One describer per type, from any mod (a second throws); conventionally the mod that owns the type.
- A describer is handed a `Describing`: the value and its type, the holder's whole component map, the stack when the holder is an item, the tooltip context and flag, and the player looking, if known. It must not change the stack.
- Either side; keep it cheap. A describer that throws gives no lines, logged once per type.

## Asking for lines

```java
List<Component> lines = HeddleApi.describers().describe(stack, Item.TooltipContext.of(level), TooltipFlag.Default.NORMAL, player);
```

`describe(stack, ...)` gives every described type on the stack, in registration order; `describe(components, ...)` does the same for a bare component map (a fluid stack's, a target summary's). `has(type)` says whether a type is described.

**A value that is not on a stack yet** (a vein's Richness, shown in Jade before it is mined): the server builds a preview stack (it runs the yield's outcomes on a copy of the yield's item: Heddle never runs an outcome on a client) and sends it; the client asks for its lines.

## Seeing it

`/heddle describe` (a client command) prints the described lines of the stack in the main hand. Under the test switch (`-Dheddle.test=true`, or `/heddle test on` and a restart) Heddle registers a describer for `minecraft:max_damage`, so any damageable item shows one line ("Heddle's test describer: durability ..."). Qualia registers one for its values since Qualia 0.10.0 ([display](../../qualia/docs/display.md)).
