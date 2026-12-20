// Client store and save queue for the Cast & places tab (B-198).
//
// Design goals so the author never loses writing:
// - Lives in a module-level Zustand store (not component state), so switching
//   entry or visualizer tab while a save is pending or in flight still finishes.
// - At most one POST /__cast/mutate is in flight per entry at any time, so two
//   saves for the same entry never race or arrive out of order.
// - Every update sends only the changed fields/meta of one entry plus its
//   baseRev. Typing while a save is in flight stays in `pending` on top of
//   `inFlight` and flushes next with the server's new rev.
// - Failed saves never pretend to succeed and never discard the author's text:
//   the failed patch stays in `pending` with an explicit error/conflict state.
import { create } from 'zustand'
import {
  CastEntry,
  type CastEntry as CastEntryT,
  type CastLoadResponse,
  type CastMutation,
  type CastMutationResponse,
  type EntryKind,
  type EntryMetaPatch,
  type FieldValue,
} from '@/shared/cast'

export interface PendingPatch {
  fields: Record<string, FieldValue | null>
  meta: EntryMetaPatch
}

export type EntrySavePhase = 'idle' | 'dirty' | 'saving' | 'saved' | 'error' | 'conflict'

export interface EntrySaveState {
  phase: EntrySavePhase
  message?: string
  savedAt?: number
  /** Server's newer version on HTTP 409 conflict (`null` if deleted in another tab). */
  conflictEntry?: CastEntryT | null
}

/** Text typed but not yet submitted on an entry: a new open question, a new name. */
export interface EntryDraft {
  question?: string
  name?: string
}

/** Whether an entry's drafts hold anything the author would miss. */
export function hasDraft(d: EntryDraft | undefined, currentName: string | undefined): boolean {
  return !!d?.question?.trim() || (d?.name !== undefined && !!d.name.trim() && d.name.trim() !== currentName)
}

const DEBOUNCE_MS = 600

// Module-level timers, in-flight promises and delete locks (kept out of React state).
const timers = new Map<string, ReturnType<typeof setTimeout>>()
const inFlightPromises = new Map<string, Promise<void>>()
const deletingIds = new Set<string>()

function emptyPatch(): PendingPatch {
  return { fields: {}, meta: {} }
}

function isPatchEmpty(p: PendingPatch | undefined): boolean {
  if (!p) return true
  return Object.keys(p.fields).length === 0 && Object.keys(p.meta).length === 0
}

/** Combines an older patch (`base`) with a newer patch (`overlay`); newer keys win. */
function mergePending(base: PendingPatch | undefined, overlay: PendingPatch | undefined): PendingPatch {
  return {
    fields: { ...(base?.fields ?? {}), ...(overlay?.fields ?? {}) },
    meta: { ...(base?.meta ?? {}), ...(overlay?.meta ?? {}) },
  }
}

function applyPatchToEntry(entry: CastEntryT, patch: PendingPatch | undefined): CastEntryT {
  if (!patch || isPatchEmpty(patch)) return entry
  const fields: Record<string, FieldValue> = { ...entry.fields }
  for (const [k, v] of Object.entries(patch.fields)) {
    if (v === null) delete fields[k]
    else fields[k] = v
  }
  return {
    ...entry,
    name: patch.meta.name ?? entry.name,
    kinds: patch.meta.kinds ?? entry.kinds,
    ready: patch.meta.ready ?? entry.ready,
    openQuestions: patch.meta.openQuestions ?? entry.openQuestions,
    links: patch.meta.links ?? entry.links,
    fields,
  }
}

/** Effective entry shown in the UI: server copy -> in-flight edits -> newest pending edits. */
export function effectiveEntry(
  server: CastEntryT,
  inFlight: PendingPatch | undefined,
  pending: PendingPatch | undefined,
): CastEntryT {
  return applyPatchToEntry(applyPatchToEntry(server, inFlight), pending)
}

function clearTimer(id: string) {
  const t = timers.get(id)
  if (t !== undefined) {
    clearTimeout(t)
    timers.delete(id)
  }
}

async function postMutation(mutation: CastMutation, keepalive = false): Promise<{ httpStatus: number; data: CastMutationResponse }> {
  let res: Response
  try {
    res = await fetch('/__cast/mutate', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(mutation),
      keepalive,
    })
  } catch (e) {
    return {
      httpStatus: 0,
      data: { ok: false, error: e instanceof Error ? `Network error: ${e.message}` : 'Network error (is the dev server running?)' },
    }
  }
  const ct = res.headers.get('content-type') ?? ''
  if (!ct.includes('json')) {
    return {
      httpStatus: res.status,
      data: { ok: false, error: `Unexpected response (HTTP ${res.status}). Saving requires the Vite dev server (npm run dev).` },
    }
  }
  try {
    const data = (await res.json()) as CastMutationResponse
    return { httpStatus: res.status, data }
  } catch {
    return { httpStatus: res.status, data: { ok: false, error: `Invalid JSON response (HTTP ${res.status})` } }
  }
}

interface CastStore {
  entries: CastEntryT[]
  revision: number
  loaded: boolean
  loading: boolean
  broken: boolean
  missing: boolean
  loadError?: string
  pending: Record<string, PendingPatch>
  inFlight: Record<string, PendingPatch>
  saveState: Record<string, EntrySaveState>
  /** Kept here, not in the component, so leaving an entry or the tab keeps them. */
  drafts: Record<string, EntryDraft>

  setDraft(id: string, draft: EntryDraft): void
  load(force?: boolean): Promise<void>
  /** Silently refreshes clean entries from disk (e.g. on window focus) without touching dirty ones. */
  refreshClean(): Promise<void>
  setField(id: string, fieldId: string, value: FieldValue | null, immediate?: boolean): void
  setMeta(id: string, meta: EntryMetaPatch, immediate?: boolean): void
  flushEntry(id: string, keepalive?: boolean): Promise<void>
  flushAll(keepalive?: boolean): void
  hasUnsavedChanges(): boolean
  /** Conflict resolution: discard local edits on `id` and accept the disk version. */
  acceptDiskVersion(id: string): void
  /** Conflict resolution: rebase local pending edits onto the disk entry's latest rev and save. */
  overwriteWithMine(id: string): Promise<void>
  /** Conflict resolution when another tab deleted the entry: recreate it with local edits. */
  recreateFromConflict(id: string): Promise<CastEntryT | undefined>
  addEntry(name: string, kinds: EntryKind[], authorNote?: string): Promise<{ ok: true; entry: CastEntryT } | { ok: false; error: string }>
  deleteEntry(id: string): Promise<{ ok: true } | { ok: false; error: string }>
}

export const useCastStore = create<CastStore>((set, get) => ({
  entries: [],
  revision: 0,
  loaded: false,
  loading: false,
  broken: false,
  missing: false,
  loadError: undefined,
  pending: {},
  inFlight: {},
  saveState: {},
  drafts: {},

  setDraft(id, draft) {
    set((s) => ({ drafts: { ...s.drafts, [id]: { ...s.drafts[id], ...draft } } }))
  },

  async load(force = false) {
    const s = get()
    if (s.loading || (s.loaded && !force)) return
    set({ loading: true, loadError: undefined })
    try {
      const res = await fetch('/__cast', { cache: 'no-store' })
      const ct = res.headers.get('content-type') ?? ''
      if (!res.ok || !ct.includes('json')) {
        set({
          loading: false,
          loaded: true,
          loadError: `Could not reach /__cast (HTTP ${res.status}). Start the app with \`npm run dev\`.`,
        })
        return
      }
      const data = (await res.json()) as CastLoadResponse
      if (data.broken) {
        set({
          loading: false,
          loaded: true,
          broken: true,
          missing: false,
          loadError: data.error ?? 'visualizer/cast-and-places.json could not be parsed.',
        })
        return
      }
      if (!data.file) {
        set({ loading: false, loaded: true, broken: false, missing: true, entries: [], revision: 0 })
        return
      }
      set({
        loading: false,
        loaded: true,
        broken: false,
        missing: false,
        loadError: undefined,
        entries: data.file.entries,
        revision: data.file.revision,
      })
    } catch (e) {
      set({
        loading: false,
        loaded: true,
        loadError: e instanceof Error ? e.message : String(e),
      })
    }
  },

  async refreshClean() {
    const s = get()
    if (!s.loaded || s.loading || s.broken || s.missing) return
    try {
      const res = await fetch('/__cast', { cache: 'no-store' })
      if (!res.ok || !(res.headers.get('content-type') ?? '').includes('json')) return
      const data = (await res.json()) as CastLoadResponse
      if (data.broken || !data.file) return
      const latest = data.file
      set((cur) => {
        // Not newer: nothing changed, or a save finished after this answer was sent.
        if (latest.revision <= cur.revision) return cur
        const byId = new Map(latest.entries.map((e) => [e.id, e]))
        const dirtyOrBusy = (id: string) =>
          !isPatchEmpty(cur.pending[id]) || !isPatchEmpty(cur.inFlight[id]) || cur.saveState[id]?.phase === 'conflict' || cur.saveState[id]?.phase === 'error'
        const merged: CastEntryT[] = []
        const seen = new Set<string>()
        for (const disk of latest.entries) {
          seen.add(disk.id)
          if (dirtyOrBusy(disk.id)) {
            const local = cur.entries.find((e) => e.id === disk.id)
            merged.push(local ?? disk)
          } else {
            merged.push(disk)
          }
        }
        // Keep any locally dirty entry even if deleted on disk so user can decide what to do.
        for (const local of cur.entries) {
          if (!seen.has(local.id) && dirtyOrBusy(local.id) && !byId.has(local.id)) {
            merged.push(local)
          }
        }
        return { entries: merged, revision: latest.revision }
      })
    } catch {
      // Quiet background sync; ignore transient focus-refresh failures.
    }
  },

  setField(id, fieldId, value, immediate = false) {
    const normalized: FieldValue | null =
      value === null || (typeof value === 'string' && value.length === 0) || (Array.isArray(value) && value.length === 0)
        ? null
        : value
    set((s) => {
      const cur = s.pending[id] ?? emptyPatch()
      const nextPatch: PendingPatch = {
        fields: { ...cur.fields, [fieldId]: normalized },
        meta: cur.meta,
      }
      const prevPhase = s.saveState[id]?.phase
      const nextSave: EntrySaveState =
        prevPhase === 'conflict' ? s.saveState[id] : { phase: 'dirty', savedAt: s.saveState[id]?.savedAt }
      return {
        pending: { ...s.pending, [id]: nextPatch },
        saveState: { ...s.saveState, [id]: nextSave },
      }
    })
    // Do not auto-flush while a conflict is unresolved; wait for the author's choice.
    if (get().saveState[id]?.phase === 'conflict') return
    clearTimer(id)
    if (immediate) {
      void get().flushEntry(id)
    } else {
      timers.set(
        id,
        setTimeout(() => {
          timers.delete(id)
          void get().flushEntry(id)
        }, DEBOUNCE_MS),
      )
    }
  },

  setMeta(id, meta, immediate = true) {
    set((s) => {
      const cur = s.pending[id] ?? emptyPatch()
      const nextPatch: PendingPatch = {
        fields: cur.fields,
        meta: { ...cur.meta, ...meta },
      }
      const prevPhase = s.saveState[id]?.phase
      const nextSave: EntrySaveState =
        prevPhase === 'conflict' ? s.saveState[id] : { phase: 'dirty', savedAt: s.saveState[id]?.savedAt }
      return {
        pending: { ...s.pending, [id]: nextPatch },
        saveState: { ...s.saveState, [id]: nextSave },
      }
    })
    if (get().saveState[id]?.phase === 'conflict') return
    clearTimer(id)
    if (immediate) {
      void get().flushEntry(id)
    } else {
      timers.set(
        id,
        setTimeout(() => {
          timers.delete(id)
          void get().flushEntry(id)
        }, DEBOUNCE_MS),
      )
    }
  },

  async flushEntry(id, keepalive = false) {
    clearTimer(id)
    const state = get()
    // Never fire a second parallel request for the same entry.
    if (state.inFlight[id] || deletingIds.has(id)) return inFlightPromises.get(id)
    if (state.saveState[id]?.phase === 'conflict') return
    const batch = state.pending[id]
    if (!batch || isPatchEmpty(batch)) return
    const serverEntry = state.entries.find((e) => e.id === id)
    if (!serverEntry) return

    // Move batch from pending -> inFlight synchronously before awaiting network.
    set((s) => {
      const nextPending = { ...s.pending }
      delete nextPending[id]
      return {
        pending: nextPending,
        inFlight: { ...s.inFlight, [id]: batch },
        saveState: { ...s.saveState, [id]: { phase: 'saving', savedAt: s.saveState[id]?.savedAt } },
      }
    })

    const mutation: CastMutation = {
      op: 'update_entry',
      id,
      baseRev: serverEntry.rev,
      fields: Object.keys(batch.fields).length > 0 ? batch.fields : undefined,
      meta: Object.keys(batch.meta).length > 0 ? batch.meta : undefined,
    }

    const work = (async () => {
      const { httpStatus, data } = await postMutation(mutation, keepalive)
      if (data.ok && data.entry) {
        const savedEntry = CastEntry.safeParse(data.entry)
        const updated = savedEntry.success ? savedEntry.data : data.entry
        let needsAnotherPass = false
        set((s) => {
          const nextInFlight = { ...s.inFlight }
          delete nextInFlight[id]
          const hasMore = !isPatchEmpty(s.pending[id])
          needsAnotherPass = hasMore
          return {
            entries: s.entries.map((e) => (e.id === id ? updated : e)),
            revision: data.revision,
            inFlight: nextInFlight,
            saveState: {
              ...s.saveState,
              [id]: hasMore ? { phase: 'dirty', savedAt: Date.now() } : { phase: 'saved', savedAt: Date.now() },
            },
          }
        })
        if (needsAnotherPass && !deletingIds.has(id)) void get().flushEntry(id, keepalive)
        return
      }

      // Restore the failed batch underneath any newer edits typed during the request.
      if (!data.ok && data.error === 'conflict' && 'entry' in data) {
        const diskEntry = data.entry
        set((s) => {
          const nextInFlight = { ...s.inFlight }
          delete nextInFlight[id]
          const restored = mergePending(batch, s.pending[id])
          return {
            revision: data.revision,
            inFlight: nextInFlight,
            pending: { ...s.pending, [id]: restored },
            saveState: {
              ...s.saveState,
              [id]: {
                phase: 'conflict',
                conflictEntry: diskEntry,
                message:
                  diskEntry === null
                    ? 'This entry was removed in another tab or on disk. Your unsaved edits are still on this page.'
                    : 'This entry was edited in another tab or on disk before your save arrived. Nothing was overwritten.',
                savedAt: s.saveState[id]?.savedAt,
              },
            },
          }
        })
        return
      }

      const message = !data.ok ? data.error : `Save failed (HTTP ${httpStatus})`
      set((s) => {
        const nextInFlight = { ...s.inFlight }
        delete nextInFlight[id]
        const restored = mergePending(batch, s.pending[id])
        return {
          inFlight: nextInFlight,
          pending: { ...s.pending, [id]: restored },
          saveState: {
            ...s.saveState,
            [id]: { phase: 'error', message, savedAt: s.saveState[id]?.savedAt },
          },
        }
      })
    })().finally(() => {
      if (inFlightPromises.get(id) === work) inFlightPromises.delete(id)
    })

    inFlightPromises.set(id, work)
    return work
  },

  flushAll(keepalive = false) {
    const s = get()
    for (const id of Object.keys(s.pending)) {
      if (s.saveState[id]?.phase === 'conflict') continue
      void get().flushEntry(id, keepalive)
    }
  },

  hasUnsavedChanges() {
    const s = get()
    for (const p of Object.values(s.pending)) if (!isPatchEmpty(p)) return true
    for (const p of Object.values(s.inFlight)) if (!isPatchEmpty(p)) return true
    for (const st of Object.values(s.saveState)) {
      if (st.phase === 'dirty' || st.phase === 'saving' || st.phase === 'error' || st.phase === 'conflict') return true
    }
    for (const e of s.entries) if (hasDraft(s.drafts[e.id], effectiveEntry(e, s.inFlight[e.id], s.pending[e.id]).name)) return true
    return false
  },

  acceptDiskVersion(id) {
    clearTimer(id)
    set((s) => {
      const disk = s.saveState[id]?.conflictEntry
      const nextPending = { ...s.pending }
      delete nextPending[id]
      const nextSave = { ...s.saveState }
      delete nextSave[id]
      const nextEntries =
        disk === null
          ? s.entries.filter((e) => e.id !== id)
          : disk !== undefined
            ? s.entries.map((e) => (e.id === id ? disk : e))
            : s.entries
      return { entries: nextEntries, pending: nextPending, saveState: nextSave }
    })
  },

  async overwriteWithMine(id) {
    const s = get()
    const disk = s.saveState[id]?.conflictEntry
    if (!disk) return
    // Adopt the disk entry as the new base (carrying its latest rev and untouched fields),
    // keeping our pending edits on top, then flush immediately.
    set((cur) => ({
      entries: cur.entries.map((e) => (e.id === id ? disk : e)),
      saveState: { ...cur.saveState, [id]: { phase: 'dirty', savedAt: cur.saveState[id]?.savedAt } },
    }))
    await get().flushEntry(id)
  },

  async recreateFromConflict(id) {
    const s = get()
    const local = s.entries.find((e) => e.id === id)
    if (!local) return undefined
    const merged = effectiveEntry(local, s.inFlight[id], s.pending[id])
    const created = await get().addEntry(merged.name, merged.kinds, merged.authorNote)
    if (!created.ok) {
      set((cur) => ({
        saveState: {
          ...cur.saveState,
          [id]: { phase: 'conflict', conflictEntry: null, message: created.error, savedAt: cur.saveState[id]?.savedAt },
        },
      }))
      return undefined
    }
    // Remove the stale deleted copy from local state (handling newId === id),
    // then copy all local fields & meta onto the recreated entry.
    const createdEntry = created.entry
    const newId = createdEntry.id
    set((cur) => {
      const nextPending = { ...cur.pending }
      delete nextPending[id]
      const nextSave = { ...cur.saveState }
      delete nextSave[id]
      const withoutStale = cur.entries.filter((e) => e.id !== id && e.id !== newId)
      return {
        entries: [...withoutStale, createdEntry],
        pending: {
          ...nextPending,
          [newId]: {
            fields: { ...merged.fields },
            meta: {
              ready: merged.ready,
              openQuestions: merged.openQuestions,
              links: merged.links,
            },
          },
        },
        saveState: { ...nextSave, [newId]: { phase: 'dirty' } },
        drafts: { ...cur.drafts, [newId]: cur.drafts[id] ?? {} },
      }
    })
    await get().flushEntry(newId)
    return get().entries.find((e) => e.id === newId) ?? createdEntry
  },

  async addEntry(name, kinds, authorNote) {
    const { data } = await postMutation({ op: 'add_entry', name, kinds, ...(authorNote ? { authorNote } : {}) })
    if (data.ok && data.entry) {
      const entry = data.entry
      set((s) => ({
        entries: [...s.entries, entry],
        revision: data.revision,
        saveState: { ...s.saveState, [entry.id]: { phase: 'saved', savedAt: Date.now() } },
      }))
      return { ok: true, entry }
    }
    return { ok: false, error: !data.ok ? data.error : 'Could not add entry' }
  },

  async deleteEntry(id) {
    clearTimer(id)
    deletingIds.add(id)
    try {
      // Wait for any in-flight save on this entry so we delete using its latest rev.
      const running = inFlightPromises.get(id)
      if (running) await running
      const current = get().entries.find((e) => e.id === id)
      if (!current) return { ok: true }
      const { data } = await postMutation({ op: 'delete_entry', id, baseRev: current.rev })
      if (data.ok) {
        set((s) => {
          const nextPending = { ...s.pending }
          delete nextPending[id]
          const nextSave = { ...s.saveState }
          delete nextSave[id]
          return {
            entries: s.entries
              .filter((e) => e.id !== id)
              .map((e) => (e.links.includes(id) ? { ...e, links: e.links.filter((l) => l !== id) } : e)),
            revision: data.revision,
            pending: nextPending,
            saveState: nextSave,
          }
        })
        return { ok: true }
      }
      if (!data.ok && data.error === 'conflict' && 'entry' in data) {
        if (data.entry === null) {
          // Already deleted in another tab.
          set((s) => {
            const nextPending = { ...s.pending }
            delete nextPending[id]
            const nextSave = { ...s.saveState }
            delete nextSave[id]
            return {
              entries: s.entries
              .filter((e) => e.id !== id)
              .map((e) => (e.links.includes(id) ? { ...e, links: e.links.filter((l) => l !== id) } : e)),
              revision: data.revision,
              pending: nextPending,
              saveState: nextSave,
            }
          })
          return { ok: true }
        }
        const latest = data.entry
        set((s) => ({
          entries: s.entries.map((e) => (e.id === id ? latest : e)),
          revision: data.revision,
        }))
        return {
          ok: false,
          error: 'This entry was updated in another tab. The latest version has been loaded; confirm removal again if you still want to delete it.',
        }
      }
      return { ok: false, error: !data.ok ? data.error : 'Could not remove entry' }
    } finally {
      deletingIds.delete(id)
    }
  },
}))

// Closing or hiding the page, from any tab: a failed save stays unsaved after the
// author has moved to another tab, so the warning can't live in the cast tab.
window.addEventListener('beforeunload', (e) => {
  const s = useCastStore.getState()
  if (!s.hasUnsavedChanges()) return
  s.flushAll(true)
  e.preventDefault()
  e.returnValue = ''
})
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden') useCastStore.getState().flushAll(true)
})
