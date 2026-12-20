// Biome shots (B-024): candidate screenshots of each biome, taken in game by
// minecraft/kubejs/server_scripts/zz_biome_shots.js (with its client half),
// and the author's picks. Shared by the dev server (vite.config.ts serves the
// images at /biome-shots/ and reads and writes the picks), the data build
// (scripts/lib/biomes.ts sets each biome's `image`) and the review page.
import { z } from 'zod'

/** Every shot's file name starts with this; the files sit in minecraft/screenshots/. */
export const SHOT_PREFIX = 'fae-biome__'

/** The file a manual screenshot of a biome goes in (for biomes flagged "manual"). */
export const manualFile = (biome: string) => `${SHOT_PREFIX}${biome.replace(':', '__').replaceAll('/', '-')}__manual.png`

/** A shot name the server may serve: the prefix, then no path separators. */
export const isShotFile = (name: string) => name.startsWith(SHOT_PREFIX) && name.endsWith('.png') && !/[\\/]|\.\./.test(name)

export const Shot = z.object({
  n: z.number(),
  file: z.string(),
  /** Which of the biome's spots (1 or 2; 1 to 3 in a reshoot, 1 or 2 far apart in a far run) it was taken at. */
  spot: z.number(),
  mode: z.enum(['surface', 'ocean', 'cave']),
  x: z.number(),
  eye: z.number(),
  z: z.number(),
  yaw: z.number(),
  pitch: z.number(),
  /** Captured (false: the run moved on without it). */
  ok: z.boolean(),
  /** 'yes', or 'timeout' when the view was still rendering. */
  rendered: z.string().optional(),
})
export type Shot = z.infer<typeof Shot>

/** The run log the game writes to minecraft/local/visualizer/biome-shots.json. */
export const ShotsLog = z.object({
  updatedAt: z.string().optional(),
  biomes: z.record(
    z.string(),
    z.object({
      dim: z.string().optional(),
      /** done; notfound (no spot within 6400 blocks); noshots (no open view); pending (to shoot). */
      status: z.string(),
      /** Places found by /biome shots surface: set on every biome it searched. */
      surface: z.number().optional(),
      shots: z.array(Shot),
      notes: z.array(z.string()),
    }),
  ),
})
export type ShotsLog = z.infer<typeof ShotsLog>

/** The ring's diameter on the review page, as a fraction of the image height. */
export const RING = 0.75

/**
 * The part of a shot a bubble shows: the circle of diameter RING x the image
 * height, centred at (x, y), both fractions of the image's width and height.
 */
export const Crop = z.object({ x: z.number().min(0).max(1), y: z.number().min(0).max(1) })
export type Crop = z.infer<typeof Crop>

/**
 * Where to draw an image of the given width / height so that its crop circle
 * fills the circle of radius r centred at (cx, cy).
 */
export function cropBox(crop: Crop, aspect: number, cx: number, cy: number, r: number) {
  const height = (2 * r) / RING
  const width = height * aspect
  return { x: cx - crop.x * width, y: cy - crop.y * height, width, height }
}

/** A biome's pick: "manual" (flagged for a screenshot taken by hand), "disable" (to be turned off in the worldgen, so no picture) or a shot with its crop. */
export const Pick = z.union([z.literal('manual'), z.literal('disable'), z.object({ file: z.string(), crop: Crop })])
export type Pick = z.infer<typeof Pick>

/** visualizer/biome-picks.json (in git): biome ID -> its pick. */
export const Picks = z.record(z.string(), Pick)
export type Picks = z.infer<typeof Picks>

/** The file a pick shows (the manual screenshot for "manual", none for "disable"). */
export const pickFile = (biome: string, pick: Pick) => (pick === 'disable' ? undefined : pick === 'manual' ? manualFile(biome) : pick.file)

/** What GET /__biome-shots returns to the review page. */
export interface ShotsState {
  log: ShotsLog | null
  picks: Picks
  /** biome-picks.json exists but can't be read: nothing may be saved over it. */
  picksBroken: boolean
  /** Biomes whose manual screenshot file exists. */
  manual: string[]
}
