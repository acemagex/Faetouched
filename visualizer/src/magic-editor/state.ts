// The files as the dev server hands them over, and what the editor would make
// of them. No Node module here: the browser, the server and the tests use it.
import { isObject, sameJson, setAt, type Json, type JsonObject } from '../components/editor/pointer.ts'
import { parseJsonText, toJsonText, withoutComments } from '../components/editor/json-text.ts'
import type { FileChange } from '../components/editor/saves.ts'
import type { SchemaFiles } from '../components/editor/schema.ts'
import { ALL_KINDS, dataPath, EDITED, fromDataPath, textsOf, type Kind, type World, short } from './data.ts'
import type { FromNote } from './notes.ts'

export const PACK_DATA = 'minecraft/kubejs/data'
export const LANG_FILE = 'minecraft/kubejs/assets/faetouched/lang/en_us.json'
export const STAVES_FILE = 'visualizer/magic-staves.json'

export interface DiskFile {
  /** From the repository's root. */
  path: string
  kind: Kind
  id: string
  text: string
  /** Cantrip's own, inside the mod: the pack changes one by a file of the same ID. */
  own: boolean
}
export interface DiskState {
  /** Cantrip's version, from its gradle.properties. */
  version: string
  schemas: SchemaFiles
  files: DiskFile[]
  lang: string
  /** Cantrip's own language file, for the names of its stats, tags and elements. */
  ownLang: string
  /** null: no staff has been kept yet. */
  staves: string | null
  /** The game's things, from the last export (reference/dumps/); a missing list is null. */
  lists: { item: string[] | null; block: string[] | null; entity_type: string[] | null; tag: string[] | null }
}

/** One file as the author is changing it. */
export interface Draft {
  uid: string
  kind: Kind
  id: string
  value: Json
  /** The text of the file it started from; null: a new file. */
  base: string | null
  /** Its lines in the language file: by key; '' takes one out. */
  texts: Record<string, string>
  from?: FromNote
  example?: boolean
  /** The file is to go. */
  gone?: boolean
}

/**
 * A file's text as a value, or why the editor can't work on it. `read`: what the game makes of it all the same, where
 * nothing but comments stands in the way.
 */
export function parsed(text: string): { value: Json } | { broken: string; read?: Json } {
  try {
    return { value: parseJsonText(text) }
  } catch (e) {
    try {
      return { broken: 'It holds comments. The game reads past them, and a save from here would lose them.', read: parseJsonText(withoutComments(text)) }
    } catch {
      return { broken: e instanceof Error ? e.message : String(e) }
    }
  }
}

export const packPath = (kind: Kind, id: string): string => `${PACK_DATA}/${dataPath(kind, id)}`

/** The files in force, by kind and ID: the pack's stand over Cantrip's own, and drafts over both. */
export function filesOf(state: DiskState, drafts: Iterable<Draft> = []): Map<Kind, Map<string, Json>> {
  const out = new Map<Kind, Map<string, Json>>(ALL_KINDS.map((k) => [k, new Map()]))
  for (const f of [...state.files].toSorted((a, b) => Number(b.own) - Number(a.own))) {
    const at = parsedOnce(f)
    const read = 'value' in at ? at.value : at.read
    if (read !== undefined) out.get(f.kind)!.set(f.id, read)
  }
  for (const d of drafts) {
    if (!d.gone) out.get(d.kind)!.set(d.id, d.value)
    else {
      const under = state.files.find((f) => f.own && f.kind === d.kind && f.id === d.id)
      const at = under && parsedOnce(under)
      if (at && 'value' in at) out.get(d.kind)!.set(d.id, at.value)
      else out.get(d.kind)!.delete(d.id)
    }
  }
  return out
}
const once = new WeakMap<DiskFile, ReturnType<typeof parsed>>()
/** A file's value stays the same object, so what was worked out for it can be kept. */
export function parsedOnce(f: DiskFile): ReturnType<typeof parsed> {
  let at = once.get(f)
  if (!at) once.set(f, (at = parsed(f.text)))
  return at
}

const listSets = new WeakMap<DiskState['lists'], Record<string, ReadonlySet<string> | null>>()
export function worldOf(state: Pick<DiskState, 'schemas' | 'files' | 'lists'>, drafts: Iterable<Draft> = []): World {
  let sets = listSets.get(state.lists)
  if (!sets) listSets.set(state.lists, (sets = Object.fromEntries(Object.entries(state.lists).map(([k, v]) => [k, v && new Set(v)]))))
  return {
    schemas: state.schemas,
    files: filesOf(state as DiskState, drafts),
    has: (what, id) => (what.endsWith('_tag') ? sets.tag : sets[what])?.has(id),
    unread: (kind, id) => state.files.some((f) => f.kind === kind && f.id === id && 'broken' in parsedOnce(f)),
  }
}

// ---------- The language file ----------

const langOnce = new Map<string, { texts: JsonObject; broken?: string }>()
function readLang(text: string): { texts: JsonObject; broken?: string } {
  let at = langOnce.get(text)
  if (!at) {
    const p = parsed(text)
    const read = 'value' in p ? p.value : p.read
    const broken = 'broken' in p ? p.broken : isObject(read) ? undefined : 'It holds no list of texts.'
    at = { texts: isObject(read) ? read : {}, ...(broken && { broken }) }
    if (langOnce.size > 3) langOnce.clear()
    langOnce.set(text, at)
  }
  return at
}
export const langOf = (text: string): JsonObject => readLang(text).texts
/** Why the editor can't write names into this language file; undefined where it can. */
export const langBroken = (text: string): string | undefined => readLang(text).broken

/** The names of all files by `<kind> <id>`, with the drafts' own. A pair is called after what it joins, an element after its tag. */
export function namesOf(state: DiskState, drafts: Iterable<Draft> = []): Map<string, string> {
  const lang = { ...langOf(state.ownLang), ...langOf(state.lang) }
  const out = new Map<string, string>()
  const put = (kind: Kind, id: string, texts: Record<string, string>) => {
    const key = kind === 'pair' ? undefined : textsOf(kind, id)[0]?.key
    const name = key && (texts[key] ?? lang[key])
    if (typeof name === 'string' && name !== '') out.set(`${kind} ${id}`, name)
  }
  for (const f of state.files) put(f.kind, f.id, {})
  for (const d of drafts) put(d.kind, d.id, d.texts)
  for (const [id, f] of filesOf(state, drafts).get('pair') ?? []) {
    const name = (kind: Kind, of: Json | undefined) => out.get(`${kind} ${String(of)}`) ?? short(String(of)).replace(/^faetouched:/, '')
    if (isObject(f) && f.glyph && f.spell) out.set(`pair ${id}`, `${name('glyph', f.glyph)} on ${name('spell', f.spell)}`)
  }
  for (const f of state.files) if (f.kind === 'element' && !out.has(`element ${f.id}`) && out.has(`tag ${f.id}`)) out.set(`element ${f.id}`, out.get(`tag ${f.id}`)!)
  return out
}

/** The language file with some lines changed; a new one goes after the last of its kind, so the file keeps its groups. */
export function withTexts(lang: string, texts: Record<string, string>): string {
  // A text that can't be read is not to be written anew from the few names known here.
  if (langBroken(lang)) return lang
  let value = langOf(lang)
  for (const [key, text] of Object.entries(texts)) {
    if (text === '') value = setAt(value, [key], undefined) as JsonObject
    else if (Object.hasOwn(value, key)) value = { ...value, [key]: text }
    else {
      const group = key.split('.').slice(0, 2).join('.') + '.'
      const entries = Object.entries(value)
      const last = entries.findLastIndex(([k]) => k.startsWith(group))
      entries.splice(last < 0 ? entries.length : last + 1, 0, [key, text])
      value = Object.fromEntries(entries)
    }
  }
  return sameJson(value, langOf(lang)) ? lang : toJsonText(value, lang)
}

// ---------- What a save writes ----------

/** The draft's language lines that differ from the file. */
export const changedTexts = (state: DiskState, d: Draft): Record<string, string> => {
  const lang = langOf(state.lang)
  const mine = new Set(textsOf(d.kind, d.id).map((t) => t.key))
  return Object.fromEntries(Object.entries(d.texts).filter(([k, v]) => mine.has(k) && v !== (lang[k] ?? '')))
}

/** Whether the files say already what the draft would write, whatever it began from: its save was taken back, or undone by hand. */
export const isThere = (state: DiskState, d: Draft): boolean => {
  const file = state.files.find((f) => !f.own && f.kind === d.kind && f.id === d.id)
  const at = file && parsedOnce(file)
  return (d.gone ? !file : at !== undefined && 'value' in at && sameJson(at.value, d.value)) && Object.keys(changedTexts(state, d)).length === 0
}

export const isChanged = (state: DiskState, d: Draft): boolean => {
  if (isThere(state, d)) return false
  if (d.gone || d.base === null) return true
  const before = parsed(d.base)
  return !('value' in before) || !sameJson(before.value, d.value) || Object.keys(changedTexts(state, d)).length > 0
}

/** The files these drafts write, the language file last. */
export function changesOf(state: DiskState, drafts: readonly Draft[]): FileChange[] {
  const out: FileChange[] = []
  let texts: Record<string, string> = {}
  for (const d of drafts) {
    const before = d.base === null ? null : d.base
    const at = before === null ? undefined : parsed(before)
    const after = d.gone ? null : at && 'value' in at && sameJson(at.value, d.value) ? before : toJsonText(d.value, before)
    if (after !== before) out.push({ file: packPath(d.kind, d.id), before, after })
    // A file that goes leaves its name, unless the author takes that out with it.
    texts = { ...texts, ...Object.fromEntries(Object.entries(changedTexts(state, d)).filter(([, v]) => !d.gone || v === '')) }
  }
  const lang = withTexts(state.lang, texts)
  if (lang !== state.lang) out.push({ file: LANG_FILE, before: state.lang, after: lang })
  return out
}

/** Where a save may write, and what the file is. */
export function writable(path: string): { kind: Kind; id: string } | 'lang' | 'staves' | null {
  if (path === LANG_FILE) return 'lang'
  if (path === STAVES_FILE) return 'staves'
  if (!path.startsWith(`${PACK_DATA}/`)) return null
  const at = fromDataPath(path.slice(PACK_DATA.length + 1))
  return at && EDITED[at.kind] ? at : null
}

// ---------- Kept staves ----------

export interface KeptStaff {
  name: string
  /** The `cantrip:staff` component. */
  staff: JsonObject
}
export const STAVES_ABOUT = 'Staves put together in the visualizer’s Magic editor. The game reads none of this: Cantrip has no file for a whole staff, and each entry is the cantrip:staff component such an item would carry.'

export function stavesOf(text: string | null): KeptStaff[] | { broken: string } {
  if (text === null) return []
  const at = parsed(text)
  if ('broken' in at) return at
  const list = isObject(at.value) ? at.value.staves : undefined
  if (!Array.isArray(list) || !list.every((s) => isObject(s) && typeof s.name === 'string' && isObject(s.staff))) return { broken: 'It holds no list of “staves”, each with a “name” and a “staff”.' }
  return list as unknown as KeptStaff[]
}
export const stavesText = (staves: readonly KeptStaff[], like: string | null): string => {
  const before = like === null ? undefined : parsed(like)
  const rest = before && 'value' in before && isObject(before.value) ? before.value : { format: 1, about: STAVES_ABOUT }
  return toJsonText({ ...rest, staves: staves as unknown as Json[] }, like)
}
