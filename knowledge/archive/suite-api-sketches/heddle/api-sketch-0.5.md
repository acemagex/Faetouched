# Heddle 0.5.0: a bridge to vanilla's predicates and loot tables, and a block as a subject, on paper

Backlog B-100 (phase 1, segment 6b). The sketch the brief asks for before any implementation, beside the design records of 0.2.0 ([api-sketch.md](api-sketch.md)), 0.3.0 ([api-sketch-2b.md](api-sketch-2b.md)) and 0.4.0 ([api-sketch-0.4.md](api-sketch-0.4.md)), whose shapes it keeps: nothing in 0.4.0's `api` changes, and everything below is added. Once agreed, the pack maker's and the mod author's pages in this folder are written from it, and this page becomes the record of the segment's choices.

Sources: the brief (`.claude/handoffs/2026-12-02-phase1-heddle-vanilla-bridge-brief.md`); Heddle 0.4.0's code (`RuleContext`, `Subject`, `Outputs`, `rule/Reader`, `rule/Bound`, `rule/TypeLookup`); Qualia 0.3.0's `quale/Definitions` and `Qualia` (its reload window) and its `rules.md`, "Mistakes, and when they are caught"; and Minecraft 1.21.1's and NeoForge 21.1.265's classes, read with `javap -p` and `javap -c` from Prism's bundled JDK over NeoForge's patched client jar first, then the vanilla client jar (`libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar`, Mojang names). Every class and member named below was read there; where a behaviour matters, its bytecode was read, and the evidence is quoted in section 1.

**Status.** Agreed as written by the plan's session (f6861012), 2026-12-02, with three things to fold in while building: the fallback of `this_entity` to the actor gets its own sentence in `rules.md` with the way to avoid it; the pack maker's page says that a vanilla condition reading one of the five parameters that never cross goes beside `heddle:rule`, never inside a `predicate`; the two gaps of section 6 go to the author, and neither is built before an answer.

**Revision 1** (after the first review of `f16e3be7`): the predicate is always tested, and the missing parameters only explain a no (section 2, choices 9 and 11, test row 3). Marked "revision 1" where the text changed.

**Revision 2** (while building): an entity's loot is rolled in `LivingEntity.die()`, which calls `dropAllDeathLoot` while the mob is at no health, and 0.4.0's entity subject reads as gone once `isAlive()` (`!isRemoved() && getHealth() > 0`, both read with `javap`) is false. So `this_entity` from a mob's loot table would have read as a missing subject in exactly the case a loot bridge is for. Added: `Subject.entityUntilRemoved(Entity)` and `RuleContext.Builder.entityUntilRemoved(Entity)`, an entity present until it is removed even once dead, and `Subject.untilRemoved()`; the loot bridge hands every entity over that way (section 3.1, section 4, choice 24). Also the section 1.5 row on the five parameters that never cross now says such a predicate is tested and a no names the parameter (the third review's note).

**Revision 3** (after the review of `10bb9a3f`): a loop through `heddle:rule` is stopped by a depth count, and the per-load caches are keyed on what only a reload replaces (section 2, "Loops"); `toBuilder()` places an own block again at the copy's position.

**Revision 4** (the author's call, relayed 2026-12-03): section 6b, the world quantities and `fluid_is`, built after the core (choices 25 to 28); section 6's gaps are no longer only a menu. The graded-drop example with `value` as a quantity is superseded (section 3).

**Marks.** A line ending **(choice)** is a decision the brief left open; each is listed again under "Choices" at the end.

## The shape in one paragraph

Both directions can be built soundly, and both reuse vanilla's own machinery rather than imitating it. **A rule uses a vanilla predicate** through a new condition type, `predicate`, whose setting is a vanilla loot condition written inline or a predicate file named by its ID: Heddle builds a vanilla `LootContext` from the rule's context (the entity, the position, the item as the tool, the block, every named subject whose name is a vanilla parameter name, and the context's own random source) exactly as `/execute if predicate` does, and asks the predicate. The predicate is always tested, so Heddle's yes or no is always vanilla's; when it says no while something it refers to is missing from the context, the reason names what was missing, found by vanilla's own validator (revision 1); nothing it does can throw past Heddle. A vanilla number provider becomes a quantity the same way (`loot_number`), since it is the same mechanism. **A loot table uses a rule** through one loot condition type, `heddle:rule`, and one loot function type, `heddle:outcome`: the loot context's things arrive as named subjects under vanilla's own parameter names, its origin as the position, its random source as the context's, and the function hands the outcome the one stack it is making, so `qualia:set_quale` in a loot table grades the drop. **A block as a subject** is a fourth kind of `Subject`: a position in a level and the block there, read live (absent while its chunk is not loaded; a chunk is never loaded) or fixed (as a loot table hands over a block already broken). A focus on it moves the context's position to the block. Recommendation on Heddle's own world conditions: none; the bridge says every condition the brief listed, and the one thing it cannot say is a number about the world (light, time of day, health), which is a later choice.

## 1. Feasibility: what the classes say

### 1.1 What a vanilla condition reads

A vanilla loot condition is `LootItemCondition`, a `Predicate<LootContext>` and a `LootContextUser` (`getReferencedContextParams()`, `validate(ValidationContext)`). Everything it reads comes from the `LootContext`:

- `getParamOrNull(param)` / `hasParam(param)` / `getParam(param)` (the last throws `NoSuchElementException` when absent) over the parameters in its `LootParams`;
- `getRandom()`, the context's `RandomSource`;
- `getLevel()`, a `ServerLevel`;
- `getLuck()`;
- `getResolver()`, a `HolderGetter.Provider` through which `minecraft:reference` finds predicate files.

The parameters (`LootContextParams`, all twelve): `this_entity` (Entity), `last_damage_player` (Player), `damage_source` (DamageSource), `attacking_entity`, `direct_attacking_entity` (Entity), `origin` (Vec3), `block_state` (BlockState), `block_entity` (BlockEntity), `tool` (ItemStack), `explosion_radius` (Float), `enchantment_level` (Integer), `enchantment_active` (Boolean).

### 1.2 The parameter sets, and why Heddle uses its own

`LootContextParamSets` holds 23 sets (`empty`, `chest`, `command`, `selector`, `fishing`, `entity`, `equipment`, `archaeology`, `gift`, `barter`, `vault`, `advancement_reward`, `advancement_entity`, `advancement_location`, `block_use`, `generic` (the field `ALL_PARAMS`), `block`, `shearing`, four `enchanted_*`, `hit_block`). None fits a Heddle context, which may hold any mix: `generic` *requires* every one of the twelve (its builder lambda calls `required` twelve times; read from `javap -c`), and every other set requires some (`command` requires `origin`, `entity` requires `this_entity`, `origin` and `damage_source`).

`LootParams.Builder.create(set)` (bytecode read): it computes the parameters given but not allowed (`Sets.difference(params, set.getAllowed())`) into a local it **never uses**, and throws `IllegalArgumentException` only when a *required* parameter is missing. So the allowed list is not enforced in 1.21.1. Heddle does not lean on that dead code: it builds **its own set**, every parameter optional, with the public `LootContextParamSet.Builder` (`optional(param)` twelve times, `build()`), so `create` can never throw for it whatever a later version does with the allowed list (choice).

### 1.3 What a condition does when a parameter it needs is missing

Read in the bytecode of the conditions that read parameters:

- `LocationCheck` (`location_check`): `getParamOrNull(ORIGIN)`, and answers false when it is null.
- `LootItemEntityPropertyCondition` (`entity_properties`): `getParamOrNull` of its entity and of `ORIGIN`, then `EntityPredicate.matches(level, origin, entity)`, which answers false for a null entity and skips the position checks for a null origin (`aload_2; ifnonnull`).
- `ConditionReference` (`reference`): looks the name up through `getResolver()`; a missing one logs `Tried using unknown condition table called {}` as a warning **at every test** and answers false; a loop logs `Detected infinite loop in loot tables` and answers false.
- The other vanilla conditions read their parameters with `getParamOrNull`/`hasParam` too; a mod's condition may use `getParam`, which throws.

So a vanilla condition usually answers a plain false when something is missing: no reason, and nothing tells a missing parameter from a predicate that does not hold. Heddle gives a better answer by asking vanilla's own validator, which walks composites (`CompositeLootItemCondition.validate` validates every term) and reports a referenced parameter the set does not provide: `new ValidationContext(new ProblemReporter.Collector(), set, resolver)`, `condition.validate(vc)`, `collector.get()`. Section 2 says how that turns into "this needs `attacking_entity`, which is not here". And every test is wrapped so that whatever a condition throws (a mod's `getParam`, a bug) becomes a no with a reason and one log line, never an exception out of Heddle.

### 1.4 Building a loot context outside loot generation, and its cost

Vanilla does exactly this for `/execute if predicate`. `ExecuteCommand.checkCustomPredicate` (bytecode read): `new LootParams.Builder(source.getLevel()).withParameter(ORIGIN, source.getPosition()).withOptionalParameter(THIS_ENTITY, source.getEntity()).create(LootContextParamSets.COMMAND)`, then `new LootContext.Builder(params).create(Optional.empty())`, `ctx.pushVisitedElement(LootContext.createVisitedEntry(predicate))`, `predicate.test(ctx)`.

- `LootContext.Builder` has `withOptionalRandomSource(RandomSource)`; `create` takes it, else the level's random, and sets the resolver to `level.getServer().reloadableRegistries().lookup()` (bytecode read). So **the context's own random source goes straight in**, shared, and a seeded Heddle context stays repeatable through a predicate that rolls (`random_chance`).
- The cost per test: one small `HashMap` (at most nine entries), a `LootParams`, a `LootContext` and its visited set: the same objects a datapack's `execute if predicate` builds every tick. Acceptable, and paid only by a rule that holds a `predicate`.
- **It needs a `ServerLevel`** (`LootParams.Builder(ServerLevel)`). A Heddle context takes any `Level`; on a client level the bridge answers no with a reason (choice; whether rules answer on the client is already open in `rules.md`).

### 1.5 What a Heddle context can supply, and what it cannot

| Vanilla parameter | From a Heddle context | Notes |
|---|---|---|
| `this_entity` | the context's `entity()` (its own, or the focused entity subject); else a subject named `this_entity`; else the `actor` | (choice: the order) |
| `origin` | `position()` as `Vec3.atCenterOf(pos)` (what vanilla's block loot gives); else the entity's own `position()` | (choice) |
| `tool` | `item()`; else a subject named `tool` | |
| `block_state` | `block()` (new, section 4); else a block subject named `block_state` | |
| `attacking_entity`, `direct_attacking_entity` | entity subjects of those names | |
| `last_damage_player` | an entity subject of that name, when it is a `Player` | |
| `damage_source`, `explosion_radius`, `enchantment_level`, `enchantment_active`, `block_entity` | **never**: a Heddle context has no place for them | a predicate that reads one is still tested and answers as vanilla does without it: `damage_source_properties` no (and the no names the parameter), `survives_explosion` yes, `enchantment_active_check` and the number provider `enchantment_level` throw (`getParam`), so the rule answers as a throw (choice: no new context fields for them; revision 2's wording, corrected after the review of `5bcb65de`) |
| the random source | `random()`, shared | |
| the level | `level()`, when it is a `ServerLevel` | |
| luck | 0 | (choice: vanilla gives luck only to chests and fishing) |

Fluids have no vanilla parameter, so no vanilla predicate can say anything about a fluid (section 7).

### 1.6 The loot side

- **Types to register:** `LootItemConditionType(MapCodec)` in `Registries.LOOT_CONDITION_TYPE` and `LootItemFunctionType<T>(MapCodec<T>)` in `Registries.LOOT_FUNCTION_TYPE` (both public records, read). The function extends `LootItemConditionalFunction` (its `commonFields` gives the usual `conditions` list; `run(ItemStack, LootContext)` returns the stack). Heddle registers these two and nothing else (a `DeferredRegister` each).
- **Reading the rule inside a loot table needs registries.** Loot tables, predicates and item modifiers are read by `ReloadableServerRegistries.reload`, on worker threads, with `EmptyTagLookupWrapper.createSerializationContext(JsonOps)` (bytecode read): a `RegistryOps` made from a `HolderLookup.Provider`, so its `lookupProvider` is a `RegistryOps.HolderLookupAdapter`, whose own `lookupProvider` field is that `HolderLookup.Provider`. **Both fields are public in NeoForge's patched `RegistryOps`** (read). So the codec reads the Heddle rule at once, with `HeddleApi.rules(provider)`, inside the same reload: a bad rule refuses its loot table file there, as vanilla refuses a file with any bad function (`Couldn't parse element`), with Heddle's path in the message.
- When the ops are anything else (a mod decoding loot conditions with plain `JsonOps`), the codec keeps the JSON and reads the rule at its first use against the running server's registries; if it then does not read, it answers as a stand-in and logs one error per load (choice: never a throw inside loot generation).
- **Tags** are empty in that lookup while loot tables load (`EmptyTagLookupWrapper`); a tag named in a rule reads as a named set bound later, exactly as vanilla's own loot tables handle tags.
- **Thread safety:** loot files are read in parallel. Heddle's reader is already safe for that (`TypeLookup`'s warnings are a `ConcurrentHashMap`, `Bound` resolves under a lock, the registries are immutable); the build adds a test world row that reads many rules during `/reload` and checks the log is clean.

### 1.7 Qualia's promise on the reload window

Qualia checks a rule against its quale files when it is read, unless a data load is under way (`Definitions.forReadCheck()` returns the empty set while `reloading`). A load begins on `/reload` and `/datapack` typed or run through `/execute` (marked when the command is parsed, before any loot table is read), and at server start (`AddReloadListenerEvent`, at `HIGHEST`, which fires after loot tables are read, while no previous set exists, so nothing is checked early). Heddle's loot types read their rules **while loot tables are read**, in that same window, so a `qualia:` rule inside a loot table is checked at its first answer exactly as any rule read during a load: the promise stays true, and the cases it already names as not seen (a reload from inside a function, a reload another mod starts by code) are the same for loot tables as for everything else. A rule read late (the fallback above) is read with no load under way, so Qualia checks it when it is read, which is also within the promise. Nothing in Qualia changes.

**Verdict: both directions and the block subject can be built soundly as the brief describes.** Two limits, both stated in the docs: five parameters never cross from Heddle into vanilla (table above), and a predicate answers only on a server level.

## 2. A rule uses a vanilla predicate

### The condition `predicate`

| Kind | Type | Settings | Answer |
|---|---|---|---|
| condition | `predicate` | `predicate`: a vanilla loot condition as an object (inline), or a string naming a predicate file (`"mypack:night"`, from `data/mypack/predicate/night.json`) | builds a loot context from the rule's context (section 1.5) and tests the predicate |

- One key for both forms (choice: a string is an ID, an object is inline; vanilla's `/execute if predicate` takes both the same way). A list is refused when read (`predicate: an object or a predicate's ID`): vanilla's own way to join several is `{"condition": "minecraft:all_of", "terms": [...]}`, and Heddle's is `all`.
- **Inline** is read when the rule is read, with `LootItemCondition.DIRECT_CODEC` over the reader's `RegistryOps` (so biomes, enchantments and tags resolve as vanilla reads them); a bad predicate is a read error with vanilla's message under the path (`predicate: No key condition in MapLike[...]`).
- **By ID** binds late, like every rule: the ID is looked up at each test in the running server's `reloadableRegistries().lookup()` under `Registries.PREDICATE`, so a predicate file added or changed by `/reload` is followed without rereading the rule. A missing ID answers no (`heddle.condition.predicate.unknown`, "No predicate named %s") and logs one warning per ID per load (choice: not vanilla's warning at every test, which `minecraft:reference` would give).
- **Answers:**

| Case | Answer |
|---|---|
| it holds | yes |
| it does not hold | no, `heddle.condition.predicate` ("The predicate does not hold"), or the rule's own `reason` |
| it does not hold, and it reads a parameter the context does not hold | no, `heddle.condition.predicate.needs` ("This needs %s, which is not here", naming vanilla's parameter names), or the rule's own `reason` |
| the level is not a server level | no, `heddle.condition.predicate.client` |
| the predicate throws | no, `heddle.condition.predicate.failed`, and one error in the log for that rule (once, like the guard against infinity) |
| a `subject` focus on a missing subject | as every rule: no, `heddle.rule.no_subject` |

- **The predicate is always tested, and "needs" only explains a no** (choice; revision 1, from the first review: an earlier draft answered no *without testing* when a referenced parameter was missing, which changes vanilla's answers, since vanilla refers to optional parameters on purpose: `killed_by_player` is just `hasParam(last_damage_player)`, so `inverted` of it, "not killed by a player", must answer yes with no player, and an `any_of` with a term that reads a missing parameter may still hold through another term). So Heddle's answer is always vanilla's answer; only the reason of a no differs. The parameters a predicate refers to are what vanilla's validator reports missing: at the first no after a load, Heddle validates the predicate against its all-optional set (the baseline) and against that set less each parameter in turn (twelve more validations), keeps the parameters whose removal adds a problem, and caches that set beside the predicate, keyed on the server's loot lookup (which `/reload` replaces). A no then names those of them the context did not supply (one set difference over at most twelve entries), or says plainly that the predicate does not hold when it supplied them all. A predicate that names other predicate files (`reference`) is validated through the same resolver, so their parameters count too. The reason is a hint, not a proof: "this needs `attacking_entity`" means the predicate said no while one it refers to was absent.
- **Focus:** `"subject"` works as on every rule: `{ "type": "predicate", "subject": "parent_a", "predicate": { "condition": "minecraft:entity_properties", "entity": "this", "predicate": { "flags": { "is_baby": true } } } }` asks it of parent A, because the focus makes parent A the context's `entity()`, which becomes `this_entity`.
- **The random source:** the context's, handed over with `withOptionalRandomSource`, so `{ "condition": "minecraft:random_chance", "chance": 0.5 }` in a seeded context gives the same answers each time, and draws from the same stream as Heddle's own `chance`.
- **Loops:** the predicate is pushed as a visited element before it is tested, as `/execute` does, so a predicate file that names itself through `minecraft:reference` ends in vanilla's loop guard (false, which Heddle reports as "does not hold"). A loop **through Heddle** (a predicate file holding `heddle:rule` whose rule names that file) passes a fresh loot context, with a fresh visited set, at each crossing, so vanilla cannot see it (revision 3, from the review of `10bb9a3f`): Heddle counts crossings per thread and answers no past 16 deep (`heddle.condition.predicate.loop`, one error in the log), instead of the stack overflowing. The caches (a missing ID's warning, the referenced parameters) are keyed on the server's reloadable registries holder, which only a reload replaces (a loot context's resolver is a new object at every call: revision 3).

### The quantity `loot_number`: a vanilla number provider (built, being the same mechanism)

| Kind | Type | Settings | Answer |
|---|---|---|---|
| quantity | `loot_number` | `provider`: a vanilla number provider (a bare number, or `{"type": "minecraft:uniform", "min": 1, "max": 3}`, `minecraft:binomial`, `minecraft:score`, `minecraft:storage`, `minecraft:enchantment_level`, or a mod's) | `provider.getFloat(lootContext)`, as a double |

- It is the same context-building, so it costs one more type, not a second mechanism (choice: build it). Its use: **scoreboard scores** (`{"type": "minecraft:score", "target": "this", "score": "kills"}`, `target` reading `this_entity`, a fixed name or `{"type": "minecraft:context", "target": "killer"}`), command storage, and vanilla's binomial.
- Read with `NumberProviders.CODEC` over the reader's ops; a bad provider is a read error with its path.
- The provider is always asked, and its answer is vanilla's: a provider whose parameter is missing answers what vanilla makes it answer (`minecraft:score` with no entity to read gives 0) (revision 1). A client level answers 0, a throw 0 with one error per rule. The guard against infinity applies as to every quantity.
- Vanilla answers a `float`, so a score above 16,777,216 loses its last digits. Said in the docs.

## 3. A loot table uses a rule

### The loot condition `heddle:rule`

```json
{ "condition": "heddle:rule", "rule": { "type": "qualia:quale_is", "subject": "tool", "quale": "mypack:sharpness", "at_least": 3 } }
```

- `rule`: a Heddle condition, read as section 1.6 says. The loot condition answers the rule's yes or no (the reason is dropped: a loot table has nowhere to show it).
- `getReferencedContextParams()` is empty: Heddle cannot know what a rule reads, so vanilla's validator never warns about it; a rule focused on a subject the loot context lacks answers as a missing subject (no).
- Encoding gives back the rule's JSON as written (`source()`).

### The loot function `heddle:outcome`

```json
{ "function": "heddle:outcome", "outcome": { "type": "qualia:set_quale", "quale": "mypack:purity", "value": 70 }, "conditions": [ ... ] }
```

- `outcome`: a Heddle outcome (a bare list is a sequence, as anywhere); `conditions`: vanilla's usual list on any function (`LootItemConditionalFunction`).
- It hands the outcome **the one stack as its one positional output** (`Outputs.ofItems(List.of(stack))`, holding the stack itself, not a copy) and returns whatever stands in that position afterwards. So an outcome that writes "every output", as `qualia:set_quale` does, writes the drop. An outcome that empties the output makes the drop vanish, as vanilla's `set_count` to 0 does.
- The context's own `item()` is the stack being made, copied when the function starts (choice: in the condition it is the tool, section 3.1), so a condition inside an `if` reads the drop as it came in.

### 3.1 What the rule's context holds

| From the loot context | In the Heddle context |
|---|---|
| its level | `level()` |
| `origin` | `position()` (`BlockPos.containing(origin)`) |
| its random source | `random()`, shared: a seeded loot table stays repeatable |
| `this_entity` | the subject `this_entity`, and the context's own `entity()`, both present until the entity is removed, even dead (revision 2: a mob's loot is rolled at no health); every entity below likewise |
| `attacking_entity`, `direct_attacking_entity` | subjects of those names |
| `last_damage_player` | the subject `last_damage_player`, and the `actor` (else `this_entity` when it is a player) (choice) |
| `tool` | the item subject `tool`; in the loot condition also the context's own `item()` |
| `block_state` | the block subject `block_state` (fixed: that state at `origin`, section 4), and the context's own `block()` |
| `damage_source`, `explosion_radius`, `enchantment_level`, `enchantment_active`, `block_entity` | nothing (choice: no new context fields; a vanilla condition beside `heddle:rule` in the same table reads them) |

- **The subject names are vanilla's own parameter names**, as written in loot tables and accepted by the subject-name rule. They become a public promise, written in `rules.md`.
- A `predicate` rule inside a `heddle:rule` gets these back on the way into vanilla (section 1.5 reads the same names), so `{ "type": "predicate", "predicate": { "condition": "minecraft:killed_by_player" } }` works there; the five lost parameters stay lost (vanilla conditions on them belong beside `heddle:rule`, not inside it).
- `origin` loses its fraction going in (a block position) and comes back as the block's centre: a `distance` check from the origin is off by less than a block (choice; stated in the docs).

### 3.2 Where they work

Wherever vanilla, or NeoForge, reads a loot condition or a loot function, since they are registered types like any other:

- **Loot tables** (`data/<ns>/loot_table/`): a pool's, an entry's or a function's `conditions`; a pool's or an entry's `functions`. Blocks, entities, chests, fishing, archaeology, gifts, bartering, vaults, shearing.
- **Predicate files** (`data/<ns>/predicate/`) and `/execute if|unless predicate` (by ID or inline).
- **Item modifier files** (`data/<ns>/item_modifier/`) and `/item modify`: the function grades a stack in an inventory slot.
- **Advancements**: a criterion's `player` and `entity` conditions are loot conditions.
- **Enchantments**: an effect's `requirements` are loot conditions.
- **NeoForge global loot modifiers**: their `conditions`.
- `/loot` (every source).

### The examples the brief asks for

A mob's loot table that drops an iron ingot graded by a rule: purity set from the looter's luck-free roll, higher when killed by a player at night.

```json
{
  "type": "minecraft:entity",
  "pools": [ {
    "rolls": 1,
    "entries": [ {
      "type": "minecraft:item", "name": "minecraft:iron_ingot",
      "functions": [ {
        "function": "heddle:outcome",
        "outcome": {
          "type": "if",
          "condition": { "type": "all", "conditions": [
            { "type": "predicate", "predicate": { "condition": "minecraft:killed_by_player" } },
            { "type": "predicate", "predicate": "mypack:night" } ] },
          "then": { "type": "qualia:set_quale", "quale": "mypack:purity", "value": 90 },
          "else": { "type": "qualia:set_quale", "quale": "mypack:purity", "value": 40 }
        }
      } ]
    } ]
  } ]
}
```

With `random`, a value in a range (a whole purity from 30 to 80): this needs Qualia's "set a quale from a number", which is segment 7's (Qualia 0.3.0 sets fixed values or from a score from 0 to 1). With 0.3.0's `set_quale_from_score`, the same range today:

```json
{ "function": "heddle:outcome",
  "outcome": { "type": "qualia:set_quale_from_score", "quale": "mypack:purity",
    "score": { "type": "random", "min": 0.3, "max": 0.8 } } }
```

~~and with segment 7's form (its name is segment 7's to fix): `{ "type": "qualia:set_quale", "quale": "mypack:purity", "value": { "type": "random", "min": 30, "max": 80, "whole": true } }`.~~ **Superseded** (revision 4, from the plan's session, 2026-12-03): segment 7's sketch proposes a number write as an outcome type of its own, not `set_quale` taking a quantity in `value` (which refuses a value the shape cannot hold exactly); its name is not final. The docs show `set_quale_from_score` and point at Qualia's rules page for the direct write.

A loot condition: the ingot drops only when the killer's sword is sharp enough.

```json
{ "condition": "heddle:rule", "rule": { "type": "qualia:quale_is", "subject": "tool", "quale": "mypack:sharpness", "at_least": 3 } }
```

### Late binding

The rule inside a loot table is read through `RuleReader` like any other, so it binds late: a `qualia:` type with Qualia absent, or a script type before the scripts have loaded (they load after loot tables at server start), reads as a stand-in with one warning, answers as a stand-in (the loot condition says no, the function does nothing), and starts answering by itself once the type is registered. Nothing about loot tables is special here.

## 4. A block as a subject

### Every public addition

```java
// Subject
public enum Kind { ITEM, FLUID, ENTITY, BLOCK }              // BLOCK added (the enum's javadoc already says kinds may be added)

public static Subject block(Level level, BlockPos pos);      // live: the state is read from the level at each read
public static Subject block(Level level, BlockPos pos, BlockState state); // fixed: this state, at this position (a block
                                                             //   already broken, as a loot table hands it over)
public Optional<BlockPos> blockPosition();                   // present for BLOCK
public Optional<BlockState> blockState();                    // present for BLOCK: the fixed state, or the live one while
                                                             //   its chunk is loaded; empty otherwise
public Optional<Level> level();                              // present for BLOCK: the level its position is in
public static Subject entityUntilRemoved(Entity entity);     // revision 2: present until removed, even dead (a mob whose loot
                                                             //   is being rolled); RuleContext.Builder.entityUntilRemoved too
public boolean untilRemoved();                               // revision 2: whether an entity subject was made that way
// present(): false for a live block whose chunk is not loaded (Level.isLoaded(pos), which asks
//   ChunkSource.hasChunk and never loads one: bytecode read), and for a position outside the build height

// RuleContext
public Optional<BlockState> block();                         // the block the question is about: the context's own (Builder.block),
                                                             //   or the focused block subject's; for a live block, read at each call
// RuleContext.Builder
public Builder block(@Nullable BlockState state);            // the context's own block: this state, at position() (fixed)
public Builder blockSubject(String name, BlockPos pos);      // = subject(name, Subject.block(level, pos)), the builder's level
public Builder blockSubject(String name, BlockPos pos, BlockState state); // fixed
```

- **Never loads a chunk.** A live block subject whose chunk is not loaded is not present, so a rule focused on it answers as a missing subject (no with `heddle.rule.no_subject`, 0, nothing) with no log, as an entity that is gone does (choice: the same answer, not a reason of its own).
- **A focus on a block moves the context's position and level to the block's** (choice; the opposite of an entity subject, choice 3 of 0.4.0). A block is a position, and every type that reads `position()` (the `rules.md` example `mymod:roofed`, a vanilla `location_check` through `predicate`) then reads the block's place, which is what "this rule, about the block below" means. An entity has a position of its own that a type can read (`entity().position()`), and an entity subject leaves the asker's position alone, as in 0.4.0. The focused context's `item()`, `fluid()` and `entity()` are empty, and its `block()` is the subject's.
- **Vanilla's `block_state`:** going into vanilla, `block()` (else a subject named `block_state`) becomes `block_state` and the position becomes `origin`; coming from a loot table, `block_state` with `origin` becomes the fixed block subject `block_state` and the context's own `block()`.
- **No storage:** a block subject is read, never written. A focused outcome on a block gets the empty view an input or an entity gets. Blocks as carriers of values are a later phase.
- **No block entity** (choice): `block_entity` does not cross the bridge and the subject does not expose one. A rule reading a block entity's data is a type of its own when a carrier needs it.
- `toBuilder()` carries the own block. `Subject.toString()` gives `block minecraft:stone at 1, 64, 2` (or `(not loaded)`).
- The script binding needs nothing new (the builder's methods are reachable from a script: `Heddle.context(level).blockSubject('below', pos).build()`).
- `/heddle eval` gains `subject <name> block <x> <y> <z>` (vanilla's block position parser, live) (choice: one more option so the command can test what a script can).

### The example the brief asks for: a rule about the block under an entity

The asker hands the block over: `RuleContext.of(level).entity(mob).blockSubject("below", mob.blockPosition().below()).build()`, and the rule asks:

```json
{ "type": "predicate", "subject": "below",
  "predicate": { "condition": "minecraft:block_state_property", "block": "minecraft:farmland", "properties": { "moisture": "7" } } }
```

or, with no subject at all, vanilla says it from the entity's own position:

```json
{ "type": "predicate", "predicate": { "condition": "minecraft:location_check", "offsetY": -1,
    "predicate": { "block": { "blocks": "#minecraft:dirt" } } } }
```

The second works today for any rule that has an entity or a position; the first is for an asker that knows which block it means (a machine's neighbour, a crop under a bee).

## 5. Worked example: night, raining, in a forest biome

```json
{ "type": "predicate", "predicate": { "condition": "minecraft:all_of", "terms": [
  { "condition": "minecraft:time_check", "value": { "min": 13000, "max": 23000 }, "period": 24000 },
  { "condition": "minecraft:weather_check", "raining": true },
  { "condition": "minecraft:location_check", "predicate": { "biomes": "#minecraft:is_forest" } }
] } }
```

Or the same as three Heddle conditions, each a `predicate`, inside `all`, which reports which one said no (`all` gives the first no's reason). With the context's position or entity as the place; with neither, the `location_check` term answers "This needs origin, which is not here".

## 6. Heddle's own conditions, or not (the recommendation)

**The bridge alone, for conditions.** Every condition the brief names is said by a vanilla predicate a pack maker already knows:

| Ask | Vanilla predicate |
|---|---|
| time of day | `time_check` (`value` range, `period` 24000) |
| moon phase | `time_check` with `period` 192000 (eight days: awkward but exact) |
| weather | `weather_check` |
| biome, biome tag, dimension, structure | `location_check` (`biomes`, `dimension`, `structures`) |
| light, can see the sky, height | `location_check` (`light`, `can_see_sky`, `position.y`) |
| a block at or near a place | `location_check` (`block`, with offsets), `block_state_property` |
| an entity's type, tags, flags (baby, on fire, sneaking), effects, equipment, vehicle, NBT | `entity_properties` |
| scoreboard scores | `entity_scores`, and `value_check` over `loot_number` |
| an item's ID, tag, count, components, enchantments | `match_tool` (through `item()` as the tool) |
| random | `random_chance` (drawing from the context's source) |

Building Heddle types for these would say twice what vanilla already says, which the author ruled out.

**What the bridge says badly or cannot say** (as first proposed; the author then chose to build 1 and 2: section 6b, revision 4):

1. **Numbers about the world**: light level, time of day, an entity's health, the moon phase, as quantities to feed a `curve` or `compare` ("the chance rises with the light"). A predicate is only yes or no, and vanilla's number providers read only constants, scores, storage and enchantment levels. Four small quantity types (`light`, `time_of_day`, `health`, `moon_phase`) would close it; the predicates above would not be replaced, since they answer a different question.
2. **Anything about a fluid**: vanilla has no fluid parameter, so no predicate reads a fluid stack. One condition, `fluid_is` (`fluid`: an ID or `#tag`, optional `amount` range), would replace nothing (there is no predicate JSON to replace) and is what a machine with a fluid input wants first.
3. **Moon phase as a condition** reads badly through `time_check` (`"period": 192000, "value": {"min": 0, "max": 23999}` is "full moon"); folded into 1 rather than a condition of its own.

So: the bridge, and no Heddle conditions on the world, an entity or an item in this segment (choice; the brief says build none before the reply). The author's answer (revision 4): add both gaps, the four world quantities and `fluid_is` (section 6b).

## 6b. The two gaps, built (the author's call, 2026-12-03: "Yes, add both")

Relayed by the plan's session: the world quantities and `fluid_is`, a separate last commit after the core, forms settled here before the code, no further check. All five are Heddle's own (`heddle:`), registered with the other built-ins; none reads anything a vanilla predicate could hand over better. The guard against infinity covers the quantities as every quantity.

| Kind | Type | Reads | Settings | Answer | Missing |
|---|---|---|---|---|---|
| quantity | `light` | `position()` in `level()` (a block focus moves both) | optional `kind`: `combined` (default), `sky`, `block` | `combined`: the light a player sees there, `level.getMaxLocalRawBrightness(pos)` (sky light darkened by the time of day and the weather, or block light, whichever is higher), 0 to 15; `sky` and `block`: that layer alone, `level.getBrightness(LightLayer.SKY / BLOCK, pos)`, 0 to 15 (sky light undarkened) | no position, its chunk not loaded (never loaded for it), or outside the build height (as built, after the review of `dfbcaa10`: vanilla would give sky light 15 above the world; `light` counts only places in it): 0 |
| quantity | `time_of_day` | `level()` | none | the ticks into the current day, `level.getDayTime() % 24000`, 0 to 23999 (0 sunrise, 6000 noon, 13000 nightfall, 18000 midnight), the scale vanilla's `time_check` uses | never missing (the level is always there) |
| quantity | `moon_phase` | `level()` | none | `level.getMoonPhase()`, 0 to 7, 0 the full moon and 4 the new moon | never missing |
| quantity | `health` | `entity()` (a living one) | optional `of`: `share` (default), `points` | `share`: health over maximum health, 0 to 1, which feeds a `curve` or `chance` directly; `points`: the health itself (a heart is 2) | no entity, or one that is not living: 0. A dying entity given until removed has 0 health: 0 |
| condition | `fluid_is` | `fluid()` (a `subject` focus works as on every rule) | `fluid`: an ID (`minecraft:water`) or a tag (`#c:water`), required; optional `amount`: `{ "min": <mB>, "max": <mB> }`, either end optional, both whole numbers from 0, `min` not above `max` | yes when the context's fluid is that fluid (or in that tag) and its amount within the range, both ends included | no fluid, or an empty one: no, `heddle.condition.fluid_is.none` ("No fluid here"). Another fluid: no, `heddle.condition.fluid_is` ("%s is not %s"). Out of range: no, `heddle.condition.fluid_is.amount` ("%s mB is not within %s") |

- **`light`'s default is the combined light** (choice 25): what decides mob spawning and what a player reads on the debug screen, and the one a rule about "dark places" means. The two layers apart are one `kind` setting, since they are one line each.
- **`health` answers a share by default** (choice 26), so `{ "type": "chance", "probability": { "type": "health" } }` reads as written; `points` is one setting.
- **`time_of_day` and `moon_phase` take no setting** (choice 27): a range is `compare` and `curve`'s job; the hour is `quotient` by 1000.
- **`fluid_is`'s fluid** is checked when the rule is read: a malformed ID or tag is a read error; with registries at hand, an ID no fluid has is a read error too (`fluid: no fluid minecraft:wter`); a tag nobody defines answers no, as an empty tag does in vanilla (choice 28). `minecraft:empty` is refused (`fluid: minecraft:empty is no fluid`): "no fluid" is the stand-in's answer.
- **No log** for a missing field, as for a missing subject: an empty tank or a mob with no entity in the context is a normal answer.
- **Tests:** plain Java for the refusals and the missing answers (a context with no position, no entity, no fluid); one test-world row for the four quantities (light at a placed lamp, read at midnight so the combined light differs from sky light: as built, in place of a sealed box, which needs a build and the same wait; the time set by `/time set`, the moon phase from the same, a pig's health as share and points after `/damage`) and one for `fluid_is` (water by ID, by tag, by range, lava refused), in H7.

## 7. Tests

**Most of this segment needs the game**: a loot context needs a `ServerLevel`, a predicate's validator and codecs need the bootstrapped registries, a stack cannot be made in a plain Java test (0.4.0's finding). So nearly every fact is a test world row; the plain Java tests keep what needs no game: reading `predicate` and `loot_number` settings that are refused before vanilla's codec is reached (a list, a missing key, a bad ID string), `Subject.Kind.BLOCK`'s name, `blockSubject` refusing a bad name, a context with no block as in 0.4.0.

**The test world's module H, a new test H7** (`tests/h7_heddle_vanilla.js`), through `/heddle eval` and the `Heddle` binding, read through Brigadier; one fact per row; data under `faetouched:h7_...` in `minecraft/kubejs/data/faetouched/` (a predicate file, two loot tables), any ID no registry can hold in `tools/headless-test.json`'s `ignoreIds`:

1. an inline predicate answers yes (`weather_check` against the weather the test sets) and no (the opposite);
2. a predicate named by ID answers (`faetouched:h7_clear`), and a missing ID answers no with the unknown reason;
3. a predicate that needs what the context lacks (`entity_properties` with no entity) answers no, its reason naming `this_entity`, and the log holds no error; and `inverted` of `killed_by_player` with no player answers **yes** (revision 1: the answer is always vanilla's);
4. a seeded context gives the same answers through `random_chance` twice (20 seeds, both answers occurring, the same twenty answers on the second pass);
5. `subject` focuses a predicate (`entity_properties` `is_baby` on a baby and an adult subject);
6. `loot_number` reads a scoreboard score of the context's entity;
7. a loot table's `heddle:rule` follows the rule (the table rolled through the binding, `LootTable.getRandomItems(params, seed)`, with a rule that says yes and one that says no: one item and none);
8. a loot table's `heddle:outcome` changes the dropped stack (with Qualia's `set_quale` on an item that carries the test's quale, read back through the `Qualia` binding; Qualia 0.3.0's installed jar is in every headless run);
9. a rule reads a live block subject (a block the test places, through `predicate` `block_state_property`), and a focus on it moves the position (`location_check` with no offset answers about the block, not the asker's position);
10. a block subject in an unloaded chunk (far from spawn, `isLoaded` false checked first) answers as missing (`heddle.rule.no_subject`), and the chunk is still unloaded afterwards.

The control: H1 to H6 unchanged and passing; H3 and H4 against Heddle 0.5.0 with the Qualia 0.3.0 jar installed today (the 0.4.0 binary control's procedure, a private `--mods` folder); `node tools/suite.js check`, `mutants` and `server`. Nothing here needs the author's eye.

## 8. Nothing in 0.4.0 changes

Every 0.4.0 type, method and signature stays as it is. Added: one enum constant (`Subject.Kind.BLOCK`), five methods on `Subject` and its two factories, one on `RuleContext` and three on its builder, two built-in rule types (`predicate`, `loot_number`), two vanilla registry entries (`heddle:rule`, `heddle:outcome`), one command option, and translation keys. A context built as in 0.4.0 has no block and no block subject; a rule without the new types is read and evaluated exactly as before; no answer of 0.4.0 changes. **One thing a caller could notice:** code outside Heddle that switches over `Subject.Kind` without a default would meet a new constant (no suite mod does: searched, Qualia reads `Subject` through `item()`, `fluid()`, `entity()` only; segment 7 should keep a default branch, said in my message to the plan's session). Qualia's dependency range `[0.3,)` takes 0.5.0 unchanged.

## Choices

1. Heddle builds its own parameter set, every parameter optional, rather than relying on 1.21.1 not enforcing the allowed list.
2. On a client level `predicate` answers no with a reason, and `loot_number` answers 0.
3. Into vanilla, `this_entity` is the context's `entity()`, else a subject named `this_entity`, else the actor.
4. Into vanilla, `origin` is the position's centre (`Vec3.atCenterOf`), else the entity's own position.
5. `damage_source`, `explosion_radius`, `enchantment_level`, `enchantment_active` and `block_entity` never cross the bridge in either direction; no context fields are added for them.
6. Luck is 0.
7. The condition is named `predicate`, with one setting `predicate`: an object is inline, a string an ID; a list is refused.
8. A predicate by ID is looked up at each test (late), its absence answered as no with a reason and one warning per ID per load.
9. The predicate is always tested, so Heddle's yes or no is vanilla's; when it says no, the parameters it refers to (found by vanilla's validator, once per predicate per load) that the context did not supply are named in the reason (revision 1).
10. A predicate that throws answers no, with one error logged per rule.
11. `loot_number` is built here (the same mechanism); its answer is always the provider's (revision 1).
12. The loot condition is `heddle:rule` (setting `rule`), the function `heddle:outcome` (setting `outcome`, plus vanilla's `conditions`).
13. The rule in a loot table is read at once when the ops carry registries, else at first use; a late read that fails answers as a stand-in and logs once per load.
14. The function's outcome gets the stack as its one positional output; the context's own `item()` is that stack (copied at the start); in the loot condition, `item()` is the tool.
15. From a loot table, `last_damage_player` is also the actor (else `this_entity` when it is a player).
16. The subject names from a loot table are vanilla's parameter names, a public promise.
17. `origin` becomes a block position going in and the block's centre coming back.
18. `Subject.block` comes live (read at each read) and fixed (a given state); a live block in an unloaded chunk, or outside the build height, is not present and answers as a missing subject, with no reason of its own and no log.
19. A focus on a block subject moves the context's position and level to the block's.
20. The context gains its own `block()` (and `Builder.block(state)`), beside `item()`, `fluid()` and `entity()`.
21. No block entity on the subject or across the bridge.
22. `/heddle eval` gains `subject <name> block <x> <y> <z>`.
23. No Heddle conditions on the world, an entity or an item beside the bridge; the gaps (world quantities, a fluid condition) went to the author, who chose to build both (revision 4, section 6b).
24. An entity subject (and a context's own entity) can be made present until removed, even dead (`Subject.entityUntilRemoved`, `Builder.entityUntilRemoved`), and the loot bridge hands every entity over that way (revision 2).
25. `light` answers the combined light by default; `kind` gives `sky` or `block` alone (section 6b).
26. `health` answers a share of the maximum by default; `of: points` gives the health itself.
27. `time_of_day` (ticks into the day) and `moon_phase` (0 to 7) take no settings.
28. `fluid_is` checks its fluid ID when read (with registries), refuses `minecraft:empty`, and answers no for an undefined tag; its amount range includes both ends.
