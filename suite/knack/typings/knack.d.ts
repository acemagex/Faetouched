// TypeScript declarations for Knack 0.1.0's KubeJS script surface (Minecraft 1.21.1, NeoForge, KubeJS 2101.7).
// Standalone file: no imports from ProbeJS or other generated typings.
// Also inside the Knack jar, at META-INF/knack/typings/knack.d.ts, byte for byte this file (since B-161); reference
// it from your pack's jsconfig.json (see docs/typings.md).

// ---------------------------------------------------------------------------
// Minimal opaque vanilla, Mojang and Java shapes.
// A pack using ProbeJS (or another full typings generator) may delete this
// section and rely on those generated declarations instead.
// ---------------------------------------------------------------------------

/** Minimal Java `java.util.List<T>`. */
interface JavaList<T> {
  size(): number;
  get(index: number): T;
  isEmpty(): boolean;
  contains(value: T): boolean;
  [index: number]: T;
  /** Rhino's list wrapper also gives scripts the array methods (KubeJS 2101.7). */
  readonly length: number;
  find(fn: (value: T) => boolean): T | undefined;
  filter(fn: (value: T) => boolean): T[];
  forEach(fn: (value: T) => void): void;
}

/** Minimal Minecraft `Entity`. */
interface Entity {}

/** Minimal Minecraft `Player` (a server player in server scripts). */
interface Player extends Entity {}

/** Minimal Minecraft `ItemStack`. */
interface ItemStack {}

/** Minimal Minecraft text `Component`. */
interface Component {}

// ---------------------------------------------------------------------------
// Knack's own shapes
// ---------------------------------------------------------------------------

/** A knack's ID, as text: `"mypack:surge"`. */
type KnackId = string;

/** Why a run ended (a fixed list). */
type KnackEndReason = 'ACTIVATED_AGAIN' | 'RAN_OUT' | 'DEATH' | 'RELOAD' | 'GAME_MODE' | 'OUTRANKED' | 'STOPPED' | 'GONE';

/** One slot of a stack's tool type, or a stored knack whose slot is gone (then without kind and source). */
type KnackSlotInfo = {
  slot: string;
  kind?: 'active' | 'passive';
  source?: 'innate' | 'conferred' | 'derived';
  /** null for an empty slot. */
  knack: KnackId | null;
  /** false for a stored, inactive knack. */
  active: boolean;
  fixed: boolean;
};

/** One of a player's runs. */
type KnackRunInfo = {
  knack: KnackId;
  paused: boolean;
  /** -1 for a run with no end. */
  ticksLeft: number;
};

// java: dev.acemagex.knack.compat.kubejs.KnackScript
/**
 * The global `Knack` object in **server scripts**: read-only. Change knacks through Heddle's binding running
 * `knack:grant`, `knack:remove` or `knack:swap`.
 */
interface KnackServerBinding {
  /** The loaded knack IDs. */
  knacks(): JavaList<string>;
  /** The knack's name, or null for a knack that is not loaded. */
  name(id: KnackId): Component | null;
  /** The stack's tool type ID, or null. */
  toolType(stack: ItemStack): string | null;
  /** One object per slot of the stack's tool type, then stored knacks whose slot is gone. */
  slots(stack: ItemStack): JavaList<KnackSlotInfo>;
  /** The knack IDs a conferred slot may hold, in cycling order. */
  allowed(stack: ItemStack, slot: string): JavaList<string>;
  /** Whether the stack carries the knack in effect. */
  carries(stack: ItemStack, id: KnackId): boolean;
  /** The player's runs. */
  running(player: Player): JavaList<KnackRunInfo>;
  /** Ticks left of the player's cooldown of the knack, 0 when none. */
  cooldown(player: Player, id: KnackId): number;
  /** The knack's behaviour's charge for the player (the quantity `knack:charge`). */
  charge(player: Player, id: KnackId): number;
}

// java: dev.acemagex.knack.compat.kubejs.KnackKubeEvents
/** The global `KnackEvents` event group in **server scripts**. Absent if Knack is not installed. */
interface KnackEventsGroup {
  /** An activation acted, with or without a run. A notice: there is no cancel. */
  activated(handler: (event: KnackActivatedEvent) => void): void;
  /** A run ended. */
  ended(handler: (event: KnackEndedEvent) => void): void;
}

// java: dev.acemagex.knack.compat.kubejs.ActivatedKubeEvent
/** Handed to `KnackEvents.activated(event => ...)`. */
interface KnackActivatedEvent {
  readonly player: Player;
  /** The knack's ID. */
  readonly knack: KnackId;
  /** The main-hand stack, as it was. */
  readonly stack: ItemStack;
  readonly slot: string;

  getPlayer(): Player;
  getKnack(): KnackId;
  getStack(): ItemStack;
  getSlot(): string;
}

// java: dev.acemagex.knack.compat.kubejs.EndedKubeEvent
/** Handed to `KnackEvents.ended(event => ...)`. */
interface KnackEndedEvent {
  readonly player: Player;
  /** The knack's ID. */
  readonly knack: KnackId;
  readonly reason: KnackEndReason;

  getPlayer(): Player;
  getKnack(): KnackId;
  getReason(): KnackEndReason;
}

/** Knack's read-only object (**server scripts only**). */
declare const Knack: KnackServerBinding;

/** Knack's KubeJS event group (**server scripts only**): `activated`, `ended`. */
declare const KnackEvents: KnackEventsGroup;
