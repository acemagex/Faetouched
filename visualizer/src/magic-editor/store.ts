// The editor's state in the browser: the files as the dev server gave them, the
// author's work on them with its undo, and what follows from the two. It lives
// outside the page's components, so a change of tab loses nothing, and the work
// is kept in this browser until it is saved.
import { useMemo } from 'react'
import { create } from 'zustand'
import { change, redo, startHistory, undo, type History } from '@/components/editor/history'
import { stillBroken, type BrokenText } from '@/components/editor/json-text'
import { toPointer, type Json, type Path } from '@/components/editor/pointer'
import type { FileChange } from '@/components/editor/saves'
import type { Problem } from '@/components/editor/schema'
import { full, short, type World } from './data'
import { afterSave, readWork, startWork, workText, type Work } from './drafts'
import { readWorld, type Reading } from './rules'
import type { LoadAnswer, SaveReply } from './server'
import { langOf, namesOf, worldOf, type DiskState, type Draft } from './state'

const KEPT = 'faetouched-visualizer-magic-editor'

/** Text of one draft's JSON box that is no JSON yet. */
type Broken = BrokenText & { path: Path }

interface EditorStore {
  /** `absent`: the page runs without the dev server, which alone can read the files. */
  status: 'loading' | 'ready' | 'absent' | 'error'
  error?: string
  state: DiskState | null
  history: History<Work>
  /** Boxes whose text is no JSON yet, by draft: such text is in no value. Read them with `brokenIn`. */
  broken: Record<string, readonly Broken[]>
  /** The browser would not keep the last step: its store is full, or shut off. */
  unkept: boolean
  saving: boolean
  saveError?: string
  savedAt?: number
  load(): Promise<void>
  /** Takes over what another window of the editor has done since, as a step of its own. */
  sync(): void
  edit(next: (work: Work) => Work, what: string, key?: string): void
  /** An edit that makes drafts; gives the uid of the one to open. */
  begin(next: (work: Work) => { work: Work; uid: string }, what: string): string
  undo(): void
  redo(): void
  setBroken(uid: string, path: Path, text: BrokenText | null): void
  /** Forgets every such text of a draft. */
  clearBroken(uid: string): void
  save(changes: readonly FileChange[], drafts: readonly Draft[]): Promise<boolean>
  clearSaveError(): void
}

/** The kept text as this window last read or wrote it. Another one there is another window's. */
let mine: string | null = null
function kept(): Work {
  try {
    mine = localStorage.getItem(KEPT)
    return readWork(mine) ?? startWork()
  } catch {
    return startWork()
  }
}
/** False where the browser refuses; the work then lasts as long as this page. */
function keep(work: Work): boolean {
  const text = workText(work)
  try {
    localStorage.setItem(KEPT, text)
    mine = text
    return true
  } catch {
    return false
  }
}
/** The work another window has kept since this one last looked. */
function elsewhere(): Work | undefined {
  try {
    const text = localStorage.getItem(KEPT)
    if (text === mine) return undefined
    mine = text
    return readWork(text)
  } catch {
    return undefined
  }
}

/** The texts that still count, as problems at their fields. */
export const brokenIn = (texts: readonly Broken[] | undefined, value: Json): Problem[] => stillBroken(texts ?? [], value).map(({ path, message }) => ({ path, rule: 'json', message }))

async function ask<T extends { ok: boolean }>(url: string, body?: unknown): Promise<T | undefined> {
  const res = await fetch(url, body === undefined ? { cache: 'no-store' } : { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) })
  // A server without the editor's plugin answers with the page itself.
  if (!res.headers.get('Content-Type')?.includes('application/json')) return undefined
  return (await res.json()) as T
}

/** Every step ends here: the work as it now is, kept. */
function go(history: History<Work>): void {
  useEditor.setState({ history, unkept: !keep(history.now) })
}

export const useEditor = create<EditorStore>((set, get) => ({
  status: 'loading',
  state: null,
  history: startHistory(kept()),
  broken: {},
  unkept: false,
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

  sync() {
    const other = elsewhere()
    if (other) set({ history: change(get().history, other, 'Work in another window', 'elsewhere') })
  },
  edit(next, what, key) {
    get().sync()
    go(change(get().history, next(get().history.now), what, key))
  },
  begin(next, what) {
    get().sync()
    const made = next(get().history.now)
    go(change(get().history, made.work, what))
    return made.uid
  },
  undo() {
    get().sync()
    go(undo(get().history))
  },
  redo() {
    get().sync()
    go(redo(get().history))
  },

  setBroken(uid, path, text) {
    const at = toPointer(path)
    const before = get().broken[uid] ?? []
    const rest = before.filter((b) => toPointer(b.path) !== at)
    if (text || rest.length < before.length) set({ broken: { ...get().broken, [uid]: text ? [...rest, { ...text, path }] : rest } })
  },
  clearBroken(uid) {
    if (get().broken[uid]?.length) set({ broken: { ...get().broken, [uid]: [] } })
  },

  async save(changes, drafts) {
    const { state, saving } = get()
    if (!state || saving) return false
    set({ saving: true, saveError: undefined })
    try {
      const got = await ask<SaveReply>('/__magic-editor/save', { changes })
      if (!got) {
        set({ saving: false, saveError: 'No dev server answers here, so nothing was saved.' })
        return false
      }
      if (!got.ok) {
        set({ saving: false, saveError: got.error })
        // Whatever stands on disk now, the page is to show it.
        await get().load()
        return false
      }
      get().sync()
      if (drafts.length > 0) go(afterSave(get().history, state, got.state, drafts))
      set({ saving: false, state: got.state, savedAt: Date.now() })
      return true
    } catch (e) {
      set({ saving: false, saveError: `The dev server gave no answer (${e instanceof Error ? e.message : String(e)}). Whether it saved shows when it runs again.` })
      return false
    }
  },
  clearSaveError: () => set({ saveError: undefined }),
}))

/** Hears of the work in other windows of the editor; gives back what ends that. */
export function watchWindows(): () => void {
  const { sync } = useEditor.getState()
  const heard = (e: StorageEvent) => e.key === KEPT && sync()
  sync()
  window.addEventListener('storage', heard)
  window.addEventListener('focus', sync)
  return () => {
    window.removeEventListener('storage', heard)
    window.removeEventListener('focus', sync)
  }
}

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
