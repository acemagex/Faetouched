// The cross-link index (links.json): for each global key, where it appears,
// as counts by link name. Each contributor adds one family of links; the
// biomes tab adds biomeRefs.
//
// Link names, by key kind (the app's src/lib/links.ts reads them):
//   item, fluid, block, tags:  made, used, viaTag, any (the union), tags, members
//   type:                      recipes
//   mod:                       recipes (recipes in its namespace), items (items and blocks in it)
//   item, block, fluid, mob:   biomes (biomes it occurs in: material, drop, vein; spawns, for a mob)
//   biome:                     spawns, materials, self (1; in scope when a dimension generates it or the author disabled it)
import type { BiomesFile, LinkCount, LinksFile, Recipe } from '../../src/shared/data.ts'
import { inScope, type BiomeIndex } from '../../src/shared/biome-index.ts'
import { isRefKey, isTagKey, memberKeys, modKey, typeKey } from '../../src/shared/keys.ts'
import { MATCH, onlyViaTag, recipesContaining, type RecipeIndex } from '../../src/shared/recipe-index.ts'

export interface LinkContext {
  recipes: readonly Recipe[]
  tags: Readonly<Record<string, string[]>>
  ix: RecipeIndex
  /** Items and blocks in each mod's namespace: [all, in scope]. */
  modCounts: ReadonlyMap<string, [number, number]>
  biomes: BiomesFile
  biomeIx: BiomeIndex
}

/** One count: [key, link name, with everything, in scope]. */
export type LinkRow = [key: string, link: string, all: number, inScope: number]
export type Contributor = (ctx: LinkContext) => Iterable<LinkRow>

/** Where items, fluids and tags appear in recipes, and their tags and members. */
function* recipeRefs({ tags, ix }: LinkContext): Iterable<LinkRow> {
  const keys = new Set([...ix.makers.keys(), ...ix.users.keys(), ...ix.tagsOf.keys(), ...Object.keys(tags)].filter(isRefKey))
  for (const key of keys) {
    const n = { made: [0, 0], used: [0, 0], viaTag: [0, 0], any: [0, 0] }
    for (const [r, flags] of recipesContaining(ix, key)) {
      const add = (c: number[]) => {
        c[0]++
        if (r.inScope) c[1]++
      }
      add(n.any)
      if (flags & MATCH.made) add(n.made)
      if (flags & MATCH.used) add(n.used)
      if (onlyViaTag(flags)) add(n.viaTag)
    }
    for (const [link, [all, inScope]] of Object.entries(n)) yield [key, link, all, inScope]
    const t = ix.tagsOf.get(key)?.length ?? 0
    yield [key, 'tags', t, t]
    if (isTagKey(key)) {
      const m = memberKeys(tags, key).length
      yield [key, 'members', m, m]
    }
  }
}

/** Recipes per recipe type and per mod (the recipe ID's namespace). */
function* recipeOwners({ recipes }: LinkContext): Iterable<LinkRow> {
  for (const r of recipes) {
    const s = r.inScope ? 1 : 0
    yield [typeKey(r.type), 'recipes', 1, s]
    yield [modKey(r.id.includes(':') ? r.id.slice(0, r.id.indexOf(':')) : 'minecraft'), 'recipes', 1, s]
  }
}

/** The items and blocks each mod registers (the mods tab's grid). */
function* modContents({ modCounts }: LinkContext): Iterable<LinkRow> {
  for (const [mod, [all, inScope]] of modCounts) yield [modKey(mod), 'items', all, inScope]
}

/**
 * Where items, blocks and mobs occur in biomes (src/shared/biome-index.ts):
 * "in scope" is a biome some dimension generates, or one the author disabled
 * (`inScope`: the tab always shows those). A biome's own spawn and
 * material counts, for its menu.
 */
function* biomeRefs({ biomes, biomeIx }: LinkContext): Iterable<LinkRow> {
  for (const [key, found] of biomeIx.byKey) {
    if (key.startsWith('biome:')) continue
    const all = found.size
    yield [key, 'biomes', all, [...found.keys()].filter(inScope).length]
  }
  for (const b of biomes.biomes) {
    const s = inScope(b) ? 1 : 0
    const spawns = Object.values(b.spawns).reduce((n, l) => n + l.length, 0)
    yield ['biome:' + b.id, 'spawns', spawns, spawns * s]
    yield ['biome:' + b.id, 'materials', b.materials.length, b.materials.length * s]
    yield ['biome:' + b.id, 'self', 1, s]
  }
}

export const CONTRIBUTORS: Contributor[] = [recipeRefs, recipeOwners, modContents, biomeRefs]

/** Sums every contributor's rows; links with no result are left out. */
export function buildLinks(ctx: LinkContext): LinksFile {
  const out: LinksFile = {}
  for (const contribute of CONTRIBUTORS) {
    for (const [key, link, all, inScope] of contribute(ctx)) {
      if (!all) continue
      const entry = (out[key] ??= {})
      const c: LinkCount = entry[link] ?? [0, 0]
      entry[link] = [c[0] + all, c[1] + inScope]
    }
  }
  return out
}
