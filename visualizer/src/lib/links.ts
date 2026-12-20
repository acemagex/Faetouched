// The links a right-click menu offers (decision 0010, "Linking between tabs").
// Each link says which entry kinds it applies to, how many results it has
// (from the cross-link index, links.json, or the entry itself) and where it
// goes. A link with no result is left out. The mods tab adds "Open its mod"
// and "Open in mods"; the biomes tab "Show biomes where it occurs" for items, fluids
// and blocks, "Spawns in" for mobs and "Open in biomes" for biomes.
import type { LucideIcon } from 'lucide-react'
import { ArrowLeftFromLine, ArrowRightFromLine, BookOpen, Blocks, Cog, Globe, Highlighter, Network, ScrollText } from 'lucide-react'
import { treeSearchFor, treeSearchForRecipe } from '@/lib/graph'
import type { Pack } from '@/lib/data'
import type { LinkCount } from '@/shared/data'
import { isTagKey, keyId, keyKind, modKey, REF_KINDS, type EntryKind } from '@/shared/keys'
import { matKey, PROF_KINDS, type ProfKind } from '@/shared/professions'
import { professionsJump, profEntryExists } from '@/lib/professions'

/** Where a link goes: a tab and its search params. */
export interface Jump {
  to: '/tree' | '/machines' | '/mods' | '/biomes' | '/quests'
  search: Record<string, unknown>
}

export interface LinkDef {
  /** Stable: the history strip stores it in the URL. */
  id: string
  /** The menu section it is listed under. */
  section: string
  label: string
  icon: LucideIcon
  kinds: ReadonlySet<EntryKind>
  /** Results [with everything, in scope]; undefined or 0 overall: not offered. */
  count(pack: Pack, key: string): LinkCount | undefined
  /** What a result is called: recipe, member, …; empty: no count shown (a recipe's own links). */
  unit(pack: Pack, key: string): string
  /** The view it opens; `all` lifts the scope there. */
  go(pack: Pack, key: string, all: boolean): Jump | undefined
  /** Shown instead of the count, e.g. the mod's name. */
  detail?(pack: Pack, key: string): string | undefined
}

const REFS = REF_KINDS as ReadonlySet<EntryKind>
const kinds = (...k: EntryKind[]) => new Set(k)
const linkOf = (pack: Pack, key: string, link: string) => pack.links[key]?.[link]
const sum = (...cs: (LinkCount | undefined)[]): LinkCount | undefined => {
  const out: LinkCount = [0, 0]
  for (const c of cs) if (c) (out[0] += c[0]), (out[1] += c[1])
  return out[0] ? out : undefined
}
const recipeOf = (pack: Pack, key: string) => pack.recipesById.get(keyId(key))
const recipeCount = (pack: Pack, key: string): LinkCount | undefined => {
  const r = recipeOf(pack, key)
  return r && [1, r.inScope ? 1 : 0]
}
/** The mod an entry belongs to, by its ID's namespace (a recipe: the mod that added it); the jar's first mod ID. */
export function modOf(pack: Pack, key: string): string | undefined {
  const id = keyId(key)
  const ns = keyKind(key) === 'mod' ? id : id.includes(':') ? id.slice(0, id.indexOf(':')) : 'minecraft'
  return pack.mods[ns]?.ids[0]
}

export const LINKS: LinkDef[] = [
  {
    id: 'tree-down',
    section: 'Recipe tree',
    label: 'Made from',
    icon: ArrowLeftFromLine,
    kinds: REFS,
    count: (pack, key) => (isTagKey(key) ? linkOf(pack, key, 'members') : linkOf(pack, key, 'made')),
    unit: (_, key) => (isTagKey(key) ? 'member' : 'recipe'),
    go: (_, key, all) => ({ to: '/tree', search: treeSearchFor(key, 'in', all) }),
  },
  {
    id: 'tree-up',
    section: 'Recipe tree',
    label: 'Used in',
    icon: ArrowRightFromLine,
    kinds: REFS,
    // The tree's "used in" shows direct uses and the tags it belongs to, whose uses open from there.
    count: (pack, key) => sum(linkOf(pack, key, 'used'), linkOf(pack, key, 'viaTag')),
    unit: () => 'recipe',
    go: (_, key, all) => ({ to: '/tree', search: treeSearchFor(key, 'out', all) }),
  },
  {
    id: 'tree-recipe',
    section: 'Recipe tree',
    label: 'Show in recipe tree',
    icon: Network,
    kinds: kinds('recipe'),
    count: (pack, key) => {
      const r = recipeOf(pack, key)
      return r && treeSearchForRecipe(r, true) ? recipeCount(pack, key) : undefined
    },
    unit: () => '',
    go: (pack, key, all) => {
      const r = recipeOf(pack, key)
      const search = r && treeSearchForRecipe(r, all)
      return search && { to: '/tree', search }
    },
  },
  {
    id: 'highlight',
    section: 'Machines and recipes',
    label: 'Highlight in machines',
    icon: Highlighter,
    kinds: REFS,
    count: (pack, key) => linkOf(pack, key, 'any'),
    unit: () => 'recipe',
    go: (_, key, all) => ({ to: '/machines', search: { hl: key, all: all || undefined } }),
  },
  {
    id: 'machines-recipe',
    section: 'Machines and recipes',
    label: 'Open in machines',
    icon: Cog,
    kinds: kinds('recipe'),
    count: recipeCount,
    unit: () => '',
    go: (pack, key, all) => {
      const r = recipeOf(pack, key)
      return r && { to: '/machines', search: { type: r.type, recipe: r.id, all: all || !r.inScope || undefined } }
    },
  },
  {
    id: 'machines-type',
    section: 'Machines and recipes',
    label: 'Open in machines',
    icon: Cog,
    kinds: kinds('type'),
    count: (pack, key) => linkOf(pack, key, 'recipes'),
    unit: () => 'recipe',
    go: (_, key, all) => ({ to: '/machines', search: { type: keyId(key), all: all || undefined } }),
  },
  {
    id: 'biomes-occurs',
    section: 'Biomes',
    label: 'Show biomes where it occurs',
    icon: Globe,
    kinds: kinds('item', 'block', 'fluid'),
    count: (pack, key) => linkOf(pack, key, 'biomes'),
    unit: () => 'biome',
    go: (_, key, all) => ({ to: '/biomes', search: { hl: key, all: all || undefined } }),
  },
  {
    id: 'biomes-spawns',
    section: 'Biomes',
    label: 'Spawns in',
    icon: Globe,
    kinds: kinds('mob'),
    count: (pack, key) => linkOf(pack, key, 'biomes'),
    unit: () => 'biome',
    go: (_, key, all) => ({ to: '/biomes', search: { hl: key, all: all || undefined } }),
  },
  {
    id: 'biomes-open',
    section: 'Biomes',
    label: 'Open in biomes',
    icon: Globe,
    kinds: kinds('biome'),
    count: (pack, key) => linkOf(pack, key, 'self'),
    unit: () => '',
    go: (_, key, all) => ({ to: '/biomes', search: { biome: keyId(key), all: all || undefined } }),
  },
  {
    id: 'mod-of',
    section: 'Mods',
    label: 'Open its mod',
    icon: Blocks,
    kinds: kinds('item', 'fluid', 'block', 'tag', 'fluid_tag', 'block_tag', 'recipe', 'type', 'biome', 'mob'),
    // Outside scope when an item or block is in no in-scope recipe: its tile shows only with everything shown.
    count: (pack, key) => {
      if (!modOf(pack, key)) return
      if (keyKind(key) === 'item' || keyKind(key) === 'block') return [1, linkOf(pack, key, 'any')?.[1] ? 1 : 0]
      return [1, 1]
    },
    unit: () => '',
    detail: (pack, key) => pack.mods[modOf(pack, key)!]?.name,
    go: (pack, key, all) => {
      const mod = modOf(pack, key)
      const tile = keyKind(key) === 'item' || keyKind(key) === 'block'
      return mod ? { to: '/mods', search: { mod, hl: tile && keyId(key).startsWith(mod + ':') ? key : undefined, all: all || undefined } } : undefined
    },
  },
  {
    id: 'mod-open',
    section: 'Mods',
    label: 'Open in mods',
    icon: Blocks,
    kinds: kinds('mod'),
    count: (pack, key) => (modOf(pack, key) ? (linkOf(pack, modKey(modOf(pack, key)!), 'items') ?? [1, 1]) : undefined),
    unit: (pack, key) => (linkOf(pack, modKey(modOf(pack, key)!), 'items') ? 'item' : ''),
    go: (pack, key, all) => {
      const mod = modOf(pack, key)
      return mod ? { to: '/mods', search: { mod, all: all || undefined } } : undefined
    },
  },
  // The professions tab (B-040). Its counts come from professions.json at view time,
  // not from links.json, since that file is rebuilt alone (npm run data:professions).
  {
    id: 'quests-open',
    section: 'Professions',
    label: 'Open in professions',
    icon: ScrollText,
    kinds: new Set<EntryKind>(PROF_KINDS as readonly ProfKind[]),
    count: (pack, key) => (profEntryExists(pack, key) ? [1, 1] : undefined),
    unit: () => '',
    go: (pack, key) => professionsJump(pack, key),
  },
  {
    id: 'quests-book',
    section: 'Professions',
    label: 'Show in quest book',
    icon: BookOpen,
    kinds: kinds('prof', 'core', 'path', 'chain', 'ms'),
    count: (pack, key) => (profEntryExists(pack, key) ? [1, 1] : undefined),
    unit: () => '',
    go: (pack, key) => professionsJump(pack, key, 'book'),
  },
  {
    id: 'quests-material',
    section: 'Professions',
    label: 'Design materials of this name',
    icon: ScrollText,
    kinds: kinds('item', 'fluid'),
    count: (pack, key) => {
      const n = pack.prof?.byPackKey.get(key)?.length
      return n ? [n, n] : undefined
    },
    unit: () => 'material',
    go: (pack, key) => {
      const m = pack.prof?.byPackKey.get(key)?.[0]
      return m && professionsJump(pack, matKey(m.name))
    },
  },
]

export const linkById = new Map(LINKS.map((l) => [l.id, l]))

export interface OfferedLink {
  link: LinkDef
  /** The count shown, e.g. "3 recipes" or "12 recipes, outside scope". */
  text: string
  /** Nothing in scope, but results outside it: the jump lifts the scope. */
  outside: boolean
  jump: Jump
}

const plural = (n: number, word: string) => `${n.toLocaleString()} ${word}${n === 1 ? '' : 's'}`

/** The links an entry offers in the current view, with their counts; those with no result are left out. */
export function offeredLinks(pack: Pack, key: string, showAll: boolean): OfferedLink[] {
  const kind = keyKind(key)
  const out: OfferedLink[] = []
  for (const link of LINKS) {
    if (!link.kinds.has(kind)) continue
    const c = link.count(pack, key)
    if (!c || !c[0]) continue
    const outside = !showAll && c[1] === 0
    const n = showAll || outside ? c[0] : c[1]
    const jump = link.go(pack, key, showAll || outside)
    if (!jump) continue
    const unit = link.unit(pack, key)
    const text = [link.detail?.(pack, key) ?? (unit && plural(n, unit)), outside && 'outside scope'].filter(Boolean).join(', ')
    out.push({ link, text, outside, jump })
  }
  return out
}

// --- History ---------------------------------------------------------------------------------

/** Jumps kept in the history strip. */
export const HISTORY = 8

/** A history entry: `<link id>|<key>`, with `|all` when the jump lifted the scope. */
export const historyEntry = (linkId: string, key: string, all: boolean) => `${linkId}|${key}${all ? '|all' : ''}`
export function parseHistory(entry: string): { link: LinkDef; key: string; all: boolean } | undefined {
  const first = entry.indexOf('|')
  const all = entry.endsWith('|all')
  const link = linkById.get(entry.slice(0, first))
  const key = entry.slice(first + 1, all ? -'|all'.length : undefined)
  return link && first > 0 && key ? { link, key, all } : undefined
}
/** The history after a jump: newest last, a repeat moved to the end. */
export const pushHistory = (jumps: readonly string[] | undefined, entry: string) => [...(jumps ?? []).filter((j) => j !== entry), entry].slice(-HISTORY)
