// One editor's state in the browser: the files the dev server gave, the author's drafts over them (session.ts),
// what the mod's own loader says of them, and the saves. createEditor('magic') makes one; it lives as
// long as the page, so nothing is lost when the author looks at another tab, and its drafts are kept in this browser.
import { create, type StoreApi, type UseBoundStore } from 'zustand'
import { idFault } from './ids.ts'
import { isObject, sameJson, type Json } from './json.ts'
import { problems, type Problem } from './plain.ts'
import { Schemas, starter } from './schema.ts'
import { change, changes, EMPTY_SESSION, fileKey, isStale, keepDrafts, keptDrafts, prune, rebase, redo, undo, valueNow, type Disk, type DiskFile, type Draft, type Session } from './session.ts'
import type { CheckAnswer, FileChange, JudgeState, Loaded, SaveAnswer, SavedNote, Verdict } from './wire.ts'

const ASK_MS = 700
/** How often a check that is being got ready is looked at again. */
const BUSY_MS = 3000

export interface EditorState {
  /** off: a built copy without the dev server, where nothing can be read or saved. */
  status: 'loading' | 'ready' | 'off' | 'error'
  error?: string
  loaded: Loaded | null
  schemas: Schemas | null
  /** The files the editor writes, by "kind|id". */
  disk: Disk
  /** The files of the layers below: shown, copied from, never written. */
  lower: Disk
  session: Session
  /** Whether the browser could keep the drafts. */
  kept: boolean
  judge: JudgeState
  /** What the mod's loader made of the drafts, and of which. */
  verdict: Verdict | null
  asking: boolean
  saving: boolean
  answer: SaveAnswer | null
  saves: SavedNote[]

  load(): Promise<void>
  /** The value a file has now, drafts included: undefined if there is none. */
  value(kind: string, id: string): Json | undefined
  /** Every ID of a kind there is now, drafts included. */
  ids(kind: string): string[]
  /** What the schemas find wrong with a file as it is now. */
  problems(kind: string, id: string): Problem[]
  /** Changes a file. `fold`: the box being typed in, so that typing on is one step to undo. */
  edit(kind: string, id: string, label: string, change: (value: Json) => Json, fold?: string): void
  /** A new file with what its kind needs, empty where only the author can say. */
  add(kind: string, id: string, value?: Json, from?: string): string | null
  rename(kind: string, id: string, to: string): string | null
  remove(kind: string, id: string): void
  /** Drops a file's draft: it is as on disk again. */
  discard(keys: readonly string[]): void
  undo(): void
  redo(): void
  /** The drafts that would change a file. */
  changed(): Draft[]
  ask(): Promise<void>
  /** Gets the mod's own loader ready (a build, where it has one). */
  prepare(): Promise<void>
  save(keys: readonly string[], label: string): Promise<SaveAnswer>
  undoSave(id: string): Promise<SaveAnswer>
  /** Goes on from the file as it is on disk now, keeping what the draft says. */
  keepMine(key: string): void
  clearAnswer(): void
}

export type Editor = UseBoundStore<StoreApi<EditorState>> & { readonly sourceName: string }

async function post<T>(url: string, body: unknown): Promise<T> {
  const res = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) })
  if (!(res.headers.get('content-type') ?? '').includes('json')) throw new Error(`The dev server gave no answer (HTTP ${res.status}). Is it running?`)
  const got = (await res.json()) as T & { error?: unknown }
  if (!res.ok) throw new Error(typeof got.error === 'string' ? got.error : `HTTP ${res.status}`)
  return got
}

export function createEditor(name: string): Editor {
  const prefix = `faetouched-editor-${name}`
  const url = `/__files/${name}`
  /** The schemas' findings by value: a value never changes, so neither do they. */
  const found = new WeakMap<object, Problem[]>()
  let timer: ReturnType<typeof setTimeout> | undefined
  let asked = 0

  const split = (files: readonly DiskFile[], layers: Loaded['layers']): { disk: Disk; lower: Disk } => {
    const top = layers.find((l) => l.write)?.id
    const disk: Record<string, DiskFile> = {}
    const lower: Record<string, DiskFile> = {}
    // In the layers' order, the lowest first, so that the last of the lower ones stays.
    for (const f of files) (f.layer === top ? disk : lower)[fileKey(f.kind, f.id)] = f
    return { disk, lower }
  }
  const readKept = () => {
    try {
      return keptDrafts(localStorage, prefix)
    } catch {
      return EMPTY_SESSION
    }
  }

  const store = create<EditorState>((set, get) => {
    const put = (next: Session) => {
      const { session: old, disk, lower, kept } = get()
      const session = { ...next, drafts: prune(next.drafts, disk, lower) }
      set({ session, answer: null })
      try {
        // After a failure all of them are written again.
        keepDrafts(localStorage, prefix, kept ? old.drafts : {}, session.drafts)
        set({ kept: true })
      } catch {
        set({ kept: false })
      }
      clearTimeout(timer)
      timer = setTimeout(() => void get().ask(), ASK_MS)
    }
    const begin = (kind: string, id: string): Draft => {
      const { session, disk, lower } = get()
      const key = fileKey(kind, id)
      const draft = session.drafts[key]
      // Taken out, with the same file in a layer below: what shows is that one, and a change makes a copy of it.
      if (draft) return draft.value === null ? { ...draft, value: lower[key]?.value ?? null } : draft
      return { kind, id, value: valueNow(key, {}, disk, lower) ?? null, base: disk[key]?.rev ?? null }
    }
    const step = (label: string, drafts: Record<string, Draft | undefined>, fold?: string) => put(change(get().session, label, drafts, Date.now(), fold))
    const wire = (d: Draft): FileChange => ({ kind: d.kind, id: d.id, value: d.value, base: d.base })
    /** Takes in what a save or a save taken back left on disk. */
    const settle = (a: SaveAnswer) => {
      if (!a.ok) {
        set({ answer: a, ...(a.judge ? { judge: a.judge } : {}) })
        return
      }
      const { disk, session } = get()
      const next: Record<string, DiskFile> = { ...disk }
      const written = a.files.map((f) => {
        const key = fileKey(f.kind, f.id)
        if (f.file) next[key] = f.file
        else delete next[key]
        return { key, kind: f.kind, id: f.id, before: disk[key], after: f.file ?? undefined }
      })
      set({ disk: next, saves: a.saves })
      put(rebase(session, written))
      set({ answer: a })
    }

    return {
      status: 'loading',
      loaded: null,
      schemas: null,
      disk: {},
      lower: {},
      session: readKept(),
      kept: true,
      judge: { ready: false },
      verdict: null,
      asking: false,
      saving: false,
      answer: null,
      saves: [],

      async load() {
        let got: Loaded
        try {
          const res = await fetch(url, { cache: 'no-store' })
          if (!(res.headers.get('content-type') ?? '').includes('json')) {
            set({ status: 'off', error: `No answer from ${url} (HTTP ${res.status}).` })
            return
          }
          const body = (await res.json()) as Loaded & { error?: string }
          if (!res.ok) throw new Error(body.error ?? `HTTP ${res.status}`)
          got = body
        } catch (e) {
          set({ status: 'error', error: e instanceof Error ? e.message : String(e) })
          return
        }
        const old = get().loaded
        // The schemas' findings hang on a value and on the schemas: new ones only when these changed.
        const same = old && JSON.stringify(old.schemas) === JSON.stringify(got.schemas)
        set({ status: 'ready', error: undefined, loaded: got, schemas: same ? get().schemas : new Schemas(got.schemas), ...split(got.files, got.layers), saves: got.saves, judge: got.judge })
        const { session, disk, lower } = get()
        const drafts = prune(session.drafts, disk, lower)
        if (drafts !== session.drafts) put({ ...session, drafts })
        void get().ask()
      },

      value(kind, id) {
        const { session, disk, lower } = get()
        return valueNow(fileKey(kind, id), session.drafts, disk, lower)
      },

      ids(kind) {
        const { session, disk, lower } = get()
        const keys = new Set([...Object.keys(lower), ...Object.keys(disk), ...Object.keys(session.drafts)].filter((k) => k.startsWith(`${kind}|`)))
        for (const [key, d] of Object.entries(session.drafts)) if (d.value === null && !lower[key]) keys.delete(key)
        return [...keys].map((k) => k.slice(kind.length + 1)).sort()
      },

      problems(kind, id) {
        const { schemas, loaded, session, disk } = get()
        const key = fileKey(kind, id)
        const value = get().value(kind, id)
        if (value === undefined && !session.drafts[key] && disk[key]?.error) return [{ at: [], text: `The file is no JSON: ${disk[key].error}` }]
        if (!schemas || !loaded || !isObject(value)) return []
        let list = found.get(value)
        if (!list) found.set(value, (list = problems(schemas, schemas.root(loaded.kinds[kind]), value)))
        return list
      },

      edit(kind, id, label, make, fold) {
        const draft = begin(kind, id)
        if (draft.value === null) return
        const value = make(draft.value)
        if (!sameJson(value, draft.value)) step(label, { [fileKey(kind, id)]: { ...draft, value } }, fold && `${kind}|${id} ${fold}`)
      },

      add(kind, id, value, from) {
        const { schemas, loaded, disk, lower, session } = get()
        const key = fileKey(kind, id)
        if (!schemas || !loaded) return 'The files are not loaded yet.'
        const fault = idFault(id)
        if (fault) return fault
        if (get().value(kind, id) !== undefined && !get().lower[key]) return `There is a ${kind.replace(/_/g, ' ')} ${id} already.`
        if (session.drafts[key]?.value || disk[key]) return `There is a ${kind.replace(/_/g, ' ')} ${id} already.`
        step(`New ${kind.replace(/_/g, ' ')} ${id}`, { [key]: { kind, id, value: value ?? lower[key]?.value ?? starter(schemas, schemas.root(loaded.kinds[kind])), base: null, ...(from ? { from } : {}) } })
        return null
      },

      rename(kind, id, to) {
        const { disk, lower, session } = get()
        const key = fileKey(kind, id)
        const next = fileKey(kind, to)
        const draft = session.drafts[key]
        if (!draft || disk[key]) return 'Only a file that is not saved yet can take another ID: others may name this one.'
        if (id === to) return null
        if (session.drafts[next]?.value || disk[next] || lower[next]) return `There is a ${kind.replace(/_/g, ' ')} ${to} already.`
        step(`ID ${to}`, { [key]: undefined, [next]: { ...draft, id: to } })
        return null
      },

      remove(kind, id) {
        const key = fileKey(kind, id)
        const { disk } = get()
        step(`Take out ${id}`, { [key]: disk[key] ? { kind, id, value: null, base: disk[key].rev } : undefined })
      },

      discard(keys) {
        step(keys.length === 1 ? `Drop the changes of ${keys[0].split('|')[1]}` : 'Drop the changes', Object.fromEntries(keys.map((k) => [k, undefined])))
      },

      // Not while a save is on its way: its answer is about the drafts it was sent.
      undo() {
        if (!get().saving) put(undo(get().session))
      },
      redo() {
        if (!get().saving) put(redo(get().session))
      },

      changed() {
        return changes(get().session, get().disk)
      },

      async ask() {
        if (get().judge.none || get().status !== 'ready') return
        const mine = ++asked
        const files = get().changed().map(wire)
        set({ asking: true })
        try {
          const a = await post<CheckAnswer>(`${url}/check`, { files })
          if (mine !== asked) return
          set({ asking: false, judge: a.judge, verdict: a.verdict ?? null })
          // It is being got ready, which can take its time: asked again until it is.
          if (a.judge.busy) {
            clearTimeout(timer)
            timer = setTimeout(() => void get().ask(), BUSY_MS)
          }
        } catch (e) {
          if (mine === asked) set({ asking: false, verdict: null, judge: { ready: false, why: e instanceof Error ? e.message : String(e) } })
        }
      },

      async prepare() {
        set({ judge: { ...get().judge, busy: true } })
        try {
          set({ judge: await post<JudgeState>(`${url}/ready`, {}) })
        } catch (e) {
          set({ judge: { ready: false, why: e instanceof Error ? e.message : String(e) } })
          return
        }
        void get().ask()
      },

      async save(keys, label) {
        const files = get().changed().filter((d) => keys.includes(fileKey(d.kind, d.id))).map(wire)
        set({ saving: true, answer: null })
        let a: SaveAnswer
        try {
          a = await post<SaveAnswer>(`${url}/save`, { files, label })
        } catch (e) {
          a = { ok: false, error: `Not saved: ${e instanceof Error ? e.message : String(e)}` }
        }
        settle(a)
        set({ saving: false })
        return a
      },

      async undoSave(id) {
        set({ saving: true, answer: null })
        let a: SaveAnswer
        try {
          a = await post<SaveAnswer>(`${url}/undo`, { save: id })
        } catch (e) {
          a = { ok: false, error: `Not taken back: ${e instanceof Error ? e.message : String(e)}` }
        }
        settle(a)
        set({ saving: false })
        return a
      },

      keepMine(key) {
        const { session, disk } = get()
        const draft = session.drafts[key]
        if (draft && isStale(draft, disk[key])) step('Keep my version', { [key]: { ...draft, base: disk[key]?.rev ?? null } })
      },

      clearAnswer() {
        set({ answer: null })
      },
    }
  })
  return Object.assign(store, { sourceName: name })
}
