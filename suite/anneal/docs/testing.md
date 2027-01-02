---
title: "Anneal Testing & Verification"
summary: "Anneal's JUnit tests and their mutants, the schema checks, and the server rows with the faults that prove they bite."
kind: guide
status: active
updated: 2027-01-01
covers:
  - suite/anneal/src/test/java/**
  - suite/anneal/testing/**
  - suite/anneal/src/main/java/dev/acemagex/anneal/test/**
  - tools/anneal-mutants.js
depends_on:
  - suite/anneal/docs/architecture.md
---

# Anneal Testing & Verification

## JUnit

They run in every build (`node tools/suite.js check`), with no game.

| Test | Shows |
|---|---|
| `CourseTest` | One long gap equals many short ones, in air and in the fire, for heat and for ticks burnt; an unattended hearth never burns |
| `FireTest` | The bellows' limits, and that a stroke cannot be cut short |
| `PieceTest` | Heats, blows, cracks, burning, both ways to lose a piece, the time a warning gives, and the score |
| `SmithsTest` | Two scripted smiths on the shipped numbers: a careful one finishes in 2 or 3 heats and scores high; one who strikes at random mostly loses the piece; a lump is clean within one heat of the hearth, and the blade after it no worse; no way of pulling and waiting burns one away before its smith had the time to save it; and one deaf to the warnings loses it, at the bellows or on the anvil |
| `BurnTest` | The bloomery on the shipped numbers: five scripted smiths and the Purity each reaches, one who watches losing nothing and a key held down every layer; the steadier the fuel the better each does, and the flame drifts without a jump; only a pull takes a layer, and only the time after the word; a charge left alone rests; without fuel it waits; of 300 furnaces with random numbers, each that takes the ore loses 20 charges, on fuel as wild as may be, to a key held down, which presses every 4 ticks |
| `QuenchTest` | What each colour makes of a plunge, in water and in oil; warp; the temper colours and the hardness lost past them; one long gap beside the fire equals many short ones; a scripted smith goes from blank to blue |
| `StrikeSettingsTest`, `PlungeLineTest` | The strike step's interval is a whole number in its range; the plunge's line runs down the middle of a side |
| `ShippedStintsTest` | Stint's own reader takes every sequence the jar ships |
| `DefinitionsTest` | The shipped files load; each kind of wrong file is refused with a line that names the fault; conditions |
| `PieceStateTest`, `ChargeStateTest` | The piece and the half-smelted charge survive being saved and sent |
| `ReadingTest` | Which danger is said after a line at the trough; a piece's Forging is the smith's score times its metal's best for its Purity, and the words name the percent that the blade carries |
| `ShapedLineTest` | A good blow on a bar is counted out, one on a plate is not |
| `PlungesTest` | The line after a plunge begins with why the stroke was cut short, unless the piece broke |
| `VisitTest` | When a smith is in the middle of a stroke, so that the attack key undoes nothing (`Visit.drawing`, which `Visit.guard` asks too) |
| `PureTest` | No game class is named in `rules` |
| `LangTest` | Every text the code, the sounds and the IDs ask for stands in `en_us.json`; a finished blade is given the step of Qualia's Temper that has the name of its colour |

`node tools/anneal-mutants.js` breaks the code in one place at a time, in a copy of `suite/`, and fails when no test notices. `--only <name prefix>` runs those whose name begins with it. It is run by hand after a change to `rules` or `data`; a full run takes many minutes.

## Schemas

`node tools/suite-schemas.js` checks the seven schemas against the shipped files, the marked examples in [data-formats.md](data-formats.md), and the wrong files in `tools/suite-schema-fixtures/anneal_*/`.

## Server Rows

Each row in `testing/world.json` runs `/anneal test row <name>`, which exists only under Heddle's test switch (`-Dheddle.test=true`). Stand-in players press the keys through the game's own handlers, each row on its own floor in the air. A row ends with one line, `[anneal-test] <name> ok` or `FAIL: <why>`.

| Row | Shows |
|---|---|
| `cools` | On the anvil and in the pack a piece cools by the clock, and nothing is written meanwhile |
| `heats`, `bellows` | The hearth's heat, one pull a stroke, and how far the pulls can drive it |
| `hearth-out` | A hearth without fuel heats nothing and its bellows do nothing; two sticks heat for 66 ticks and then the piece cools; new fuel heats it again, and with nothing in it none is used |
| `unloads` | A real chunk unload on both stations comes to the same as time passed, the hearth's fuel running out meanwhile |
| `pours` | A bucket fills and empties the trough, once a press, and only with what something is quenched in |
| `plunges` | What the colour, the bath and the line make of a piece in water, and that the colour as the stroke began counts |
| `baths` | Of two baths for one fluid the one that names it counts before one that names its tag, and of two tags the first by its file's name; a bath that forgives does |
| `plunge-drawn` | A stroke let go plunges the piece at the colour it had at the press; one that a restart cut off changed nothing |
| `plunge-turned` | A smith who turns to another station mid-stroke has plunged the piece; one who logged out, died or changed dimension has changed nothing |
| `machine` | A machine that clicks as a player does lays nothing on a station, works none and takes nothing from one; with its owner's ID it ends no visit of theirs and holds no key of theirs down |
| `hearth-hands` | Fuel in the main hand goes in before a blank in the other, the key that laid the last one does nothing more, and a bow or another fuel does not go in; sneaking lifts the piece, then the fuel; a hearth taken away drops its fuel once |
| `hearth-fed` | A hopper feeds a hearth and lays no blank in, one below takes only an empty bucket, and a machine that clicks lays in one fuel a click |
| `hearth-copied` | A hearth placed as a structure is, dark, with fuel and a piece in it, saved in a world whose clock is far ahead: it lights, and fuel and piece go on from there without the bellows' heat |
| `trough-visit` | A visit begins with a forged piece over a bath; lifted off or logged out before the line is drawn, the piece is as it was |
| `trough-broken` | The smith at the trough can break it while their line is not begun |
| `trough-emptied` | The water taken out from under a piece ends the visit and changes nothing; another smith can't take it; poured back in, a new line is drawn |
| `walled` | With a block against every side of the trough no visit begins; with one side free it does; with that one blocked and another free, a click draws a new line |
| `tempers`, `temper-gone` | Beside the hearth a hard blade warms as the file says and is done at a temper colour; past the last one it is soft again |
| `best` | A piece whose work has no quench, finished by its last blow; then three hard blades lifted off: a perfect one of poor iron, a perfect one of cleaner iron, and a warped one, each with the Forging the files say |
| `forges` | A blade made whole by hand: heats, blows, quench, temper colour, score, and the anvil broken after |
| `cracks`, `burns`, `crumbles` | The warning comes before the limit and leaves its time, on the anvil too, then the loss and what it leaves |
| `leaves`, `logs-out`, `creative` | A smith walks off, logs out or turns creative: the piece is as it was and the anvil is free |
| `two-smiths` | One anvil is one smith's; two anvils side by side are two |
| `broken`, `full-pack` | A piece falls once from a removed station, however it was removed, and stays where it is with no room |
| `shown` | The packets a client gets show the piece, and then that it has gone |
| `sneaks` | Sneaking with an empty main hand lifts the piece from a side of any station, though the off hand is full; the key held on does nothing more; with nothing to lift the click is left to the game |
| `plate` | A plate struck in the order of its marks, by the messages a client sends, and turned half way: finished by the last blow. The anvil itself, a bare hand and a mark out of turn shape nothing; a turn from afar or with no number does nothing |
| `plate-dent`, `plate-cold` | A blow beside the marks leaves a dent that wants a blow at the end; too cold, a blow cracks it and the marks stay |
| `plate-lifted` | Lifted half way and saved, it goes on with the mark it had come to, and lies square again |
| `inline-tag` | A work file whose `finish` names a tag in its own predicate loads as a server starts (`anneal_test/` in the jar, under the switch alone) |
| `guarded` | Whom a guard of Heddle's keeps out strikes, pulls, plunges, lays, lifts, feeds and empties nothing. The guard is the rows' own (`Rows.guards`) |
| `held-key`, `blank-back` | A held use key never lays and lifts in turn, and holds up nobody else; a blank laid down by mistake comes back as it was |
| `not-loaded` | A piece whose work is not in the data is only carried; air is no item for a file |
| `bloom-two-smiths` | Two at one furnace in the same moment: one stroke, and one piece to one of them; each is told that a layer can go before their pull can take it |
| `bloom-figures` | Each number of the furnace's file in a fire of its own, and the time a layer takes |
| `bloom-steadier` | The flame drifts on charcoal, on coal and on a fuel of no file as far as the files say, from the moment that fuel caught; what glows on after a fire is still that fuel; the smith reads that a fuel is a good one, or a bad one |
| `bloom-lump` | A raw lump's last blow leaves a blade's piece lying there: as hot, with its cracks, its Purity and its name, its blows and heats at nought. It takes the next blow, or is said to be too cold for it; gone cold it is a blank. Near its limits, both the burning and the cracks are said |
| `bloom-hands` | Every click that lays something in, and what is refused: ore without fuel, a bow, a fifth layer, another fuel, ore in a lit furnace; a bucket of lava leaves its bucket |
| `bloom-files` | A layer of three, an ore named by a tag, results that are no blank, one of which does not stack, and a metal too hard for the furnace, by definitions swapped for the moment (`AnnealData.tried`) |
| `bloom-smelts` | Fuel, ore, flint and steel, and a smith who watches the flame: a piece as hot as the last flame, with its Purity, and one made notice |
| `bloom-loses` | A bellows key held down: the red line reaches the smith, one layer goes two seconds after it at the soonest, and the finished ones stay |
| `bloom-held-key` | A key held on goes on doing only what its first press did |
| `bloom-lifted` | A charge lifted out goes on in a second furnace; pieces come out as far as there is room, with one made notice for all of them; the ore comes out before the fuel |
| `bloom-broken` | Not lit, lit and in the very tick it finishes: everything falls once, and no furnace stands there again |
| `bloom-fed` | Fuel burns from the moment it came, also after a time nobody reckoned. A hopper above feeds fuel while it burns and lays no ore; one below takes no fuel and no piece, only an empty bucket |
| `bloom-machine` | A machine that clicks as a player does lays in fuel, one a click, and no ore; it lights nothing, pulls no bellows and gets no piece |
| `bloom-goes-out` | Fuel that a click puts in is saved when the click does nothing else; placed lit with nothing in it, or emptied by a command, a furnace goes out |
| `bloom-unloads` | A lit furnace in a chunk really unloaded stands where stepping through the time brings it, with the fuel used that it needed |
| `bloom-copied` | A lit furnace placed as a structure is, saved in a world whose clock is far ahead and by an Anneal that knew no drift, burns on from there |
| `bloom-purity` | The Purity stays through the anvil and on a blank gone cold, and with Qualia it is on the blade |
| `bloom-gone`, `bloom-guarded` | A charge whose file is missing waits and comes out as it was, and ore of a missing file is not lit; whom a guard keeps out does nothing |
| `pattern-picks` | With no pattern, or one of another metal, the hammer does nothing from a lump's first blow on; a pattern laid over another gives that one back, and a key held on does not swap them again; the one there at the first good blow decides |
| `pattern-begun`, `pattern-warmed` | A begun piece stays what it is under another pattern and on an anvil with none; a blank put in the fire first is still open. The gesture lifts the piece before the pattern |
| `pattern-two-smiths`, `pattern-falls` | Nobody else touches the pattern while one smith strikes; it falls once with the anvil, needs room to be swapped, and a client is told when it goes |
| `board-picks`, `board-copy` | A pattern picked on a board decides, and the one laid by hand comes back; its copy is never lifted, dropped or swapped for an item; laying the real one ends the pick |
| `board-gone`, `board-smiths`, `board-saved` | One that hangs there no more picks nothing, told or not, and what is begun goes on; nobody else picks while one smith strikes, nor whom a claim keeps out; a save and a client know the peg, and an anvil set down elsewhere has forgotten it |
| `restart-before`, `restart-after` | The server stopped in the middle of a visit to the anvil and one to the trough, with a bloomery lit, and started again: the pieces have the heat the clock says, in a chest too, the anvil and the bellows can be worked, the next smith at the trough gets a line of their own, and a pattern still stands where it stood |

- `node tools/suite.js server --bare` runs the bare server.
- `node tools/headless-test.js run --bare` with the Heddle, Stint and Anneal jars, `--jvm-prop heddle.test=true`, `--commands suite/anneal/testing/world.json` and `--then suite/anneal/testing/world-again.json` runs every row, the restart included. Add Qualia's jar to have the blade's Forging looked for too: only this shows that a work's `finish` runs. The planted faults run without Qualia, so one that only Qualia can show belongs in `tools/anneal-mutants.js`, with a unit test.
- The row `deployer` stands apart, in `testing/deployer.json`, because it needs Create's jar: a real Deployer over a hearth, a bloomery, an anvil, a trough and a bloomery ready to light. They may only feed the two fires. Its run ends with exit code 1 even when it passes, since the report counts the mods inside Create's jar: read the row's line.

```bash
node tools/headless-test.js run --bare --extra-mod <create.jar> --extra-mod <heddle.jar> --extra-mod <stint.jar> --extra-mod <anneal.jar> --jvm-prop heddle.test=true --commands suite/anneal/testing/deployer.json --wait 60
```

- `node tools/suite.js world-faults --mod anneal` plants each fault in `testing/world-faults.json` and fails unless its row notices.

## Not Covered by a Server

- What a plate looks like, the crosshair on it and the hand that turns it. `prototypes/plate-look` plays them in a hidden client, from the flat sheet to the finished knee.
- The stroke down the line. It is drawn on the client; the rows tell its end as Stint does, and call the plunge with the straightness it would have had. The attack key pressed or held in the middle of it (the trough must stand), and a sneaking click on the side it runs down, are a client's too.
- How a piece is drawn, its sounds and particles, and what the client itself works out. Compare `/annealc look` with `/anneal look` for the last one: at a lit bloomery both must name the same flame.
- A smith who stands idle, dies or changes dimension in the middle of a visit. Stint ends the visit through the same call as for one who walks off.
