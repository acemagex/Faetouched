# Stint 0.2.0: the signatures sketch (phase 2b, segment 4: the vein's mechanics)

What backlog item B-149 builds Stint 0.2.0 from: three step types on Stint's shelf, `stint:set_props`, `stint:beat` and `stint:drive`, each a Java mechanic tuned by data with a client half drawn through Heddle 0.10.0's scenes, against [Stint's contract](../../../knowledge/apis/suite-stint.md) ("The tiered vein", "A step", "A sequence", "Props", "From scores to a yield", "How every watching player sees the same stint", "4. The vein's mechanics", "The author's words"), Stint 0.1.0 as built ([its sketch](api-sketch-0.1.md)) and Heddle 0.10.0 as built ([scenes](../../heddle/docs/scenes.md), [timed input](../../heddle/docs/timed-input.md), [Heddle's sketch](../../heddle/docs/api-sketch-0.10.md)).

**Second version** (2026-12-12). The first (`e44743e4`) was reviewed (FAIL, nine findings) and checked by an analyst against the contract, Stint 0.1.0 and Heddle 0.10.0 as built ([the check](../../../reference/research/2026-12-12-stint-02-sketch-check.md): 4 blocking, 13 to fix, 18 notes). The build had begun beside the check, so this version describes what is built on `task/B-149`, with the findings applied; where it takes one of the check's recommendations as the default, it says so, and the choices that are the author's are listed in section 12. What changed, in short:

- **A set spike can be taken back** (check 1): a click on a cell holding one of the step's spikes removes it, so a vein never ends with no cell where the next fits; the joining reach (`max_gap`) is checked gap by gap.
- **A beat cut off by a stop or a crash is resolved on the next touch** (check 2): `StepType.resumed`, a new default hook, called when a stint is taken up while a step is open and begun; the beat passes there with its share when no run of it is going.
- **A run's beats are numbered from 0 and notch b is beat b's** (check 3, review 2); the first version's "b − 1" and its `first` are gone. Stint's session never pauses or restarts a run (`whenOutranked(END)`, death and travel end it: review 3, check 3), so a run ends with its session and the beat hears that as leaving.
- **A record's holders go with its summaries** (check 4): a new record's session is claimed before anyone holds the record, so the holders message sent then reached nobody and set_props' scene (shown to the holder only) never appeared in a vein's first session. Every summary is now followed by its holders.
- **A record's summary is sent before its choreography** (check 6, review 4), so the drive's client half, which hears a choreography only on a step whose shown data it holds, hears its own.
- **Bounds** (check 8, 9, review 5, 6): a spike line is about 260 bytes as NBT, so a step holds at most 8 props; a web at most 63 notches (a scene holds 64 drawings: the ribbon and a crack a notch hit); the lit notch recolours one of the notches' marks (`RibbonHandle.marks` replaces the whole list).
- **The prop's item form is Heddle's** (review 1): `{ "item": { "id": ... } }`, vanilla's single-item codec.
- **Smaller:** the drive and `choreographyEnded` take the target's online holder as their player (check 5, review 8); `applies` on a notch accepts the beat aimed at and its neighbours, the server deciding (check 7); set_props keeps its count in its state (check 10); the load checks for `along`, `props` and a required set_props are Stint's loader's (check 11); the beat gains a `sound` (check 16); a prop's `pick` is not drawn and a prop backed by an entity is refused in 0.2.0 (check 17); `StepContext.members()` is dropped (check 19) and the props' caps are internal values, not api (check 20); a type that writes `stint:props` itself keeps its own data (check 21); Heddle's drain reports only beats that have fallen (check 18b, review 7).

**Authorities, in order:** the author's words in the contract (the head of "The author's choices" winning over the body); the contract's other statements; Stint 0.1.0 and Heddle 0.10.0 as built; the build's rules in `suite/README.md`.

**The rule for this release: additive only.** Stint 0.2.0 adds to 0.1.0's public api and formats and changes nothing in them: no public method, type or constant removed or changed; no abstract method on an interface a system mod implements; no stored, sent or data format read differently; no new required data key; no event's timing changed. Section 10 checks every addition. The declared Heddle range moves from `[0.9,)` to `[0.10,)`, since the client halves call Heddle 0.10.0's scenes (a dependency's floor, not Stint's api).

## 1. The shape in one paragraph

Stint 0.2.0 adds three step types to `stint:mark`. **`stint:set_props`** asks the player to set a number of props (the tier-2 vein's spikes) on the target's exposed faces: its inputs are drawn from the inventory when the step begins (a required step refuses to begin while the player lacks them, as 0.1.0 does for any input), then each prop is set by a click on a face, at a snapped cell, with a ghost of the next at the cell aimed at, refused with a reason where the face is buried, a prop is too close, or the web could not join it, and taken back by a click on it. **`stint:beat`** runs Heddle's timed input on the session: on the vein's blocks (tier 1), or along a web that joins the props over the vein's exposed faces, a notch to strike for each beat and a crack where one was hit (tier 2); it passes with the share of beats hit, also when the session ends first. **`stint:drive`** drives the props in, staggered, from one start message, plays the split effect through Heddle's effect slot when the choreography ends, and passes, so the sequence completes and the target kind's harvest takes the vein. Props live in the record as Heddle 0.10.0's own `PropLine`s, each with its owning step, in the slot 0.1.0 reserved; they reach every watching client inside their owning step's shown data, so **no payload, summary field or network version changes**. Every client draws the same scene from the same record.

## 2. What this rests on

- **H-scenes** (Heddle 0.10.0, `api/Scene`, `PropLine`, `PropPose`, `PropMove`, `PropModel`, `Drawing.Decal`, `Drawing.Ribbon`, `Drawing.Mark`, `RibbonPoint`, `PickVolume`, `PickShape.Box`, `PickInput`, `Layer`, `Ease`): each has a stored `CODEC` and a sent `STREAM_CODEC`; `Scene` holds at most 64 props, 64 drawings, 64 pick volumes and 512 ribbon points, 64 KiB sent; a ribbon at most 256 points and 64 marks. A key is 1 to 32 characters of `a-z 0-9 _ . / -`. `PropMove.share` is 0 before its start and 1 after its end, so a move may start in the future. `PropLine.changeTo(state, pose, gameTime, ticks, ease)` moves from where the line is (so a prop that rises into place is made at the risen pose, then changed). `FacePath.between` (a helper, with no codec) finds a path over exposed faces.
- **H-client** (`api/client/Scenes`, `SceneHandle`, `RibbonHandle`, `SceneListener`, `ClientHover`, `BlockCues`, `BlockCue`, `CueFaces.LookedAt`, `BeatCue`, `BeatCueColours`, `ClientTimedInput`, `TimedInputClientHandler`, `RegisterHeddleClientEvent.scene` and `.timedInput`): `scenes().put(id, scene)` refuses an ID no listener registered; putting again replaces the scene and keeps a drawing a client changed whose key and form did not change. `RibbonHandle.marks(list)` replaces the ribbon's marks on this client alone. Heddle's client `EffectPlayer` plays an effect at a face point from the open block in front of it (Heddle's server `EffectService` only sends).
- **H-cue clock:** `ClientTimedInput.phase(partialTick)` is the phase as the cue draws it, `cue_lead_ms` early (`client/TimedClient.java`, the run's `phase`); `TimedInputClientHandler.beat` is called on the sound clock (`sound_lead_ms`). The judge uses the press's own time less `judge_centre_ms`, which no api gives. So a notch lit each beat reads `phase` every frame, and a client's `applies` cannot know which beat the judge will pick (section 5.2).
- **H-pick** (`api/PickHandler`, `PickEvent`, `PickReport`, `PickSample`, `RegisterHeddleEvent.pickHandler`; the server's `scene/PickService.receive`): a pick reaches the handler registered under the scene's ID after Heddle's checks of rate, order, time and reach; Heddle never sends a scene, so the handler checks the pick against its own record. A `CLICK` volume reports once per key press, and a fresh press on a hovered volume consumes the game's own use of that button.
- **H-effect** (`api/Effects`, `EffectCall`, `HeddleApi.effects().play(level, call)`): sent by `heddle:effect` to every player tracking the place.
- **H-timed** (`api/TimedInputs`, `TimedInputSpec`, `Beat`, `TimedInputHandler`, `TimedHit` with its `beat`, `pos` and `face`, `TimedResults`, `BeatResult`, `TimedEnd`): a fresh run's first beat is beat 0 (`TimedInputsImpl.start`, `BeatLedger`); the owner is the stint's session activity; ending the activity ends the input `OWNER_ENDED`, and the beats that have fallen go to `results` first (the beats still to come get none).
- **S-0.1** (Stint 0.1.0): `StepType`, `StepContext` (`draw`, `inputsWanted`, `choreograph`, `touch`, `session`, `rules`), `StepClient`, `ClientStep.shown`, `Engine.shown` (a begun step's `shown` is asked at every summary, resolved steps too, and left out past 4 KiB), `Rec.props` (`{ step, line }` under `props_format` 1, read and written by 0.1.0, never filled), `Rec.playing` and the `stint:choreography` payload (sent by 0.1.0, received and ignored by its client), the session (`Sessions`: one holder, `whenOutranked(END)`, ended by death, logout and travel).

## 3. What Stint's api gains (every addition, nothing changed)

### 3.1 Props in the record: `StepContext`, `RecordView`, `StintProp`

```java
// dev.acemagex.stint.api
public record StintProp(String step, PropLine line) {               // a prop and the step that owns it; read by accessor
    public static final String SHOWN_KEY = "stint:props";
}
public interface RecordView {                                       // only Stint implements it
    List<StintProp> props();                                         // new: every prop, in the order set; empty when released
}
public interface StepContext<S, T> {                                // only Stint implements it
    List<PropLine> props(String step);                               // new: the props a step of this record owns
    void setProp(PropLine line);                                     // new: adds or replaces (by key) a prop this step owns
    void changeProp(String step, String key, UnaryOperator<PropLine> change);   // new: changes any step's prop (the drive)
    void removeProp(String step, String key);                        // new
}
```

- **Bounds, internal values, not api** (check 20): a key at most 24 characters (so the drawing key `<step index>.<key>` stays within Heddle's 32), 8 props a step, 32 a record (`record/PropStore`); `setProp` throws past them, and refuses a line that names a backing entity (`PropBacking`: Stint would have to make and remove the entity; not in 0.2.0). A change keeps the prop's key.
- **Stored** in `Rec.props` as 0.1.0 reserved them: `{ step: "<step id>", line: <PropLine.CODEC as NBT> }`, `props_format` 1 (written only when there are props; a higher one refused, as in 0.1.0). The line is encoded when it is set, with registry-aware ops (an item model is vanilla's single-item codec), and decoded on a client with its level's registries. A line that no longer reads is kept as its tag and skipped. A 0.1.0 world (no props) reads unchanged.
- **Cleared** when a stint begins again and on a reset, as 0.1.0 already does; completing or failing removes the record.

### 3.2 How props reach every client: inside the owning step's shown data

```
shown = { <the step type's own keys>..., "stint:props": [ <PropLine.CODEC as NBT>, ... ] }
```

- **Why there:** a new summary field or payload moves the network version, which the version rule counts as a break (sketch 0.1, section 14). Shown data is already "what clients need of the step's state to draw it", sent at every change to every watcher.
- **The reserved key:** only `stint:props`. A type that writes it itself keeps its own data whole, and its props are not sent (logged once). A step with props and no shown data of its own gets a compound holding only them.
- **Size:** a spike line is about 260 bytes as NBT, so 8 are about 2.1 KiB with set_props' own keys; measured by a plain test (`VeinDataTest`), which also builds the tier-2 summary at every bound (64 members, 4 steps, 8 props, a beat of 63 notches over 192 web points) and finds nothing dropped under 8 KiB.
- **On the client:** `ClientProps.of(ClientStep)` and `ClientProps.of(ClientRecord)` (`api.client`) read the lines back; a line that fails to read is skipped.

### 3.3 `StepType` gains three default methods

```java
default Optional<Component> ready(StepContext<S, T> ctx) { return Optional.empty(); }   // before inputs are drawn and before begin
default void choreographyEnded(StepContext<S, T> ctx, ResourceLocation choreography) { }
default void resumed(StepContext<S, T> ctx) { }      // taken up again while this step was open and begun
```

- **`ready`** runs after the step's `needs` and before Stint draws inputs; a reason refuses to begin (told to the player), the step pending and unbegun. Its context changes nothing: its state is the first value, never cached (so the step is not marked begun), and every write or resolution in it is ignored and logged.
- **`choreographyEnded`**: Stint keeps the records whose choreography is not over (rebuilt from `Rec.playing` when the record file loads, so a restart keeps it); on the server tick, once `start + ticks` has passed and the target is loaded, the choreography is cleared and told to the record's open, begun steps, with the target's online holder in its level as the player (as 0.1.0's deadlines do), so a step that passes then can complete the stint at once.
- **`resumed`**: on a touch that takes the stint up (the same holder again, another player taking over, or the first touch after a restart, when no session left it), after the session is claimed and before steps not yet begun begin. The beat uses it (section 4.2).
- All three are defaults on an interface system mods implement: not a break (sketch 0.1, section 14).

### 3.4 The client half gains

```java
public record ClientChoreography(ClientRecord record, ResourceLocation id, long start, int ticks, CompoundTag params) { }
public interface StepClient<A> { default void choreography(ClientChoreography c) { } }   // new default
public final class ClientProps { static List<PropLine> of(ClientStep); static List<StintProp> of(ClientRecord); }
```

- `ClientMap.choreography` (0.1.0 received and ignored it) tells the client halves of the record's steps that are pending and show something. The server sends the record's summary of that tick first (section 3.2), so the step that started the choreography already shows its data.
- **Stint's own props scene** (`stint:props`, internal): for every record it holds, Stint's client puts one Heddle scene with every prop of every step, keys `<step index>.<key>`, without their `pick`, and removes it with the record. A system mod's step that sets props has them drawn and animated with no client code of its own.
- `ClientRecord` and `ClientStep` do not gain components (a break for their constructors and patterns).

### 3.5 Nothing else in the api

No new event, no change to `Stints`, `StintRecords`, `StintApi`, the reasons, `OnFail`, `InputReturn`, `StepState`, the data files' keys, the record's format (1), the summary's (1) or the network version ("1"). **One behaviour of 0.1.0's sending is added to** (check 4): each summary is followed by the record's holders, so a client learns its player holds a new stint.

## 4. The three step types

Each is internal (`dev.acemagex.stint.step`); data names it by ID; its settings, state and shown data are data api (section 10). Numbers are worked out with `StepContext.rules()` (the target and its numbers in the context).

### 4.1 `stint:set_props`

| Key | Type | Default | Meaning |
|---|---|---|---|
| `prop` | Heddle's prop model: `{ "item": { "id": <id> } }`, `{ "block": <block state> }` or `{ "model": <ns>:heddle_prop/<path> }` | required | What is drawn for each prop |
| `count` | quantity | the step's `input` count | How many props; with no `input`, required in practice (0 passes at once). At most 8 |
| `grid` | 1 to 4 | 2 | A face is split into grid × grid cells; a prop sits at the centre of the cell clicked |
| `min_spacing` | 0 to 8 blocks | 1.5 | Least distance between two of this step's props |
| `max_gap` | 0 to 32 blocks | 12 | Longest path over the vein's exposed faces from the last prop set to a new one, and, for the last, back to the first; 0 turns the check off (the beat's web keeps its own reach, 32) |
| `pose` | Heddle's `PropPose` form | the item standing on the face, half size | A set prop's pose |
| `set_ticks` | 0 to 40 | 6 | How long a prop takes to settle into its pose from 0.3 blocks out |
| `sound` | a sound event ID | none | Played at the face when a prop is set |

- **Required:** a `set_props` step is never optional (the load refuses it): two open at once would share one scene and its picks (check 32).
- **`ready`:** refuses ("uncover more of it: room for n of m") when fewer than `count` cells of the exposed faces could take a prop at `min_spacing` (a greedy count), so a too-buried vein takes nothing from the player.
- **Inputs:** Stint's own draw before `begin` (0.1.0's path): a player without the spikes is refused with 0.1.0's reason, and every spike is in the record from that moment; completing returns those marked `on_complete`; failing loses them. **The contract's "each drawn from the inventory as a real item" and "set one by one":** all drawn when the step begins, set one by one (the author's choice A, section 12).
- **A click** on one of the client's face volumes reaches Stint's pick handler `stint:set_props`, which finds the record's open set_props step and hands it `Place(pos, face, u, v)` through `Stints.act` (`ActSource.SERVER`; `clientActs` stays false). The step snaps the point to its grid. **On a cell holding one of its props, it takes that prop back** (the author's choice B). Otherwise it checks, in order: a member; the face exposed now; the cell inside the grid; at least `min_spacing` from its props; with `max_gap` above 0, a path joining it to the last prop and, for the last, back to the first. A refusal tells the player why and changes nothing. A pass sets a `PropLine` (key `p<n>`, the first free) at `Anchor.Face(pos, face, u, v)`, made at 0.3 blocks out and changed to the pose over `set_ticks`, and plays the sound.
- **Passes** with score 1 when `count` props are set. Offers `count_as_missed` only; never fails by itself.
- **State** (format 1): `{ count, set }`, the count fixed when it began (a summary is built with no player, so the count is never worked out there: check 10). **Shown:** `{ count, set, grid, min_spacing, max_gap, prop, pose }` and Stint's `stint:props`.

### 4.2 `stint:beat`

| Key | Type | Default | Meaning |
|---|---|---|---|
| `period` | 2 to 100 ticks | 10 | One beat each period |
| `window` | ticks, below half the period | 2 | Either side of the beat |
| `count` | quantity, 1 to 120 | required unless `along` | Tier 1's number of beats (the contract's clamp(size + 4, 12, 60)) |
| `along` | the ID of an earlier `set_props` step | none | Tier 2: the props the web joins |
| `notches_per_gap` | 1 to 8 | 3 | Tier 2: beats a gap; the count is gaps × this, k props making k gaps, at most 63 |
| `aim` | `"vein"` or `"notch"` | `"notch"` with `along`, else `"vein"` | Which block a hit must strike: any member, or the block under that beat's notch (choice C) |
| `crack` | a texture path | `minecraft:textures/block/destroy_stage_6.png` | Tier 2: the decal at a notch hit |
| `sound` | a sound event ID | none | Played on each beat, on Heddle's sound clock |

- **Begin:** with `along`, the web is made now (section 6) from that step's props in the order set, and its notches placed (`notches_per_gap` along each gap at shares `(j + 1) / (n + 1)` of its length); the web is stored in its sent form and worked from as read back, so server and clients hold the same points. A web that cannot be made (no path, over 192 points or 63 notches) falls back to the vein, logged. Then the run starts on the session: `TimedInputSpec.of(new Beat(period, window)).beats(n).suppressMining().data({ key, step })`, after stopping a run of `stint:beat` the session still holds for a step that is no longer pending (a beat straight before this one passed and queued its run's stop; Heddle holds one run per owner). **A beat is never optional** (the load refuses it), so two beats are never open together and an open step's run is never taken.
- **Stint's timed input handler** (`stint:beat`): `applies` at the record's members; `hit` hands the step `Hit(beat, pos)`; `results` hands it the beats Heddle resolved (missed, or a hit it did not report); `ended` hands it `Ended` when the run counted out (a run is stopped only once its step has passed: on the server's next task, or at once by the next beat's begin; the reports that stop brings find the step resolved; the session's end reaches the step as leaving). Each goes through `Stints.act` (`ActSource.SERVER`), so the record is checked; each touches the session, so a run outlasts the idle limit.
- **The tally is Stint's** (`BeatTally`): beat b counts as hit when Heddle took a hit for it and, with `aim: "notch"`, at the block under notch b; otherwise missed. Recorded once. **Beat b is notch b,** beats numbered from 0 as Heddle numbers a run.
- **Passes** with hits / n (the author's B3): when every beat is tallied (it then stops its run, so the run's later reports find the step resolved), when the run counts out, **when the session ends** (`left`: leaving, death, logout, travel or being outranked; every beat not hit counts missed), and **on a resume with no run of it going** (`resumed`: a server stop or a crash, which leaves no session to end, check 2). Offers `count_as_missed` and `end_with_score`; it always passes.
- **State** (format 1): a tag `{ n, hits: <a byte a beat: 0 unplayed, 1 hit, 2 missed>, aim, period, window, crack, sound?, web_pos, web_face, web_uv, notches }` (the web packed: a long position, a face byte, u and v as 16 bits each; notches as float distances). **Shown:** the state. At its bounds (63 notches, 192 points, 120 beats) about 3 KiB.

### 4.3 `stint:drive`

| Key | Type | Default | Meaning |
|---|---|---|---|
| `props` | the ID of an earlier `set_props` step | required | Whose props are driven |
| `effect` | a Heddle effect ID | none | Played when the drive ends (the split) |
| `stagger` | 0 to 20 ticks | 4 | Between one prop starting in and the next |
| `drive_ticks` | 1 to 40 | 8 | How long one prop takes to go in |
| `depth` | 0 to 1 block | 0.35 | How far each prop sinks along its face's normal |
| `sound` | a sound event ID | none | Played on each client as each prop starts in |
| `effect_at` | `"props"` or `"centre"` | `"props"` | The effect at every prop, or once at the exposed face nearest the members' centre (choice E) |

- **Begin:** prop i changes to state `driven`, its pose sunk by `depth`, moving from now + i × `stagger` for `drive_ticks` (`IN_CUBIC`); then `choreograph(stint:drive, (k − 1) × stagger + drive_ticks, { step, stagger, drive_ticks, keys, sound? })`. The props' moves and the choreography go to every watcher in the same tick, the summary first.
- **`choreographyEnded`:** each prop changes to state `split`; the effect plays through `HeddleApi.effects().play` at each prop (or the centre); the step passes, the sequence completes, and 0.1.0's completion harvests the vein (the target's online holder harvesting), gives the drops and the returned spikes, and ends the record. With nobody holding the stint then, it passes all the same and the record waits, complete, for the next touch by a harvesting player.
- Takes no acts; offers `count_as_missed`. **State:** none. **Shown:** `{ props, stagger, drive_ticks, sound? }`, so its client half hears its choreography.

## 5. The client halves

All under `dev.acemagex.stint.client`, registered from Stint's client `@Mod` (rule 4), on Heddle's client services only.

### 5.1 `set_props`

- **Scene `stint:set_props`** (its listener on the client, Stint's pick handler on the server under the same ID): while this client's player holds a record whose set_props step is open and shows something, a `CLICK` volume on the use button for each exposed face of the members, the 64 nearest the player's eye, chosen again when the player has moved a block. A volume's key is `f.<member index>.<face index>` (the summary's members, in the same order everywhere); its shape the whole face, `AABB(0, 0, 0, 1, 1/64, 1)` at the face's centre with `PropPose.DEFAULT`.
- **The ghost:** on hover, the cell under the crosshair, snapped; the scene is put again only when that cell changes, with a ghost prop (alpha 0.45, 0.15 where the server would refuse it for spacing). The server's word is final.
- While the step is open, every right-click on the vein's exposed faces is a spike's (Heddle's picker consumes the use button on a hovered volume): a torch cannot be placed on the vein then (choice A).

### 5.2 `beat`

- **Tier 1:** Stint's `TimedInputClientHandler` shows Heddle's cue on the member looked at (`BlockCue` with `CueFaces.LookedAt` and a `BeatCue` on the run), as Knack's strike does; `judged` flashes a miss.
- **Tier 2, scene `stint:beat`:** one ribbon (`web`, `Layer.RIBBON`, 0.08 wide) through the web's points, a mark at each notch (waiting dim, hit gold, missed dark), and a crack decal at each notch hit (`crack.<i>`, spun by i), at most 64 drawings. **Each frame** (`RenderFrameEvent.Pre`, before Heddle draws), the notch of beat `beat().nearest(phase)` is coloured by `BeatCue.colourAt(phase)`, on the cue's own clock, through `RibbonHandle.marks`, the whole list of 63 at most (check 33, review 6); nothing lit hangs on `beat`. Only the holder has a run, so watchers see the web, the notches, the cracks and the split but not the lit notch (choice I).
- **`applies`** with `aim: "notch"` holds at the notch blocks of the beat aimed at and its two neighbours (the judge's beat is not known to the client: check 7); the server's tally decides. The server's handler applies at every member, and Heddle suppresses mining on the client only where the client's `applies` holds, so on a notch-aimed run a press at another member starts the mining animation on the client, which the server then cancels (`LeftClickBlock` START): the block is never mined, the beat not spent. A hit at the notch stamps its crack at once (`SceneHandle.putDrawing`), until the next put.
- **Sound:** `beat` plays the step's `sound` on Heddle's sound clock.

### 5.3 `drive` and the props scene

- The drive draws nothing of its own (the props' moves are in the props scene); from its start message it plays its `sound` at each prop's start on the world's game time, skipping starts already past.
- `client/PropScene`: one scene per record under `stint:props`, every prop of every step, put again on each summary, removed on forget.

## 6. The vein's faces and the web (common code: `step/VeinFaces`, `step/Web`)

- **An exposed face** of a member: the block beside it is neither a member nor a block whose collision shape is a full block, worked out live; never loading a chunk (an unloaded position counts as full). Heddle's blob kind gives its anchors by `isFaceSturdy` instead; Stint uses its own rule on both sides, so the server and clients agree (check 13, a note: one rule could serve both).
- **The web** joins the props in the order set with `FacePath.between` over a surface whose `opaque` is that rule and whose `carries` is membership, closing back to the first; two props make a there-and-back loop on one path (choice D). It never crosses a buried face.
- **A distance along the web** lies on the face of the stretch's end point (an edge point is given on the face the path leaves first); the server computes the web and notches once and sends them.

## 7. The tiered vein, as data

`<pack>` is the namespace B-146 confirms; `<pack>:spike`, its effect and quales are B-146's.

**Tier 1** (`data/<pack>/stint/sequence/vein/tier1.json`):

```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "strike", "type": "stint:beat", "on_fail": "count_as_missed",
      "settings": { "period": 10, "window": 2,
        "count": { "type": "clamp", "value": { "type": "sum", "terms": [ { "type": "target_number", "name": "size" }, 4 ] }, "min": 12, "max": 60 } } } ],
  "yield": [
    { "score": { "strike": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "<pack>:cut", "carrier": "item" } },
    { "run": { "type": "qualia:set_quale_from_number", "quale": "<pack>:richness", "carrier": "item", "number": { "type": "target_number", "name": "richness" } } } ] }
```

**Tier 2** (`data/<pack>/stint/sequence/vein/tier2.json`):

```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "spikes", "type": "stint:set_props",
      "input": { "item": "<pack>:spike",
        "count": { "type": "clamp", "value": { "type": "round", "value": { "type": "product", "factors": [ { "type": "target_number", "name": "size" }, 0.1 ] } }, "min": 2, "max": 4 },
        "returns": "on_complete" },
      "settings": { "prop": { "item": { "id": "<pack>:spike" } }, "grid": 2, "min_spacing": 1.5, "max_gap": 12 } },
    { "id": "strike", "type": "stint:beat", "on_fail": "count_as_missed",
      "settings": { "period": 10, "window": 2, "along": "spikes", "notches_per_gap": 3 } },
    { "id": "drive", "type": "stint:drive",
      "settings": { "props": "spikes", "effect": "<pack>:vein_split", "stagger": 4, "drive_ticks": 8 } } ],
  "yield": [
    { "score": { "strike": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "<pack>:cut", "carrier": "item" } },
    { "run": { "type": "qualia:set_quale_from_number", "quale": "<pack>:richness", "carrier": "item", "number": { "type": "target_number", "name": "richness" } } } ] }
```

**The target files** (`data/<pack>/stint/target/vein/tin.json`, `deepslate_tin.json`):

```json
{ "format": 1, "kind": "heddle:block_blob", "blocks": "#<pack>:veins/tin", "max_size": 64, "unbreakable": true,
  "floor": "ore", "numbers": { "richness": { "type": "random", "min": 0, "max": 100, "whole": true } },
  "shown": ["richness"], "sequence": "<pack>:vein/tier1" }
```

(the deepslate file names `#<pack>:veins/deepslate_tin` and `<pack>:vein/tier2`). Both pass 0.1.0's floor check. **What B-146 supplies:** the vein tags, the spike item, the effect file `assets/<pack>/heddle_effects/vein_split.json` (Heddle's effect format; a vanilla particle stand-in), the Cut and Richness quale files, and optionally sound event IDs for the beat, the spikes and the drive. **Differences from the contract's example:** `input` is 0.1.0's one object, step settings sit under `"settings"`, `along` names the props step, and the prop's item is `{ "id": ... }`.

## 8. A fourth step type, written by a system mod

```java
@Mod("quarry")   // neoforge.mods.toml: requires heddle [0.10,) and stint [0.2,)
public final class Quarry {
    public Quarry(final IEventBus modBus) {
        modBus.addListener(RegisterStintEvent.class, e -> e.stepType(id("wedge"), new Wedge()));
        modBus.addListener(RegisterHeddleEvent.class, e -> e.pickHandler(id("wedges"), Wedge::picked));   // its own scene's picks
    }
}
final class Wedge implements StepType<WedgeSettings, WedgeState, Tap> {
    public Optional<Component> ready(final StepContext<WedgeSettings, WedgeState> ctx) {
        return ctx.props(ctx.settings().along()).isEmpty() ? Optional.of(Component.literal("set the wedges first")) : Optional.empty();
    }
    public void act(final StepAct<WedgeSettings, WedgeState, Tap> a) {                         // a tap on one wedge, from its pick handler
        final var c = a.ctx();
        c.changeProp(c.settings().along(), a.act().key(), l -> l.changeTo("tapped", l.pose().withOffset(l.pose().offset().add(0, -0.1, 0)), c.now(), 4, Ease.OUT_CUBIC));
        c.state(c.state().tap(a.act().key()));
        if (c.state().done()) c.pass(c.state().score());
    }
    static void picked(final PickEvent e) {
        StintApi.records(e.player().server).get(e.report().target()).ifPresent(r ->
            StintApi.stints().act(e.player(), r.identity(), "wedge", new Tap(e.report().volume())));
    }
    // settings(), state(), acts() = Acts.none(), actType() = Tap.class, begin(): nothing
}
// client: a StepClient putting a scene under quarry:wedges with a CLICK volume on each wedge (ClientProps.of(step)),
// registered with RegisterStintClientEvent and RegisterHeddleClientEvent.scene; the wedges are drawn by Stint's props scene.
```

The three ways in: props through `StepContext` (drawn by Stint's props scene), a Heddle scene of its own for what only it draws or picks, and server acts from its own pick handler through `Stints.act`. The members it needs are `ctx.record().target().members()`.

## 9. Tests

### 9.1 Plain tests (`suite/stint/src/test/java`)

| Test | Holds |
|---|---|
| `step/VeinRulesTest` | Exposed faces leave out members and full blocks; the spacing is a minimum that holds at its value; buried faces, off the vein and off the grid refused; snapping; the room count; the web closes over exposed faces with its notches rising, never on a buried face, its notch blocks right; two props make a there-and-back loop; a web with no path or too many notches refused; the packed form round-trips and a broken face byte (lengths agreeing) or lengths that disagree read as none |
| `step/BeatAndDriveTest` | The score is the share hit; a beat recorded once and a wrong block counted missed; leaving keeps what was hit; the right block (any member, or the beat's notch, and no neighbour's); the drive's starts and length, and a late watcher's moment; a set prop rises then settles |
| `step/VeinDataTest` | Both tiers' sequences load (tier 2 on ore); settings refused at load (no count or along, the window, a notch aim with no web, an unknown key, no prop, a grid of 5, a drive naming nothing); a set_props step never optional; `along` and `props` name an earlier set_props step; props round-trip in the record with their step, a line that no longer reads kept and skipped, a record with no props saved as 0.1.0 saved it; the bounds per step and key; a key freed by a take-back; an entity-backed prop refused; each step's shown data under 4 KiB; the tier-2 summary at its bounds dropping nothing |

**Mutants** (`node tools/stint-mutants.js`, each a copy of `suite/` with one change that must fail its named test): the spacing, the two buried-face rules, the grid, the closing gap, the notches' shares, the notch cap, the face byte, a beat recorded twice, a wrong block counted, the score's divisor, a notch beat taking any member, the stagger, the props reaching no client, the key bound, `along` naming any step.

### 9.2 The test world (module V and U3, a headless server)

Vanilla stand-ins under module T's conventions, generated only under `-Dstint.test=true` (`v0_stint_vein_data.js`): a moss block vein (tier 1, with a last test step so the row reads the beat's score before completion), a honeycomb vein (tier 2, the pack's tier-2 shape), a packed mud stint (no floor, a step that fails it), and `minecraft:pointed_dripstone` as the spike. Every message is built with the mods' own code and goes through the server's own path: the mark through Heddle's `UnusedUseService` with `MarkNote`; a spike's click as the `PickReport` Stint's client builds (`test/VeinTest.click`), through Heddle's wire codec, into a pick service of Heddle's own class (`scene/PickService`, whose gate checks rate, order, time and reach) with Stint's handler registered (Heddle keeps its running service private, and Stint's jar may not name it); a beat's hit through `TimedInputsImpl.receiveHit`, the stand-in's Heddle tick called by the row, as H16 does. Under the test switch Stint logs what it would send each player, encoded and read back with the client's decoder, and lets a stand-in watch a chunk.

| Row | What |
|---|---|
| V1 | Tier 1: the mark begins the beat; a hit at a block off the vein is not a strike; three of six beats hit: the step passes with 0.5; a second beat straight after starts its own run and passes; harvested into the inventory |
| V2 | Tier 2: no spikes, no begin; with three, all drawn; a buried face, a cell too close and an act off the vein refused; three set by clicks; the web with six notches; five hits on their notches and one at another member: 5 of 6; the drive staggered by 4 ticks; three effect calls; harvested and the spikes returned |
| V5 (in V2) | A watcher receives a summary for each spike set, the beat's growing tally, the drive's start message and a summary while it plays, and a forget; a stand-in that never watched receives nothing |
| V3 | A stint failed at its last step loses its two spikes: not returned, not dropped |
| V4 | A first stand-in sets one spike and leaves; a second takes over, sets two, the beat runs out unhit, and the vein and all three spikes go to the second |
| V6 | One beat hit, then the session ends: the step passes with 1 of 6 and the stint waits |
| U3 (alone) | Two spikes set, a restart: props and drawn spikes kept; taken up, the third set, the beat runs out; a restart mid-drive: the drive ends on its first tick past its end with nobody holding, the stint waits complete; the next touch harvests it and returns the spikes |
| bare | `node tools/suite.js server --bare`: Heddle and Stint alone |

### 9.3 What only a real client shows

`author-checks.md` gains the vein's rows: setting spikes, the ghost and taking one back; the web, its notches lit on the beat (with `cue_lead_ms` 0 and 100), the cracks; the drive, its sounds and the split; shaders off and on; single player and with a second player watching.

## 10. The additions against the version rule

| Addition | Kind | Break? |
|---|---|---|
| `StintProp` (and its one constant, `SHOWN_KEY`) | a new api record | no |
| `RecordView.props()`, `StepContext.props/setProp/changeProp/removeProp` | abstract methods on interfaces only Stint implements | no |
| `StepType.ready`, `.choreographyEnded`, `.resumed` | default methods on an interface mods implement | no |
| `StepClient.choreography`, `ClientChoreography`, `ClientProps` | a default method; new types | no |
| `stint:props` in a step's shown data | a key Stint adds; a type that writes it keeps its own | no |
| Props in `Rec.props` | the slot 0.1.0 reserved, `props_format` 1 | no |
| Each summary followed by the record's holders; a record's summary sent before its choreography | more of 0.1.0's own messages, in an order a client already handles | no |
| The three step types' settings, states (format 1) and shown data | new data api | no |
| The Heddle range `[0.10,)` | a dependency's floor | not Stint's api |

**For the release note** (check 30): with no network version move, a client with Stint 0.1.0 can join a 0.2.0 server; it has no set_props scene and no beat client, so on a tier-2 vein its spikes are drawn and cannot be set by it. The pack ships both sides together.

## 11. The order of building, in commits

1. The sketch (`e44743e4`). 2. The server and client halves, the plain tests and the mutant tool (`4871e495`). 3. The fix round for both reviews and the analyst's check (this version), module V and U3, the schemas, the typings and the pages.

## 12. Open points

**Choices that are the author's** (check, "Choices that are the author's"), each built on the default named, for the plan session to put to the author with the vein's play stop:

| | Choice | Built as | Other way |
|---|---|---|---|
| A | When spikes leave the inventory | all drawn when the step begins (a player without them is refused then; while the step is open every right-click on the vein's faces is a spike's) | one drawn per spike set |
| B | Taking a set spike back | a click on it takes it back (otherwise a vein could end with no cell where the next fits, and a vein cannot fail or be abandoned) | none, with a looser placement rule |
| C | Tier 2's aim | the notch's block (the player follows the web round the vein) | any member, the notch only a guide |
| D | A two-spike web | there and back on one path, the notches paired | a minimum of three spikes; or the way back offset |
| E | The split effect | at every spike | once at the centre (`effect_at`) |
| F | Colours, the crack texture, sounds | placeholders (vanilla's destroy stage; no sounds unless data names them) | the author's art |
| G | Tier 2's period and window | tier 1's, 10 and 2 | wider for the walking between faces |
| H | Death mid-beat | the session ends, the beat passes with what was hit, and a tier-1 vein completes into the dying player's inventory, dropped at the death spot | a dead or dying player is no harvester: the stint waits |
| I | Watchers and the lit notch | watchers see the web, notches, cracks and split, not the lit notch (only the holder runs the beat) | the lit notch sent to watchers too |

**For the plan session:** the release note's line on 0.1.0 clients (section 10); B-146's files follow section 7.

**Notes kept as they are:** the beat's handler finds its record by scanning records on each hit and each left-click start on a member (`StintRecords.byKey`; a map from run to record if it ever shows); the exposed-face rule differs from Heddle's blob anchors (section 6).
