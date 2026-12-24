// The files as the dev server hands them over, and what the author has made of
// them. No Node module here: the browser, the server and the tests use it.
//
// The undo history holds values only; the text a draft began from stands beside
// it (store.ts). So "changed" always means "not what is on disk", and an undo
// after a save is a change like any other: save, look in the game, take it
// back, save.
import { isObject, sameJson, type Json } from '../components/editor/pointer.ts'
import type { History } from '../components/editor/history.ts'
import { parseJsonText, toJsonText } from '../components/editor/json-text.ts'
import type { SchemaFiles } from '../components/editor/schema.ts'
import { full, type Kind, type World } from './rules.ts'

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

/**
 * The history without a file that changed outside: an undo would otherwise put
 * an old text over the new one unseen. Steps that touched nothing else go.
 */
export function forget(h: History<Drafts>, uid: Uid): History<Drafts> {
  const without = (d: Drafts): Drafts => {
    const { [uid]: _, ...rest } = d
    return rest
  }
  const now = without(h.now)
  const same = (a: Drafts, b: Drafts) => sameJson(a as Json, b as Json)
  const past = h.past.map((s) => ({ ...s, value: without(s.value) }))
  const future = h.future.map((s) => ({ ...s, value: without(s.value) }))
  return {
    past: past.filter((s, i) => !same(s.value, past[i + 1]?.value ?? now)),
    now,
    what: null,
    future: future.filter((s, i) => !same(s.value, future[i - 1]?.value ?? now)),
    group: null,
  }
}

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
