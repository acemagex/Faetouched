---
title: "Nock Testing & Verification"
summary: "Nock's JUnit tests, the server rows with the faults that prove they bite, and what only a client can show."
kind: guide
status: active
updated: 2027-01-01
covers:
  - suite/nock/src/test/java/**
  - suite/nock/testing/**
  - suite/nock/src/main/java/dev/acemagex/nock/test/**
depends_on:
  - suite/nock/docs/architecture.md
---

# Nock Testing & Verification

## JUnit

They run in every build (`node tools/suite.js check`), with no game.

| Test | Shows |
|---|---|
| `LimbsTest`, `BowTest` | Bend, limit and weight, and limbs made from a weight; strokes, slipping, trueness |
| `PullTest` | The creak comes in time before every crack and never without one; the string falls back to the last notch |
| `BowyersTest` | Scripted bowyers on the shipped numbers: every rough bow can be finished, a careful one ends strong and true, one who scrapes at random does not |
| `BowShapeTest`, `BowMeshTest` | The bend is drawn as the rule has it, and every face is whole |
| `WordPlaceTest` | A word stands over its place, on the screen and never on the crosshair, and goes when its place leaves the screen to the side |
| `StringingTest` | The tip meets the loop at the right tick and at an even pace; too early slips, well past it strains, and only a little |
| `ShotTest`, `ShotFormTest` | Heavier is faster and slower to draw, truer strays less; a shot survives being saved and sent |
| `StickFrameTest` | The bow lies before the post whichever way it faces, and what is picked is where it is drawn |
| `BowFormTest`, `ArrowFormTest` | The bow, an arrow's parts and an arrow half done survive being saved and sent; a wrong one is refused |
| `TruingTest` | A tap at the top of a swing brings a part nearer, at the bottom further out; a watchful maker ends true, a careless one does not |
| `ArrowShapeTest` | Of a part one pixel off only its own stretch swings |
| `FlightTest` | What the making does to the flight, and how often an arrow breaks |
| `EffectTest` | What a part's figure is said to do, beside the game's arrow |
| `GradeTest` | The word for a bow agrees with how far its arrows stray, and with the percentage beside it |
| `ShippedStintTest` | Stint takes every shipped target, sequence and pattern; the bow in a stave is one piece that a knife can reach; what a spoiled one leaves |
| `StavesTest` | A stave that is not set up says why |
| `EmiPluginFirstLoadTest` | EMI can load the pages, a fault in them stays inside, they count as the shipped files do, a slot shows a bow of each grade, parts that do the same share a page, and EMI's two wrong repair pages for the longbow are taken out |
| `PureTest` | No game class is named in `rules` |
| `LangTest` | Every text the code, Nock's Stint files, the words, the sounds and the IDs ask for stands in `en_us.json`, and none has a word after a count ("1 times") |
| `ModelFilesTest` | Every model and picture of Nock's own that a model names is there, and the code gives what it goes by |

## Server Rows

Each row in `testing/world.json` runs `/nock test row <name>`, which exists only under Heddle's test switch (`-Dheddle.test=true`). Stand-in players press the keys, each row on its own floor in the air. A row ends with one line, `[nock-test] <name> ok` or `FAIL: <why>`.

| Row | Shows |
|---|---|
| `draws` | Notch by notch down to a full draw; let go, it falls back, and the stick asks for no more ticks |
| `lays` | A bow comes back as it was laid on and worked, its string slack, its name kept |
| `creaks`, `cracks` | A second to let go after the creak, then the break, and sticks once |
| `scrapes`, `slips` | One stroke takes from one part and wears the knife by one; too uneven, the string slips back |
| `walks-off`, `falls-silent`, `two-bowyers` | A bowyer who leaves, or whose client is not heard from, lets go; one draws at a time, and anyone goes on |
| `broken`, `saved` | The bow falls once, both halves go together; a pull is not saved, and a save changed under a hand (`/data`) takes the hand off |
| `shown` | The packets a client gets tell of a pull, its end and an empty stick |
| `guarded` | In adventure mode nothing is laid, drawn, strung, scraped or lifted |
| `far-hands` | A client that names a stick out of reach or in another dimension gets nothing done |
| `held-key`, `sneaks` | A key held down lifts or lays, never both; the off hand may hold anything |
| `told-alone` | Of two players at one stick each is sent only the words that answer their own hand |
| `missed` | A knife beside the bow leaves the stick standing; in creative it drops nothing |
| `shoots` | Sixty arrows each from the game's bow and a plain, a heavy and a light longbow: their speed, their spread, and when a draw is full. Two worn ones make no plain one |
| `strings` | Let go in time, the bow is a longbow with its shot and its name, and one string is used up; a rough one takes none |
| `string-slips` | Too early, lost or swapped, the loop slips off and nothing is used up; nobody else has a hand on it |
| `string-full` | With no room for it the finished bow lies at their feet, in creative mode too |
| `string-strains`, `string-late` | Far past the loop it is strung and less true; a silent hand strings nothing; a late player's delay is taken off |
| `string-gives` | The last shot flies and only the string is gone: name, shot and enchantment stay, in a save too, and neither a player nor a skeleton draws it. Creative mode wears no string, Unbreaking spares the last of one, and an enchantment that adds wear takes no bow |
| `strings-again` | On the stick it is neither drawn nor scraped, comes off as it was, and falls as it was when the stick is broken; with a string it is the bow it was, however far it was bent. One that has its string is not laid on |
| `string-anvil` | An anvil joins two longbows, but none with one that lost its string |
| `fletches` | Tapped at the top of each swing a sheaf comes out true and of what was put in, at the bottom crooked |
| `fletch-late` | A sheaf comes out as true for a player whose messages take 400 milliseconds |
| `fletch-goes-on` | A sheaf left behind is finished by the first who taps it; a broken table drops the parts, and one taken away makes no arrow |
| `fletch-guards` | Creative mode, no room over the table, a far hand, adventure mode |
| `fletch-again` | A sheaf tapped blind and [recorded](../../stint/docs/acts-and-replay.md) is made again by a worker, a tap each 12 ticks: the same swing and hits after each tap, the same arrows, one of each part used; with no feather nothing begins |
| `arrow-flies`, `arrow-lasts`, `arrow-dispensed` | What each part does to a shot, how many break in a wall (and press a button first), and a dispenser's arrow |
| `stave-stands` | A stave stands two blocks high where there is room; an empty hand leaves it a stave, a knife alone begins it; taken along half carved it holds its stave and goes on; another mod's workpiece is no stave |
| `staves-apart` | Two staves side by side are begun each on its own |
| `roughs-out` | A stave whose sequence is done is one rough bow with its name and components, and nothing of it is left. One click stands for the carving |
| `clear-stave` | A yield that asks about the stave makes the limbs at once, as even as it says |
| `recipes`, `bow-words`, `arrow-words` | Each recipe gives its one thing; what a bow's tooltip says, and that it says nothing of how true it is too early; what an arrow's says of its parts |
| `tillers` | A bow tillered from rough to a full draw by the rules a player follows |

- `node tools/suite.js world-faults --mod nock --bare --rows` builds the suite and runs every row on a bare server.
- `node tools/suite.js world-faults --mod nock` runs the rows, then plants each fault in `testing/world-faults.json`, and fails unless its row notices.

## Not Covered by a Server

- How the bow, the arrow and the words are drawn, the sounds, and whether the flat place or the swinging part can be seen.
- The hands in first person: that a drawn longbow comes back over its own draw, and that the other hand is gone meanwhile. `ShotTest` has the rule.
- Carving a stave with a real knife. The carving is Stint's and has Stint's rows; that this guide can be reached and seen shows only in a client.
- How the pages look in EMI.
- That a real mouse button reaches the picks. The rows hand Nock what Heddle hands over after its own checks.
- What the client works out: compare `/nockc look` with `/nock look`, and `/nockc arrows` with `/nock arrows`.
- A player's real delay. The rows `string-late` and `fletch-late` give a stand-in one; only two computers show how it is to play with.
- That dying or logging out in the middle of it lets go. Only walking off has a row.
- A crossbow with these arrows, and spawn protection: both are the game's own code, asked in one place.
