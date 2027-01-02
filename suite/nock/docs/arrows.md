---
title: "Nock Arrows"
summary: "How arrows are made at a fletching table: the turning arrow, a tap's rule, the stint behind it, what each part does in flight, and the art and sound files."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/nock/src/main/java/dev/acemagex/nock/arrow/**
  - suite/nock/src/main/java/dev/acemagex/nock/client/ArrowTable.java
  - suite/nock/src/main/resources/data/nock/stint/**
  - suite/nock/src/main/resources/data/nock/data_maps/**
depends_on:
  - suite/nock/docs/architecture.md
  - suite/stint/docs/data-formats-crafts.md
---

# Nock Arrows

An arrow is a head, a wood and feathers. A sheaf of four is made in one act on the game's fletching table: one arrow stands for all, and turns on two rests over the table. Each part that is off its line swings as it turns; one that is true stands still.

| Hand | Does |
|---|---|
| Use key on the table, one of each part in the pack (with planks in the hand the click places them) | Takes the parts and lays the arrow on its rests |
| Attack key on a part | Taps it down |

## The Rule of a Tap

`rules/Truing` holds how far each part stands off the line, up and to the side, and how often the arrow was tapped. A tap pushes a part **a pixel straight down** as it is turned at that moment. At the top of its swing it so comes nearer; at the bottom it goes further out.

| Number | Now |
|---|---|
| One turn | 32 ticks |
| Off at the start | 1 to 3 pixels, each part its own way |
| Clicks into place | Within 0.6 of a pixel: three ticks early or late still settle the last pixel |
| Taps the glue gives | 12. A tap on a part that is true costs nothing |

- **The turning is the world's clock**, so nothing ticks and nothing is sent while nobody taps. The server takes off a player's delay, 10 ticks at most. This holds at 20 ticks a second. A client turns the arrow at that pace and hears the server's time once in 20 of its ticks, so on a slow server the picture runs ahead: by up to 7 ticks at 15 a second, by up to 20 at 10, where a tap can count as one at the other end of the swing. With `/tick rate` above 20 the picture falls behind in the same way.
- **A part that is off is never drawn nearer than a pixel** (`Truing.drawn`). Less would be hard to see.
- **It is over** when all three are true or the glue is set. What is still off then is the score, and the score the grade: true, a little crooked, crooked. Three grades, so that sheaves stack.

`rules/ArrowShape` gives the faces. A part swings its own stretch alone: the head before the front rest, the wood between the rests, the feathers behind the back one.

## The Stint

The craft is Stint's: the block tag `nock:arrow_tables` names the table and `stint/sequence/arrow.json` the parts, the four arrows and the one step, `nock:true`. So a pack changes them without code. It keeps the inputs' names `head`, `wood` and `feathers`, and **one of each**: of an input laid as several stacks Stint hands over only the first, and a mixed sheaf would count as that kind alone.

- **The arrow waits in the table's record.** Whoever comes goes on with it; the first tap takes it up. The one at the table may break it, and anyone may once nobody is at it: the parts then lie there. Where a piston or a command took the table away, the next tap drops them. An explosion leaves a table alone that was ever clicked and not finished (Stint's rule for every target).
- **Stint takes the parts from the pack in the order of its slots**, the hotbar first. To choose, put the wanted ones there.
- **Arrows are made in survival mode only**, as every stint is. The block over the table must be free.
- **A tap comes from Heddle's pick** in the scene `nock:arrow` (`head`, `wood`, `feathers`). `ArrowPicks` asks for reach and for the right to touch the place, as the tillering stick does. A client can send no tap of its own.
- **`nock:fletch`**, a yield outcome with no settings, writes on every `nock:arrow` given what the inputs named `head`, `wood` and `feathers` were, and the grade.

## The Arrow

`nock:arrow` carries `nock:made`: the three items' IDs and `crooked`, from 0 to 2. It holds IDs, not figures, so a changed figure counts for arrows already made, and an item taken out of the game leaves a plain part.

What a part does stands in data maps on the items (`data/nock/data_maps/item/`), and which items may be a part in tags of the same names:

| Map and tag | Figures |
|---|---|
| `nock:arrowheads` | `damage` (the game's arrow: 2) |
| `nock:arrow_woods` | `speed`, a share of the game's; `lasts`, how often the arrow is whole after a wall, 0 to 1 |
| `nock:fletchings` | `spread`, a share of the game's |

Each has a `colour` too, `#` and six digits, which tints the part on the table. A part in a tag with no entry in its map does as the game's own, but its wood lasts nine times in ten. **The arrow's tooltip says what each part does**, in per cent of the game's own arrow (`rules/Effect`), and is silent where a part does the same. The game's own never breaks, so a wood tells how often it survives a wall. A little crooked, an arrow strays 1.75 times as far, crooked 3 times.

In flight it is the game's arrow in every other way, so any bow, crossbow or dispenser sends it. Whether one breaks in a wall is decided by its own ID, once, and it presses a wooden button first. One shot in creative mode never breaks. Infinity does not spare these arrows: the game keeps it for its own plain one.

## Seeing and Trying

`client/ArrowTable` draws the arrow within 32 blocks, gives Heddle a pick for each part that is off, and has a word say beside the part what a tap did: nearer, further out, true, and from three on how many taps are left. Only the one who taps reads it (0.7.3). A golem's taps get no word (0.7.1) and come every 12 ticks, whatever its teacher took (0.7.2, `data/nock/stint/pace/true.json`). With no arrow on a table nothing is done.

| Command | Does |
|---|---|
| `/nock setup arrows` | A fletching table two blocks ahead, parts for eight sheaves and a bow in your pack |
| `/nock arrows` | The **server's** record of the arrow nearest to you |
| `/nockc arrows` | Every arrow this **client** knows: how far each part is off, and how far it is drawn |
| `/nock test stand <part> <pixels>` | On the arrow you are making: that part so far off, the others true (Heddle's test switch only) |

## Art and Sound Files

Paths are under `suite/nock/src/main/resources/assets/nock/`.

| File | Stands in now |
|---|---|
| `models/item/arrow.json` | The game's arrow |
| `textures/entity/projectiles/arrow.png` (new) | The game's arrow in flight |
| `textures/block/arrow_wood.png`, `arrow_head.png`, `arrow_feather.png`, `arrow_rest.png` (new), each grey or white where a part's colour tints it | The game's stripped birch, iron block, white wool and spruce planks |

| Sound | Heard when | Stands in now |
|---|---|---|
| `sounds/arrow_tap.ogg` | A part is tapped; higher when it came nearer | `minecraft:block.scaffolding.hit` |
| `sounds/arrow_settles.ogg` | A part is true | `minecraft:block.tripwire.click_off` |
| `sounds/arrow_breaks.ogg` | An arrow breaks in a wall | `minecraft:entity.item.break` |
