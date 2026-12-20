---
title: "Heddle Component Mergers & Remainders"
summary: "Multi-portion DataComponentType merging with MergeContext and holder-carried rational remainder tags."
kind: spec
status: active
updated: 2026-12-20
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/merge/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# Merging carriers' data

When a suite mod is about to put together amounts of the same item, fluid or gas whose data differ (a tank taking a second fluid, a vessel blending, two gas cells evening out), it asks Heddle. Heddle walks the components; each mod that owns a component type registers the **merger** that knows how that component's values become one. So a mod can blend without depending on the mod that owns the data. A merge carries no random source.

## The walk

For the union of every portion's components (the prototype plus each portion's changes) and every portion's remainder keys:

1. Every portion's value is equal **and** no portion carries a remainder for that type: kept, merger not called.
2. Otherwise: handed to that component type's merger in one call (`Merger.merge(ctx, portions)`), with each portion's own value and remainder for that type, in order.
3. Differing values with no merger, or refused by its merger: **the whole merge fails**, and the portions stay apart.

If a component has no merger registered and every portion's value is equal, the value is kept and any remainder for that type is dropped. With no mergers registered, amounts join only when their data are equal, as the game behaves today.

## Many-portion merge, context and remainders (0.6.0)

```java
MergeContext ctx = MergeContext.of(level, MergeKind.FLUID); // or MergeContext.of(side, registries, kind)
MergeResult r = HeddleApi.mergers().merge(DataComponentMap.EMPTY, ctx, List.of(
        new HeldPortion(tankPatch, tankAmount, tankRemainders),
        new HeldPortion(incomingPatch, incomingAmount)));
if (r instanceof MergeResult.Joined j) {
    // j.patch() against the same prototype; j.remainders() holds each merger's returned remainder tag
}
if (r instanceof MergeResult.Refused f) {
    // f.type() stopped it, f.reason() says why
}
```

- **`MergeContext`** is immutable and carries `side()` (`LogicalSide`, whose loaded data the merger reads — never guessed from the calling thread), `registries()` (`Optional<HolderLookup.Provider>`, absent when the asker has none), and `kind()` (`MergeKind`: `ITEM`, `FLUID`, `GAS` or `OTHER`; a fluid stack carrying gas is marked `GAS` by the asker).
- **`HeldPortion(patch, amount, remainders)`** holds one portion's patch, its amount (`>= 0`) and its holder's remainder tags by component type (a two-argument constructor stands in for none). At least two portions and no null elements are required.
- **`prototype`** is what every portion starts from: an item's default components, or `DataComponentMap.EMPTY` for a fluid or gas stack (NeoForge's `FluidStack` keeps its components as a patch over an empty map).
- **Every `Tag` is copied on the way in and on the way out** (`MergePortion`, `HeldPortion`, `Merged`, `MergeResult.Joined`), so a holder that changes its own tag afterwards never changes a result.

### What a remainder is, and a holder's duties

A blend that rounds at every step drifts over many small pours. The pack's rule is that **whatever holds a blend** (a vessel, a tank, a gas cell) keeps the exact running figure inside itself as remainder `Tag`s, one per component type, while **a stack taken out carries only the rounded patch and no remainder**. Heddle neither reads nor saves a remainder: it only carries copies between a holder and a merger, and each merger defines its own tag format.

A holder must:

- keep the remainder tags `MergeResult.Joined.remainders()` returns beside its contents, and save them with its own data;
- drop them when it empties, and whenever anything but a merge sets its contents (a rule, a command, a script);
- when it divides its contents between two holders, give each a copy of the remainder (a remainder is valid for any part of the contents: taking some out does not change the mean of what is left);
- when it takes in more of what it already holds, call the merger even when the incoming value equals its own: a "same contents, so just grow the amount" shortcut keeps a remainder that is no longer true.

What a merger does with a copy is its own business; Qualia's (0.9.0) holds a part's scaled figure within what the part shows, so small parts of one holder poured together never store more than the holder showed. A remainder is not written when the merged amount passes a `long`; the stored value is still right, and the next merges round as if no remainder had been kept. A remainder's figures are whole numbers of value times amount, so a holder of fixed size taking very small pours and venting back keeps a carried mean about half a unit off the true mean, on the side it came from (a 100 mB holder at 50 fed 1 mB at a time at 60 settles at a carried 59.5; one at 70 at a carried 60.5); without a remainder the first would stay at 50. Qualia's own limits are in its [rules page](../../qualia/docs/rules.md).

## The two-portion forms (0.5, not deprecated)

For a caller with no holder (for example, a compatibility mod merging into another mod's tank):

```java
Optional<FluidStack> blended = HeddleApi.mergers().mergeFluids(inTank, incoming);   // same fluid, amounts summed, kind FLUID
Optional<ItemStack> joined = HeddleApi.mergers().mergeItems(a, b);                  // same item, counts summed, no stack-size limit, kind ITEM

// the general two-portion form, kind OTHER:
MergeResult r = HeddleApi.mergers().merge(prototype, patchA, amountA, patchB, amountB);
```

These use the calling thread's side (the server's registries when running on the server, else absent) and take and return no remainders (`MergeResult.Joined.remainders()` is empty).

## Registering a merger

```java
modBus.addListener(RegisterHeddleEvent.class, e ->
        e.merger(MyComponents.GRADE.get(), (a, amountA, b, amountB) -> {
            if (a == null || b == null) return Merged.refused(Component.translatable("mymod.ungraded"));
            return Merged.value((int) ((a * amountA + b * amountB) / (amountA + amountB)));
        }));
```

- Heddle calls `Merger.merge(MergeContext, List<MergePortion<T>>)` for every merge.
- A merger that implements only the 0.5 two-portion method keeps working through `Merger`'s default many-portion method, which folds the portions pairwise in order through the two-portion call (skipping equal pairs, carrying a mid-fold `Absent` on as `null`, checking amount overflow with `Math.addExact`, ignoring the context and all remainders, and returning no remainder).
- A merger that can round once over all portions, read `ctx.side()` or `ctx.kind()`, or carry a remainder overrides `merge(MergeContext, List<MergePortion<T>>)` and returns `Merged.value(v, remainder)`, `Merged.absent(remainder)` (when every value lands on its default while the running figure is not exact), or `Merged.refused(reason)`.
- A side that carries none of the component arrives with `value == null`; a portion with no remainder arrives with `remainder == null`.
- **One merger per component type**; a second registration throws. Register in `RegisterHeddleEvent`; mergers are fixed after it.
- A merger that throws counts as a refusal (the reason names the failure).
- **0.6.0 breaks:** `Merged.Value` and `MergeResult.Joined` gained a remainder component (their one-argument constructors stay, but record patterns of one component stop compiling), and `Merged.absent()` is no longer one shared instance (check `instanceof Merged.Absent`, not `==`).

`/heddle merge <item a> <item b>` tries a merge in game: see [commands](commands.md).
