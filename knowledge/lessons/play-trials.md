---
title: "Lessons: Trials That Play the Game"
summary: "Path-scoped traps in long trials that start the game by script, play through worlds and compare saves and pictures afterwards."
kind: reference
status: active
updated: 2027-01-01
covers:
  - prototypes/wicket-title/**
  - prototypes/truly-tiny/**
---

# Lessons: Trials That Play the Game

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Hidden clients and pictures are in [Client Drawing](client-drawing.md), scripted clients in [Test Clients & Installs](test-clients.md). Remove a lesson only with the author's approval.

- **A wait is timed until the player can act, and nothing of the trial's own may run in it:** the way back into Wicket's castle was reported as 4.8 s and took 7 s in the author's game. The clock had stopped when the castle was loaded, before the flight into it, and a look at the save and a count of the memory ran meanwhile. Take the time in a listener on each picture, and lay it beside what the mod's own log says. (2026-12-31)
- **A long trial that passed may have passed by luck: read the memory log (`gc-*.txt`) of its last minute.** Wicket's whole-pack trial opens 13 worlds in one start. One run got through on full collections alone, and the next ran out of its 6 GB and looked like a fault of the new jars. And hold the time of day in a copied world: at sunset a magenta sheep is pink, and two pictures 25 s apart differ. (2026-12-31)
- **Play the player's own order first, the control after it:** a control world made before the first map hid the one case that had shown a wrong biome name (the first world of a session, right after a map). All 65 facts held, and the run said nothing about it; only laying the old picture beside the new one showed that. (2026-12-31)
- **Ask a mod for its state; don't wait for an announcement:** the whole-pack trial waited for the server that World Preview starts for its map, and a mend of our own had just made that server silent. It stood at the page until the time limit, and the whole computer with it. Ask the mod's own object, which says the same with the mend and without. (2026-12-31)
- **A trial that changes a rule of its worlds tells the comparison too:** the day was stopped so that pictures could be compared, and the comparison of the saves still reckoned with a day that goes on, so two good worlds were refused. Plant the fault the other way as well: a day that should stand and went on. (2026-12-31)
- **A stand-in connection has only the channels you give it:** a packet sent to one was refused by the first check, which the game guards already, so a test of a mend behind the second check passed with the mend and without. Agree the channel as a real player's game does, and see the test fail without the mend first. (2026-12-31)
- **What a mod keeps in a folder between starts belongs to the trial's ground:** Just Enough Structures writes its list of loot minutes after the first world, and EMI then shows 432 recipes more. A run that empties the folder counts two sizes of EMI in one start. Keep `.cache`, or wait for it. (2026-12-31)
- **Judge the log of every new part from its first run:** the trial of the step back into a world held all 68 facts, while twelve of the world's messages had run in the castle and were lost. Only the log said so, and nobody asked it for that part. (2027-01-01)
- **What should be gone at the end is a fact, not a printed number:** two closed lands stayed in memory in a trial that held all 169 facts. Count them at the end, fail on one, and write the memory down in the same run, since who holds them can't be read from a count. A helper of the trial may be the one: let it go of what it looked at. (2027-01-01)
- **Where two things could be mixed up, give the trial two different ones, and read the log's warnings beside the facts:** `/wicket castle edit` broke into the reading of a world that was chosen at the door. Both were the same world, so "in the building world" held, and only a warning ("Failed to read level") told of it. (2027-01-01)
- **What a step leaves behind reaches into the next ones:** water that had just lost its source stood for two more seconds, looked into the doorway during the step with the pistons and kept an explosion from the floor. Wait until it is gone, and ask in the same server task as the blow what it took. `Level.removeBlock` puts back the water that was in a block, so on water it does nothing: set air. With the water gone the explosion reached farther, and took the floor by which the trial knew that it had arrived: know a place by something that no step can take. (2027-01-01)
- **`I18n.get(key)` gives "Format error: ..." for a text with `%s`** when it gets no values, so a search of the chat for its first words never ends. Ask `Language.getInstance().getOrDefault(key)`. (2027-01-01)
- **When a trial trips over itself, look for the same step in the mod before mending the trial:** the door's trial asked whether a save is free while the game read its list of worlds. Java refuses a second look at a lock from within one game, and the list then leaves that world out. Wicket asked the same at each choice, so a player's world could have been missing from the wheel. The first mend only tried the lock again, and a save chosen in that moment then did not open: the game writes to the file before it locks it, and Windows refuses a write to a file under somebody's lock. Read the whole method before mending one call in it. (2027-01-01)
