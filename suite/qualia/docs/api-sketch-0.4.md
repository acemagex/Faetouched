# Qualia 0.4.0: entities as carriers, on paper

Backlog B-101 (phase 1, segment 7). The sketch the brief asks for before any implementation: entities as a fourth kind of carrier, players and what death does to a value, the rule types, the script object and the commands on entities, setting a quale from any number, a carry entry computed from a formula over named inputs, "take one input's value", breeding and spawning rules as data with worked examples, Jade's lines on an entity, the recommendation on a script event, and every choice made where the brief left one open. Nothing here is built yet. Once agreed, the pages in this folder are written from it, and this page becomes the record of segment 7's choices, as `api-sketch.md` and `api-sketch-0.3.md` are of segments 3 and 4.

Sources: the brief (`.claude/handoffs/2026-12-02-phase1-qualia-entities-brief.md`); [Qualia's contract](../../../knowledge/apis/suite-qualia.md) ("Entities as carriers", "Carry rules", "As built in 0.2.0" and "0.3.0"; **[author]** is settled, **[proposal]** may change with a reason); this folder's pages and design records; Heddle 0.4.0 as built (`suite/heddle/docs/rules.md`, `api-sketch-0.4.md`, `scripts.md`) and segment 6a's report, "What segment 7 needs to know"; the Jade and attachments note (`reference/research/2026-12-01-phase1-jade-and-attachments.md`, Jade 15.10.6); NeoForge 21.1.265's classes, read with Prism's `javap` on `neoforge-21.1.265-universal.jar` and `-client.jar` (the patched classes) on 2026-12-02 (local date). This sketch read: `AttachmentType$Builder`, `AttachmentInternals` (disassembled), `IAttachmentCopyHandler`, `BabyEntitySpawnEvent`, `FinalizeSpawnEvent`, `LivingConversionEvent$Post`, `PlayerEvent$Clone`, `EventHooks`, and `MobSpawnType` in the client's srg jar. The two reviews (revisions 2 and 3, below) also read: `finalize_spawn_targets.json` in the `neoforge-coremods` jar nested in the universal jar; `PlayerList.respawn`, `AttachmentSync`, `Entity.restoreFrom` and `AttachmentHolder.deserializeAttachments`; the conversion paths (`Zombie`, `ZombieVillager`, `Villager`, `Tadpole`, `AbstractPiglin`, `Mob.convertTo`); and the spawn calls in `CatSpawner`, `PhantomSpawner`, `Spider`, `Zombie`, `Villager`, `WanderingTraderSpawner` and `SpawnEggItem`. Where the sketch states one of their reads it says so.

**Installed versions** (`reference/modlist.csv`): NeoForge 21.1.265, Jade 15.10.6+neoforge, KubeJS 2101.7.2-build.381; Heddle 0.4.0 (main).

**Marks.** A line ending **(choice)** is a decision this sketch makes that the brief or the contract left open; each is listed again under "Choices". **(check)** marks a fact about the game that the build confirms first (`javap`, or a first headless run) before relying on it. **(author)** marks a point for the plan's session to take to the author. **[bc]** was read in NeoForge's bytecode for this sketch.

## The shape in one paragraph

A quale's `carriers` may list `entity`. Its values then sit on any entity (a mob, an animal, a player, an item entity) in one NeoForge **data attachment**, `qualia:values`, holding exactly what an item stack's `qualia:values` component holds: saved in the entity's own data, sent to every client that sees it, never storing a default, removed when empty, written only by Qualia. A quale on entities may say what a **player's death** does to its value: `keep`, `clear` (the default), or keep and then run a Heddle outcome at respawn. A mob's **conversion** keeps every value, and spawn rules for `conversion` run after that copy. Qualia's four rule types read and write an entity the way they read and write a stack: through the context, so `"subject": "parent_a"` works on them with no new key; a fifth, `qualia:set_quale_from_number`, lands any Heddle quantity on the shape. A carry rule's entry may compute its value from a **formula** (`number`: a Heddle quantity) over **named inputs**, named by the rule's own `inputs` selectors or by the caller; and a new aggregate, **`pick`**, takes one input's value instead of blending. Two new kinds of file, **breeding** and **spawn** rules, run the same entries and any Heddle outcome when a child is born (the parents and the child as named subjects) and when a mob first spawns (the mob and the nearest player). Jade shows an entity's qualia with the same formatter as a stack's. A script event when a value changes is recommended for entities only, and is not built before the reply.

## 1. Entities as a fourth carrier

### The kind

`Carrier` gains a fourth constant, `ENTITY`, written `entity` in data. A quale file may list it with any of the others (`["item", "entity"]`). An entity-only quale needs no `combine`: nothing merges two entities' values; breeding and carry entries over several entities name an `aggregate` (as an item-only quale's entries must today).

### The stored form, and what saves, copies and syncs it

- **One attachment type,** `qualia:values`, of type `QualiaValues` (the record the stack component uses), registered in Qualia's `DeferredRegister` for `NeoForgeRegistries.ATTACHMENT_TYPES`.
  - **Saved** with `serialize(QualiaValues.CODEC, v -> !v.isEmpty())` [bc: the `Codec, Predicate` overload exists], so the entity's own data carries it under NeoForge's `neoforge:attachments` key, with the format number: `{format: 1, values: {"mypack:coat": 4}}`. The same codec as the stack's, so the format and its rules (a newer format loads without its qualia; an undeclared quale's entry stays untouched) are the same.
  - **Synced** with `sync(QualiaValues.STREAM_CODEC)` [bc: the `StreamCodec` overload exists], the stack component's network form. NeoForge sends the whole value to the players tracking the entity on each `setData` and `removeData`, and when a player starts tracking it [bc, from the research note]. A player receives its own attachment too [bc, the review: `AttachmentSync.syncEntityUpdate` adds a `ServerPlayer` to its own recipients, and `PlayerList.respawn` calls `syncInitialPlayerAttachments`], which segment 8's look may need.
  - **No default.** The value is immutable: every write builds a new landed `QualiaValues` and calls `setData`, or `removeData` when nothing is left, so an entity at every default carries nothing, in memory, on disk and on the wire. `getData` is never called (it would create an empty value); reads use `getExistingData` [bc, the review: it exists on `IAttachmentHolder` in 21.1.265].
  - **A newer format, or a broken value, loads without its qualia:** `AttachmentHolder.deserializeAttachments` catches a codec failure, logs it and skips that attachment [bc, the review], so the stack's rule holds on entities.
  - **Only Qualia writes it.** `EntityValues`, beside `StackValues`, is the one writer, so landing (no default stored, the shape's bounds, a labels group's strongest) holds on entities as on stacks.
- **No `copyOnDeath`.** Qualia copies what death and conversion keep itself, per quale (below). NeoForge's `copyOnDeath` flag is per attachment type, and one type holds every quale; its `copyHandler` (`IAttachmentCopyHandler.copy(value, holder, registries)`) could hand back a filtered value, but it is not told whether the copy is a death, the End's return or a conversion, which is exactly what the per-quale setting turns on. Qualia's own listeners on `PlayerEvent.Clone` (`isWasDeath`) and `LivingConversionEvent.Post` know.

What happens to the values when the entity is replaced or moved, read in `AttachmentInternals` [bc]:

| Case | What NeoForge does with `qualia:values` | What Qualia adds | Result |
|---|---|---|---|
| A player respawns after death (`PlayerEvent.Clone`, `isWasDeath` true) | copies only `copyOnDeath` types: not ours | its own `Clone` listener copies each value by its quale's death setting (section 2) | per quale |
| A player returns from the End (`Clone`, `isWasDeath` false) | copies every serialisable type | nothing | every value kept |
| A mob converts and the game posts `LivingConversionEvent.Post` (a zombie drowning, a villager struck by lightning, a piglin zombified: each path posts it, (check) per path; `Mob.convertTo` alone posts nothing, its callers do) | `copyAttachmentsFrom(old, true)`: treated as a death, so only `copyOnDeath` types: not ours | its own `LivingConversionEvent.Post` listener copies **every** value whose quale lists `entity` onto the outcome, then runs the spawn rules for `conversion` (section 7) | every value kept, then the rules (choice) |
| A mob changes dimension (a portal) | none of its own; vanilla makes a new entity and `Entity.restoreFrom` copies the old one through `saveWithoutId` and `load` [bc, the review], so the attachment comes along | nothing | every value kept (an H8 row moves an entity to the nether) |
| Another mod picks an entity up and puts it down (Carry On, a mob in a jar) | saved and loaded with the entity's data, if that mod saves the whole entity | nothing | kept when the mod saves the entity's full data; lost when it keeps only its own fields. Vanilla's fish, axolotl and tadpole buckets keep only bucket fields, so a bucketed fish comes out plain (check) |
| The entity dies or is discarded | nothing to copy | nothing | gone with it |

A conversion keeps every value because the creature continues: a drowned that was a tough zombie stays tough. A pack that wants conversion to reset or change a quale writes a spawn rule for `conversion` (section 7). **Qualia runs those rules from its own `LivingConversionEvent.Post` listener, after the copy,** not from `FinalizeSpawnEvent`: the review found in the bytecode that where the game posts both, `FinalizeSpawnEvent` (`CONVERSION`) fires **before** the conversion event (`Zombie.killedEntity`, villager to zombie villager; `ZombieVillager.finishConversion`; `Villager.thunderHit`, villager to witch; only `Tadpole.ageUp` posts the conversion first), so a spawn rule run there would be overwritten by the copy; and the zombie's drowning (`Zombie.convertToZombieType`) and the piglin's zombifying (`AbstractPiglin.finishConversion`) post no `FinalizeSpawnEvent` at all. So Qualia ignores `FinalizeSpawnEvent` with `CONVERSION` and treats every conversion the one way, after the copy, whether or not the game also finalized the spawn (choice). In those rules the subject `entity` is the new mob, already carrying the old one's values; the old mob is not a subject, since `Mob.convertTo` has usually discarded it by then, and Heddle treats a discarded entity as gone.

### Reading through the context

`QualiaApi.value(ctx, Carrier.ENTITY, quale)` reads `ctx.entity()`, as `Carrier.ITEM` reads `ctx.item()`, so a read keeps going through the context (the gameplan's shape 2). Heddle's `ctx.entity()` is empty once the entity is not alive, and an empty carrier reads the default.

**One consequence for loot, for the plan's session (author?):** a loot table runs while a mob dies, when its health is 0, so `isAlive()` is already false and `ctx.entity()` is empty: through Heddle, a killed mob's qualia read as the defaults. A loot rule "a tough zombie drops more" needs the entity while it dies. That is Heddle's rule (segment 6a's `Subject` "gone"), not Qualia's, and segment 6b's bridge is where it bites. Qualia's own reads do not need the entity to be alive; only Heddle's context hides it. **Answered on 6b's branch** (`task/B-100`, `10bb9a3f`, not yet on main): Heddle 0.5.0 adds an entity "present until removed" (`Subject.entityUntilRemoved`, `RuleContext.Builder.entityUntilRemoved`), and its loot bridge hands every entity over that way, so `ctx.entity()` gives the dying mob and Qualia reads its values as any entity's. Qualia changes nothing for it; this segment builds against Heddle 0.4.0, where the dying mob still reads as the defaults, and H8 does not test loot.

## 2. Players, and death

A player is an entity and carries every quale that lists `entity`. What death and respawn do is set per quale, in its file **[author]**:

```json
{ "format": 1, "shape": "percentage", "carriers": ["entity"], "colour": "#9FD0FF", "on_death": "keep" }
```

| `on_death` | At respawn |
|---|---|
| `"clear"` (the default) | the value is gone: the new player is at the default |
| `"keep"` | the value is copied onto the new player |
| `{ "keep": true, "then": <outcome> }` | the value is copied, then the Heddle outcome runs once on the new player (`subject` `player`), after it is in the world |
| `{ "keep": false, "then": <outcome> }` | not copied; the outcome runs on the new player (set a starting value from a formula, say) |

"Changed by a rule" is the same small mechanism, not a larger one: the copy happens in `PlayerEvent.Clone`, and the outcome is an ordinary Heddle outcome read from the quale's file, run from `PlayerEvent.PlayerRespawnEvent` with a context naming the new player as the subject `player` and as `ctx.entity()`, and its `actor`. **Only after a death:** `PlayerList.respawn` fires `PlayerRespawnEvent` on every respawn, the End's exit included (the review: `firePlayerRespawnEvent(newPlayer, keepAllPlayerData)` with no condition), so the `Clone` listener marks the new player when `isWasDeath` is true, and the respawn listener runs the outcomes only for a marked player whose event says `isEndConquered()` false, then drops the mark (an in-memory set of players, not saved: a server stopping between the two events, in the same tick, skips the outcome). "Lose half on death" is then:

```json
"on_death": { "keep": true, "then": { "type": "qualia:set_quale_from_number", "quale": "mypack:attunement", "carrier": "entity",
  "number": { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:attunement", "carrier": "entity" }, 0.5 ] } } }
```

- **Why `clear` is the default:** it is what NeoForge does with an attachment unless told otherwise, and what the game does with what death touches (effects, experience, the inventory); a quale a pack maker means to keep through death is a deliberate thing, said in its file. **(author)**: the other course is to require `on_death` on every quale that lists `entity`, so no one is surprised by a lost value; it costs one line in every entity quale's file, mobs' included, where death is final and the setting means nothing. Recommended: the default, with the docs saying it in bold.
- **On a quale that does not list `entity`,** `on_death` is refused when the file loads (an unknown key for that quale), as `bands` is on labels: a value that cannot be on a player cannot be kept through death.
- **Only players respawn.** On any other entity death is the end; `on_death` means nothing to it. A mob's conversion keeps every value (section 1), whatever `on_death` says. Leaving the End keeps every value and runs no `then`.
- **The rule is read when the file loads,** with Heddle's reader for the server's registries, so a bad outcome refuses the quale file with its path. On a client the quale's synced source is read with `on_death` kept as text, never as a rule: a client runs no outcome (choice).
- **Order:** several qualia's `then` outcomes run in quale ID order, each after every copy is done, so one may read another's kept value.

## 3. The rule types, the script object and the commands on entities

Nothing in a 0.3.0 signature changes. Each rule type learns one new carrier.

**`carrier`** may now be `"entity"`. Left out:

- **A quantity and a condition** read the one kind the quale lists among item, fluid and entity, if it lists one. Otherwise, among the kinds **the quale lists**: the context's item if it has one, else its fluid if it has one, else its entity if it has one; and when none of these applies, 0.3.0's own step unchanged: the context's item if it has one, else the fluid. That last step is what a quale listing none of item, fluid and entity (a gas-only quale, which 0.3.0 accepts) and a quale with no listed kind present both reach, exactly as in 0.3.0 (the second review caught a first rewording that sent a gas-only quale to the item and turned a test on the default into a no). Under `"subject"` focused on an entity, the item and the fluid are empty, so a quale on entities reads the entity, which is what 6a's report expected. **The entity is never chosen for a quale that does not list `entity`,** so every quale written for 0.3.0 (none lists it: 0.3.0 refused the word) answers exactly as before on every context, including the entity-only contexts Heddle 0.4.0 can already build (`/heddle eval ... subject x entity ...`, a focus on an entity subject): there an item-and-fluid quale still reads the fluid, finds none, and `quale_is` still says no (`qualia.rule.no_carrier`). (The review caught the first wording, which picked the entity for any quale and turned that no into a test on the default.)
- **An outcome** writes the outputs of every stack kind the quale lists (as in 0.3.0), and also `ctx.entity()` when the context has one and the quale lists `entity`. Focused on an entity, Heddle hands the outcome empty positional outputs, so it writes the entity alone. `outputs` positions name stack outputs only; `"carrier": "entity"` with `outputs` is refused when read. Writing an entity happens only on the logical server, as every outcome does.

So the four types answer on an entity subject with no new key:

```json
{ "type": "qualia:quale", "quale": "mypack:vigour", "subject": "parent_a" }
{ "type": "qualia:quale_is", "quale": "mypack:coat", "has": "silver", "subject": "parent_a" }
{ "type": "qualia:set_quale", "quale": "mypack:coat", "value": "moonlit", "mode": "add", "subject": "offspring" }
{ "type": "qualia:set_quale_from_score", "quale": "mypack:vigour", "subject": "offspring", "score": { "type": "random" } }
```

An unfocused outcome writing a context's entity is new behaviour, but no 0.3.0 rule can reach it: Heddle 0.4.0 callers can already put an entity in a context, but the write needs a quale that lists `entity`, and no quale written for 0.3.0 does. A context that holds both an entity and output stacks (a loot table's: the killed mob and its drops) writes both when the quale lists both kinds: a rule meant for the drops alone names `"carrier": "item"` (the docs say so).

**`QualiaApi`** gains entity forms of every write, beside the stack forms, by overload: `set(Entity, ResourceLocation, int)`, `setWritten(Entity, ...)`, `write(Entity, ...)`, `setFromScore(Entity, ...)`, `clear(Entity, ...)`, and the new `setFromNumber` (section 4) for all three kinds. Reads already take a context and a carrier: `value(ctx, Carrier.ENTITY, q)`, `values`, `unread` and `lines` work with `Carrier.ENTITY` and `RuleContext.of(level).entity(e)`. Writes on an entity run on the server thread; on a client they are refused (the attachment is the server's, and sync would overwrite them).

**The `Qualia` script object:** every call that takes a carrier takes an entity too (KubeJS hands the Java `Entity`): `Qualia.read(entity, 'mypack:vigour')`, `Qualia.set(entity, ...)`, `Qualia.test`, `Qualia.qualia`, `Qualia.lines`, `Qualia.clear`, and so on. Reads use the entity's own level, not the overworld. New calls: `Qualia.setFromNumber(carrier, quale, n)`, `Qualia.breed(parentA, parentB, child[, options])` and `Qualia.spawned(entity[, options])` (section 7), where `options` is an object with any of `player`, `seed` (a whole number: the rules draw from a fresh seeded source, so a run repeats) and, for `spawned`, `type` (the spawn type the rules are matched against, `command` by default).

**`/qualia` commands:** a carrier may also be `entity <target>`, vanilla's single-entity argument (`@e[type=cow,limit=1,sort=nearest]`, a UUID, a player's name): `/qualia get entity @s mypack:attunement`, `set`, `test`, `lines`, and `rule quantity|condition|outcome entity <target> ...` (the outcome form reads the quale off the entity afterwards). New: `/qualia breed <parent a> <parent b> <child> [seed <n>]` and `/qualia spawned <entity> [type <spawn type>] [seed <n>]` (type `command` by default), which run the rules by hand and return how many entries and outcomes ran, for the test world; and `/qualia set ... from_number <n>` (section 4). Heddle's `/heddle eval ... subject <name> entity <target>` already runs Qualia's types on entities once Qualia reads them.

## 4. Setting a quale from a number

A new outcome, `qualia:set_quale_from_number`:

```json
{ "type": "qualia:set_quale_from_number", "quale": "mypack:toughness", "number": { "type": "curve", "input": { "type": "mypack:progress", "subject": "player" }, "points": [[0, 1], [50, 4], [100, 8]] } }
```

`number` (required) is any Heddle quantity; its answer goes through the shape's way back from a number (`Shape.fromNumber`), rounded down and landed in the shape's bounds (so 12.7 on a number from 0 to 10 with one decimal stores 10.0, and 3.79 stores 3.7). Heddle's guard means it never sees infinity or NaN. Refused on a shape with no way back from a number (labels), when read if the quale is declared, else at the first answer, as `set_quale_from_score` is. It takes `carrier` and `outputs` exactly as the other outcomes.

**Why a new type, not `set_quale` accepting a quantity:** `set_quale`'s `value` is exact (a value the shape cannot hold is refused when read, `2.55` on one decimal included), while a number lands (rounds, clamps). Two contracts, two types: each keeps its own refusals simple, and `set_quale`'s `value` stays free for a mod's shape whose written values are objects, which a quantity object would be ambiguous with. It mirrors `set_quale_from_score`, which stays as it is. (choice)

Script: `Qualia.setFromNumber(carrier, quale, n)`; Java: `QualiaApi.setFromNumber(stack or entity, quale, double)`; command: `/qualia set <carrier> <quale> from_number <n>`.

## 5. A computed carry entry, and named inputs

The author's machine: two gases, a fluid and an item in, several qualia on the outputs, each from a formula over different qualia of different inputs. An entry may give a `number` (a Heddle quantity) instead of `from` or `value`; the rule names its inputs, and the formula reads them as Heddle subjects.

```json
{
  "format": 1,
  "target": "mypack:alembic_run",
  "inputs": {
    "gas_a": { "fluid": "mypack:fae_vapour" },
    "gas_b": { "fluid": "mypack:rime_vapour" },
    "brine": { "fluid": "#mypack:brine" },
    "ore":   "#mypack:raw_silver"
  },
  "carry": [
    { "quale": "mypack:purity", "to": ["mypack:silver_salt"],
      "number": { "type": "sum", "terms": [
        { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:purity", "subject": "ore" }, 0.6 ] },
        { "type": "product", "factors": [ { "type": "qualia:quale", "quale": "mypack:purity", "subject": "brine" }, 0.4 ] } ] } },
    { "quale": "mypack:charge", "to": ["mypack:silver_salt", { "fluid": "mypack:spent_brine" }],
      "number": { "type": "max", "values": [
        { "type": "qualia:quale", "quale": "mypack:charge", "subject": "gas_a" },
        { "type": "qualia:quale", "quale": "mypack:charge", "subject": "gas_b" } ] },
      "through": { "offset": -1 } },
    { "quale": "mypack:cut", "from": ["#mypack:raw_silver"], "aggregate": "lowest", "to": ["mypack:silver_salt"] }
  ]
}
```

- **`inputs`** (optional) names inputs by selectors, the same selectors `from` and `to` use. Each name is bound to the **first** input (in the order the caller hands them) matching its selector that no earlier name took; an input left unbound is still read by `from`. A name unmatched by any input is a missing subject, so Heddle's stand-ins apply: `qualia:quale` on it answers **0**, not the quale's default (choice; the docs say so, and a formula that must see a default wraps the read in an `if` on `qualia:quale_is`, or the rule's author makes the input required in the recipe).
- **Names from the caller:** a caller that names its inputs itself (a script handing `{ gas_a: stack, ... }`, a Java caller putting subjects in the context) needs no `inputs`; a subject of the same name in the caller's context wins over the file's binding (choice: the caller knows its slots better than a selector can). So both: the rule's own selectors for every route that hands an unnamed list (the crafting grid, Multiblocked2's script, the made notice), and the caller's names for the rest. Today's unnamed form keeps working unchanged: `inputs` is optional, and a rule without it behaves as in 0.3.0.
- **`number`** is evaluated once per entry on the carry's context with the named inputs as subjects (item and fluid stacks, copied once), its answer landed through `fromNumber` and then `through` if given; the value goes to every output its `to` matches, as `from` and `value` do. Refused on a quale with no way back from a number (labels). An entry has exactly one of `from`, `value` and `number`.
- **Outputs** stay named by selectors in `to`, as in 0.3.0: a machine's outputs are different things (salt, spent brine), so a selector tells them apart. A caller's named output slots are reached with a new selector, `{ "slot": "product" }`, which matches the output in that named slot of Heddle's `Outputs` (choice; only for callers that name slots).
- **Gas inputs** read at the quale's default until Effluvia stores gas values (phase 3a), the contract's rule; here a gas arrives as a fluid stack and reads as a fluid.
- **Random terms** (`random`, `chance` inside an `if`) draw from the carry's context's random source: the level's, unless the caller seeds it.

Java: `QualiaApi.carry(target, inputItems, inputFluids, outputs, ctx)` is unchanged; its context's subjects are the caller's names. Script: `Qualia.carry(target, inputs, outputs)` also takes `inputs` as an object of names to stacks.

## 6. "Take one input's value": `pick`

An `aggregate` that takes one input's whole value, chosen by the carry's (or the breeding rule's) random source, instead of blending:

| `aggregate` | Gives |
|---|---|
| `"pick"` | one input's value, each input as likely as its share of the total amount (one raw iron of five: one chance in five) |
| `"pick_each"` | one input's value, each input equally likely, whatever its amount (as `mean` is to `weighted`) |

- **One draw** from the context's random source per entry, whatever the inputs, so a seeded context repeats; with every amount 0, `pick` falls back to `pick_each`.
- **An entity's amount is 1,** in every aggregate (breeding entries over parents, and any later caller with entities as portions): so over entities `pick` is `pick_each` and `weighted` is `mean` (choice; a mob has no count, and weighing parents by health or size would be a rule of its own, written as a `number` entry).
- **It works on every shape, labels included,** since it takes a stored value whole and computes nothing. It is Qualia's own, run by the carry runner, not a shape's combine rule, so the `Shape` interface does not change.
- **An aggregate only, never a quale's `combine`** (choice). A quale's combine runs in Heddle's merger, which has no random source (`mergeFluids(a, b)`) and runs again at every pour: a tank whose purity flipped between its sides at each top-up, and two identical pours giving different tanks, would be wrong on a fluid or a gas. As an aggregate it is one decision per run or birth, which is what a child taking its mother's or its father's coat is. So `"combine": "pick"` is refused in a quale file, with that reason.
- On fluid inputs of a carry entry `pick` is allowed (one run, one decision); the docs warn that a machine picking at random between its inputs gives outputs that do not blend with each other.

## 7. Breeding and spawning, as data

Two new kinds of file, on the pattern of carry rules: the same entries, plus an optional Heddle outcome for anything the entries cannot say. A pack maker writes data and no script.

### Breeding rules

`data/<namespace>/qualia/breeding/<path>.json`:

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1` |
| `entities` | yes | the child's entity types: IDs or `#tags` (`"minecraft:cow"`, `"#mypack:fae_beasts"`) |
| `inherit` | no | quale IDs each taken whole from one parent or the other, half and half: short for `{ "quale": q, "from": ["parent_a", "parent_b"], "aggregate": "pick_each" }` |
| `carry` | no | entries as in a carry rule; `from` names subjects (`parent_a`, `parent_b`), `to` defaults to the child |
| `outcome` | no | any Heddle outcome, run after `inherit` and `carry` |

At least one of `inherit`, `carry` and `outcome`.

- **The subjects:** `parent_a`, `parent_b` and `offspring` (entities), and `player` when a player caused the breeding; the context's `entity()` is the offspring and its `actor` the player. The names are the game's own order (`BabyEntitySpawnEvent.getParentA()`, `getParentB()`). `from` in a breeding entry names subjects, not selectors (a string matching a subject name; a selector is refused there).
- **When:** NeoForge's `BabyEntitySpawnEvent` [bc: parent A and B as `Mob`, the child as `AgeableMob`, the player who caused it, cancellable, `setChild`], listened to last (`EventPriority.LOWEST`) and skipped when cancelled (a cancelled birth makes no child), on the final child (another mod's `setChild` included). The child is not yet in the world, so its values go out with its first sync to each client (check). The random source is the level's: a birth is meant to differ each time; a script or command running the rules by hand may give a seed (section 3).
- **Every rule whose `entities` matches the child runs,** in file ID order (choice: unlike carry's one rule per target, so a pack's and a mod's rules for the same animal compose). Each rule's steps see the earlier rules' writes on the offspring.
- **Covers** what posts `BabyEntitySpawnEvent`: in the patched classes, `Animal.spawnChildFromBreeding` and the fox's breeding goal (`Fox$FoxBreedGoal`) [bc, the review], so every animal whose breeding ends in that call (not the frog, the turtle or the sniffer, whose overrides never post the event: `docs/breeding-spawning.md`, as built), and EntityJS's own creatures if they breed through `Animal` (check; a test row breeds two cows). **Villagers are not covered:** their breeding (`VillagerMakeLove`) posts no `BabyEntitySpawnEvent`; instead `Villager.getBreedOffspring` calls `finalizeSpawn` with `BREEDING`, which NeoForge redirects to `FinalizeSpawnEvent` [bc, the review], so a villager child reaches **spawn** rules as type `breeding`, with no parents named. A pack that wants villager inheritance runs `Qualia.breed` from a script. A child made by a spawn egg used on a grown mob of its kind is neither a breeding nor a `spawn_egg` spawn: `SpawnEggItem.spawnOffspringFromSpawnEgg` makes it and adds it with no `BabyEntitySpawnEvent` and no `finalizeSpawn` (and `SpawnEggItem` is not in NeoForge's redirect list) [bc, the second review], so an animal's egg-made child reaches no rule; a villager's reaches spawn rules as `breeding`, through `Villager.getBreedOffspring`.

**Worked example 1, plain inheritance of two traits:**

```json
{ "format": 1, "entities": ["#mypack:fae_beasts"], "inherit": ["mypack:coat", "mypack:vigour"] }
```

**Worked example 2, the author's mutation example in full** ("parent a has to have quale x, parent b quale y, if true, offspring has modulatable chance to get outcome z"): the coat is inherited first, then, when one parent is silver and the other dusk, a chance that rises with parent A's vigour adds `moonlit`:

```json
{
  "format": 1,
  "entities": ["#mypack:fae_beasts"],
  "inherit": ["mypack:coat", "mypack:vigour"],
  "outcome": {
    "type": "if",
    "condition": { "type": "all", "conditions": [
      { "type": "qualia:quale_is", "subject": "parent_a", "quale": "mypack:coat", "has": "silver" },
      { "type": "qualia:quale_is", "subject": "parent_b", "quale": "mypack:coat", "has": "dusk" },
      { "type": "chance", "probability": { "type": "curve",
          "input": { "type": "qualia:quale", "subject": "parent_a", "quale": "mypack:vigour" },
          "points": [[0, 0.02], [100, 0.2]] } }
    ] },
    "then": { "type": "qualia:set_quale", "subject": "offspring", "quale": "mypack:coat", "mode": "add", "value": "moonlit" }
  }
}
```

The "modulatable chance" is the `curve`: 2 % at vigour 0, 20 % at 100. Either order of parents (A silver and B dusk, or the reverse) is an `any` of two `all`s; the docs show it.

### Spawn rules

`data/<namespace>/qualia/spawn/<path>.json`:

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1` |
| `entities` | yes | entity types, IDs or `#tags` |
| `spawn_types` | no | which spawns it runs on (the list below); left out, all of them |
| `player_within` | no | how far to look for the player to scale by, in blocks, 1 to 256; 128 by default (vanilla's despawn distance) |
| `outcome` | yes | any Heddle outcome |

- **The subjects:** `entity`, the mob (also the context's `entity()`), and `player`, the nearest player within `player_within` of the spawn position, as the subject and the context's `actor`, when there is one (choice: the nearest; `FinalizeSpawnEvent` names no player, and "the player whose progress scales this mob" is the one about to meet it). With no player the subject is missing, so a rule reading it gets Heddle's stand-ins (0, no); a rule that must not scale without a player wraps itself in an `if`.
- **When:** NeoForge's `FinalizeSpawnEvent` [bc: the mob, its `MobSpawnType`, the spawner if any, cancellable], last. **Skipped only when the spawn itself is cancelled** (`isSpawnCancelled()`), not when the event is cancelled: cancelling the event only skips the mob's own `finalizeSpawn` (`EventHooks.finalizeMobSpawn` returns null and the mob still spawns, the review found), so Qualia listens with `receiveCanceled` and still sets values on a mob that will be in the world (choice). It fires when a mob is first set up, and not when a saved mob loads again, so a value set at spawn is set once. `CONVERSION` events are ignored here; conversions run their rules after the copy (section 1).
- **`spawn_types`** are vanilla's `MobSpawnType` [bc], written in lower case: `natural`, `chunk_generation`, `spawner`, `trial_spawner`, `structure`, `breeding`, `mob_summoned`, `jockey`, `event`, `conversion`, `reinforcement`, `triggered`, `bucket`, `spawn_egg`, `command`, `dispenser`, `patrol`; `chunk_generation` and `structure` are refused (world generation, below). Left out, every type but those two.
- **Which spawns it covers,** exactly: every call that reaches NeoForge's `EventHooks.finalizeMobSpawn` or `finalizeMobSpawnSpawner`. `BaseSpawner` and `TrialSpawner` call the hook by name in the patched classes [bc]; NeoForge redirects vanilla's `Mob.finalizeSpawn` calls to the hook in the 22 classes its `finalize_spawn_targets.json` lists (in the `neoforge-coremods` jar nested in the universal jar; read by the review). By spawn type:

  | Covered | Through |
  |---|---|
  | `spawner`, `trial_spawner` | `BaseSpawner`, `TrialSpawner` |
  | `natural` | `NaturalSpawner`; also village cats (`CatSpawner.spawnCat`) and phantoms (`PhantomSpawner.tick`), which pass `NATURAL` [bc, the second review] |
  | `spawn_egg`, `dispenser`, `bucket`, `triggered` and other spawns made through `EntityType.spawn` | `EntityType` |
  | `command` | `SummonCommand` (without data), `RaidCommand` |
  | `event` | `Raid`, `VillageSiege`; wandering traders and their llamas (`WanderingTraderSpawner`, through `EntityType.spawn`) [bc, the second review] |
  | `patrol` | `PatrolSpawner` |
  | `jockey` | `Strider`, and the chicken under a chicken jockey (`Zombie.finalizeSpawn`); a spider's skeleton rider is set up with the **spider's own** spawn type, not `jockey` [bc, the second review] |
  | `reinforcement` | `Zombie` |
  | `mob_summoned` | `Evoker$EvokerSummonSpellGoal`; a village's iron golem (`Villager`, through `SpawnUtil.trySpawnMob` and `EntityType`) [bc, the second review] |
  | `triggered` (a skeleton horse trap) | `SkeletonTrapGoal` |
  | `breeding` (villagers only) | `Villager` |
  | (`conversion`: ignored here, run after the copy instead) | `Tadpole`, `Zombie`, `ZombieVillager`, `Villager` |
  | `structure`, `chunk_generation` (not covered, below) | the ocean monument, ocean ruin, swamp hut and mansion pieces, `StructureTemplate`, `NaturalSpawner` at world generation |

  The rows marked "the second review" were read in each call's bytecode; the rest map by class, and the build reads each remaining call's spawn type with `javap` before the docs list it (a test row confirms `command` and a dispensed spawn egg). The docs list only what a row or the bytecode showed.
- **World generation is not covered** (choice): `chunk_generation` and `structure` spawns reach the hook while a chunk is generated, with a `WorldGenRegion` as the event's level, which is not a `Level` (a Heddle context needs one), probably off the server thread (check), where the level's random source and a nearest-player search are unsafe. So Qualia skips a `FinalizeSpawnEvent` whose level is not a `ServerLevel`, and `spawn_types` refuses `chunk_generation` and `structure` with that reason. A mob placed by world generation starts at the defaults; a pack that wants guardians or witches graded catches them later (a later version may run a rule when such a mob first ticks, with a seed from its UUID and no player).
- **Not covered either:** an entity that is not a `Mob` (an item, an arrow, a boat: no `finalizeSpawn`); `/summon` with data given (vanilla skips `finalizeSpawn` then); a mob another mod makes and adds without `finalizeSpawn`; conversions that do not post `LivingConversionEvent.Post` (check per path); an animal's breeding child (only villagers reach `finalizeSpawn` when bred: an animal's child is a breeding rule's job); an animal's child made by a spawn egg used on a grown one (no breeding event, no `finalizeSpawn`: it reaches no rule at all). For these a script calls `Qualia.spawned(entity, { type: ... })`.
- **Every matching rule runs,** in file ID order, as breeding rules.

**Worked example 3, a zombie's toughness set at spawn from a number through a curve.** Quest progress is a pack script's quantity today; `mypack:progress` stands in for it, a quantity a script registers (`HeddleEvents.registerTypes`, `event.quantity('mypack:progress', ctx => ...)`, reading the player through `ctx.actor()` or the focused `ctx.entity()`). The test world uses `faetouched:h8_progress`, which answers a number the test sets.

```json
{ "format": 1, "shape": { "type": "number", "min": 0, "max": 10, "decimals": 1 }, "carriers": ["entity"], "colour": "#C05050",
  "bands": [ { "from": 7, "band": "bad" } ] }
```

```json
{
  "format": 1,
  "entities": ["minecraft:zombie", "minecraft:husk", "minecraft:drowned"],
  "spawn_types": ["natural", "spawner", "patrol", "reinforcement"],
  "outcome": { "type": "qualia:set_quale_from_number", "quale": "mypack:toughness",
    "number": { "type": "curve", "input": { "type": "mypack:progress", "subject": "player" },
      "points": [[0, 1], [25, 2], [60, 5], [100, 8]] } }
}
```

A player at progress 40 meets zombies of toughness 3.2 (40 lies between 25 and 60: 2 + 3 × 15/35 = 3.286, rounded down to one decimal). With no player near, `mypack:progress` reads 0 and the curve gives 1.0. The drowned that a zombie becomes keeps its toughness: Qualia's conversion listener copies it, and since this rule does not list `conversion`, nothing sets it again (a drowning posts no `FinalizeSpawnEvent` anyway).

**Worked example 4, the machine with two gases, a fluid and an item:** section 5's carry rule.

### How a script does the same by hand

```js
// a mob made by a script, set as a spawn would set it
var e = level.createEntity('minecraft:zombie'); e.setPos(x, y, z); e.spawn()
Qualia.spawned(e, { player: player, type: 'natural' })   // runs every zombie spawn rule that lists "natural" (or lists none);
                                                          // with no type it matches as "command", which example 3 does not list
Qualia.breed(cowA, cowB, calf, { player: player, seed: 42 })   // every breeding rule for the calf's type, repeatably
// or anything at all, through Heddle directly
Heddle.apply(Heddle.outcome({ type: 'qualia:set_quale', quale: 'mypack:coat', value: 'dusk', subject: 'calf' }),
  Heddle.context(level).entitySubject('calf', calf).seed(42).build(), Heddle.outputs().build())
```

Java: `QualiaApi.breed(ServerLevel, Entity parentA, Entity parentB, Entity child, @Nullable Player player, RuleContext.Builder base)` and `QualiaApi.spawned(ServerLevel, Entity entity, String spawnType, @Nullable Player player, RuleContext.Builder base)`, each returning how many entries and outcomes ran; `base` lets the caller seed the random source or add subjects. (Signatures may tighten in the build; any change is listed in the report.)

### Refused when the file loads

Each refusal names its file, as for carry rules: a missing or newer `format`; the `minecraft` or `qualia` namespace; an unknown key; `entities` empty, or naming an unregistered type; an `inherit` or entry quale not declared or not listing `entity`; a quale written twice by `inherit` and `carry`; a breeding `from` naming anything but `parent_a` and `parent_b`, or a selector; an aggregate the shape does not allow (and none named on a quale with no combine); an unknown `spawn_types` entry, or `chunk_generation` or `structure`; `player_within` outside 1 to 256; an `outcome` that does not read (with Heddle's path). `/qualia breeding list|refused` and `/qualia spawn list|refused` list them; `/qualia breeding check` and `/qualia spawn check` check a file given as text.

## 8. Jade on an entity

Qualia's Jade plugin adds one entity component, `qualia:entity_qualia`, registered for `Entity.class` with `registerEntityComponent` (client side) [the research note, and Jade 15.10.6's `IWailaClientRegistration.java:98`: `registerEntityComponent(IComponentProvider<EntityAccessor>, Class<? extends Entity>)`; Qualia's provider implements `IEntityComponentProvider`, which extends `IComponentProvider<EntityAccessor>`]. It reads the values the client already holds, synced with the attachment, and draws `QualiaApi.lines(RuleContext.of(level).entity(e).build(), Carrier.ENTITY)`: the same formatter as the tooltip, so an entity's lines look exactly like a stack's. No server data provider is needed, because sync carries the values (choice; the alternative, a server data provider, would work without sync but would leave segment 8's look with nothing on the client). An entity at every default shows nothing. Listed in Jade's plugin settings to switch off. Jade stays optional: the class sits in `compat/jade/`. No tooltip exists for an entity.

An item entity carries both its stack's qualia (Jade draws its tooltip) and, if anyone set one, entity qualia: both show, the entity's after (no special case).

## 9. The public surface, in full

Added to `dev.acemagex.qualia.api`, every existing member kept:

| Member | What |
|---|---|
| `Carrier.ENTITY` | the fourth kind, `entity` |
| `DeathRule` (new final class) | a quale's `on_death`: `keep()` (boolean), `then()` (an `Optional<JsonElement>`, the outcome as written); `DeathRule.CLEAR` and `DeathRule.KEEP` constants |
| `Quale.onDeath()` | its `DeathRule`; `DeathRule.CLEAR` for a quale that gives none, and for one that does not list `entity` |
| `Quale(…, DeathRule onDeath, JsonObject source)` | a second constructor; the 0.3.0 constructor stays and gives `DeathRule.CLEAR` |
| `QualiaApi.set/setWritten/write/setFromScore/clear(Entity, …)` | the entity forms of the writes |
| `QualiaApi.setFromNumber(ItemStack | FluidStack | Entity, ResourceLocation, double)` | a number landed by the shape |
| `QualiaApi.breed(...)`, `QualiaApi.spawned(...)` | run the breeding and spawn rules by hand |
| `QualiaApi.Services` | gains the matching methods, as abstract interface methods. Its javadoc says "Implemented by Qualia", and `install` accepts one implementation, which Qualia's constructor supplies; an outside class implementing it would no longer compile (section 10) |

Internal (not public): `EntityValues` (the one writer of the attachment), the attachment type, `BreedingRules` and `SpawnRules` with their loaders and readers, `Picking` (the `pick` aggregates), the `Clone`, conversion, `BabyEntitySpawnEvent` and `FinalizeSpawnEvent` listeners, the Jade entity provider.

**Formats:** quale files stay format 1 (`entity` and `on_death` are new values and a new key; every 0.3.0 file reads the same); carry files stay format 1 (`inputs`, `number`, `pick`, `pick_each` and `{ "slot": ... }` are additions); breeding and spawn files start at format 1; the saved form on stacks and on entities is format 1; the network version (`qualia:format`) goes to `"2"`, since a 0.3.0 client cannot read a quale listing `entity` in the synced definitions, nor the new attachment's sync packet: NeoForge refuses the login with a mismatch instead of a broken client (choice).

## 10. Nothing in 0.3.0 changes

Every 0.3.0 file loads and means the same: quale files gain an accepted carrier and an optional key, carry files gain optional keys and an entry kind, and nothing that was accepted is refused or reinterpreted. Every rule written for 0.3.0 answers the same on every context, entity-only contexts from Heddle 0.4.0 included: the carrier choice and an outcome's entity write reach the entity only for a quale that lists `entity`, and no quale written for 0.3.0 does (0.3.0 refused the word). Every public signature stays: `Quale`'s old constructor, every `QualiaApi` method, `QualeValue`, `Shape` and the rest; additions are overloads, new methods and new types. Three things an outside caller could notice, all acceptable before any mod is written against Qualia: `Carrier` has a fourth constant (a Java `switch` over `Carrier` with no `default` would need a case); `QualiaApi.Services` gains abstract methods (a class outside Qualia implementing it would not compile; it exists for Qualia to install itself, and no caller is meant to implement it); and the network version moves to 2 (a 0.3.0 client cannot join a 0.4.0 server, which is right). The stored form on stacks is untouched, so saved worlds keep every value.

## 11. A script event when a value changes: the recommendation

**Where every write passes:** on stacks, `StackValues.put`, reached from `QualiaCore.set` (the API, the script object, the commands, the carry runner) and from `SetQuale` (rule outcomes); stack merges through Heddle's merger build a new component and never pass `put`. On entities, the new `EntityValues.put`, reached from the same callers plus the death copy, the conversion copy, and the breeding and spawn rules.

**What an event costs there.** On stacks, a lot, for little: most stack writes act on copies that are not yet anything in the world (the crafting preview KubeJS runs on every slot change, the carry runner's work on `Outputs` before a machine takes them, a rule's output list that its caller may still throw away), so an event would fire for stacks no listener can place, and a listener could not tell a preview from a craft. It would also fire inside crafting-grid updates, a hot path. On entities, little: a write is a spawn, a birth, a respawn, a command or a rule acting on a real entity in the world, a handful per second at most, and the entity is the thing a listener wants. The cost there is one NeoForge event post per write (an object and a dispatch to the listeners) plus the KubeJS binding; nothing when the value did not change, since the new `EntityValues.put` will compare the landed value with the stored one first (it must anyway, to send no sync packet for a write that changes nothing; `StackValues.put` today sets or removes without comparing).

**Recommended: build it for entities only,** as a NeoForge event in the api (`QualeChangedEvent`: the entity, the quale, the old and the new stored value, posted after the write on the server), with a KubeJS binding, `QualiaEvents.entityChanged(event => ...)`. It is what segment 8 will want for behaviour (an attribute that follows a quale) without polling. Stack changes stay without an event: a script that cares runs where it writes. Not built before the reply. **(author)**

## 12. Tests

Plain Java (no entity can be made in a plain test, nor a stack: much of this is test-world rows, said plainly):

- `QualeReaderTest`: `entity` accepted alone and with others, with no `combine` on an entity-only quale; `on_death` in each form, refused on a quale without `entity`, a bad form refused, an outcome that does not read refusing the file (with a stand-in reader); `combine: pick` refused with its reason.
- `CarryReaderTest`: `inputs` read and refused (bad names, bad selectors); `number` read, refused with `from` or `value`, refused on labels; `pick` and `pick_each` accepted, on labels too; the `slot` selector.
- `CarryRunTest`: `pick` and `pick_each` on stand-ins with a seeded source: the same seed the same choice, amounts weighting `pick` and not `pick_each`, every amount 0; a `number` entry through a stand-in quantity, landed and `through`; names bound to the first matching input, the caller's name winning.
- New `BreedingSpawnReaderTest`: every refusal of both files; `inherit`'s expansion; `spawn_types`; `player_within`'s bounds.

Test world, module H, a new test **H8** (segment 6b takes H7), through commands and the binding, read through Brigadier, one fact per row, with `faetouched:h8_...` data in the pack's side:

1. a value set on a summoned entity reads back; 2. an entity set to the default carries nothing (its saved data has no `qualia:values`); 3. `qualia:quale` on an entity subject; 4. `qualia:quale_is` on one; 5. `qualia:set_quale` on one; 6. `qualia:set_quale_from_score` on one; 7. `set_quale_from_number` lands by the shape (12.7 stores 10.0; 3.79 stores 3.7); 8. a breeding rule gives the child a parent's value, the child made by the game's own `Animal.spawnChildFromBreeding` on two cows; 9. the author's mutation example, run by `/qualia breed ... seed <n>` on two cows and a calf, gives the same result twice with the same seed; 10. a seed chosen for it gives the other result; 11. a spawn rule sets a value on a mob summoned with no data (`command`); 12. a spawn rule runs for a spawn egg fired from a dispenser (`dispenser` or `spawn_egg`, whichever the game reports) (check); 13. a conversion keeps a value and runs a `conversion` spawn rule after the copy, through a path that posts `LivingConversionEvent.Post`: `Villager.thunderHit` (public) on a villager carrying a value, which the game turns into a witch (not `Mob.convertTo` alone, which posts no conversion event, the review found); 14. a value survives a move to the nether; 15. the computed carry entry gives the formula's value; 16. `pick` with a seed takes one input's value whole; 17. Jade's entity lines through `Qualia.lines(entity)` (the formatter's text; the drawing is for the eye).

**A player's respawn** cannot be shown on a headless server: no player joins it. What can: `PlayerEvent.Clone` is a NeoForge event a test can post itself with two player objects, but making a `ServerPlayer` with no connection is fragile. Proposed instead: the death copy is one function (`DeathCopy.copy(from, to)`, per quale by its rule), tested as plain Java on stand-in value maps, and checked once by eye at the play stop (the author dies with two values, `keep` and `clear`, and reads Jade's or `/qualia get entity @s` after respawning). The `then` outcome runs through the same Heddle call H8's rows already cover.

**The play stop (H9, for the eye):** a test that summons two named cows carrying coloured, banded and labels values and a zombie with toughness, held in place and never despawning, gives the author the death check's two values, and ends asking for the author's judgment of Jade's lines on the entities and of the respawn result. Its script goes in the report.

H1 to H6 keep passing; `node tools/suite.js check`, `mutants` and `server` keep passing. Headless runs use a private `--mods` folder with the pack's jars, the installed Heddle 0.4.0 and this branch's Qualia (segment 6a's report, "the binary control"), never `suite.js install`.

## 13. The brief's questions, answered

1. **Entities as a carrier:** section 1: one attachment, saved with the entity, synced to trackers and to the player itself, no default stored, only Qualia writes; conversion (then its spawn rules) and the End's return keep every value, a dimension change keeps them, another mod's pickup keeps them when it saves the whole entity.
2. **Death:** section 2: `on_death` `keep`, `clear` (default) or a `then` outcome; the same small mechanism; refused on a quale without `entity`.
3. **Rule types, script object, commands:** section 3; nothing in a 0.3.0 signature changes.
4. **Setting from a number:** section 4: a new outcome type, `set_quale_from_number`, and why.
5. **A computed carry entry:** section 5: `number`, with names from the rule's `inputs` selectors and from the caller, the caller winning; the unnamed form unchanged.
6. **"Take one input's value":** section 6: `pick` and `pick_each`, aggregates only; refused as a quale's combine because a merge has no random source and repeats at every pour.
7. **Breeding and spawning:** section 7, with the events, the subjects, which spawns are covered and which are not, and the script route.
8. **Jade:** section 8.
9. **A script event:** section 11: for entities only, recommended, not built yet.

## 14. Choices

1. A conversion keeps every value of a quale on entities, whatever `on_death` says, and the spawn rules for `conversion` run from Qualia's conversion listener after that copy; `FinalizeSpawnEvent` with `CONVERSION` is ignored (section 1).
2. `on_death` defaults to `clear` **(author)**; the alternative is to require it (section 2).
3. `on_death` is refused on a quale that does not list `entity`.
4. `on_death`'s outcome runs at `PlayerRespawnEvent` (after the copy at `Clone`), only for a player `Clone` marked as dead and only when `isEndConquered()` is false; subject `player`; in quale ID order; a client never reads it as a rule.
5. The carrier choice with `carrier` left out: the one kind the quale lists among item, fluid and entity; else, among the kinds it lists, the context's item, fluid, entity, in that order; else 0.3.0's step unchanged (the context's item if any, else the fluid). The entity only for a quale that lists `entity`.
6. An outcome with `carrier` left out writes the context's entity too, when it has one and the quale lists `entity`.
7. `set_quale_from_number` is a new type, not a quantity in `set_quale`.
8. A carry rule's `inputs` binds each name to the first unbound input matching its selector; a caller's subject of the same name wins.
9. A named input that matched nothing reads Heddle's stand-in, 0, not the quale's default.
10. Outputs stay named by selectors; a `{ "slot": name }` selector reaches a caller's named slot.
11. `pick` (by amount) and `pick_each` (equally) are aggregates only, never a quale's combine.
12. Breeding and spawn rules: every matching file runs, in file ID order (not one per entity type).
13. Breeding subjects are `parent_a`, `parent_b`, `offspring`, `player`; spawn subjects `entity` and `player`; breeding `from` names subjects only.
14. The spawn rule's player is the nearest within `player_within`, 128 blocks by default.
15. Both hooks listen last. The breeding hook skips a cancelled birth; the spawn hook listens with `receiveCanceled` and skips only a spawn whose `isSpawnCancelled()` is true, since a cancelled event still spawns the mob.
16. Breeding uses the level's random source (a birth differs each time); `Qualia.breed`, `Qualia.spawned` and their commands take a `seed`.
17. Jade reads the synced values on the client, with no server data provider.
18. Sync to tracking clients is on, for Jade and for segment 8's look.
19. The network version goes to 2.
20. Entity writes are refused on a client.
21. The script event is for entities only, recommended, built only after the reply **(author)**.
22. Respawn is tested as plain Java on the copy function and by eye at the play stop, not headless.
23. Breeding and spawn rules are listed and checked by `/qualia breeding ...` and `/qualia spawn ...`, beside `/qualia carry ...`.
24. A subject of a kind Qualia does not know (Heddle 0.5.0's block) is "no carrier here": read through `item()`, `fluid()` and `entity()` only, and any later switch over `Subject.Kind` keeps a default branch.
25. An entity's amount is 1 in every aggregate, so over entities `pick` is `pick_each` and `weighted` is `mean`.
26. World generation (`chunk_generation`, `structure`) is not covered by spawn rules: such events are skipped, and the two types are refused in `spawn_types`.
27. Villager children reach spawn rules as `breeding`; breeding rules see only what posts `BabyEntitySpawnEvent`.

## Revision 2: the first review's findings

The first review of this page (`b9d29454`, FAIL, 18 findings) read the bytecode further than the first draft and answered four of its checks. Each finding is answered above, in place:

1. A spawn rule for `conversion` could not run after the copy (the game finalizes a conversion before posting the conversion event, or not at all): conversions now run their rules from Qualia's conversion listener (section 1, choice 1).
2. `on_death`'s `then` would also run on leaving the End: it now runs only after a death (section 2, choice 4).
3. Bred villagers reach `FinalizeSpawnEvent` and never `BabyEntitySpawnEvent` (section 7, choice 27).
4. The conversion test row used `Mob.convertTo`, which posts no event: it now uses `Villager.thunderHit` (section 12, row 13).
5. The script example lacked `.build()` (section 7).
6. The carrier fallback picked the entity for any quale, changing a 0.3.0 answer on an entity-only context: the entity is now chosen only for a quale that lists `entity`, and the guard is stated truly (section 3, choice 5).
7. The seeded rows needed a seed the calls did not take: `Qualia.breed`, `Qualia.spawned` and the commands take one (section 3).
8. `Qualia.spawned`'s comment contradicted example 3: it takes a spawn type, `command` by default (sections 3 and 7).
9. The covered spawns are listed exactly, from NeoForge's `finalize_spawn_targets.json` (section 7).
10. World-generation spawns are not covered, with the reason (section 7, choice 26).
11. An entity's amount is 1 (section 6, choice 25).
12. The machine example used two tags not in the dumps: `#mypack:` placeholders now.
13. The source line's date is the local date.
14. Jade's signature is quoted as the note and the source give it (section 8).
15. `QualiaApi.Services`: its javadoc is quoted truly, and section 10 lists its new abstract methods.
16. "`put` compares first" is now said of the new `EntityValues.put` only (section 11).
17. Why NeoForge's copy cannot serve: its copy handler is not told a death from the End's return or a conversion (section 1).
18. The spawn hook honours `isSpawnCancelled()`, not the event's cancellation (section 7, choice 15).

## Revision 3: the second review's findings

The second review (`3f723d76` PASS; `b314b9e0` FAIL, 4 findings; 17 of the first 18 fixed at HEAD, the ninth not fully):

1. The spawn-type table had rows the bytecode contradicts: cats and phantoms are `natural`, a spider's skeleton takes the spider's type (the chicken jockey is `Zombie`'s), iron golems are also `mob_summoned`, wandering traders also `event`. Corrected, each marked as read (section 7).
2. A child made by a spawn egg used on a grown mob is no `spawn_egg` spawn: an animal's reaches no rule, a villager's reaches spawn rules as `breeding` (section 7).
3. The carrier step's rewording changed a gas-only quale's answer (0.3.0 accepts one): the last step is 0.3.0's own, unchanged (section 3, choice 5).
4. The sources sentence ran the reviews' reads into this sketch's: split.

Also brought up to date: the loot note, since 6b's branch makes a dying mob present until removed (section 1, "For the plan's session").

Answered by the first review from the bytecode, now stated in section 1: `getExistingData` exists; a player receives its own attachment; `Entity.restoreFrom` carries the attachment across a dimension change; a codec failure skips the attachment with a log line.

## For the plan's session

- **The number write differs from segment 6b's examples.** 6b's loot examples write `{ "type": "qualia:set_quale", ..., "value": { "type": "random", ... } }`. This sketch proposes a separate type instead (section 4, with its reason), so 6b's example becomes `{ "type": "qualia:set_quale_from_number", "quale": "mypack:purity", "number": { "type": "random", "min": 30, "max": 80, "whole": true } }`. If the plan's session prefers `set_quale` taking a quantity, the cost is the ambiguity section 4 names (a mod's shape whose written values are objects) and `set_quale` mixing an exact contract with a landing one; the type and key names are cheap to change before the build.
- **Heddle 0.5.0's block subject** (`Subject.Kind.BLOCK`, from 6b): Qualia reads a subject only through `ctx.item()`, `ctx.fluid()` and `ctx.entity()` and never switches over `Subject.Kind`, so a block subject reads as "no carrier here" (the default, and no write). If a later change does switch over the kind, it keeps a default branch with that meaning (choice 24).
- **Loot through 6b's bridge:** "a mob's drop graded by the mob's own quale" is `qualia:quale` with `"subject": "this_entity"` inside 6b's `heddle:outcome` loot function, and needs nothing beyond section 3.
- **A dying mob in loot:** Heddle 0.4.0 reads it as gone (health 0), so `this_entity` would read the defaults; 6b's branch answers that with an entity present until removed, which its loot bridge uses (section 1). Nothing for Qualia to do.
- Nothing is needed from Heddle for this segment: subjects, focus, named slots, the random source, `chance`, `if`, `pick` and the arithmetic cover every example above.

## Where the build differs from this page

Agreed by the plan's session at revision 3 (`b006b34c`), with two decisions: the script event is built for entities only (section 11), and `on_death` defaults to `clear` (put to the author). The build differs here, each for the reason given:

1. **The death copy is written at the respawn, not at the clone.** The kept values are computed in `PlayerEvent.Clone` (after a death) and written onto the new player in `PlayerRespawnEvent`, which NeoForge fires once the player is in the world and its attachments have had their first sync (`PlayerList.respawn`, read by the code review). So the write syncs like any other. Same result for a pack maker.
2. **A caller's named output slot is reached only by a `{"slot": name}` selector.** An item or fluid selector reaches positional outputs only, so a carry rule written for 0.3.0 writes exactly the outputs it wrote then (the code review found that item selectors reached named slots too, which 0.3.0 did not).
3. **The conversion copy keeps undeclared qualia's values** (untouched, as on stacks) **and skips a declared quale whose file no longer lists `entity`.**
4. **`/qualia lines entity <target>`** exists, `carry run` refuses entities, and `/qualia breed` and `/qualia spawned` pass the player running the command (if one does) as `player`; by hand no nearest player is searched for.
5. **`on_death`'s outcome** is read when the quale file loads (a bad one refuses the file) and read again at the first respawn that needs it, cached per load of the definitions.
6. **Breeding and spawn files load in two reload listeners**, one per folder, right after the carry files.
7. **Writes on an entity are refused when the entity's level is a client's** (not by thread); a clear there does nothing.
