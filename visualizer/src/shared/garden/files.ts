// The pack's garden files as the plant editor changes them: which files may be written, how a field, a pair and a name
// are put in, and what a change comes to in words. Pure text in, text out: the page, the dev server and the tests
// share it (tools/test-garden-twin.js makes a plant with it, which Trellis's EditorMadeTest then loads).
//
// Every file the pack has comes back byte for byte from write(read(file)), so a save changes only what was changed.
import { byText, emptyFiles, KINDS, sorted, type GardenFiles, type Json, type JsonObject, type Kind } from './defs.ts'
import { nameKey } from './names.ts'

/** The editor's files by their path from the repository's root, with their text. */
export type Texts = Readonly<Record<string, string>>

export const DATA = 'minecraft/kubejs/data'
export const ASSETS = 'minecraft/kubejs/assets'
/** The namespace a new plant is put in. */
export const PACK = 'faetouched'

const DATA_FILE = /^minecraft\/kubejs\/data\/([a-z0-9_.-]+)\/trellis\/(species|pairs|pest|weed|tier|settings)\/([a-z0-9_.-]+(?:\/[a-z0-9_.-]+)*)\.json$/
const LANGUAGE_FILE = /^minecraft\/kubejs\/assets\/([a-z0-9_.-]+)\/lang\/en_us\.json$/

export type Place = { what: Kind; id: string } | { what: 'language'; namespace: string }

/** What a path is to the editor; null for any file it has no business with. */
export function placeOf(path: string): Place | null {
  if (path.split('/').includes('..')) return null
  const d = DATA_FILE.exec(path)
  if (d) return { what: d[2] as Kind, id: `${d[1]}:${d[3]}` }
  const l = LANGUAGE_FILE.exec(path)
  return l ? { what: 'language', namespace: l[1]! } : null
}

/** The editor writes species, pairs and names; the other kinds it only reads. */
export function mayWrite(path: string): boolean {
  const p = placeOf(path)
  return p !== null && (p.what === 'species' || p.what === 'pairs' || p.what === 'language')
}

const split = (id: string): [string, string] => [id.slice(0, id.indexOf(':')), id.slice(id.indexOf(':') + 1)]
export const dataPath = (kind: Kind, id: string) => `${DATA}/${split(id)[0]}/trellis/${kind}/${split(id)[1]}.json`
export const languagePath = (id: string) => `${ASSETS}/${split(id)[0]}/lang/en_us.json`

/** Why an ID can't be a plant's, in plain words; null when it can. */
export function idProblem(id: string): string | null {
  const colon = id.indexOf(':')
  if (colon <= 0) return 'An ID has two parts with a colon between them, such as faetouched:dewcap.'
  if (placeOf(dataPath('species', id)) === null) return 'Small letters, digits, _ - and . only; a / makes a folder.'
  return null
}

export const write = (o: Json) => `${JSON.stringify(o, null, 2)}\n`

function object(text: string | undefined): JsonObject | null {
  if (text === undefined) return null
  try {
    const o = JSON.parse(text) as Json
    return typeof o === 'object' && o !== null && !Array.isArray(o) ? o : null
  } catch {
    return null
  }
}

export type Broken = { path: string; message: string }

/** The files as the reader takes them, in the order the game loads them; a file that is no JSON at all is told apart. */
export function gardenFiles(texts: Texts): { files: GardenFiles; broken: Broken[] } {
  const files = emptyFiles()
  const broken: Broken[] = []
  const found: { kind: Kind; id: string; path: string }[] = []
  for (const path of Object.keys(texts)) {
    const p = placeOf(path)
    if (p && p.what !== 'language') found.push({ kind: p.what, id: p.id, path })
  }
  for (const f of found.sort((a, b) => KINDS.indexOf(a.kind) - KINDS.indexOf(b.kind) || byText(a.id, b.id))) {
    try {
      files[f.kind].set(f.id, JSON.parse(texts[f.path]!) as Json)
    } catch (e) {
      broken.push({ path: f.path, message: e instanceof Error ? e.message : String(e) })
    }
  }
  return { files, broken }
}

/** Every name the language files give, by key. */
export function language(texts: Texts): Record<string, string> {
  const out: Record<string, string> = {}
  for (const path of sorted(Object.keys(texts))) {
    if (placeOf(path)?.what !== 'language') continue
    for (const [k, v] of Object.entries(object(texts[path]) ?? {})) if (typeof v === 'string') out[k] = v
  }
  return out
}

// ---- a species ----------------------------------------------------------------------------------------------------

/** A species file's fields in the order the pack's files have them. */
export const SPECIES_FIELDS = ['format', 'tier', 'difficulty', 'plot', 'water', 'growth', 'hardiness', 'fertility', 'mana', 'wilt', 'model', 'produce'] as const
export type SpeciesField = (typeof SPECIES_FIELDS)[number]

/** What a new plant starts from: marked an example by its name, plain numbers to be changed. */
export const NEW_SPECIES: JsonObject = { format: 1, tier: 1, difficulty: 1, plot: 4, water: 50, growth: 20, hardiness: 2, fertility: 40, mana: 2, wilt: 45 }

/** The file with one field put in, in its usual place, or taken out (undefined). */
export function withField(text: string, field: SpeciesField, value: Json | undefined): string {
  const o = object(text) ?? {}
  if (value === undefined) {
    const { [field]: _, ...rest } = o
    return write(rest)
  }
  if (Object.hasOwn(o, field)) return write({ ...o, [field]: value })
  const out: JsonObject = {}
  const before = SPECIES_FIELDS.slice(0, SPECIES_FIELDS.indexOf(field)) as readonly string[]
  const keys = Object.keys(o)
  let at = 0
  keys.forEach((k, i) => {
    if (before.includes(k)) at = i + 1
  })
  for (const k of keys.slice(0, at)) out[k] = o[k]!
  out[field] = value
  for (const k of keys.slice(at)) out[k] = o[k]!
  return write(out)
}

// ---- names --------------------------------------------------------------------------------------------------------

/** The language file with a plant's name put in beside the other plants', or taken out (''). */
export function withName(text: string | undefined, id: string, name: string): string {
  const o = object(text) ?? {}
  const key = nameKey('species', id)
  if (name === '') {
    const { [key]: _, ...rest } = o
    return write(rest)
  }
  if (Object.hasOwn(o, key)) return write({ ...o, [key]: name })
  const keys = Object.keys(o)
  const last = keys.findLastIndex((k) => k.startsWith('trellis.'))
  const at = last < 0 ? keys.length : last + 1
  const out: JsonObject = {}
  for (const k of keys.slice(0, at)) out[k] = o[k]!
  out[key] = name
  for (const k of keys.slice(at)) out[k] = o[k]!
  return write(out)
}

/** Whether two versions of a language file differ in plants' names alone: a save may touch no other line of it. */
export function onlyNamesDiffer(before: string | undefined, after: string): boolean {
  const plain = (text: string | undefined) => {
    const o = text === undefined ? {} : object(text)
    return o === null ? null : JSON.stringify(Object.entries(o).filter(([k]) => !k.startsWith('trellis.species.')))
  }
  const was = plain(before)
  return was !== null && was === plain(after)
}

// ---- pairs --------------------------------------------------------------------------------------------------------

export type PairEntry = { file: string; at: number; a: string; b: string; child: string }

/** Every pair as it stands in its file, also one the reader refuses, so that it can be mended. */
export function pairEntries(texts: Texts): PairEntry[] {
  const out: PairEntry[] = []
  for (const path of sorted(Object.keys(texts))) {
    if (placeOf(path)?.what !== 'pairs') continue
    const list = object(texts[path])?.['pairs']
    if (!Array.isArray(list)) continue
    list.forEach((e, at) => {
      if (typeof e !== 'object' || e === null || Array.isArray(e)) return
      const par = Array.isArray(e['parents']) ? e['parents'] : []
      out.push({ file: path, at, a: String(par[0] ?? ''), b: String(par[1] ?? ''), child: String(e['child'] ?? '') })
    })
  }
  return out
}

const pairJson = (p: { a: string; b: string; child: string }): Json => ({ parents: [p.a, p.b], child: p.child })

/** A pairs file with one more pair at its end, one changed, or one taken out (null). A file of none is no file: null. */
export function withPair(text: string | undefined, at: number | 'new', pair: { a: string; b: string; child: string } | null): string | null {
  const o = object(text) ?? { format: 1, pairs: [] }
  const list = Array.isArray(o['pairs']) ? [...o['pairs']] : []
  if (pair === null) {
    if (at !== 'new') list.splice(at, 1)
  } else if (at === 'new') {
    list.push(pairJson(pair))
  } else {
    list[at] = pairJson(pair)
  }
  return list.length ? write({ ...o, pairs: list }) : null
}

/** The file new pairs go to: the namespace's own, the first there is. */
export function pairsFile(texts: Texts, namespace: string): string {
  const own = sorted(Object.keys(texts)).filter((p) => {
    const place = placeOf(p)
    return place?.what === 'pairs' && place.id.startsWith(`${namespace}:`)
  })
  return own[0] ?? dataPath('pairs', `${namespace}:crossbreeds`)
}

// ---- a comparison --------------------------------------------------------------------------------------------------

export type Line = { mark: ' ' | '-' | '+'; text: string }

/** Line by line, what goes and what comes: the longest run of lines both have in common stays. */
export function compareLines(before: string, after: string): Line[] {
  const a = before === '' ? [] : before.replace(/\n$/, '').split('\n')
  const b = after === '' ? [] : after.replace(/\n$/, '').split('\n')
  let start = 0
  while (start < a.length && start < b.length && a[start] === b[start]) start++
  let end = 0
  while (end < a.length - start && end < b.length - start && a[a.length - 1 - end] === b[b.length - 1 - end]) end++
  const x = a.slice(start, a.length - end)
  const y = b.slice(start, b.length - end)
  const common = Array.from({ length: x.length + 1 }, () => new Uint32Array(y.length + 1))
  for (let i = x.length - 1; i >= 0; i--) {
    for (let j = y.length - 1; j >= 0; j--) common[i]![j] = x[i] === y[j] ? common[i + 1]![j + 1]! + 1 : Math.max(common[i + 1]![j]!, common[i]![j + 1]!)
  }
  const out: Line[] = a.slice(0, start).map((text) => ({ mark: ' ', text }))
  let i = 0
  let j = 0
  while (i < x.length || j < y.length) {
    if (i < x.length && j < y.length && x[i] === y[j]) {
      out.push({ mark: ' ', text: x[i]! })
      i++
      j++
    } else if (i < x.length && (j === y.length || common[i + 1]![j]! >= common[i]![j + 1]!)) {
      out.push({ mark: '-', text: x[i++]! })
    } else {
      out.push({ mark: '+', text: y[j++]! })
    }
  }
  for (const text of a.slice(a.length - end)) out.push({ mark: ' ', text })
  return out
}

export type Change = { path: string; before: string | null; after: string | null; words: string[] }

/** What a save would do, file by file, with each change in words. */
export function changes(before: Texts, after: Texts, nameOf: (id: string) => string): Change[] {
  const out: Change[] = []
  for (const path of sorted(new Set([...Object.keys(before), ...Object.keys(after)]))) {
    const was = before[path] ?? null
    const now = after[path] ?? null
    if (was === now) continue
    out.push({ path, before: was, after: now, words: inWords(path, was, now, nameOf) })
  }
  return out
}

function inWords(path: string, was: string | null, now: string | null, nameOf: (id: string) => string): string[] {
  const place = placeOf(path)
  if (!place) return []
  const a = object(was ?? undefined) ?? {}
  const b = object(now ?? undefined) ?? {}
  const show = (v: Json | undefined) => (v === undefined ? 'nothing' : typeof v === 'string' ? `"${v}"` : JSON.stringify(v))
  if (place.what === 'species') {
    const name = nameOf(place.id)
    if (was === null) return [`${name}: a new plant (${place.id})`]
    if (now === null) return [`${name}: taken out (${place.id})`]
    return [...new Set([...Object.keys(a), ...Object.keys(b)])].filter((k) => JSON.stringify(a[k]) !== JSON.stringify(b[k])).map((k) => `${name}: ${k} ${show(a[k])} → ${show(b[k])}`)
  }
  if (place.what === 'language') {
    return sorted(new Set([...Object.keys(a), ...Object.keys(b)])).filter((k) => a[k] !== b[k]).map((k) => `${k}: ${show(a[k])} → ${show(b[k])}`)
  }
  const said = (text: string | null) =>
    pairEntries(text === null ? {} : { [path]: text }).map((p) => `${nameOf(p.a)} × ${nameOf(p.b)} → ${nameOf(p.child)}`)
  const left = said(was)
  const came: string[] = []
  for (const p of said(now)) {
    const at = left.indexOf(p)
    if (at >= 0) left.splice(at, 1)
    else came.push(p)
  }
  return [...left.map((p) => `no longer bred: ${p}`), ...came.map((p) => `now bred: ${p}`)]
}
