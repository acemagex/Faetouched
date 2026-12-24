// What the Garden tab holds, outside the page: changing tabs loses nothing. One history of the garden and the plot
// together; a save leaves it as it is, so undo still goes back over what was saved (and that can be saved again).
import { create } from 'zustand'
import { change, redo, startHistory, undo, type History } from '@/components/editor/history'
import { sameJson } from '@/components/editor/pointer'
import type { Loaded, Saved } from './disk'
import { filesOf, openGarden, PACK, rebased, type FileChange, type Garden, type Opened, type Texts } from './garden'
import { startPlot, type Plot } from './plot'
import { read } from './readers'

export interface Work {
  garden: Garden
  plot: Plot
}
interface GardenState {
  loaded?: Loaded
  opened?: Opened
  /** Why the files could not be read. */
  error?: string
  history?: History<Work>
  saving: boolean
  /** Why the last save wrote nothing. */
  saveError?: { text: string; stale: boolean }
  savedAt?: number
  load(): Promise<void>
  /** Reads the files again and puts the author's changes on top. */
  reload(): Promise<void>
  set(next: (now: Work) => Work, what: string, key?: string): void
  undo(): void
  redo(): void
  save(changes: FileChange[]): Promise<boolean>
  clearSaveError(): void
}

const PLOT_KEY = 'faetouched-visualizer-garden-plot'

/** The plot last played in this browser, if it still has the shape of one. */
function keptPlot(): Plot | null {
  try {
    const v = JSON.parse(localStorage.getItem(PLOT_KEY) ?? 'null') as Plot | null
    return v && [v.width, v.depth, v.luck].every(Number.isInteger) && typeof v.tiles === 'object' && typeof v.care === 'object' ? v : null
  } catch {
    return null
  }
}
function keepPlot(plot: Plot) {
  try {
    localStorage.setItem(PLOT_KEY, JSON.stringify(plot))
  } catch {
    // Not remembered past this page.
  }
}

async function fetchGarden(): Promise<Loaded> {
  const res = await fetch('/__garden')
  if (!res.headers.get('content-type')?.includes('json')) throw new Error('The dev server gave no garden: start it again (npm run dev, or the visualizer skill).')
  const body = (await res.json()) as Loaded & Partial<Extract<Saved, { ok: false }>>
  if (!res.ok) throw new Error(body.error ?? `HTTP ${res.status}`)
  return body
}

const text = (e: unknown) => (e instanceof Error ? e.message : String(e))
let loading: Promise<void> | undefined

export const useGarden = create<GardenState>()((set, get) => ({
  saving: false,
  load: () =>
    (loading ??= (async () => {
      try {
        const loaded = await fetchGarden()
        const opened = openGarden(PACK, loaded.texts)
        const plot = keptPlot() ?? startPlot(read(filesOf(PACK, opened.garden, opened.rest)).data)
        set({ loaded, opened, error: undefined, history: startHistory({ garden: opened.garden, plot }) })
      } catch (e) {
        set({ error: text(e) })
        loading = undefined
      }
    })()),
  async reload() {
    try {
      const loaded = await fetchGarden()
      const opened = openGarden(PACK, loaded.texts)
      const { opened: was, history } = get()
      if (!was || !history) return
      const garden = rebased(was.garden, history.now.garden, opened.garden)
      set({ loaded, opened, saveError: undefined, ...(!sameJson(garden, history.now.garden) && { history: change(history, { ...history.now, garden }, 'Newer files') }) })
    } catch (e) {
      set({ saveError: { text: text(e), stale: true } })
    }
  },
  set: (next, what, key) => {
    const { history } = get()
    if (!history) return
    const now = next(history.now)
    if (now.plot !== history.now.plot) keepPlot(now.plot)
    set({ history: change(history, now, what, key) })
  },
  undo: () => {
    const { history } = get()
    if (history) set({ history: undo(history) })
  },
  redo: () => {
    const { history } = get()
    if (history) set({ history: redo(history) })
  },
  async save(changes) {
    set({ saving: true, saveError: undefined })
    try {
      const res = await fetch('/__garden/save', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ changes }) })
      const saved = (await res.json()) as Saved
      if (!saved.ok) {
        set({ saving: false, saveError: { text: saved.error, stale: saved.stale === true } })
        return false
      }
      const loaded = { ...get().loaded!, texts: saved.texts }
      set({ saving: false, savedAt: Date.now(), loaded, opened: openGarden(PACK, saved.texts) })
      return true
    } catch (e) {
      set({ saving: false, saveError: { text: `Nothing came back from the dev server, so look at the files before you save again: ${text(e)}`, stale: false } })
      return false
    }
  },
  clearSaveError: () => set({ saveError: undefined }),
}))

export type { Texts }
