// Which recipes contain a key, and how. One rule, used by the data build (the
// counts in links.json) and the app (the recipe tree and highlight mode), so a
// menu's count always matches what the link opens.
import type { Recipe } from './data.ts'
import { memberKeys, refKey } from './keys.ts'

export interface RecipeIndex {
  /** Recipes by the key of everything they output. */
  makers: Map<string, Recipe[]>
  /** Recipes by the key of everything they take in (items, fluids, tags). */
  users: Map<string, Recipe[]>
  /** The tags each item or fluid belongs to. */
  tagsOf: Map<string, string[]>
}

/** Appends to a map of lists, skipping a repeat of the last value. */
export function push<T>(map: Map<string, T[]>, key: string, value: T) {
  const list = map.get(key)
  if (!list) map.set(key, [value])
  else if (list[list.length - 1] !== value) list.push(value)
}

export function buildRecipeIndex(recipes: readonly Recipe[], tags: Readonly<Record<string, string[]>>): RecipeIndex {
  const ix: RecipeIndex = { makers: new Map(), users: new Map(), tagsOf: new Map() }
  for (const r of recipes) {
    for (const s of r.outputs) for (const a of s.alts) push(ix.makers, refKey(a), r)
    for (const s of r.inputs) for (const a of s.alts) push(ix.users, refKey(a), r)
  }
  for (const tagKey of Object.keys(tags)) for (const m of memberKeys(tags, tagKey)) push(ix.tagsOf, m, tagKey)
  return ix
}

/** How a recipe contains a key: flags, combined. */
export const MATCH = {
  /** One of its outputs. */
  made: 1,
  /** One of its inputs. */
  used: 2,
  /** A member of a tag it takes as an input. */
  viaTag: 4,
} as const

/** Every recipe that contains the key, with how (MATCH flags). */
export function recipesContaining(ix: RecipeIndex, key: string): Map<Recipe, number> {
  const out = new Map<Recipe, number>()
  const add = (r: Recipe, flag: number) => out.set(r, (out.get(r) ?? 0) | flag)
  for (const r of ix.makers.get(key) ?? []) add(r, MATCH.made)
  for (const r of ix.users.get(key) ?? []) add(r, MATCH.used)
  for (const t of ix.tagsOf.get(key) ?? []) for (const r of ix.users.get(t) ?? []) add(r, MATCH.viaTag)
  return out
}

/** Uses through a tag only count where the recipe doesn't also take the key itself. */
export const onlyViaTag = (flags: number) => (flags & MATCH.viaTag) !== 0 && (flags & MATCH.used) === 0
