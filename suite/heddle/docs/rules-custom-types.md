---
title: "Heddle Rules: Late Binding & Registering Custom Types"
summary: "Late binding, unknown-type fallbacks, client-safety declarations, reading rules in Java, and registering custom rule types."
kind: guide
status: active
updated: 2026-12-31
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/rule/**
depends_on:
  - suite/heddle/docs/rules-context.md
---
# Heddle Rules: Late Binding & Registering Custom Types

## Unknown types and late binding

- **A type nobody registered is not an error.** The rule reads, and answers as a stand-in: a condition says no (reason `heddle.rule.unknown_type`), a quantity is 0, an outcome does nothing. One warning per type and kind is logged, at the first read, and again only after the registered types change. So a pack's data that names a mod which is not installed still loads.
- **Every rule binds late.** What the reader returns holds the type's ID and settings and resolves them against the registered types; when those change (a script reload, for one), it resolves again at its next evaluation, which costs one integer compare when nothing changed. So a type that arrives after the data was read starts answering by itself, a replaced type answers with its new code, and nobody holding parsed rules has to do anything.
- **Bad settings** for a known type are an error at the first read, with the path (`conditions[2]: heddle:compare: right: missing`): the owning mod decides whether that refuses its file. Bad settings found at a later re-resolve (a type replaced by one that reads its settings differently) log one warning, and the rule answers as a stand-in until the types change again.
- **Rules on a client (0.6.0).** Every rule type is server-only by default. A rule read through Heddle answers `answersOnClient()` true only when its type declared yes for its settings and every nested rule its `parse` read through Heddle's reader says yes (`answersOn(level)` is always true on a server level, and follows `answersOnClient()` on a client); bare numbers answer yes, focused rules follow their inner rule, and outcomes, script types and late script rules always answer no. It is worked out again at every re-parse and never kept across a reload. Among Heddle's own types, `all`, `any`, `not`, `compare`, `if` (as a quantity), `constant` (and bare numbers), `sum`, `product`, `clamp`, `curve`, `score`, `min`, `max`, `difference`, `quotient`, `round`, `fluid_is`, `item_is` (0.21.0), `tool_can` (0.7.0), `health` (to see on a client), `time_of_day`, `moon_phase`, and `light` with `kind: "sky"` or `"block"` answer on a client; `light` with `kind: "combined"` or no `kind`, `chance`, `random`, `pick`, `predicate`, `loot_number` and every outcome are server-only. A rule evaluated anyway on a client where it cannot answer gives the stand-in (no with `heddle.rule.server_only`, "This needs the server", or the rule's own `reason`; 0; nothing) and logs once per rule. The exception is a condition or quantity that resolves to no rule at all (its type is not registered, or its settings stopped reading at a re-resolve): it answers on a client as on a server (no with `heddle.rule.unknown_type`, or its own `reason`; 0) and logs no server-only line, though `answersOnClient()` stays false for it.

## Reading rules in your mod

```java
// in AddReloadListenerEvent; the lookup matters for tags, see below:
HolderLookup.Provider registries = event.getServerResources().getRegistryLookup();
// inside the reload listener:
RuleReader reader = HeddleApi.rules(registries);
DataResult<Condition> rule = reader.condition(json.get("when"));
rule.ifError(e -> LOG.error("{}: {}", fileId, e.message()));

// a rule inside your own Codec:
Codec<MyRecipe> CODEC = RecordCodecBuilder.create(i -> i.group(
        HeddleApi.rules(registries).conditionCodec().fieldOf("when").forGetter(MyRecipe::when)
) .apply(i, MyRecipe::new));
```

`HeddleApi.rules()` with no argument binds to the running server's registries, and throws `IllegalStateException` when no server is running. Encoding a rule through the Codecs gives back the JSON it was read from (`source()`). With `event.getRegistryAccess()` instead, a rule that names a tag inline is refused at a server's first start ([why](rules-vanilla-bridge.md)).

## Registering a type

```java
@Mod("mymod")
public final class MyMod {
    public MyMod(IEventBus modBus) {
        modBus.addListener(RegisterHeddleEvent.class, e -> {
            e.condition(ResourceLocation.fromNamespaceAndPath("mymod", "roofed"), Roofed::parse);
        });
    }
}

record Roofed(JsonElement source) implements Condition {
    static DataResult<Condition> parse(JsonObject settings, RuleReader reader) {
        return DataResult.success(new Roofed(settings));
    }

    @Override
    public Verdict test(RuleContext ctx) {
        return ctx.position()
                .map(pos -> Verdict.of(!ctx.level().canSeeSky(pos.above()), Component.translatable("mymod.not_roofed")))
                .orElseGet(() -> Verdict.no(Component.translatable("mymod.no_position")));
    }
}
```

- `RegisterHeddleEvent` is a mod-bus event, posted once on the main thread during common setup, to each mod in turn with its container active.
- A type's ID must be in your mod's namespace; a second registration of an ID throws. After the event, the Java types are fixed.
- Read nested rules with the `reader` you are handed, and prefix their errors with where they sit, so the path reaches the pack maker.
- Never throw for a missing context field: answer no with a reason (a condition) or a documented fallback (a quantity).
- `Verdict.no` always needs a reason; the record refuses a no without one.
- **Reserved setting names** (since 0.6.0). Heddle owns `type`, `reason`, `subject` (`RuleReader.RESERVED`) and every name starting with `heddle_` (`RuleReader.RESERVED_PREFIX`; check both with `RuleReader.reserved(key)`). Heddle reads `reason` and `subject` itself and takes `reason`, `subject` and every `heddle_` key off a copy of the rule's settings before any type's `parse` sees them (`type` stays in the settings, and `source()` keeps the caller's JSON untouched). Never read one of Heddle's names as your own; every setting Heddle adds to rules later starts with `heddle_`.
- **Answering on a client** (since 0.6.0). A type is server-only unless its author declares otherwise: override `answersOnClient(JsonObject settings)` to return `true` only when a rule with those settings reads only what a client holds (the context's level, position, entity, stacks, synced data), draws no random number and needs no server state. Heddle calls it after a successful `parse`, with the same settings, and combines it with every nested rule `parse` read through the handed `RuleReader` (an outcome type's answer is ignored, since outcomes never run on a client). **The declaration is the author's promise for everything the rule evaluates.** A rule `parse` reads through the handed reader is folded in for you. A rule it does not read through that reader (JSON kept and read later, a rule built in code, a rule looked up by ID) is not, and `answersOnClient` is given only the settings, never the parsed rule: so declare `false` unless the settings alone show that every such rule can answer on a client.
- **Reading the stack alone** (since 0.21.0; Qualia's `qualia:quale` and `qualia:quale_is` say so when the rule names `"carrier": "item"`). Override `readsStackAlone(JsonObject settings)` to return `true` when a rule with those settings reads the context's item stack and nothing else: no level, time, place, entity, fluid, other subject or chance. An owner may then keep the rule's answer for as long as the stack is the same and no data was reloaded (on a client, no new data was synced), and may refuse a rule that says no. It is folded over nested rules as `answersOnClient` is, and a rule with a `subject` never says yes. Among Heddle's own, `item_is`, `tool_can` and numbers do, with `all`, `any`, `not`, `compare`, `if` and the arithmetic when everything inside does. `answersOnClient` does not promise this: `time_of_day` answers on a client too.
- **Words for players** (since 0.36.0). Override `says()` on a condition or a quantity: a clause for tooltips and recipe pages ([how it reads](rules-in-machine-recipes.md)). Without it the type is named by a translation or its ID.
- **Which threads call your type.** `parse` may run on any thread, several at once. A rule inside a loot table, a predicate file or an item modifier is read on vanilla's loot-loading worker threads, in parallel, and before that reload's reload listeners have run, so your mod's own data from the same reload is not loaded yet. Every rule is also read again, on whichever thread next evaluates it, after the registered types change (each script load, so twice per `/reload`). So `parse` must be safe on any thread, change nothing outside the rule it returns (nor the settings it is handed), and not depend on data your mod loads in a reload listener: check such data when the rule answers, as Qualia's own types do.
- **Where rules are evaluated.** On the level's own thread: the server thread for a server level. A type may assume it, and must, for the level's random source (the default for `chance`, `random` and `pick`) throws when two threads use it at once.

## What is left for later

- Script-registered types joined the same registries as a second source of types in 0.3.0 ([scripts](scripts-rules.md)); nothing above changed.
- Every type declares whether it can answer on a client since 0.6.0 (server-only by default); a watch service by which the server evaluates a server-only rule and sends its answer to a client comes with its first caller ([architecture](architecture.md#registries--rule-evaluation)); no mod has needed it yet.
