// The mob catalogue (B-042): public/data/mobs.json, built by scripts/lib/mobs.ts
// from the dump mod's output (tools/mob-dump/, minecraft/local/visualizer/mobs/),
// the export's entities, biomes and loot, and the GeckoLib files in the jars.
// Loaded by the Mobs tab only, so the other tabs never wait for it.
import { z } from 'zod'
import { Drop } from './data.ts'

/** Where a mob spawns naturally: one biome spawner entry. */
export const MobSpawn = z.object({
  biome: z.string(),
  /** The biome's dimensions (empty: registered but generated nowhere). */
  dims: z.array(z.string()),
  /** The spawn category the biome lists it under (monster, creature, ...). */
  group: z.string(),
  weight: z.number(),
  min: z.number(),
  max: z.number(),
  /** The author picked this biome for disabling (decision 0012). */
  disabled: z.boolean().optional(),
})
export type MobSpawn = z.infer<typeof MobSpawn>

/**
 * An animated texture (it has a `.mcmeta`): frames stacked top to bottom, and the model's UVs cover the first.
 * Sizes from the `.mcmeta`; absent ones default to a square of the image's smaller side, as in the game.
 */
export const TextureFrame = z.object({ width: z.number().optional(), height: z.number().optional() })
export type TextureFrame = z.infer<typeof TextureFrame>

/** A captured mesh: `/data/mobs/bin/<file>` holds UVs, colours and per-frame positions (format MOB1). */
export const MobMesh = z.object({
  kind: z.literal('mesh'),
  file: z.string(),
  vertexCount: z.number().int(),
  /** Runs of vertices sharing one texture and render type, in order. */
  groups: z.array(
    z.object({
      /** Served path under /data/mobs/textures/, or absent when it has none or wasn't found. */
      texture: z.string().optional(),
      /** The texture's resource location as the game named it. */
      textureId: z.string().optional(),
      textureFrame: TextureFrame.optional(),
      renderType: z.string(),
      /** The draw mode (QUADS for models; TRIANGLES, LINES and others are drawn or skipped by the viewer). */
      mode: z.string().optional(),
      start: z.number().int(),
      count: z.number().int(),
    }),
  ),
  /** Frames per clip, in file order. */
  clips: z.array(z.object({ name: z.string(), frames: z.number().int() })),
})
export type MobMesh = z.infer<typeof MobMesh>

/** A GeckoLib model: its own geo and animation files, served under /data/mobs/geo/. */
export const MobGeo = z.object({
  kind: z.literal('geckolib'),
  geo: z.string(),
  animation: z.string().optional(),
  texture: z.string().optional(),
  textureId: z.string().optional(),
  textureFrame: TextureFrame.optional(),
  /** The captured mesh, used if the geo file fails to load. */
  fallback: MobMesh.optional(),
})
export type MobGeo = z.infer<typeof MobGeo>

export const MobModel = z.discriminatedUnion('kind', [MobMesh, MobGeo, z.object({ kind: z.literal('none'), reason: z.string() })])
export type MobModel = z.infer<typeof MobModel>

export const MobEntry = z.object({
  id: z.string(),
  name: z.string(),
  /** The namespace's mod name from modlist.csv. */
  mod: z.string(),
  category: z.string(),
  /** Mob, Enemy, Animal, WaterAnimal, FlyingMob, fire immune, boss... from the dump. */
  flags: z.array(z.string()),
  /** Base attribute values the type has (max_health, armor, attack_damage, movement_speed...). */
  stats: z.record(z.string(), z.number()),
  size: z.object({ width: z.number(), height: z.number() }),
  spawns: z.array(MobSpawn),
  drops: z.array(Drop),
  /** The renderer's class, for telling model systems apart. */
  renderer: z.string().optional(),
  model: MobModel,
})
export type MobEntry = z.infer<typeof MobEntry>

export const MobsFile = z.object({
  builtAt: z.string(),
  /** When the dump ran in game (its index.json). */
  dumpedAt: z.string().optional(),
  mobs: z.array(MobEntry),
  warnings: z.array(z.string()),
})
export type MobsFile = z.infer<typeof MobsFile>
