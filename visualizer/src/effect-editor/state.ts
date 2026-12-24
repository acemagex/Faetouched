// The files as the dev server hands them over, and what the author has made of
// them. No Node module here: the browser, the server and the tests use it.
//
// Each step of the undo history holds values and, beside each, the text it was
// begun from. After a save every earlier step says outright what the saved
// files held then (afterSave): so an undo leads back to it, as a change like
// any other, and a step begun from a text that is gone shows itself as such.
import { isObject, sameJson, type Json } from '../components/editor/pointer.ts'
import type { History } from '../components/editor/history.ts'
import { parseJsonText, toJsonText } from '../components/editor/json-text.ts'
import type { SchemaFiles } from '../components/editor/schema.ts'
import { full, problemsOf, type Kind, type World } from './rules.ts'

export const PACK_ASSETS = 'minecraft/kubejs/assets'
const FOLDER: Record<Kind, string> = { effect: 'heddle_effects', layer: 'heddle_layers' }

export interface DiskFile {
  /** From the repository's root. */
  path: string
  kind: Kind
  id: string
  text: string
  /** Inside a mod of the suite: to look at and copy, never written. */
  own: boolean
}
export interface DiskState {
  schemas: SchemaFiles
  files: DiskFile[]
  /** Pictures and Photon effects of the pack and the suite, beside vanilla's (vanilla.ts). */
  sprites: string[]
  photon: string[]
}
export interface Change {
  file: string
  before: string | null
  after: string | null
}

/** `effect faetouched:ember`. */
export type Uid = string
export const uidOf = (kind: Kind, id: string): Uid => `${kind} ${id}`
export function fromUid(uid: string): { kind: Kind; id: string } | null {
  const [kind, id] = uid.split(' ')
  return (kind === 'effect' || kind === 'layer') && id ? { kind, id } : null
}

/** `faetouched/heddle_effects/ember/bolt.json` under an assets folder, both ways. */
export function assetPath(kind: Kind, id: string): string {
  const [ns, path] = id.split(':')
  return `${ns}/${FOLDER[kind]}/${path}.json`
}
export function fromAssetPath(path: string): { kind: Kind; id: string } | null {
  const [, ns, folder, rest] = /^([a-z0-9_.-]+)\/(heddle_effects|heddle_layers)\/([a-z0-9_./-]+)\.json$/.exec(path) ?? []
  if (!ns || !rest || [ns, ...rest.split('/')].some((s) => s === '' || s === '.' || s === '..')) return null
  return { kind: folder === FOLDER.effect ? 'effect' : 'layer', id: `${ns}:${rest}` }
}
export const packPath = (kind: Kind, id: string): string => `${PACK_ASSETS}/${assetPath(kind, id)}`
/** What a path holds that the editor may write; null for any other path. */
export const writable = (file: string): { kind: Kind; id: string } | null => (file.startsWith(`${PACK_ASSETS}/`) ? fromAssetPath(file.slice(PACK_ASSETS.length + 1)) : null)

export type Parsed = { value: Json } | { broken: string }
export function parsed(text: string): Parsed {
  try {
    return { value: parseJsonText(text) }
  } catch (e) {
    return { broken: e instanceof Error ? e.message : String(e) }
  }
}
const once = new WeakMap<DiskFile, Parsed>()
export function valueOf(file: DiskFile): Parsed {
  let v = once.get(file)
  if (!v) once.set(file, (v = parsed(file.text)))
  return v
}

/** Each file the author has touched: its value, or null for one that goes. */
export type Drafts = Readonly<Record<Uid, { value: Json } | null>>

/** The drafts, and the text each began from or was last saved as (null: there was no file). */
export interface Work {
  readonly drafts: Drafts
  readonly bases: Readonly<Record<Uid, string | null>>
}

const without = <T>(o: Readonly<Record<string, T>>, key: string): Record<string, T> => {
  const { [key]: _, ...rest } = o
  return rest
}
const textOf = (state: DiskState | null, uid: Uid): string | null => (state && packFile(state, uid)?.text) ?? null

/** Puts a file's value; null: the file goes; undefined: as it is on disk. */
export function putDraft(state: DiskState | null, work: Work, uid: Uid, value: Json | null | undefined): Work {
  if (value === undefined) return { drafts: without(work.drafts, uid), bases: without(work.bases, uid) }
  // A file with no work of its own is taken up as it is now.
  const fresh = !(uid in work.drafts) || (state !== null && !isChanged(state, work.drafts, uid))
  return { drafts: { ...work.drafts, [uid]: value === null ? null : { value } }, bases: fresh ? { ...work.bases, [uid]: textOf(state, uid) } : work.bases }
}
/** Whether a file is no longer what its draft began from. */
export const isStale = (state: DiskState, work: Work, uid: Uid): boolean => uid in work.drafts && textOf(state, uid) !== (work.bases[uid] ?? null)
/** Keeps the draft, over what is on disk now. */
export const keepOver = (state: DiskState | null, work: Work, uid: Uid): Work => ({ ...work, bases: { ...work.bases, [uid]: textOf(state, uid) } })

/** The history once these files are saved: earlier steps say what the files held, later ones too. */
export function afterSave(h: History<Work>, before: DiskState, after: DiskState, saved: readonly Uid[]): History<Work> {
  const then = (work: Work): Work => {
    const drafts = { ...work.drafts }
    const bases = { ...work.bases }
    for (const uid of saved) {
      const was = packFile(before, uid)
      if (uid in drafts) {
        // One begun from another text stays what it is: out of date.
        if ((bases[uid] ?? null) !== textOf(before, uid)) continue
      } else {
        const is = was && valueOf(was)
        if (is && 'broken' in is) continue
        drafts[uid] = is ? { value: is.value } : null
      }
      bases[uid] = textOf(after, uid)
    }
    return { drafts, bases }
  }
  const steps = (list: History<Work>['past']) => list.map((s) => ({ ...s, value: then(s.value) }))
  return { ...h, past: steps(h.past), now: then(h.now), future: steps(h.future) }
}

/** The history over files that changed outside: a draft that says nothing of its own goes, with its steps. */
export function follow(h: History<Work>, state: DiskState): History<Work> {
  let out = h
  for (const [uid, draft] of Object.entries(h.now.drafts)) if (isStale(state, h.now, uid) && saysTheSame(draft, h.now.bases[uid] ?? null)) out = forget(out, uid)
  return out
}
/** The history without a file. Steps that touched nothing else go. */
export function forget(h: History<Work>, uid: Uid): History<Work> {
  const less = (w: Work): Work => ({ drafts: without(w.drafts, uid), bases: without(w.bases, uid) })
  const now = less(h.now)
  const same = (a: Work, b: Work) => sameJson(a.drafts as Json, b.drafts as Json)
  const past = h.past.map((s) => ({ ...s, value: less(s.value) }))
  const future = h.future.map((s) => ({ ...s, value: less(s.value) }))
  return {
    past: past.filter((s, i) => !same(s.value, past[i + 1]?.value ?? now)),
    now,
    what: null,
    future: future.filter((s, i) => !same(s.value, future[i - 1]?.value ?? now)),
    group: null,
  }
}

/** The file an undo or redo has changed. */
export const touched = (was: Work, now: Work): Uid | undefined => [...new Set([...Object.keys(now.drafts), ...Object.keys(was.drafts)])].find((uid) => uid in was.drafts !== uid in now.drafts || !sameJson(was.drafts[uid] as Json, now.drafts[uid] as Json))

export const packFile = (state: DiskState, uid: Uid): DiskFile | undefined => state.files.find((f) => !f.own && uidOf(f.kind, f.id) === uid)
/** The file the game reads under an ID: the pack's goes before a mod's. */
export const fileAt = (state: DiskState, uid: Uid): DiskFile | undefined => packFile(state, uid) ?? state.files.find((f) => uidOf(f.kind, f.id) === uid)

/** Whether a draft says what a file's text says (null: no file). */
export function saysTheSame(draft: { value: Json } | null, text: string | null): boolean {
  if (!draft || text === null) return !draft && text === null
  const is = parsed(text)
  return 'value' in is && sameJson(is.value, draft.value)
}
export const isChanged = (state: DiskState, drafts: Drafts, uid: Uid): boolean => uid in drafts && !saysTheSame(drafts[uid]!, packFile(state, uid)?.text ?? null)
export const changedOf = (state: DiskState, drafts: Drafts): Uid[] => Object.keys(drafts).filter((uid) => isChanged(state, drafts, uid))

export function changeOf(state: DiskState, drafts: Drafts, uid: Uid): Change {
  const { kind, id } = fromUid(uid)!
  const before = packFile(state, uid)?.text ?? null
  const draft = drafts[uid]
  return { file: packPath(kind, id), before, after: draft ? toJsonText(draft.value, before) : null }
}

/** Everything Heddle would read, with the drafts (or only some of them) laid over the files. */
export function worldOf(state: DiskState, drafts: Drafts = {}, only?: ReadonlySet<Uid>): World {
  const maps = { effect: new Map<string, Json>(), layer: new Map<string, Json>() }
  const lay = (own: boolean) => {
    for (const f of state.files) {
      const v = valueOf(f)
      if (f.own === own && 'value' in v) maps[f.kind].set(f.id, v.value)
    }
  }
  lay(true)
  const mods = { effect: new Map(maps.effect), layer: new Map(maps.layer) }
  lay(false)
  for (const [uid, draft] of Object.entries(drafts)) {
    if (only && !only.has(uid)) continue
    const { kind, id } = fromUid(uid)!
    const under = mods[kind].get(id)
    if (draft) maps[kind].set(id, draft.value)
    // With the pack's file gone, the mod's own is read again.
    else if (under !== undefined) maps[kind].set(id, under)
    else maps[kind].delete(id)
  }
  return { schemas: state.schemas, effects: maps.effect, layers: maps.layer }
}

/** The effects Heddle reads now and would refuse once just these drafts are saved, each with its first problem. */
export function newlyRefused(state: DiskState, drafts: Drafts, saved: readonly Uid[]): [Uid, string][] {
  const refused = (w: World) => new Map([...w.effects].flatMap(([id, v]) => problemsOf(w, 'effect', v, id).slice(0, 1).map((p) => [uidOf('effect', id), p.message] as const)))
  const was = refused(worldOf(state))
  return [...refused(worldOf(state, drafts, new Set(saved)))].filter(([uid]) => !was.has(uid))
}

/** The effects and layers made from a layer, directly or through another. */
export function madeFrom(world: World, layer: string): Uid[] {
  const names = (v: Json, id: string): boolean => (Array.isArray(v) ? v.some((e) => names(e, id)) : isObject(v) && ((typeof v.from === 'string' && full(v.from) === id) || Object.values(v).some((e) => names(e, id))))
  const out = new Set<Uid>()
  const seek = (id: string): void => {
    for (const [e, v] of world.effects) if (names(v, id)) out.add(uidOf('effect', e))
    for (const [l, v] of world.layers)
      if (!out.has(uidOf('layer', l)) && names(v, id)) {
        out.add(uidOf('layer', l))
        seek(l)
      }
  }
  seek(layer)
  return [...out].toSorted()
}
