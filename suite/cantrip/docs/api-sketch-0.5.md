# Cantrip 0.5.0: the signatures sketch (building a staff)

The design record for B-220, written before its code: segment 4 of [Cantrip's contract](../../../knowledge/apis/suite-cantrip.md), section 7. It builds the contract's 3.8, 3.9 and 3.3's channelled spells on 0.4.0 (B-212, on `main`). Numbers in brackets, **[C 3.8]**, are the contract's sections. **[read]** is a fact read for this page in NeoForge 21.1.265's patched game source, in LDLib2's source at 2.2.49 (`reference/source/ldlib2`, the installed version) or in the installed Curios 9.6.1 jar; everything else is this page's design. Nothing here has run.

**What he will do with it** [C 7]: cut gems and swap them by hand, put curios on and read their effects, compare two staves. His question: do two staves play differently against the same enemies, and can a broken combination be found? Every part, number and picture is a placeholder: "everything now is just placeholder for testing" (the author, 2026-12-16).

The layout is drawn in [station-mockup.html](station-mockup.html), at the size it has in the game.

## 1. What is new, at a glance

| Part | Where | Side |
|---|---|---|
| `WorkstationBlock`, `SpellbookItem` | `api.block`, `api.item`: the pack registers them | both |
| `station.*`: the block entity, its slots, the screen's frame, the view it is sent | common | both |
| `station.Preview`, `engine.Reach`, `station.Codex` | pure: no game, plain tests | |
| `client.station.*`: what the screen draws, the codex | client | client |
| `cast.Channels`, `engine.Channelled` | a held spell | server; the engine half pure |
| `client.ChannelClient`, a piece on Heddle's row | | client |
| `staff.WornCurios` | what is worn, as parts' IDs | server |

## 2. The workstation

### 2.1 The block

```java
public class WorkstationBlock extends Block implements EntityBlock, BlockUIMenuType.BlockUI {
    public WorkstationBlock(Properties p);
    // everything below is handed to BlockHooks, an interface in the api that Cantrip's core fills, as ItemHooks is
    InteractionResult useWithoutItem(...); ItemInteractionResult useItemOn(...);
    BlockEntity newBlockEntity(...); void onRemove(...); ModularUI createUI(BlockUIHolder h); boolean stillValid(BlockUIHolder h);
}
```

- **The block entity's type is Cantrip's** (`cantrip:workstation`), and takes in every registered `WorkstationBlock` through `BlockEntityTypeAddBlocksEvent` **[read]**, since the block itself is the pack's.
- **It holds three stacks:** the staff on the bench, a second staff to compare, raw gems. They stay in it when the screen closes, and drop when it is broken. Several players may open one: they see the same stacks, each with a choice and a preview of their own. No hopper reaches them (it offers no item handler) **[default]**.
- **`stillValid` is the game's own question,** `Container.stillValidBlockEntity`: this very block entity, within reach. LDLib2's asks only whether the same block is there **[read]**, so a screen would work from across the world, and one block put in another's place in the same tick would leave a menu on stacks that are gone.
- **A recharge site** [C 2.7]: a use with the attuned staff in either hand restores its spells by each profile's `site`, then opens the screen. Any other block in `cantrip:recharge_sites` does the same and opens nothing; the click is used up on both sides, or the staff would cast at the shrine as well. A place a stint has claimed is the stint's: the claim is asked first, and then nothing is restored or opened.
- Sneaking with an item in hand places blocks against it, as the game does for every such block.

### 2.2 Its slots

The screen is LDLib2's container menu, so every slot is one of the game's own `Slot`s and every click goes through `AbstractContainerMenu.clicked`. That is what a headless row drives.

| Slot | Takes | Its stack |
|---|---|---|
| Bench | a `StaffItem`, one | the block entity's |
| Compare | a `StaffItem`, one | the block entity's |
| Faces 1 to 4 | a cut gem whose spell is on no other face | **a window on the bench staff's component** |
| Raw | an item some gem type names as `raw` | the block entity's |
| Cut | nothing | **worked out:** the raw gem cut into the chosen spell |
| The inventory | | the player's |

- **A face slot** (`FaceSlot`) reads the gem out of the staff and writes by `StaffEdits.gem`, the rule the command uses. There is one copy of the truth. **`mayPlace` is exactly that rule's answer:** the game splits the stack in the hand before it writes, so a refusal as late as the write would lose the gem. A gem the game cannot read can be neither taken nor replaced (`StaffEdits.gem` refuses it from now on, for the command too); a staff of a later format refuses everything. Compare's faces are shown, not slots.
- **The cut slot** (`CutSlot`) works like the game's stonecutter: choosing a spell shows the cut gem, and taking it uses up one raw gem. Nothing is stored in it, so two players cannot take one gem twice. **Where the raw gem is spent is the one trap.** The game empties a slot in three ways **[read: `AbstractContainerMenu.doClick`, `Slot.tryRemove`; LDLib2's `quickMoveStack`]**: a plain click, a throw and a gather call `remove`, then `setByPlayer(EMPTY)` only if the slot is then empty, then `onTake`; a number key calls `setByPlayer(EMPTY)`, then `onTake`, and never `remove`; LDLib2's shift-click calls `setByPlayer(EMPTY)` and neither of the others. So one raw gem is spent in `remove`, and one in `setByPlayer(EMPTY)` **when the slot still has something to give**, and never in `onTake`. `set`, which the network calls on a client, spends nothing. Three conditions: "something to give" is worked out from the raw gem and the choice, never from a stack handed out before (a shift-click and a number key empty or keep that very stack); `getItem` gives a fresh stack each time; and it is the two-argument `setByPlayer` that is overridden, which `tryRemove` calls directly. A gather (double click with the same cut gem in hand) takes from it as a click does. On the client it is an ordinary stored stack the server fills, since no message tells the client the choice. One row for each of the ways.
- **The cut gem keeps what the raw one had** [C 2.6]: `transmuteCopy` to the gem type's `cut` item with `cantrip:cut_gem` added, so a grade another mod put on it goes along.
- **Shift-click:** a staff goes to the bench, then to compare; a raw gem to raw; a cut gem to the first face that takes it. From the station everything goes to the inventory. That order is the order of the slots and nothing else: LDLib2's styles, its quick-move priority among them, are never worked out on a server **[read]**.
- **The client runs the same slots** on containers of its own, filled by the game's slot messages in slot order. A face's message may come before its staff's; since a face writes into whatever staff is there and the staff's own message then replaces it whole, the end is right either way.

### 2.3 What the player does besides moving stacks

```java
record StationRequest(int container, Act act, Optional<ResourceLocation> spell)   // to the server, "cantrip:station"
enum Act { CHOOSE, ATTUNE, EXCHANGE }
```

- `CHOOSE`: the cut slot shows this spell. Refused unless the player knows it and it is a cut of the raw gem lying there; a choice that no longer fits is dropped.
- `ATTUNE`: the bench staff becomes this player's [C 3.2], by `CantripItems.attune`.
- `EXCHANGE`: bench and compare change places, so either of two staves can be worked on.

Each is answered only while the player's open menu is that container and still valid. Anything else is ignored.

### 2.4 The preview

Computed on the server and **sent whenever what it depends on has changed, with no request**: the server holds the menu, so it knows both staves, the chosen cut, the gem on the cursor and what is worn. The contract's `cantrip:preview_request` [C 4] falls away: opening the screen is the request, and no answer can be late or meant for another state.

```java
record StationView(int container, List<Optional<StaffView>> staves, Optional<Considered> considered, List<WornEffect> worn)   // "cantrip:preview"
record StaffView(boolean yours, Optional<ID> frame, wood, enchantment, List<FaceWork> faces, List<BonusReach> bonuses)
record FaceWork(Optional<ID> spell, Optional<ID> glyph, Design design, List<ID> tags, List<ID> damageTypes, Map<ID, BigDecimal> stats)
record BonusReach(boolean wood, Bonus.Scope scope, Optional<ID> of, ID stat, BigDecimal percent, BigDecimal flat, int faces)
record Considered(ID spell, List<Set> faces)            // a gem about to be set: the one on the cursor, else the chosen cut
record Set(State state, Map<ID, BigDecimal> stats)      // WORKS, SLEEPS, PLAIN (no glyph), ELSEWHERE (on another face)
record WornEffect(ID effect, List<ID> sources, List<ID> results)
```

- **The same code as a cast.** `Battle.previewed(UUID who, Loadout l, int slot)` runs the pipeline on a loadout made from the staff in the slot, with a version of its own from `Staves`' one counter, so no cached spell of the staff in the player's hand answers for it. **Statuses are left out** **[default]**: the screen says what the staff does, not what a chill on the player makes of it this second.
- **`engine.Reach`** [C 2.5, 3.8]: for each bonus of the frame and the wood, how many faces it reaches: its scope fits the tags after the pair's stage **and** the spell has the stat. Pure.
- **`Curios.worn`:** every effect with something worn of it, and what is worn of each half; whole when both are there. Pure, beside `Curios.join`, and a test holds the two to each other: an effect is whole here exactly when `join` makes it.
- **When:** looked at once a tick for each open station, by identity of the stacks' components, the cursor's gem (the stack, not only its spell: a pair's numbers may read the gem), the choice, which staff the player is attuned to, the worn lists and the files' generation. Only a change is worked out again, under a new version: one a tick would fill the pipeline's cache and empty it for everyone. Equal views are not sent twice.
- **The charges are not shown as a count** but as the maximum: a staff lying on the bench is not being borne.

### 2.5 The warnings [C 3.8], each a line, none a refusal

1. On a face, for the gem considered or the gem set: "the glyph sleeps: casts plain".
2. For each frame or wood bonus: "Fire damage +25%: 2 of 4 faces", in red at 0.
3. For each worn half: "Chain: nothing worn adds to it" or "Chain: nothing worn starts it".
4. A staff whose log has no wood file [C 2.5]: "Wood: none that gives anything".

### 2.6 A glyph's list ("148 - A")

`Codex.glyph(PartsValue, Set<ID> known, ID glyph) -> List<GlyphLine(gem, works, of, List<Optional<ID>> cuts)>`: every gem type with at least one cut the glyph works with, "3 of 5"; a known cut by name with what the pair does, an unknown one a blank line. **Under it the staff's own four faces,** each works, sleeps or empty for this glyph [C 3.8], from the view's spells and the same parts. Shown for the glyph of the face the player points at; and as the glyph's own lines wherever it is named (`StaffLines.glyph`). **There is no glyph item and no component for one yet,** so Heddle's describer, which hangs on a component type **[built: describers.md]**, has nothing to describe: it comes with whatever the tracing station shows (segment 6). Carving's two warnings wait for the same station [C 3.8].

## 3. The screen

LDLib2's elements, built twice from one method: on the server for its slots alone, on the client with everything drawn.

- **`station.StationFrame.build(holder)`** (common) makes the tree with fixed sizes and IDs, and the slots in a fixed order; **`client.station.StationScreen.dress(frame)`** fills the rest. It is called through a hook the client sets, as `Messages.client` is, so no client class is named from common code, **and only when the player's level is the client's:** in single player both sides build the tree in one program, and the hook is there for both. It adds no slot and moves none: their numbers follow the tree.
- **Size: 384 by 236** GUI pixels, which fits a window of 1280 by 720 at his own scale of 3 (427 by 240). At scale 3 the game goes down to 960 by 720, where it would not fit; a narrower window gets the two thirds of its scale that does. His `options.txt` has scale 3. **Its text is drawn at two thirds** (LDLib2's `fontSize` 6 of 9): a letter is then about 4 pixels wide, and each of the font's dots is exactly 2 of the screen's at scale 3, so it stays sharp; at the full size the faces' lines do not fit. That is the price of one screen, and the first thing put to him.
- **Never rebuilt while it is open:** lines are changed in place, so a button does not move from under the mouse. Lists that can grow (a gem's cuts, the warnings, the codex) scroll in a box of fixed size.
- **The face the mouse is on** decides what the right-hand panel shows; none, the last one. Client only.
- Words are translations with a fallback, as `StaffLines.name` does.

**The codex** [C 3.8] is one element, `client.station.CodexView`, shown over the workstation's middle by a button, and alone in a screen of its own (`ModularUIScreen`) from the **spellbook**, whose use opens it on the client with no word to the server. It lists the gem types; under each the cuts known, by name, and the unknown as a count; under a cut, every glyph with a design for it and what the pair does. All of it is worked out from what the client has been sent and the player's own known cuts, by the pure `Codex`.

**What a pair does, in words:** the translation `cantrip.pair.<namespace>.<path>` if there is one, else made from its file: "+2 projectiles, -2 damage; adds Ice; leaves chill". So a pair without a writer's line still says something true.

## 4. What the client is told of the parts

The channel `cantrip:parts` [0.4.0] grows, and two join it, each under Heddle's 64 KiB [C 4]:

| Channel | Holds |
|---|---|
| `cantrip:parts` | as now, with each spell's gem type and level, each gem type's raw and cut items and colour, the glyphs |
| `cantrip:pairs` | for each pair: its stat changes, added damage types and other tags, names of added pieces and statuses, the settings of the spell's own pieces it changes (by their names in the file: "longer by: 60"), whether it has triggers |
| `cantrip:curios` | for each source and result: its items (or tag) and its effect |

The contract names six channels; spells and gems stay in `parts`, since they are a line each and always read together.

**Not secret:** every client has every spell's ID, known or not, as it has all the game's recipes. The screen hides what is not known; a player who reads network messages can see it.

## 5. Known cuts

`CasterData.known` is there since 0.4.0, saved and sent. `withKnown(Set)` joins it, and:

| Command | Level | What |
|---|---|---|
| `/cantrip learn <spell>\|all` | 2 | The caller knows this cut, or every cut |
| `/cantrip forget <spell>\|all` | 2 | And no longer |

Finding cuts in dungeons is segment 6's. Setting a gem asks nothing of what is known: a cut gem from a friend works.

## 6. Curios worn

`staff.WornCurios.of(ServerPlayer) -> Worn(List<ID> sources, List<ID> results)`: the stacks of `HeddleApi.worn().of(player)` **in the group `curios` only** [C 3.9], each matched to the files that name its item or its tag; an item may be both. Cantrip names nothing of Curios.

- **Read when it can have changed:** at `WornChangeEvent`, when a player arrives (a login, a respawn), and after a reload. Not each tick.
- **`Staves` gives a loadout to whoever has a staff or wears a curio:** with no staff on them the faces are empty [0.1.0's `Loadout` says so already], and the effects work, since "a curio counts whenever it is worn" [C 2.9]. `Bearing` takes the worn lists beside the staff's parts; a change of either is a new version.
- **A player with curios alone** still has no book of charges and casts nothing: `staves.bearing` stays what says so.
- **The tooltip,** on any item a source or a result names, by `ItemTooltipEvent` from the `cantrip:curios` channel: the effect it makes or adds to, its words (`cantrip.curio_source.<namespace>.<path>`, or the file's ID), and which worn curios it meets: "With: Test Band" or "Nothing you wear adds to it". Read on the client from `HeddleApi.worn()`, which answers there too.

## 7. Channelled spells

**A spell with a `cast_time` is held** [C 3.3]. How it uses the time is the file's one new key:

```json
{ "stats": { "cast_time": 30 }, "channel": "windup" }
{ "stats": { "cast_time": 60, "pulse": 10 }, "channel": "stream" }
```

| | `windup` (the default) | `stream` |
|---|---|---|
| While held | nothing yet; the bar fills | the cast piece runs at once and again every `pulse` ticks, while some of its time is left: 60 by 10 is six, and nothing lands on the last tick; the bar empties |
| At the end | the spell is cast, as an instant one is | it ends |
| Let go early | nothing happens, nothing is spent | it ends there |
| The charge | spent when it goes off | spent at the start |
| Recovery and cooldown | from the cast | from the end |

- **The loader:** `channel` without `cast_time` is refused; a stream needs `pulse`, and its piece may not be one of those refused in a pulse (`NOT_IN_PULSES`: a zone, a summon, a blink, a free cast), for the same reason. `cast_time` with no `channel` is a wind-up, so a pair that gives a plain spell a `cast_time` makes it one.
- **The engine** (pure). A wind-up ends in the ordinary `cast`. A stream is `Optional<Stream> open(Combatant, slot, spends)`, which spends and fires `cantrip:cast` as `cast` does, `pulse(Stream)`, and `close(Stream)`. **`open` sets the recovery and the cooldown as if the stream will be held to its end; `close` pulls them in to now.** So whatever cuts it off without a word (a crash, a staff thrown as its bearer logs out) leaves the longer wait, never a shorter one. Its pulses share the cast's record; each has a key base of its own number, so the ledger does not take a slow bolt of one pulse for a repeat of the next. **The first pulse is an ordinary hit, the later ones are periodic** [C 2.9], so a channel sets triggers off as one cast does, and only a trigger that asks for pulses hears the rest. A free cast of a held spell (a trigger's) runs its tree once, at once.
- **`Channels`** (server) keeps one for each player: the press, the face, the hand, the staff's ID and its parts (not the loadout's version, which a ring put on changes too), and when it ends, which is its own to say; Heddle is given no end time. It is an activity of Heddle's, `cantrip:channel`: band 10, claims `Claims.USE`, one at a time, and, set by hand since neither is the default, ends when outranked and on a reload; it ends on death, logout and travel.
  - **At a logout it ends itself first,** at `HIGH`: Heddle's listener comes at `LOWEST`, after `Staves` has written the staff. After any end the staff is written at once, and `close` is asked of the battle of the level the player is in now.
  - After a crash Heddle tells of the end of a channel nobody knows any more: nothing is done.
  - **A stint begun mid-channel ends it:** Stint's session is band 20 and claims `USE` **[built]**; Cantrip is told `OUTRANKED`.
  - **The other way:** while a session runs, `begin` is refused, and the press is answered `CLAIMED`.
  - It also ends when the staff leaves the hand, its parts change, or its caster is silenced.
  - It goes on when the player turns to a stint's place [C 3.3]; a press there is the stint's.
  - Being hurt does not end it **[default]**.
- **What is asked when:** a stint's claim at the press alone, so a wind-up that has turned to a vein still goes off [C 3.3]; a place to land at the end of a wind-up, and then with nothing spent if there is none.
- **Its caster is shown every pulse but the first by the server:** the effects and the sound of a paid cast leave the caster out, whose client has shown them; of a later pulse it has shown nothing.
- **Aim** is the look of each moment: at the end for a wind-up, at each pulse for a stream. Between presses the server has the look from the player's own movement messages.
- **Another press while one runs** waits its turn like a press in the recovery, and the same face's does nothing [C 3.3].

**Holding and letting go.** `cantrip:release(int press)` goes from the client the moment the button or key is up, a screen opens or the window loses focus. **The game's own "using an item" is not used:** the client lets go of it by itself whenever the use button is up (`Minecraft.handleKeybinds`) **[read]**, so a channel held by one of the four keys would end at once. Its slowdown is given instead, by the same factor (0.2) in `MovementInputUpdateEvent`, to both ways of holding alike, and not while riding, as the game does. **While the button is held the game goes on using what is looked at every 4 ticks, blocks before the item** **[read: `Minecraft.handleKeybinds`, `startUseItem`]**: a stream swept over a chest would open it. So while a channel held by the button runs, the client cancels the use (`InputEvent.InteractionKeyMappingTriggered`).
- **A release drops a press still waiting in the recovery only if its spell is a held one,** which the server decides: an instant spell's key is always let go at once, and a quick roll over four keys must still cast all four. A stream's release is always sent, also once the client's own bar is full: its clock may run ahead of the server's, and the stream would go on with nobody holding it. A wind-up's is held back for 10 ticks from the moment its bar is full, or one let go as it fills would be lost by a tick; if its `CAST` comes in that time, no release is sent at all.

**Answers:** `CHANNEL` (begun; `waits` is its length) and `ENDED` (over without a cast: let go, run out, or broken off) join `Answer`. A wind-up that goes off answers `CAST`. The network version becomes 2. `FaceView` gains how the spell is held, its `cast_time` and its `pulse`.

**What the client counts** (`HandCount`): a stream's `CHANNEL` counts as its cast (the charge is gone, once); a wind-up's press is sent as not shown, and shown when its `CAST` comes; while a channel runs every other press is a press in the recovery, so nothing is shown that the server keeps waiting; a press under a channel does not lapse while the channel runs, and is let go 100 ticks past its end if no answer has come. The bar has its own copy of the press, so an `ENDED` for a press the count has let go still ends it.

**The bar** is a piece on Heddle's HUD row [C 3.7], 40 by 5: it fills for a wind-up, empties for a stream, in the spell's colour, with a mark at each pulse. It starts at the press and is put right by the answer.

## 8. LDLib2, required

- `neoforge.mods.toml`: `ldlib2`, required, `[2.2.49,)`, both sides.
- `tools/suite.js`: Cantrip's entry gains `compileAgainst: ['ldlib2']` and `requiresOutside: { ldlib2: { prefixes: ['com/lowdragmc/lowdraglib2/', 'dev/vfyjxf/taffy/'], clientPrefixes: [...] } }`, the client ones being `client/`, `gui/ui/rendering/`, `gui/ui/window/` and `gui/hud/` under LDLib2's own. Taffy is the layout library LDLib2 carries inside its jar and shows in its own signatures (`AlignContent`, `FlexDirection`) **[read]**; it and Yoga, which the same signatures name beside it, lie inside LDLib2's jar, so `cantrip/build.gradle` takes both out of it to compile against. No other mod's entry changes.
- **What the check will not see:** `gui/holder/` holds both the menu and the client's screens, so it cannot be a client prefix. Common code naming `ModularUIScreen` is caught by the bare server only.
- **The mutants:** "Cantrip requires LDLib2 before its allowance is written" is turned round into two: Cantrip naming a class of LDLib2's client package from common code, and Cantrip requiring a second outside mod. Knack's "an outside mod required without an allowance" stays and shows the allowance is Cantrip's alone.
- A bare run is Heddle, LDLib2 and Cantrip; the tool adds the jar from the allowance by itself.

## 9. The pack's side

All under `faetouched`, plain names, placeholders.

- **Registered** in `startup_scripts/faetouched_cantrip.js`: the block and its item `faetouched:cantrip_workstation`; `faetouched:cantrip_raw_j1` to `_j5`; `faetouched:cantrip_spellbook`; the seven curios `faetouched:cantrip_o1` to `_o3` and `_r1` to `_r4`, as plain items.
- **Data** by `prototypes/magic/pack-slice.js`: the raw gems in the gem files, the curios with their effects and the two statuses left out until now, the curios' item tags of Curios' own, and the block's tool tag (an axe). The block's loot table is a file of its own beside them. Which Curios slots a player has in the pack is read from the server before the tag is chosen.
- **Two channelled spells,** S7 (a wind-up burst, a cut of J1) and S8 (a stream of lines, a cut of J3). They go in Cantrip's test slice beside the others. The contract's section 5 gives its figures for S1 to S6, and the random-loadout test draws from those six, so no figure of damage or charges moves; two lines of it on how many cuts there are do (5.1 and L6's in 5.2), and are put right with the contract. **The same holds for a pack's own check, `node tools/suite.js staves`:** it leaves held spells out, since its staves cast as fast as they may and how long a hand holds one is not modelled. So it says nothing of them, and they are judged by hand until it does.
- **`/cantrip test station`** (the pens script): a workstation in front of the player, both ready staves, raw gems of each type, the curios, the book, every cut learned but S6, so that there is one the player does not know.
- **Art:** 16 by 16, by `tools/placeholder-art.mjs`.

## 10. Tests

**Plain:** `Reach` (a bonus whose tag fits and whose stat is missing reaches nothing; a tag a pair added counts); `worn` against `join`; `Codex` (counts, blanks, a gem with no cut that works is absent); the pair's words; the loader's rules for `channel`; the stream in the engine (one charge, its pulses' hits, first ordinary and later periodic, recovery from the end, a slow bolt of each pulse lands); a wind-up's charge; the messages' forms; `HandCount` with a channel (another key pressed during it shows nothing; a stream's charge is taken once; a long wind-up does not lapse). A mutant for each rule.

**Rows on a bare server** (Heddle, LDLib2, Cantrip), with the stand-in clicking the real menu:

| Row | Holds |
|---|---|
| `station-open`, `station-far` | The menu opens for a staff in hand; a player moved away is closed out and their requests ignored |
| `station-cut-click`, `-shift`, `-number`, `-throw`, `-gather`, `-two-players` | One raw gem for one cut, each way of taking it; no gem from nothing; the raw gem's other components kept |
| `station-cut-unknown` | A cut not known cannot be chosen |
| `station-gem-set`, `-swap`, `-twice`, `-unreadable`, `-newer` | Faces by hand; the charges spent stay |
| `station-keep`, `station-break` | What lies in it through a save; dropped when broken |
| `station-numbers` | **The view's numbers are those of the cast:** each face against `battle.resolve` for the same staff in hand, for both ready staves, the player free of statuses; and with a status on them the view does not move while `resolve` does |
| `station-compare`, `station-considered`, `station-warnings`, `station-attune` | |
| `site-recharge` | By profile; not with another staff; not at a claimed place |
| `channel-windup`, `-early`, `-stream`, `-stream-early` | What is spent and when, what lands; the caster is sent the second pulse and every later one, and not the first |
| `channel-outranked`, `channel-refused` | A session of band 20 that claims `USE`, both ways round, with a test kind of the rows' own |
| `channel-hand`, `-silence`, `-death`, `-logout`, `-kept` | Each way it ends; `-logout` logs in again and finds the waits whole; `-kept`: a release drops a held spell's waiting press and leaves an instant one's |

**With Curios** (the same server and the Curios jar, put on by Curios' own `/curios replace`): `worn-on-off` (the loadout, the view and the effect follow), `worn-no-staff`, `worn-armour` (not counted), `worn-login`. The test slice gives the player a Curios slot by data. Without Curios the same run shows nothing is worn and nothing fails.

**Marks and faults** (rule 8): `cast_time`, `channel`, a gem's `raw` and `cut`, a curio's `items`, a profile's `site`, and the behaviours without a key (the distance, one raw gem a cut, a release, a stint's rank).

**The pack's half:** module `C` gains `C2`: the commands of section 9, gems cut and set through the menu, a curio on and off in the pack's own slots, a vein's stint begun in a channel and a channel refused in a stint. Then one full-pack run.

**Rows drive the server's slots only,** and a bare server cannot show that single player builds both trees in one program. **Only his client shows:** the station in single player at all, the screen, its text and fit, the codex, the tooltips, the bar, holding with a key and a button, a stream swept over a door, letting go just as the bar fills.

## 11. The slices

| Slice | Holds |
|---|---|
| **1. Worn** | Section 6 but its tooltip; `Curios.worn` |
| **2. Held** | Section 7, server and engine, then the client |
| **3. The rules behind the screen** | `Reach`, `Codex`, the pair's words, the channels of section 4, known cuts |
| **4. The station** | LDLib2 in the build, the block, its entity and slots, requests, the view; no look |
| **5. The screen** | After his answer on the layout: the frame dressed, the codex, the spellbook, the tooltips; an independent read of draw state and input |
| **6. The pack** | Section 9, `C2`, a full-pack run |
| **7. Closing** | Marks, faults, mutants, pages, the contract, his pass |

## 12. Defaults taken, his to overrule

1. What lies in the station stays there, and everyone who opens it sees the same.
2. The preview leaves out what is on the player at the moment.
3. A wind-up let go early, or with nowhere to land at its end, costs nothing; a stream costs its charge at the start.
4. Being hurt does not break a held spell.
5. A held spell slows you as drawing a bow does.
6. Setting a gem does not ask whether you know its cut.
7. A pulse after the first sets off only the curios that ask for pulses.

## 13. Left out, and where it goes

- Glyph, frame, wood and enchantment by hand; the glyph as a thing with a description of its own; carving's warnings: segment 6.
- A gem's grade making a better spell (150 A): no grade exists yet; the key in a spell's file comes with the gems' own work.
- The outcome `cantrip:cut_gem` [C 2.6, 7.3]: it comes with its four siblings, which a stint's yield runs. An outcome works on a stack in place and cannot make it another item, which a cut gem is; segment 6 settles that with Stint. `Cutting.cut` is ready for it.
- Whole effects in `cantrip:loadout` [C 4]: the HUD shows none; the station's view and the tooltips say them.
- The gemcutting station of its own ("We will likely have a specific gemcutting station and stint later."): later.

## 14. What the analyst changed

An analyst read this page and the first of its code against the engine, Heddle, LDLib2 and the game's source (2026-12-16). Worked in above: a stream's waits lost at a logout; a client that showed casts the server was keeping; a caster who saw only the first pulse; a held button that went on opening doors; a release that would have broken the quick roll over four keys; a claim asked twice; two libraries inside LDLib2's jar that the build could not see; a client hook that single player would have run on the server; the conditions under which the cut slot gives no gem away; what the preview must watch; and five rows that could have passed with the thing broken.
