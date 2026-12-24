---
title: "Qualia Commands"
summary: "Server and client /qualia subcommands for inspecting, setting, testing carry/recipes, probing, and debugging client looks."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/qualia/src/main/java/dev/acemagex/qualia/command/**
depends_on:
  - suite/qualia/docs/architecture.md
---
# Debug and test commands

All under `/qualia`, operator permission (level 2). Each answers in chat, writes the same line to the log as `[qualia] <command> -> <answer>`, and **returns a number** a script reads through Brigadier (KubeJS 7's `runCommandSilent` returns nothing):

```js
var server = Java.loadClass('net.neoforged.neoforge.server.ServerLifecycleHooks').getCurrentServer()
var n = server.getCommands().getDispatcher().execute('qualia list', server.createCommandSourceStack().withSuppressedOutput())
```

A **carrier** is `item <item> <count>` (vanilla's item argument, components included, so `minecraft:raw_iron[qualia:values={format:1,values:{"mypack:purity":70}}]` hands Qualia a stored value written by hand) or `fluid <fluid> <amount> <values>`, where `<values>` is a compound tag of values as data writes them: `{}` for a plain fluid, `{"mypack:purity":70}` otherwise. Since 0.4.0 a carrier may also be **`entity <target>`**, vanilla's single-entity argument: a selector (`@e[type=cow,limit=1,sort=nearest]`, `@s`), a UUID, or a player's name. A `<value>` is as data writes it (`fair`, `70`, `2.5`); labels are one name, or several in quotes separated by commas (`"a,b"`), or `""` for none.

| Command | Answer | Returns |
|---|---|---|
| `/qualia list` | each declared quale: ID, shape, default, carriers, combine | how many are declared |
| `/qualia refused` | each quale file refused at the last load, with its reason | how many |
| `/qualia check <name> <json>` | runs the loader's checks on a definition given as text, naming `<name>` as its file; declares nothing | 1 accepted, 0 refused |
| `/qualia get <carrier> <quale>` | the value as a number, as data writes it, and whether it is stored or the default | the stored whole number; -1 on error |
| `/qualia set <carrier> <quale> <value> [<mode>]` | the resulting stack and its components, or `plain`; `<mode>` one the shape offers (`replace`, the default; on labels `add`, `remove`) | how many qualia the result stores (0: a plain stack); -1 refused |
| `/qualia set <carrier> <quale> from_number <n>` | the resulting carrier and the stored number: `<n>` is any number, landed by the shape (rounded down, held in its bounds; refused on labels) | the quale's stored number afterwards; -1 refused |
| `/qualia probe <carrier> <quale> <test> <value>` | `yes` or `no: ...`; `<test>` one the shape offers (`at_least`, `at_most`, `exactly`, `has`, `lacks`) | 2 yes, 1 no, 0 error |
| `/qualia merge <carrier a> <carrier b> [read <quale>]` | through Heddle's mergers: the joined stack, or `refused: <component>: <reason>` | 2 joined, 1 refused; with `read`, the quale's stored number in the joined stack (a labels set as its bits: the first label 1, the second 2, the third 4...), -1 refused |
| `/qualia rule quantity <carrier> [score <s>] <json>` | runs a Heddle quantity with the carrier in the context | the answer rounded down |
| `/qualia rule condition <carrier> [score <s>] <json>` | runs a Heddle condition | 2 yes, 1 no, 0 error |
| `/qualia rule outcome <carrier> [score <s>] read <quale> <json>` | runs a Heddle outcome with the carrier as its one output; with an `entity` carrier, the outcome writes the entity in place | the quale's stored number on that output (or on the entity) afterwards; -1 on error |
| `/qualia breed <parent a> <parent b> <child> [seed <n>]` | runs every [breeding rule](breeding.md) for the child's type by hand (the parents and the child are entities); a player running it is the `player`; `seed` makes the run repeat | how many entries and outcomes ran; -1 on error |
| `/qualia spawned <entity> [type <spawn type>] [seed <n>]` | runs every [spawn rule](spawning.md#spawn-files) for the entity's type and this spawn type by hand (`command` when left out); a player running it is the `player` | how many outcomes ran; -1 on error |
| `/qualia breeding list`, `/qualia spawn list` | each loaded breeding (or spawn) rule: its ID, entity types, and entries or outcome | how many |
| `/qualia breeding refused`, `/qualia spawn refused` | each file of that kind refused at the last load, with its reason | how many |
| `/qualia breeding check <name> <json>`, `/qualia spawn check <name> <json>` | runs the loader's checks on a file given as text, naming `<name>` as its file; loads nothing | 1 accepted, 0 refused |
| `/qualia effect list` | each loaded [effect file](effects-attributes.md): its ID, quale, what it is on (entities or items, the slot group), how many attribute, effect and particle entries, and for each item file with a `number` whether its formula answers on a client (or is server-only and shows no tooltip bonus) | how many |
| `/qualia effect refused` | each effect file refused at the last load, with its reason | how many |
| `/qualia effect check <name> <json>` | runs the loader's checks on an effect file given as text, naming `<name>` as its file, the quale checks included; for an accepted item file with a `number`, also says whether its formula answers on a client; applies nothing | 1 accepted, 0 refused |
| `/qualia effects <target> [modifiers\|effects\|particles]` | what Qualia holds on the entity: its modifiers, the mob effects it recorded, its live particle entries | the three added up, or the one named |
| `/qualia effects refresh <targets>` | reconciles each entity now ([when Qualia brings an entity up to date](effects-status-and-particles.md#when-qualia-brings-an-entity-up-to-date)) | how many modifiers and effects it put on, took off or changed |
| `/qualia effects reload` | runs the reload pass by hand, without reloading any data: every loaded living entity's held and worn items' modifiers put back from the current files, then every entity reconciled | how many living entities it passed over |
| `/qualia sync` | the definitions the `qualia:definitions` channel carries, and their size | how many |
| `/qualia sync client` | how many definitions the client side last received, in this game | that number; 0 on a dedicated server, which has no client side |
| `/qualia carry list` | each loaded [carry rule](carry-rules.md): its ID, target and entries | how many |
| `/qualia carry refused` | each carry file refused at the last load, with its reason | how many |
| `/qualia carry check <name> <json>` | runs the loader's checks on a carry rule given as text, naming `<name>` as its file; loads nothing | 1 accepted, 0 refused |
| `/qualia carry channel` | since 0.8.0: how many carry files the `qualia:carry_files` channel would send clients now | how many |
| `/qualia recipe index [network]` | since 0.8.1: builds the recipe viewer's index on this server's recipes, or with `network` on copies passed through the network codec as a client receives them, and gives its summary (how many recipes have demands, how many could not be encoded, by type) | how many recipes have demands |
| `/qualia recipe demands <recipe> [network]` | since 0.8.1: one recipe's demands as the index finds them, each with its item or fluid ([Qualia in recipes](recipes.md)) | how many demands |
| `/qualia ingredient check <item> <json>` | since 0.8.0: reads a `qualia:quale` ingredient given as text (with or without `"type"`) and tests it on the item, naming each requirement's verdict ([Qualia in recipes](recipes.md)) | 1 passes, 0 does not (or the text is no ingredient) |
| `/qualia carry run <target> <input carrier> to <output carrier> read <quale>` | **posts Heddle's made notice** (process `<target>`, the input consumed, the output as its one output) and shows the output after the listeners | the quale's stored number on the output; -1 on error |
| `/qualia test row <name>` | since 0.10.0, only under `-Dqualia.test=true`: runs one of the [server rows](testing.md); it answers in the log alone, some ticks later: `[qualia-test] <name> ok` or `FAIL <why>` | 1 started, 0 not |
| `/qualia lines <carrier>` | the lines Qualia draws for the carrier ([how qualia are shown](display.md)), as text, joined by ` \| ` | how many lines |
| `/qualia lines entity <target>` | the lines Qualia draws for an entity's values, as text, joined by ` \| ` | how many lines |
| `/qualia lines block <pos>` | the lines Qualia's Jade plugin draws for the block's tanks (works with no Jade and no client) | how many lines, fluid name lines included |

A rule's context is built from where the command runs (level and position, the player if any), with the carrier as its item, fluid or entity.

**Entities in these commands:** `get`, `set`, `probe` and `rule` take `entity <target>` as a carrier, and `lines` takes `lines entity <target>`. `merge` refuses an entity (`refused: entities do not merge`: it returns 1, or -1 with `read`). `carry run` takes items and fluids only, and refuses an entity with -1. An entity's values are written on the server only, which is where a command runs. Heddle's `/heddle eval ... with <item>` runs Qualia's rule types on an item too ([Heddle's commands](../../heddle/docs/commands.md)).

Examples:

    /qualia set item minecraft:raw_iron 1 mypack:purity 70
    /qualia merge fluid minecraft:water 1000 {"mypack:purity":80} fluid minecraft:water 3000 {"mypack:purity":40} read mypack:purity
    /qualia rule outcome item minecraft:raw_iron 1 score 0.72 read mypack:cut {"type":"qualia:set_quale_from_score","quale":"mypack:cut"}
    /qualia carry run mypack:refine_ore item minecraft:raw_iron[qualia:values={format:1,values:{"mypack:purity":80}}] 1 to item minecraft:iron_ingot 1 read mypack:purity
    /qualia lines item minecraft:raw_iron[qualia:values={format:1,values:{"mypack:purity":90}}] 1
    /execute in minecraft:overworld run qualia lines block 10 64 -3
    /qualia set entity @e[type=minecraft:cow,limit=1,sort=nearest] mypack:vigour 70
    /qualia set entity @s mypack:toughness from_number 12.7
    /qualia get entity @e[type=minecraft:cow,limit=1,sort=nearest] mypack:vigour
    /qualia breed @e[tag=a,limit=1] @e[tag=b,limit=1] @e[tag=calf,limit=1] seed 7
    /qualia spawned @e[type=minecraft:zombie,limit=1,sort=nearest] type natural
    /qualia lines entity @e[type=minecraft:cow,limit=1,sort=nearest]
    /qualia effects @e[type=minecraft:zombie,limit=1,sort=nearest] modifiers
    /qualia effects refresh @e[type=minecraft:zombie,distance=..16]
    /attribute @e[type=minecraft:zombie,limit=1,sort=nearest] minecraft:generic.max_health get

**On the client** (since 0.6.0): `/qualia look list|refused|status|at|recipe <id>`, a client command with no permission needed, reports the look files, the recoloured textures, what each mob's look did in the last frame, and whether this client holds a recipe and where the recipe viewer shows it ([how a quale looks](look-overlays-and-items.md#qualia-look)). It reads only the client; the commands above run on the server.

The command forms of `lines` print text a person reads; a script that needs the text calls `Qualia.lines(stack)` ([scripts](scripts.md)), since a command hands back only a number.
