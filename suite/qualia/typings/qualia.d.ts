// TypeScript declarations for Qualia 0.9.0's KubeJS script surface (Minecraft 1.21.1, NeoForge, KubeJS 2101.7).
// Standalone file: no imports from ProbeJS or other generated typings.
// Also inside the Qualia jar, at META-INF/qualia/typings/qualia.d.ts, byte for byte this file (since B-161); reference
// it from your pack's jsconfig.json (see docs/typings.md).

// ---------------------------------------------------------------------------
// Minimal opaque vanilla, NeoForge, Gson, Mojang and Java shapes.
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

/** Minimal Java `java.util.OptionalInt`. */
interface JavaOptionalInt {
  isPresent(): boolean;
  isEmpty(): boolean;
  getAsInt(): number;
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

/** Minimal Minecraft `net.minecraft.core.BlockPos`. */
interface BlockPos {
  readonly x: number;
  readonly y: number;
  readonly z: number;
  above(): BlockPos;
}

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

/** Minimal Minecraft `net.minecraft.network.chat.Component`. */
interface Component {
  getString(): string;
}

/** Minimal Minecraft `net.minecraft.network.chat.TextColor`. */
interface TextColor {
  getValue(): number;
  serialize(): string;
}

/** Minimal Minecraft `net.minecraft.resources.ResourceLocation`. */
interface ResourceLocation {
  getNamespace(): string;
  getPath(): string;
}

/** Minimal Minecraft `net.minecraft.world.item.crafting.RecipeInput` (such as `event.grid`). */
interface RecipeInput {
  size(): number;
  getItem(slot: number): ItemStack;
}

/** Minimal Minecraft `net.minecraft.world.item.crafting.Ingredient` (with KubeJS methods). */
interface Ingredient {
  getStackArray(): ItemStack[];
  hasNoItems(): boolean;
}

/** Minimal NeoForge `net.neoforged.neoforge.fluids.crafting.FluidIngredient`. */
interface FluidIngredient {
  getStacks(): FluidStack[];
}

/** Minimal NeoForge `net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient`. */
interface SizedFluidIngredient {
  ingredient(): FluidIngredient;
  amount(): number;
}

/** Minimal Gson `com.google.gson.JsonElement`. */
interface JsonElement {}

/** Minimal Gson `com.google.gson.JsonObject`. */
interface JsonObject extends JsonElement {}

/** Minimal Mojang DataFixerUpper `com.mojang.serialization.DataResult<T>` (DataFixerUpper 8.0.16). */
interface DataResult<T> {
  /** The value, or empty when the result is an error. */
  result(): JavaOptional<T>;
  /** The error, or empty on success. */
  error(): JavaOptional<DataResultError>;
  isSuccess(): boolean;
  isError(): boolean;
  /** The value; throws with the error's message when the result is an error. */
  getOrThrow(): T;
}

/** Minimal `com.mojang.serialization.DataResult.Error<T>`. */
interface DataResultError {
  message(): string;
}

/** Minimal Java `java.util.function.IntPredicate`. */
interface IntPredicate {
  test(value: number): boolean;
}

/** Minimal Java `java.util.function.IntUnaryOperator`. */
interface IntUnaryOperator {
  applyAsInt(operand: number): number;
}

// ---------------------------------------------------------------------------
// Script-side helper types (plain JS shapes converted by Rhino / Qualia)
// ---------------------------------------------------------------------------

/** A `namespace:path` ID string or `ResourceLocation` (KubeJS wraps strings to `ResourceLocation`). */
type QualiaResourceId = string | ResourceLocation;

/** An item stack or a fluid stack. */
type QualiaStack = ItemStack | FluidStack;

/**
 * A carrier accepted by server-side `Qualia` calls: an `ItemStack`, a `FluidStack`, an `Entity` (since 0.4.0),
 * or an item ID string (read as one item of that ID; Java: `Object`).
 */
type QualiaCarrierInput = ItemStack | FluidStack | Entity | string;

/**
 * A carrier accepted by startup/client read-only `Qualia` calls: an `Entity`, an `ItemStack` or a `FluidStack`
 * (Java: `Object`, read through `StackValues.carrierOf`). Unlike the server object, no item ID text.
 */
type QualiaReadCarrierInput = Entity | ItemStack | FluidStack;

/**
 * A value handed to a `Shape` method that takes JSON (Java: `JsonElement`): a JSON element, or a plain script value,
 * which KubeJS 2101.7's wrapper (`JsonUtils.of`) turns into JSON: text, a number, a boolean, an array or an object.
 * Anything else is refused ("Unsure how to convert ... to JSON!"), with an error a script's own `try`/`catch` does not
 * catch. Run on the headless server (B-120): a number, text and an array to `parse`, numbers to `test` and `write`, and
 * a level object refused; objects read in `JsonUtils.of` only. Because `JsonElement` is an
 * empty shape, this type admits any value in TypeScript: the refusal shows only when the script runs.
 */
type QualiaJsonInput = JsonElement | string | number | boolean | QualiaJsonInput[] | { [key: string]: QualiaJsonInput };

/** A portion for `Shape.combine`: a `Portion`, or an object Rhino builds the Java record from (`{ value: 80, amount: 1 }`). */
type QualiaPortionInput = QualiaPortion | { value: number; amount: number };

/**
 * A quale value written as data writes it: text (`'clean'`, `'2.5'`), a number (`70`, `2.5`), a boolean,
 * or a list of label names (`['a', 'b']`) (Java: `Object` converted by `QualiaScript.json`).
 */
type QualiaWrittenValue = string | number | boolean | string[];

/**
 * Inputs passed to `Qualia.carry`: a crafting grid (`event.grid`), one item or fluid stack,
 * an array/list of item and fluid stacks, or (since 0.4.0) an object of named stacks `{ ore: stack, brine: fluid }`
 * (Java: `Object`).
 */
type QualiaCarryInputs =
  | RecipeInput
  | QualiaStack
  | QualiaStack[]
  | JavaList<QualiaStack>
  | Record<string, QualiaStack>;

/** Outputs passed to `Qualia.carry`: one item or fluid stack, or an array/list of them (Java: `Object`). */
type QualiaCarryOutputs = QualiaStack | QualiaStack[] | JavaList<QualiaStack>;

/** Options object for `Qualia.breed` (Java: `Map<String, Object>`). */
type QualiaBreedOptions = {
  /** The player who caused the breeding, if any. */
  player?: Player | null;
  /** Whole-number seed so the breeding run repeats. */
  seed?: number;
};

/** Vanilla `MobSpawnType` names accepted by `Qualia.spawned`'s `options.type`. */
type QualiaSpawnType =
  | 'natural'
  | 'chunk_generation'
  | 'spawner'
  | 'structure'
  | 'breeding'
  | 'mob_summoned'
  | 'jockey'
  | 'event'
  | 'conversion'
  | 'reinforcement'
  | 'triggered'
  | 'bucket'
  | 'spawn_egg'
  | 'command'
  | 'dispenser'
  | 'patrol'
  | 'trial_spawner';

/** Options object for `Qualia.spawned` (Java: `Map<String, Object>`). */
type QualiaSpawnedOptions = {
  /** The `player` subject; no nearest player is searched for. */
  player?: Player | null;
  /** Whole-number seed so the spawn run repeats. */
  seed?: number;
  /** Spawn type matched against spawn rules (defaults to `'command'`). */
  type?: QualiaSpawnType;
};

/**
 * A grade requirement object for `Qualia.ingredient`, `Qualia.fluidIngredient` and `Qualia.sizedFluid`
 * (Java: `Map<?, ?>` converted to `JsonObject`).
 */
type QualiaRequirement = {
  /** Declared quale ID (`namespace:path`). */
  quale: string;
  /** Ordered shapes: value must be at least this written value. */
  at_least?: string | number;
  /** Ordered shapes: value must be at most this written value. */
  at_most?: string | number;
  /** Any shape: value must equal this written value. */
  exactly?: QualiaWrittenValue;
  /** Labels shape: one label or an array of labels that must all be present. */
  has?: string | string[];
  /** Labels shape: a single label that must not be present. */
  lacks?: string;
  /** Whether the stack must (`true`) or must not (`false`) store any non-default value for this quale. */
  stored?: boolean;
  /** Any custom test offered by a mod's shape. */
  [customTest: string]: unknown;
};

/** Texture recolour modes for `Qualia.recoloured` (startup and client scripts). */
type QualiaRecolourMode = 'multiply' | 'colourise' | 'colorize' | 'hue_shift';

// ---------------------------------------------------------------------------
// Qualia script bindings, events and API objects
// ---------------------------------------------------------------------------

// java: dev.acemagex.qualia.compat.kubejs.QualiaScript
/**
 * The full `Qualia` binding provided to **server scripts**.
 * Startup and client scripts receive the smaller read-only {@link QualiaReadBinding} instead.
 * Every mistake (undeclared quale, bad carrier, refused write or test) throws with Qualia's message.
 */
interface QualiaServerBinding {
  /**
   * Reads a quale's value as a number (percentage 0 to 100, level position, or number value),
   * returning the default when none is stored. Reads in the overworld (or the entity's own level) unless `level` is given.
   * Server scripts only for the optional `level` parameter and item-ID string carriers.
   */
  read(carrier: QualiaCarrierInput, quale: string, level?: Level): number;

  /**
   * Reads a quale's value as data writes it, as text (`'fair'`, `'70'`, `'2.5'`; labels as `'["iron","strong"]'`).
   * Server scripts only for the optional `level` parameter and item-ID string carriers.
   */
  written(carrier: QualiaCarrierInput, quale: string, level?: Level): string;

  /**
   * Returns `true` when `carrier` stores a non-default value for `quale`.
   * Server scripts only for the optional `level` parameter and item-ID string carriers.
   */
  isStored(carrier: QualiaCarrierInput, quale: string, level?: Level): boolean;

  /**
   * Tests `carrier`'s value using a test the quale's shape offers (`'at_least'`, `'at_most'`, `'exactly'`;
   * on labels `'exactly'`, `'has'`, `'lacks'`).
   * Server scripts only for the optional `level` parameter and item-ID string carriers.
   */
  test(carrier: QualiaCarrierInput, quale: string, test: string, value: QualiaWrittenValue, level?: Level): boolean;

  /**
   * Returns a map of stored values of declared qualia on `carrier` as written strings (e.g. `{ 'mypack:cut': 'clean' }`).
   * **Server scripts only.** Java: `Map<String, String>`.
   */
  qualia(carrier: QualiaCarrierInput, level?: Level): Record<string, string>;

  /**
   * Returns the declared quale's definition, or `null` if no quale with that ID is declared.
   * **Server scripts only.**
   */
  quale(id: string): QualiaQuale | null;

  /**
   * Returns the IDs of every declared quale as a Java list of strings.
   * **Server scripts only.** Java: `List<String>`.
   */
  declared(): JavaList<string>;

  /**
   * Replaces the quale's value with one written as data writes it (`'clean'`, `70`, `'2.5'`, `['a', 'b']`);
   * setting the default clears it. Mutates the stack or entity in place and returns it (a string ID returns a new `ItemStack`).
   * **Server scripts only.**
   */
  set<T extends QualiaCarrierInput>(carrier: T, quale: string, value: QualiaWrittenValue): T extends string ? ItemStack : T;

  /**
   * On labels: adds one or more labels (`'strong'`, `['a', 'b']`), landed after (a stronger label in a group removes a weaker).
   * Mutates and returns the carrier. **Server scripts only.**
   */
  add<T extends QualiaCarrierInput>(carrier: T, quale: string, value: QualiaWrittenValue): T extends string ? ItemStack : T;

  /**
   * On labels: removes one or more labels (`'weak'`, `['a', 'b']`).
   * Mutates and returns the carrier. **Server scripts only.**
   */
  remove<T extends QualiaCarrierInput>(carrier: T, quale: string, value: QualiaWrittenValue): T extends string ? ItemStack : T;

  /**
   * Writes in any mode the quale's shape offers (`'replace'`, `'add'`, `'remove'`, or a custom mode).
   * Mutates and returns the carrier. **Server scripts only.**
   */
  write<T extends QualiaCarrierInput>(carrier: T, quale: string, mode: string, value: QualiaWrittenValue): T extends string ? ItemStack : T;

  /**
   * Sets a quale's value from a score from 0 to 1 (refused on labels or outside 0..1).
   * Mutates and returns the carrier. **Server scripts only.**
   */
  setFromScore<T extends QualiaCarrierInput>(carrier: T, quale: string, score: number): T extends string ? ItemStack : T;

  /**
   * Clears the stored value for `quale` back to its default.
   * Mutates and returns the carrier. **Server scripts only.**
   */
  clear<T extends QualiaCarrierInput>(carrier: T, quale: string): T extends string ? ItemStack : T;

  /**
   * Runs the carry rule for `target`, transferring qualia from `inputs` (a crafting grid, stack, list of stacks,
   * or since 0.4.0 an object of named stacks) to `outputs` (a stack or list of stacks, mutated in place).
   * Returns `outputs`; does nothing if no carry rule exists for `target`.
   * **Server scripts only.**
   */
  carry<T extends QualiaCarryOutputs>(target: string, inputs: QualiaCarryInputs, outputs: T, level?: Level): T;

  /**
   * Sets a value from any finite number, landed by the shape (rounded down and held in bounds; refused on labels).
   * Mutates and returns the carrier. **Server scripts only.** Since 0.4.0.
   */
  setFromNumber<T extends QualiaCarrierInput>(carrier: T, quale: string, number: number): T extends string ? ItemStack : T;

  /**
   * Runs every breeding rule for `child`'s type as a birth would, returning how many entries and outcomes ran.
   * **Server scripts only.** Since 0.4.0.
   */
  breed(parentA: Entity, parentB: Entity, child: Entity, options?: QualiaBreedOptions): number;

  /**
   * Runs every spawn rule for `entity`'s type as a spawn would (`options.type` defaults to `'command'`),
   * returning how many outcomes ran.
   * **Server scripts only.** Since 0.4.0.
   */
  spawned(entity: Entity, options?: QualiaSpawnedOptions): number;

  /**
   * Reconciles `entity`'s effect files now (useful after changing something outside Qualia that a formula reads).
   * Returns how many modifiers and effects changed (0 on a client).
   * **Server scripts only.** Since 0.5.0.
   */
  refreshEffects(entity: Entity): number;

  /**
   * Returns `true` when any loaded effect file is driven by `quale`.
   * **Server scripts only.** Since 0.5.0.
   */
  hasEffects(quale: string): boolean;

  /**
   * Returns `true` when a carry rule for `target` is loaded.
   * **Server scripts only.**
   */
  hasCarry(target: string): boolean;

  /**
   * Returns the formatted display lines Qualia draws for `carrier` as a Java list of `Component`s
   * (`lines.size()`, `lines.get(i).getString()`).
   * **Server scripts only.** Java: `List<Component>`.
   */
  lines(carrier: QualiaCarrierInput, level?: Level): JavaList<Component>;

  /**
   * Builds a `qualia:quale` recipe ingredient accepting `items` (an ID, `'#tag'`, or array of them)
   * and requiring `require` (one requirement object or an array of them). Throws on a bad argument.
   * **Server scripts only.** Since 0.8.0.
   */
  ingredient(items: string | string[], require: QualiaRequirement | QualiaRequirement[]): Ingredient;

  /**
   * Builds a `qualia:fluid_quale` fluid ingredient accepting `fluids` (an ID, `'#tag'`, or array of them)
   * and requiring `require`. Throws on a bad argument.
   * **Server scripts only.** Since 0.8.0.
   */
  fluidIngredient(fluids: string | string[], require: QualiaRequirement | QualiaRequirement[]): FluidIngredient;

  /**
   * Builds a `SizedFluidIngredient` wrapping a `qualia:fluid_quale` ingredient with `amount` in mB (>= 1),
   * for Create and Multiblocked2 fluid inputs. Throws on a bad argument.
   * **Server scripts only.** Since 0.8.0.
   */
  sizedFluid(fluids: string | string[], require: QualiaRequirement | QualiaRequirement[], amount: number): SizedFluidIngredient;
}

// java: dev.acemagex.qualia.compat.kubejs.QualiaReadScript
/**
 * The smaller, read-only `Qualia` binding provided to **startup and client scripts** (since 0.6.0).
 * Safe to call every frame in renderers (e.g. EntityJS `textureResource`): reads stored values only,
 * takes no level, writes nothing, and never throws (returns `0`, `''`, `false` or the unchanged texture on any fault).
 */
interface QualiaReadBinding {
  /**
   * Reads a quale's value as a number (default when none is stored; `0` if unreadable). Never throws.
   * Available in startup and client scripts (and on the server via {@link QualiaServerBinding}).
   */
  read(carrier: QualiaReadCarrierInput, quale: string): number;

  /**
   * Reads a quale's value as data writes it (`'silver'`, `'70'`, or a labels list as text; `''` if unreadable). Never throws.
   * Available in startup and client scripts (and on the server via {@link QualiaServerBinding}).
   */
  written(carrier: QualiaReadCarrierInput, quale: string): string;

  /**
   * Returns whether `carrier` stores a non-default value (`false` if unreadable). Never throws.
   * Available in startup and client scripts (and on the server via {@link QualiaServerBinding}).
   */
  isStored(carrier: QualiaReadCarrierInput, quale: string): boolean;

  /**
   * Tests `carrier`'s stored value using a test the shape offers (cached up to 256 parsed tests; `false` if unreadable). Never throws.
   * Available in startup and client scripts (and on the server via {@link QualiaServerBinding}).
   */
  test(carrier: QualiaReadCarrierInput, quale: string, test: string, value: QualiaWrittenValue): boolean;

  /**
   * Returns a recoloured copy of `texture` as its location, or `texture` unchanged when it cannot be made
   * (off the client render thread, look/tint/recolour disabled, unreadable texture, or bad argument). Never throws.
   * `mode` is `'multiply'` (since 0.7.0) or `'colourise'` (since 0.9.2 also `'colorize'`) with `'#RRGGBB'`, or `'hue_shift'` with whole degrees `-360..360`.
   * **Startup and client scripts only (not present in server scripts).** Since 0.6.0.
   */
  recoloured(texture: string, mode: 'multiply' | 'colourise' | 'colorize', colour: string): string;
  recoloured(texture: string, mode: 'hue_shift', degrees: number): string;
  recoloured(texture: string, mode: QualiaRecolourMode, colourOrDegrees: string | number): string;
}

// java: dev.acemagex.qualia.compat.kubejs.QualiaKubeEvents
/**
 * The global `QualiaEvents` event group in **server scripts** (since 0.4.0).
 * Not present in startup or client scripts, and absent if Qualia is not installed.
 */
interface QualiaEventsGroup {
  /**
   * Fired on the server once for each quale whose stored value on an entity changed in a write
   * (entities only; never for item or fluid stacks, and never when a write changed nothing).
   * Since 0.4.0.
   */
  entityChanged(handler: (event: QualiaEntityChangedEvent) => void): void;
}

// java: dev.acemagex.qualia.compat.kubejs.EntityChangedKubeEvent
/**
 * Read-only event handed to `QualiaEvents.entityChanged(event => ...)` (since 0.4.0).
 * Each property is exposed by Rhino from its corresponding Java getter (`event.entity` / `event.getEntity()`).
 */
interface QualiaEntityChangedEvent {
  /** The entity whose value changed. */
  readonly entity: Entity;
  /** The quale's ID, as text. */
  readonly quale: string;
  /** The stored whole number before the write (the quale's default when none was stored). */
  readonly oldValue: number;
  /** The stored whole number after the write (the quale's default when none is stored now). */
  readonly newValue: number;
  /** Whether a non-default value was stored before the write. */
  readonly wasStored: boolean;
  /** Whether a non-default value is stored after the write. */
  readonly isStored: boolean;

  /** Java getter for {@link entity}. */
  getEntity(): Entity;
  /** Java getter for {@link quale}. */
  getQuale(): string;
  /** Java getter for {@link oldValue}. */
  getOldValue(): number;
  /** Java getter for {@link newValue}. */
  getNewValue(): number;
  /** Java getter for {@link wasStored}. */
  getWasStored(): boolean;
  /** Java getter for {@link isStored}. */
  getIsStored(): boolean;
}

// java: dev.acemagex.qualia.api.Quale
/**
 * A declared quale's definition, returned by `Qualia.quale(id)`. Immutable.
 */
interface QualiaQuale {
  /** Optional description from the quale file, for recipe viewers; empty when none was given. Since 0.8.0. */
  description(): JavaOptional<Component>;

  /** What a player's death does to this quale's value (`on_death`); `CLEAR` when omitted. Since 0.4.0. */
  onDeath(): QualiaDeathRule;

  /** The quale's ID as a `ResourceLocation`. */
  id(): ResourceLocation;

  /** The quale's {@link QualiaShape}. */
  shape(): QualiaShape;

  /** The stored whole number used when no value is stored (never stored itself). */
  defaultValue(): number;

  /** The kinds of carrier this quale may sit on. */
  carriers(): JavaSet<QualiaCarrier>;

  /** Returns `true` if this quale may sit on `carrier`. */
  carries(carrier: QualiaCarrier): boolean;

  /** Optional combine rule (present when required or configured). */
  combine(): JavaOptional<QualiaCombining>;

  /** The quale's display name component. */
  name(): Component;

  /** Optional name colour from the quale file (`Optional<TextColor>`: `.isPresent()`, `.orElse(null)`). */
  colour(): JavaOptional<TextColor>;

  /** Non-overlapping display bands in file order. */
  bands(): JavaList<QualiaBandRange>;

  /** Returns the band a stored whole number falls in, or empty (drawn plain). */
  band(stored: number): JavaOptional<QualiaBand>;

  /** A copy of the quale file's JSON object. */
  source(): JsonObject;
}

// java: dev.acemagex.qualia.api.Shape
/**
 * A quale's value shape, returned by `quale.shape()`.
 */
interface QualiaShape {
  /** The shape type's ID (such as `qualia:levels`, `qualia:percentage`, `qualia:number`, `qualia:labels`). */
  type(): ResourceLocation;

  /** The JSON settings this shape was read from. */
  settings(): JsonObject;

  /** Lowest stored whole number. */
  min(): number;

  /** Highest stored whole number. */
  max(): number;

  /** Whether stored values are ordered (higher is "more"). */
  ordered(): boolean;

  /** Converts a stored whole number to its numeric reading. */
  read(stored: number): number;

  /** Converts a number to a stored whole number (rounded down and landed), or empty if unsupported. */
  fromNumber(number: number): JavaOptionalInt;

  /** Converts a score (0 to 1) to a stored whole number (rounded down), or empty if unsupported. */
  fromScore(score: number): JavaOptionalInt;

  /** Lands a raw stored value into the shape's valid values (clamped to `min()..max()` by default). */
  land(stored: number): number;

  /** Names of combine rules accepted by this shape. */
  combines(): JavaSet<string>;

  /** Returns `true` if the named combine rule accepts a `min_share`. */
  allowsMinShare(rule: string): boolean;

  /**
   * Combines one or more portions under `combining` into a single landed stored value. A script array is accepted
   * as the Java `List<Portion>` (Rhino 2101.2.8's `Context.listOf` converts each element), and an object as a
   * `Portion` or a `Combining` (Rhino builds a Java record from an object's fields: `RecordTypeInfo.wrap`); checked on
   * the headless server, B-120.
   */
  combine(combining: QualiaCombining | { rule: string; minShare: number }, portions: JavaList<QualiaPortion> | QualiaPortionInput[]): number;

  /** Formats a stored value as a display `Component`. Java: `display(ResourceLocation, int)`. */
  display(quale: QualiaResourceId, stored: number): Component;

  /** Parses a written value (JSON, or a plain script value such as `'fair'` or `70`) onto the stored whole number. */
  parse(written: QualiaJsonInput): DataResult<number>;

  /** Converts a stored whole number back to its written JSON form. */
  written(stored: number): JsonElement;

  /** Ordered stored values offered by name (steps for `levels`, single labels for `labels`; empty for ranges). Since 0.9.0. */
  namedValues(): JavaList<number>;

  /** Unstyled summary text describing the shape's allowed values for info pages. Java: `summary(ResourceLocation)`. Since 0.9.0. */
  summary(quale: QualiaResourceId): Component;

  /** Names of tests offered by this shape (`at_least`, `at_most`, `exactly`, `has`, `lacks`, ...). */
  tests(): JavaSet<string>;

  /** Parses a named test and its written value (JSON or a plain script value) into a stored-value predicate. */
  test(name: string, written: QualiaJsonInput): DataResult<IntPredicate>;

  /** Names of write modes offered by this shape (`replace`, `add`, `remove`, ...). */
  writes(): JavaSet<string>;

  /** Parses a write mode and its written value (JSON or a plain script value) into a stored-value operator. */
  write(mode: string, written: QualiaJsonInput): DataResult<IntUnaryOperator>;
}

// java: dev.acemagex.qualia.api.Carrier
/**
 * One kind of carrier a quale can sit on (`ITEM`, `FLUID`, `GAS`, `ENTITY`).
 */
interface QualiaCarrier {
  /** The lowercase name data writes (`'item'`, `'fluid'`, `'gas'`, `'entity'`). */
  id(): string;
}

// java: dev.acemagex.qualia.api.Band
/**
 * One display band (`BAD`, `MIDDLE`, `GOOD`: red, yellow or green).
 */
interface QualiaBand {
  /** The lowercase name data writes (`'bad'`, `'middle'`, `'good'`). */
  id(): string;
}

// java: dev.acemagex.qualia.api.BandRange
/**
 * One stored-value range mapped to a {@link QualiaBand}.
 */
interface QualiaBandRange {
  /** Inclusive lower stored value. */
  from(): number;

  /** Inclusive upper stored value. */
  to(): number;

  /** The band for values in `from()..to()`. */
  band(): QualiaBand;

  /** Returns `true` if `stored` lies within `from()..to()`. */
  contains(stored: number): boolean;

  /** Returns `true` if this range shares any value with `other`. */
  overlaps(other: QualiaBandRange): boolean;
}

// java: dev.acemagex.qualia.api.Combining
/**
 * A quale's combine rule and optional minimum share percentage.
 */
interface QualiaCombining {
  /** Combine rule name (`'weighted'`, `'lowest'`, `'highest'`, `'union'`, `'shared'`, or a custom rule). */
  rule(): string;

  /** Minimum share whole percent (1 to 50), or 0 for none. */
  minShare(): number;

  /** Returns `true` when `minShare() > 0`. */
  hasShare(): boolean;
}

// java: dev.acemagex.qualia.api.DeathRule
/**
 * What happens to a player's quale value on death and respawn (since 0.4.0).
 */
interface QualiaDeathRule {
  /** Whether the stored value is copied onto the respawned player. */
  keep(): boolean;

  /** Optional Heddle outcome JSON run once on the respawned player after copying. */
  then(): JavaOptional<JsonElement>;
}

// java: dev.acemagex.qualia.api.Portion
/**
 * One portion handed to `Shape.combine`: a stored value and its non-negative amount.
 */
interface QualiaPortion {
  /** The stored whole number. */
  value(): number;

  /** The amount (items, millibuckets, gas units, or 1 per unit). */
  amount(): number;
}

// ---------------------------------------------------------------------------
// Global bindings (guard with `typeof Qualia !== 'undefined'`)
// ---------------------------------------------------------------------------

/**
 * Qualia's global script binding:
 * - **Server scripts** receive {@link QualiaServerBinding} (full read/write/carry/breeding/spawning/effects/ingredient API; no `recoloured`).
 * - **Startup and client scripts** (since 0.6.0) receive the smaller read-only {@link QualiaReadBinding}
 *   (`read`, `written`, `isStored`, `test`, and `recoloured`; never throws).
 *
 * Declared as an intersection so one shared `jsconfig.json` across `server_scripts`, `startup_scripts`
 * and `client_scripts` type-checks all three folders without false errors; check each member's doc comment
 * for which script type provides it.
 */
declare const Qualia: QualiaServerBinding & QualiaReadBinding;

/**
 * Qualia's KubeJS event group (**server scripts only**, since 0.4.0): `entityChanged`.
 */
declare const QualiaEvents: QualiaEventsGroup;
