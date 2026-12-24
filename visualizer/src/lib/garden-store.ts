// The Garden tab's files, changes and undo. Unlike the Magic tab nothing is saved as it is typed: these files are the
// game's data, so changes gather here, are shown side by side with what is on disk, and go there together on Save.
//
// - A step of the history is the files it touched, before and after, so undo works on past a save: what was saved is
//   then changed back here, and saved again if wanted.
// - Typing in one field is one step until another field is touched or a moment passes.
// - The server refuses a save over a file that is no longer as it was read; `takeIn` brings the new version in and
//   keeps the changes made here.
import { useMemo } from 'react'
import { create } from 'zustand'
import { readGarden, type Finding, type GardenData } from '@/shared/garden/defs'
import { gardenFiles, language, type Broken, type Texts } from '@/shared/garden/files'
import { nameKey, spelled } from '@/shared/garden/names'
import type { GardenLoad, SaveAnswer, SaveChange } from '../../scripts/garden-server'

interface Step {
  label: string
  /** What is being typed in; a second change to it soon after joins this step. */
  field?: string
  at: number
  changes: SaveChange[]
}

interface GardenStore {
  status: 'loading' | 'ready' | 'error'
  error?: string
  /** The files on disk, as last read. */
  saved: Texts
  /** The files with every change made here. */
  texts: Texts
  models: ReadonlySet<string>
  /** Every item's ID; null when the list could not be read, and nothing is said about items then. */
  items: ReadonlySet<string> | null
  past: Step[]
  future: Step[]
  saving: boolean
  /** Why the last save was refused, and what is on disk now if that is why. */
  refusal?: { error: string; disk?: GardenLoad }
  savedAt?: number

  load(): Promise<void>
  /** Reads the files again when the window comes back, and takes in what changed there, unless it was changed here too. */
  refresh(): Promise<void>
  /** Puts files' new texts in (null: no such file) as one step. */
  edit(label: string, files: Record<string, string | null>, field?: string): void
  undo(): void
  redo(): void
  /** Takes back every change to one file. */
  revert(path: string): void
  save(): Promise<boolean>
  takeIn(): void
  dismiss(): void
}

const TYPING_MS = 1500
const MOST_STEPS = 300

function put(texts: Texts, files: Record<string, string | null>): Texts {
  const out: Record<string, string> = { ...texts }
  for (const [path, text] of Object.entries(files)) {
    if (text === null) delete out[path]
    else out[path] = text
  }
  return out
}

/** What is on disk now, with the files changed here kept as they are here. */
function onto(disk: Texts, saved: Texts, texts: Texts): Texts {
  const out: Record<string, string> = { ...disk }
  for (const path of new Set([...Object.keys(saved), ...Object.keys(texts)])) {
    if (saved[path] === texts[path]) continue
    if (texts[path] === undefined) delete out[path]
    else out[path] = texts[path]!
  }
  return out
}

async function answer<T>(url: string, init?: RequestInit): Promise<T> {
  const res = await fetch(url, { cache: 'no-store', ...init })
  if (!(res.headers.get('content-type') ?? '').includes('json')) throw new Error(`No answer from ${url} (HTTP ${res.status}). This tab needs the dev server (npm --prefix visualizer run dev).`)
  return (await res.json()) as T
}

const words = (e: unknown) => (e instanceof Error ? e.message : String(e))

export const useGardenStore = create<GardenStore>((set, get) => ({
  status: 'loading',
  saved: {},
  texts: {},
  models: new Set(),
  items: null,
  past: [],
  future: [],
  saving: false,

  async load() {
    if (get().status === 'ready') return
    try {
      const got = await answer<GardenLoad>('/__garden')
      set({ status: 'ready', error: undefined, saved: got.texts, texts: got.texts, models: new Set(got.models) })
      const items = await answer<string[]>('/__garden/items').catch(() => [])
      if (items.length) set({ items: new Set(items) })
    } catch (e) {
      set({ status: 'error', error: words(e) })
    }
  },

  async refresh() {
    if (get().status !== 'ready' || get().saving) return
    const got = await answer<GardenLoad>('/__garden').catch(() => null)
    if (!got || get().saving) return
    const { saved, texts, models } = get()
    const both = Object.keys({ ...saved, ...got.texts }).some((p) => saved[p] !== got.texts[p] && saved[p] !== texts[p])
    if (!both && JSON.stringify(got.texts) !== JSON.stringify(saved)) set({ saved: got.texts, texts: onto(got.texts, saved, texts) })
    if (got.models.join() !== [...models].join()) set({ models: new Set(got.models) })
  },

  edit(label, files, field) {
    const { texts, past } = get()
    const changes = Object.entries(files).flatMap(([path, after]) => {
      const before = texts[path] ?? null
      return before === after ? [] : [{ path, before, after }]
    })
    if (!changes.length) return
    const at = Date.now()
    const last = past.at(-1)
    const joins = field !== undefined && last?.field === field && at - last.at < TYPING_MS && get().future.length === 0 && changes.every((c) => last.changes.some((l) => l.path === c.path))
    const step: Step = joins
      ? { label, field, at, changes: last.changes.map((l) => ({ ...l, after: changes.find((c) => c.path === l.path)?.after ?? l.after })) }
      : { label, field, at, changes }
    set({ texts: put(texts, files), past: [...(joins ? past.slice(0, -1) : past), step].slice(-MOST_STEPS), future: [] })
  },

  undo() {
    const { past, future, texts } = get()
    const step = past.at(-1)
    if (!step) return
    set({ texts: put(texts, Object.fromEntries(step.changes.map((c) => [c.path, c.before]))), past: past.slice(0, -1), future: [step, ...future] })
  },

  redo() {
    const { past, future, texts } = get()
    const step = future[0]
    if (!step) return
    set({ texts: put(texts, Object.fromEntries(step.changes.map((c) => [c.path, c.after]))), past: [...past, step], future: future.slice(1) })
  },

  revert(path) {
    get().edit('taken back', { [path]: get().saved[path] ?? null })
  },

  async save() {
    const { saved, texts, saving } = get()
    if (saving) return false
    const changes: SaveChange[] = []
    for (const path of new Set([...Object.keys(saved), ...Object.keys(texts)])) {
      const before = saved[path] ?? null
      const after = texts[path] ?? null
      if (before !== after) changes.push({ path, before, after })
    }
    if (!changes.length) return true
    set({ saving: true, refusal: undefined })
    try {
      const a = await answer<SaveAnswer>('/__garden/save', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ changes }) })
      if (!a.ok) {
        set({ saving: false, refusal: { error: a.error, disk: a.load } })
        return false
      }
      // something may have been typed while the save was on its way: it stays, as a change
      const sent = put(saved, Object.fromEntries(changes.map((c) => [c.path, c.after])))
      set({ saving: false, saved: a.load.texts, texts: onto(a.load.texts, sent, get().texts), models: new Set(a.load.models), savedAt: Date.now() })
      return true
    } catch (e) {
      set({ saving: false, refusal: { error: words(e) } })
      return false
    }
  },

  takeIn() {
    const { refusal, saved, texts } = get()
    if (!refusal?.disk) return
    set({ saved: refusal.disk.texts, texts: onto(refusal.disk.texts, saved, texts), refusal: undefined })
  },

  dismiss() {
    set({ refusal: undefined })
  },
}))

export interface Garden {
  data: GardenData
  findings: Finding[]
  broken: Broken[]
  /** What a species is called: its name in the language file, else its ID spelled out. */
  nameOf(id: string): string
  /** Weeds and pests, the same. */
  typeName(id: string): string
  /** Where a species comes in the list of all: its stand-in's shape and colours go by it. */
  placeOf(id: string): number
  weedPlace(id: string): number
}

/** The garden as the mod would load it with the changes made here. The slow check, whether each tier can begin, is told apart. */
export function useGarden(): Garden {
  const texts = useGardenStore((s) => s.texts)
  const items = useGardenStore((s) => s.items)
  return useMemo(() => {
    const { files, broken } = gardenFiles(texts)
    const { data, findings } = readGarden(files, { begin: false, ...(items ? { isItem: (id: string) => items.has(id) } : {}) })
    const names = language(texts)
    const places = new Map([...data.species.keys()].map((id, k) => [id, k]))
    const weeds = new Map([...data.weeds.keys()].map((id, k) => [id, k]))
    return {
      data,
      findings,
      broken,
      nameOf: (id: string) => names[nameKey('species', id)] ?? spelled(id),
      typeName: (id: string) => names[nameKey('weed', id)] ?? names[nameKey('pest', id)] ?? spelled(id),
      placeOf: (id: string) => places.get(id) ?? -1,
      weedPlace: (id: string) => weeds.get(id) ?? -1,
    }
  }, [texts, items])
}

export const useChanged = () => useGardenStore((s) => s.saved !== s.texts && Object.keys({ ...s.saved, ...s.texts }).some((p) => s.saved[p] !== s.texts[p]))

// Leaving the page from any tab while changes wait: the browser asks first.
window.addEventListener('beforeunload', (e) => {
  const s = useGardenStore.getState()
  if (!Object.keys({ ...s.saved, ...s.texts }).some((p) => s.saved[p] !== s.texts[p])) return
  e.preventDefault()
  e.returnValue = ''
})
window.addEventListener('focus', () => void useGardenStore.getState().refresh())
