// The shapes of the app's data files (public/data/), shared by the build
// script (scripts/build-data.ts, run by Node's type stripping) and the app.
// Each file is validated against these when written and again when loaded.
import { z } from 'zod'

/** One thing a recipe slot can hold. Tags stay tags; the app expands them. */
export const RefKind = z.enum(['item', 'tag', 'fluid', 'fluid_tag', 'block', 'block_tag', 'other'])
export type RefKind = z.infer<typeof RefKind>

export const Ref = z.object({
  kind: RefKind,
  id: z.string(),
})
export type Ref = z.infer<typeof Ref>

/** A recipe input or output: alternatives for one slot, with its quantity. */
export const Slot = z.object({
  alts: z.array(Ref),
  count: z.number().optional(),
  amount: z.number().optional(),
  chance: z.number().optional(),
  note: z.string().optional(),
})
export type Slot = z.infer<typeof Slot>

export const Recipe = z.object({
  id: z.string(),
  /** The recipe type (what machine runs it), e.g. minecraft:crafting. */
  type: z.string(),
  /** The serializer, as written in the recipe's own JSON `type` field. */
  serializer: z.string(),
  inputs: z.array(Slot),
  outputs: z.array(Slot),
  /** Processing time in ticks, when the recipe states one. */
  time: z.number().optional(),
  /** Which adapter read it: a named one, or the generic fallback. */
  adapter: z.string(),
  extras: z.record(z.string(), z.unknown()),
  inScope: z.boolean(),
})
export type Recipe = z.infer<typeof Recipe>

export const RecipeTypeInfo = z.object({
  id: z.string(),
  mod: z.string(),
  count: z.number(),
  inScope: z.number(),
  serializers: z.array(z.string()),
  adapters: z.record(z.string(), z.number()),
})
export type RecipeTypeInfo = z.infer<typeof RecipeTypeInfo>

/** A mod's concept in the knowledge base (knowledge/mods/<file>), as its frontmatter says. */
export const ModConcept = z.object({
  /** File name under knowledge/mods/. */
  file: z.string(),
  description: z.string(),
  status: z.string(),
  /** The smallest test pack it belongs in: light, test or full. */
  testpack: z.string().optional(),
  tags: z.array(z.string()),
})
export type ModConcept = z.infer<typeof ModConcept>

/**
 * content: registers items or blocks in its namespace; functional: none;
 * variants: registers other mods' variants under its own namespace (scope.json5, mods.variants).
 */
export const ModKind = z.enum(['content', 'functional', 'variants'])
export type ModKind = z.infer<typeof ModKind>

export const ModInfo = z.object({
  id: z.string(),
  name: z.string(),
  version: z.string(),
  enabled: z.boolean(),
  /** Every mod ID its jar declares; the mods tab lists the jar under the first. */
  ids: z.array(z.string()),
  kind: ModKind,
  /** Items in its namespace, blocks without an item, and how many of both appear in an in-scope recipe. */
  items: z.number().int().nonnegative(),
  blocks: z.number().int().nonnegative(),
  inScope: z.number().int().nonnegative(),
  concept: ModConcept.optional(),
})
export type ModInfo = z.infer<typeof ModInfo>

/** One block or item a mod registers (public/data/mods/<namespace>.json, loaded when the mod is opened). */
export const ModEntry = z.object({
  /** `item`, or `block` for a block without an item. */
  kind: z.enum(['item', 'block']),
  id: z.string(),
  name: z.string().optional(),
  icon: z.string().optional(),
  inScope: z.boolean().optional(),
})
export type ModEntry = z.infer<typeof ModEntry>
export const ModEntriesFile = z.array(ModEntry)

export const Meta = z.object({
  exportedAt: z.string(),
  builtAt: z.string(),
  counts: z.record(z.string(), z.number()),
  scope: z.object({
    roots: z.array(z.string()),
    alwaysNamespaces: z.array(z.string()),
    excludedNamespaces: z.array(z.string()),
    excludedTypes: z.array(z.string()),
    variantMods: z.array(z.string()),
  }),
  warnings: z.array(z.string()),
})
export type Meta = z.infer<typeof Meta>

export const RecipesFile = z.array(Recipe)
export const TypesFile = z.array(RecipeTypeInfo)
export const ModsFile = z.record(z.string(), ModInfo)
/** Display names by key: `item:<id>`, `fluid:<id>`, `tag:<id>`. */
export const NamesFile = z.record(z.string(), z.string())
/** Tag members by tag key: `item:<tag>` or `fluid:<tag>`. */
export const TagsFile = z.record(z.string(), z.array(z.string()))
/** Icons by key (`item:<id>`, `fluid:<id>`): an Icon Exporter file name (under /icons/), or texture layers (`textures/<ns>/<path>.png`, joined by `+`, under /data/). */
export const IconsFile = z.record(z.string(), z.string())

// --- Biomes (biomes.json) ------------------------------------------------------------

/** One base spawn entry: the biome's own list after NeoForge biome modifiers (In Control's runtime rules are not in it). */
export const Spawn = z.object({ mob: z.string(), weight: z.number(), min: z.number(), max: z.number() })
export type Spawn = z.infer<typeof Spawn>

/** A natural material: an ore, scattered ore or disk feature the biome generates, with its placement as text. */
export const Material = z.object({
  /** The placed feature's ID. */
  feature: z.string(),
  kind: z.enum(['ore', 'scattered_ore', 'disk']),
  /** Blocks it places (block IDs; their items share them). */
  blocks: z.array(z.string()),
  /** e.g. "Y 40 to 64, uniform"; absent when the placement has no height range. */
  heights: z.string().optional(),
  /** e.g. "12 per chunk", "1 in 7 chunks". */
  frequency: z.string().optional(),
})
export type Material = z.infer<typeof Material>

export const Biome = z.object({
  id: z.string(),
  name: z.string().optional(),
  /** Dimensions whose biome source can place it; empty: registered but generated nowhere. */
  dims: z.array(z.string()),
  tags: z.array(z.string()),
  /** From the biome's definition: its temperature, downfall and whether it has rain or snow at all (src/shared/biome-conditions.ts). */
  climate: z.object({ temperature: z.number(), downfall: z.number(), rain: z.boolean() }).optional(),
  /** Spawns by mob category (monster, creature, …). */
  spawns: z.record(z.string(), z.array(Spawn)),
  materials: z.array(Material),
  /** Ore Excavation veins that can generate here (their recipe IDs). */
  veins: z.array(z.string()),
  /** Its picture: a shot's file name, served at /biome-shots/ (src/shared/biome-shots.ts). */
  image: z.string().optional(),
  /** The circle of it the bubble shows: its centre as fractions of the width and height (src/shared/biome-shots.ts, Crop), and the image's width / height. */
  imageCrop: z.object({ x: z.number(), y: z.number(), aspect: z.number() }).optional(),
  /** The author picked "disable" for it in biome-picks.json (decision 0012). If `dims` is not empty too, the pick isn't applied yet. */
  disabled: z.boolean().optional(),
})
export type Biome = z.infer<typeof Biome>

/** An item a mob drops: its loot table's item and tag entries, flattened. */
export const Drop = z.object({
  kind: z.enum(['item', 'tag']),
  id: z.string(),
  /** e.g. "0-2"; absent: one. */
  count: z.string().optional(),
  /** 0 to 1, when a random-chance condition guards it. */
  chance: z.number().optional(),
})
export type Drop = z.infer<typeof Drop>

export const Mob = z.object({ id: z.string(), name: z.string().optional(), category: z.string(), drops: z.array(Drop) })
export type Mob = z.infer<typeof Mob>

/** A Create Ore Excavation vein (a `createoreexcavation:vein` recipe) and what drilling or extracting it gives. */
export const Vein = z.object({
  id: z.string(),
  name: z.string().optional(),
  icon: z.string().optional(),
  outputs: z.array(Ref),
  /** The biome tag or biome it is limited to, and the one it is kept out of. */
  whitelist: z.array(z.string()),
  blacklist: z.array(z.string()),
  finite: z.string().optional(),
})
export type Vein = z.infer<typeof Vein>

export const BiomesFile = z.object({ biomes: z.array(Biome), mobs: z.record(z.string(), Mob), veins: z.array(Vein) })
export type BiomesFile = z.infer<typeof BiomesFile>

/** One link's result count: [with everything, in scope]. */
export const LinkCount = z.tuple([z.number().int().nonnegative(), z.number().int().nonnegative()])
export type LinkCount = z.infer<typeof LinkCount>
/**
 * The cross-link index: for each global key (src/shared/keys.ts), where it
 * appears, as counts by link name (scripts/lib/links.ts lists them). Links
 * with no result are left out.
 */
export const LinksFile = z.record(z.string(), z.record(z.string(), LinkCount))
export type LinksFile = z.infer<typeof LinksFile>

/** The data files, by name, with their schemas. */
export const DATA_FILES = {
  meta: Meta,
  recipes: RecipesFile,
  types: TypesFile,
  mods: ModsFile,
  names: NamesFile,
  tags: TagsFile,
  icons: IconsFile,
  links: LinksFile,
  biomes: BiomesFile,
} as const
export type DataFiles = { [K in keyof typeof DATA_FILES]: z.infer<(typeof DATA_FILES)[K]> }
