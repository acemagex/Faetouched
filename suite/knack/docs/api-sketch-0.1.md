# Knack 0.1.0: the signatures sketch (phase 2a, segment 2: Knack's core)

> **Since 0.4.0 (B-181):** Tempo striking (`knack:timed_strike`) left Knack in 0.4.0 (B-181, the author, 2026-12-13); its code, data, tests and page are kept in [suite/archive/tempo](../../archive/tempo/README.md). What this page says about the strike is history.

On paper first: nothing here is built. It is what stage 2 of backlog item B-124 builds Knack 0.1.0 from, once the plan's session and an analyst have read it. It writes down Knack's core against [the Knack contract](../../../knowledge/apis/suite-knack.md) ("Knack, the contract on paper", accepted by the author on 2026-12-08), on Heddle 0.7.0 as built ([Heddle's contract](../../../knowledge/apis/suite-heddle.md), "As built in 0.7.0"; `suite/heddle/docs/`; the agreed sketch [api-sketch-0.7.md](../../heddle/docs/api-sketch-0.7.md), whose worked examples were written as the calls Knack would make). It also writes out what Stint asks of Knack in phase 2b ([Stint's contract](../../../knowledge/apis/suite-stint.md), "A step may name what it needs, as a Heddle condition (a tool, a knack, ...)"; [the first vein stint](../../../knowledge/apis/suite-first-vein-stint.md)).

**Second version** (2026-12-09), the one the build follows once the author has answered A1 to A10. The first (`b3f6c79d`, with its review fixes `2c9405cf`) was checked by an analyst against Heddle 0.7.0's code and the game's sources (`reference/research/2026-12-09-knack-01-sketch-check.md`, findings 1 to 19), and the plan's session ruled on each (the same file, "The plan session's rulings"). What changed, and why:

- **Activation returns a run without a second lookup** (finding 1): `KnackRuns.start` answers Knack's own `RunStart`; the frozen case is `Started(Optional<KnackRun>)`, so "acted, with no run" exists.
- **A mode cannot be orphaned** (finding 2, choice A10, the author to confirm): a new mode ends the player's other unpaused mode (R1); an outcome that takes a knack off a tool ends its actor's mode of that knack (R2); the strike's beat sound and cue only while engaged (R3, segment 4's duty; since changed by the author: the beat sounds whatever is held, see the amendment below). `STOPPED`'s comment widened; the lifecycle table gains the orphan rows.
- **Break speed: the client is never the faster side** (finding 3, as the plan's session restated it): a speed rises on the server first and falls on the client first. A run that ends by time holds its speed on the server a margin (`KnackRuns.MARGIN_TICKS`) past the stated end the client plays to; a fall the server decides (a refused cost, a ramp lapsing, a reload) reaches the client at once and the server a margin later (`KnackRunning.fallData`); any other end or pause holds the server's speed for the margin. Section 8, P9 and the `breakSpeed` javadoc restated; example 2 keeps it; examples 3 and 4 kept it until the spike's A1 moved them to attribute modifiers, which leave a window at each fall (example 3's note, open for the plan's session).
- **Every `Knacks` call says which set it reads** (finding 4), and typed lookups spare behaviours their casts (finding 11), with `ServerPlayer` in the server-only records and a `ChargeQuery` of its own.
- **An omitted `knack` inside a knack file means that file's knack**, filled at read time (finding 5); section 13's old point 2 withdrawn.
- **The build:** rule 4 gains "common code names no class under the mod's own client packages" (finding 6); a never-sent `knack:format` payload (finding 7); the definitions channel without server-only parts, with a budget and a warning (finding 8); `costs()` a list (finding 9).
- **The lifecycle table** against Heddle's code: login and the beat, a file gone at login, players online only at a reload, the reload's and death's orderings, the End's exit portal, and one-liners (finding 10).
- **A strike never breaks what it cannot pay for:** one call checks, breaks and takes, counting the tool's per-block costs (finding 12; P8 changed).
- **Tool type conditions are asked of the stack alone,** and resolutions are cached (finding 13).
- **Notes 15 to 19:** an unknown rule type is not a read error; the strike passes Heddle's refusal through; a cost that fails after `Started` stops the run; the test rows' wording and Heddle's `UnusedUseService.receive`; a README line on downgrades.
- **The plan's session's own points:** `/knack`'s permission levels; the mod's pages write `mypack:`; P10 and P13 restated; the data-clearing rule in `updateData`'s javadoc; choices A9 and A10 added.

**Amended for the author's answers** (2026-12-09, before the build; the record is the Knack contract's "From the core's sketch", `009dbbd2`). The author agreed A1 to A9 as proposed except A8, and A10 except its third rule:

- **A8, against this page's pick:** a pack may not write knacks or tool types under `knack:`, as Qualia refuses `qualia:` (`CarryReader`). The refusal tables gain the namespace `knack`; Knack's test pack moves to a namespace of its own, `knack_test` (the behaviours it names stay `knack:test_flat` and `knack:test_mode`: behaviours are registered by Knack in its own namespace, never written by a pack).
- **A10's third rule, changed by the author:** "The beat should SOUND, even when another tool is held, so the player still has clear feedback that the state is active." The beat sounds for as long as the mode runs unpaused, whatever the player holds. **The plan's reading, not the author's words:** the cue on the block still shows only while a tool carrying the knack is held, since the author changed the sound alone. Heddle 0.7.1 already allows it: `TimedClient.onTick` calls the client handler's `beat()` on every beat of an unpaused run, whatever is held (only judging and suppression ask `engaged`; `timed-input.md`: "Holding another item stops the suppression and the cue but not the beat"), so it needs nothing of Heddle. R1 and R2 stand as proposed. An orphaned mode (its stack destroyed or given away) now beats on until the player's next mode, death, a reload, leaving survival or `/knack stop` (section 6).
- **A9:** every block a pickaxe mines, dirt included: the page's first reading, nothing to add.
- **The three open questions, answered:** a press while the mining button is held is valid (Heddle marks it `whileMining`; Knack activates on it like any other); a sneaking right-click at a usable block activates (the game skips the block's use when the player sneaks holding an item, so the click reaches Heddle as unused; no usable-block test); Tempo's hardness limit is the knack's data (`max_hardness`, 5 to start), as section 4.1 already writes it.
- **The spike's A1 passed** on a dedicated server ("No blocks popped back at break speed 4"): segment 3's Momentum and Surge are plain attribute modifiers, so example 3 marks its first road as a record and example 4 is rewritten for the modifier; the ramp then needs no client copy of its step for speed only under way (b) of example 3's note (way (a) reads the step `fallData` lowers in the client's `data`). The core keeps `breakSpeed` and the margin as written (the test behaviour exercises them, and they stay the one road for a behaviour that composes speed by event); whether to keep them is the plan's session's to say (its report).
- **Heddle 0.7.1:** Knack builds against Heddle 0.7.1 (the cue on the face looked at, the HUD row's default above the crosshair, server switches in `config/heddle-server.toml`); nothing in the core rests on the cue's draw path, still being settled on `task/B-123`. Claims about Heddle below were read from 0.7.0 and stand in 0.7.1 unless marked.

**Authorities, in order:** the author's calls in the Knack contract (its `[author]` marks are not this page's to change); the contract's other statements; Heddle as built (0.7.0 when sketched, 0.7.1 for the build); the build's rules in `suite/README.md`. Where this page proposes, it says so, and every choice the contract left open is numbered in section 16, the author's first.

**Every claim about Heddle** names the Heddle type and method, read from `suite/heddle/src/main/java` on 2026-12-09: the public ones in `dev.acemagex.heddle.api` or `api.client`, and, where a behaviour of Heddle's rests on its internals (the order of the login restore, the reload, the sync's send, late binding), the internal class that does it (the mod class `Heddle` and its client entry `client/HeddleClient`, `ActivitiesImpl`, `ActivitySet`, `TimedInputsImpl`, `TimedClient`, `UnusedUseService`, `SyncService`, `SyncPayload`, `rule/Bound`, `rule/Reader`), which Knack never names in code (the test world's scripts reach some, as Heddle's own rows do). **Every claim about the game** names a class and method, read on 2026-12-09 from the sources jar of NeoForge 21.1.265's patched game (the main folder's `suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`, Mojang names), or points to the fact in Heddle's sketch that already read it (`G1` to `G12` there).

**The rule on interfaces** (since Heddle 0.5.1, kept here): an interface a mod implements (`KnackBehaviour`, `KnackClientBehaviour`) gains only `default` methods; one only Knack implements (`Knacks`, `KnackRunning`, `KnackCosts`, `KnackRun`, `KnackRuns`, `KnackApi.Services`) may gain abstract ones. **Every method of an interface a mod implements takes one record**, so a field can be added later without changing every behaviour (the contract: "A behaviour's methods take one context object").

**Frozen:** the cases of `ActivationResult` and the constants of `KnackEndReason` change only with a new major version, said in the README's change list, so a caller may switch over them without a default. The other enums (`ActivationKind`, `RunningKind`, `CostWhen`, `CarrierKind`, `SlotKind`, `KnackSource`) may gain constants in a minor version: a switch over them needs a default branch.

## 1. The shape in one paragraph

Knack 0.1.0 (mod ID `knack`, package `dev.acemagex.knack`, a third subproject of the suite's build, depending on Heddle 0.7.1 alone (0.7.0 when first sketched) and loading on a bare server with Heddle alone) supplies **behaviours** and reads **knacks** and **tool types** from the pack's data. A behaviour is Java, registered at startup in Knack's own mod-bus event `RegisterKnackEvent`, with its client half registered apart in `RegisterKnackClientEvent`; every hook takes one record. A knack file names one behaviour with its settings, a name, a cost (a Heddle quantity, taken on activation, per block or per strike), its sounds and its cue colours, and optionally a Heddle outcome to run when it is activated. A tool type file names a Heddle condition that says which stacks belong (it must answer on a client), an order between tool types so a stack belongs to exactly one, and its slots, each active or passive and each of one source: **innate** and **derived** knacks are picked by rules from the stack and never stored; **conferred** knacks are stored on the stack in the component `knack:knacks`, by slot ID, replaced whole, with a format number; a tool type that declares two active slots is refused when it loads, so no tool ever has two active knacks. Both kinds of file reach every client through a Heddle `SyncChannel`, as the JSON the server accepted. **Activation** is Heddle's unused right-click (`UnusedUseEvent`): Knack's client attaches a note naming the slot and knack it would activate; the server refuses unless the player is a real survival player, the held stack still carries that knack, the cooldown has passed and the cost would not break the tool; then the behaviour decides what activation does (nothing, start a run, switch a mode on and off). **Running state** belongs to the player: runs are Heddle activities in one of two kinds Knack registers (`knack:run`, claiming nothing; `knack:mode`, claiming `heddle:attack` and `heddle:beat` at priority 10), keyed by the knack's ID; cooldowns and each behaviour's small data live in Knack's `PlayerData` `knack:state`, as times on the player's clock, saved, kept through death, sent to that player only. A knack acts only through a stack that carries it, and keeps running when it is not held; death and a reload end runs and keep cooldowns, logout and travel keep both. Break speed obeys one rule on both sides: the client is never the faster side. Other mods and scripts reach Knack only through Heddle: the conditions `knack:has` and `knack:running`, the quantity `knack:charge`, the outcomes `knack:grant`, `knack:remove` and `knack:swap`; and through Knack's KubeJS plugin (`KnackEvents.activated`, `KnackEvents.ended`, and a read-only `Knack` object). From the core alone a player sees one thing: the tooltip line naming a stack's knack. The three behaviours of phase 2a (`knack:ramp`, `knack:burst`, `knack:timed_strike`) are segments 3 and 4, built on this interface in files of their own that this core lays out for them.

## 2. What the game and Heddle do, as far as this design rests on them

Each fact is read where it says; the design below points back by number.

- **K1. A component change resets mining.** `IItemExtension.shouldCauseBlockBreakReset` answers true for any change to a held damageable stack's components other than its damage, and `MultiPlayerGameMode.sameDestroyTarget` then restarts the block at 0 (Heddle's G3). So **nothing Knack writes while mining may go on the stack**: the component holds only which knack sits in which slot, and running state lives on the player. An outcome that grants or swaps a knack on a held stack does reset the block being mined; that is a deliberate act, not something that happens while mining.
- **K2. Break speed is computed on both sides,** last of all through NeoForge's `PlayerEvent.BreakSpeed` (`EventHooks.getBreakSpeed`, called from `Player.getDigSpeed` on client and server), after the attribute `Attributes.BLOCK_BREAK_SPEED` (`player.block_break_speed`, syncable) has multiplied it (Heddle's G5). The server does not sum progress: `ServerPlayerGameMode.incrementDestroyProgress` uses the speed of now and accepts the client's finish at 0.7 of it (G4), so a speed only the client knows, above about 1.43 times, makes blocks flicker back. A speed of 0 poisons the client's sum on a block of hardness 0 (G5). **So the two sides need not agree, but the client must never be the faster:** at `STOP_DESTROY_BLOCK` the server multiplies its speed now by the ticks since the start and accepts at 0.7 (`ServerPlayerGameMode.handleBlockBreakAction`), and at `START` it breaks at once only if its own progress is 1 or more; a slower client is harmless, and in survival an instant break sets no `destroyDelay` (`MultiPlayerGameMode.startDestroyBlock`; only creative sets it), so at 8 times on stone the client breaks a block a tick and every block it breaks while it alone is fast flickers back (the fit check, finding 3). Anything the server changes reaches the client one window later (the packet's one-way trip plus up to a client tick): a rise is then harmless, a fall the server makes first is not.
- **K3. The tooltip** is NeoForge's `ItemTooltipEvent` (`net.neoforged.neoforge.event.entity.player.ItemTooltipEvent`, `getToolTip()`, `getEntity()`, `getItemStack()`), posted on the client; Qualia's tooltip lines use it (`TooltipLines.onTooltip`, registered in `Qualia`'s constructor), so Knack needs no mixin.
- **K4. A sound to one player:** `ServerPlayer.playNotifySound(SoundEvent, SoundSource, float, float)` sends a `ClientboundSoundPacket` on that player's own connection only; on the client `LocalPlayer.playNotifySound` plays it for the local player. So "only the player sees their own cues" (the contract) holds for sounds.
- **K5. A data pack inside the mod, switched on in code:** `AddPackFindersEvent.addPackFinders(ResourceLocation packLocation, PackType packType, Component packNameDisplay, PackSource packSource, boolean alwaysActive, Pack.Position packPosition)`. Knack's test knacks and test tool type ship this way and are added only under the test switch (section 14).
- **K6. A stack's component** is registered as Qualia's is: `DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID)` and `registerComponentType(name, b -> b.persistent(codec).networkSynchronized(streamCodec))` (`Qualia`, the `VALUES` holder). It is saved with the stack and sent to clients with it.
- **K7. Data files** load through a `SimpleJsonResourceReloadListener` registered in `AddReloadListenerEvent`, as Qualia's `CarryLoader` (folder `qualia/carry`) and `EffectLoader` do; the pack writes them under `data/<namespace>/<folder>/`.
- **K8. A version handshake for a component's network form:** Qualia registers a payload type it never sends, `qualia:format`, only so NeoForge compares its version at login (`QualiaValues`'s javadoc; `net/FormatPayload`), so a client whose stream codec differs is refused at login instead of misreading every stack. Knack does the same with `knack:format` (finding 7).
- **H1. The unused right-click** (Heddle `actions.md`, sketch section 6): Heddle's client reports a fresh right-click the game found nothing to do with, carrying each mod's client note (`RegisterHeddleClientEvent.unusedUse(ResourceLocation, UnusedUseClientHandler)`; `UnusedUseClientHandler.note(UnusedUseClick)` returns `Optional<CompoundTag>`, at most 256 bytes, as written then: in fact 256 by `CompoundTag.sizeInBytes()`, an estimate of memory, B-129); the server checks the player (alive, not a spectator, no menu, no item in use, the same hotbar slot, reach, a rate, the sneaking setting) and posts `UnusedUseEvent` (`getPlayer()`, `getHit()`, `getMainHand()`, `getOffhand()`, `whileMining()`, `note(ResourceLocation)`, `isHandled()`, `setHandled()`), not cancellable. The switches for the contract's open questions 1 and 2 are Heddle's (`input.while_mining`, `input.sneaking_at_usable`), already at the contract's picks.
- **H2. The arbiter** (`activities.md`): `RegisterHeddleEvent.activityKind(ResourceLocation, ActivityRules, ActivityListener)`; `Activities.begin(ServerPlayer, BeginRequest)` answering `Begun.Started`, `Begun.AlreadyRunning` or `Begun.Refused(reason, by)`; `Activities.get(ServerPlayer, kind, key)`; `Activities.list(Player)` on either side (`ActivityView`); `Activities.clock(Player)`, the player's own clock, which stands still while they are away and, on a client, is for display only; `BeginRequest.of(kind, key).endsAt(clock)` ends a run by itself with `EndReason.EXPIRED`; `Activity.end()` always reports `EndReason.OWNER`; `ActivityListener.paused`, `resumed`, `ended`, `restored`, each given one `ActivityChange(player, activity, by, reason)`. Kinds are code only and fixed after `RegisterHeddleEvent`. `ActivityRules.survivalOnly()` refuses and ends outside `GameType.SURVIVAL` exactly, and Heddle refuses a `FakePlayer` (unless its test switch).
- **H3. State on one player** (`player-data.md`): `PlayerData.builder(Codec, StreamCodec, Supplier).format(n).migrate(...).keepOnDeath().register(DeferredRegister, name)`; `get(Player)` on either side; `set` and `update(ServerPlayer, UnaryOperator)` on the server, sent to that player only (and by NeoForge on login, respawn and travel); `HeddleClientApi.playerData().onUpdate(PlayerData, Consumer)` and `onCleared(PlayerData, Runnable)` on the client. Values are replaced whole; never written every tick.
- **H4. The cost** (`actions.md`): `PlayerActions.charge(ServerPlayer, InteractionHand, int amount, @Nullable BlockPos breakingNext, boolean simulate)` answering `Charge.Taken`, `Charge.WouldBreak(amount, wear, remaining)` or `Charge.Free`; it never breaks the tool and changes only the damage; with `breakingNext` it counts the game's own wear for that break (`Item.mineBlock`, G7). In a `BlockEvent.BreakEvent` listener the cost comes before that wear, so it passes the block and listens at `EventPriority.LOWEST` without cancelled events. `PlayerActions.breakBlock(ServerPlayer, BlockPos, BreakRequest)` is every block a knack breaks.
- **H5. Sync** (`sync.md`): `RegisterHeddleEvent.syncChannel(ResourceLocation, StreamCodec, Function<MinecraftServer, T>)` sends a value made at send time to every player on join and after `/reload`; `SyncChannel.clientValue()`, `onClientUpdate`, `onClientCleared` on the client; a value is kept under 64 KiB, and one whose encoding passes Heddle's limit is logged and **not sent at all** (no split, no truncation: `sync/SyncService.payloadOf`, past `SyncPayload.MAX_VALUE_BYTES`, 1,000,000 bytes), so a player who joins then holds no definitions, and after a `/reload` a client already connected keeps the value it had (section 4.3).
- **H6. Rules** (`rules.md`): `RegisterHeddleEvent.condition`, `quantity`, `outcome` register Knack's rule types; `ConditionType.parse(JsonObject, RuleReader)` and `answersOnClient(JsonObject)` (default false); `Condition.answersOn(Level)`; a rule read through Heddle keeps the settings JSON it was handed and re-parses that JSON whenever the registered types change (late binding), so a key Knack adds to a rule's JSON before handing it to `RuleReader` survives every re-resolve; an unknown type is not a read error but a stand-in with one log line (it answers no or 0); an outcome changes `Outputs.items()` in place by replacing a stack at its position (Qualia's `SetQuale.apply` copies the stack, changes the copy and sets it back), never growing or shrinking the list.
- **H7. On the client** (`client.md`): `RegisterHeddleClientEvent.hudPiece(ResourceLocation, HudPiece)`; `HudPiece.visible(HudQuery)`, `width`, `height`, `render(HudFrame)`; Heddle lays every mod's pieces in one row below the crosshair, in registration order. **Changed in 0.7.1:** the row's default sits above the crosshair (`hud_offset` -12 in Heddle's client config, `ClientConfig`; `client.md`).
- **H8. Timed input** (`timed-input.md`): the owner of a timed input is an activity whose kind claims `Claims.BEAT` (and `Claims.ATTACK` to suppress mining); pausing the activity pauses the input, ending it ends the input with `OWNER_ENDED`. This is why Knack's mode kind claims both (section 6).

## 3. The public types

All of `dev.acemagex.knack.api` and `dev.acemagex.knack.api.client`. What each is, who implements it, which side runs it, what is sent and saved.

### 3.1 Behaviours (mods implement; Java only, registered at startup)

```java
/** Posted on the mod bus once, during common setup, to each mod with its container active (as Heddle posts
 *  RegisterHeddleEvent). Behaviours are fixed after it. Since 0.1.0. */
public class RegisterKnackEvent extends Event implements IModBusEvent {
    /** Registers a behaviour under an ID in the registering mod's namespace. A second one under one ID throws. */
    public <S> void behaviour(ResourceLocation id, KnackBehaviour<S> behaviour);
}

/** How a behaviour is activated, read once at registration. Not frozen. */
public enum ActivationKind {
    NONE,     // never activated: a right-click is left to others (the ramp)
    START,    // activation starts a run, which ends by itself or by death or a reload (the burst)
    TOGGLE    // activation switches a run on, and the next one switches it off (the timed strike)
}

/** Which of Knack's two activity kinds a run takes (section 6). Not frozen. */
public enum RunningKind {
    PLAIN,    // knack:run: claims nothing, so any number run beside each other
    MODE      // knack:mode: claims heddle:attack and heddle:beat at priority 10, paused by a stint's session
}

/** When a knack's cost is taken: written in data as "activation", "block", "strike". Not frozen. */
public enum CostWhen { ACTIVATION, BLOCK, STRIKE }

/** What a behaviour reads from a knack file besides its settings. Made with builder(); immutable. Since 0.1.0. */
public final class BehaviourSpec {
    public static Builder builder(ActivationKind activation);
    public ActivationKind activation();
    public RunningKind running();               // default PLAIN; only for START and TOGGLE
    public Set<CostWhen> costs();               // the "when" values a knack file may give; default none (a file with a cost is refused)
    public Set<String> sounds();                // the keys its "sounds" may hold; default none
    public Set<String> cues();                  // the keys its "cues" may hold; default none
    public boolean passive();                   // may sit in a passive slot; default: activation == NONE
    public static final class Builder { /* one setter per field, then build() */ }
}

/** Implemented by mods: one way a knack can act. Every method takes one record; only defaults are ever added.
 *  S: the behaviour's own settings, immutable, read from the knack file on both sides. Since 0.1.0. */
public interface KnackBehaviour<S> {
    /** Fixed at registration. */
    BehaviourSpec spec();

    /** Either side: reads the knack file's "settings" (an empty object when the file has none). Must answer the
     *  same on both sides and act on nothing: the client reads the same JSON the server accepted (section 8). A refusal's
     *  message names the setting; Knack adds the file. */
    DataResult<S> settings(SettingsRead read);

    /** Server: a real survival player activated this knack and Knack's checks passed (section 6). The behaviour decides
     *  what activation does, through request.runs(). Default: Ignored, so a behaviour with ActivationKind.NONE
     *  need not implement it. */
    default ActivationResult activated(ActivationRequest<S> request) { return new ActivationResult.Ignored(); }

    /** Both sides: the break speed while a stack that carries this knack is held, by a real survival player.
     *  Return the new speed (query.speed() to leave it). Called in slot order, each knack given the speed the one
     *  before it returned. THE CLIENT IS NEVER THE FASTER SIDE (K2, section 8): a speed rises on the server first and
     *  falls on the client first. Read a run through query.view().speeding(), which Knack answers asymmetrically
     *  (on the server a run's speed lasts a margin past every end and pause; on a client it stops at the stated
     *  end by the client's clock), and a level of speed through query.view().data(), which a fall reaches on the
     *  client at once and on the server a margin later (KnackRunning.fallData). Never let the client's own clock
     *  start or raise a speed. A RunningKind.MODE behaviour sets no speed in 0.1.0 (a stint pauses a mode on the
     *  server first). */
    default float breakSpeed(BreakSpeedQuery<S> query) { return query.speed(); }

    /** Server: a number for scripts and rules (the quantity knack:charge): the ramp's multiplier, the burst's
     *  share of time left. Default 0. */
    default double charge(ChargeQuery<S> query) { return 0; }

    /** Server: a run of this knack ended, for a reason from the fixed list. */
    default void ended(KnackEnd<S> end) { }
    /** Server: a run was paused by an outranking activity (a stint's session), or resumed. */
    default void paused(KnackChange<S> change) { }
    default void resumed(KnackChange<S> change) { }
    /** Server: at login, a run kept through logout came back (Heddle hands Knack a new Activity handle). */
    default void restored(KnackChange<S> change) { }

    /** Server: Knack did not take a cost because it would break the tool (block or strike), and told the player. */
    default void costRefused(KnackCostRefused<S> refused) { }
}
```

**The records** (each a plain record; new fields may be added, so read them by accessor):

```java
public record SettingsRead(ResourceLocation knack, JsonObject settings, RuleReader rules, LogicalSide side) { }

/** Where a knack sits when it acts through a carrier. Since 0.1.0. */
public enum CarrierKind { HELD, WORN, PLAYER, PART }          // 0.1.0 produces HELD only (the main hand)
public enum SlotKind { ACTIVE, PASSIVE }
public enum KnackSource { INNATE, CONFERRED, DERIVED }

/** A knack on a carrier: which tool type and slot, from which source. */
public record Carried(CarrierKind kind, ItemStack stack, ToolType toolType, SlotSpec slot, KnackSource source) { }

/** The context (the contract's "the player, the kind of carrier, the carrier's stack, the slot, the knack's
 *  settings, which side"): inside the records of activated, breakSpeed, charge and costRefused. The run-life hooks
 *  (ended, paused, resumed, restored) get KnackEnd and KnackChange instead, which hold the player, the knack (its
 *  settings) and the run, since a run lives on the player and has no carrier. carried is empty only when a charge
 *  is read while no stack carrying the knack is held; the records of activated, breakSpeed and costRefused, where it
 *  is always present, give it through their own carried(). */
public record KnackContext<S>(Player player, LogicalSide side, KnackDefinition<S> knack, Optional<Carried> carried) {
    public S settings();                       // knack().settings()
    public ResourceLocation id();              // knack().id()
}

/** player: the same player as knack().player(), typed for the server, so a behaviour never casts. */
public record ActivationRequest<S>(ServerPlayer player, KnackContext<S> knack, HitResult hit, boolean whileMining, long clock,
                                   KnackRuns runs) {
    public Carried carried();                  // knack().carried(), always present here
}

/** What an activation did. Frozen. */
public sealed interface ActivationResult {
    /** Acted: Knack takes the activation cost, runs on_activate and posts KnackActivatedEvent. The run it began, or
     *  empty for an activation that acts at once and starts nothing. */
    record Started(Optional<KnackRun> run) implements ActivationResult { }
    record Stopped() implements ActivationResult { }                 // a toggle switched off: costs nothing
    record Ignored() implements ActivationResult { }                 // nothing done; the click is still Knack's (handled)
    record Refused(Component reason) implements ActivationResult { } // shown on the action bar
}

/** view: this knack's state for the player as the side asking holds it (KnackRunning.view), read once for the hook. */
public record BreakSpeedQuery<S>(KnackContext<S> knack, KnackView view, BlockState state, Optional<BlockPos> pos, float original,
                                 float speed) {
    public Carried carried();                  // always present here
}
public record ChargeQuery<S>(ServerPlayer player, KnackContext<S> knack) { }
/** by: what outranked a paused run (Heddle's ActivityChange.by), empty for resumed and restored. */
public record KnackChange<S>(ServerPlayer player, KnackDefinition<S> knack, KnackRun run, Optional<Activity> by) { }
public record KnackEnd<S>(ServerPlayer player, KnackDefinition<S> knack, KnackRun run, KnackEndReason reason) { }
public record KnackCostRefused<S>(ServerPlayer player, KnackContext<S> knack, CostWhen when, Charge.WouldBreak charge,
                                  Optional<BlockPos> pos) {
    public Carried carried();                  // always present here
}

/** Why a run ended: a fixed list (the contract's "activated again, ran out, death, reload", and what the arbiter
 *  adds). Frozen. */
public enum KnackEndReason {
    ACTIVATED_AGAIN,   // a toggle switched off by its player (Heddle: OWNER, recorded by Knack before Activity.end())
    RAN_OUT,           // its end time came (Heddle: EXPIRED)
    DEATH,             // (Heddle: DEATH)
    RELOAD,            // a /reload of the server's data (Heddle: RELOAD)
    GAME_MODE,         // the player left survival (Heddle: GAME_MODE)
    OUTRANKED,         // ended by an outranking activity (Heddle: OUTRANKED; Knack's kinds pause instead, so only a later kind would)
    STOPPED,           // ended by code (KnackRun.stop(), a command, a script), or by Knack: when another mode replaced it
                       // (R1), when an outcome took its knack off the tool (R2), when its activation cost could not be
                       // taken after it began (Heddle: OWNER, recorded by Knack before Activity.end())
    GONE               // its knack's file, or a behaviour that still runs it this way, no longer exists at login
                       // (Knack's own: Heddle drops a gone kind with a log and never reports its KIND_GONE)
}
```

`LOGOUT`, `CHANGE_DIMENSION`, `IDLE` and `TOO_FAR` have no Knack reason: both Knack kinds keep their runs through logout and travel and have no time-outs (section 6), so Heddle never ends a knack's run for them. Should one ever arrive (a later Heddle default), Knack maps it to `STOPPED` and logs once.

### 3.2 Definitions (Knack implements; read on both sides)

```java
/** One knack, read from a knack file (section 4.1). Immutable; replaced whole at each reload. */
public final class KnackDefinition<S> {
    public ResourceLocation id();
    public ResourceLocation behaviourId();
    public KnackBehaviour<S> behaviour();
    public S settings();
    public Component name();                                // the file's "name", else the key knack.<namespace>.<path>
    public List<CostSpec> costs();                          // at most one per CostWhen; empty for no cost
    public Optional<CostSpec> cost(CostWhen when);
    public Map<String, KnackSound> sounds();
    public Map<String, Integer> cues();                     // ARGB
    public Optional<Outcome> onActivate();                  // server only: empty on a client
    public JsonObject source();                             // server: the file as accepted; client: as sent (section 4.3)
}
public record CostSpec(CostWhen when, Quantity amount) { }  // amount: server only; on a client a constant 0
public record KnackSound(ResourceLocation sound, float volume, float pitch) { }

/** One tool type, read from a tool type file (section 4.2). Immutable. */
public final class ToolType {
    public ResourceLocation id();
    public int order();
    public Condition stacks();                              // answers on a client (refused at load otherwise)
    public List<SlotSpec> slots();                          // in file order; at most one ACTIVE
    public Optional<SlotSpec> slot(String id);
    public Optional<SlotSpec> activeSlot();
}
public record SlotSpec(String id, SlotKind kind, KnackSource source, List<ResourceLocation> knacks, List<Pick> picks) { }
public record Pick(Condition when, ResourceLocation knack) { }   // innate and derived slots; answers on a client

/** A knack in effect on a stack (its slot exists, it is allowed there, its file is loaded). */
public record KnackOnStack(ToolType toolType, SlotSpec slot, KnackSource source, KnackDefinition<?> knack, boolean fixed) { }
/** A conferred knack stored on a stack but not in effect: its slot is gone, it is no longer allowed there, or its
 *  file is not loaded. Kept, shown greyed in the tooltip, never acting. */
public record StoredKnack(String slot, ResourceLocation knack, boolean fixed, Component why) { }

/** Implemented by Knack only. Reached through KnackApi.knacks(). Two sets live in one game in single player, the
 *  server's and the client's (the one the server last sent, which holds no cost amounts and no on_activate), so
 *  every call names the set it reads: by a LogicalSide, or by a Level or a Player (its level's isClientSide()).
 *  Never by the calling thread. Since 0.1.0. */
public interface Knacks {
    Optional<KnackDefinition<?>> knack(LogicalSide side, ResourceLocation id);
    /** Typed: the knack when it is run by this behaviour (matched by identity), so a behaviour never casts. */
    <S> Optional<KnackDefinition<S>> knack(LogicalSide side, ResourceLocation id, KnackBehaviour<S> behaviour);
    Collection<KnackDefinition<?>> all(LogicalSide side);
    Optional<ToolType> toolType(LogicalSide side, ResourceLocation id);
    /** The one tool type this stack belongs to: the first whose condition holds, by order, then by ID. */
    Optional<ToolType> toolTypeOf(ItemStack stack, Level level);
    /** Every knack in effect on the stack, in slot order (innate and derived picked now, conferred from the component).
     *  Cached (section 4.2, "Asked of the stack alone"). */
    List<KnackOnStack> on(ItemStack stack, Level level);
    Optional<KnackOnStack> active(ItemStack stack, Level level);
    List<StoredKnack> stored(ItemStack stack, Level level);
    boolean carries(ItemStack stack, Level level, ResourceLocation knack);
    /** The contexts of every knack the player's main-hand stack carries (CarrierKind.HELD), in slot order. */
    List<KnackContext<?>> held(Player player);
    /** Typed: those run by this behaviour. */
    <S> List<KnackContext<S>> held(Player player, KnackBehaviour<S> behaviour);
    /** The held stack's context for one knack, if it carries it (a timed input's owner key, read back). */
    Optional<KnackContext<?>> held(Player player, ResourceLocation knack);
    /** The component's value on a stack: conferred knacks only, as stored (KnackSlots.EMPTY when none). Reads no set. */
    KnackSlots slots(ItemStack stack);
    /** Plays one of a knack's named sounds to that player only (K4); nothing when the file names none under that key. */
    void playSound(Player player, KnackDefinition<?> knack, String key);
}
```

### 3.3 The component (stored and synced with the stack)

```java
/** The value of the component knack:knacks: which conferred knack sits in which slot, by slot ID. Replaced whole;
 *  immutable. Saved as {format: 1, slots: {"<slot id>": {knack: "<id>", fixed: <bool, omitted when false>}}}.
 *  Since 0.1.0. */
public record KnackSlots(Map<String, Conferred> slots) {
    public static final KnackSlots EMPTY;
    public static final int FORMAT = 1;
    public static final Codec<KnackSlots> CODEC;                                          // refuses a newer format, naming it
    public static final StreamCodec<RegistryFriendlyByteBuf, KnackSlots> STREAM_CODEC;
    public Optional<Conferred> get(String slot);
    public KnackSlots with(String slot, Conferred conferred);
    public KnackSlots without(String slot);
    public record Conferred(ResourceLocation knack, boolean fixed) { }
}
```

- **Only conferred knacks are stored.** Innate and derived ones are picked from the stack each time (the contract: derived knacks are "computed by a rule ... never stored"), so a change to a tool type changes them at once.
- **A knack in a slot that no longer exists stays stored and inactive** (`StoredKnack`), and so does one no longer allowed there or whose file is not loaded: nothing is ever deleted from a stack by a reload.
- **Never written while mining** (K1): only the three outcomes and the `/knack` command write it (the api offers no writer: a mod confers a knack by running `knack:grant`), each as a whole new value on a copy of the stack (`Outputs` in place, H6).
- Registered with a persistent codec and a network codec (K6), so it travels with the stack to clients, which need it to draw the tooltip and to decide activation. Its network form is versioned by the never-sent payload `knack:format` (K8), so a client on a Knack whose stream codec differs is refused at login.
- **A downgrade:** a stack saved by a newer Knack with a newer component format fails to load whole (the codec refuses the format, as Qualia's does), so the stack is lost if the world is opened with an older Knack. Accepted precedent; the README says so.

### 3.4 Running state (Knack implements; server writes, either side reads)

```java
/** A run of a knack: a Heddle activity of kind knack:run or knack:mode, keyed by the knack's ID. Knack implements
 *  it. Valid until the run ends or the player logs out (a run kept through logout comes back with a new handle,
 *  handed to KnackBehaviour.restored). Server thread. */
public interface KnackRun {
    ResourceLocation knack();
    Activity activity();                         // Heddle's handle (a timed input's owner)
    /** The stated end, on the player's clock: what the player plays to, what the client's breakSpeed, HUD and
     *  cooldown read. Empty for a run with no end. */
    OptionalLong endsAt();
    /** The run's own end, Heddle's Activity.endsAt(): endsAt() + KnackRuns.MARGIN_TICKS. The server's speed lasts
     *  until then, and the run ends (RAN_OUT) then. */
    OptionalLong holdsUntil();
    boolean paused();
    boolean running();
    void stop();                                 // KnackEndReason.STOPPED
}

/** What KnackRuns.start answers: Knack's own, carrying the run, so a behaviour never looks it up again. */
public sealed interface RunStart {
    record Started(KnackRun run) implements RunStart { }
    record AlreadyRunning(KnackRun run) implements RunStart { }
    /** Heddle's refusal, passed through: its reason names what holds the claim. */
    record Refused(Component reason, Optional<ActivityView> by) implements RunStart { }
}

/** What an activation may do with runs; handed in ActivationRequest.runs(). Knack implements it. */
public interface KnackRuns {
    /** The margin by which the server's speed outlasts what the client plays to (section 8): 10 ticks, half a
     *  second, wider than an ordinary ping and the client clock's lag behind the server's. A constant of Knack's,
     *  known to both sides without being sent, not a setting of Knack's or of a knack (choice P15). */
    int MARGIN_TICKS = 10;

    Optional<KnackRun> current();                                // this knack's run for this player, if any
    /** Begins a run in the behaviour's RunningKind. With durationTicks, the stated end is clock + durationTicks and
     *  Heddle's end time (BeginRequest.endsAt) clock + durationTicks + MARGIN_TICKS. For RunningKind.MODE, when
     *  another knack:mode run of this player is current and not paused, Knack ends it first (STOPPED) and then
     *  begins (R1, choice A10); a paused one means something higher holds the claim, and the refusal stands.
     *  Refused, as Heddle refuses (H2): outside survival, for a stand-in, or when a higher activity holds a claim (a
     *  stint's session over a mode). */
    RunStart start(OptionalLong durationTicks);
    void stop();                                                 // a TOGGLE's off: KnackEndReason.ACTIVATED_AGAIN
}

/** A knack's state for one player as a reader sees it: from the server's state, or on a client the copy last sent.
 *  side: which side made it. speedsUntil: the clock time until which a run's speed applies, which Knack fills per
 *  side when it makes the view (Long.MAX_VALUE for a run with no end; 0 for none):
 *    server: an unpaused run's own end (Heddle's Activity.endsAt(), the stated end + MARGIN_TICKS); for a run that
 *            ended or paused for any other reason than its end by time, death or leaving survival, the moment it
 *            ended or paused + MARGIN_TICKS (Knack notes that moment, per player and knack, unsaved, in its activity
 *            listener: Heddle's ActivityView holds no pause time and an ended run has no view); else 0;
 *    client: an unpaused run's stated end (Heddle's end - MARGIN_TICKS); else 0.
 *  So the client stops first, every time. */
public record KnackView(LogicalSide side, Optional<ActivityView> run, long cooldownUntil, long clock, CompoundTag data,
                        long speedsUntil) {
    public boolean running();                    // a run exists and is not paused
    public long cooldownLeft();                  // max(0, cooldownUntil - clock)
    public OptionalLong timeLeft();              // the stated end (the run's end - MARGIN_TICKS) - clock
    /** Whether a run's speed applies now: clock < speedsUntil. */
    public boolean speeding();
}

/** Implemented by Knack only. Reached through KnackApi.running(). Since 0.1.0. */
public interface KnackRunning {
    Optional<KnackRun> run(ServerPlayer player, ResourceLocation knack);
    List<KnackRun> runs(ServerPlayer player);                                     // a list: more than one may run
    KnackView view(Player player, ResourceLocation knack);                        // either side, by the player's level
    long cooldownUntil(Player player, ResourceLocation knack);                    // either side; 0 when none
    void startCooldown(ServerPlayer player, ResourceLocation knack, long ticks);  // until clock + ticks
    void clearCooldown(ServerPlayer player, ResourceLocation knack);
    /** Either side; a copy, empty when none. On the server, during a fall's margin, the value before the fall. */
    CompoundTag data(Player player, ResourceLocation knack);
    /** Server: replaces a knack's small data for a RISE (the ramp's step going up), on both sides at once, sent to
     *  the player when it differs. Never every tick. A knack's data is Knack's to clear: at death, at a reload and on
     *  leaving survival every knack's data is cleared (section 6), so data is for state that should not outlive
     *  those; cooldowns are kept through all three. */
    void updateData(ServerPlayer player, ResourceLocation knack, UnaryOperator<CompoundTag> change);
    /** Server: replaces it for a FALL the server decides (a refused cost, a ramp lapsing): sent to the client at once,
     *  while the server's own reads keep the value before it for MARGIN_TICKS, so the client falls first. A fall inside
     *  an open margin replaces the client's value (sent only if it differs) and keeps the held value and its end: the
     *  margin counts from the first fall, so a behaviour that calls fallData every tick of the margin (example 3's
     *  rampTick, which reads the held value on the server) neither restarts it nor resends. A rise (updateData) inside
     *  a margin ends it: both sides take the new value at once. */
    void fallData(ServerPlayer player, ResourceLocation knack, UnaryOperator<CompoundTag> change);
}
```

**Saved and sent:** `knack:state`, a Heddle `PlayerData` (H3), `keepOnDeath()`, format 1. Saved form (Heddle's envelope around Knack's value):

```
{ format: 1, value: { knacks: { "<knack id>": { cooldown_until: <long, the player's clock; omitted when 0>,
                                               data: <compound; omitted when empty>,
                                               held: { data: <compound>, until: <long, the player's clock> } } } } }
```

`held` is a fall in its margin: the server reads `held.data` while the clock is before `until`; a client reads `data`. It is sent with the rest (the client ignores it) and saved, so a fall in its margin at logout finishes its margin after login (the clock stands still in between). An entry with none of the three is dropped. The server-side memory of when a run ended or paused (which fills `KnackView.speedsUntil`) is not saved: after a restart a run that ended in its margin simply has ended. Runs are not in it: Heddle saves them in `heddle:activities` (kind, key, begun, ends) and Knack reads them through `Activities.list`. **Knack's data on the player carries its format** (the contract's "The player's saved knack data carries a format number") through `PlayerData.format(1)`.

### 3.5 The cost (Knack implements; server)

```java
/** Implemented by Knack only. Reached through KnackApi.costs(). Server thread. Since 0.1.0. */
public interface KnackCosts {
    /** The knack's cost for this moment when its file's cost is taken at `when` (0 otherwise), evaluated with the
     *  player as actor and the carried stack as item, rounded to the nearest whole number, never below 0. */
    int amount(KnackContext<?> knack, CostWhen when);
    /** Simulates the cost (H4): would it break the tool? breakingNext: the block a break is about to take. */
    Charge check(KnackContext<?> knack, CostWhen when, @Nullable BlockPos breakingNext);
    /** Takes it unless it would break the tool; on WouldBreak tells the player (knack.cost.would_break, at most once a
     *  second) and calls the behaviour's costRefused. Charge.Taken(0) when the amount is 0. */
    Charge take(KnackContext<?> knack, CostWhen when, @Nullable BlockPos breakingNext);
    /** A strike, whole: checks the knack's "strike" cost together with every "block" cost the tool's other knacks
     *  will take inside that break (Knack's per-block listener runs inside PlayerActions.breakBlock, before the game's
     *  wear) and the game's own wear for that block; if the sum would break the tool, breaks nothing, tells the player
     *  and answers BreakResult.Refused; otherwise breaks the block through PlayerActions.breakBlock(player, pos,
     *  request) and, on Broken, takes the strike cost (with null as breakingNext: the wear is done). So a strike never
     *  breaks a block it cannot pay for (P8, changed). */
    BreakResult strike(KnackContext<?> knack, BlockPos pos, BreakRequest request);
}
```

- **On activation:** Knack checks before calling the behaviour and takes after `Started` (section 6). If the take then answers `WouldBreak` (the stack changed between the check and the take: the behaviour's own act, `on_activate`), the run just begun is stopped (`STOPPED`), nothing is taken and the player is told (the plan's ruling on note 19).
- **Per block:** Knack itself takes it, when the breaker is a real player (`BreakEvent.getPlayer()` a `ServerPlayer` and not a `FakePlayer`, so a machine's stand-in such as a Create deployer is never charged: the contract's "Only real players"; the one exception is `-Dknack.test=true`, for the test world) in `GameType.SURVIVAL`, for every knack that player's main-hand stack carries whose cost is `"block"`, in a `BlockEvent.BreakEvent` listener at `EventPriority.LOWEST` without cancelled events, passing the block as `breakingNext` (H4). Whether the knack is "acting" on that block is the amount's business, written in data with Knack's condition and quantity (Momentum's "above 2 times", section 4.1); a behaviour needs no hook for it.
- **Per strike:** the behaviour calls `KnackCosts.strike` (section 9, the strike sketch), never `breakBlock` with its own check and take.
- **A knack never breaks its own tool** (the author's call): `PlayerActions.charge` refuses any cost that, with the game's own wear for the coming break, would take the last point (H4). What "the knack does not act" means for each `when` is in section 12, contract point 1.

### 3.6 Events on the NeoForge bus (Knack posts; Java mods listen)

```java
/** Posted on the server thread after an activation acted (ActivationResult.Started, with or without a run), after the
 *  cost was taken and on_activate ran. A notice: not cancellable. Since 0.1.0. */
public final class KnackActivatedEvent extends PlayerEvent {
    public ServerPlayer getPlayer();
    public KnackDefinition<?> getKnack();
    public ItemStack getStack();                 // the main-hand stack, as it was
    public String getSlot();
}

/** Posted on the server thread when a run of a knack ended. A notice. Since 0.1.0. */
public final class KnackEndedEvent extends PlayerEvent {
    public ServerPlayer getPlayer();
    public ResourceLocation getKnack();
    public KnackEndReason getReason();
}
```

### 3.7 The entry point

```java
/** Knack's services. Since 0.1.0. */
public final class KnackApi {
    public static Knacks knacks();               // either side
    public static KnackRunning running();        // server writes; either side reads
    public static KnackCosts costs();            // server
    @ApiStatus.Internal public static synchronized void install(Services impl);   // caller checked, as HeddleApi.install
    @ApiStatus.Internal public interface Services { Knacks knacks(); KnackRunning running(); KnackCosts costs(); }
}
```

### 3.8 The client half (`dev.acemagex.knack.api.client`; client code only)

```java
/** Posted on the mod bus on the physical client only, once, during client setup. Since 0.1.0. */
public class RegisterKnackClientEvent extends Event implements IModBusEvent {
    /** Under the same ID as the behaviour's server half; S must be the same settings type. */
    public <S> void behaviour(ResourceLocation id, KnackClientBehaviour<S> behaviour);
}

public record KnackHudQuery<S>(LocalPlayer player, KnackContext<S> knack, KnackView view) { }
public record KnackHudFrame<S>(KnackHudQuery<S> query, GuiGraphics graphics, DeltaTracker delta, int x, int y) { }

/** Implemented by mods, on the client: what a behaviour draws. Empty defaults. Since 0.1.0. */
public interface KnackClientBehaviour<S> {
    /** Asked every frame for each knack the main-hand stack carries, active first: keep it cheap. */
    default boolean hudVisible(KnackHudQuery<S> query) { return false; }
    default int hudWidth(KnackHudQuery<S> query) { return 0; }
    default int hudHeight(KnackHudQuery<S> query) { return 0; }
    /** Top-left corner at frame.x(), frame.y(). */
    default void renderHud(KnackHudFrame<S> frame) { }
}
```

- **One HUD piece of Heddle's for all of Knack:** Knack registers `knack:held` through `RegisterHeddleClientEvent.hudPiece` (H7) and lays the visible elements of the held stack's knacks out in it, left to right, active first, 4 GUI pixels apart. So "the HUD shows the held tool's" (the contract) holds by construction, and Heddle's row places Knack's piece beside Stint's later.
- **Cues in the world** are not a Knack hook: the timed strike draws its cue through Heddle's own `TimedInputClientHandler` and `BlockCues` (section 9). A world cue for another behaviour, when one needs it, comes as a default method.
- What the client half reads is the same `KnackContext` and `KnackView` the server half does, from the synced definitions and `knack:state`.

### 3.9 Which side runs what, what is sent, saved, set

| What | Runs on | Sent | Saved | A setting? |
|---|---|---|---|---|
| Behaviour registry, `RegisterKnackEvent` | both, at startup | no | no | no |
| Knack and tool type files | read on the server; the accepted JSON, without its server-only parts, re-read on each client | `knack:definitions` channel, on join and after `/reload` | no (the pack's data) | the pack's data |
| The component's network version | both | `knack:format`, a payload type registered and never sent, compared by NeoForge at login (K8) | no | no |
| `knack:knacks` component | both | with the stack | with the stack | no |
| Activation's checks, `activated`, cost, `on_activate` | server | (Heddle's `heddle:unused_use` carries Knack's note) | no | no |
| Activation's note | client | in Heddle's report | no | no |
| Runs | server (Heddle's arbiter) | Heddle's `heddle:activities` to that player | Heddle's `heddle:activities` | no |
| Cooldowns, behaviour data | server writes | `knack:state` to that player | `knack:state` | no |
| `breakSpeed` | both | no | no | no |
| Tooltip line | client | no | no | no |
| HUD elements | client | no | no | no (Heddle's `hud_offset`, `hud_scale`, `hide_hud` move and hide the row) |
| `knack.test` switch | both | no | no | the JVM property `-Dknack.test=true` only |

Knack 0.1.0 has **no config file of its own**: every number is in the pack's knack files, and the player's HUD settings are Heddle's. It sends **no network payload of its own**: it rides on Heddle's report, Heddle's sync channel, Heddle's `PlayerData` and the component's own sync. The one payload type it registers, `knack:format`, is never sent; it exists so NeoForge refuses a client whose Knack network version differs (K8), with its version `"1"` (`RegisterPayloadHandlersEvent`'s registrar version, as Qualia's).

## 4. The two file formats

The pack writes both under its own namespace (`faetouched` in this pack; this sketch's segment 5 examples use it because they are this pack's files). **The mod's own pages write a pack's IDs as `mypack:`, never `faetouched:`** (the plan's point; the build's rule 3 keeps `faetouched:` out of the jar, and the pages out of the habit). Every file carries `"format": 1`, checked with Heddle's `DataFormat` (`DataFormat.builder(id, 1).build()`, `check(json, file)`), so every format refusal reads as Heddle's table says. **Any key a file does not know is refused**, so a typo is caught when the file loads. A refused file is left out, with one log line naming the file and the reason; the rest load.

### 4.1 A knack file: `data/<namespace>/knack/knack/<path>.json`

It declares the knack `<namespace>:<path>`. The four files the pack will write in segment 5, with the contract's starting numbers (each behaviour's `settings` are its segment's to fix; these are this page's proposal, written so the core's reader can be checked against them):

`data/faetouched/knack/knack/momentum.json`:

```json
{
  "format": 1,
  "behaviour": "knack:ramp",
  "settings": { "max_multiplier": 2.5, "ramp_ticks": 120, "grace_ticks": 20, "step": 0.25 },
  "cost": {
    "when": "block",
    "amount": { "type": "if",
                "condition": { "type": "compare", "left": { "type": "knack:charge" }, "op": ">", "right": 2 },
                "then": 1 }
  },
  "sounds": { "full": "minecraft:block.amethyst_block.chime" },
  "cues": { "meter": "#FF40C0FF", "meter_full": "#FFFFC400" }
}
```

`data/faetouched/knack/knack/surge.json`:

```json
{
  "format": 1,
  "behaviour": "knack:burst",
  "settings": { "multiplier": 8, "duration_ticks": 100, "cooldown_ticks": 600 },
  "cost": { "when": "activation", "amount": 10 },
  "sounds": { "start": "minecraft:block.beacon.power_select", "end": "minecraft:block.beacon.deactivate",
              "ready": "minecraft:block.note_block.chime" },
  "cues": { "timer": "#FF40C0FF", "cooldown": "#80FFFFFF" }
}
```

`data/faetouched/knack/knack/tempo_striking.json`:

```json
{
  "format": 1,
  "behaviour": "knack:timed_strike",
  "name": "knack.faetouched.tempo_striking",
  "settings": { "period_ticks": 8, "window_ticks": 2, "max_hardness": 5, "miss_ticks": 6 },
  "cost": { "when": "strike", "amount": 1 },
  "sounds": { "beat": { "sound": "minecraft:block.note_block.hat", "volume": 0.3 },
              "on": "minecraft:block.beacon.activate", "off": "minecraft:block.beacon.deactivate" },
  "cues": { "fade_to": "#CC2255FF", "window": "#E0FFC400", "miss": "#E0FF2020" }
}
```

The fields:

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1` |
| `behaviour` | yes | A registered behaviour's ID (`knack:ramp`, `knack:burst`, `knack:timed_strike`, or another mod's) |
| `name` | no | A translation key or a text component (`{ "text": "Surge" }`). Left out: the key `knack.<namespace>.<path>` (`knack.faetouched.surge`), each `/` in the path turned into `.`. Translated on each player's client; a dedicated server prints the key |
| `settings` | no | The behaviour's own settings, an object; left out: `{}`. What it may hold is on the behaviour's page (`docs/ramp.md`, `burst.md`, `timed-strike.md`) |
| `cost` | no | One cost, `{ "when": "activation" \| "block" \| "strike", "amount": <a number or a Heddle quantity> }`, or a list of them with different `when`s (a knack costed on activation and per block while it runs). The amount is evaluated on the server with the player as actor and the tool as item, rounded to the nearest whole number, never below 0. **Inside a knack file, `knack:charge` and `knack:running` without a `"knack"` mean this file's knack:** Knack adds `"knack": "<this file's ID>"` to each such object before handing the amount to Heddle's reader, and the key survives every re-resolve (H6). Left out: no cost |
| `sounds` | no | Named sounds, each a sound event ID or `{ "sound": <id>, "volume": <0 to 4, default 1>, "pitch": <0.5 to 2, default 1> }`, under the keys the behaviour names. Played to the player alone (K4). Vanilla sounds are placeholders until the author makes final ones (the contract) |
| `cues` | no | Named colours, `"#RRGGBB"` (opaque) or `"#AARRGGBB"`, under the keys the behaviour names, for its HUD element and cue |
| `on_activate` | no | A Heddle outcome run on the server when an activation acts (`Started`, with the player as actor, the tool as item and as the one output, so a script outcome can mark it); only for a behaviour that is activated. The contract: "an outcome that a knack's data may name to run on the server when it is activated" |

**Refused at load** (message as it will read, with the file's ID in front):

| The file | Message |
|---|---|
| no `behaviour` | `no "behaviour": name one of the registered behaviours (knack:ramp, knack:burst, ...)` (the list printed) |
| an unknown behaviour | `behaviour knack:rampp is not registered (registered: ...)` |
| an unknown key | `unknown key "cooldown": a knack file holds format, behaviour, name, settings, cost, sounds, cues, on_activate` |
| `settings` not an object, or refused by the behaviour | `settings: <the behaviour's message>` |
| a `cost.when` the behaviour does not take | `cost: knack:burst is costed on activation only, not per block` |
| two costs with the same `when` | `cost: two costs per block: a knack has at most one cost for each "when"` |
| a `cost.amount` that does not read (bad settings of a known type) | `cost.amount: <Heddle's path and message>` |
| a sound key the behaviour does not name | `sounds: "boom" is not a sound of knack:burst (it names start, end, ready)` |
| a sound ID that is not a registered sound event | `sounds.start: no sound event minecraft:block.beacon.powr_select` |
| a cue key the behaviour does not name, or a colour that does not read | `cues: "glow" is not a cue of knack:burst (it names timer, cooldown)` / `cues.timer: "#4C0FF" is not #RRGGBB or #AARRGGBB` |
| `on_activate` on a behaviour that is never activated | `on_activate: knack:ramp is never activated` |
| the namespace `minecraft` | `the minecraft namespace is the game's: use your pack's own` |
| the namespace `knack` (choice A8, the author's answer) | `the knack namespace is Knack's: use your pack's own` |

**Not refused:** a rule of a type nobody registered (a typo in `"type"`) is no read error in Heddle: it loads as a stand-in that answers 0 (or no), with one line in the log (H6). So a misspelt type in `cost.amount` costs nothing; the log line is the only sign, and `/knack list` repeats it for each knack whose rules hold a stand-in.

**Schema:** `schemas/knack.schema.json` (Draft 2020-12): the keys above with `additionalProperties: false`; `cost.amount` and `on_activate` by `$ref` to Heddle's `../../heddle/schemas/rule.schema.json` (as Qualia's `rules.schema.json` does) widened by Knack's own `schemas/rules.schema.json` (its five rule types); and one `if`/`then` per known behaviour (`"behaviour": { "const": "knack:ramp" }` then `settings` against `schemas/settings/ramp.schema.json`), the three built-ins and the two test behaviours. A behaviour from another mod passes with `settings` as any object.

### 4.2 A tool type file: `data/<namespace>/knack/tool_type/<path>.json`

`data/faetouched/knack/tool_type/pickaxe.json`, the one tool type of phase 2a (the contract: "pickaxes, whose knacks act on anything a pickaxe mines"):

```json
{
  "format": 1,
  "stacks": { "type": "heddle:tool_can", "ability": "pickaxe_dig" },
  "order": 100,
  "slots": [
    { "id": "active", "kind": "active", "source": "conferred",
      "knacks": ["faetouched:momentum", "faetouched:surge", "faetouched:tempo_striking"] }
  ]
}
```

And, to show the shape of what 0.1.0 reads but the pack does not use yet, a tool type with all three sources (not a pack file):

```json
{
  "format": 1,
  "stacks": { "type": "heddle:tool_can", "ability": "shovel_dig" },
  "order": 100,
  "slots": [
    { "id": "material", "kind": "passive", "source": "innate",
      "pick": [ { "when": { "type": "predicate",
                            "predicate": { "condition": "minecraft:match_tool", "predicate": { "items": "minecraft:golden_shovel" } } },
                  "knack": "mypack:gilded" } ] },
    { "id": "temper", "kind": "passive", "source": "derived",
      "pick": [ { "when": { "type": "qualia:quale_is", "quale": "mypack:temper", "at_least": "hard" }, "knack": "mypack:steady" } ] },
    { "id": "active", "kind": "active", "source": "conferred", "knacks": ["mypack:surge"] }
  ]
}
```

(That second file would be refused as written today, for its innate slot alone: a pick's condition must answer on a client, and Heddle's `predicate` (here vanilla's `minecraft:match_tool` on the context's item, which Heddle hands vanilla as the tool) is server-only (`rules.md`, "Rules on a client"). Heddle 0.7.0 has no client-safe condition that asks a stack's item ID or tag, so **an innate knack by item type cannot be declared until one exists** (section 13, point 3). The derived slot loads: `qualia:quale_is` answers on a client (`QualeIs`'s type declares `answersOnClient` true, since Qualia 0.9.0). Choice P6.)

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1` |
| `stacks` | yes | A Heddle condition, tested with the stack as the context's item, that says which stacks are of this tool type. **Must answer on a client** (`Condition.answersOnClient()`), since the client decides activation and draws (the contract, "Tool types"); `heddle:tool_can` does (H6). **Asked of the stack alone** (below). What makes a stack a pickaxe is asked of the stack, never an item tag (the contract) |
| `order` | no | A whole number, default 0. A stack belongs to the **first** tool type whose `stacks` holds, lowest `order` first, then by ID; so a tool that is both pickaxe and axe is one of them. Two tool types with the same order are logged once at load, naming both |
| `slots` | yes | A list of slots, at least one, in the order the tooltip shows them |
| `slots[].id` | yes | 1 to 32 characters of `a-z`, `0-9`, `_`; unique in the file. A conferred knack is stored under it |
| `slots[].kind` | yes | `"active"` (activated by the right-click; at most one per tool type) or `"passive"` |
| `slots[].source` | yes | One source: `"conferred"` (written on the stack by an outcome), `"innate"` (declared for the item) or `"derived"` (computed from the tool's parts, materials or qualia) |
| `slots[].knacks` | conferred only | The knacks this slot may hold, in the order `knack:swap` cycles through them |
| `slots[].pick` | innate and derived only | `[ { "when": <condition>, "knack": <id> } ]`: the first whose condition holds on the stack is the knack, else none. Each condition must answer on a client |

Innate and derived slots read the same way; the word is kept apart in data because the contract keeps them apart ("innate (declared for the item type) ... derived (computed by a rule from a tool's parts, materials and qualia, never stored)") and so a tooltip, a script and a later wear system can tell them apart.

**Asked of the stack alone.** `stacks` and every pick's `when` must depend on the stack only (its item and its components), never on the world, the player, the time or the light: a client-safe condition that reads the world (`time_of_day`, `moon_phase`, `light`) can answer differently on the two sides at a boundary, and then the tool type, the knacks and the break speed disagree (K2). Knack cannot enforce this (Heddle has no way for a condition type to declare that it reads the stack alone; section 13), so the format states it, the page for pack makers repeats it, and the context Knack builds for these conditions holds the level (Heddle's `RuleContext.of(level)` needs one) and the stack, and no actor, position or block, so a condition that needs them answers no. **So the answers are cached:** `Knacks.on`, `active`, `stored` and `toolTypeOf` keep their result keyed by the item and its component patch (`ItemStack.hashItemAndComponents` for the key, `ItemStack.isSameItemSameComponents` to confirm), the definitions' generation (raised at each load or sync) and Heddle's rule types' generation; the HUD piece also memoises per frame, since Heddle asks a `HudPiece` for `visible`, `width`, `height` and `render` each frame (`HudPiece`). Without it, `heddle:tool_can`'s "no" alone builds a translatable component with the stack's name on every `BreakSpeed` tick.

**Refused at load:**

| The file | Message |
|---|---|
| **two active slots** | `two active slots ("active" and "second"): a tool never has more than one active knack` |
| a slot with two sources (a list, or `knacks` with `pick`) | `slot "active": one source per slot ("source": "conferred" holds "knacks"; "innate" and "derived" hold "pick")` |
| a duplicate slot ID, or one that is not `[a-z0-9_]{1,32}` | `slot "Active": an ID is 1 to 32 of a-z, 0-9 and _` / `two slots named "active"` |
| `stacks`, or a `pick`'s `when`, that does not answer on a client | `stacks: heddle:predicate needs the server; a tool type's condition must answer on a client` |
| ... because it names a rule type nobody registered (Heddle reads it as a stand-in, which does not answer on a client) | `stacks: no rule type heddle:tool_cann is registered` (Knack names the unknown type rather than saying "needs the server", which would mislead) |
| a condition that does not read | `stacks: <Heddle's path and message>` |
| a passive slot naming a knack whose behaviour cannot be passive | `slot "material": faetouched:surge is activated (knack:burst) and cannot sit in a passive slot` (that knack left out of the slot, the file kept) |
| a knack ID with no knack file | logged once (`slot "active": no knack faetouched:surgee (left out)`), the file kept: knack files may arrive in a later pack |
| no slots, an unknown key, the namespace `minecraft` or `knack` | as for knack files |

**Schema:** `schemas/tool_type.schema.json`: the keys above; `slots` with `maxContains: 1` over `{ "properties": { "kind": { "const": "active" } } }` (Draft 2020-12's `contains`/`maxContains`), so an editor shows the second active slot as an error before the game does; `stacks` and `when` by `$ref` to the rule schemas.

### 4.3 The definitions channel (synced, so its format is fixed now)

`knack:definitions`, registered with `RegisterHeddleEvent.syncChannel` (H5): `{ format: 1, knacks: { "<id>": "<the file's JSON, as accepted, without its server-only parts>" }, tool_types: { "<id>": "<JSON>" } }`, as a stream: the format, then two maps of ID to string (`ByteBufCodecs.stringUtf8(int)` with a limit raised to the channel's budget, not `STRING_UTF8`'s 32,767 characters). **What is left out:** each cost's `amount` (the `when` stays, so the client knows a knack is costed) and `on_activate`; tool types are sent whole (their conditions answer on a client). On the client Knack re-reads each file with the same readers (section 8): a cost reads with an amount of 0, `on_activate` as none. A client that reads a newer `format` logs once and holds no definitions, so it shows no knack and sends no activation note, rather than misread one. Order is stable on both sides (Gson keeps key order; slots are a list; tool types' ties fall to the ID).

**The budget.** Heddle asks that a channel's value stay under 64 KiB (`SyncChannel`'s javadoc, `sync.md`: guidance), and **refuses to send one whose encoding passes 1,000,000 bytes** (`SyncPayload.MAX_VALUE_BYTES`, checked in `SyncService.payloadOf`), sending nothing then: past that cut-off a player who joins gets no knack (no tooltip, no activation note, no client break speed, while the server still speeds: harmless, but nothing works), and after a `/reload` past it a client already connected keeps the set it had (Heddle sends nothing, and a client keeps its old value: `sync.md`), so its knacks disagree with the server's. So Knack measures the encoded value at every load and logs a warning past **48 KiB** (`knack definitions are <n> KiB; a Heddle channel should stay under 64 KiB, and past 1,000,000 bytes Heddle sends none: joining players get no knack and connected ones keep the old set`), repeated by `/knack list`. Some 40 knack files of about 0.5 KiB each without their amounts stay near 20 KiB. Splitting a large value is a want from Heddle (section 13), not Knack's to build.

## 5. Slots and sources: what 0.1.0 builds, and what it only shapes

| | Built and exercised in phase 2a | Built, not exercised until a pack uses it | Only shaped |
|---|---|---|---|
| Carriers | The main hand (`CarrierKind.HELD`) | | `WORN`, `PLAYER`, `PART` named in the enum; nothing produces them (the contract: "Phase 2a builds and tests the held tool only") |
| Sources | Conferred, in an active slot | Innate and derived picks, read and resolved by `Knacks.on`, tested in plain tests and by the test tool type; a derived knack from qualia works today (`qualia:quale_is` answers on a client) | An innate knack by item type waits for a client-safe "item is" condition, which Heddle 0.7.0 lacks (section 13, point 3); a derived knack from a tool's parts waits for Haft and Helm (phase 5) |
| Slot kinds | Active | Passive: resolved, its knacks' `breakSpeed` hooks called, shown in the tooltip | |
| Fixed and swappable conferred knacks | Swappable (the swap item) | `fixed` stored, honoured by `knack:swap` and `knack:remove` (refused without `force`) | |
| More than one run | One per tool; two tools, two runs | | |

Built now because it is cheap and fixed in a stored or synced format (the gameplan's test); left as a shape where building would mean guessing at a mod that does not exist (worn equipment, parts).

## 6. Activation, running state and the cost, end to end

### Knack's two activity kinds, registered in `RegisterHeddleEvent`

```java
static ActivityRules.Builder knackRules() {
    return ActivityRules.builder().onLogout(Keep.KEEP).onChangeDimension(Keep.KEEP)    // the player's, so kept
            .onDeath(Keep.END).onReload(Keep.END).survivalOnly();                      // the author's calls
}
e.activityKind(KnackIds.RUN, knackRules().build(), listener);                         // knack:run, priority 0, no claims
e.activityKind(KnackIds.MODE, knackRules().claims(Set.of(Claims.ATTACK, Claims.BEAT)).priority(10)
        .whenOutranked(WhenOutranked.PAUSE).build(), listener);                       // knack:mode
```

- **The key is the knack's ID**, so a second tool carrying the same knack shares its run (the contract: "A second tool that carries the same knack shares them").
- **`knack:mode` claims `heddle:beat`,** so two strike modes cannot run at once (one beat, H8), and a stint's session (priority 20, claiming both) pauses a running mode and gives it back (Heddle's choice A7). It does not use `oneAtATime()`: the claim would refuse a second mode at equal priority, so Knack itself ends the player's other unpaused mode before beginning a new one (R1, in `KnackRuns.start`; below). Two `knack:run` runs (a burst from each of two pickaxes with different burst knacks) run side by side: the contract's "more than one knack can be running".
- **Why two fixed kinds and not one per behaviour:** a kind must be registered inside `RegisterHeddleEvent`, which Heddle posts once in mod order (`Heddle.postRegistration`), and behaviours are registered in Knack's own event; tying the two would make Knack post its event from inside Heddle's, an ordering nobody needs. A behaviour picks `RunningKind`; a third kind is a new enum constant (choice P1; P2 says why that enum is not frozen).
- **The listener** maps each `ActivityChange` to the behaviour of the knack named by the key (looked up in the current definitions, and for an end during a reload in the set before it, so a run whose file was removed still ends through its behaviour), turns `EndReason` into `KnackEndReason` (`OWNER` into the reason Knack recorded before calling `Activity.end()`: `ACTIVATED_AGAIN`, `STOPPED`, or `GONE` for a run Knack ends at login, section 6's Login row), posts `KnackEndedEvent`, and fires the plugin's `ended`. It also notes, server-side and unsaved, when each run paused or ended, which fills the server's `KnackView.speedsUntil` (section 8).

### No mode left on a tool that no longer carries it (choice A10: R1 and R2 as proposed, R3 changed by the author)

A run never ends because the tool left the hand (the author's call). But a toggle whose knack is swapped off its tool would otherwise be left on with no way for the player to switch it off: the right-click now reaches the tool's new knack, the HUD draws only the held stack's knacks, and a second mode on another tool would be refused by the first's claim (the fit check, finding 2). The proposal, until the author answers A10:

- **R1, one mode per player:** `KnackRuns.start` for `RunningKind.MODE` ends the player's other unpaused `knack:mode` run first (`STOPPED`), then begins. A paused one stays (something higher holds the claim), and the new mode is refused with Heddle's reason, which names the holder.
- **R2, an outcome ends what it takes off:** `knack:swap`, `knack:remove`, and `knack:grant` with `replace`, when the context's actor is a player with a current `knack:mode` run of the knack it takes off that stack, end that run (`STOPPED`). A `knack:run` run (the burst) is left: it ends by itself.
- **R3, segment 4's duty (changed by the author, 2026-12-09):** the strike's client half plays the beat's sound on every beat for as long as the mode runs unpaused, whatever the player holds ("The beat should SOUND, even when another tool is held, so the player still has clear feedback that the state is active"); it shows the cue on the block only while `engaged` (a tool carrying the knack held): **the plan's reading**, since the author changed the sound alone. Heddle 0.7.1 calls `beat()` whatever is held (`TimedClient.onTick`), so this needs nothing of Heddle.

What remains after R1 and R2 (a strike mode whose stack is destroyed or given away) suppresses nothing (`engaged` is false while no carried stack is held) but keeps beating, by the author's R3, until the player's next mode, death, a reload, leaving survival or `/knack stop`.

### Activation, from the click to the behaviour

1. **Client** (Knack's `UnusedUseClientHandler`, registered through `RegisterHeddleClientEvent.unusedUse(knack:activate, ...)`): for the local player in survival (`gameMode.getPlayerMode() == GameType.SURVIVAL`), `Knacks.active(mainHand)` gives the active knack; if its behaviour's `ActivationKind` is not `NONE`, the note was `{ slot: "active", knack: "faetouched:surge" }` (written here as "well under 256 bytes", which was wrong: Heddle measures a note with `CompoundTag.sizeInBytes()`, an estimate of memory, and this note was 310, over 256, so it was never sent and no knack started, B-129; since 0.2.1 the note is one int, a hash of the slot and the knack, Heddle 0.8.0's `UnusedUseNotes` holds the limit); otherwise no note. Heddle sends it with its report only when the game did nothing with the click (H1).
2. **Server** (Knack's listener on `UnusedUseEvent`, normal priority): return if `isHandled()`; return if there is no `knack:activate` note (the click was never Knack's); return for a `FakePlayer` (unless `-Dknack.test=true`) or a mode other than `GameType.SURVIVAL`.
3. Resolve `Knacks.active(e.getMainHand())` on the server. If it is not the note's slot and knack (the stack changed, a reload, a modified client), return without handling: the press is not Knack's.
4. **From here the click is Knack's: `setHandled()`.** Build `KnackContext` (`Carried(HELD, mainHand, toolType, slot, source)`).
5. If no run of this knack is current (`KnackRunning.run`): if `cooldownUntil > clock`, show `knack.cooldown` (the knack's name, seconds left) on the action bar and stop; if the knack has an `"activation"` cost and `KnackCosts.check(ctx, ACTIVATION, null)` answers `WouldBreak`, show `knack.cost.would_break` and stop. (A toggle switching off, or a press during a burst, is not checked: it starts nothing.)
6. Call `behaviour.activated(new ActivationRequest<>(player, ctx, e.getHit(), e.whileMining(), clock, runs))`.
7. On `Started(run)`: `KnackCosts.take(ctx, ACTIVATION, null)`; if that answers `WouldBreak` (the stack changed since step 5), stop the run if there is one (`STOPPED`), take nothing, tell the player, and stop here. Otherwise run `on_activate` (H6) with the player as actor and a copy of the tool as item and as the one output, writing the output back to the main hand only if it changed; post `KnackActivatedEvent`; the plugin's `activated`. On `Refused(reason)`: the reason on the action bar. On `Stopped` and `Ignored`: nothing more.

**What a modified client gains** is what Heddle's choice A2 accepts: it can claim an unused click; every check that matters (the stack, survival, the cooldown, the cost) is the server's.

### Break speed

Knack listens to `PlayerEvent.BreakSpeed` on both sides (K2), once: for a real player in survival (never a `FakePlayer`, but for `-Dknack.test=true`, so the test world's stand-in can be measured; on a client the local player only), it walks `Knacks.held(player)` in slot order and hands each behaviour's `breakSpeed` the speed the one before returned, with that knack's `KnackView` as the asking side holds it, then sets the event's new speed. Knack never sets a speed of 0 or cancels the event (K2). So two knacks on one tool (an active and a passive) compose in a fixed order on both sides, and segments 3 and 4 never both listen to the event.

### Lifecycle and running state

| Moment | The stored component | Runs (Heddle's arbiter) | Cooldowns and behaviour data (`knack:state`) | HUD and the client's copy | Which call does it |
|---|---|---|---|---|---|
| **Logout** | Saved with the stack | Kept (`onLogout(KEEP)`): saved in `heddle:activities`; the clock stands still | Saved, unchanged; times stand still with the clock | Gone with the client's world | Heddle's `PlayerLoggedOutEvent` handling; `PlayerData`'s serializer |
| **Login** | Loaded with the stack, sent | Restored: Heddle begins them again with new handles. **A restored mode's beat is restarted by Heddle itself**, from the spec saved with the activity and before the owner hears of it (`ActivitiesImpl`'s login restore calls its observer's `restored`, which restarts the timed input in `TimedInputsImpl.restored`, then the listener's): so `behaviour.restored` must not start another (it would get an empty `Optional`), and the beat carries the `data` (cue colours) saved when it started, not the current file's. **A run whose knack's file is gone,** or whose behaviour now has another `RunningKind` or is never activated (the pack changed between sessions), Knack ends itself (`GONE`, recorded, then `Activity.end()`); its behaviour is not told (there is no previous set at login, so no `ended`), `KnackEndedEvent` still posts | Loaded (format checked, H3), sent to the player | `knack:definitions` sent; `knack:state` and `heddle:activities` sent; the HUD reads them | `ActivityListener.restored`; NeoForge's attachment sync on login (G11) |
| **Death** | Unchanged (the stack drops, or is kept with keepInventory: only the stack's fate changes) | Ended: `DEATH` (`onDeath(END)`); `behaviour.ended`, `KnackEndedEvent`. `/kill` is a death; a totem of undying stops the death (`LivingEntity.checkTotemDeathProtection` before `die()`), so no `LivingDeathEvent` and nothing ends | Cooldowns kept (`keepOnDeath`); every knack's `data` cleared by Knack's own `LivingDeathEvent` listener at `EventPriority.LOWEST`, not cancelled, since a ramp's step should not outlive death. **Ordering:** it runs after Heddle's ends (also at the lowest priority) because Heddle registered its listener first and Knack is constructed after Heddle (`ordering="AFTER"` in Knack's `neoforge.mods.toml`); the dependency is written beside Knack's registration | Run disappears from the copy | `ActivityListener.ended`; Knack's death listener; `PlayerData.update` |
| **Respawn** | (as death) | None running | Copied to the new player (`copyOnDeath`), sent | `PlayerDataClient.onCleared` then `onUpdate` with the kept cooldowns | NeoForge's `AttachmentInternals.onPlayerClone` (G11) |
| **The End's exit portal** | Unchanged | Kept: a respawn without a death (`PlayerList.respawn` keeping all data; `PlayerEvent.Clone` with `isWasDeath()` false, so NeoForge copies every attachment); no `PlayerChangedDimensionEvent` and no death. Heddle treats `PlayerRespawnEvent` with `isEndConquered()` as a change of dimension (`Heddle.listenForActivities` calls `ActivitiesImpl.onChangeDimension`), which Knack's kinds keep (`onChangeDimension(KEEP)`), and restarts a mode's beat on `PlayerRespawnEvent` | Kept, copied, sent | `onCleared` then `onUpdate` | NeoForge's `AttachmentInternals.copyEntityAttachments`; Heddle's `TimedInputsImpl.onRestart` |
| **A portal** | Unchanged | Kept (`onChangeDimension(KEEP)`); Heddle re-sends | Kept; re-sent by NeoForge on travel | `onCleared` then `onUpdate`; the HUD redraws from the new copy | Heddle; NeoForge's attachment sync on travel |
| **A change of game mode** | Unchanged | Leaving survival (spectator included) ends them: `GAME_MODE` (`survivalOnly()`), at the next player tick after the game's event (Heddle's `onGameMode` only marks the player; the tick checks), else at Heddle's once-a-second check | Cooldowns kept; every knack's `data` cleared when the new mode is not survival, by Knack's own `PlayerChangeGameModeEvent` listener (lowest priority, not cancelled), so the ramp's step, which is no activity and hears no `GAME_MODE` end, does not outlive a trip to creative; a change the game makes with no event (`ServerPlayerGameMode.changeGameModeForPlayer`, as Heddle's H14 found) is caught by Knack's own once-a-second check on each player (`PlayerTickEvent.Post`, every 20th tick: not in survival and holding data, cleared), as Heddle's arbiter catches it for runs | The HUD shows nothing outside survival (Knack's piece answers not visible) | Heddle's `PlayerChangeGameModeEvent` handling; Knack's listener and once-a-second check |
| **`/reload`** | Unchanged; a knack whose slot or file is gone becomes stored and inactive | Ended, **for players online**: `RELOAD` (`onReload(END)`; Heddle's `ActivitiesImpl.onReload` walks the player list). A player offline, or one who disconnects inside the reload, keeps runs and data, which come back at login (a restored mode with its old beat): accepted. A run whose file was removed still ends through its behaviour (the previous set). **Ordering:** Knack's loader installs the new set in the reload's apply stage, before `PlayerList.reloadResources` posts `OnDatapackSyncEvent`, where Heddle ends the runs (ticks may run between); so Knack keeps the previous set until its own `OnDatapackSyncEvent` listener, registered at a priority below Heddle's, drops it after Heddle has told the ends. (Knack does not defer installing to that event: Heddle's channel computes its value at send time in its own handler, `SyncService.onDatapackSync`, and would send the old set.) | Cooldowns kept; every `data` cleared for players online, through `fallData` (the client falls first), in that same listener | `knack:definitions` re-sent to everyone; the tooltip follows | Knack's reload listener (K7); Heddle's `OnDatapackSyncEvent` handling (H2); `SyncChannel` (H5) |
| **A script reload** (`/kubejs reload server-scripts`) | Unchanged | Unchanged | Unchanged | Unchanged | Nothing: Knack's events are re-bound by KubeJS; script rule types inside a knack's cost follow at once (Heddle's late binding) |
| **The tool leaves the hand** | Unchanged | Keeps running (the author's call); a burst's time keeps counting down | Unchanged | Knack's piece hides that knack (it draws only the held stack's) | Nothing: Knack never watches the hand for runs; `breakSpeed` is asked only for knacks the held stack carries |
| **The tool comes back** | | Still running, with what time is left | | The piece shows it again | |
| **Moved to a chest** | Stays on the stack | Keeps running until it ends | Unchanged | | |
| **The stack breaks, burns or is destroyed** | Gone with the stack | A burst keeps running until it ends, acting through no tool. A mode is left on (orphaned): nothing is suppressed while no carried stack is held, but the beat keeps sounding (R3, the author's call); it ends at the player's next mode (R1), death, a reload, leaving survival or `/knack stop` | Unchanged | Shows nothing (no held stack carries it) | Nothing (no player act to hook) |
| **The stack is given to another player** | Travels with the stack | The giver keeps the run (it is the giver's), orphaned as above if a mode; the receiver's right-click toggles the receiver's own mode | Each player's own | The receiver's HUD shows the receiver's state | Nothing |
| **The knack is swapped or removed off the tool** (an outcome) | The whole new component (K1) | A burst keeps running. A mode of the knack taken off is ended for the outcome's actor (R2, `STOPPED`) | Unchanged | The piece shows the tool's new knack | `knack:swap`, `knack:remove`, `knack:grant` with `replace` |
| **A second tool with the same knack** | Its own component | Shares the run (keyed by knack ID): activating it during a burst does nothing, during a strike mode switches it off | Shares the cooldown | Shows the same timer | `Activities.begin` answering `AlreadyRunning`; `KnackRuns.current()` |
| **The server restarts** | Saved with the stack | Saved by Heddle (as logout, at the last save) and restored at login; after a crash, from the last autosave (G11) | Saved at every save; after a crash, the last autosave | Sent at login | Heddle's clock and arbiter; `PlayerData` |

## 7. What other mods and scripts ask

### Through Heddle's rules (registered in `RegisterHeddleEvent`)

| Type | Kind | Settings | Answers | On a client |
|---|---|---|---|---|
| `knack:has` | condition | `knack` (an ID, required), `slot` (optional), `source` (optional: `"innate"`, `"conferred"`, `"derived"`) | Whether the context's item (or its `subject`) carries that knack **in effect**; with no item but an actor, the actor's main hand. A stored, inactive knack answers no. No: `knack.rule.lacks` ("Needs the knack %s") | Yes: it reads only the stack and the synced definitions |
| `knack:running` | condition | `knack` (optional) | Whether the actor has an unpaused run of that knack. Left out: inside a knack file, that file's knack (filled at read time, section 4.1); elsewhere, the knack in the active slot of the context's item | No (server-only, the default): a client holds only its own player's runs |
| `knack:charge` | quantity | `knack` (optional, as above) | The behaviour's `charge` for the actor; 0 with no actor, no such knack, or a knack whose behaviour reports none | No |
| `knack:grant` | outcome | `knack` (required), `slot` (optional: the first conferred slot that allows it), `fixed` (default false), `replace` (default false) | On every item output (or the outputs named, as Heddle's `subject` and Qualia's `outputs` positions), a copy with the knack conferred in that slot. Left as it was when: the stack has no tool type, the slot is not conferred, the knack is not allowed there, the slot holds one and `replace` is false, or it holds a fixed one. With `replace`, R2 applies to the knack replaced | No (outcomes are server-only) |
| `knack:remove` | outcome | `slot` or `knack`, `force` (default false) | A copy without that conferred knack; a fixed one only with `force`. R2: the actor's mode of the knack removed ends | No |
| `knack:swap` | outcome | `slot` (required), `to`: `"next"` (default), `"previous"` or a knack ID | A copy with the slot's knack moved along the slot's `knacks` list, cycling (an empty slot takes the first); a fixed one is left. R2: the actor's mode of the knack swapped off ends | No |

- **"The carrier has this knack"** is `knack:has`, so a stint's step can need a knack (example 6). Carriers other than a stack answer no in 0.1.0.
- **"A running knack's charge"** is `knack:charge`, the gameplan's own example; `knack:running` is added because a cost written in data needs it ("per block, while the burst runs"), and it lets the per-block cost need no behaviour hook (section 3.5).
- The outcomes change only `Outputs` (H6): the caller (a script, a stint, a loot table through `heddle:outcome`) writes the stack back. A write on a held stack resets the block being mined (K1).

### Knack's KubeJS plugin (inside the mod, under `dev/acemagex/knack/compat/kubejs/`, found only through `kubejs.plugins.txt`)

Server scripts only. Read-only, besides what the outcomes do through Heddle's own binding (`Heddle.outcome`, `Heddle.apply`):

| Name | What |
|---|---|
| `KnackEvents.activated(e => ...)` | An activation acted (with or without a run): `e.player`, `e.knack` (ID), `e.stack`, `e.slot`. A notice: no `cancel` |
| `KnackEvents.ended(e => ...)` | A run ended: `e.player`, `e.knack`, `e.reason` (`'ACTIVATED_AGAIN'`, `'RAN_OUT'`, `'DEATH'`, `'RELOAD'`, `'GAME_MODE'`, `'OUTRANKED'`, `'STOPPED'`, `'GONE'`) |
| `Knack.knacks()` | The loaded knack IDs, as text |
| `Knack.name(id)` | The knack's name, a text component |
| `Knack.toolType(stack)` | The stack's tool type ID as text, or `null` |
| `Knack.slots(stack)` | One plain object per slot of its tool type: `{ slot, kind, source, knack, active, fixed }` (`knack` `null` for an empty slot; `active` false for a stored, inactive one), and stored knacks whose slot is gone, with `slot` and `active: false` |
| `Knack.allowed(stack, slot)` | The knack IDs a conferred slot may hold, in cycling order |
| `Knack.carries(stack, id)` | `true` or `false` |
| `Knack.running(player)` | `[{ knack, paused, ticksLeft }]` (`ticksLeft` `-1` for a run with no end) |
| `Knack.cooldown(player, id)` | Ticks left, 0 when none |
| `Knack.charge(player, id)` | The behaviour's charge |

**Why no script hooks into a behaviour:** the contract's "A behaviour is never a script" (scripts are "never drawing or timing").

### What the player sees from the core alone

**The tooltip line naming a stack's knack** (K3), drawn on the client from the stack's component and the synced definitions, after the item's own lines: one line per slot with a knack, in slot order. Proposal (wording is the author's, choice A3):

- the active knack: `Knack: Surge` (`knack.tooltip.active`, the name in gold);
- a passive one: `Surge` in grey (`knack.tooltip.passive`);
- a stored, inactive one: `Surge (inactive)` in dark grey (`knack.tooltip.inactive`), so a pack maker who removed a slot sees what a stack still holds.

The HUD element and the cues are the behaviours' (segments 3 and 4).

## 8. Sync, and how the client reads what the server accepted

- **Files:** the server loads both folders (K7), checks them, and keeps the accepted JSON. `knack:definitions` (section 4.3) carries it, without each cost's `amount` and without `on_activate`, to clients on join and after `/reload` (H5). The client re-reads it with the same readers in client mode: `settings` through the behaviour's `settings(SettingsRead)` with `side` `CLIENT`; a cost with an amount of 0; conditions read (they answer on a client, by the load rule). A file the client refuses (a client-only mod set that lacks a behaviour's mod) is logged once and left out on that client.
- **Order on the client:** tool types after knacks, as on the server; `SyncChannel.onClientUpdate` rebuilds both; `onClientCleared` empties them on logout.
- **The component** travels with the stack (K6). **`knack:state`** reaches its player only (H3). **Runs** reach their player through Heddle's `heddle:activities` (H2), read with `Activities.list`.
- **Break speed: the client is never the faster side** (K2; the fit check's finding 3, as the plan's session restated it). A speed rises on the server first and falls on the client first. The player gets the stated duration. Where each case lives:

| Moment | What the client reads | What the server reads | So |
|---|---|---|---|
| A run begins | the run, once `heddle:activities` arrives (a window late) | the run at once | the client starts slower: harmless |
| A run ends by time (the test behaviour; the burst only if B-125 takes way (a) of example 3's note) | `KnackView.speeding()` is false from the **stated end** (`KnackRun.endsAt()`, which is Heddle's end minus `KnackRuns.MARGIN_TICKS`) by the client's own clock | the run until **its own end**, Heddle's `Activity.endsAt()` (`KnackRun.holdsUntil()`): the stated end plus the margin | the client stops first; the player has exactly the stated duration; the run, its `RAN_OUT`, `ended` and `KnackEndedEvent` come a margin later. The cooldown and the HUD count from the stated end |
| A run ends or pauses otherwise (toggled off, `STOPPED`, `RELOAD`, a stint pausing a mode) | the run gone or paused, a window late | `speeding()` stays true for `MARGIN_TICKS` after the end or pause: Knack's activity listener notes the moment (unsaved) and fills the server's `KnackView.speedsUntil` from it | the client stops first; death and leaving survival skip the margin (no mining follows) |
| A level of speed rises (the ramp's step up) | the new data, a window late (`updateData`) | the new data at once | the client is slower: harmless |
| A level of speed falls, decided by the server (a refused cost, the ramp lapsing, a reload clearing data), for a behaviour whose `breakSpeed` reads `data` (the ramp only if B-125 takes way (a) of example 3's note) | the new data at once (`fallData` sends it) | the old data for `MARGIN_TICKS` (`held`, section 3.4) | the client falls first |
| A level falls with no mining to follow (death, leaving survival) | cleared | cleared at once (`updateData`) | no block is mined in between |
| The client's own clock | may stop a speed (the stated end); never starts or raises one | not used for break speed | the client's clock lags the server's by the time packet's trip, which the margin covers |

**The margin lives in one place,** `KnackRuns.MARGIN_TICKS` (10 ticks), a constant of Knack's and not a setting of Knack's or of a knack: both sides must know it without a message, it is not a design number a pack maker tunes, and a server setting would have to be sent (choice P15). The knack's own numbers (a burst's `duration_ticks`) stay the stated duration.

## 9. Worked examples, written as the real code

Names such as `KnackIds`, `cyclingNext` and `showSeconds` are Knack's internal helpers; everything else is the api above and Heddle's. Built-in behaviours name only `dev.acemagex.knack.api` and `dev.acemagex.heddle.api`, so each proves the interface a third mod would use.

### Example 1: registering a behaviour (any mod, and Knack's own built-ins)

```java
@EventBusSubscriber(modid = "mymod", bus = EventBusSubscriber.Bus.MOD)
final class MyKnacks {
    @SubscribeEvent
    static void register(RegisterKnackEvent e) {
        e.behaviour(ResourceLocation.fromNamespaceAndPath("mymod", "pulse"), new PulseBehaviour());
    }
}

@EventBusSubscriber(modid = "mymod", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)   // a class under .client
final class MyKnacksClient {
    @SubscribeEvent
    static void register(RegisterKnackClientEvent e) {
        e.behaviour(ResourceLocation.fromNamespaceAndPath("mymod", "pulse"), new PulseClient());
    }
}
```

### Example 2: the test behaviour, `knack:test_flat` (registered only under `-Dknack.test=true`)

A flat multiplier for a duration, then a cooldown: the smallest behaviour that exercises activation, a run, a cooldown, both costs it takes (on activation and per block, in two test knack files below, and in a third holding both as a list), the break-speed hook with its margin, the charge and every end. Its sibling `knack:test_mode` is the same as a `TOGGLE` in `RunningKind.MODE`, for the mode's claims and a stint's pause.

```java
final class TestFlat implements KnackBehaviour<TestFlat.Settings> {
    record Settings(float multiplier, int durationTicks, int cooldownTicks) { }

    @Override public BehaviourSpec spec() {
        return BehaviourSpec.builder(ActivationKind.START).running(RunningKind.PLAIN)
                .costs(Set.of(CostWhen.ACTIVATION, CostWhen.BLOCK)).sounds(Set.of("start", "end")).cues(Set.of("timer")).build();
    }
    @Override public DataResult<Settings> settings(SettingsRead r) {
        JsonObject s = r.settings();
        float m = GsonHelper.getAsFloat(s, "multiplier", 2f);
        int d = GsonHelper.getAsInt(s, "duration_ticks", 100), c = GsonHelper.getAsInt(s, "cooldown_ticks", 200);
        if (m < 1 || m > 64) return DataResult.error(() -> "multiplier: 1 to 64, not " + m);
        if (d < 1 || c < 0) return DataResult.error(() -> "duration_ticks at least 1, cooldown_ticks at least 0");
        return DataResult.success(new Settings(m, d, c));
    }
    @Override public ActivationResult activated(ActivationRequest<Settings> a) {
        Settings s = a.knack().settings();
        return switch (a.runs().start(OptionalLong.of(s.durationTicks()))) {   // stated duration; Knack adds the margin
            case RunStart.Started st -> {
                // cooldown from now, over the stated duration: survives death; the client counts from the stated end
                KnackApi.running().startCooldown(a.player(), a.knack().id(), s.durationTicks() + s.cooldownTicks());
                KnackApi.knacks().playSound(a.player(), a.knack().knack(), "start");
                yield new ActivationResult.Started(Optional.of(st.run()));
            }
            case RunStart.AlreadyRunning ar -> new ActivationResult.Ignored();
            case RunStart.Refused r -> new ActivationResult.Refused(r.reason());   // Heddle's reason, naming the holder
        };
    }
    // Both sides. speeding() is Knack's asymmetric answer (section 8): on the server until the run's own end (stated
    // end + margin), on a client until the stated end by its clock. So the client stops first and the player gets the
    // stated 40 ticks.
    @Override public float breakSpeed(BreakSpeedQuery<Settings> q) {
        return q.view().speeding() ? q.speed() * q.knack().settings().multiplier() : q.speed();
    }
    @Override public double charge(ChargeQuery<Settings> c) {
        KnackView v = KnackApi.running().view(c.player(), c.knack().id());
        return v.timeLeft().isPresent() ? Math.max(0, (double) v.timeLeft().getAsLong() / c.knack().settings().durationTicks()) : 0;
    }
    // RAN_OUT arrives a margin after the stated end; the end sound for the player is played by the client half at the
    // stated end (as the burst's does), so the server plays it only for the other reasons
    @Override public void ended(KnackEnd<Settings> e) {
        if (e.reason() != KnackEndReason.RAN_OUT) KnackApi.knacks().playSound(e.player(), e.knack(), "end");
    }
}
```

**Built differently (B-124 step 10, the plan's ruling):** the test knacks and tool types are the pack's data under `faetouched:` (`faetouched:k_flat`, `k_flat_block`, `k_flat_both`, `k_mode`, `k_mode_b`, the tool type `k_shovel` and the refused `k_broken`), generated by module K's K1 script through `ServerEvents.generateData` only under `-Dknack.test=true`, so the author's ordinary game holds none; the jar keeps only the test behaviours. The files below are the plan as first sketched. Knack's test pack (K5: a folder `data/knack_test/...` with its `pack.mcmeta`, added only under the test switch) holds five knack files, one tool type, and one tool type that must be refused. `data/knack_test/knack/knack/test_flat.json` (costed on activation):

```json
{ "format": 1, "behaviour": "knack:test_flat", "settings": { "multiplier": 4, "duration_ticks": 40, "cooldown_ticks": 100 },
  "cost": { "when": "activation", "amount": 3 }, "sounds": { "start": "minecraft:block.note_block.bell" } }
```

`data/knack_test/knack/knack/test_flat_block.json` (the same behaviour, costed per block while it runs):

```json
{ "format": 1, "behaviour": "knack:test_flat", "settings": { "multiplier": 4, "duration_ticks": 40, "cooldown_ticks": 0 },
  "cost": { "when": "block", "amount": { "type": "if", "condition": { "type": "knack:running" }, "then": 2 } } }
```

(`knack:running` names no knack: inside a knack file it means this one, filled at read time, section 4.1.) `data/knack_test/knack/knack/test_flat_both.json` (a list of costs):

```json
{ "format": 1, "behaviour": "knack:test_flat", "settings": { "multiplier": 2, "duration_ticks": 40, "cooldown_ticks": 0 },
  "cost": [ { "when": "activation", "amount": 1 },
            { "when": "block", "amount": { "type": "if", "condition": { "type": "knack:running" }, "then": 1 } } ] }
```

`data/knack_test/knack/knack/test_mode.json` and `test_mode_b.json` (both of the behaviour `knack:test_mode`, no cost: two mode knacks, for R1); `data/knack_test/knack/tool_type/test_broken.json` (two active slots, refused: K1); and `data/knack_test/knack/tool_type/test_shovel.json`:

```json
{ "format": 1, "stacks": { "type": "heddle:tool_can", "ability": "shovel_dig" }, "order": -1000,
  "slots": [ { "id": "active", "kind": "active", "source": "conferred",
               "knacks": ["knack_test:test_flat", "knack_test:test_flat_block", "knack_test:test_flat_both", "knack_test:test_mode", "knack_test:test_mode_b"] } ] }
```

### Example 3 (segment 3, a sketch): the ramp, `knack:ramp`, both ways the spike's A1 could fall

**The spike's A1 passed (2026-12-09):** the game follows a break-speed attribute set on the server, so segment 3 builds the second way below (an attribute modifier), and the first (the step copied to the client for `breakSpeed`) is kept only as a record. The same holds for the burst (example 4): an attribute modifier while its run goes **and a stack carrying the knack is in the main hand** (the author's "a knack only affects the tool that carries it": taken off on `LivingEquipmentChangeEvent` when the main hand changes, as the ramp's is), and `breakSpeed` left at its default.

**Open for the plan's session (B-125's brief), found in review:** a plain attribute modifier is set by the server and synced, so every fall in speed (a burst's end, a ramp's step down, a refused cost) reaches the client one window after the server: for that window the client is the faster side, which section 8 and P9 forbid (K2: at 8 times on stone every block the client breaks while it alone is fast flickers back). The spike's A1 measured a steady value with no network delay, so it does not settle this. Two ways out: (a) keep P9: the client's `breakSpeed` divides the modifier out once the fall applies on the client (`speeding()` false, or the step in `data` lowered by `fallData`), and the server removes the modifier a margin later (Heddle's end, or `held.until`): the core already provides both, but it is a client mirror again; (b) accept one window of a faster client at each fall, for the play stop to judge, and restate P9 and section 8. Not this page's to choose.

```java
final class Ramp implements KnackBehaviour<Ramp.Settings> {
    record Settings(double max, int rampTicks, int graceTicks, double step) { }
    public BehaviourSpec spec() {
        return BehaviourSpec.builder(ActivationKind.NONE).costs(Set.of(CostWhen.BLOCK))
                .sounds(Set.of("full")).cues(Set.of("meter", "meter_full")).build();   // passive() true: may sit in a passive slot
    }
    public DataResult<Settings> settings(SettingsRead r) { /* max_multiplier, ramp_ticks, grace_ticks (> 6, the game's own pause), step */ }

    // A1 falls to "the break-speed event with a copy on the client": the server writes the step into the knack's data
    // (sent to the player, H3); both sides read the stored step through the query's view. A step up goes through
    // updateData (the server first); a step down through fallData (the client first, the server a margin later),
    // so the client is never the faster side (section 8)
    public float breakSpeed(BreakSpeedQuery<Settings> q) {
        double step = q.view().data().getDouble("step");
        return step > 1 ? (float) (q.speed() * step) : q.speed();
    }
    public double charge(ChargeQuery<Settings> c) {                                 // knack:charge: Momentum's cost reads it
        return Math.max(1, KnackApi.running().data(c.player(), c.knack().id()).getDouble("step"));
    }
    public void costRefused(KnackCostRefused<Settings> r) {
        // the tool is nearly gone: hold the step at 2 or below while the cost would break it (the plan's ruling on note
        // 16), so Momentum gives no fast unpaid block per ramp cycle; a fall, so the client falls first
        KnackApi.running().fallData(r.player(), r.knack().id(), t -> withStepCap(t, 2.0));
    }
}

// segment 3's own listeners, in its own file. Mining as the server sees it comes from NeoForge alone:
// PlayerInteractEvent.LeftClickBlock on the server for START, STOP and ABORT (ServerPlayerGameMode.handleBlockBreakAction
// posts it first), skipping cancelled events (a strike mode's suppression cancels START), and BlockEvent.BreakEvent for
// an instant break (Heddle's sketch, example 1). The bookkeeping is server-only and cannot be an attachment (segment 3
// may not edit Knack.java, and RegisterKnackEvent comes after registries freeze): a map keyed by the player's UUID,
// cleared on logout and server stop.
NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
    if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
    for (KnackContext<Settings> k : KnackApi.knacks().held(p, RAMP_BEHAVIOUR)) rampTick(p, k);   // typed: no cast
    // a ramp not held lapses by its grace window, read from the clock on the server only
});
static void rampTick(ServerPlayer p, KnackContext<Settings> k) {
    double now = KnackApi.running().data(p, k.id()).getDouble("step");
    double step = MINING.get(p.getUUID()).stepAt(k, HeddleApi.activities().clock(p));  // server-only bookkeeping (not sent)
    if (step > now) KnackApi.running().updateData(p, k.id(), t -> withStep(t, step));  // a rise: server first
    else if (step < now) KnackApi.running().fallData(p, k.id(), t -> withStep(t, step)); // a fall: client first
}

// A1 falls to "a vanilla attribute modifier the client follows": breakSpeed returns q.speed() unchanged, and the server
// sets an AttributeModifier on Attributes.BLOCK_BREAK_SPEED (syncable, K2) to the step while a carried ramp is held,
// removing it on LivingEquipmentChangeEvent when the main hand changes, on death and on leaving survival. A rise is the
// server's first anyway. A fall: OPEN (the note under this example's heading). With breakSpeed left unchanged the
// client follows only the synced attribute: during the margin both sides keep the old modifier (the held value drives
// the server's), so they agree; once the server lowers it, the client is the faster side for one window, until the
// change arrives. On this road the margin adds no safety; way (a) has the client's breakSpeed divide the
// modifier out once the lowered step reaches it (fallData sends it at once) while the server lowers the modifier a
// margin later; way (b) accepts the window. The plan's session to choose in B-125's brief.
```

The meter: a `KnackClientBehaviour<Settings>` whose `hudVisible` is `view.data().getDouble("step") > 1`, drawing a bar in `cues.meter` (`knack.cues().get("meter")`), gold at full. The ramp is not an activity (Heddle's table "Where it lands": "Knack's: the ramp is not an activity"), so its state is the knack's `data` alone and death and a reload clear it with everyone's (section 6).

### Example 4 (segment 3, a sketch): the burst, `knack:burst`

Example 2 with the contract's numbers and its own sounds: `ActivationKind.START`, `RunningKind.PLAIN`, `CostWhen.ACTIVATION`, cooldown set at activation to the stated duration plus the cooldown (so a death mid-burst keeps it, the author's "cooldowns kept"); **since the spike's A1 passed, an attribute modifier on `Attributes.BLOCK_BREAK_SPEED` (8 times) set on the server while its run goes and a stack carrying the knack is in the main hand (taken off on `LivingEquipmentChangeEvent` when the main hand changes, put back when it returns, and removed when the run ends), with `breakSpeed` left at its default; how its end keeps the client from being the faster side is open (example 3's note: the plan's session to choose)** (the first version's road, kept as a record: `breakSpeed` multiplying by 8 while `q.view().speeding()`, the server holding it the margin past the stated end, section 8); `charge` the share of stated time left. Its HUD element counts down from `view.timeLeft()` (to the stated end) and then shows `view.cooldownLeft()` (H2's clock is for display on a client, which is exactly this use). **Its client-side sounds** (`end` at the stated end, `ready` when the cooldown runs out) have no Knack hook, since the HUD methods are asked only while the held stack carries the knack: segment 3 adds its own `ClientTickEvent.Post` listener in its client package, which watches `KnackApi.running().view(localPlayer, id)` for each knack with a burst behaviour that the player has a run or cooldown of, and plays them locally (`Knacks.playSound` on a client, K4); the server's `ended` plays `end` only for other reasons, as example 2. A press during the cooldown: Knack's step 5 shows `knack.cooldown`; the burst never sees it.

### Example 5 (segment 4, a sketch): the timed strike, `knack:timed_strike`

```java
final class TimedStrike implements KnackBehaviour<TimedStrike.Settings> {
    record Settings(double period, double window, float maxHardness, double missTicks) { }
    public BehaviourSpec spec() {
        return BehaviourSpec.builder(ActivationKind.TOGGLE).running(RunningKind.MODE).costs(Set.of(CostWhen.STRIKE))
                .sounds(Set.of("beat", "on", "off")).cues(Set.of("fade_to", "window", "miss")).build();
    }
    public ActivationResult activated(ActivationRequest<Settings> a) {
        ServerPlayer p = a.player();
        if (a.runs().current().isPresent()) {
            a.runs().stop(); KnackApi.knacks().playSound(p, a.knack().knack(), "off"); return new ActivationResult.Stopped();
        }
        // R1: Knack ends the player's other unpaused mode first; a paused one (a stint's session) stands
        return switch (a.runs().start(OptionalLong.empty())) {
            case RunStart.Started st -> {
                Settings s = a.knack().settings();
                HeddleApi.timedInputs().start(p, STRIKE_INPUT, st.run().activity(),
                        TimedInputSpec.of(new Beat(s.period(), s.window())).suppressMining().data(clientData(a.knack().knack())));
                KnackApi.knacks().playSound(p, a.knack().knack(), "on");
                yield new ActivationResult.Started(Optional.of(st.run()));
            }
            case RunStart.AlreadyRunning ar -> new ActivationResult.Ignored();
            case RunStart.Refused r -> new ActivationResult.Refused(r.reason());   // Heddle's reason names what holds the beat
        };
    }
    // At login Heddle restarts a restored mode's beat itself, from the spec saved with the activity, before this hook
    // runs: restored() starts no timed input (it would get Optional.empty()), and the beat keeps the cue colours saved
    // when it began, not the current file's.
}

// registered by segment 4 in RegisterHeddleEvent: the server half of the beat (Heddle's TimedInputHandler)
final class StrikeHandler implements TimedInputHandler {
    public boolean engaged(TimedState s) {                                     // only while a stack that carries it is held
        return KnackApi.knacks().held(s.player(), id(s.input().owner().key())).isPresent();
    }
    public boolean applies(TimedTarget t) {                                    // the right tool, under the hardness limit
        return KnackApi.knacks().held(t.player(), id(t.input().owner().key())).map(k -> {
            Settings s = (Settings) k.settings();                              // or held(player, STRIKE_BEHAVIOUR), typed
            return HeddleApi.tools().correctFor(t.player().getMainHandItem(), t.state())
                    && t.state().getDestroySpeed(t.player().level(), t.pos()) <= s.maxHardness();
        }).orElse(false);
    }
    public void hit(TimedHit hit) {
        KnackApi.knacks().held(hit.player(), id(hit.input().owner().key())).ifPresent(k ->
                // one call: checks the strike's cost, the tool's per-block costs for that break and the game's wear;
                // breaks only if all can be paid; takes the strike's cost after; tells the player if not (P8, changed)
                KnackApi.costs().strike(k, hit.pos(), BreakRequest.of(STRIKE_CAUSE).maxHardness(((Settings) k.settings()).maxHardness())));
    }
}
// client half (Heddle's TimedInputClientHandler, registered by segment 4 in RegisterHeddleClientEvent): the BeatCue in
// cues.fade_to / window / miss on the looked-at block while engaged and applies (Heddle's sketch, example 3); judged(MISTIMED)
// flashes it red and nothing else. R3 (segment 4's duty, changed by the author 2026-12-09): beat() plays sounds.beat
// locally on EVERY beat while the mode runs unpaused, whatever is held, which Heddle 0.7.1 allows as built (its client
// calls beat() for every beat whether engaged or not, TimedClient.onTick); the cue shows only while engaged (the plan's
// reading: the author changed the sound alone). A miss costs nothing.
```

The mode's run is a `knack:mode` activity, so a stint's session pauses it and its beat (H8) and the strike's `paused`/`resumed` hooks hear of it; death and `/reload` end it (`DEATH`, `RELOAD`); a portal keeps it, and Heddle restarts the beat (`timed-input.md`). A switched-on strike while another item is held: `engaged` says no, so the beat keeps sounding (R3, the author's call), no cue shows, and its beats count as not played. A swap that takes Tempo striking off the tool ends its mode (R2); switching on another strike knack on another tool ends this one (R1). The strike sets no break speed, as a `MODE` behaviour must not in 0.1.0 (section 3.1). The two `(Settings)` casts above go away with the typed lookup `held(player, STRIKE_BEHAVIOUR)` filtered by the owner key.

### Example 6 (phase 2b): a stint's step that requires a knack

In a stint file (Stint's format, phase 2b), the step's need is a plain Heddle condition:

```json
{ "id": "tap_the_seam",
  "needs": { "type": "knack:has", "knack": "faetouched:tempo_striking", "reason": "stint.needs.tempo_striking" } }
```

Stint evaluates it with `RuleContext.of(level).actor(player).item(player.getMainHandItem()).build()`; Stint never names Knack ("the tool and knacks that count in a step are those of the player playing it", the Stint contract). And a running strike mode pauses for the session, by priority alone:

```java
// Stint's session kind (Heddle's sketch, example 6): priority 20, claims heddle:attack and heddle:beat
Begun b = HeddleApi.activities().begin(p, BeginRequest.of(SESSION, target.identity()));
// b is Started, and b.paused() holds the knack:mode run: Heddle paused it (WhenOutranked.PAUSE) and its timed input;
// Knack's listener called TimedStrike.paused. When the session ends, Heddle resumes the mode and its beat.
```

### Example 7 (segment 5): the swap item, as the pack's KubeJS scripts

The contract's proposal: held in the offhand and used, it moves the main-hand tool's conferred knack to the next one its tool type allows, and names it on the action bar. **The item must use the click up on the client too** (the suite's first rule in play, `suite/README.md`): an item whose use only a server script cancels would leave the client's click unused, so Heddle would report it and the knack would fire as well. So the item answers its own use on both sides (a startup script runs on both), and a server script does the swap:

```js
// kubejs/startup_scripts/knack_swap_item.js: the pack's item, no recipe (segment 5 confirms the builder's names on KubeJS 2101.7)
StartupEvents.registry('item', e => {
  e.create('faetouched:knack_charm').maxStackSize(1)
    .use((level, player, hand) => hand == 'OFF_HAND')      // consumed on both sides: the knack never sees this click
})
```

```js
// kubejs/server_scripts/knack_swap.js
var SWAP = Heddle.outcome({ type: 'knack:swap', slot: 'active', to: 'next' })

ItemEvents.rightClicked('faetouched:knack_charm', e => {
  if (e.hand != 'OFF_HAND') return
  var player = e.player
  var tool = player.mainHandItem
  if (Knack.toolType(tool) == null) { player.setStatusMessage(Text.translatable('faetouched.knack_charm.no_tool')); return }
  var out = Heddle.outputs().item(tool).build()
  Heddle.apply(SWAP, Heddle.context(e.level).actor(player).item(tool).build(), out)
  var swapped = out.items().get(0)
  player.setItemInHand('MAIN_HAND', swapped)
  var now = Knack.slots(swapped).find(s => s.slot == 'active')
  player.setStatusMessage(now && now.knack ? Text.translatable('faetouched.knack_charm.now', Knack.name(now.knack))
                                           : Text.translatable('faetouched.knack_charm.none'))
})
```

What it shows: the offhand's use comes first (the contract's activation rule at work); a swap is a whole new component on a copy (K1: it resets the block being mined, which the player is not doing with a charm in use); a running burst is the player's and goes on (a burst started with Surge keeps running after a swap to Momentum, and acts through no tool until a stack carrying Surge is held again); a strike mode is ended by the swap that takes Tempo striking off the tool (R2, choice A10), since the `Heddle.context(...)` names the player as actor, so the player is never left with a mode nothing can switch off.

### Example 8: one call each from Java, as another mod would read Knack

```java
Optional<KnackOnStack> active = KnackApi.knacks().active(stack, level);
boolean coolingDown = KnackApi.running().view(player, id).cooldownLeft() > 0;   // either side; a client's for display only
```

## 10. The files segments 3 and 4 add, and the ones this core lays down for them

So two sessions can build side by side, every file both would otherwise edit is written by the core, and each behaviour is files of its own.

**Laid down by the core (segments 3 and 4 do not edit these, except where the column says):**

| File | What the core puts in it | Segments 3 and 4 |
|---|---|---|
| `suite/settings.gradle`, `suite/knack/build.gradle`, `gradle.properties`, `neoforge.mods.toml` | the subproject, at 0.1.0 | never |
| `dev/acemagex/knack/Knack.java` (the entry) | everything, including the calls to the built-ins below | never |
| `dev/acemagex/knack/behaviour/Builtins.java` | `register(RegisterKnackEvent)` calling `Ramp.register(e)`, `Burst.register(e)`, `TimedStrike.register(e)`; `registerHeddle(RegisterHeddleEvent)` calling `TimedStrike.registerHeddle(e)` (its timed input) | never |
| `dev/acemagex/knack/client/behaviour/ClientBuiltins.java` | `register(RegisterKnackClientEvent)` and `registerHeddle(RegisterHeddleClientEvent)` calling `RampClient`, `BurstClient`, `TimedStrikeClient` | never |
| `behaviour/ramp/Ramp.java`, `behaviour/burst/Burst.java`, `behaviour/strike/TimedStrike.java`, and the three `client/behaviour/.../*Client.java` | **stubs**: each a final class whose `register` methods do nothing (so a knack file naming `knack:ramp` is refused as unregistered until segment 3) | segment 3 fills `ramp/` and `burst/` (and their client stubs); segment 4 fills `strike/` (and its client stub); each adds any further file inside its own packages |
| `assets/knack/lang/en_us.json` | the core's keys, and three marked blocks, `"knack.behaviour.ramp": "Speed that builds"`, `"knack.behaviour.burst": "A burst"`, `"knack.behaviour.timed_strike": "A strike on the beat"`, each followed by an empty line in the file's text and separated from the next by core keys | each adds its keys directly under its own block's line (`knack.ramp.*`, `knack.burst.*`, `knack.timed_strike.*`), so the two merges touch different lines |
| `schemas/knack.schema.json` | the `if`/`then` for each built-in, pointing at `schemas/settings/ramp.schema.json`, `burst.schema.json`, `timed_strike.schema.json` | never; each fills its own settings schema, laid down as a permissive `{ "type": "object" }` |
| `suite/knack/README.md` | the page index with rows for `docs/ramp.md`, `docs/burst.md`, `docs/timed-strike.md` | never; each writes its own page, laid down as a one-line stub ("Built in segment 3") |
| `suite/knack/docs/testing.md` | the core's plain tests and K1 to K3, with headed empty sections "K4: the ramp and the burst (segment 3)" and "K5: the timed strike (segment 4)" | each fills its own section |
| `minecraft/kubejs/server_scripts/test_world/modules.js` | the line for module `K` | never |
| `tools/suite.js`, `suite-schemas.js`, `suite-typings.js`, `suite/README.md` | the third mod, its rules, its mutants, its schemas and typings (section 11) | never (a behaviour adds no rule) |

**Added by segment 3:** `behaviour/ramp/*`, `behaviour/burst/*`, their client packages, `schemas/settings/ramp.schema.json` and `burst.schema.json`, `docs/ramp.md`, `docs/burst.md`, its plain tests under `src/test/java/dev/acemagex/knack/behaviour/{ramp,burst}/`, and `test_world/tests/k4_knack_ramp_burst.js`.

**Added by segment 4:** `behaviour/strike/*`, its client package, `schemas/settings/timed_strike.schema.json`, `docs/timed-strike.md`, its plain tests under `.../behaviour/strike/`, and `test_world/tests/k5_knack_timed_strike.js`.

**Neither touches** `api/` (a change there is a sketch question for the plan's session, not a segment's edit), the version, the change list in the README (choice P10), `Knack.java`, or Heddle. **No `PlayerData` or attachment of their own** (P5): a behaviour's server-only bookkeeping (the ramp's "last mined") is a map in its own package keyed by the player's UUID, cleared on logout and server stop, since an attachment type must be registered before registries freeze and `RegisterKnackEvent` comes after.

**For the segments' briefs** (from the fit check and the plan's rulings): segment 3 holds the ramp's step at 2 or below while its cost would break the tool (note 16), lowers any step through `fallData` (section 8), skips cancelled `LeftClickBlock` events, and plays the burst's client sounds from its own `ClientTickEvent` listener (example 4); segment 4 plays the beat's sound on every beat while the mode runs unpaused, whatever is held, and shows the cue only while engaged (R3 as the author changed it), starts no timed input in `restored` (Heddle restarts it, section 6's Login row), breaks only through `KnackCosts.strike`, and passes Heddle's refusal reason through.

## 11. The suite's build

- **`suite/settings.gradle`:** `include 'heddle', 'qualia', 'knack'`, with a comment line as Qualia's.
- **`suite/knack/`:** laid out as `qualia/` (the README's "Adding a mod"): `gradle.properties` (`mod_id=knack`, `mod_name=Knack`, `mod_version=0.1.0`, a description), `build.gradle` (`implementation project(':heddle')`, KubeJS and Rhino `compileOnly` from the paths `tools/suite.js` passes, JUnit as Qualia's), `neoforge.mods.toml` requiring NeoForge `[21.1.265,)`, Minecraft, and **Heddle `[0.7.1,)`** (ordering `AFTER`; the build is against 0.7.1, the amendment above), KubeJS optional, and no mixin config (Knack has no mixin: the tooltip is an event, K3), `api/package-info.java` and `api/client/package-info.java`; `kubejs.plugins.txt` comes with the plugin in build step 9 (a listed class that does not exist would break KubeJS).
- **`tools/suite.js`:** `SUITE_MODS` gains `{ id: 'knack', name: 'Knack', requires: ['heddle'], optional: { kubejs: [...] }, compileAgainst: ['kubejs', 'rhino'] }` (`SUITE_IDS` already holds `knack`). The rules are written per mod, so a third mod needs no new code for rules 1 to 3, 5 and 6. **Rule 4 is extended** (finding 6; without it the mutant "`api.client` reached from common code" cannot bite, since rule 4 knows only the game's client prefixes, `CLIENT_PREFIXES` in `tools/suite.js`): *common code names no class under the mod's own `client` packages* (`dev/acemagex/<mod>/client/` and `dev/acemagex/<mod>/api/client/`), a real server-safety rule, since such a class drags `GuiGraphics` and `LocalPlayer` in when it is resolved. **Heddle as built breaches it as written:** its entry class `dev.acemagex.heddle.Heddle` names `dev.acemagex.heddle.client.HeddleClient` (an import, called only behind `FMLEnvironment.dist == Dist.CLIENT`); Qualia's sources show no such reference outside its client packages (a source scan; the jar check reads constant pools and will say for certain). So the rule carries one exception, the pattern Heddle uses: **a mod's entry class (the class carrying `@Mod`) may name its own client entry classes**, which it reaches only behind the dist check. Neither Heddle nor Qualia is changed (the plan's ruling); Knack's own client entry is reached the same way. Its case goes into `tools/test-suite.js` (a class made byte by byte naming a mod's `client` class: refused; the same from the `@Mod` class: passed) and its text into the README's rule 4. **Mutants for the third mod** (so the check is shown to bite on it, not only on Qualia): rule 1, a class outside `dev/acemagex/knack/`; rule 1, the `api` package dropped; rule 1, the `api` naming an internal class (`KnackDefinition` handing out `dev.acemagex.knack.data.KnackReader`); rule 2, Knack naming `dev.acemagex.qualia.api` (a feature mod naming another); rule 2, Knack naming Heddle outside its `api` (`dev.acemagex.heddle.Heddle`); rule 2, `neoforge.mods.toml` declaring `qualia`; rule 3, `faetouched:` in a resource; rule 4, a client class (`net.minecraft.client.Minecraft`) in common code, and `api.client` reached from common code (`KnackDefinition` naming `KnackClientBehaviour`); rule 4, a KubeJS class named outside `compat/kubejs/`; rule 6, a translation key missing from the language file. **`server`:** the message "both mods loaded" becomes "every suite mod loaded", and `--bare` loads all the suite's jars, Heddle alone, and **Heddle with each feature mod alone**, so "every suite mod works in any combination" with Heddle is shown for Knack without Qualia; the mod-list check stays `tools/headless-test.js`'s (the extra jars' IDs beside `minecraft` and `neoforge`), which this segment does not touch.
- **`tools/suite-schemas.js`:** the schema map gains `knack`, `toolType`, `knackRules` and `knackState` (`suite/knack/schemas/`); the pack folders `minecraft/kubejs/data/faetouched/knack/{knack,tool_type}/` (empty until segment 5, which the check reports as zero files, not as a failure); `suite/knack/docs` among the documentation folders (marked fenced examples, `api-sketch*` excluded); negative fixtures in `tools/suite-schema-fixtures/knack/`: two active slots, a slot with `knacks` and `pick`, an unknown key, a bad colour, a sound object with a volume of 5.
- **`tools/suite-typings.js`:** `suite/knack/typings/knack.d.ts` mapped to `dev.acemagex.knack.` (`suite/knack/src/main/java`); the bindings `Knack` and `KnackEvents` (server scripts); one script in `tools/suite-typings-tsc/` that type-checks (`Knack.slots`, `KnackEvents.ended` with `e.reason`) and one refused (`KnackEvents.activated(e => e.cancel())`: the event has no `cancel`); fixtures in `tools/suite-typings-fixtures/`.
- **`suite/README.md`:** a row for Knack in the mods table; the paragraph of what each holds; `server --bare`'s loads of Heddle with each feature mod alone; rule 4's extension and its exception; the schema and typings lines naming `suite/{heddle,qualia,knack}`; a line that a stack saved by a newer Knack (or Qualia) with a newer component format is lost when the world is opened with an older one (note 18); and the fourth rule in play below.
- **A rule in play for every suite mod** (proposal, choice P9, restated): *a mod that changes break speed does it through NeoForge's `PlayerEvent.BreakSpeed` on both sides, multiplying the speed it is handed and never setting 0 or cancelling* (K2), so Knack's composition stays deterministic beside another suite mod's; *and the client is never the faster side: a speed rises on the server first and falls on the client first* (a speed that ends by time is held on the server a margin past the end the client plays to; a fall the server decides reaches the client first and the server a margin later). Not checked on the jars.

## 12. What the contract asks that cannot be built exactly as written

1. **"A knack never breaks its own tool: when the cost ... would take the last of the durability, the knack does not act and the player is told."** For a cost **on activation** and **per strike** it holds exactly: the cost is checked before the knack acts. For a cost **per block** it cannot: the block's break speed was applied on both sides tick by tick while it was mined (K2), and the cost is known only when the block breaks (`BlockEvent.BreakEvent`, H4), so the block whose cost would take the last point has already been mined fast. What 0.1.0 does: no cost is taken, the player is told, and the behaviour's `costRefused` stops it acting from the next block (the ramp holds its step at 2 or below, where Momentum's cost is 0, while the cost would break the tool). A check before each block would need the client to know the amount, which may be a server-only quantity (`knack:charge`, P11), so the two sides would disagree and blocks would flicker back (K2). (The check itself is deterministic, `amount + wear` against the points left, and the damage reaches the client with the stack; the server-only amount is the obstacle.) Momentum is the only per-block knack, and its amount is 1.
2. **"The activation message names the slot"** (the contract's "What is fixed now"): there is no Knack message; Heddle's report carries Knack's note, which names the slot and the knack (Heddle's choice 1, agreed in its sketch). The intent holds.
3. **"A knack ends for a stated reason from a fixed list (activated again, ran out, death, reload), which the script event carries."** Heddle's arbiter can also end a knack's run for leaving survival, and (for a kind that ends rather than pauses) for being outranked; the list here is the contract's four plus `GAME_MODE`, `OUTRANKED`, `STOPPED` and `GONE` (choice A5). Heddle's choice 24 left exactly this to Knack.

No two statements of the contract were found to contradict each other. Two readings are this page's and are said so: the ramp's per-block cost uses the quantity's condition ("above 2 times") rather than a hook; "act on anything a pickaxe mines" lets the ramp and the burst speed a pickaxe on dirt too (a pickaxe mines dirt, slowly), while the strike takes over only blocks it can break (the contract's own words for it). The second is put to the author as choice A9.

## 13. Missing or awkward in Heddle 0.7.0

Nothing phase 2a needs is missing. One call is awkward and three things are wanted from a later Heddle (the plan's session has recorded them in Heddle's contract; none blocks phase 2a). Knack works around none of them silently:

1. **`Activity.end()` always reports `EndReason.OWNER`.** Knack needs to tell "activated again" from "stopped by a command or a script" in its ended event. Knack records its own reason in a map keyed by the activity before calling `end()`, and the listener reads it. The call wanted: `Activity.end(String note)`, or a note carried in `ActivityChange`, so an owner's reason travels with Heddle's (additive; `EndReason` stays frozen).
2. **Withdrawn** (finding 5): this point said a rule could not be told which knack it is costing and asked for a named value on `RuleContext`. It was mistaken: Heddle's late binding keeps the settings JSON it was handed and re-parses that JSON (`rule/Bound`, `rule/Reader`), so Knack fills `"knack": "<this file's ID>"` into each `knack:charge` and `knack:running` that lacks one before reading a knack file's rules, and the key survives every re-resolve (section 4.1). Nothing is wanted from Heddle for it.
3. **Missing: a client-safe condition that asks a stack's item ID or tag.** An innate knack is "declared for the item type" (the contract), and a tool type's picks must answer on a client; but Heddle's only item test is `predicate` (vanilla's `minecraft:match_tool`), which is server-only, and `heddle:tool_can` asks an ability, not an item. So 0.1.0 can read an innate slot and cannot be given a condition that picks by item type (section 4.2). Phase 2a needs none (its one slot is conferred). The call wanted: a Heddle condition `heddle:item_is` with `item` (an ID) or `tag`, reading only the context's stack and declaring `answersOnClient` true, as `tool_can` does. Knack does not add one of its own: it would be a general item test in a mod about knacks.
4. **Wanted: a way for a condition type to declare that it reads the stack alone** (finding 13). A tool type's `stacks` and picks must depend on the stack only, or the two sides can disagree and the resolution cannot be cached by the stack (section 4.2); Heddle's only declaration is `answersOnClient`, which a world-reading condition (`time_of_day`, `moon_phase`, `light`) also makes. The call wanted: `ConditionType.readsStackAlone(JsonObject)` (default false, folded across nested rules as `answersOnClient` is), so Knack can refuse at load what it can now only state.
5. **Wanted: a sync channel that splits a value past 64 KiB** (finding 8). Heddle asks a channel's value to stay under 64 KiB and sends it whole or not at all: past `SyncPayload.MAX_VALUE_BYTES` (1,000,000 bytes, checked in `SyncService.payloadOf`) it sends nothing, so a joining player gets no knack and, after a `/reload`, a connected client keeps the old set. Knack warns past 48 KiB (section 4.3). The call wanted: a channel whose value Heddle splits into parts and joins on the client, or a channel of entries sent one payload each.

Noted, not awkward: which mod takes an unused click first when a stint's mark and a knack could both act is Heddle's phase 2b question (H1); Knack listens at normal priority and calls `setHandled()` only once the server agrees the click is a knack's (section 6, step 4).

## 14. Tests

### Plain tests (`suite/knack/src/test/java`, no game; Heddle's `testing.md` lists what they cannot touch: no `ItemStack`, no registry)

- `KnackReaderTest`: every refusal in section 4.1's table, each by its message; a file with every key; `name` defaulting to `knack.<ns>.<path>` with `/` as `.`; a sound as text and as an object, volume and pitch bounds; colours `#RRGGBB` (alpha FF) and `#AARRGGBB`; a cost `when` the behaviour does not take; a cost as an object and as a list, two with the same `when` refused; an omitted `knack` in `knack:charge` and `knack:running` filled with the file's ID at any depth of the amount, a given one left; `on_activate` on a `NONE` behaviour; the client mode reading a file sent without amounts and `on_activate`. **Not tested as a refusal:** a rule of an unregistered type, which Heddle reads as a stand-in (H6); the test asserts it loads and answers 0. Behaviours here are spies with fixed specs.
- `DefinitionsChannelTest`: the value sent holds no `amount` and no `on_activate`, keeps each cost's `when`, and reads back on the client mode; its encoded size measured, with the warning at 48 KiB (a value padded past it); a newer channel format refused whole.
- `MarginTest` (over Knack's internal view, with a fake clock and side): `KnackRun.endsAt()` is Heddle's end minus `MARGIN_TICKS`; `speeding()` on a client false from the stated end, on the server true until Heddle's end; on the server true for `MARGIN_TICKS` after a toggle-off, a `STOPPED`, a `RELOAD` and a pause, and false at once after `DEATH` and `GAME_MODE`; `fallData` giving the client the new value at once and the server the old one until the margin passes, then the new one; a second `fallData` inside the open margin (as example 3's `rampTick` makes every tick) changing the client's value, keeping the server's held value and the margin's end, and sending nothing when the value is the same; an `updateData` inside an open margin ending it, both sides then on the new value; `updateData` alone both at once; `held` saved and read back.
- `RunStartTest`: **moved to module K** (B-124 build): R1 needs a `ServerPlayer` and Heddle's arbiter, which no plain test can make. K3's rows cover it: a mode toggles, a second mode ends the first (`STOPPED`), a mode paused by `heddle:test_high` stays and the new one is refused ("paused"), a `PLAIN` run never ends a mode ("plain beside a mode"), and an outcome ends its actor's mode (R2).
- `ToolTypeReaderTest`: two active slots refused; one source per slot; slot IDs; `stacks` and a pick's `when` refused when not client-safe (a spy condition type declaring `answersOnClient` false), and refused naming the type when it is not registered; order and the tie warning; a passive slot dropping an activated knack; an unknown knack ID kept with one log line.
- `ResolutionTest` (over Knack's internal resolver, with stacks stood in by a key and conditions by spies): the first tool type by order then ID; innate and derived picks, the first that holds; conferred from the component; a stored knack inactive when its slot is gone, when it is no longer allowed, when its file is not loaded, and active again when they return; at most one active knack in every case; the cache answering the same stack again without asking the conditions, and asking again after a change of the component patch, of the definitions' generation and of Heddle's types' generation; each call reading the set its side names (a server set and a client set holding different knacks).
- `KnackSlotsTest`: the component's codec round trip with and without `fixed`; a newer format refused, naming it; `with`/`without` returning new values; the stream codec.
- `StateTest`: `knack:state`'s codec; entries with neither cooldown nor data dropped; death, reload and leaving survival clearing `data` and keeping `cooldown_until`.
- `EndReasonTest`: every Heddle `EndReason` mapped: `OWNER` through the recorded note (`ACTIVATED_AGAIN`, `STOPPED` or `GONE`), and to `STOPPED` with one log line when no note was recorded (another caller of `Activity.end()`); `EXPIRED`, `DEATH`, `RELOAD`, `GAME_MODE`, `OUTRANKED` to their namesakes; `KIND_GONE` to `GONE`; `LOGOUT`, `CHANGE_DIMENSION`, `IDLE` and `TOO_FAR`, which Knack's kinds never meet (they keep runs through logout and travel and have no time-outs), to `STOPPED` with one log line; the list frozen (a pin on its names).
- `CostFilterTest`: the per-block cost's filter over a stand-in view of the breaker: a `FakePlayer` refused (and accepted only with the test switch), a mode other than survival refused, a knack whose cost is not `"block"` skipped.
- `OutcomesTest`: `knack:swap`'s cycling (next and previous, from empty, past the end, a fixed one left, an ID); `knack:grant`'s refusals; `knack:remove` with and without `force` (over the slot logic, without stacks); R2: each of the three, with an actor holding a mode of the knack taken off, ends it, and leaves a `PLAIN` run and another knack's mode alone.
- `StrikeCostTest`: `KnackCosts.strike`'s sum (the strike's cost, the tool's other `"block"` costs for that block and the game's wear) against the points left, at the edge; nothing broken and nothing taken when the sum would break the tool.
- `CompositionTest`: break speed handed through two spy behaviours in slot order; a behaviour returning NaN, infinity or 0 or below leaves the speed it was handed, with one log line (Knack never sets 0, K2).

### The test world: module K (`test_world/tests/`, a headless server)

A new module `K` ("Knack") in `modules.js`, on. Its rows act through a stand-in player, as Heddle's H14 to H17 learned to (`suite/heddle/docs/testing.md`): a `FakePlayer`'s own `tick()` and `die()` do nothing, its full `doTick` reached another mod's network code and threw, and it cannot log out. So: the runs pass `--jvm-prop heddle.test=true --jvm-prop knack.test=true` (Heddle's lets the stand-in begin activities; Knack's adds the test pack, K5, a folder with its `pack.mcmeta`, holding the knacks `knack_test:test_flat`, `knack_test:test_flat_block`, `knack_test:test_flat_both`, `knack_test:test_mode` and `knack_test:test_mode_b`, the tool type `knack_test:test_shovel` at order -1000 over `heddle:tool_can` `shovel_dig` (section 9, example 2), and one refused tool type, `knack_test:test_broken`, with two active slots; and lets the stand-in activate, be measured by the break-speed hook, pay a per-block cost and have its data cleared at death and on leaving survival, all of which Knack otherwise never does for a `FakePlayer`). End times are driven by calling `onTick` directly on the object `HeddleApi.activities()` returns, as H14 and H16 do (no reflection is needed); death by posting a `LivingDeathEvent` for the stand-in; activation through Heddle's own path, `UnusedUseService.instance().receive(stand-in, payload, tick)` as H15 does, with Knack's note in the payload, so the rows prove the note travels and Heddle's checks pass (posting `new UnusedUseEvent(...)` directly would skip both). A stand-in's own tick does nothing, so Knack's `PlayerTickEvent` listeners (the once-a-second data check) are driven by posting `PlayerTickEvent.Post` for the stand-in, as H16's "tick wiring" row does. Without `knack.test`, every row but K1's file rows says skipped.

- **K1, files and sync** (`k1_knack_files.js`): the test pack's five knacks and one tool type load (`/knack list` answers their count); `knack_test:test_broken` (two active slots) is refused with its message in the log; a stack resolves to `knack_test:test_shovel`; the definitions channel holds them (`/heddle sync` names `knack:definitions`).
- **K2, the component, slots and rules** (`k2_knack_slots.js`): `knack:grant` on an iron shovel, then `knack:has` yes; `knack:swap` cycles; `knack:remove`; a fixed knack left by swap and removed with `force`; a stored knack in a slot the tool type lacks (the component written directly by the script, `KnackSlots` with a slot `gone`, since no outcome writes to a slot that does not exist) and one the slot no longer allows (`knack_test:test_unknown`) read inactive (`Knack.slots`), and `knack:has` answers no for them; the component survives a copy through its saved form.
- **K3, activation, runs, cost, ends** (`k3_knack_running.js`; **built as planned**, B-124 step 10, with the test knacks named `faetouched:k_*` in place of `knack_test:test_*`, every check below a row of its own; the paused refusal ends with the mode kept, Heddle's reason not read by the script; the would-break row uses `k_flat_both` (activation cost 1) with one point left, not `test_flat` with 3; "outside survival" is a press that would switch a running mode off, made in creative with no event, so only Knack's own gate stops it): an activation with the note starts `test_flat` (a `knack:run` run, `KnackActivatedEvent` seen by a script listener); a second press is ignored; the cooldown refuses after the run ends; the activation cost wears the shovel by 3; with 3 points left it is refused (`WouldBreak`, nothing taken); break speed with the run going is 4 times what it is without (`player.getDigSpeed` on dirt, before and during); with `test_flat_block` running, `PlayerActions.breakBlock` on dirt wears the shovel by 3 (the game's 1 and the knack's 2), and once it has ended by 1; `test_flat_both` takes 1 on activation and then 1 per block while it runs; (that a stand-in is never charged without the switch is a plain test, `CostFilterTest`, since a run without the switch skips K3); the margin: `test_flat`'s run reads its stated end 40 ticks after activation and its own end (Heddle's `endsAt`) 10 later, and the server's break speed is still 4 times between the two; `test_mode` toggles on and off (`ACTIVATED_AGAIN`); R1: with `test_mode` on, a second shovel carrying `test_mode_b` (granted on its own stack, then put in the stand-in's hand with `setItemInHand`, not by an outcome, so R2 does not end the first) switched on ends `test_mode` (`STOPPED`) and runs; with `test_mode` paused by `heddle:test_high`, switching on `test_mode_b` is refused with Heddle's reason; `knack:swap` run with the stand-in as actor ends its mode (R2); Heddle's `heddle:test_high` (priority 20, claiming `heddle:attack`) pauses the mode and its end resumes it; a death ends both runs with `DEATH`, keeps the cooldown and clears the data; a change to creative clears the data (the posted tick drives the once-a-second check); a note naming another knack is not handled; outside survival nothing is handled.
- **K4 and K5** are segments 3 and 4 (section 10).
- **Scripts** ride in K2 and K3 (`Knack.*` and `KnackEvents.*` used as a pack script would, as H17 does).

### Only the author can see, in the game (testing.md section 4)

1. The tooltip line on a pickaxe after `/knack grant @s faetouched:surge` (segment 5's files, or the test pack in a test world): active in gold, inactive greyed once a reload removes the slot.
2. With `-Dknack.test=true` in single player: a right-click at stone with the test shovel activates `test_flat` (its sound plays to you alone); at a chest it opens the chest; an offhand torch facing a wall is placed and nothing activates; holding the button activates once.
3. A run kept across a logout and a portal (the stand-in cannot log out); `/reload` ending it with the cooldown kept.
4. **In single player** (where the server's and the client's sets share one game, finding 4), an activation cost and a per-block cost wear the tool: proof that the server's calls read the server's set.
5. At the end of a run that speeds (`test_flat` with a 4 times multiplier on dirt, or Surge on stone in segment 5), no block flickers back; and the end sound comes at the stated end.

## 15. The order of building, in commits (stage 2)

Each with its tests and pages, on `task/B-124`, each passing `node tools/suite.js check` and reviewed in the queue:

1. **The empty mod in the build:** `suite/knack/` laid out, `settings.gradle`, `SUITE_MODS`, rule 4's extension with its exception and its case in `tools/test-suite.js`, the third mod's mutants, `server --bare`'s loads of Heddle with each feature mod alone, `README.md` (index with the stubbed rows), the language file's three blocks; `check` (on Heddle and Qualia too, under the extended rule), `mutants`, `server --bare` pass.
2. **Behaviours and the two files:** `RegisterKnackEvent`, `BehaviourSpec`, the enums, the readers and loaders with `DataFormat`, costs as an object or a list, the costed knack's ID filled at read time, the refusals, the test behaviours and the test pack (with its `pack.mcmeta`) under the switch, `schemas/` with the settings stubs, `docs/knack-files.md` (pack IDs written `mypack:`); `suite-schemas.js`; reader tests.
3. **The component, resolution and sync:** `KnackSlots`, `knack:format`, `Knacks` with its sides and typed lookups, the resolver and its cache, the definitions channel without server-only parts and its budget warning, the client's reading, the tooltip; tests.
4. **Running state:** `knack:state` with `held`, the two kinds and their listener, `RunStart`, `KnackRun` with its stated end and its margin, `KnackRunning` with `fallData`, `KnackView.speeding()`, end reasons, the death, reload and game-mode clearing with their orderings, R1, `KnackEndedEvent`; tests; `docs/behaviours.md` (writing a behaviour, the lifecycle table, the rule that the client is never the faster side).
5. **Activation and the cost:** the client note, the `UnusedUseEvent` listener, `KnackRuns`, `KnackCosts` with the per-block listener and `strike`, `on_activate`, the stop when a cost fails after `Started`, `KnackActivatedEvent`, break-speed composition; tests.
6. **Heddle rule types:** `knack:has`, `knack:running`, `knack:charge`, the three outcomes with R2, `schemas/rules.schema.json`, `docs/rules.md`; tests.
7. **The client half and the built-ins' frame:** `RegisterKnackClientEvent`, `KnackClientBehaviour`, the `knack:held` HUD piece, `Builtins`, `ClientBuiltins` and the six stubs; the README's and testing.md's laid-down sections.
8. **Commands:** each returning a number a script can read; `docs/commands.md`. Permission levels: `/knack list` (the loaded knacks and tool types, the definitions' size and its warning, knacks whose rules hold a stand-in) at 0; `held` and `state` at 0 for oneself and 2 with a `<player>` argument; every command that writes at 2 (`grant <player> <knack> [<slot>]`, `remove <player> <slot>`, `stop <player> <knack>`, `cooldown <player> <knack> clear`).
9. **Scripts:** the KubeJS plugin, `typings/knack.d.ts`, `suite-typings.js` and its scripts, `docs/scripts.md`, `docs/typings.md`.
10. **The test world and the version:** module K with K1 to K3, `docs/testing.md`, the README's change list, `suite/README.md`; `tools/suite-typings.js` step 4 gains Knack's globals (`Knack` and `KnackEvents` in `serverTargets`, `trackedObjects` and the call counts, and a Knack call in a startup or client script refused), held back in step 9 because the zero-call rule fails a global no script calls yet; `check`, `mutants`, both headless servers (bare: all the jars, Heddle alone, Heddle with each feature mod alone; beside the pack with both test switches for K1 to K3). Installing is the plan's session's call.

About 10 commits (the second version adds work inside them, not new commits: rule 4's extension in commit 1, the margin and R1 in commit 4, `strike` in commit 5), and from Heddle's history two or three bundled rounds of review fixes: 12 to 14 in all, the larger end now more likely.

## 16. Choices

### The author's to make (what a player or a pack maker would notice)

**Answered by the author on 2026-12-09:** A1 to A7 and A9 as proposed (A9: every block, dirt included); A8 the alternative; A10 with R3 changed (each marked below).

- **A1. Field names in the knack file:** `behaviour`, `settings`, `cost` with `when` (`activation`, `block`, `strike`) and `amount`, `sounds`, `cues`, `on_activate`, `name`. Alternatives: `type` for `behaviour` (shorter, but every Heddle rule already says `type`, and a knack is not a rule); `per` for `when`.
- **A2. Field names in the tool type file:** `stacks`, `order` (lowest first, default 0), `slots` with `id`, `kind` (`active`, `passive`), `source` (`innate`, `conferred`, `derived`), `knacks` (conferred) and `pick` (innate and derived). Alternative: `priority`, highest first; `order` reads as "goes first" without a sign to remember.
- **A3. The tooltip's wording:** `Knack: Surge` for the active knack, the name in gold; a passive knack's name alone in grey; `Surge (inactive)` in dark grey for one stored but not in effect. Alternative: no line for an inactive knack (tidier, but a pack maker who removes a slot cannot see what stacks still hold).
- **A4. Messages on the action bar:** `knack.cost.would_break` "This would break your tool" (at most once a second); `knack.cooldown` "%s is ready in %s s". Alternative: the cooldown shown only by the HUD (segment 3), with no message.
- **A5. The end reasons a script sees:** `ACTIVATED_AGAIN`, `RAN_OUT`, `DEATH`, `RELOAD` (the contract's four), plus `GAME_MODE`, `OUTRANKED`, `STOPPED`, `GONE`. Fixed now because the script event carries them. Alternative: only the contract's four, with the others reported as `STOPPED` (simpler, but a script cannot tell leaving survival from a command).
- **A6. The swap item cycles without an empty step:** from Momentum to Surge to Tempo striking and back to Momentum; a new pickaxe takes the first. Alternative: an empty step in the cycle (a player who wants a plain pick).
- **A7. Folders:** `data/<namespace>/knack/knack/` and `data/<namespace>/knack/tool_type/`, as Qualia's `qualia/quale/`. Alternative: `knack/knacks/` (plural), which reads better and departs from the suite's singular folders.
- **A8. Knack's own namespace in pack files:** refused only for `minecraft:`, so a pack may write `knack:` knacks (Knack's test pack does). Alternative: refuse `knack:` too, as Qualia refuses `qualia:` quales (cleaner ownership; the test pack would then use another namespace). **Answered (2026-12-09): the alternative.** `knack:` is refused in pack files; the test pack writes `knack_test:`.
- **A9. Where the ramp and the burst speed a pickaxe:** on every block it mines, dirt included (the page's reading of "act on anything a pickaxe mines", section 12), or only on blocks a pickaxe is the right tool for (stone, ores: `ToolRules.correctFor`). **Costs in code:** the first is what the sketch shows, nothing to add. The second is one line in each behaviour's `breakSpeed` (`HeddleApi.tools().correctFor(q.carried().stack(), q.state())`, which reads only the stack and the block, so both sides agree, H6), or a `BehaviourSpec` flag Knack applies for every behaviour (one field, decided now, since every speeding behaviour would honour it); and the per-block cost should then skip such blocks too, which data can say (a Heddle condition on the block in the amount) or Knack can do with the same flag. Either way the strike already takes over only blocks it can break.
- **A10. The rules against a mode left on with nothing to switch it off** (section 6, "No mode left on a tool that no longer carries it"): R1, switching on a mode ends the player's other running mode; R2, an outcome that takes a knack off a tool (the swap item) ends its user's mode of that knack; R3, the beat sounds and its cue shows only while a tool carrying the knack is held. A run still never ends because the tool left the hand. Alternative: none of them, so a swapped-off Tempo striking stays on until death, a reload, leaving survival or an operator's `/knack stop`, and blocks the next strike mode on any tool. **Answered (2026-12-09):** R1 and R2 as proposed; R3 changed: "The beat should SOUND, even when another tool is held, so the player still has clear feedback that the state is active." The cue on the block shows only while the tool is held (the plan's reading).

### For the plan's session

- **P1.** The two activity kinds are `knack:run` (no claims) and `knack:mode` (`heddle:attack` and `heddle:beat`, priority 10, paused when outranked), and a behaviour picks one by `RunningKind`; not one kind per behaviour (section 6).
- **P2.** `RunningKind`, `ActivationKind`, `CostWhen`, `CarrierKind`, `SlotKind` and `KnackSource` are not frozen; `ActivationResult` and `KnackEndReason` are.
- **P3.** Behaviours are registered in Knack's own `RegisterKnackEvent`, during common setup, not in a NeoForge registry: Heddle's precedent, and nothing needs a registry's sync (the client re-reads files, never behaviour IDs over the wire).
- **P4.** The client re-reads the JSON the server accepted (`knack:definitions`) rather than a stream codec per behaviour: a behaviour writes one reader, and both sides read the same text.
- **P5.** Cooldowns and each behaviour's small data live in Knack's one `PlayerData` (`knack:state`); runs are Heddle's activities. A behaviour needs no `PlayerData` of its own, so segments 3 and 4 register none.
- **P6.** Innate and derived picks are built now (read and resolved), with a client-safe condition required (the client decides activation and draws). A derived knack from qualia works with `qualia:quale_is` today; an innate knack by item type waits for a client-safe item condition in Heddle (section 13, point 3). Alternative: let a pick's condition be server-only and resolve innate and derived knacks on the server alone, sending them to the client (a new synced form, and a stack's knacks would differ between a client's tooltip and the server until sent).
- **P7.** The per-block cost is Knack's own listener, its "acting" decided by the amount in data (`knack:running`, `knack:charge`), not by a behaviour hook.
- **P8 (changed, the plan's ruling on finding 12).** A strike goes through one call, `KnackCosts.strike(knack, pos, request)`, which checks the strike's cost with the tool's per-block costs for that break and the game's wear, breaks only if all can be paid, and takes the strike's cost after. (The first version had `check`, `breakBlock`, `take`, which let a passive per-block knack's cost, taken inside the break, leave the strike unpaid after the block broke.)
- **P9 (restated, finding 3).** A fourth rule in play for every suite mod: break speed only through `PlayerEvent.BreakSpeed`, multiplying, never 0; and the client is never the faster side: a speed rises on the server first and falls on the client first (section 11).
- **P10 (changed, the plan's point).** The version stays 0.1.0 through segments 3 and 4; once both are merged, a build session the plan's session names raises it (to 0.2.0) and writes the change list's line, since the plan's session writes no mod code; the two segments never edit the same line.
- **P11.** `knack:running` and `knack:charge` are server-only; `knack:has` answers on a client.
- **P12.** The test switch is Knack's own `-Dknack.test=true`, beside Heddle's, and Knack's test data ships in the jar as a built-in pack added only under it (K5).
- **P13.** `server --bare` loads all the jars, Heddle alone, and Heddle with each feature mod alone.
- **P14.** Knack has no config file in 0.1.0.
- **P15 (new).** The margin is one constant, `KnackRuns.MARGIN_TICKS` = 10, in the api: known to both sides without a message, not a setting of Knack's (which would have to be sent) nor of a knack (a pack maker does not tune lag). Alternative: a server setting sent with the definitions, for a server with high pings.
- **P16 (new, finding 6).** Rule 4's extension carries one exception, a mod's `@Mod` entry class naming its own client entry classes, because Heddle's entry class already does (behind its dist check) and the ruling changes neither Heddle nor Qualia. Alternative: no exception, and Heddle's entry reaches its client side another way (by `@EventBusSubscriber(value = Dist.CLIENT)` or a class name loaded by reflection): a change to Heddle, which is not this segment's.

### What this sketch fixes now, and what it leaves loose

**Fixed now, because later is harder** (the gameplan's test): the knack and tool type formats (format 1, a cost an object or a list, an omitted `knack` meaning the file's own, conditions asked of the stack alone); the component's saved and synced form, with `knack:format`; `knack:state`'s saved form (with `held`); the definitions channel's form (without server-only parts); `ActivationResult.Started(Optional<KnackRun>)` and `RunStart`; the margin and the rule that the client is never the faster side; the rule that a tool type has at most one active slot and a slot one source; every hook taking one record; `ActivationResult` and `KnackEndReason`; the two activity kinds' rules (kept through logout and travel, ended by death and reload, survival only); the activation note's form (`slot`, `knack`); break speed composed by Knack alone.

**Left loose, because each is additive:** carriers other than the main hand; a world-cue hook on the client half; a tick hook; more activity kinds; a description line in the tooltip; Jade and EMI; a config file; script access to anything that draws or times.
