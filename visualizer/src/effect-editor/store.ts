// The editor's state in the browser: the files as the dev server gave them, the
// author's drafts with their undo, and saving. Every call to the dev server is
// in `ask` and the two functions that use it. It lives outside the components,
// so a change of tab loses nothing, and drafts are kept in this browser until
// they are saved.
import { useMemo } from 'react'
import { create } from 'zustand'
import { change, redo, startHistory, undo, type History } from '@/components/editor/history'
import { isObject, toPointer, type Json, type Path } from '@/components/editor/pointer'
import type { Problem } from '@/components/editor/schema'
import { notesOf, problemsOf, type Has, type Kind, type World } from './rules'
import type { LoadAnswer, SaveReply } from './server'
import { changeOf, forget, fromUid, isChanged, packFile, saysTheSame, worldOf, type DiskState, type Drafts, type Uid } from './state'
import { VANILLA_PARTICLES, VANILLA_SPRITES } from './vanilla'

const KEPT = 'faetouched-visualizer-effect-editor'

async function ask<T extends { ok: boolean }>(url: string, body?: unknown): Promise<T | undefined> {
  const res = await fetch(url, body === undefined ? { cache: 'no-store' } : { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) })
  // A server without the editor's plugin answers with the page itself.
  if (!res.headers.get('Content-Type')?.includes('application/json')) return undefined
  return (await res.json()) as T
}
const askForFiles = () => ask<LoadAnswer>('/__effect-editor')
const askToSave = (state: DiskState, drafts: Drafts, uids: readonly Uid[]) => ask<SaveReply>('/__effect-editor/save', { changes: uids.map((uid) => changeOf(state, drafts, uid)) })

/** The text each draft began from, or was last saved as; null: there was no file. */
type Bases = Readonly<Record<Uid, string | null>>

interface EffectStore {
  /** `absent`: the page runs without the dev server, which alone can read the files. */
  status: 'loading' | 'ready' | 'absent' | 'error'
  error?: string
  state: DiskState | null
  history: History<Drafts>
  bases: Bases
  /** Boxes whose text is no JSON yet, by draft: such text is in no value. */
  broken: Record<Uid, Problem[]>
  /** The open file is saved at each good change, so the game shows it at once. */
  live: boolean
  saving: boolean
  saveError?: string
  savedAt?: number
  load(): Promise<void>
  /** Puts a file's value; null: the file goes; undefined: as it is on disk. */
  put(uid: Uid, value: Json | null | undefined, what: string, key?: string): void
  undo(): void
  redo(): void
  /** After the file changed outside: the draft goes over what is there now. */
  keepMine(uid: Uid): void
  setBroken(uid: Uid, path: Path, message: string | null): void
  setLive(live: boolean): void
  save(uids: readonly Uid[]): Promise<boolean>
  clearSaveError(): void
}

function kept(): { drafts: Drafts; bases: Bases } {
  try {
    const was = JSON.parse(localStorage.getItem(KEPT) ?? 'null') as Json
    if (isObject(was) && isObject(was.drafts) && isObject(was.bases)) {
      const drafts = Object.entries(was.drafts).filter(([uid, d]) => fromUid(uid) && (d === null || (isObject(d) && 'value' in d)))
      return { drafts: Object.fromEntries(drafts) as Drafts, bases: was.bases as Bases }
    }
  } catch {
    // Nothing kept, or not readable: start with the files.
  }
  return { drafts: {}, bases: {} }
}

const began = kept()
export const useEffects = create<EffectStore>((set, get) => {
  const keep = (history: History<Drafts>, bases: Bases) => {
    set({ history, bases })
    try {
      localStorage.setItem(KEPT, JSON.stringify({ drafts: history.now, bases }))
    } catch {
      // The drafts then last as long as this page.
    }
  }
  const textOf = (state: DiskState | null, uid: Uid) => (state && packFile(state, uid)?.text) ?? null

  /** New files from the server. A draft that says nothing of its own follows its file. */
  const take = (state: DiskState, saved: readonly Uid[] = []) => {
    if (JSON.stringify(state) === JSON.stringify(get().state)) return
    const { bases } = get()
    let { history } = get()
    const next = { ...bases }
    // The history may still hold a file that is no draft now: whatever was once begun is looked at.
    for (const uid of Object.keys(bases)) {
      const text = textOf(state, uid)
      if (text === (bases[uid] ?? null)) continue
      if (saved.includes(uid)) next[uid] = text
      else if (!(uid in history.now) || saysTheSame(history.now[uid]!, bases[uid] ?? null)) {
        history = forget(history, uid)
        next[uid] = text
      }
    }
    set({ state })
    keep(history, next)
  }

  return {
    status: 'loading',
    state: null,
    history: startHistory(began.drafts),
    bases: began.bases,
    broken: {},
    live: false,
    saving: false,

    async load() {
      try {
        const got = await askForFiles()
        if (!got) set({ status: 'absent' })
        else if (!got.ok) set({ status: 'error', error: got.error })
        else {
          if (!get().saving) take(got.state)
          set({ status: 'ready', error: undefined })
        }
      } catch (e) {
        // With the files already here the work goes on; the save will say what is wrong.
        if (!get().state) set({ status: 'error', error: `The dev server does not answer: ${e instanceof Error ? e.message : String(e)}` })
      }
    },

    put(uid, value, what, key) {
      const { history, bases, state } = get()
      const { [uid]: _, ...others } = history.now
      const next = value === undefined ? others : { ...history.now, [uid]: value === null ? null : { value } }
      // A file with no work of its own is taken up as it is now.
      const fresh = !(uid in bases) || value === undefined || (state !== null && !isChanged(state, history.now, uid))
      keep(change(history, next, what, key && `${uid} ${key}`), fresh ? { ...bases, [uid]: textOf(state, uid) } : bases)
    },
    undo: () => keep(undo(get().history), get().bases),
    redo: () => keep(redo(get().history), get().bases),
    keepMine: (uid) => keep(get().history, { ...get().bases, [uid]: textOf(get().state, uid) }),

    setBroken(uid, path, message) {
      const at = toPointer(path)
      const was = get().broken[uid] ?? []
      const rest = was.filter((p) => toPointer(p.path) !== at)
      if (message === null && rest.length === was.length) return
      set({ broken: { ...get().broken, [uid]: message === null ? rest : [...rest, { path, rule: 'json', message }] } })
    },
    setLive: (live) => set({ live }),

    async save(uids) {
      const { state, saving, history } = get()
      if (!state || saving || uids.length === 0) return false
      set({ saving: true, saveError: undefined })
      try {
        const got = await askToSave(state, history.now, uids)
        if (!got) throw new Error('No dev server answers here, so nothing was saved.')
        if (!got.ok) {
          // Live saving stops at the first refusal: it would only be refused again.
          set({ saving: false, live: false, saveError: `${got.error} Nothing was saved.` })
          if (got.stale) await get().load()
          return false
        }
        take(got.state, uids)
        set({ saving: false, savedAt: Date.now() })
        return true
      } catch (e) {
        set({ saving: false, live: false, saveError: e instanceof Error ? e.message : String(e) })
        return false
      }
    },
    clearSaveError: () => set({ saveError: undefined }),
  }
})

export interface Known {
  state: DiskState
  drafts: Drafts
  world: World
  has: Has
  sprites: readonly string[]
  photon: readonly string[]
}

/** For the parts of the page that are drawn once the files are here. */
export function useKnown(): Known {
  const state = useEffects((s) => s.state)
  const drafts = useEffects((s) => s.history.now)
  if (!state) throw new Error('The files are not here yet')
  const things = useMemo(() => {
    const sprites = [...state.sprites, ...VANILLA_SPRITES]
    const [s, p, x] = [new Set(sprites), new Set(VANILLA_PARTICLES), new Set(state.photon)]
    return { sprites, photon: state.photon, has: { sprite: (id: string) => s.has(id), particle: (id: string) => p.has(id), photon: (id: string) => x.has(id) } }
  }, [state])
  const world = useMemo(() => worldOf(state, drafts), [state, drafts])
  return { state, drafts, world, ...things }
}

/** Why a draft can't be saved now, in a few words; undefined: it can. */
export function stopsSaving(known: Pick<Known, 'state' | 'drafts' | 'world'>, bases: Bases, broken: Record<Uid, Problem[]>, uid: Uid): string | undefined {
  const { state, drafts, world } = known
  if ((packFile(state, uid)?.text ?? null) !== (bases[uid] ?? null)) return 'the file changed since you began: open it and say which one holds'
  if ((broken[uid]?.length ?? 0) > 0) return 'a box in it holds no JSON yet'
  const draft = drafts[uid]
  const { kind, id } = fromUid(uid)!
  const n = draft ? problemsOf(world, kind, draft.value, id).length : 0
  return n === 0 ? undefined : `${n === 1 ? 'one thing' : `${n} things`} to put right in it`
}

export const readingOf = (known: Known, kind: Kind, id: string, value: Json) => ({ problems: problemsOf(known.world, kind, value, id), notes: notesOf(known.world, kind, value, known.has) })
