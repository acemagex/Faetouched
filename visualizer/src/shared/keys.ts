// Global keys (decision 0010, "Linking between tabs"): one key per entry, the
// same in every tab, the URL and the cross-link index. Shared by the build
// script and the app.
//
//   item:<id>  fluid:<id>  block:<id>          things a recipe slot holds
//   tag:<id>   fluid_tag:<id>  block_tag:<id>   their tags (tag: is an item tag)
//   recipe:<id>  type:<recipe type>  mod:<namespace>
//   biome:<id>  mob:<id>                        the biomes tab: a biome, an entity type
//   prof: core: path: chain: sig: ms: mat:      the professions tab's design entries (src/shared/professions.ts)
import type { Ref, RefKind } from './data.ts'

export type EntryKind = RefKind | 'recipe' | 'type' | 'mod' | 'biome' | 'mob' | 'prof' | 'core' | 'path' | 'chain' | 'sig' | 'ms' | 'mat'

export const keyKind = (key: string) => key.slice(0, key.indexOf(':')) as EntryKind
export const keyId = (key: string) => key.slice(key.indexOf(':') + 1)
export const refKey = (r: Ref) => `${r.kind}:${r.id}`
export const refOf = (key: string): Ref => ({ kind: keyKind(key) as RefKind, id: keyId(key) })

export const recipeKey = (id: string) => `recipe:${id}`
export const typeKey = (id: string) => `type:${id}`
export const modKey = (namespace: string) => `mod:${namespace}`
export const biomeKey = (id: string) => `biome:${id}`
export const mobKey = (id: string) => `mob:${id}`

export const TAG_KINDS: ReadonlySet<string> = new Set(['tag', 'fluid_tag', 'block_tag'])
/** Kinds a recipe slot can hold, tags included. */
export const REF_KINDS: ReadonlySet<string> = new Set(['item', 'fluid', 'block', ...TAG_KINDS])
export const isTagKey = (key: string) => TAG_KINDS.has(keyKind(key))
export const isRefKey = (key: string) => REF_KINDS.has(keyKind(key))

// Block tag members are named, iconned and made as items (the data build reads them so).
const MEMBER_KIND: Record<string, string> = { tag: 'item', fluid_tag: 'fluid', block_tag: 'item' }

/** A tag's members as keys, from the tags file (members stored as bare IDs). */
export function memberKeys(tags: Readonly<Record<string, string[]>>, tagKey: string): string[] {
  const kind = MEMBER_KIND[keyKind(tagKey)]
  return (tags[tagKey] ?? []).map((m) => `${kind}:${m}`)
}
