// The editor's state in the browser: the files as the dev server gave them, the
// author's work on them with its undo, and what follows from the two. It lives
// outside the page's components, so a change of tab loses nothing, and the work
// is kept in this browser until it is saved.
import { useMemo } from 'react'
import { create } from 'zustand'
import { change, redo, startHistory, undo, type History } from '@/components/editor/history'
import { toPointer, type Path } from '@/components/editor/pointer'
import type { Problem } from '@/components/editor/schema'
import { full, short, type World } from './data'
import { afterSave, readWork, startWork, workText, type Work } from './drafts'
import { readWorld, type Reading } from './rules'
import type { LoadAnswer, SaveReply } from './server'
import { langOf, namesOf, worldOf, type Change, type DiskState, type Draft } from './state'

const KEPT = 'faetouched-visualizer-magic-editor'

interface EditorStore {
  /** `absent`: the page runs without the dev server, which alone can read the files. */
  status: 'loading' | 'ready' | 'absent' | 'error'
  error?: string
  state: DiskState | null
  history: History<Work>
  /** Boxes whose text is no JSON yet, by draft: such text is in no value. */
  broken: Record<string, Problem[]>
  saving: boolean
  saveError?: string
  savedAt?: number
  load(): Promise<void>
  edit(next: (work: Work) => Work, what: string, key?: string): void
  undo(): void
  redo(): void
  setBroken(uid: string, path: Path, message: string | null): void
  save(changes: readonly Change[], drafts: readonly Draft[]): Promise<boolean>
  clearSaveError(): void
}

function kept(): Work {
  try {
    return readWork(localStorage.getItem(KEPT)) ?? startWork()
  } catch {
    return startWork()
  }
}
function keep(work: Work): void {
  try {
    localStorage.setItem(KEPT, workText(work))
  } catch {
    // The work then lasts as long as this page.
  }
}

async function ask<T extends { ok: boolean }>(url: string, body?: unknown): Promise<T | undefined> {
  const res = await fetch(url, body === undefined ? { cache: 'no-store' } : { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) })
  // A server without the editor's plugin answers with the page itself.
  if (!res.headers.get('Content-Type')?.includes('application/json')) return undefined
  return (await res.json()) as T
}

export const useEditor = create<EditorStore>((set, get) => ({
  status: 'loading',
  state: null,
  history: startHistory(kept()),
  broken: {},
  saving: false,

  async load() {
    try {
      const got = await ask<LoadAnswer>('/__magic-editor')
      if (!got) set({ status: 'absent' })
      else if (!got.ok) set({ status: 'error', error: got.error })
      else {
        // Asked again when the window comes back: the same files stay the same objects, so nothing is worked out anew.
        const same = JSON.stringify(got.state) === JSON.stringify(get().state)
        set(same ? { status: 'ready', error: undefined } : { status: 'ready', error: undefined, state: got.state })
      }
    } catch (e) {
      // With the files already here the work goes on; the save will say what is wrong.
      if (!get().state) set({ status: 'error', error: `The dev server does not answer: ${e instanceof Error ? e.message : String(e)}` })
    }
  },

  edit(next, what, key) {
    const history = change(get().history, next(get().history.now), what, key)
    keep(history.now)
    set({ history })
  },
  undo() {
    const history = undo(get().history)
    keep(history.now)
    set({ history })
  },
  redo() {
    const history = redo(get().history)
    keep(history.now)
    set({ history })
  },

  setBroken(uid, path, message) {
    const at = toPointer(path)
    const rest = (get().broken[uid] ?? []).filter((p) => toPointer(p.path) !== at)
    if (message === null && rest.length === (get().broken[uid]?.length ?? 0)) return
    set({ broken: { ...get().broken, [uid]: message === null ? rest : [...rest, { path, rule: 'json', message }] } })
  },

  async save(changes, drafts) {
    const { state, saving } = get()
    if (!state || saving) return false
    set({ saving: true, saveError: undefined })
    try {
      const got = await ask<SaveReply>('/__magic-editor/save', { changes })
      if (!got) throw new Error('No dev server answers here, so nothing was saved.')
      if (!got.ok) {
        set({ saving: false, saveError: `${got.error} Nothing was saved.` })
        if (got.stale) await get().load()
        return false
      }
      const history = drafts.length > 0 ? afterSave(get().history, state, got.state, drafts) : get().history
      keep(history.now)
      set({ saving: false, state: got.state, history, savedAt: Date.now() })
      return true
    } catch (e) {
      set({ saving: false, saveError: e instanceof Error ? e.message : String(e) })
      return false
    }
  },
  clearSaveError: () => set({ saveError: undefined }),
}))

/** The words the game shows for a stat: "shots". */
export function statWords(state: DiskState, stat: string): string {
  const word = langOf(state.ownLang)[`cantrip.stat.${full(stat).replace(':', '.')}`]
  return typeof word === 'string' ? word : short(full(stat)).replaceAll('_', ' ')
}

export interface Known {
  state: DiskState
  work: Work
  world: World
  /** Every file as Cantrip would read it, the drafts among them. */
  reading: Reading
  /** Names from the language file, by `<kind> <id>`. */
  names: ReadonlyMap<string, string>
}

let last: Known | undefined
/** What follows from the files and the work; worked out once for all who ask. */
function known(state: DiskState, work: Work): Known {
  if (last?.state === state && last.work.drafts === work.drafts) return last.work === work ? last : (last = { ...last, work })
  const world = worldOf(state, work.drafts)
  return (last = { state, work, world, reading: readWorld(world), names: namesOf(state, work.drafts) })
}
/** For the parts of the page that are drawn once the files are here. */
export function useKnown(): Known {
  const state = useEditor((s) => s.state)
  const work = useEditor((s) => s.history.now)
  if (!state) throw new Error('The files are not here yet')
  return useMemo(() => known(state, work), [state, work])
}
