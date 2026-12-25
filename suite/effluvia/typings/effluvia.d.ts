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
  /**
   * Puts gas at a cell, and what does not fit into the cell ahead of it, then its four sides. Returns the layers that went
   * in. Throws if Effluvia runs no gas of this id. Called while a block is told that gas beside it moved, it finds the cells
   * of that move closed: fewer layers go in, or none.
   */
  add(level: ServerLevel, pos: BlockPos, gas: string, layers: number): number;
  /** Takes up to so many layers out of a cell and returns how many it took: none from a cell whose gas is just being moved. */
  take(level: ServerLevel, pos: BlockPos, layers: number): number;
}

/** Effluvia's object (**server scripts only**). Absent if Effluvia is not installed. */
declare const Effluvia: EffluviaServerBinding;
