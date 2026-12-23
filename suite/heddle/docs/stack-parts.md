---
title: "Heddle Stack Parts"
summary: "Reading what a stack is put together from: named stacks in a stack, answered by the item's own mod, read only."
kind: spec
status: active
updated: 2026-12-22
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/parts/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# Stacks in a stack (0.24.0)

An assembled axe is a head, a haft and a binding, each a real stack with its own components. **Stack parts** is how any other mod finds them: "this stack contains these named stacks". The mod whose item it is answers; Heddle asks it, follows the parts of parts, and makes sure the reading ends.

It is **read only**. How parts are stored, put in, taken out or worn is the item's own mod's business. Provisional until its first user ships.

## Answering for an item

```java
modBus.addListener(RegisterHeddleEvent.class, e -> e.parts(MyItems.AXE.get(), stack -> {
    final AxeParts in = stack.get(MyComponents.AXE_PARTS);
    return in == null ? List.of() : List.of(new StackPart("head", in.head()), new StackPart("haft", in.haft()));
}));
```

- One source per item, from any mod (a second throws); conventionally the mod that owns the item.
- It is asked whenever somebody wants to know, on both sides and on any thread that may read the stack: read the stack's own components, change nothing, keep it cheap. A source that asks Heddle for parts while it answers is told there are none.
- A name is 1 to 32 of `a-z 0-9 _`, used once in a holder. The order is the order parts are shown in.
- An empty stack is no part. What is in a part is that part's own item's answer, never the holder's.

## Asking

```java
HeddleApi.parts().of(stack);                 // head, haft, binding
HeddleApi.parts().all(stack);                // head, head/edge, haft, binding: each before what is in it
HeddleApi.parts().find(stack, "head/edge");  // one by its path, or empty
HeddleApi.parts().has(item);                 // whether a mod answers for it at all
```

Every stack given out is a copy, so changing it changes nothing in the holder. A stack inside its components is shared, as in any copy of the game's: reach that one through here too.

## What is left out

Each is left out with one log line per kind of item and reason, and the rest of the answer stands:

| What | Why |
|---|---|
| A part that is the same as something it is in (item and components) | It would never end |
| What is in a part 4 deep (`DEEPEST`) | A limit on the work, and far past any real assembly |
| Any part past the 64th (`MOST`) of one answer. `of` and `find` count what is directly in one holder; `all` counts its whole list in its order, so what is in a full first part can push out a later one | The same |
| What a source lists past its 256th entry | A list may be long by mistake, or never end |
| A second part of one name, or a name with a `/` | A path must mean one part |
| Every part of a source that throws an exception, or that was built against another version of a class | Its stack is read as having none |

## What it does not do

It says what is in a stack, not what that means. Tooltips, a part's qualia, a knack on a part and Jade lines belong to the mods that own them, and each asks here.
