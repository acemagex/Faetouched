// Client store and save queue for the Magic tab (B-234).
//
// What the tab shows is always the file the server last confirmed with every
// change not yet confirmed applied on top, by the same function the server
// uses (src/shared/magic.ts). So:
// - A change shows at once, and nothing typed is lost when a section or tab is
//   switched: the store lives at module level, not in a component.
// - Changes go to the server in order, as one batch at a time; typing into the
//   same box folds into one change while it waits (a short debounce), and
//   leaving the box sends it at once.
// - After each answer the view is rebuilt from the server's file, which is the
//   only real record: a change the server refused drops out, with its reason
//   shown, and an edit made in another tab or by hand comes in.
// - A failed save keeps every change waiting and says so; nothing pretends to
//   be saved.
// - Without the dev server (a built copy) the tab shows the file it was built
//   with, read-only.
import { create } from 'zustand'
import { z } from 'zod'
import bundledText from '../../magic-system.json?raw'
import {
  applyMagicMutation,
  applyMagicMutations,
  MagicFile,
  MagicMutation as MagicMutationSchema,
  mergeTextChange,
  sameTextTarget,
  type MagicFile as MagicFileT,
  type MagicLoadResponse,
  type MagicMutateResponse,
  type MagicMutation,
} from '@/shared/magic'

const DEBOUNCE_MS = 600
/** One batch holds at most what the server takes (500 changes, 1 MiB), kept below it. */
const MAX_BATCH_CHANGES = 500
const MAX_BATCH_BYTES = 800_000
/** Browsers refuse a keepalive request with a body over 64 KiB. */
const KEEPALIVE_MAX_BYTES = 60_000

export type MagicStatus = 'loading' | 'ready' | 'readonly' | 'broken' | 'error'
export type MagicSavePhase = 'idle' | 'unsaved' | 'saving' | 'saved' | 'error'

interface MagicStore {
  status: MagicStatus
  /** Why the file can't be used (broken), or why the server can't be reached (readonly, error). */
  loadError?: string
  /** The file as the server last confirmed it. */
  confirmed: MagicFileT | null
  /** Changes not yet confirmed, oldest first; the first `sending` of them are on their way. */
  queue: MagicMutation[]
  sending: number
  /** What the tab shows: `confirmed` with `queue` applied. */
  view: MagicFileT | null
  phase: MagicSavePhase
  /** The last save error, or the reason a change was refused. */
  message?: string
  savedAt?: number

  load(force?: boolean): Promise<void>
  /** Re-reads the file when nothing is waiting (on window focus), to take in edits made elsewhere. */
  refresh(): Promise<void>
  /**
   * Makes one change: shown at once, then saved. `debounce` is for typing
   * (the change waits a moment and folds with the next keystroke). Returns the
   * id of an entry it created, or the reason it was refused.
   */
  change(m: MagicMutation, opts?: { debounce?: boolean }): { ok: true; created?: string } | { ok: false; error: string }
  /** Sends whatever is waiting now (leaving a box, leaving the tab, closing the page). */
  flush(keepalive?: boolean): void
  hasUnsaved(): boolean
}

let timer: ReturnType<typeof setTimeout> | undefined

function clearTimer() {
  if (timer !== undefined) {
    clearTimeout(timer)
    timer = undefined
  }
}

function rebuild(confirmed: MagicFileT | null, queue: readonly MagicMutation[]): MagicFileT | null {
  return confirmed ? applyMagicMutations(confirmed, queue).file : null
}

/** The file the app was built with, for a built copy without the dev server. */
function bundledFile(): { file: MagicFileT } | { error: string } {
  try {
    const parsed = MagicFile.safeParse(JSON.parse(bundledText))
    return parsed.success ? { file: parsed.data } : { error: z.prettifyError(parsed.error) }
  } catch (e) {
    return { error: e instanceof Error ? e.message : String(e) }
  }
}

async function fetchFile(): Promise<{ kind: 'ok'; data: MagicLoadResponse } | { kind: 'no-server'; error: string }> {
  try {
    const res = await fetch('/__magic', { cache: 'no-store' })
    const ct = res.headers.get('content-type') ?? ''
    if (!res.ok || !ct.includes('json')) return { kind: 'no-server', error: `No answer from /__magic (HTTP ${res.status}).` }
    return { kind: 'ok', data: (await res.json()) as MagicLoadResponse }
  } catch (e) {
    return { kind: 'no-server', error: e instanceof Error ? e.message : String(e) }
  }
}

async function postBatch(mutations: MagicMutation[], keepalive: boolean): Promise<{ status: number; data: MagicMutateResponse }> {
  let res: Response
  try {
    res = await fetch('/__magic/mutate', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ mutations }),
      keepalive,
    })
  } catch (e) {
    return { status: 0, data: { ok: false, error: `Could not reach the dev server: ${e instanceof Error ? e.message : String(e)}` } }
  }
  if (!(res.headers.get('content-type') ?? '').includes('json')) {
    return { status: res.status, data: { ok: false, error: `Unexpected answer (HTTP ${res.status}). Saving needs the dev server (npm run dev).` } }
  }
  try {
    return { status: res.status, data: (await res.json()) as MagicMutateResponse }
  } catch {
    return { status: res.status, data: { ok: false, error: `Unreadable answer (HTTP ${res.status})` } }
  }
}

export const useMagicStore = create<MagicStore>((set, get) => ({
  status: 'loading',
  loadError: undefined,
  confirmed: null,
  queue: [],
  sending: 0,
  view: null,
  phase: 'idle',
  message: undefined,
  savedAt: undefined,

  async load(force = false) {
    const s = get()
    if (!force && s.status !== 'loading') return
    if (s.queue.length > 0) return // never drop waiting changes by reloading over them
    set({ status: 'loading', loadError: undefined })
    const got = await fetchFile()
    if (got.kind === 'no-server') {
      const b = bundledFile()
      if ('file' in b) set({ status: 'readonly', loadError: got.error, confirmed: b.file, view: b.file })
      else set({ status: 'error', loadError: `${got.error}\nThe copy built into the app could not be read either: ${b.error}` })
      return
    }
    const { data } = got
    if (data.broken || !data.file) {
      set({ status: 'broken', loadError: data.error ?? 'visualizer/magic-system.json is missing.', confirmed: null, view: null })
      return
    }
    // The server checked the file; check it here too, so the store only ever holds a valid one.
    const parsed = MagicFile.safeParse(data.file)
    if (!parsed.success) {
      set({ status: 'broken', loadError: z.prettifyError(parsed.error), confirmed: null, view: null })
      return
    }
    set({ status: 'ready', loadError: undefined, confirmed: parsed.data, view: parsed.data })
  },

  async refresh() {
    const s = get()
    if (s.status !== 'ready' || s.queue.length > 0) return
    const got = await fetchFile()
    if (got.kind !== 'ok' || got.data.broken || !got.data.file) return
    const parsed = MagicFile.safeParse(got.data.file)
    if (!parsed.success) return
    // Something may have been changed while the request was out.
    if (get().queue.length > 0) return
    set({ confirmed: parsed.data, view: parsed.data })
  },

  change(m, opts = {}) {
    const s = get()
    if (s.status !== 'ready' || !s.view) return { ok: false, error: 'The tab is read-only.' }
    // Refuse here what the server would refuse (an over-long name or text), so it never spoils a batch.
    if (!MagicMutationSchema.safeParse(m).success) {
      const error = 'That is too long to save (a name or label may hold 500 characters, a text 200,000).'
      set({ message: error })
      return { ok: false, error }
    }
    const applied = applyMagicMutation(s.view, m)
    if (!applied.ok) {
      set({ message: applied.error })
      return applied
    }
    const queue = s.queue.slice()
    const last = queue.length - 1
    // Fold into the newest waiting change if it edits the same box and isn't on its way yet.
    if (last >= s.sending && sameTextTarget(queue[last], m)) queue[last] = mergeTextChange(queue[last], m)
    else queue.push(m)
    set({ queue, view: applied.file, phase: s.phase === 'error' ? 'error' : 'unsaved' })
    clearTimer()
    if (opts.debounce) {
      timer = setTimeout(() => {
        timer = undefined
        get().flush()
      }, DEBOUNCE_MS)
    } else {
      get().flush()
    }
    return { ok: true, ...(applied.created ? { created: applied.created } : {}) }
  },

  flush(keepalive = false) {
    clearTimer()
    const s = get()
    if (s.status !== 'ready' || s.sending > 0 || s.queue.length === 0) return
    // As many waiting changes as one request may carry, and at least one.
    const batch: MagicMutation[] = []
    let bytes = 0
    for (const q of s.queue) {
      const size = JSON.stringify(q).length
      if (batch.length > 0 && (batch.length >= MAX_BATCH_CHANGES || bytes + size > MAX_BATCH_BYTES)) break
      batch.push(q)
      bytes += size
    }
    set({ sending: batch.length, phase: 'saving' })
    void postBatch(batch, keepalive && bytes < KEEPALIVE_MAX_BYTES).then(({ status, data }) => {
      const cur = get()
      if (data.ok) {
        const parsed = MagicFile.safeParse(data.file)
        const confirmed = parsed.success ? parsed.data : data.file
        const queue = cur.queue.slice(batch.length)
        const refused = data.refused.map((r) => r.error)
        set({
          confirmed,
          queue,
          sending: 0,
          view: rebuild(confirmed, queue),
          phase: refused.length > 0 ? 'error' : queue.length > 0 ? 'unsaved' : 'saved',
          message: refused.length > 0 ? `Not saved: ${refused.join('; ')}` : undefined,
          savedAt: Date.now(),
        })
        if (queue.length > 0 && timer === undefined) get().flush(keepalive)
        return
      }
      // Refused as a whole (a bad request): those changes can never be saved, so they drop out.
      if (status === 400) {
        const confirmed = data.file ?? cur.confirmed
        const queue = cur.queue.slice(batch.length)
        set({ confirmed, queue, sending: 0, view: rebuild(confirmed, queue), phase: 'error', message: `Not saved: ${data.error}` })
        if (queue.length > 0 && timer === undefined) get().flush(keepalive)
        return
      }
      // Anything else (no server, file unreadable, write failed): every change stays waiting.
      set({ sending: 0, phase: 'error', message: data.error })
    })
  },

  hasUnsaved() {
    const s = get()
    return s.queue.length > 0
  },
}))

// Closing or hiding the page, from any tab: changes still waiting are sent, and
// the browser asks before closing while any are.
window.addEventListener('beforeunload', (e) => {
  const s = useMagicStore.getState()
  if (!s.hasUnsaved()) return
  s.flush(true)
  e.preventDefault()
  e.returnValue = ''
})
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden') useMagicStore.getState().flush(true)
})
