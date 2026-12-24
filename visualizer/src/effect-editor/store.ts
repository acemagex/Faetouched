// The editor's state in the browser: the files as the dev server gave them, the
// author's drafts with their undo, and saving. Every call to the dev server is
// in `ask` and the two functions that use it. It lives outside the components,
// so a change of tab loses nothing, and drafts are kept in this browser until
// they are saved.
import { useMemo } from 'react'
import { create } from 'zustand'
import { change, redo, startHistory, undo, type History } from '@/components/editor/history'
import type { BrokenText } from '@/components/editor/json-text'
import { getAt, isObject, sameJson, toPointer, type Json, type Path } from '@/components/editor/pointer'
import type { Problem } from '@/components/editor/schema'
import { notesOf, problemsOf, type Has, type Kind, type World } from './rules'
import type { LoadAnswer, SaveReply } from './server'
import { afterSave, changeOf, follow, fromUid, isStale, keepOver, putDraft, worldOf, type DiskState, type Drafts, type Uid, type Work } from './state'
import { VANILLA_PARTICLES, VANILLA_SPRITES } from './vanilla'

const KEPT = 'faetouched-visualizer-effect-editor'

async function ask<T extends { ok: boolean }>(url: string, body?: unknown): Promise<T | undefined> {
  const res = await fetch(url, body === undefined ? { cache: 'no-store' } : { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) })
  // A server without the editor's plugin answers with the page itself.
  if (!res.headers.get('Content-Type')?.includes('application/json')) return undefined
  return (await res.json()) as T
}
const askForFiles = () => ask<LoadAnswer>('/__effect-editor')
const askToSave = (state: DiskState, drafts: Drafts, uids: readonly Uid[], live: boolean) => ask<SaveReply>('/__effect-editor/save', { live, changes: uids.map((uid) => changeOf(state, drafts, uid)) })

/** Text of one draft's JSON box that is no JSON yet. */
type Broken = BrokenText & { path: Path }

interface EffectStore {
  /** `absent`: the page runs without the dev server, which alone can read the files. */
  status: 'loading' | 'ready' | 'absent' | 'error'
  error?: string
  state: DiskState | null
  history: History<Work>
  /** Boxes whose text is no JSON yet, by draft: such text is in no value. Read them with `brokenIn`. */
  broken: Record<Uid, readonly Broken[]>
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
  /** After the file changed outside: the draft goes over what is there now, by hand, so that the comparison is seen. */
  keepMine(uid: Uid): void
  setBroken(uid: Uid, path: Path, text: BrokenText | null): void
  setLive(live: boolean): void
  /** `atEdit`: live saving asks. */
  save(uids: readonly Uid[], atEdit?: boolean): Promise<boolean>
  clearSaveError(): void
}

function kept(): Work {
  try {
    const was = JSON.parse(localStorage.getItem(KEPT) ?? 'null') as Json
    if (isObject(was) && isObject(was.drafts) && isObject(was.bases)) {
      const drafts = Object.entries(was.drafts).filter(([uid, d]) => fromUid(uid) && (d === null || (isObject(d) && 'value' in d)))
      return { drafts: Object.fromEntries(drafts) as Drafts, bases: was.bases as Work['bases'] }
    }
  } catch {
    // Nothing kept, or not readable: start with the files.
  }
  return { drafts: {}, bases: {} }
}

/** What a JSON box shows; a particle's options have no place of their own. */
function under(value: Json | undefined, path: Path): Json | undefined {
  if (path.at(-1) !== 'options') return getAt(value, path)
  const particle = getAt(value, path.slice(0, -1))
  if (!isObject(particle)) return undefined
  const { type: _, ...options } = particle
  return Object.keys(options).length > 0 ? options : undefined
}
/** The texts that still count, as problems at their fields: once another value stands there (undo, a layer taken out), its text is gone. */
export const brokenIn = (texts: readonly Broken[] | undefined, value: Json | undefined): Problem[] =>
  (texts ?? []).filter((t) => sameJson(under(value, t.path), t.over)).map(({ path, message }) => ({ path, rule: 'json', message }))

export const useEffects = create<EffectStore>((set, get) => {
  const keep = (history: History<Work>) => {
    set({ history })
    try {
      localStorage.setItem(KEPT, JSON.stringify(history.now))
    } catch {
      // The drafts then last as long as this page.
    }
  }
  /** Counts the saves begun and ended: files read before one of them are old news. */
  let turn = 0

  return {
    status: 'loading',
    state: null,
    history: startHistory(kept()),
    broken: {},
    live: false,
    saving: false,

    async load() {
      const asked = turn
      try {
        const got = await askForFiles()
        if (!got) set({ status: 'absent' })
        else if (!got.ok) set({ status: 'error', error: got.error })
        else {
          if (turn === asked && !get().saving && JSON.stringify(got.state) !== JSON.stringify(get().state)) {
            set({ state: got.state })
            keep(follow(get().history, got.state))
          }
          set({ status: 'ready', error: undefined })
        }
      } catch (e) {
        // With the files already here the work goes on; the save will say what is wrong.
        if (!get().state) set({ status: 'error', error: `The dev server does not answer: ${e instanceof Error ? e.message : String(e)}` })
      }
    },

    put(uid, value, what, key) {
      const { history, state } = get()
      keep(change(history, putDraft(state, history.now, uid, value), what, key && `${uid} ${key}`))
    },
    undo: () => keep(undo(get().history)),
    redo: () => keep(redo(get().history)),
    keepMine(uid) {
      const { history, state } = get()
      set({ live: false })
      keep({ ...history, now: keepOver(state, history.now, uid) })
    },

    setBroken(uid, path, text) {
      const at = toPointer(path)
      const was = get().broken[uid] ?? []
      const rest = was.filter((p) => toPointer(p.path) !== at)
      if (!text && rest.length === was.length) return
      set({ broken: { ...get().broken, [uid]: text ? [...rest, { ...text, path }] : rest } })
    },
    setLive: (live) => set({ live }),

    async save(uids, atEdit = false) {
      const { state, saving, history } = get()
      if (!state || saving || uids.length === 0) return false
      turn++
      set({ saving: true, saveError: undefined })
      try {
        const got = await askToSave(state, history.now.drafts, uids, atEdit)
        if (!got) throw new Error('No dev server answers here, so nothing was saved.')
        if (!got.ok) {
          // Live saving stops at the first refusal: it would only be refused again.
          set({ saving: false, live: false, saveError: got.error })
          await get().load()
          return false
        }
        turn++
        set({ state: got.state, saving: false, savedAt: Date.now() })
        keep(afterSave(get().history, state, got.state, uids))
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
  const drafts = useEffects((s) => s.history.now.drafts)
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
export function stopsSaving({ state, world }: Pick<Known, 'state' | 'world'>, work: Work, broken: EffectStore['broken'], uid: Uid): string | undefined {
  if (isStale(state, work, uid)) return 'the file changed since you began: open it and say which one holds'
  const draft = work.drafts[uid]
  if (brokenIn(broken[uid], draft?.value).length > 0) return 'a box in it holds no JSON yet'
  const { kind, id } = fromUid(uid)!
  const n = draft ? problemsOf(world, kind, draft.value, id).length : 0
  return n === 0 ? undefined : `${n === 1 ? 'one thing' : `${n} things`} to put right in it`
}

export const readingOf = (known: Known, kind: Kind, id: string, value: Json) => ({ problems: problemsOf(known.world, kind, value, id), notes: notesOf(known.world, kind, value, known.has) })
