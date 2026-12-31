---
title: "Heddle Commands"
summary: "Server and client /heddle subcommands for rule evaluation, cues, looks, component description, chunk holds, timing/calibration, and test switches."
kind: reference
status: active
updated: 2026-12-31
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/command/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# Debug and test commands

The tools of whoever makes effects, `/heddle effects`, are in [effect-files.md](effect-files.md).

All under `/heddle`, operator permission (level 2). Each answers in chat, writes the same line to the log as `[heddle] <command> -> <answer>`, and **returns a number** a script can read, so a test needs no chat parsing. KubeJS 7's `server.runCommandSilent` gives nothing back (it is `void`), so a script calls Brigadier itself:

```js
var server = Java.loadClass('net.neoforged.neoforge.server.ServerLifecycleHooks').getCurrentServer()
var n = server.getCommands().getDispatcher().execute('heddle eval condition {"type":"all","conditions":[]}',
    server.createCommandSourceStack().withSuppressedOutput())   // 2
```

The context of an `eval` is built from where the command runs: `level` and `position` from the source (so `execute in …` and `execute positioned …` work), `actor` from the source's player if there is one, `item` from the player's main hand unless `with <item>` gives one (needed on a server with no player).

**Options** (`<options>` below), before the JSON, in any order (0.4.0; 0.3.0's `with` and `score` work as before):

| Option | Adds |
|---|---|
| `with <item>` | the context's item |
| `score <0-1>` | the context's score |
| `seed <n>` | a seeded random source, so a `chance` answers the same each time (0.4.0) |
| `subject <name> item <item>` | a named item subject (0.4.0) |
| `subject <name> fluid <fluid> [<amount>]` | a named fluid subject, 1000 mB unless an amount follows (0.4.0) |
| `subject <name> entity <entity>` | a named entity subject: one entity, through a selector such as `@e[tag=x,limit=1]` (0.4.0) |
| `subject <name> block <x> <y> <z>` | a named live block subject at that position (relative `~` coordinates work); its chunk is never loaded, so in an unloaded chunk it reads as missing (0.5.0) |

`subject` repeats, one per name; any option given twice keeps the last. The options and the JSON are one argument parsed by Heddle, so since 0.4.0 the chat box no longer completes `with <item>` or `score` as 0.3.0's did; the 0.3.0 forms still run. The JSON is whatever follows the last option (an object, a list, or a bare number). A fluid's amount is read only when more input follows it: in `eval quantity subject g fluid minecraft:water 5` the 5 is the rule.

| Command | Answer | Returns |
|---|---|---|
| `/heddle eval condition <options> <json>` | `yes` or `no: <reason>`, then ` (asks: <the rule in plain words>)`; or `error: <path: message>` | 2 yes, 1 no, 0 error |
| `/heddle eval quantity <options> <json>` | the number, then the quantity in plain words | the number rounded to a whole one (0 also on error: read the log) |
| `/heddle eval outcome <options> <json>` | `ran; outputs [...]; named [...]`: the outputs after it ran, the `with` item (if any) as the positional one, and every item and fluid subject as a named slot of its name | 1 + the item count of the positional and the named item outputs (named fluid slots don't count); 0 on error |
| `/heddle types [condition\|quantity\|outcome]` | every registered type with its source (`java`, or a later source), the generation, the sources and the number of mergers | the number of types listed |
| `/heddle merge <item a> <item b>` | `joined: <patch>`, or `refused: <component>: <reason>` | 2 joined, 1 refused |
| `/heddle made <process> with <item>` | posts a made notice with the item as its one output; the outputs after the listeners | the outputs' item count |
| `/heddle sync` | the sync channels and the last round sent | the number of channels |
| `/heddle holds` | the first 40 [chunk holds](chunk-holds.md) in line order, held or frozen and by which cap, and how many chunks tick for all of them | how many are held |
| `/heddle medium emit <fluid> <amount> [simulate]` | offers `<amount>` mB of the fluid to the [medium](medium.md) at the source's position: `accepted <a>, vented <v>` and the engine | `a` (0 on error) |
| `/heddle medium read` | the stacks at the source's position, and `stored` or `default` | their total amount |
| `/heddle medium simulating` | `yes` or `no` | 1 or 0 |
| `/heddle medium engine` | the engine that answers (its ID and `java` or `script`), or `none` | 2 java, 1 script, 0 none |

- `<item>` is vanilla's item argument, components included: `minecraft:stone[custom_data={a:1}]`.
- `<json>` is the rest of the line.
- `<fluid>` is a fluid ID (`minecraft:water`); the medium commands answer at the position the command runs from, so `execute positioned <x> <y> <z> run heddle medium ...` picks the cell.
- `/heddle types` lists script types under the source `kubejs` ([scripts](scripts-rules.md)).

Examples:

    /heddle eval condition {"type":"compare","left":2,"op":">","right":1}
    /heddle eval quantity score 0.5 {"type":"curve","input":{"type":"score"},"points":[[0,0],[1,100]]}
    /heddle eval outcome with minecraft:stone []
    /heddle eval quantity subject gas_a fluid minecraft:water 500 {"type":"qualia:quale","quale":"mypack:pressure","subject":"gas_a"}
    /heddle eval condition seed 7 {"type":"chance","probability":0.5}
    /heddle eval condition {"type":"predicate","predicate":{"condition":"minecraft:weather_check","raining":true}}
    /heddle eval condition subject b block ~ ~-1 ~ {"type":"predicate","subject":"b","predicate":{"condition":"minecraft:block_state_property","block":"minecraft:grass_block"}}
    /heddle eval outcome subject offspring item minecraft:dirt {"type":"if","condition":{"type":"chance","probability":1},"then":[],"subject":"offspring"}
    /heddle merge minecraft:stone[custom_data={h:1}] minecraft:stone[custom_data={h:2}]

## Client and test commands under `/heddle`

Since 0.18.0 (B-201) these are all branches of `/heddle`, not roots of their own: the client ones (`cue`, `look`, `describe`, `timing`, `calibrate`) run in your own game, and the test ones (`test`, and `test draw|chip|scene|carve|timed|row`) exist only under the test switch, except `test on|off` itself. NeoForge runs a typed line on the client's tree first and sends it on only when no client branch takes it, and merges both trees for tab completion, so `/heddle eval` (server) and `/heddle cue` (client) sit side by side.

- **`/heddle cue`**, a client command (no permission level): `test [<AARRGGBB>]` shows a test beat cue on the face of the block you look at, `test all [<AARRGGBB>]` on every face of it (since 0.7.1), (0.7.1's temporary `draw [own|shared]` went in 0.7.2: the draw path is the client setting `cue_draw`), `miss` flashes it red, `clear` removes it. Its table is in [client.md](client-cues-and-hud.md), "Looking at a cue".
- **`/heddle timing`**, a client command (no permission level; since 0.9.1, B-138): the timing readout's running figures, whether it is on and where its file is; `reset` starts the figures again. The readout itself is the client setting `timing_readout`: [timing-readout.md](timing-readout.md).
- **`/heddle calibrate`**, a client command for every player (since 0.9.1, B-138): `sound` and `sight` run a calibration round that sets `sound_lead_ms` or `cue_lead_ms`, `stop` ends one, `reset` puts both back to 0, and with no word it shows the leads and `judge_centre_ms`: [timing-readout.md](timing-readout.md), "Calibration".
- **`/heddle test`** (since 0.14.0, B-183), registered in every launch: with no word (permission level 2) it says whether Heddle's test switch is on in this launch and at the next; `on` and `off` (permission level 4: the single-player host with cheats on, a server's console) write `local/heddle-test.json` in the game's folder for the next launch (the test commands, the test block and the test kinds are made at launch, so it says when to restart). `-Dheddle.test=true` turns the switch on whatever the file says, and of the two only it lets fake players begin activities (the server setting `allow_fake_players` does too: [activities](activities.md)).
- **`/heddle test timed`**, registered only with the test switch on (`-Dheddle.test=true`, or `/heddle test on` and a restart): starts and stops the test timed input; what to look at is in [testing.md](testing.md#5-what-no-test-shows).
