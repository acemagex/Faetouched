---
title: "Cantrip Staff Workshop"
summary: "The workshop's blocks, worked by hand in the world with no screen: staff stand, cutting block, attuning stone, reading stand, sending a gem, and who may touch them."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/workshop/**
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/api/block/**
---

# Cantrip Staff Workshop

Blocks for the jobs of staff making, each worked by hand where it stands. Their parts are **Helve's** (`>= 0.7.0`): a part is clicked for its act, no screen opens, and its words show once the player has clicked the block or looks closer at it ([Helve 0.8.0](../../helve/docs/surfaces.md#what-the-player-is-shown)). The pack's design is `knowledge/gameplay/diegetic-ui/staff-station.md`; this page says what the mod does.

## Registering A Block

A pack registers each class of `api.block` under its own ID, with item, model, drops and recipe. Each takes its `Properties` alone, and its `facing` is the side it is placed from:

| Class | Height | `facing` also is |
|---|---|---|
| `StaffStandBlock` | 4/16 | Where the staff's first face points |
| `CuttingBlock` | 12/16 | The side its tray and the arc of cuts face |
| `AttuningBlock` | 14/16 | Nothing more |
| `ReadingBlock` | 14/16 | The side its reader stands on |

Every such block gets Cantrip's block entity by itself (`BlockEntityTypeAddBlocksEvent`).

With `-Dcantrip.test=true` there are a `cantrip:test_staff_stand`, a `cantrip:test_cutting_block`, a `cantrip:test_attuning_stone` and a `cantrip:test_reading_stand`.

## The Staff Stand

It holds one staff upright, for everybody to see, and keeps it over a save. Broken, it drops it. No hopper or pipe reaches it. The staff lies there as it left the hand, with its newest charges.

| Part | Where | Click with a staff | Click with a cut gem | Click with an empty hand |
|---|---|---|---|---|
| `shaft`, `head`, `grip` | The staff's middle, top and foot | Trade it for the one there | Nothing | Take the staff |
| `face_0` to `face_3` | Four sockets round the upper shaft | Trade | Set the gem; the one before comes back | Take the gem |
| `turn` | The ring at its foot | Turn by a quarter | Turn by a quarter | Turn by a quarter |

- An empty stand has the `shaft` alone, and a staff in the hand stands there as a ghost while it is looked at. A click on the block itself sets a staff on an empty stand too. Every other click on the block does nothing, and it never lets a staff in the hand cast.
- Faces are numbered 1 to 4 in words. A turn moves where they point, never their numbers.
- A gem set costs one from the hand, in creative mode too: a gem and a staff are one thing, and are never doubled.
- **Refused, with the reason beside the part:** a spell that another face has, and a gem in place of one that the game can't read (its mod is gone), which can't be taken either. A staff that a later version of Cantrip wrote is only put down and handed back.

### What It Says

At most three lines beside the part, each state with a mark as well as a colour (`✔` works, `○` sleeps, `–` plain, `✖` refused, `!` reaches no face). `StandWords` writes them and works out nothing.

- **Shaft:** the staff's name and whether it is yours; its wood, how many faces each of its bonuses reaches and what it has its bearer resist; what a click does. **Head:** the same of the frame. A bonus for one cut that the reader has not found doesn't name it. **Grip:** the enchantment, what it does on a break and how often.
- **A face:** its gem and glyph, how they stand together, and up to four numbers. An empty face with a glyph says which gem types that works with.
- **A cut gem in the hand** is tried on the face looked at: a ghost of it, what would stand there, and the numbers it would have, with the differences to now, or to the other staff that is read.

The numbers come from the code that casts, for the player who looks, with what they wear. No status they have at the moment is counted. They are kept for each player for a second at most (`Sight`), since a bonus may be a quantity of Heddle's.

### Its Page

A player who [looks closer](../../helve/docs/looking-closer.md) (M) at a part of the staff gets all that the three lines leave out. `StandPages` writes it from the same worked-out staff. The ring, an empty stand, a head with no frame, a grip with no enchantment and a staff that a later version wrote have none.

- **A face:** how its gem and glyph stand and what the pair does; every number, with a column each for the gem in the hand and for the other staff that is read, and the difference to now in brackets; its damage types and tags. Then, for its glyph, which of the staff's own gems it works with, and the full list by gem type.
- **A cut the reader has not found is only counted,** never named. A gem that lies on the staff or in their hand is no secret: its name and what its pair does are told, found or not. What a pair does is the pack's line for it (`cantrip.pair.<namespace>.<path>`), else its file's changes.
- **Shaft and head:** each bonus of the wood or frame and how many faces it reaches, and what it has its bearer resist. **Grip:** the enchantment.

### Compared With Another Staff

A face's numbers show how they differ from the same face of one other staff: the one in the main hand, else the player's own on another stand within 4 blocks to the side and 2 up or down, else the nearest there. A staff on another stand gets a **mark** over it that only this player sees, for as long as they read by it.

### An Old Workstation

Before `0.27.0` Cantrip had a workstation with a screen (`api.block.WorkstationBlock`). A pack that had one calls `StaffStandBlock.takesOver(workstation, stand)` with that block's old ID while blocks are registered. The ID is then one more name of the stand (NeoForge's registry aliases), for placed blocks, for items in chests and for commands. **Without that call the game drops every such block,** with all that lies in it.

- **What lay in it stays.** The staff on its bench stands on the stand, or else the other staff. A second staff and raw gems lie at the foot as the part `remains`: a click there, or on the block beside its parts, gives all of it to that player, once. They come through a save and fall when the stand is broken.
- Each block changes when its chunk is loaded, and its place is lit anew then: a workstation that is a whole cube was saved as dark. Once saved it is a stand for good, whatever the pack registers later.
- What an old one saved is read under its own name, `cantrip:workstation`: an alias of the stand's block entity (`Workshop.register`), which has to stay as long as a world may hold an old one. A Cantrip before `0.25.0` drops what lies at the foot, so there is no way back without a backup.

## The Cutting Block

It holds raw gems of one kind and a tray of cut ones, both kept over a save and dropped when it is broken. No hopper or pipe reaches either. Everything on it is laid out for its `facing` and stays there wherever a player stands.

| Part | Raw gems in the hand | Empty hand | Anything else |
|---|---|---|---|
| `raw`, in the middle | Lay them all, add to the same kind up to a full stack, or trade for another kind | Take them all | Nothing |
| `tray`, at the front left | Take the cut gems | Take the cut gems | Take the cut gems |
| `mark_0` to `mark_6`, over it | Hold for 20 ticks to cut | The same | The same |

`send`, an arrow beside the tray, is there while a cut gem lies on it and a staff that can be read stands on a [stand](#the-staff-stand) near by: [below](#sending-a-cut-gem).

A click on the block itself lays raw gems or adds to the same kind, and does nothing else.

- **The arc is each player's own** (`CuttingMarks`): the cuts they know for this gem, the lightest first, then one mark that says how many more there are, without a name. More than seven marks are on pages, and then both ends turn them. It comes to a player within 5 blocks and goes beyond 6.5.
- **A cut's caption** says on which faces of a staff it would work: the one in the main hand, else the player's own on a [stand](#the-staff-stand) near by, else the nearest there, which is marked. A face whose gem the game can't read is not named, since nothing takes its place. That is asked before the hold, since a cut is final.
- **A cut** spends one raw gem and lays one cut gem on the tray, with all the raw one had on it. Whoever may not both take from the block and lay on it may not cut. It is refused before the hold while another cut lies on the tray or the tray is full. It is asked again when the hold is over, so of two players who are done with the last raw gem at once the second gets nothing. Another kind of raw gem laid there ends a hold.

### Sending A Cut Gem

A click on the arrow sends one gem from the tray to a face of a staff on a stand near by, by Helve's rules (`suite/helve/docs/sending.md`): a right click sends, a left click points at the next place, and one that holds something is never proposed.

- **Which face:** an empty one whose glyph works with the gem, then any other empty one, then the full ones. The player's own staff goes before other staves. A face whose gem the game can't read is not among them, nor a full one on a stand the player may lay on but not take from.
- **The words** name the staff and the face, and what the gem would come to there; for a full face, what it would replace. That one goes to the player, as when a gem is set by hand.
- **None is named,** with the reason, on a staff that has the spell already, on one that a later version wrote, and on a stand the player [may not touch](#who-may-touch-it). Both blocks are asked again as the gem goes.

## The Attuning Stone

It holds nothing: the staff stays in the hand. Its one part is `stone`, over the block, and a click on the block itself does nothing. It is a block of its own and stands in no tag, so a pack that puts it in `#cantrip:recharge_sites` gives it that way of filling too.

- **A click with your own staff** fills it, as at a [recharge site](playable-core.md).
- **Another staff is held to it** for 20 ticks and is then yours; let go earlier, or with another staff in the hand by then, nothing happens. It is not filled by that, and holding the staff before it there again undoes it, with what was spent of it still spent.
- **The main hand decides.** With that empty, your own staff in the off hand is filled. A staff that a later version of Cantrip wrote is refused.
- **Its caption** says which of the two would happen, names the staff that is yours now only if you carry it, and, while it has a line left, warns of the first worn curio whose other half isn't worn. With another staff in the hand and one that is yours already, it has none left.

## The Reading Stand

The spellbook lies open on it. It holds nothing, and the book looks the same to everybody. **Each reader has it open at a page of their own,** kept on the server while the block is loaded and never saved.

| Part | Click | With a gem in the hand, cut or uncut |
|---|---|---|
| `right`, and the block itself | Turn to the next page | Open the page of that gem's type; at that page, turn on |
| `left` | Turn back | The same; at that page, turn back |
| `mark_0`, `mark_1`, `mark_2`, the bookmarks | Open the first page of the cuts, the glyphs, or what you wear | The same |

- **Its pages** (`ReadingBook`): one for each gem type that has cuts, with each known cut and what every glyph does with it; one for each glyph, with the list a [stand's page](#its-page) has; and one for what the reader wears, with the half that is missing. A cut not found yet is only counted.
- **It is read by [looking closer](../../helve/docs/looking-closer.md)** (M). Without that, a half of the book names its page, which one it is of how many, and what a click does. A bookmark's page lists its chapter.
- The spellbook item shows the cuts and what is worn anywhere, on its own screen ([Playable Core](playable-core.md)).

## Who May Touch It

Each act asks `WorkshopEntity.mayTouch`: the game's spawn protection and world border (a click on a part never meets the game's own check), then whether a stint has claimed the place for the use button, then every touch guard of Heddle's, with the asker `cantrip:workshop`. The block itself is asked again at each click, whatever its words said before; and Helve refuses a click on a part that has changed since the player saw it. On a stand a gem that changes marks its own face alone: by its shaft, head or grip the staff can still be taken.

A click on a part fires none of NeoForge's block clicks, so a mod that guards land by that event alone is not asked: it needs a touch guard. A machine's hand does nothing here. A command that moves or replaces the block empties it first, as it does a chest.

## Placeholders

The turning ring (`assets/cantrip/models/heddle_prop/turning_ring.json`), the empty socket (light grey stained glass), the mark (a spyglass), the arc's pane and arrows, the block of amethyst over the stone, the book (`heddle_prop/book_half.json`) and its bookmarks of wool, every sound (item frame, amethyst, beacon and a page of a book) and every size in `StandShape`, `CuttingShape` and `ReadingEntity` are placeholders.
