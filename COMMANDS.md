# Commands

<!-- Written by `node tools/commands.js` from visualizer/commands.json. Edit the JSON, not this file. -->

Every command the pack has built for itself: the systems suite (Heddle, Qualia, Knack, Stint, Lode, Trellis, Tendon), and the pack's KubeJS scripts. The same list is the Commands tab of the visualizer (search, copy). Other mods' commands are not here.

**Reading the last column.** `client` runs in your own game (no permission needed); the rest run on the server. `anyone` needs no rights; `op 2` is an operator (cheats on in single player); `op 4` is the owner or the console. A *test switch* means the command exists only when that switch is on at launch:

| Switch | How to turn it on | Gates |
|---|---|---|
| Heddle test switch | `/heddle test on`, then restart the game (or the Java argument `-Dheddle.test=true`). Also turns on Stint's test side. | the draw, chip, scene, carve and timed commands, and Stint's and Anneal's `test` branches |
| Stint test switch | `-Dstint.test=true`, or Heddle's switch above. | `/stint test ...` |
| Qualia test switch | `-Dqualia.test=true` (Java argument only). | `/qualia test row` and the test qualia |
| Knack test switch | `-Dknack.test=true` (Java argument only). | `/knack test row`, the test behaviours, a test knack, and stand-in players counted as real |
| Lode test switch | `-Dlode.test=true` (Java argument only). | `/lode test ...` and the test ores |
| Cantrip test switch | `-Dcantrip.test=true` (Java argument only). | `/cantrip test row`, the test staff and the test slice |
| Trellis test switch | `-Dtrellis.test=true` (Java argument only). | `/trellis test ...`, used by the headless tests |
| Haft and Helm test switch | `-Dhaftandhelm.test=true` (Java argument only). | `/haftandhelm test ...`, the nine test tools, three test garments and the test bench |
| Effluvia test switch | `-Deffluvia.test=true` (Java argument only). | `/effluvia test ...`, three test clouds, a collector with its filters and a block that throws, used by the headless tests |
| Cotter test switch | `-Dcotter.test=true` (Java argument only). | `/cotter test row` and its test data, in which milk is a gas |
| Instinct test switch | `-Dinstinct.test=true` (Java argument only). | `/instinct test ...` and the minds of its three test creatures (husk, cow, villager) |
| Far-trees probe switch | `-Dfaetouched.fixes.unium_dt_preview.probe=true` (Java argument only). | `/fttrees parity ...`, used by the headless far-trees test |

## Everyday, while playing

What you use in a normal session. No operator rights, no test switch.

| Command | What it does | Needs |
|---|---|---|
| `/heddle calibrate` | Shows your sound and sight leads and the judge centre. | client, anyone |
| `/heddle calibrate sound\|sight` | Runs a calibration round that sets `sound_lead_ms` or `cue_lead_ms`. Example: `/heddle calibrate sound` | client, anyone |
| `/heddle calibrate stop\|reset` | `stop` ends a round; `reset` puts both leads back to 0. | client, anyone |
| `/heddle timing [reset]` | The timing readout's running figures and where its file is; `reset` starts them again. | client, anyone |
| `/heddle look` | Shows the carving view settings. | client, anyone |
| `/heddle look outline\|guide\|layer\|draw\|wireframe\|edges <word>` | Sets one carving view setting (chip outline, guide mode, x-ray layer, body draw, guide wireframe on/off, wireframe edges); the chat box suggests the words. Example: `/heddle look wireframe on` | client, anyone |
| `/heddle look alpha <0.1-1>` | How see-through the x-ray guide is. Example: `/heddle look alpha 0.5` | client, anyone |
| `/knack list` | The loaded knacks and tool types, refused files and warnings. | anyone |
| `/knack held [<player>]` | The tool type and knacks on your main-hand stack (another player: operator). | anyone |
| `/knack state [<player>]` | Your running knacks, cooldowns and data (another player: operator). | anyone |
| `/knack end <knack>` | Ends your own run of a knack, as a right-click on its tool would; works when the tool is gone. | anyone |

## Turn the test tools on

Most `test` commands exist only when a mod's test switch is on at launch. Heddle's can be set from the game; the others are Java arguments in Prism. The switches are listed above.

| Command | What it does | Needs |
|---|---|---|
| `/heddle test` | Says whether Heddle's test switch is on in this launch and at the next. | op 2 |
| `/heddle test on\|off` | Writes the switch for the next launch (`local/heddle-test.json`); restart the game for it to take effect. Example: `/heddle test on` | op 4 |

## Check Heddle

The `/heddle` probes answer in chat, log the same line, and return a number a script can read. Full tables: suite/heddle/docs/commands.md.

| Command | What it does | Needs |
|---|---|---|
| `/heddle eval condition\|quantity\|outcome [with <item>] [score <0-1>] [seed <n>] [subject <name> item\|fluid\|entity\|block ...] <json>` | Runs one rule from JSON and says the answer (yes/no, the number, or the outputs). Example: `/heddle eval condition {"type":"chance","probability":0.5}` | op 2 |
| `/heddle types [condition\|quantity\|outcome]` | Every registered rule type, with its source. | op 2 |
| `/heddle merge <item a> <item b>` | Joins two stacks' components through Heddle's mergers: joined or refused. | op 2 |
| `/heddle made <process> with <item>` | Posts a made notice with the item as its one output, and shows the outputs after the listeners. | op 2 |
| `/heddle sync` | The sync channels and the last round sent. | op 2 |
| `/heddle holds` | The places kept loaded with nobody near, the first 40 in line order: held or frozen, by which cap, and how many chunks tick for all of them. | op 2 |
| `/heddle medium emit <fluid> <amount> [simulate]` | Offers a fluid to the medium at the command's position. | op 2 |
| `/heddle medium read\|simulating\|engine` | The stacks at the position, whether it simulates, and which engine answers. | op 2 |
| `/heddle describe` | Prints the described lines of the item in your main hand. | client, anyone |
| `/heddle effects preview <effect> [<gem> [<wood>]]` | Shows a layered effect over and over, six blocks ahead, in two colours of six hex digits; a saved file plays at once, with what it costs above the hotbar. Example: `/heddle effects preview heddle:example_bolt` | client, anyone |
| `/heddle effects stop` | Ends the effect preview. | client, anyone |
| `/heddle effects list` | The layered effects there are, with their moments. | client, anyone |
| `/heddle effects cost <effect>` | What each moment of a layered effect costs at its most. Example: `/heddle effects cost heddle:example_bolt` | client, anyone |
| `/heddle effects live on\|off` | Reads saved effect files at once, or only at a resource reload. | client, anyone |
| `/heddle cue test [all] [<AARRGGBB>]` | Shows a test beat cue on the face you look at (`all`: every face). | client, anyone |
| `/heddle cue miss\|clear` | `miss` flashes the cue red; `clear` removes it. | client, anyone |

## Draw, carve and timing tests (Heddle test switch on)

The author's in-game checks of Heddle's drawing, carving and timed input. They exist only with the Heddle test switch on. Steps: suite/heddle/docs/testing.md.

| Command | What it does | Needs |
|---|---|---|
| `/heddle test draw here\|trace\|entity\|geo\|effect` | Places a test scene on this client only (a drive, a trace, an entity, geometry, an effect). | client, test switch: heddle, anyone |
| `/heddle test draw point [colour\|photon]` | Draws a point (or a coloured or photon one) where you look. | client, test switch: heddle, anyone |
| `/heddle test draw beam` | Draws a beam. | client, test switch: heddle, anyone |
| `/heddle test draw line [colour]` | Draws a line. | client, test switch: heddle, anyone |
| `/heddle test draw timed [colour\|stop]` | Starts or stops the timed test drawing. | client, test switch: heddle, anyone |
| `/heddle test draw hooks [on\|off]` | Shows or sets the draw hooks. | client, test switch: heddle, anyone |
| `/heddle test draw pick` | Turns pick reports in chat on or off. | client, test switch: heddle, anyone |
| `/heddle test draw hud [on\|off]` | The HUD row's test bar (off until asked for). | client, test switch: heddle, anyone |
| `/heddle test draw dark` | Strips that darken the block face you look at, beside a plain tint. | client, test switch: heddle, anyone |
| `/heddle test draw text` | Words on the block face you look at, on nothing above it, and as labels in the air in front of it. | client, test switch: heddle, anyone |
| `/heddle test draw front [nine] [usual]` | A small ring of items ahead of you, drawn in front of the world; usual draws it among the blocks, nine is the larger one for the cost. | client, test switch: heddle, anyone |
| `/heddle test draw front tint [half\|usual]` | The same small ring under a blue tint, in front of the world; half at half its alpha, usual among the blocks. | client, test switch: heddle, anyone |
| `/heddle test draw geo tint` | The GeckoLib prop of draw geo under the same blue tint. | client, test switch: heddle, anyone |
| `/heddle test draw front cost` | What scenes in front, and scenes among the blocks, took in the last frames. | client, test switch: heddle, anyone |
| `/heddle test draw faces [near\|facing\|all]` | Outlines the faces of the blocks like the one you look at; the word picks which edges. | client, test switch: heddle, anyone |
| `/heddle test draw faces grid [near\|facing\|all]` | The same outline drawn as a grid. | client, test switch: heddle, anyone |
| `/heddle test draw faces over` | The same outline with a test spike, ribbon and block outline on it, which must lie over its lines. | client, test switch: heddle, anyone |
| `/heddle test draw faces off` | Takes the face outline away. | client, test switch: heddle, anyone |
| `/heddle test draw clear` | Clears every test scene. | client, test switch: heddle, anyone |
| `/heddle test chip [<1-3>\|plane]` | Shows or sets the carving test chip size. | client, test switch: heddle, anyone |
| `/heddle test scene here\|trace\|entity\|effect [<effect> [<ticks>]]\|clear` | The same test scenes sent to every player watching, so two players can compare; `effect <effect>` plays any effect on the face you look at, by the way a spell's goes. | test switch: heddle, op 2 |
| `/heddle test carve here\|ride [block\|log [rough]]` | Places the carving test workpiece here (or one you can ride) as a block or a log, rough or smooth. | test switch: heddle, op 2 |
| `/heddle test carve block\|reset\|clear\|status` | Places the walkable carved test block; resets, clears, or reports the carving round. | test switch: heddle, op 2 |
| `/heddle test timed start [<beats>]` | Starts the test timed input. | test switch: heddle, op 2 |
| `/heddle test timed stop` | Stops it. | test switch: heddle, op 2 |

## Check Qualia

Every `/qualia` command answers in chat, logs, and returns a number. A carrier is `item <item> <count>`, `fluid <fluid> <amount> <values>` or `entity <target>`. Full tables: suite/qualia/docs/commands.md.

| Command | What it does | Needs |
|---|---|---|
| `/qualia list` | Every declared quale: shape, default, carriers. | op 2 |
| `/qualia refused` | Quale files refused at the last load, with the reason. | op 2 |
| `/qualia check <name> <json>` | Runs the loader's checks on a definition given as text; declares nothing. | op 2 |
| `/qualia get <carrier> <quale>` | The value, and whether it is stored or the default. Example: `/qualia get item minecraft:raw_iron 1 mypack:purity` | op 2 |
| `/qualia set <carrier> <quale> <value> [<mode>]` | Writes a value on a carrier and shows the result. Example: `/qualia set item minecraft:raw_iron 1 mypack:purity 70` | op 2 |
| `/qualia set <carrier> <quale> from_number <n>` | Writes any number, landed by the quale's shape. | op 2 |
| `/qualia probe <carrier> <quale> <test> <value>` | Asks a quale test (`at_least`, `at_most`, `exactly`, `has`, `lacks`): yes or no with the reason. | op 2 |
| `/qualia merge <carrier a> <carrier b> [read <quale>]` | Joins two carriers through Heddle's mergers; `read` gives the stored number after. | op 2 |
| `/qualia rule quantity\|condition <carrier> [score <0-1>] <json>` | Runs a Heddle quantity or condition with the carrier in the context. | op 2 |
| `/qualia rule outcome <carrier> [score <0-1>] read <quale> <json>` | Runs a Heddle outcome with the carrier as its one output and reads the quale after. | op 2 |
| `/qualia breed <parent a> <parent b> <child> [seed <n>]` | Runs the breeding rules for the child's type by hand. | op 2 |
| `/qualia spawned <entity> [type <spawn type>] [seed <n>]` | Runs the spawn rules for the entity by hand. | op 2 |
| `/qualia breeding\|spawn list\|refused\|check [<name> <json>]` | Lists the loaded breeding or spawn rules, the refused files, or checks a file given as text. | op 2 |
| `/qualia effect list\|refused\|check [<name> <json>]` | The same three for effect files. | op 2 |
| `/qualia effects <target> [modifiers\|effects\|particles]` | What Qualia holds on an entity. | op 2 |
| `/qualia effects refresh <targets>` | Brings each entity up to date now. | op 2 |
| `/qualia effects reload` | Runs the reload pass by hand over every loaded living entity. | op 2 |
| `/qualia carry list\|refused\|check [<name> <json>]` | The same three for carry rules. | op 2 |
| `/qualia carry run <target> <carrier> to <carrier> read <quale>` | Posts Heddle's made notice and shows the output carrier after the listeners. | op 2 |
| `/qualia carry channel` | How many carry files would be sent to clients now. | op 2 |
| `/qualia ingredient check <item> <json>` | Tests a `qualia:quale` ingredient given as text on an item. | op 2 |
| `/qualia recipe index [network]` | Builds the recipe viewer's index and gives its summary. | op 2 |
| `/qualia recipe demands <recipe> [network]` | One recipe's demands as the index finds them. | op 2 |
| `/qualia test row describer\|gas\|effect-follows\|conversion-keeps\|inline-tag\|placed\|placed-pushed\|placed-carried\|placed-saved\|placed-cost` | Runs one of Qualia's rows on a bare server: its lines through Heddle, a gas in a tank and in a rule, a mob's attack following a quale, a drowned as tough as the zombie was, a tag named in a file's own predicate, or what a placed block keeps: broken, pushed by a piston, carried by a mod, saved, and what that costs. | test switch: qualia, op 2 |
| `/qualia lines <carrier>` | The lines Qualia draws for a carrier, as text. | op 2 |
| `/qualia lines item\|fluid\|entity\|block ...` | The same for an item, fluid, entity or a block's tanks. | op 2 |
| `/qualia sync [client]` | The definitions sent to clients; `client`: how many this game received. | op 2 |
| `/qualia look list\|refused\|status\|at` | On the client: the definitions it holds, the refused ones, a status line, and the values at what you look at. | client, anyone |
| `/qualia look recipe <recipe>` | The Qualia demands the client sees for a recipe. | client, anyone |

## Run knacks (operator)

Confer, remove and end knacks on a player. The open ones (list, held, state, end) are above.

| Command | What it does | Needs |
|---|---|---|
| `/knack grant <player> <knack> [<slot>]` | Puts the knack on the player's main-hand stack. | op 2 |
| `/knack remove <player> <slot>` | Takes the slot's conferred knack off the main-hand stack. | op 2 |
| `/knack stop <player> <knack>` | Ends the player's run of that knack. | op 2 |
| `/knack cooldown <player> <knack> clear` | Clears the player's cooldown of that knack. | op 2 |
| `/knack test row <name>` | Runs one of Knack's own test rows. | test switch: knack, op 2 |

## Cantrip: staves and spells

A staff set up and looked at by command.

| Command | What it does | Needs |
|---|---|---|
| `/cantrip staff [<player>]` | Your staff face by face: its parts, what each gem and glyph is, every number of each spell, and the charges spent (another player: operator). | anyone |
| `/cantrip target` | The creature you look at: its Kind, Types and Species, its resistances now, its break meter and its statuses. | anyone |
| `/cantrip last` | What your last press came to on the server: cast, kept or why not, its hits and the time it took. | anyone |
| `/cantrip timing [reset]` | How long your last 50 casts took to show, to be answered and to hurt, in milliseconds. | client, anyone |
| `/cantrip budget [reset]` | What the magic engine's guards dropped in this level, and its largest hit; reset counts from nothing again. | op 2 |
| `/cantrip attune` | The staff in your main hand becomes yours: only it casts. | op 2 |
| `/cantrip set frame\|wood\|enchantment <id>\|none` | Changes that part of the staff in your main hand. Example: `/cantrip set frame none` | op 2 |
| `/cantrip set glyph\|gem <face 1-4> <id>\|none` | Sets a glyph, or the cut gem of a spell, on a face of the held staff. Example: `/cantrip set gem 4 none` | op 2 |
| `/cantrip charges full\|empty` | Fills or empties your attuned staff. | op 2 |
| `/cantrip gem <spell>` | Gives you a gem cut into that spell. | op 2 |
| `/cantrip learn <spell>\|all` | You know that cut, or every cut: a raw gem can then be cut into it on a cutting block. Example: `/cantrip learn all` | op 2 |
| `/cantrip forget <spell>\|all` | You no longer know that cut, or any. Example: `/cantrip forget all` | op 2 |
| `/cantrip test pens` | In the test world: four pens of test creatures and you on the lane above them, in survival. | op 2 |
| `/cantrip test pens again\|clear` | Fills the pens anew, or empties them and gives your game mode back. Example: `/cantrip test pens clear` | op 2 |
| `/cantrip test staff <1-2>` | In the test world: a ready staff in your hand, yours and full; the second has other glyphs and the summons. Example: `/cantrip test staff 1` | op 2 |
| `/cantrip test workshop` | In the test world: two staff stands on the lane, a ready staff on each, the left one yours, with an attuning stone, a cutting block with raw gems and a reading stand beside them; more raw gems, test curios and the spellbook in your bag. | op 2 |
| `/cantrip test row <name>` | Runs one of Cantrip's server test rows. | test switch: cantrip, op 2 |

## Make a stave pattern

The pattern editor: a block you shape a stave in. Save, load and remove work on the editor nearest you. Its keys are under Controls, "Stint: pattern editor".

| Command | What it does | Needs |
|---|---|---|
| `/stint pattern place [log]` | An editor two blocks in front of you, empty, or a whole log to carve from. | op 4 |
| `/stint pattern save [<name>] [overwrite]` | Saves the pattern as a file of the pack, known at once. With no name, under the one it has; `overwrite` replaces another pattern. Example: `/stint pattern save ember` | op 4 |
| `/stint pattern load <name>` | Opens a saved pattern in the editor; undo takes it back. Example: `/stint pattern load ember` | op 4 |
| `/stint pattern list` | The patterns there are. | op 4 |
| `/stint pattern remove [discard]` | Takes the editor away; `discard` throws away unsaved changes. | op 4 |

## Check Instinct

What a creature with a mind thinks, and what the minds cost. Full page: suite/instinct/docs/in-the-game.md.

| Command | What it does | Needs |
|---|---|---|
| `/instinct info <creature>` | Its state and since when, what holds, what it does, and its last changes in words. Example: `/instinct info @n[type=minecraft:husk]` | op 2 |
| `/instinct log <creature>` | Begins that creature's log in `logs/instinct/`; given again, ends it. `node tools/instinct.js replay` and `ask` read it. | op 2 |
| `/instinct tell <creature> <word> [true\|false]` | Tells a creature a word its file listens for, or takes it back. | op 2 |
| `/instinct call <creature> [true\|false]` | You are its caller, for a file that comes when called; or nobody is. | op 2 |
| `/instinct groups <true\|false>` | Whether creatures with a group file hunt together, until the server stops: to see what the group changes, or costs. | op 2 |
| `/instinct rise <creature>` | It comes up out of the ground where it stands, as a hound that a Leshy howls for: to look at that, and at a clip or an effect for it. Only out of solid blocks. Example: `/instinct rise @n[type=faetouched:hound]` | op 2 |
| `/instinct guard set <creature>` | Makes a creature the guardian of its area: while it lives nobody may build, break or work anything there. Page: suite/instinct/docs/guardians.md. Example: `/instinct guard set @n[type=faetouched:leshy]` | op 2 |
| `/instinct guard free [all]` | Frees the guarded land you stand in, for good; with all, every one of this world. The creatures live on. | op 2 |
| `/instinct guard edge` | What your own game knows of guarded land near you, how far its edge is, and how many motes it showed there. | client, anyone |
| `/instinct guard judge <file>` | Whether a guardian of that file would do right here, and everything that is against it; changes nothing. Page: suite/instinct/docs/places.md. Example: `/instinct guard judge faetouched:leshy` | op 2 |
| `/instinct guard place <file>` | The same, and puts a guardian here if nothing is against it. Example: `/instinct guard place faetouched:leshy` | op 2 |
| `/instinct guard list` | Every guardian of this world, where its land is, and how many places wait for one. | op 2 |
| `/instinct show` | The debug view: which layers are on, and how many creatures are pinned. F7 pins the creature you look at, and F8 stops to look back at the last 30 seconds. Page: suite/instinct/docs/debug-view.md. | op 2 |
| `/instinct show mind\|choices\|senses\|pack\|route\|search\|ground` | Switches a layer of the debug view on or off, for you alone; your own game remembers it. | op 2 |
| `/instinct show near` | A short label over every creature with a mind near you, on or off. | op 2 |
| `/instinct show off` | Lets go of every pinned creature and takes the labels away. | op 2 |
| `/instinct show pin <creature>` | Pins a creature for the debug view, or lets go of it, as F7 does. | op 2 |
| `/instinct show cost` | What looking on took of the server's ticks, how much was sent, and what drawing it and keeping the last 30 seconds take of your own game. | op 2 |
| `/instinct cost` | What all minds took of the server's time in the last ten seconds, how many look for a way, and how much land is kept for it. | op 2 |
| `/instinct test hunt\|sense\|own-goals\|told\|unload\|files\|fault\|ride\|far\|log\|death\|no-way\|back\|fell\|baby\|fresh\|world\|stroll\|called\|pack\|pack-lost\|pack-alone\|cost\|way-blocks\|way-kept\|way-edge\|way-crowd` | Runs one of Instinct's server rows with stand-in players on a bare server. | test switch: instinct, op 2 |
| `/instinct test way-cost` | Measures way-finding on a bare server, a figure to a line in the log (a minute). Page: suite/instinct/docs/way-finding-cost.md. | test switch: instinct, op 2 |
| `/instinct test real-places <file> <places>` | Has the land of so many places of a guardian file made, and logs what is against each; puts no guardian anywhere. Page: suite/instinct/docs/places.md. | test switch: instinct, op 2 |

## Check Stint and Lode

Stint's records and Lode's veins. The `test` branches need their test switch.

| Command | What it does | Needs |
|---|---|---|
| `/stint inspect\|reset\|complete\|prune <pos>` | Shows, releases, completes or removes the stint record at a block. | op 2 |
| `/stint inspect\|reset\|complete\|prune entity <entity>` | The same for an entity's record. | op 2 |
| `/stint prune unloadable` | Removes every record whose target can no longer load. | op 2 |
| `/stint client` | What this client holds: each record, its holders and steps, and what a pattern editor near you is doing. | client, anyone |
| `/stint test bulk <n>` | Makes `n` records for the load test. | test switch: stint, op 2 |
| `/stint test save\|clear_bulk\|reload\|restart` | Saves, clears the bulk records, reads the data again, or restarts the engine on its saved records. | test switch: stint, op 2 |
| `/stint test row <name>` | Runs one carving or tracing test row. | test switch: stint, op 2 |
| `/stint test carve` | Sets up the author's carving check. | test switch: stint, op 2 |
| `/stint test pattern <id>` | A whole log two blocks tall in front of you, to carve a saved pattern out of. In survival only. | test switch: stint, op 2 |
| `/stint golem on\|off` | Switches golems on or off in this world, and writes it into Stint's server config. | op 2 |
| `/stint golem setup` | A place to try a golem in front of you: a fletching table, a chest with parts and a hearth, and what you need in your bag. | op 2 |
| `/stint golem look` | What the nearest golem says, holds and has played. | op 2 |
| `/stint golem test row <name>` | Runs one of the golems' test rows. | test switch: stint, op 2 |
| `/lode stats` | What Lode's generator has done: chunks, veins, failed searches, timings. | op 2 |
| `/lode rod [<file>]` | Lode's rod report for a vein file. | op 2 |
| `/lode here` | The veins in the chunk you stand in. | op 2 |
| `/lode test run\|check <key>\|rod <key>` | Runs Lode's server test rows on its test ores. | test switch: lode, op 2 |

## Check Haft and Helm

What wears tools made of parts, and how worn the held one is. Full page: suite/haftandhelm/docs/item-class.md.

| Command | What it does | Needs |
|---|---|---|
| `/haftandhelm list` | The parts, tools, pieces, traits, builds, mends and causes loaded, and each refused file with its reason. | anyone |
| `/haftandhelm held` | Each part of the held tool or garment, its state, its wear, the metal it has lost and its marks, and the pieces it is made of with their traits. | anyone |
| `/haftandhelm wear <part> <amount>` | Wears that part of the held tool; below 0 mends it. | op 2 |
| `/haftandhelm kit` | Gives the three test tools of parts, a pickaxe that is nearly worn out, and what mends them. | op 2 |
| `/haftandhelm kit pieces` | Gives what the test tools are put together from, a mending bench, and what takes them apart. | op 2 |
| `/haftandhelm kit armour` | Gives a sound test doublet, one that is nearly worn out, a cap, and what they are put together from and mended with. | op 2 |
| `/haftandhelm kit cloth` | Gives a test doublet lined with a fine dyed cloth, linings of other cloths and dyes, and what to change them with. | op 2 |
| `/haftandhelm kit graded` | Gives a test sword and a test pickaxe each of a poor, a middling and two fine pieces of metal, to feel what a smith's grades do. | op 2 |
| `/haftandhelm test <row>` | Runs one of the server rows with a test tool and prints whether it held. | test switch: haftandhelm, op 2 |

## Check Effluvia

The mod that runs the pack's gases. Its test commands need its test switch.

| Command | What it does | Needs |
|---|---|---|
| `/effluvia data` | What Effluvia read from the data packs, and each file it left out with why. | op 2 |
| `/effluvia rig all\|solo\|density\|side\|permeable\|reactions\|blasts` | Builds glass test chambers 3 blocks east of you, in place of what stands there: each gas, pair or reaction, asleep until you break its red block. The next build takes it away. `all` is too big for one build in the pack; the answer says so. | op 2 |
| `/effluvia rig gas <gas>` | Every test chamber that has this gas. Example: `/effluvia rig gas faetouched:rime` | op 2 |
| `/effluvia rig rule <reaction>` | The test chamber of one reaction. Example: `/effluvia rig rule faetouched:freezing` | op 2 |
| `/effluvia rig clear [force]` | Takes away the last rig built in this dimension. `force` empties its box even if the rig is gone. | op 2 |
| `/effluvia put <gas> <layers>` | Puts 1 to 48 layers of a gas 3 blocks above you. Example: `/effluvia put faetouched:steam 8` | op 2 |
| `/effluvia test cloud\|wakes\|liquid\|blast\|cells\|blocks\|ticks\|bleach\|bursts\|conditions\|making\|throwing\|runs\|hands\|inside\|collector\|filter\|mask\|lamp\|sensor\|giving\|pocket\|values\|chain\|keep\|between\|medium\|api\|fan\|rig\|data\|tablecost\|save\|reload` | Runs one of Effluvia's server test rows. `reload` reads what `save` left, after a restart. | test switch: effluvia, op 2 |
| `/effluvia test cost <block>` | Times 1,000 moves and 1,000 layer changes of a cloud block. | test switch: effluvia, op 2 |
| `/effluvia test ticktime <ticks> <command>` | Times all listeners of a server tick together, without gas and with what a gas command puts at 36 spots of a glass box. | test switch: effluvia, op 2 |

## Anneal: smithing by colour

The forge hearth and the smith's anvil, with one test blade.

| Command | What it does | Needs |
|---|---|---|
| `/anneal setup` | A bloomery, a burning hearth, a trough of water and an anvil ahead of you; a hammer, 4 raw lumps, 8 blanks, raw iron, charcoal, coal and flint and steel in your pack; and survival mode. | op 2 |
| `/anneal piece <work> [<degrees>]` | A piece of that work in your pack, at that heat or cold. Example: `/anneal piece anneal:plain_blade 1080` | op 2 |
| `/anneal look` | What the server makes of the station you look at, or the piece you hold: heat, colour, blows, cracks, burning. | op 2 |
| `/annealc look` | The same line as `/anneal look`, worked out by your own game: the two should agree. | client, anyone |

## Hand and Hearth: stations

Blocks worked by hand and left to go on alone. Being built: the layered stack, the slotted surface and the vessel are there, with placeholders to try them.

| Command | What it does | Needs |
|---|---|---|
| `/handandhearth list` | The stations and processes the server holds, how many files it left out, and what runs where. | op 2 |
| `/handandhearth look` | Of each thing on the station you look at: what it is, its stage and how far along it is; and what its pools hold. | op 2 |
| `/handandhearth trial` | Sets three racks before you, one with a finished hide and one whose hide soon cracks, and hands you hides, string and shears. | op 2 |
| `/handandhearth trial surface` | Sets a table before you with beef that wants salt, and beside it a rack whose bricks one click sends over, and hands you beef, sugar, honey and clay. | op 2 |
| `/handandhearth trial vessel` | Sets two pots before you, one shut over potatoes that are nearly done, and hands you potatoes, carrots, ice, coal and buckets. | op 2 |
| `/handandhearth trial site` | Sets a wheel before you with wool on it to spin, and a clam in water beside it whose crystals are done in about ten seconds, and hands you wool. | op 2 |

## Nock: bows and arrows

The tillering stick with ready-made bows, a longbow to shoot, and arrows put together on a fletching table.

| Command | What it does | Needs |
|---|---|---|
| `/nock setup` | A tillering stick two blocks ahead with a rough bow on it, and a drawknife and a second rough bow in your pack. | op 2 |
| `/nock setup tillered` | A tillering stick two blocks ahead with a tillered bow on it, and three bowstrings and a second tillered bow in your pack. | op 2 |
| `/nock setup unstrung` | A tillering stick two blocks ahead with an unstrung longbow on it, and three bowstrings, arrows and a longbow with one shot left in your pack. A string gives way in survival mode only. | op 2 |
| `/nock setup stave` | Three bow staves and a drawknife in your pack. Set a stave on the ground and use the knife on it, in survival mode. | op 2 |
| `/nock setup arrows` | A fletching table two blocks ahead, and the parts of eight sheaves of arrows and a longbow in your pack. | op 2 |
| `/nock bow` | A rough bow in your pack. | op 2 |
| `/nock longbow <weight> <trueness>` | A longbow with that shot: weight 0.1 to 2, trueness 0 to 1. Example: `/nock longbow 1.15 0.9` | op 2 |
| `/nock look` | What the server makes of the nearest tillering stick, or the bow you hold: its limbs, its notch, how deep it can be drawn, its weight and trueness; of a longbow, what its shot does. | op 2 |
| `/nock arrows` | What the server holds of the nearest arrow being made: how far each part is off, and the taps so far. | op 2 |
| `/nockc look` | The same line as `/nock look`, worked out by your own game: the two should agree. | client, anyone |
| `/nockc arrows` | Every arrow being made that your own game knows: how far each part is off, and how far it is drawn. | client, anyone |

## Pollard: felling by the lean

Read how a Dynamic Trees tree leans, and fell it. Look at any part of the tree.

| Command | What it does | Needs |
|---|---|---|
| `/pollard tree [<x> <y> <z>]` | The tree there: its species, foot, thickness, straight height, and how far and which way it leans. | op 2 |
| `/pollard fell lean\|away\|north\|east\|south\|west [<x> <y> <z>]` | Fells the tree the way it leans, away from you, or to one side. The branches it falls on break into sticks. Example: `/pollard fell lean` | op 2 |

## Dwindle: truly small

Become truly small, a thirty-second as large, and big again, and change how a small body moves while you walk about. Every number changed is kept in config/dwindle-server.toml.

| Command | What it does | Needs |
|---|---|---|
| `/dwindle [<players>]` | Makes you, or them, small: a thirty-second, unless the number `tiny_size` says otherwise. | op 2 |
| `/dwindle grow` | Big again, as the Home key does. With no room where you are, you come out where there was some. | anyone |
| `/dwindle grow <players>` | Makes others big again. | op 2 |
| `/dwindle size <players> <size>` | A size of their own, from 0.03 to 1. Example: `/dwindle size @s 0.125` | op 2 |
| `/dwindle house` | Makes you small and sets a little house of tiny blocks down before you, with small furniture to use. Needs two blocks of open level ground. A large hand that breaks the house carries it off as one item, with what lies in its chests. | op 2 |
| `/dwindle house away` | Takes the tiny blocks near you away, and makes you big. | op 2 |
| `/dwindle try` | Lists every number: as it is, as shipped, and what is allowed. | op 2 |
| `/dwindle try <number>` | Shows one number. There are `tiny_size`, `walk`, `sprint`, `jump`, `gravity`, `glide`, `fly`, `climb`, `step`, `reach`, `reach_creatures`, `swim`, `hop`, `falls`, `bob`, `near`, `tempo`, `loud` and `pitch`. Example: `/dwindle try walk` | op 2 |
| `/dwindle try <number> <value>\|back` | Changes a number for everybody at once, or sets it back as shipped. Example: `/dwindle try walk 0.18` | op 2 |
| `/dwindle try step <value>\|back` | How high a tiny player walks up without a jump, against a normal player: from 0.02 to 1, shipped 0.0625. At 0.03 a tiny fence stops them. `/dwindle try step back` sets it back as shipped. Example: `/dwindle try step 0.03` | op 2 |
| `/dwindle try stay_tiny_after_death true\|false\|back` | Whether who dies small wakes small. As shipped they wake big. | op 2 |
| `/dwindle try all back` | Every number as shipped. | op 2 |
| `/dwindle look [<player>]` | What the server holds of a body: its size, its box, every factor, the two places it can grow at, and what else changes its size. | op 2 |
| `/dwindle test row <name>` | Runs one of Dwindle's server test rows. | test switch: heddle, op 2 |

## Make a spell's effect

Gobo, the spell editor: Photon's own with a cast's moments and the colours of its gem and wood.

| Command | What it does | Needs |
|---|---|---|
| `/gobo` | Opens the spell editor, or brings it back as it was when you minimised it. | client, anyone |
| `/gobo new <spell>` | A new spell with its six moments ready, written when you save it. Example: `/gobo new mypack:sparks` | client, anyone |
| `/gobo open <spell>` | Opens a spell file, by the ID that a cast names it by. Example: `/gobo open mypack:sparks` | client, anyone |

## Check how creatures stand

Tendon, which fits creatures' legs to the ground and folds their arms out of the way of steps (B-214).

| Command | What it does | Needs |
|---|---|---|
| `/tendon on\|off` | Fits creatures' legs to the ground, or leaves them as they are animated until you restart the game: to compare the two. | client, anyone |
| `/tendon show on\|off` | Draws each fitted leg's bones and footholds (green planted, yellow in the swing, red where the leg is too short), and the arms, blue where one gives way. | client, anyone |
| `/tendon record start\|stop` | Counts how the fitted creatures' feet stand, and writes it to `tendon-records/` in the game folder. | client, anyone |
| `/tendon cost` | The time Tendon takes in a frame, and for how many creatures. | client, anyone |

## Find out why the game stuttered

Snag, the hitch recorder.

| Command | What it does | Needs |
|---|---|---|
| `/snag` | Says how many pictures come late and what holds them up most, shows the last five standstills with their causes, and links to the page with everything (`logs/snag/latest.html`). | client, anyone |
| `/snag costs [<seconds>] [<name>]` | Watches for 30 seconds, or as many as you say, and adds a table to the page: what each mod costs in a frame and in a tick. The name stands above it; the page keeps the last twelve. Example: `/snag costs 60` | client, anyone |
| `/snag on\|off` | Looks for hitches, or stops until you restart the game. | client, anyone |

## Wicket: build on the castle

The castle in which the game begins, as a world to change. Only while the castle is switched on.

| Command | What it does | Needs |
|---|---|---|
| `/wicket castle edit` | Leaves the world you are in and opens the castle as a creative world, "Wicket's Castle". It is made the first time, and opened as you left it after that. | client, anyone |
| `/wicket castle save` | In that world: writes the castle into `config/wicket/castle.zip`. It stands from the castle's next start on. | client, anyone |

## Pack tools

Scripts of the pack itself (KubeJS), and two commands of Faetouched Fixes.

| Command | What it does | Needs |
|---|---|---|
| `/faetouched_factory kit` | Everything for one Bone Works, the first factory: its schematic, its blocks, fillers of each tier, bones, and a motor. Only while `minecraft/local/first-factory.json` exists. | op 2 |
| `/faetouched_flight` | Lists how fast one flies on open wings: the speed, and the most ahead, down and up, each as it is, as shipped, and what is allowed. | op 2 |
| `/faetouched_flight speed\|level\|dive\|climb <blocks a second>` | Changes one of them for everybody at once and for good (it is written into the settings file). `speed` is that of wings holding their height; 25.2 is the game's own. Example: `/faetouched_flight speed 10` | op 2 |
| `/faetouched_flight back` | All four as shipped. | op 2 |
| `/flywheel_helpers` | Says what Flywheel's helper threads (they prepare what Create draws) do in this game: how many there are, and at what priority. | client, anyone |
| `/flywheel_helpers flywheel\|higher\|none` | Changes it until the game closes: as Flywheel has it, at a higher priority (every start), or not used, so the drawing thread does their work. For comparing hitches over new land. Example: `/flywheel_helpers flywheel` | client, anyone |
| `/vein [tin\|deepslate] [<size>]` | Places a test vein directly above you. Example: `/vein deepslate 40` | op 2 |
| `/vein ear [<size>]` | Places a deepslate tin vein above you, marked for the test sequence worked by ear, with spikes and a pickaxe. Example: `/vein ear` | op 2 |
| `/vein ear tin [<size>]` | Places a stone tin vein above you, marked for the test sequence worked by ear: one flaw to find by tapping, one blow. Example: `/vein ear tin` | op 2 |
| `/leshy spawn` | Puts a Leshy eight blocks in front of you, facing you. It hunts any player in survival that it senses (30 blocks, 10 crouching, 5 crouching behind it), within 48 blocks of where it was put. | op 2 |
| `/leshy come\|stay` | The nearest Leshy within 64 blocks comes to you, sprinting from far, jogging nearer and walking the last of it (in survival it hunts you instead); or is calm: it hunts nobody and strolls, until come or auto. | op 2 |
| `/leshy walk\|jog\|sprint` | The nearest Leshy goes to and fro across your view, ten blocks ahead of you, at that pace; a sprint drops to a jog on long stairs and round obstacles. Needs open ground. | op 2 |
| `/leshy jump` | The nearest Leshy makes for the block you look at, at most 48 blocks off, and leaps what is in its way: out of its sprint, or from standing where it has no run-up. /leshy info says how it went, or why it would not. | op 2 |
| `/leshy gore\|grab\|miss` | Shows a move of the nearest Leshy, with an armor stand for the player: it gores at it in its sprint, each time it comes by; or, where it stands, grabs, lifts, carries and throws it; or grabs at nothing. Nothing is hit or held. | op 2 |
| `/leshy course [off]` | Builds a course for its leaps 30 blocks above you, in clear air: a gap six wide between a Leshy and you, and a ledge four high behind you with steps only you fit. Puts you there in survival. With off, takes the course and its Leshys away. | op 2 |
| `/leshy auto` | It does as it likes again: hunts, comes to whom it was called by, or strolls. | op 2 |
| `/leshy alone` | The nearest Leshy calls no hounds as it begins to hunt, until auto. | op 2 |
| `/leshy info` | Prints the nearest Leshy's state, its pace, its speed and turn beside what that pace's clip needs, where the clip came from, and how its last leap went. | op 2 |
| `/leshy hounds [count]` | Puts three placeholder hounds beside the nearest Leshy, or up to eight. | op 2 |
| `/leshy remove` | Removes every Leshy within 64 blocks, and every hound. | op 2 |
| `/sheerie spawn` | Puts a Sheerie eight blocks in front of you and two up. It never goes further than 48 blocks from there, and is not to be seen by day or near lamps. Page: knowledge/world/creatures/sheerie.md. | op 2 |
| `/sheerie kind\|sly\|auto` | The nearest Sheerie within 64 blocks leads the next traveller in survival to a find, or into deep mud; or does as it likes again. It needs both 16 to 48 blocks from it, and night. | op 2 |
| `/sheerie jar` | Catches the nearest Sheerie that shines in the empty glass jar in your hand, from where you stand. Page: knowledge/world/creatures/sheerie-jar.md | op 2 |
| `/sheerie info` | The state of the nearest Sheerie, its colour, and how brightly it shines. | op 2 |
| `/sheerie remove` | Removes every Sheerie within 64 blocks. | op 2 |
| `/fttrees` | Says what Faetouched Fixes has drawn into Unium's distant previews this session: preview chunks painted with Dynamic Trees' trees and the time each took, trees drawn, chunks left to Unium, and where the tree spots came from. Only while the fix unium_dt_preview is on. | op 2 |
| `/structuredev save\|list <structure>` | Saves a Structure Dev structure's pieces to disk, or lists them. | op 2 |
| `/testworld start [<tests>]` | Runs the test world's tests (`all`, one id, or several joined by commas). | op 2 |
| `/testworld watch start [<tests>]` | The same, and the runner follows the author's view. | op 2 |
| `/testworld status\|showcase` | The runner's progress; builds the showcase. | op 2 |
| `/testworld goto <test>` | Teleports to a test's place. | op 2 |

## Worldgen measuring and screenshots

Measure the biome layout and chunk generation. `/biome patches` and `/biome share` are marked temporary in their own scripts.

| Command | What it does | Needs |
|---|---|---|
| `/biome shots start [<filter>]` | Starts the biome shot run (all biomes, or the filter), for the visualizer's biome bubbles. | op 2 |
| `/biome shots restart\|stop\|status` | Starts over, stops, or reports the run. | op 2 |
| `/biome shots redo <biome>` | Shoots one biome again. | op 2 |
| `/biome shots far\|surface [<filter>]` | A far-view or surface-only run. | op 2 |
| `/biome shots reshoot <biomes>` | Shoots the named biomes again. | op 2 |
| `/biome patches [<half>] [<step>]` | Samples the biome layout on a grid around you and writes it for `tools/biome-patches.js`. | op 2 |
| `/biome size [<half>] [<step>]` | The same survey at a wider scale, for biome sizes. | op 2 |
| `/biome share [<radius>]` | Each biome's share of the overworld over a radius around 0,0. | op 2 |
| `/biome bench [<radius>\|profile\|stop]` | The chunk-generation benchmark in fresh land (driven headless by `prototypes/unium-bench/`); `profile` adds a spark profile; `stop` ends it. | op 2 |

## Only for the headless tests

The author never types these; the test scripts do.

| Command | What it does | Needs |
|---|---|---|
| `/heddle test row single-block\|item-is` | Runs one of two rows on a bare server: two blocks side by side are two single-block targets, and item_is answers for real items. | test switch: heddle, op 2 |
| `/heddle test row hold-ticks\|hold-cap\|hold-new-land` | Runs one of the chunk holds' rows on a bare server: a held place ticks with nobody near, the place past the cap is frozen until its turn, and no land is made for a margin. | test switch: heddle, op 2 |
| `/heddle test row parts` | Runs the row of stacks in a stack on a bare server: a bundle in a bundle, found by its path, and a stack that says it contains itself. | test switch: heddle, op 2 |
| `/heddle test row text` | Runs the row of a scene's text on a bare server: its styled words and colours survive being stored and being sent. | test switch: heddle, op 2 |
| `/heddle test row stroke-crossing` | Runs the row of a stroke held across dimensions: it must end with one cancel. From the console a stand-in player crosses; run as a player, it waits a minute for you to cross. | test switch: heddle, op 2 |
| `/heddle test row stroke-refused` | Runs the row of a held stroke whose release the server refuses, with a stand-in player: its handler must hear one cancel. | test switch: heddle, op 2 |
| `/heddle test row stroke-late` | Runs the row of a held stroke the server reads all at once, as after a hitch, with a stand-in player: its handler must hear all of it. | test switch: heddle, op 2 |
| `/heddle test row clocks` | Runs the row of the two clocks on a bare server: a curve on each, the day at half speed, a night slept through and a day set back, and says how far the day ran. | test switch: heddle, op 2 |
| `/heddle test row hold-restart-before\|hold-restart-after` | The chunk holds' restart row, one half before the server stops and one after it starts again on the same world. | test switch: heddle, op 2 |
| `/heddle test row watch-unloads\|watch-catches-up` | Runs one of the zone watch's rows on a bare server: a watched zone unloads, and a change made while it was away is heard. | test switch: heddle, op 2 |
| `/guest join\|heard` | For the server row of Fixes' flight limit (the test mod only): a player with no computer joins, or says what Fixes sent them since last asked. | op 2 |
| `/guest early` | For the server row of Fixes' early packets (the test mod only, beside Do a Barrel Roll): the player with no computer sends a roll before that mod listens, and it says whether they are still there or were put out. | op 2 |
| `/guest writes <setting> <value>` | Changes a line of Fixes' settings file, as somebody with an editor would. | op 2 |
| `/stopwatch leave\|join` | For the server row of Fixes' AStages stopwatch (the test mod only): leaves that stopwatch running, or has a player with no computer join and says whether they came in. | op 2 |
| `/trough build\|row` | For the server row of Fixes' liquid reactions (the test mod only): writes lava and water across four chunks with nothing reacted, or says what each block of it is now. | op 2 |
| `/trough await made\|unmade <chunk>` | Holds a command list until a chunk of that trough is made, or is not. | op 2 |
| `/trough await reacted` | Holds a command list until no lava is left in that trough. | op 2 |
| `/fttrees parity <label> <biome> <x> <z> [inner]` | The far-trees test (B-230): builds Unium's previews of a patch of the biome nearest to x z, lets the real chunks generate and compares their trees, heights and leaf cover; writes local/unium-parity/<label>-<biome>.json. | test switch: fttrees, op 2 |
| `/anneal test row <name>` | Runs one of Anneal's rows on a bare server: a piece heated, struck, lost, left and unloaded, with stand-in players. | test switch: heddle, op 2 |
| `/nock test row <name>` | Runs one of Nock's rows on a bare server: a bow laid on, drawn, scraped, cracked, left and shared, with stand-in players. | test switch: heddle, op 2 |
| `/handandhearth test row <name>` | Runs one of Hand and Hearth's rows on a bare server: the files load, the two clocks, what a station sees, time with nobody there, and what hands and machines do at a stack, a surface, a vessel and a site. | test switch: heddle, op 2 |
| `/nock test stand <part> <pixels>` | Puts one part (head, wood or feathers) of the arrow you are making that far off and the others true, for pictures and tests. | test switch: heddle, op 2 |
| `/pollard test row <name>` | Runs one of Pollard's rows on a bare server with Dynamic Trees: a planted tree found, refused, felled each way, and its wood counted. | test switch: heddle, op 2 |
| `/cotter test row <name>` | Runs one of Cotter's rows on a bare server with Create: gas run out of an open pipe end, a grade carried through a fan, a basin, a deployer, a spout or an assembly, or (with Qualia) a graded block that rides on a contraption. | test switch: cotter, op 2 |
| `/trellis test begin <from> <to> <species>` | Begins a test plot. | test switch: trellis, op 2 |
| `/trellis test row <name>` | Runs one of the garden's rows on a bare server: a whole garden on Stint with stand-in players. | test switch: trellis, op 2 |
| `/trellis test garden <from> <to> <species>` | Begins a real garden for the player who types it, with four seeds from their inventory and no sockets. | test switch: trellis, op 2 |
| `/trellisc ring` | Plays the garden's rings of choices with a scripted player in a garden of its own, high above you, and takes pictures. Single player only; it empties your inventory. | client, test switch: trellis, anyone |
| `/trellis test stake\|act\|plant\|buy\|hit\|tick\|view\|expire\|restart\|end\|seeds\|pest\|put\|lure\|probe\|watch ...` | The harness's steps: stake a plot, act, plant, buy, hit, tick time, view, expire, restart, end, seeds, pests, put, lure, probe movement, watch a value. | test switch: trellis, op 2 |

## In a terminal: sharing the computer, checking the pages

Typed in PowerShell in the project folder, not in the game. Test servers and builds take turns through slots ([Headless Server & Slots](knowledge/guides/testing/headless-server.md)). The page checks need no slot: they read the project and change nothing ([Knowledge & Session Tools](knowledge/maintainer/knowledge-tools.md)).

| Command | What it does |
|---|---|
| `node tools/stale-pages.js [--rule <a,b>] [--page <start>] [--sure] [--offline] [--issues <file>] [--json \| --md] [--strict]` | Lists what the live knowledge pages and the open issues get wrong today: files, commands, headings, versions, numbers, IDs, issues and decisions that are gone or changed, things called planned that are built, and passages told twice. `SURE` is proved, `look` needs a reader. Takes about 5 seconds, 2 with `--offline`. |
| `node tools/stale-pages.js pairs [--top <n>] [--page <start>] [--json]` | Lists pairs of pages that share a subject, closest first, for a reading pass that looks for contradictions. |
| `node tools/stale-pages.js quotes <file.jsonl>` | Strikes out a reading pass's findings whose quotes are not in their files word for word. |
| `node tools/headless-test.js slots` | Shows who holds and who waits for each slot, a Minecraft client running outside them, and the memory. |
| `node tools/headless-test.js slots --other-games <off\|gentle\|still>` | Your choice of what a heavy game other than Minecraft does: nothing (off, until you choose), only small builds and servers at the lowest priority (gentle), or everything waits as beside Minecraft (still). |
| `node tools/headless-test.js whole --what "<why>" --minutes <n> [-- <command>]` | Has the whole computer for one command or a quiet gap: waits its turn, then no test server or build runs beside it until the command ends, the minutes are over or its stop file appears. |
| `node tools/headless-test.js client --gb <n> --what "<why>" --minutes <n> [--folder <folder>] -- <command>` | Plays one test client that measures no time. A second one may run beside it if the memory allows, and nothing else does. |
| `node tools/play-scene.js list` | Lists the scenes of the game that can be played on another PC: what each plays, its minutes and memory, what counts as passed. |
| `node tools/play-scene.js [<scene>] --pack <folder> [--memory <MB>] [--java <usual\|zgc>] [--results <folder>] [--wait <minutes>]` | Plays one of them in a fresh clone on another PC (without a name: the one in the commit's trials/play.txt), judges it and hands back texts and pictures; the last line says PASSED, FAILED or NOT RUN. |
| `node tools/play-scene.js restore` | Clears what a cut-off run of a scene left in that clone. The next start does it too. |
| `node tools/headless-test.js slots [--clients <1\|2>] [--client-builds <on\|off>] [--client-servers <on\|off>] [--tight-pairs <on\|off>]` | Sets how many test clients may run at once (2 until you say otherwise), whether builds and bare server tests may start beside them (both off until you say otherwise), and whether a pair may leave 2 GB free in place of 4 while nobody has used the PC for 10 minutes (on until you say otherwise). |
| `node tools/line.js add [--what "<text>"] [--not-after <HH:MM>] [--minutes <n>] -- <command>` | Puts a build, test server run or whole turn in the lean line, where it waits as a file and not as a program; prints the job's name and where its output goes. --not-after: it never begins later than that. --minutes, 3 at most: a short build, which may go between two whole turns and is ended when they are over. |
| `node tools/line.js longer <job> --until <HH:MM>\|--minutes <n> [--anyone]` | Lets a job that still waits in the lean line give up later; it keeps its place. Another session's job only with --anyone. |
| `node tools/line.js list\|show <job>\|cancel <job>` | Shows the jobs of the lean line, how one ended with its last lines and exit code, or takes one back. |
| `sh tools/line-wait.sh <job> [<job>...]` | Sleeps until the first of these jobs has ended, then says so and ends with its exit code: run it in the background to be woken. |
| `node tools/headless-test.js series --what "<why>" --minutes <n> -- <command>` | Takes one bare slot for many short bare runs in a row, with one wait in the queue: for a set of planted faults. At most 30 minutes, two series at once. |
| `node tools/headless-test.js place --what "<why>" --minutes <n> --memory <GB>` | Keeps one server place for a program that isn't ours: test servers and builds go on in the other places as memory allows, a whole-computer turn waits until the minutes are over or its stop file appears. |
| `node tools/jobs.js run <job>` | Runs a test job (suite-tests, fixes-tests, stint-mutants and others): on GitHub where its result has proven to match, else on this PC in the usual line, with GitHub beside it to compare. |
| `node tools/jobs.js github <mod>` | Runs a suite mod's rows on GitHub's machines, then its planted faults, for the branch as pushed; prints what failed. Works from a cloud session too, and uses nothing of this PC. |
| `node tools/jobs.js status` | Shows the line on this PC, GitHub's runs, how many compared pairs agree for each job, and whose result counts. |

## Old names

These names changed (B-201, B-206). Each old one still answers for one release and only says the new name; then it goes.

| Old | New |
|---|---|
| `/qualialook` | `/qualia look` |
| `/test` | `/testworld` |
| `/biomepatches` | `/biome patches` |
| `/biomesize` | `/biome size` |
| `/biomeshare` | `/biome share` |
| `/biomeshots` | `/biome shots` |
| `/unibench` | `/biome bench` |
| `/tinvein` | `/vein` |
