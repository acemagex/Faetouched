// TypeScript declarations for Effluvia 0.0.1's KubeJS script surface (Minecraft 1.21.1, NeoForge, KubeJS 2101.7).
// Standalone file: no imports from ProbeJS or other generated typings.
// Also inside the Effluvia jar, at META-INF/effluvia/typings/effluvia.d.ts, byte for byte this file.

/** Minimal Minecraft `Level`. */
interface Level {}

/** Minimal Minecraft `ServerLevel`. */
interface ServerLevel extends Level {}

/** Minimal Minecraft `BlockPos`. */
interface BlockPos {}

// java: dev.acemagex.effluvia.compat.kubejs.EffluviaScript
/** The global `Effluvia` object in **server scripts**: the gas in the world, by the id of its data file. */
interface EffluviaServerBinding {
  /** The gas in a cell, or null for none. A chunk that does not tick has none. */
  gasAt(level: ServerLevel, pos: BlockPos): string | null;
  /** The layers of gas in a cell, 0 to 8. */
  layersAt(level: ServerLevel, pos: BlockPos): number;
  /** What a cell is to gas: air, a gas, something gas passes straight through, or blocked. A collector is blocked, and so is a chunk that does not tick. */
  cellAt(level: ServerLevel, pos: BlockPos): "open" | "gas" | "through" | "blocked";
  /**
   * The layers of a gas that fit into exactly this cell now: none beside another gas. What a collector would take is not
   * counted. Throws if Effluvia runs no gas of this id.
   */
  roomAt(level: ServerLevel, pos: BlockPos, gas: string): number;
  /**
   * Puts gas at a cell, and what does not fit into the cell ahead of it, then its four sides. Returns the layers that went
   * in. Throws if Effluvia runs no gas of this id. Called while a block is told that gas beside it moved, it finds the cells
   * of that move closed: fewer layers go in, or none.
   */
  add(level: ServerLevel, pos: BlockPos, gas: string, layers: number): number;
  /** Takes up to so many layers out of a cell and returns how many it took: none from a cell whose gas is just being moved. */
  take(level: ServerLevel, pos: BlockPos, layers: number): number;
  /**
   * Moves up to so many layers out of one cell into exactly another, with the value they carry, and returns how many went.
   * The two need not touch. Nothing spills, and two gases never trade places. If a collector stands at `to`, the gas goes into
   * its tank, as far as its filter and the tank let it.
   */
  move(level: ServerLevel, from: BlockPos, to: BlockPos, layers: number): number;
  /**
   * Keeps the gas in a cell from moving by itself for so many ticks, as in the current of a fan. It still reacts. Of several
   * holds the one that ends last counts; then the gas goes on by itself. Holds are not saved with the world.
   */
  hold(level: ServerLevel, pos: BlockPos, ticks: number): void;
  /** Ends every hold on a cell at once, and lets its gas go on. */
  release(level: ServerLevel, pos: BlockPos): void;
  /** The id of the gas that a tank holds as this fluid, or null if Effluvia runs none. */
  gasOf(fluid: string): string | null;
  /** Whether a gas rises; if not, it sinks. Throws if Effluvia runs no gas of this id. */
  rises(gas: string): boolean;
}

/** Effluvia's object (**server scripts only**). Absent if Effluvia is not installed. */
declare const Effluvia: EffluviaServerBinding;
