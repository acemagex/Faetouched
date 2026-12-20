// TypeScript declarations for Stint 0.1.0's KubeJS script surface (Minecraft 1.21.1, NeoForge, KubeJS 2101.7).
// Standalone file: no imports from ProbeJS or other generated typings.
// Also inside the Stint jar, at META-INF/stint/typings/stint.d.ts, byte for byte this file (since B-161); reference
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
}

/** Minimal Minecraft `Level`. */
interface Level {}

/** Minimal Minecraft `ServerLevel`. */
interface ServerLevel extends Level {}

/** Minimal Minecraft `BlockPos`. */
interface BlockPos {}

/** Minimal Minecraft `Entity`. */
interface Entity {}

/** Minimal Minecraft `Player` (a server player in server scripts). */
interface Player extends Entity {}

// ---------------------------------------------------------------------------
// Stint's own shapes
// ---------------------------------------------------------------------------

/** A target's identity key, as text: `"heddle:block_blob|minecraft:overworld|b:1,2,3"`. */
type StintTargetKey = string;

/** A step's state (a fixed list). */
type StintStepState = 'PENDING' | 'PASSED' | 'FAILED' | 'SKIPPED';

/** Why a step resolved (a fixed list). */
type StintStepReason = 'PASSED' | 'FAILED' | 'SKIPPED' | 'LEFT' | 'DEADLINE_PASSED' | 'COMPLETED_BY_COMMAND';

/** Why a stint ended (a fixed list; no player can end one). */
type StintEndReason = 'COMPLETED' | 'FAILED' | 'TARGET_GONE' | 'RESET_BY_COMMAND';

/** A record's drawn numbers, by name (Java: an unmodifiable `Map<String, Double>`). */
type StintNumbers = { [name: string]: number };

// java: dev.acemagex.stint.compat.kubejs.StintScript$Record
/** A record, read only: a snapshot taken when it was handed out. */
interface StintRecord {
  /** The target's identity key. */
  readonly target: StintTargetKey;
  /** The target file it was made from. */
  readonly file: string;
  /** The sequence it plays; null when released. */
  readonly sequence: string | null;
  readonly numbers: StintNumbers;
  readonly memberCount: number;
  readonly holderCount: number;
  readonly inputCount: number;
  /** Each step as "id STATE", with ":score" when scored, in order. */
  readonly steps: JavaList<string>;
  /** The world's game time when it began. */
  readonly begun: number;

  getTarget(): StintTargetKey;
  getFile(): string;
  getSequence(): string | null;
  /** Reset by an operator: only its target, file and numbers are kept. */
  isReleased(): boolean;
  getNumbers(): StintNumbers;
  getMemberCount(): number;
  getHolderCount(): number;
  getInputCount(): number;
  getSteps(): JavaList<string>;
  getBegun(): number;
  /** A step's state, or null for no such step. */
  stepState(id: string): StintStepState | null;
  /** A time-gated step's deadline in game time, or -1. */
  stepDeadline(id: string): number;
}

// java: dev.acemagex.stint.compat.kubejs.StintScript
/**
 * The global `Stint` object in **server scripts**: read-only records. Scripts never change one; records change only
 * through a step type, a live mechanic, Stint's clean-up or a command.
 */
interface StintServerBinding {
  /** The record a blob's member or a position inside a zone belongs to, or null. */
  recordAt(level: Level, pos: BlockPos): StintRecord | null;
  /** The record of an entity target, or null. */
  recordOf(entity: Entity): StintRecord | null;
  /** The record by its target's identity key, or null. */
  byKey(level: Level, identityKey: StintTargetKey): StintRecord | null;
  /** How many records the world holds. */
  count(level: Level): number;
}

// java: dev.acemagex.stint.compat.kubejs.StintKubeEvents
/** The global `StintEvents` event group in **server scripts**. Absent if Stint is not installed. Every event is a notice: there is no cancel. */
interface StintEventsGroup {
  /** A stint began on a target. */
  begun(handler: (event: StintEvent) => void): void;
  /** A step resolved (passed, failed or skipped). */
  stepResolved(handler: (event: StintEvent) => void): void;
  /** A stint completed. */
  completed(handler: (event: StintEvent) => void): void;
  /** A stint failed (its data's failure, or its held zone disturbed). */
  failed(handler: (event: StintEvent) => void): void;
  /** A stint ended, for any reason. */
  ended(handler: (event: StintEvent) => void): void;
}

// java: dev.acemagex.stint.compat.kubejs.StintKubeEvent
/** Handed to every `StintEvents` handler. */
interface StintEvent {
  /** The player who acted, or null. */
  readonly player: Player | null;
  /** The record as it stood. */
  readonly record: StintRecord;
  readonly target: StintTargetKey;
  /** stepResolved: the step's ID; otherwise null. */
  readonly step: string | null;
  /** stepResolved: the step's state; otherwise null. */
  readonly state: StintStepState | null;
  /** stepResolved: a step reason; completed, failed, ended: an end reason; begun: null. */
  readonly reason: StintStepReason | StintEndReason | null;
  /** A failure's reason as text; otherwise null. */
  readonly detail: string | null;

  getPlayer(): Player | null;
  getRecord(): StintRecord;
  getTarget(): StintTargetKey;
  getStep(): string | null;
  getState(): StintStepState | null;
  getReason(): StintStepReason | StintEndReason | null;
  getDetail(): string | null;
}

/** Stint's read-only object (**server scripts only**). */
declare const Stint: StintServerBinding;

/** Stint's KubeJS event group (**server scripts only**): `begun`, `stepResolved`, `completed`, `failed`, `ended`. */
declare const StintEvents: StintEventsGroup;
