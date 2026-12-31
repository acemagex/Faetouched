// TypeScript declarations for Heddle 0.7.0's KubeJS script surface (Minecraft 1.21.1, NeoForge, KubeJS 2101.7).
// Standalone file: no imports from ProbeJS or other generated typings.
// Also inside the Heddle jar, at META-INF/heddle/typings/heddle.d.ts, byte for byte this file (since B-161); reference
// it from your pack's jsconfig.json (see docs/typings.md).

// ---------------------------------------------------------------------------
// Minimal opaque vanilla, NeoForge, Gson and Java shapes.
// A pack using ProbeJS (or another full typings generator) may delete this
// section and rely on those generated declarations instead.
// ---------------------------------------------------------------------------

/** Minimal Java `java.util.Optional<T>`. */
interface JavaOptional<T> {
  isPresent(): boolean;
  isEmpty(): boolean;
  get(): T;
  orElse<U>(other: U): T | U;
  map<U>(fn: (value: T) => U): JavaOptional<U>;
  flatMap<U>(fn: (value: T) => JavaOptional<U>): JavaOptional<U>;
}

/** Minimal Java `java.util.OptionalDouble`. */
interface JavaOptionalDouble {
  isPresent(): boolean;
  isEmpty(): boolean;
  getAsDouble(): number;
  orElse(other: number): number;
}

/** Minimal Java `java.util.OptionalLong`. */
interface JavaOptionalLong {
  isPresent(): boolean;
  isEmpty(): boolean;
  getAsLong(): number;
  orElse(other: number): number;
}

/** Minimal Java `java.util.List<T>`. */
interface JavaList<T> {
  size(): number;
  isEmpty(): boolean;
  get(index: number): T;
  set(index: number, element: T): T;
  /** Java's `Iterable.forEach`: a script function goes where Java takes the `Consumer`. */
  forEach(action: (value: T) => void): void;
}

/** Minimal Java `java.util.Set<T>`. */
interface JavaSet<T> {
  size(): number;
  isEmpty(): boolean;
  contains(value: T): boolean;
}

/** Minimal Minecraft `net.minecraft.world.level.Level`. */
interface Level {
  isClientSide(): boolean;
  canSeeSky(pos: BlockPos): boolean;
}

/** Minimal Minecraft `net.minecraft.server.level.ServerLevel`. */
interface ServerLevel extends Level {
  shouldTickBlocksAt(pos: BlockPos): boolean;
}

/** Minimal Minecraft `net.minecraft.core.BlockPos`. */
interface BlockPos {
  readonly x: number;
  readonly y: number;
  readonly z: number;
  above(): BlockPos;
}

/** Minimal Minecraft `net.minecraft.world.level.block.state.BlockState`. */
interface BlockState {}

/** Minimal Minecraft `net.minecraft.world.entity.Entity`. */
interface Entity {
  getStringUuid(): string;
  isAlive(): boolean;
  isRemoved(): boolean;
}

/** Minimal Minecraft `net.minecraft.world.entity.player.Player`. */
interface Player extends Entity {}

/** Minimal Minecraft `net.minecraft.world.item.ItemStack` (with KubeJS properties). */
interface ItemStack {
  readonly id: string;
  readonly count: number;
  isEmpty(): boolean;
  getCount(): number;
  copy(): ItemStack;
  copyWithCount(count: number): ItemStack;
}

/** Minimal NeoForge `net.neoforged.neoforge.fluids.FluidStack` (with KubeJS properties). */
interface FluidStack {
  readonly amount: number;
  isEmpty(): boolean;
  getAmount(): number;
  copy(): FluidStack;
}

/** Minimal Minecraft `net.minecraft.util.RandomSource`. */
interface RandomSource {
  nextDouble(): number;
  nextInt(bound: number): number;
  nextFloat(): number;
  nextBoolean(): boolean;
}

/** Minimal Minecraft `net.minecraft.network.chat.Component`. */
interface Component {
  getString(): string;
}

/** Minimal Minecraft `net.minecraft.resources.ResourceLocation`. */
interface ResourceLocation {
  getNamespace(): string;
  getPath(): string;
}

/** Minimal Gson `com.google.gson.JsonElement`. */
interface JsonElement {}

// ---------------------------------------------------------------------------
// Script-side helper types (plain JS shapes converted by Rhino / Heddle)
// ---------------------------------------------------------------------------

/**
 * A `namespace:path` ID written as text or a `ResourceLocation`: Java's `Object` parsed by `ScriptIds` for the rule and
 * type methods, and since 0.7.0 a `ResourceLocation` that KubeJS makes from text for `Heddle.actions` and `playerData`.
 */
type HeddleResourceId = string | ResourceLocation;

/** An item stack, or an item ID string wrapped to an `ItemStack` by KubeJS (Java: `ItemStack`). */
type HeddleItemStackInput = ItemStack | string;

/** A fluid stack, or a fluid ID string wrapped to a `FluidStack` by KubeJS (Java: `FluidStack`). */
type HeddleFluidStackInput = FluidStack | string;

/**
 * A block position: a `BlockPos`, or `[x, y, z]` (Java: `BlockPos`). KubeJS 2101.7's wrapper
 * (`MiscWrappers.wrapBlockPos`) also takes a `Vec3` or a KubeJS level block, and refuses anything else, text included,
 * with an error a script's `try`/`catch` does not catch (checked on the headless server, B-120).
 */
type HeddleBlockPosInput = BlockPos | [number, number, number];

/**
 * A block state: a `BlockState`, or a state string such as `'minecraft:furnace[lit=true]'` (Java: `BlockState`;
 * KubeJS 2101.7's `BlockWrapper.wrapBlockState` parses the text, and also takes a `Block` for its default state).
 */
type HeddleBlockStateInput = BlockState | string;

/**
 * A rule's JSON settings handed to a script rule function (Java: unmodifiable `Map<String, Object>`).
 * Keys are read with dots (`settings.sea`); Heddle's reserved keys (`type`, `reason`, `subject`, `heddle_*`)
 * are already removed. Typed with `any` values because each custom rule type defines its own JSON settings.
 */
type HeddleRuleSettings = Record<string, any>;

/**
 * A Heddle rule passed from a script as a plain JS object (converted to JSON via `Map`) or a JSON string
 * (Java: `Object` parsed by `ScriptRules.json`).
 */
type HeddleRuleObject = Record<string, unknown>;

/** A condition rule given to `Heddle.condition`: a rule object or a JSON string. */
type HeddleConditionInput = HeddleRuleObject | string | JsonElement;

/** A quantity rule given to `Heddle.quantity`: a rule object, a bare finite number, or a JSON string. */
type HeddleQuantityInput = HeddleRuleObject | number | string | JsonElement;

/** An outcome rule given to `Heddle.outcome`: a rule object, an array of outcomes (sequence), or a JSON string. */
type HeddleOutcomeInput = HeddleRuleObject | HeddleOutcomeInput[] | string | JsonElement;

/** The names of `Subject.Kind`'s constants. */
type HeddleSubjectKindName = 'ITEM' | 'FLUID' | 'ENTITY' | 'BLOCK';

/**
 * A subject's kind (Java enum `dev.acemagex.heddle.api.Subject.Kind`). Scripts get the Java enum constant (`typeof` is
 * `'object'`), which KubeJS's Rhino compares equal to its name: `kind() === 'BLOCK'` and `kind().name() == 'BLOCK'` are
 * both true (checked on the headless server, B-120). Typed as both, so either comparison type-checks and a misspelt
 * name (`'BLOK'`) does not.
 */
type HeddleSubjectKind = HeddleSubjectKindName & { name(): HeddleSubjectKindName; ordinal(): number };

/**
 * Script condition callback (Java: `dev.acemagex.heddle.script.ScriptFunctions.Condition`).
 * Must return `true` or `false`; any other value or a throw counts as a failure and answers no.
 */
type HeddleConditionFn = (ctx: HeddleRuleContext, settings: HeddleRuleSettings) => boolean;

/**
 * Script quantity callback (Java: `dev.acemagex.heddle.script.ScriptFunctions.Quantity`).
 * Must return a finite number; `NaN`, infinity, text, `undefined` or a throw answers 0.
 */
type HeddleQuantityFn = (ctx: HeddleRuleContext, settings: HeddleRuleSettings) => number;

/**
 * Script outcome callback (Java: `dev.acemagex.heddle.script.ScriptFunctions.Outcome`).
 * Changes `outputs` in place; its return value is ignored.
 */
type HeddleOutcomeFn = (ctx: HeddleRuleContext, outputs: HeddleOutputs, settings: HeddleRuleSettings) => void;

/**
 * Script medium engine `emit` callback (Java: `dev.acemagex.heddle.script.ScriptFunctions.Emit`).
 * Return how much of `stack` was accepted, a whole number from 0 to `stack.amount`.
 * When `simulate` is true, change nothing and return what would be accepted.
 */
type HeddleMediumEmitFn = (level: ServerLevel, pos: BlockPos, stack: FluidStack, simulate: boolean) => number;

/**
 * Script medium engine `read` callback (Java: `dev.acemagex.heddle.script.ScriptFunctions.Read`).
 * Return what is at the cell: a `FluidStack`, a list/array of `FluidStack`s, or `null` / `undefined`.
 */
type HeddleMediumReadFn = (level: ServerLevel, pos: BlockPos) => FluidStack | FluidStack[] | JavaList<FluidStack> | null | undefined;

/**
 * Script medium engine `simulating` callback (Java: `dev.acemagex.heddle.script.ScriptFunctions.Simulating`).
 * Return `true` if the medium at `pos` is currently being stepped, or `false`.
 */
type HeddleMediumSimulatingFn = (level: ServerLevel, pos: BlockPos) => boolean;

// ---------------------------------------------------------------------------
// Heddle script bindings, events and API objects
// ---------------------------------------------------------------------------

// java: dev.acemagex.heddle.script.ScriptRules
/**
 * The global `Heddle` object in **server scripts** (since 0.4.0).
 * Not present in startup or client scripts, and absent if Heddle is not installed.
 * Lets a script build a rule context with named subjects and evaluate rules written as data.
 */
interface HeddleBinding {
  /**
   * Returns `true` when a rule reader (`condition`, `quantity`, `outcome`) will read immediately
   * because a server is running, or `false` during the first script load before the server starts
   * (when rules defer reading until their first use).
   */
  isReady(): boolean;

  /**
   * Starts a {@link HeddleRuleContextBuilder} for the given level.
   * Java: `RuleContext.Builder context(Level level)`.
   */
  context(level: Level): HeddleRuleContextBuilder;

  /**
   * Starts a {@link HeddleOutputsBuilder} for positional stacks and named output slots.
   * Java: `Outputs.Builder outputs()`.
   */
  outputs(): HeddleOutputsBuilder;

  /**
   * Reads a condition rule from a script object or JSON string.
   * Throws with Heddle's path and message if the rule does not read (immediately when `isReady()`,
   * or at first use if called during the initial load before the server starts).
   * Java: `Condition condition(Object rule)`.
   */
  condition(rule: HeddleConditionInput): HeddleCondition;

  /**
   * Reads a quantity rule from a script object, a bare finite number, or a JSON string.
   * Throws with Heddle's path and message if the rule does not read.
   * Java: `Quantity quantity(Object rule)`.
   */
  quantity(rule: HeddleQuantityInput): HeddleQuantity;

  /**
   * Reads an outcome rule from a script object, an array of outcomes (sequence), or a JSON string.
   * Throws with Heddle's path and message if the rule does not read.
   * Java: `Outcome outcome(Object rule)`.
   */
  outcome(rule: HeddleOutcomeInput): HeddleOutcome;

  /**
   * Evaluates a condition rule against `ctx` and returns `true` or `false`.
   */
  test(rule: HeddleCondition, ctx: HeddleRuleContext): boolean;

  /**
   * Evaluates a condition rule against `ctx` and returns the refusal reason as plain text,
   * or `null` if the condition passed.
   */
  reason(rule: HeddleCondition, ctx: HeddleRuleContext): string | null;

  /**
   * Evaluates a quantity rule against `ctx` and returns its finite number.
   */
  value(rule: HeddleQuantity, ctx: HeddleRuleContext): number;

  /**
   * Runs an outcome rule against `ctx`, mutating `outputs` in place, and returns `outputs`.
   */
  apply(rule: HeddleOutcome, ctx: HeddleRuleContext, outputs: HeddleOutputs): HeddleOutputs;

  /** What a condition or a quantity asks for, in plain words. Since 0.36.0. */
  says(rule: HeddleCondition | HeddleQuantity): string;

  /**
   * A condition for a Multiblocked2 recipe that asks this rule about the machine's block, for the recipe's
   * `addCondition(...)`. Throws without Multiblocked2, and for a rule that does not read once a server runs. Since 0.36.0.
   */
  recipeCondition(rule: HeddleConditionInput): unknown;

  /** Acting on the world as a player, the same way Java does it (since 0.7.0). */
  readonly actions: HeddleActions;

  /** The arbiter of what a player is doing, read only (since 0.7.0). */
  readonly activities: HeddleActivities;

  /**
   * A player's `PlayerData` value by its ID, as plain values (numbers, strings, booleans, arrays, objects) through its
   * saved form. Read only. Throws for an ID no PlayerData was registered under (since 0.7.0).
   */
  playerData(player: Player, id: HeddleResourceId): unknown;
}

/** The kinds of touch a `TouchGuard` is asked about; KubeJS takes the name in either case (since 0.7.0). */
type HeddleTouchKindName = 'break' | 'extract' | 'insert' | 'interact' | 'place' | 'BREAK' | 'EXTRACT' | 'INSERT' | 'INTERACT' | 'PLACE';

/** A hand, by the name KubeJS turns into `InteractionHand` (since 0.7.0). */
type HeddleHandName = 'main_hand' | 'off_hand' | 'MAIN_HAND' | 'OFF_HAND';

/**
 * The options of `Heddle.actions.breakBlock` (since 0.7.0). Any other key throws. `anyTool`: breaks with any tool, not
 * only the right one; `anyDistance`: beyond the player's reach; `maxHardness`: refuses a block harder than this;
 * `collectDrops`: hands the drops back in the result instead of dropping them in the world.
 */
type HeddleBreakOptions = { anyTool?: boolean; anyDistance?: boolean; maxHardness?: number; collectDrops?: boolean };

// java: dev.acemagex.heddle.script.ScriptActions
/**
 * `Heddle.actions` in server scripts (since 0.7.0): acting on the world as a player. A position may be a `BlockPos` or
 * `[x, y, z]`; an ID a string or a `ResourceLocation`.
 */
interface HeddleActions {
  /** May this player's action of this kind touch this block, for this asker (the touch point and its guards)? */
  mayTouch(player: Player, pos: HeddleBlockPosInput, kind: HeddleTouchKindName, asker: HeddleResourceId): HeddleVerdict;

  /** Breaks the block as the player, with the tool in their main hand, refusing what the player could not break. */
  breakBlock(player: Player, pos: HeddleBlockPosInput, cause: HeddleResourceId): HeddleBreakResult;
  breakBlock(player: Player, pos: HeddleBlockPosInput, cause: HeddleResourceId, options: HeddleBreakOptions | null): HeddleBreakResult;

  /**
   * Takes a cost from the tool in that hand through its ordinary damage, refusing one that would break it (or that the
   * coming break of `breakingNext` would); `simulate` only answers.
   */
  charge(player: Player, hand: HeddleHandName, amount: number, breakingNext: HeddleBlockPosInput | null, simulate: boolean): HeddleCharge;
}

// java: dev.acemagex.heddle.script.ScriptActivities
/** `Heddle.activities` in server scripts (since 0.7.0): read only. */
interface HeddleActivities {
  /** The player's activities, running and paused, in the order begun. */
  list(player: Player): JavaList<HeddleActivityView>;

  /** The player's own clock: game ticks counted only while they are in the world. */
  clock(player: Player): number;
}

// java: dev.acemagex.heddle.api.BreakResult$Broken
/** A break that happened (since 0.7.0). */
interface HeddleBroken {
  was(): BlockState;
  /** The drops, when `collectDrops` was asked for; otherwise empty (they fell in the world). */
  drops(): JavaList<ItemStack>;
  experience(): number;
}

// java: dev.acemagex.heddle.api.BreakResult$Refused
/** A break refused, with the reason (since 0.7.0). */
interface HeddleRefused {
  reason(): Component;
}

/**
 * What `breakBlock` answers: tell them apart by `String(result)`, which starts with `Broken[` or `Refused[`. A plain
 * script cannot narrow the union for the type checker, so once you know which, use a JSDoc `@type` cast to
 * `HeddleBroken` or `HeddleRefused` (written out in docs/scripts-services.md).
 */
type HeddleBreakResult = HeddleBroken | HeddleRefused;

// java: dev.acemagex.heddle.api.Charge$Taken
/** The cost was taken (or would be, when simulating) (since 0.7.0). */
interface HeddleChargeTaken {
  amount(): number;
}

// java: dev.acemagex.heddle.api.Charge$WouldBreak
/** Refused: the cost, with the coming break's wear, would break the tool (since 0.7.0). */
interface HeddleChargeWouldBreak {
  amount(): number;
  wear(): number;
  remaining(): number;
}

// java: dev.acemagex.heddle.api.Charge$Free
/** No cost: the tool cannot be damaged (since 0.7.0). */
interface HeddleChargeFree {}

/**
 * What `charge` answers: tell them apart by `String(result)` (`Taken[`, `WouldBreak[`, `Free[`), then use a JSDoc
 * `@type` cast to the case, as for `HeddleBreakResult` (docs/scripts-services.md).
 */
type HeddleCharge = HeddleChargeTaken | HeddleChargeWouldBreak | HeddleChargeFree;

// java: dev.acemagex.heddle.api.ActivityView
/** One of a player's activities, as the arbiter keeps it (since 0.7.0). */
interface HeddleActivityView {
  kind(): ResourceLocation;
  key(): string;
  paused(): boolean;
  /** On the player's clock. */
  begunAt(): number;
  /** On the player's clock, if it ends by itself. */
  endsAt(): JavaOptionalLong;
  anchor(): JavaOptional<HeddleActivityAnchor>;
}

// java: dev.acemagex.heddle.api.ActivityAnchor
/** Where a session activity is anchored (since 0.7.0). */
interface HeddleActivityAnchor {
  /** The dimension's key. */
  dimension(): unknown;
  pos(): BlockPos;
  /** The UUID of an entity the activity follows, if any (its distance is to that entity in the player's level). Since 0.9.0. */
  entity(): JavaOptional<unknown>;
  /** An area (a `BoundingBox`) the activity covers, if any (its distance is to the box, 0 inside). Since 0.9.0. */
  area(): JavaOptional<unknown>;
}

// java: dev.acemagex.heddle.compat.kubejs.HeddleKubeEvents
/**
 * The global `HeddleEvents` event group in **server scripts**.
 * Not present in startup or client scripts, and absent if Heddle is not installed.
 */
interface HeddleEventsGroup {
  /**
   * Fired whenever KubeJS loads server scripts (at startup, on `/reload`, and on `/kubejs reload server-scripts`).
   * Register condition, quantity and outcome rule types in the pack's own namespace; each load replaces the previous set whole.
   */
  registerTypes(handler: (event: HeddleRegisterTypesEvent) => void): void;

  /**
   * Fired whenever KubeJS loads server scripts.
   * Register at most one script engine to answer Heddle's medium interface; a Java engine always takes precedence.
   */
  medium(handler: (event: HeddleMediumEvent) => void): void;
}

// java: dev.acemagex.heddle.compat.kubejs.RegisterTypesKubeEvent
/**
 * Event handed to `HeddleEvents.registerTypes(event => ...)`.
 * Every ID must be lowercase `namespace:path` in the pack's own namespace (never `minecraft:` or any loaded mod's ID).
 */
interface HeddleRegisterTypesEvent {
  /**
   * Registers a server-only condition rule type `(ctx, settings) => boolean`.
   * Java: `void condition(Object id, ScriptFunctions.Condition fn)`.
   */
  condition(id: HeddleResourceId, fn: HeddleConditionFn): void;

  /**
   * Registers a server-only quantity rule type `(ctx, settings) => number`.
   * Java: `void quantity(Object id, ScriptFunctions.Quantity fn)`.
   */
  quantity(id: HeddleResourceId, fn: HeddleQuantityFn): void;

  /**
   * Registers a server-only outcome rule type `(ctx, outputs, settings) => void`.
   * Java: `void outcome(Object id, ScriptFunctions.Outcome fn)`.
   */
  outcome(id: HeddleResourceId, fn: HeddleOutcomeFn): void;
}

// java: dev.acemagex.heddle.compat.kubejs.MediumKubeEvent
/**
 * Event handed to `HeddleEvents.medium(event => ...)`.
 */
interface HeddleMediumEvent {
  /**
   * Starts the script medium engine for this load and returns its builder.
   * At most one engine per load; a second call or a reserved namespace logs a warning and returns an uninstalled builder.
   * Java: `ScriptMedium.Builder engine(Object id)`.
   */
  engine(id: HeddleResourceId): HeddleMediumEngineBuilder;
}

// java: dev.acemagex.heddle.script.ScriptMedium$Builder
/**
 * Builder returned by `event.engine(id)` inside `HeddleEvents.medium`.
 * Each callback (`emit`, `read`, `simulating`) is optional.
 */
interface HeddleMediumEngineBuilder {
  /**
   * Sets the callback invoked when fluid is offered at a cell: return a whole number from 0 to `stack.amount`.
   * Omitted: nothing is accepted.
   */
  emit(fn: HeddleMediumEmitFn): HeddleMediumEngineBuilder;

  /**
   * Sets the callback invoked to read a cell's contents: return a `FluidStack`, a list/array of them, or `null`.
   * Omitted: cells read as empty.
   */
  read(fn: HeddleMediumReadFn): HeddleMediumEngineBuilder;

  /**
   * Sets the callback invoked to ask whether the medium is currently being stepped at `pos`.
   * Omitted: answers `false`.
   */
  simulating(fn: HeddleMediumSimulatingFn): HeddleMediumEngineBuilder;

  /**
   * Returns the engine's accepted `ResourceLocation`, or `null` if the ID was refused (used by Heddle's host).
   */
  id(): ResourceLocation | null;

  /**
   * Wraps the configured callbacks into Heddle's Java `MediumEngine` (used by Heddle's host; scripts do not normally call this).
   * Java: `MediumEngine engine(ToIntFunction<FluidStack> amountOf)`. A script function is accepted: Rhino 2101.2.8
   * turns a function into any Java interface (`Context.createInterfaceAdapter`), as it does for `emit`, `read` and
   * `simulating` (checked on the headless server, B-120). The result is Heddle's Java `MediumEngine`, opaque here.
   */
  engine(amountOf: (stack: FluidStack) => number): unknown;
}

// java: dev.acemagex.heddle.api.RuleContext
/**
 * Immutable context passed to Heddle conditions, quantities and outcomes.
 * Every field except `level()` is optional and returned as a Java `Optional` or `OptionalDouble`.
 */
interface HeddleRuleContext {
  /** The dimension (never null). */
  level(): Level;

  /** Optional block position the rule is asked about. */
  position(): JavaOptional<BlockPos>;

  /** Optional named slot or part at that position. */
  part(): JavaOptional<string>;

  /** Optional acting player. */
  actor(): JavaOptional<Player>;

  /** Optional item stack (a copy; do not mutate). */
  item(): JavaOptional<ItemStack>;

  /** Optional fluid stack (a copy; do not mutate). */
  fluid(): JavaOptional<FluidStack>;

  /** Optional entity, empty once no longer alive (or once removed if built with `entityUntilRemoved`). Since 0.4.0. */
  entity(): JavaOptional<Entity>;

  /** Optional block state (the context's own block or a focused block subject). Since 0.5.0. */
  block(): JavaOptional<BlockState>;

  /** Optional score from 0 to 1, as a Java `OptionalDouble` (`.orElse(0)`, `.isPresent()`, no `.map`). */
  score(): JavaOptionalDouble;

  /** The target the question is about (a Java `TargetView`: `identity()`, `number(name)`), read by `target_number`. Since 0.9.0. */
  target(): JavaOptional<unknown>;

  /** Looks up a named subject, or empty if absent. Since 0.4.0. */
  subject(name: string): JavaOptional<HeddleSubject>;

  /** Names of every subject held by this context, in insertion order. Since 0.4.0. */
  subjectNames(): JavaSet<string>;

  /** Random source for this evaluation (seeded if `.seed()`/`.random()` was set, else the level's own). Since 0.4.0. */
  random(): RandomSource;

  /**
   * Returns a view of this context focused on the named subject, or empty if absent or gone.
   * With `outputs`, a matching named output slot stands in for the subject so later steps read earlier writes.
   * Since 0.4.0.
   */
  focus(name: string, outputs?: HeddleOutputs): JavaOptional<HeddleRuleContext>;

  /** Returns a mutable builder pre-filled with this context's fields to create a modified copy. */
  toBuilder(): HeddleRuleContextBuilder;
}

// java: dev.acemagex.heddle.api.RuleContext$Builder
/**
 * Mutable builder returned by `Heddle.context(level)` and `ctx.toBuilder()`. Every setter is optional.
 */
interface HeddleRuleContextBuilder {
  /** Sets the block position (a `BlockPos` or `[x, y, z]`), or `null` to clear it. */
  position(position: HeddleBlockPosInput | null): HeddleRuleContextBuilder;

  /** Sets the named slot or part, or `null` to clear it. */
  part(part: string | null): HeddleRuleContextBuilder;

  /** Sets the acting player, or `null` to clear it. */
  actor(actor: Player | null): HeddleRuleContextBuilder;

  /** Sets the context's item stack (copied), or `null` to clear it. Java: `ItemStack`. */
  item(item: HeddleItemStackInput | null): HeddleRuleContextBuilder;

  /** Sets the context's fluid stack (copied), or `null` to clear it. Java: `FluidStack`. */
  fluid(fluid: HeddleFluidStackInput | null): HeddleRuleContextBuilder;

  /** Sets the context's entity (held by reference; empty once dead), or `null` to clear it. Since 0.4.0. */
  entity(entity: Entity | null): HeddleRuleContextBuilder;

  /** Sets the context's entity, staying present until removed even if dead (e.g. during death loot). Since 0.5.0. */
  entityUntilRemoved(entity: Entity | null): HeddleRuleContextBuilder;

  /** Sets the context's own fixed block state (a `BlockState` or a state string) at its `position()`, or `null` to clear it (requires `position` at `build()`). Since 0.5.0. */
  block(state: HeddleBlockStateInput | null): HeddleRuleContextBuilder;

  /** Sets a score from 0 to 1 (throws outside that range). */
  score(score: number): HeddleRuleContextBuilder;

  /** Clears any score set on the builder. */
  noScore(): HeddleRuleContextBuilder;

  /** Adds or replaces a named subject (name must be 1 to 64 chars of `a-z`, `0-9`, `_`). Since 0.4.0. */
  subject(name: string, subject: HeddleSubject): HeddleRuleContextBuilder;

  /** Adds a named item stack subject (copied). Java: `itemSubject(String, ItemStack)`. Since 0.4.0. */
  itemSubject(name: string, stack: HeddleItemStackInput): HeddleRuleContextBuilder;

  /** Adds a named fluid stack subject (copied). Java: `fluidSubject(String, FluidStack)`. Since 0.4.0. */
  fluidSubject(name: string, stack: HeddleFluidStackInput): HeddleRuleContextBuilder;

  /** Adds a named entity subject. Since 0.4.0. */
  entitySubject(name: string, entity: Entity): HeddleRuleContextBuilder;

  /**
   * Adds a named block subject in this builder's level: live (read from the level if loaded) with 2 arguments,
   * or fixed to `state` with 3 arguments. `pos` is a `BlockPos` or `[x, y, z]`; `state` a `BlockState` or a state string.
   * Since 0.5.0.
   */
  blockSubject(name: string, pos: HeddleBlockPosInput, state?: HeddleBlockStateInput): HeddleRuleContextBuilder;

  /** Removes a named subject from the builder. Since 0.4.0. */
  noSubject(name: string): HeddleRuleContextBuilder;

  /** Sets a shared `RandomSource` for random rules. Since 0.4.0. */
  random(random: RandomSource): HeddleRuleContextBuilder;

  /** Creates a fresh repeatable random source from an integer seed. Since 0.4.0. */
  seed(seed: number): HeddleRuleContextBuilder;

  /** Sets the target the question is about (a Java `TargetView`), or `null` to clear it. Since 0.9.0. */
  target(target: unknown | null): HeddleRuleContextBuilder;

  /** Builds the immutable {@link HeddleRuleContext}. */
  build(): HeddleRuleContext;
}

// java: dev.acemagex.heddle.api.Outputs
/**
 * Fixed-size output stacks handed to outcomes.
 * Change stacks in place or replace via `items().set(i, stack)` / `setItem(name, stack)`; never add or remove entries.
 */
interface HeddleOutputs {
  /** Positional item stacks (fixed size; `set(i, stack)` allowed, `add`/`remove` throw). */
  items(): JavaList<ItemStack>;

  /** Positional fluid stacks (fixed size; `set(i, stack)` allowed, `add`/`remove` throw). */
  fluids(): JavaList<FluidStack>;

  /** Looks up the stack in a named item slot, or empty if no item slot has that name. Since 0.4.0. */
  item(name: string): JavaOptional<ItemStack>;

  /** Looks up the stack in a named fluid slot, or empty if no fluid slot has that name. Since 0.4.0. */
  fluid(name: string): JavaOptional<FluidStack>;

  /** Replaces the stack in an existing named item slot (throws if the slot does not exist). Since 0.4.0. */
  setItem(name: string, stack: HeddleItemStackInput): void;

  /** Replaces the stack in an existing named fluid slot (throws if the slot does not exist). Since 0.4.0. */
  setFluid(name: string, stack: HeddleFluidStackInput): void;

  /** Names of all named slots (items and fluids) in insertion order. Since 0.4.0. */
  names(): JavaSet<string>;

  /** Returns a view focused on the named slot as a single-element positional list (or empty if absent). Since 0.4.0. */
  focus(name: string): HeddleOutputs;
}

// java: dev.acemagex.heddle.api.Outputs$Builder
/**
 * Builder returned by `Heddle.outputs()` for positional stacks and named slots (since 0.4.0).
 * Slot names must be 1 to 64 characters of `a-z`, `0-9` and `_`.
 */
interface HeddleOutputsBuilder {
  /** Adds a positional item stack (not copied). Java: `Builder item(ItemStack)`. */
  item(stack: HeddleItemStackInput): HeddleOutputsBuilder;
  /** Adds a named item slot (not copied; throws on bad or duplicate name). Java: `Builder item(String, ItemStack)`. */
  item(name: string, stack: HeddleItemStackInput): HeddleOutputsBuilder;

  /** Adds a positional fluid stack (not copied). Java: `Builder fluid(FluidStack)`. */
  fluid(stack: HeddleFluidStackInput): HeddleOutputsBuilder;
  /** Adds a named fluid slot (not copied; throws on bad or duplicate name). Java: `Builder fluid(String, FluidStack)`. */
  fluid(name: string, stack: HeddleFluidStackInput): HeddleOutputsBuilder;

  /** Builds the {@link HeddleOutputs}. */
  build(): HeddleOutputs;
}

// java: dev.acemagex.heddle.api.Subject
/**
 * A named thing held in a {@link HeddleRuleContext}: an item stack, fluid stack, entity, or (since 0.5.0) block.
 */
interface HeddleSubject {
  /** What kind of thing this subject holds (`ITEM`, `FLUID`, `ENTITY`, or `BLOCK`). */
  kind(): HeddleSubjectKind;

  /** The item stack if this is an item subject, else empty. */
  item(): JavaOptional<ItemStack>;

  /** The fluid stack if this is a fluid subject, else empty. */
  fluid(): JavaOptional<FluidStack>;

  /** The entity if this is an entity subject and still present, else empty. */
  entity(): JavaOptional<Entity>;

  /** Whether an entity subject remains present until removed, even when dead. Since 0.5.0. */
  untilRemoved(): boolean;

  /** The block's position if this is a block subject, else empty. Since 0.5.0. */
  blockPosition(): JavaOptional<BlockPos>;

  /** The block's state if this is a block subject and fixed or loaded, else empty. Since 0.5.0. */
  blockState(): JavaOptional<BlockState>;

  /** The level a block subject sits in, else empty. Since 0.5.0. */
  level(): JavaOptional<Level>;

  /** Whether this subject is currently present (false for a gone entity or an unloaded live block). */
  present(): boolean;
}

// java: dev.acemagex.heddle.api.Condition
/**
 * A parsed Heddle condition returned by `Heddle.condition(rule)`.
 */
interface HeddleCondition {
  /** Evaluates the condition and returns its {@link HeddleVerdict}. */
  test(ctx: HeddleRuleContext): HeddleVerdict;

  /** What this rule asks for, in plain words for a tooltip: a clause that reads after "Needs: ". Since 0.36.0. */
  says(): Component;

  /** The JSON this rule was read from. */
  source(): JsonElement;

  /** Whether this rule can answer on a client (always `false` for deferred script-read rules). Since 0.6.0. */
  answersOnClient(): boolean;

  /** Whether this rule reads the context's item stack and nothing else, so its answer may be kept with the stack. Since 0.21.0. */
  readsStackAlone(): boolean;

  /** Whether this rule can answer on the given level. Since 0.6.0. */
  answersOn(level: Level): boolean;
}

// java: dev.acemagex.heddle.api.Quantity
/**
 * A parsed Heddle quantity returned by `Heddle.quantity(rule)`.
 */
interface HeddleQuantity {
  /** Evaluates the quantity for `ctx` and returns a finite number. */
  value(ctx: HeddleRuleContext): number;

  /** What this rule asks for, in plain words for a tooltip: a clause that reads after "Needs: ". Since 0.36.0. */
  says(): Component;

  /** How a player reads one value of this quantity: `13000` of `time_of_day` as "19:00". Since 0.36.0. */
  saysValue(value: number): Component;

  /** The JSON this rule was read from. */
  source(): JsonElement;

  /** Whether this rule can answer on a client (always `false` for deferred script-read rules). Since 0.6.0. */
  answersOnClient(): boolean;

  /** Whether this rule reads the context's item stack and nothing else, so its answer may be kept with the stack. Since 0.21.0. */
  readsStackAlone(): boolean;

  /** Whether this rule can answer on the given level. Since 0.6.0. */
  answersOn(level: Level): boolean;
}

// java: dev.acemagex.heddle.api.Outcome
/**
 * A parsed Heddle outcome returned by `Heddle.outcome(rule)`.
 */
interface HeddleOutcome {
  /** Runs the outcome on `ctx` and `outputs`. */
  apply(ctx: HeddleRuleContext, outputs: HeddleOutputs): void;

  /** The JSON this rule was read from. */
  source(): JsonElement;

  /** Whether this rule can answer on a client (outcomes always answer `false`). Since 0.6.0. */
  answersOnClient(): boolean;

  /** Whether this rule can answer on the given level. Since 0.6.0. */
  answersOn(level: Level): boolean;
}

// java: dev.acemagex.heddle.api.Verdict
/**
 * A condition's answer: yes (`passed() === true`), or no with a translatable reason.
 */
interface HeddleVerdict {
  /** Whether the condition held. */
  passed(): boolean;

  /** Why the condition failed; present exactly when `passed()` is `false`. */
  reason(): JavaOptional<Component>;
}

// ---------------------------------------------------------------------------
// Global bindings (server scripts only; guard with `typeof Heddle !== 'undefined'`)
// ---------------------------------------------------------------------------

/**
 * Heddle's script binding for building contexts and evaluating data rules (**server scripts only**, since 0.4.0).
 */
declare const Heddle: HeddleBinding;

/**
 * Heddle's KubeJS event group (**server scripts only**): `registerTypes` and `medium`.
 */
declare const HeddleEvents: HeddleEventsGroup;
