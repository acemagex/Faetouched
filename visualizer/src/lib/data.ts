// Loads public/data/*.json (written by `npm run data`), validates each file
// against the shared schemas, and builds the lookups the tabs need.
import { create } from 'zustand'
import { z } from 'zod'
import { DATA_FILES, ModEntriesFile, type DataFiles, type ModEntry, type Recipe, type Ref } from '@/shared/data.ts'
import { refKey } from '@/shared/keys.ts'
import { buildBiomeIndex, type BiomeIndex } from '@/shared/biome-index.ts'
import type { Biome } from '@/shared/data.ts'
import { indexProfessions, ProfessionsFile, type ProfessionsIndex } from '@/shared/professions.ts'

export interface Pack extends DataFiles {
  recipesById: Map<string, Recipe>
  recipesByType: Map<string, Recipe[]>
  biomesById: Map<string, Biome>
  /** Which biomes contain a key (src/shared/biome-index.ts). */
  biomeIx: BiomeIndex
  /** The professions design (B-040), if professions.json was built; the other tabs work without it. */
  prof?: ProfessionsIndex
  /** Why professions.json didn't load, when it exists but fails. */
  profError?: string
}

/** professions.json is optional: a missing file leaves the professions tab empty, a broken one says why. */
async function loadProfessions(): Promise<{ prof?: ProfessionsIndex; profError?: string }> {
  const res = await fetch('/data/professions.json')
  // Vite's dev server answers a missing file with index.html (200, text/html): that is "no file" too.
  if (!res.ok || !res.headers.get('content-type')?.includes('json')) return {}
  let json: unknown
  try {
    json = await res.json()
  } catch (e) {
    // JSON by its type but unreadable: most likely written half-way; say so rather than "no data".
    return { profError: `professions.json is not valid JSON (rebuild it): ${e instanceof Error ? e.message : String(e)}` }
  }
  const parsed = ProfessionsFile.safeParse(json)
  if (!parsed.success) return { profError: `professions.json fails its schema:\n${z.prettifyError(parsed.error)}` }
  return { prof: indexProfessions(parsed.data) }
}

async function fetchFile<K extends keyof DataFiles>(name: K): Promise<DataFiles[K]> {
  const res = await fetch(`/data/${name}.json`)
  if (!res.ok) throw new Error(`/data/${name}.json: HTTP ${res.status}. Run \`npm run data\` first.`)
  const parsed = DATA_FILES[name].safeParse(await res.json())
  if (!parsed.success) throw new Error(`${name}.json fails its schema:\n${z.prettifyError(parsed.error)}`)
  return parsed.data as DataFiles[K]
}

async function loadPack(): Promise<Pack> {
  const names = Object.keys(DATA_FILES) as (keyof DataFiles)[]
  const [files, professions] = await Promise.all([
    Promise.all(names.map(async (n) => [n, await fetchFile(n)])).then((e) => Object.fromEntries(e) as DataFiles),
    loadProfessions(),
  ])
  const recipesById = new Map(files.recipes.map((r) => [r.id, r]))
  const recipesByType = new Map<string, Recipe[]>()
  for (const r of files.recipes) {
    const list = recipesByType.get(r.type)
    if (list) list.push(r)
    else recipesByType.set(r.type, [r])
  }
  const biomesById = new Map(files.biomes.biomes.map((b) => [b.id, b]))
  return { ...files, recipesById, recipesByType, biomesById, biomeIx: buildBiomeIndex(files.biomes), ...professions }
}

interface PackState {
  pack?: Pack
  error?: string
  load(): void
}

/** The load under way, if any: StrictMode runs effects twice, and the files are 22 MB. */
let loading: Promise<Pack> | undefined

export const usePackStore = create<PackState>((set, get) => ({
  load() {
    if (get().pack || loading) return
    loading = loadPack()
    loading.then(
      (pack) => set({ pack, error: undefined }),
      (e: unknown) => {
        loading = undefined // so "Try again" can load afresh
        set({ error: e instanceof Error ? e.message : String(e) })
      },
    )
  },
}))

/** The loaded pack; only call below the loading gate in App. */
export function usePack(): Pack {
  const pack = usePackStore((s) => s.pack)
  if (!pack) throw new Error('usePack() called before the data loaded')
  return pack
}

// --- Display helpers ---------------------------------------------------------------

export { refKey }
export const isTag = (r: Ref) => r.kind.endsWith('tag')
export const namespace = (id: string) => (id.includes(':') ? id.slice(0, id.indexOf(':')) : 'minecraft')

/** `create:crushed_raw_iron` -> `Crushed Raw Iron` when no translation exists. */
export function prettyId(id: string): string {
  const path = id.slice(id.indexOf(':') + 1)
  const last = path.slice(path.lastIndexOf('/') + 1)
  return last.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase())
}

export function displayName(pack: Pack, r: Ref): string {
  const name = pack.names[refKey(r)]
  if (isTag(r)) return '#' + (name ?? r.id)
  return name ?? prettyId(r.id)
}

/** A recipe's title: its first output's name, or its ID. */
export const recipeTitle = (pack: Pack, r: Recipe) => (r.outputs[0]?.alts[0] ? displayName(pack, r.outputs[0].alts[0]) : r.id)

/** With no roots in scope yet, everything is shown so the tabs aren't empty. */
export function scopeView(pack: Pack, all: boolean | undefined) {
  const scopeEmpty = pack.meta.counts.inScope === 0
  return { showAll: all ?? scopeEmpty, scopeEmpty }
}

/** The icon file for a ref; a tag shows its first member that has one. */
export function iconFile(pack: Pack, r: Ref): string | undefined {
  if (!isTag(r)) return pack.icons[refKey(r)]
  const memberKind = r.kind === 'fluid_tag' ? 'fluid' : 'item'
  for (const m of pack.tags[refKey(r)] ?? []) {
    const file = pack.icons[`${memberKind}:${m}`]
    if (file) return file
  }
}

/**
 * A mod's items and blocks (public/data/mods/<namespace>.json), fetched when
 * the mods tab opens it. Their names and icons are added to the pack's, so
 * menus and icons anywhere show them too (names.json covers only what recipes mention).
 */
const modEntriesCache = new Map<string, Promise<ModEntry[]>>()
export function loadModEntries(pack: Pack, ns: string): Promise<ModEntry[]> {
  let p = modEntriesCache.get(ns)
  if (!p) {
    p = fetch(`/data/mods/${ns}.json`)
      .then((r) => (r.ok ? r.json() : []))
      .then((json: unknown) => {
        const list = ModEntriesFile.parse(json)
        for (const e of list) {
          const key = `${e.kind}:${e.id}`
          if (e.name && !pack.names[key]) pack.names[key] = e.name
          if (e.icon && !pack.icons[key]) pack.icons[key] = e.icon
        }
        return list
      })
      .catch((e: unknown) => {
        // Not cached, so opening the mod again retries.
        console.warn(`/data/mods/${ns}.json: ${e instanceof Error ? e.message : String(e)}`)
        modEntriesCache.delete(ns)
        return []
      })
    modEntriesCache.set(ns, p)
  }
  return p
}

/** The recipe's own JSON, as the game encoded it (fetched per namespace). */
const rawCache = new Map<string, Promise<Record<string, unknown>>>()
export function loadRawRecipe(id: string): Promise<unknown> {
  const ns = namespace(id)
  let p = rawCache.get(ns)
  if (!p) {
    p = fetch(`/data/raw/${ns}.json`).then((r) => r.json() as Promise<Record<string, unknown>>)
    rawCache.set(ns, p)
  }
  return p.then((file) => file[id])
}
