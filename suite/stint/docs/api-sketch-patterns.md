# Stint: the pattern editor (the signatures sketch, additive)

On paper first: what backlog item B-197 builds. The author's words and his tool list are in that item; his four choices are questions 130 to 133 in `reference/research/2026-12-12-author-answers.md`: a command places an editing block for him alone; a pattern is named with a command and becomes a file in the pack, its school and slot count added later; the log is two blocks tall; a pasted or moved selection merges with what it lands on, and one undo takes the whole thing back. The release takes the next free Stint version at its merge (B-182 holds 0.8.0, B-199 0.9.0).

Everything marked **(pick)** is this sketch's own choice, not the author's.

**Revised after an analyst's check against the code and a review (2026-12-15).** What changed: a press belongs to whoever took it until its button comes up, and is taken from the mouse itself (4.1); an adding sweep aims at the log as it stood at the press (4.1); the turned view has its own angle conversion and pose (4.6); a drawn body carries a counter of the client's own (4.6); the floating piece replaces what it covers in the drawing (4.5); the wire's answers, their time limit and a bucket in place of eight messages a tick (6); one size of pattern (7.1); the tall piece's anchor, its `place`, and what `ready` accepts (7.4, 7.5); the schemas (2).

## 1. The shape in one paragraph

A **pattern** is the set of cells a carver keeps: a `CellMask` of 16 x 32 x 16 cells, in a data file `data/<ns>/stint/pattern/<path>.json`. `/stint pattern place` puts down a **pattern editor**, a block holding such a mask. An operator edits it in the world: left takes cells, right adds them, with a shape (a cube of 1, 2 or 3, a line, a plane). Every edit, whatever tool made it, reaches the server as one thing: *these cells off, these cells on*. `/stint pattern save <id>` writes the file and makes the pattern known at once. `stint:carve` takes a pattern by ID as its guide, on a workpiece that may now stand two blocks tall.

## 2. Where it lives

**In Stint, in packages of its own**: `dev.acemagex.stint.pattern` (common) and `dev.acemagex.stint.client.pattern` (client). Not a mod of its own: `stint:carve` must read the pattern files, so their format, loader and store are Stint's in any case; a separate editor mod could reach them only through a new public api written for it alone (rule 1 and rule 2 of `suite/README.md`), and would need its own jar, schemas and bare-server round. Nothing joins the public api: Cantrip names a pattern by ID in data.

Shared files change by a line or a few each: `Stint.java` (`Patterns.register(modBus, container)`), `StintClient.java` (`EditorClient.register(modBus)`), `StintLoader` (none: the pattern store is a reload listener of its own), `CarveStep`, `CarveClient`, `Workpiece`, `WorkpiecesImpl` (section 7). The data formats' schemas change too: a new `pattern.schema.json`, its entry in `kinds.json` (with rule 8's marks) and two keys of carve's `guide` in `sequence.schema.json`. `Payloads` and `StintCommands` do not change, and `Engine` by one log line (7.5): the editor registers its own payloads under a registrar version of its own, and its own `/stint pattern` branch (Brigadier merges two registrations of one literal; both ask level 2 or more at the root).

## 3. The pure half (no game, plain tests)

All in `stint.pattern`, on `CellMask` and cell indices; coordinates are cells in the grid's frame.

```java
/** The log in cells: 16 x 32 x 16, and Heddle's index for each. */
record Size(int nx, int ny, int nz) { }

/** A shape the tool works with. */
enum Shape { CELL(1), CUBE_2(2), CUBE_3(3), LINE(0), PLANE(0); boolean twoPoints(); }

final class PatternShapes {
    /** The n-cube at a cell by the face it was aimed at: into the material (take, select) or out of it (add); clipped to the grid. */
    static IntList cube(Size size, int cell, Direction face, int n, boolean leanA, boolean leanB, boolean outward);
    /** The thin line between two cells, both included: one cell for each step along its longest axis. */
    static IntList line(Size size, int from, int to);
    /** The rectangle between two cells of one layer, one cell thick; `axis` is across it. */
    static IntList plane(Size size, int from, int to, Direction.Axis axis);
}

/** Where a ray meets the grid: a solid cell, else the backstop (section 4.2). */
record PatternAim(int cell, Direction face, Vec3 point, boolean backstop) {
    static Optional<PatternAim> cast(CellMask cells, Vec3 from, Vec3 to, Optional<Layer> layer);
    /** The cell of one layer the ray crosses, whatever stands before it: a plane's second corner. */
    static OptionalInt onLayer(Size size, Vec3 from, Vec3 to, Layer layer);
}
record Layer(Direction.Axis axis, int at) { }

/** Cells off the grid: lifted or pasted, turned, mirrored and moved, then placed. */
record Floating(List<Vec3i> cells, Vec3i pivot2, Turn turn, Vec3i moved, IntList lifted) {
    static Floating lift(Size size, IntList selection);      // a move: `lifted` are the cells it leaves
    static Floating paste(Size size, IntList copied);        // a copy, over the place it was copied from: nothing leaves
    Floating rotate(Direction.Axis axis, int quarters);
    Floating mirror(Direction.Axis axis);
    Floating move(int dx, int dy, int dz);
    Floating kept(Size size);                                // moved back inside where it fits
    IntList placed(Size size);                               // the cells it lands on
    int outside(Size size);                                  // cells off the log
}
/** One of the 48 signed permutations of the axes: a turn, or a turn and a mirror. */
record Turn(int[] axis, int[] sign) { Turn then(Turn next); Vec3i apply(Vec3i v); }

/** Undo and redo: the whole mask as it was before each stroke. */
final class EditHistory {
    static final int MAX = 200;
    CellMask cells();
    boolean edit(int stroke, IntList off, IntList on);       // off first, then on; false when nothing changed
    boolean undo();
    boolean redo();
    int undos();
    int redos();
}
```

- **Undo keeps whole masks** (1 KiB each, 200 KiB at most) rather than differences: nothing to invert, nothing to drift. Edits of one stroke (a held drag) share one entry; an undo or a redo ends the stroke. A new edit drops the redo side.
- **Turning never drifts.** A floating piece keeps its first cells and one `Turn`, and works out its place from them: a cell's centre is turned about the piece's own centre in doubled coordinates, and where the turned box cannot sit on whole cells (one side even, one odd) it is put on the lower side by a rule that depends on the `Turn` alone. So four quarter turns give the first cells back, and so do two mirrors.
- **Merging is the union:** `edit(stroke, lifted, placed)` takes the lifted cells off and puts the placed ones on, in one entry. So 133 A needs no code of its own.

## 4. Working in the world

### 4.1 Beginning, and what is whose

`/stint pattern place` places the block and begins editing for the player who typed it; a right-click on an editor begins again; the palette's Leave button, going more than 12 blocks off, and leaving the level end it. Editing is this client's own state: the tool, the selection, the clipboard, the layer, the view. The server holds the cells, the history, the name and whether it is saved.

**A press is the editor's when its ray is on the log's box and no nearer block or entity stands before it**, and it stays the editor's until its button comes up, wherever the crosshair goes; a press begun elsewhere never becomes one by sweeping onto the log (since 0.12.0 a box whose depth is looked for, or a face being moved, takes every press, 4.7). So presses are taken from `InputEvent.MouseButton.Pre` at the highest priority, and cancelled there, before they reach a key mapping: nothing is mined or placed behind the log, the palette opens over open air too (the game's own pick event is not fired for a miss), and a mod that stops an attack at its head (Better Combat) is not in the way. Attack, use and pick bound to keyboard keys do not work the editor; on the box they are only kept from acting. While editing, the game's outline of the editor's own block is not drawn, nor that of a block behind the log while the ray is on the log's box. A screen opened over a held button ends the sweep: the game sends the button's release to the screen. The editor's scroll listener comes before carving's.

| Input | What it does |
|---|---|
| Left, right | Take, add; with Select on, out of the selection, into it |
| Held and swept | A cube goes on at each new face, as in carving |
| Sneak and scroll | The next shape: 1, 2x2x2, 3x3x3, line, plane, and since 0.12.0 box and push/pull (his habit from carving) |
| Middle click | The palette (4.4) |
| `;` | Edit or Select |
| `,` and `.` | Undo, redo |
| Arrow keys, M, scroll while zoomed | Turn the log by quarter turns, zoom, its strength: the third trial's controls ("Zoom and rotate feels good") |

**An adding sweep aims at the log as it stood at the press.** Against the log as it grows, the next cell along would be the side of the cube just added, and the sweep would climb toward the player; so it lays one layer, however far it goes.

**(pick) Not Ctrl+Z:** NeoForge gives a pressed key to every active mapping on it (`KeyMappingLookup.getAll`), and Sophisticated Building's world undo is on Ctrl+Z in the author's `options.txt`, so undoing a cell would also undo his blocks. `;`, `,` and `.` are free there. All are `KeyMapping`s with a conflict context that is active only while editing, so he can rebind them.

### 4.2 Cells in empty air: the backstop

A ray that meets a solid cell aims at that cell and face, and adding goes on that face. A ray that meets none lands on the **backstop**: the inside of the log's box, where the ray leaves it. So cells can be put anywhere on the six inner walls of an empty log, and the cube grows inward, toward the player.

For the middle of the log, the palette's **Layer** puts the backstop at a layer instead: the one across the player's view through the log's middle; Ctrl and scroll moves it a cell at a time. Where no cell stands before it, the ray stops at the layer and the cell of the layer is the one aimed at. The log's box and the layer are drawn as thin frames.

### 4.3 Lines and planes: two points

The first press sets the first point and the button (take, add, select, take out); the cell is boxed in the button's colour. Until the second press the whole line or rectangle to the crosshair is drawn, cell by cell for a line and as one box for a plane, through the wood, with its size in the status line. The same button completes it; the other button drops it. An added line or plane runs through the empty cells in front of what is aimed at, a taken or selected one through the solid cells themselves. A plane lies across the face first pressed, so its second corner is read where the ray crosses that layer, whatever stands before it. A line's second point is any cell aimed at. Taking takes what is solid in the shape, selecting selects it.

### 4.4 The palette

A plain screen of the game's own buttons, no art: **Shape** (seven since 0.12.0), **Edit / Select**, **Selection** (Select all, Clear, Delete, Copy, Paste, Move), **Turn** (spin, roll, tip), **Mirror** (left-right, up-down, front-back), **Layer**, **Undo, Redo, Leave**. Turns and mirrors are named as the player sees the log now, and worked out to the grid's axis nearest that. Buttons that can do nothing now are greyed. It does not pause the game, and stays open after a turn, a mirror, an undo or a redo.

### 4.5 Selection, and the floating piece

A selection is a set of solid cells, built up by any shapes over any number of picks; a cell that is taken leaves it. It is drawn as Heddle's inner guide in the body (x-ray with its wireframe), so it shows through the wood.

Paste, Move, every turn and every mirror make a **floating piece** (a turn or mirror of a selection lifts it first): a second body, in another colour, drawn whole and through the wood. The log is drawn less the cells the piece was lifted from and those it covers, so the two never share a face, and its own selection is not shown meanwhile. While one floats: the arrows move it across the view (with Ctrl they turn the log, as ever), sneak and scroll moves it along the view, the palette turns and mirrors it, right places it, left drops it and nothing has happened. Placing is one edit and so one undo, and what was placed becomes the selection. It is kept inside the log where it fits; where it is longer than the log is wide, placing is refused with how many cells are outside **(pick: nothing is cut off silently)**.

When the log changes under them (an undo, a load, another operator), the selection loses the cells that are gone, and a lifted piece whose cells are gone is dropped.

### 4.6 What is drawn, by what

The log and the floating piece are Heddle `Drawing.Body`s in a scene `stint:pattern_editor`, with no pick: the editor casts its own ray, since Heddle's picker knows no backstop. The ray goes through the body's own pose (`AnchorFrames.posed` and `worldToModel`), so it meets what is drawn. The log's frame, the layer, the first point and the preview are lines of the editor's own, in that pose, on the game's line shader, drawn before Heddle's x-ray guide so the guide lies over them (the author's rule for a chip's outline). The status line is a GUI layer of the editor's. **Nothing is asked of Heddle.**

- **The pose:** anchored on the face under the block, pivot (0.5, 1, 0.5), the log's centre, and offset (0, 1, 0). A turn is put again each frame while it eases (Heddle rebuilds a body's buffer at each put, not its mesh), and then rests.
- **The turn's angles:** `PropPose.turn` takes yaw, pitch and roll, and JOML's own `getEulerAnglesYXZ` is wrong for a log tipped a quarter. The editor converts from the matrix itself, pitch by `atan2` (a float's `asin` is a fifth of a degree off beside a quarter); within 0.006 degrees of a quarter, roll is 0 and yaw is read from the first column. Tested over all 24 resting views and the eases between them.
- **What tells Heddle a body changed** is the snapshot's version, never its cells. So the drawn body's version is a counter of this client's own, raised at every change of what is drawn.

### 4.7 The box and push/pull (0.12.0, B-216)

The author, after playing 0.10.0: "I'd like a cuboid mode alongside line/plane, and an extrude/remove contiguous face mode. Not sure the best verbiage for that." Everything here is a **(pick)**. Push/pull is the modellers' word for the second.

- **Both are a flat set of cells given layers** (`Depth`): a box once its base is set, until the next press; a face until its button comes up. Nothing reaches the pattern or the server before then, so dropping one costs no undo, and each is one edit.
- **How deep, by the crosshair.** Seen from the side, it is followed along the line the layers go by: the nearest point of that line to the look's. Seen end on (under 25 degrees, settled as it begins) that line is a point on the screen, where a hair's turn would run through the whole log, so there looking up by 1.5 degrees (less, zoomed) is a layer more. A whole layer's travel counts as one, so a click that shakes stays one layer.
- **The wheel** sets it a layer a notch, ahead of everything else the wheel does in the editor; from then on looking leaves it alone.
- **The box:** the first two presses are the plane's. Adding it grows toward the player, taking or selecting it goes into the wood.
- **The patch** (`PatternFaces`): the cells of one layer whose side toward the player is open and that join the one aimed at by edges. Only wood has a face, so the backstop and a set layer do not count here.
- **Each cell of it goes by itself:** out until the log's edge or other wood, in until the edge or a gap. A lump apart from the patch is never part of it. A face at the log's edge is refused a pull, and says so.
- **A press is its own wherever it lands** while a box's depth is looked for or a face is being moved, since looking for either leads off the log.

The test carve it was tried with could not be worked: a start refused in creative left its log, and the log's right-click was refused by the target file for one-block workpieces, asked first. `Engine.touch` now goes on past a file that cannot take a target.

## 5. The block

`stint:pattern_editor`: registered always; no item, no recipe, no loot, no collision (he can stand in it), an empty model as the workpiece's. It cannot be broken by hand in any mode (`onDestroyedByPlayer` answers false), since it holds unsaved work: `/stint pattern remove` takes it away, and refuses while there are unsaved changes unless told `discard`. Its entity saves the mask, the name and the unsaved mark; the history is kept only while it is loaded.

## 6. The wire, and what the server checks

```java
/** To the server: cells off, then on, as one part of a stroke. */
record Edit(BlockPos pos, int seq, int stroke, IntList off, IntList on)
/** To the server: undo, or redo. */
record Step(BlockPos pos, int seq, boolean redo)
```

The client works a shape out with the pure half, shows it at once on its own copy and sends the cells, at most one `Edit` a tick. The answer is the block entity's ordinary update packet: the mask, the name, the unsaved mark, the undo and redo counts, and the last `seq` taken from whom. **Every message that reaches an editor is answered, whether it changed anything or not.** The client's entity keeps every packet it gets; the screen goes on showing the client's own copy until its last message is answered, then takes the entity's. A client whose last message is unanswered for 2 seconds (refused as too far or without permission, or overtaken by another operator's), or whose editing ends, or whose chunk is sent anew, shows the entity's cells. So no refusal leaves the screen wrong for good.

The server checks, in order: the sender may use the command (permission level 4); the position is loaded, holds an editor and is within 16 blocks of the sender; a bucket of 200 messages a player, refilled two a tick (a server that stalled takes seconds' worth of edits in one go, and none of them may be dropped); every index inside the mask, and the lists no longer than the mask (read before anything is allocated). Nothing more: the cells are the author's to choose, and they cannot reach past this block's 8,192. A client's stroke numbers never start again within a run of its game, so two sittings' strokes are never one undo. The word to begin editing goes out before the block does, so the client keeps the place until the editor there loads.

**Level 4 (pick),** not the level 2 of `/stint`: saving writes a file on the server's disk, and level 2 is also what a command block and a data pack function run at.

## 7. Pattern files and carving

### 7.1 The format

```json
{ "format": 1, "resolution": 16, "size": [16, 32, 16],
  "layers": [
    { "y": [0, 26], "rows": ["................", "... 16 rows, z 0 first, each x 0 first; '#' is a kept cell"] },
    { "y": [26, 28], "rows": ["..."] } ] }
```

- **Layers as text (pick),** lowest first, `y` half-open as `guide.boxes` are, equal neighbours joined and empty ones left out: the author can read a file, git shows what changed, and a shaft is one layer. The mask's own stored form (base64) would show neither.
- **Room for the school and the slots:** a key with a namespace (`"cantrip:stave": { "school": ..., "slots": ... }`) belongs to that mod. Stint keeps it word for word through a load and a save, and never reads it. An unknown key with no namespace is refused, as in Stint's other files. So Cantrip adds its fields at format 1.
- `resolution` is 16 and `size` is [16, 32, 16], the author's two-block log (132 A); the keys are written so another size would need no new format. An empty pattern is refused.

### 7.2 Where it is written, and how it is known

`<game folder>/<patterns.folder>/<ns>/stint/pattern/<path>.json`. `patterns.folder` is in a new server config, `stint-server.toml`, default `kubejs/data`: the folder KubeJS serves as a data pack, and the one this pack commits. A second key, `patterns.namespace` (default empty), is used when the command is given a bare name; the pack sets `faetouched`, so he types `/stint pattern save ember`. With it empty a bare name is refused.

A `ResourceLocation` may hold `..` as its namespace or a part of its path, so every part must be letters, digits, `_` and `-` (no dot at all) and no name Windows keeps for a device, and the finished path must lie under the folder, before anything is made. A file already there keeps its other mods' keys, and one that does not read is never written over. The file is written beside its place and moved over it, so a failure leaves the old one whole. Then it is read back through the loader's own reader and put in the store: **a saved pattern is known at once, with no `/reload`**; a `/reload` reads it from the data pack like any other. Where KubeJS is not installed and the folder is still `kubejs/data`, the save says that nothing will load it after a restart.

### 7.3 The commands

| `/stint pattern ...` | What it does |
|---|---|
| `place [log]` | An editor in the space ahead, empty, or a whole log to carve from |
| `save [<id>] [overwrite]` | Saves the nearest editor within 16 blocks; with no ID, under the name it has (`save overwrite` too: the word is never a name). Another pattern's file is replaced only with `overwrite` |
| `load <id>` | Opens a saved pattern in the nearest editor: one edit, so undo takes it back |
| `list` | The patterns known |
| `remove [discard]` | Takes the nearest editor away |

A save says when the pattern is in separate pieces, and saves it. The test command is `/stint test pattern <id>` (the test switch, as `/stint test carve`): a tall workpiece ahead, and the stint begun on it.

### 7.4 `stint:carve`

`guide` gains two keys, each alone: `"pattern": "<id>"`, and `"workpiece": true` (the pattern the workpiece itself names: what the test command and, later, a player's choice of stave use). Resolution 16 only.

- **The guide is fixed when the step begins:** the step's state keeps the mask. Saving the pattern again, or removing its file, changes no carving under way. Its shown data carries the mask too (about 1.4 KiB of a step's 4 KiB; 32 boxes are left out then).
- `ready` refuses a pattern nobody has, one that is not the workpiece's size, and any target but one `single` workpiece or the `lower` and `upper` of one piece (a blob's members are found by block, so `max_size` 2 also finds two single ones). A data load also warns of a sequence naming an unknown pattern; it is not refused, since a pattern can be saved later.

### 7.5 The tall workpiece

`stint:workpiece` gains a state `part` (`single`, the default; `lower`; `upper`). **One grid in one block entity (pick),** the lower's, 16 x 32 x 16; the upper block has none and takes its shapes from the one below. Either block going takes the other. Two entities of a block each would split every chip, change and prediction that crosses the middle. A target file finds it with `max_size` 2.

- **`Workpieces.place`** over either half of a tall piece first clears the other, and sets `single`. `WorkpiecesImpl` gains `placeTall(level, pos, pattern)`, internal until Cantrip asks. `cells` answers for either block. The grid's height comes from `part`, before any data has arrived.
- **Both blocks' shapes** are fields of the lower's entity, built once at each change; the upper only reads them.
- **The anchor** of a tall piece is the lower block's own top face, with offset (0, -1, 0): Heddle measures a hit's reach at its anchor's face, and from the floor under the log a player standing three blocks above it would have every hit on the upper block dropped.
- **Harvest:** breaking the lower takes the upper, so the engine's warning of a member it could not harvest is logged at debug where nothing is left there.
- `stint:trace` on a tall piece is not built, and its `ready` refuses one.

This settles the open half of C22 for a placed log (a spanning block entity); the felled log entity is untouched.

## 8. What is tested

- **Plain:** each shape on every face, size and lean, at the grid's edges; a line's cells for every sign and longest axis; the backstop from outside and inside the box; a layer behind and before a cell; all 48 turns, four quarters and two mirrors back to the first cells for every parity of sides; merge and its one undo; the history's strokes, cap and redo; the file there and back for an empty-layered, a noisy and a full mask, another mod's key kept, each refusal; every unsafe ID; the wire's caps.
- **Server rows, bare:** `pattern-edit` (an edit, a stroke, an undo), `pattern-refuse` (a player with no level, one too far, a burst past the bucket; the mask unchanged), `pattern-save` (saved, read back, known, overwrite asked), `pattern-unsafe` (no file outside the folder), `pattern-load`, `pattern-carve` (a saved pattern carved free through both blocks), `pattern-ruin` (a cell of it chipped in the upper block fails the stint), `pattern-resave` (saved again mid-carve, the carve unchanged), `workpiece-tall` (collision in the upper block; either block gone takes both; a single piece placed over it; two single ones refused as a tall one).
- **Faults** for each marked behaviour (rule 8), and a full-pack run in which a save survives a `/reload` through KubeJS.
- **The author's:** how the tools look and answer in his hands; nothing a row can judge.
