// Some thousands of files with one thing changed each, and what the editor says
// of them: the test data that holds the editor's rules to Cantrip's loader.
// The changes come from the schemas themselves (every limit, every choice, every
// name of a file), so a new field is tried without anyone adding a case.
import { getAt, isObject, setAt, toPointer, type Json, type JsonObject, type Path } from '../components/editor/pointer.ts'
import { shapeAt, startValue, type Shape } from '../components/editor/schema.ts'
import { ALL_KINDS, pieceDef, schemaOf, schemaPath, type Kind, type World } from './data.ts'
import { fileKindOf, gameThingOf, readWorld, walk, type Reading } from './rules.ts'

export interface Altered {
  kind: Kind
  id: string
  path: Path
  /** What stands there now; undefined: it is taken out. */
  to: Json | undefined
  /** What sort of change it is, where the value alone would tell files apart that try the same. */
  sort?: string
}
/** `[kind and ID, place, what stands there now (absent: taken out), is the file refused, how many others are, how many reports]` */
export type Recorded = [file: string, place: string, to: { is: Json } | null, refused: boolean, others: number, reports: number]

/** A new value with a name where its texts are still empty. */
const named = (v: Json): Json => (v === '' ? 'minecraft:thing' : Array.isArray(v) ? v.map(named) : isObject(v) ? Object.fromEntries(Object.entries(v).map(([k, x]) => [k, k === 'piece' && x === '' ? 'cantrip:self' : named(x)])) : v)

/** Every change this file knows to make to one file. */
function changesOf(world: World, kind: Kind, id: string, file: JsonObject): Altered[] {
  const out: Altered[] = []
  const seen = new Set<string>()
  const put = (path: Path, to: Json | undefined, sort?: string): void => {
    const key = `${toPointer(path)} ${JSON.stringify(to)}`
    if (seen.has(key) || JSON.stringify(getAt(file, path)) === JSON.stringify(to)) return
    seen.add(key)
    out.push({ kind, id, path, to, ...(sort && { sort }) })
  }
  const ids = (k: Kind) => [...(world.files.get(k)?.keys() ?? [])].toSorted()
  // The numbers worth trying at a place: each limit, and just past it. Where the schema has none, a number past every
  // limit Cantrip has says whether the loader knows one. A place of several forms has the limits of each.
  const edges = (shape: Shape): number[] => {
    const numbers = [shape, ...(shape.forms ?? []).map((f) => shapeAt(world.schemas, [f], undefined))].filter((s) => s.types.some((t) => t === 'number' || t === 'integer'))
    return numbers.flatMap(({ range }) => [
      ...[range?.min, range?.max].flatMap((edge) => (edge === undefined ? [] : [edge - 1, edge, edge + 1])),
      ...(range?.max === undefined ? [1e6, 1e10] : []),
      ...(range?.min === undefined ? [-1e10] : []),
    ])
  }
  const isKey = new Set<string>()
  walk(world, [schemaOf(world.schemas, kind)], file, (value, path, shape) => {
    // A map's key is visited as a value of its own, before what stands under it.
    if (typeof value === 'string' && path.at(-1) === value && getAt(file, path) !== value) {
      if (isKey.has(toPointer(path))) return
      isKey.add(toPointer(path))
      const map = getAt(file, path.slice(0, -1)) as JsonObject
      put(path.slice(0, -1), { ...map, 'cantrip_test:nowhere': map[value]! })
      return
    }
    if (path.length > 0) put(path, undefined)
    // A field that takes several forms (a number of ticks, or "permanent") is tried in each.
    for (const form of shape.forms ?? []) put(path, named(startValue(world.schemas, [form])))
    if (Array.isArray(value)) {
      put(path, {})
      put(path, [])
      if (value.length > 0) put(path, [...value, value[0]!])
    } else if (isObject(value)) {
      put(path, 7)
      if (shape.fields.size > 0) put([...path, 'no_such_key'], 1)
      for (const [key, at] of shape.fields) {
        if (value[key] !== undefined) continue
        put([...path, key], named(startValue(world.schemas, at)))
        const absent = shapeAt(world.schemas, at, undefined)
        edges(absent).forEach((n) => put([...path, key], n))
        const { items } = absent
        const of = items && fileKindOf(shapeAt(world.schemas, items, undefined).defs)
        if (of) put([...path, key], ids(of).slice(0, 1))
      }
      if (typeof value.piece === 'string') {
        const { $defs } = world.schemas[schemaPath('pieces')] as { $defs: Record<'delivery' | 'effect', { enum: string[] }> }
        for (const p of [...$defs.delivery.enum, ...$defs.effect.enum, 'cantrip:no_such_piece']) {
          const def = pieceDef(world.schemas, p.slice(8))
          put(path, { ...(def ? (named(startValue(world.schemas, [def])) as JsonObject) : {}), piece: p })
          put([...path, 'piece'], p)
        }
      }
    } else if (typeof value === 'number') {
      put(path, String(value), 'as text')
      edges(shape).forEach((n) => put(path, n))
      put(path, -value, 'negated')
      put(path, value + 0.5, 'and a half')
    } else if (typeof value === 'boolean') {
      put(path, !value)
      put(path, 'true')
    } else if (typeof value === 'string') {
      put(path, 3)
      put(path, 'No Such Word')
      for (const c of shape.choices ?? []) put(path, c)
      const names = fileKindOf(shape.defs)
      if (names) {
        put(path, 'cantrip_test:nowhere')
        for (const other of ids(names)) put(path, other, `another ${names === 'tag' ? JSON.stringify((world.files.get(names)!.get(other) as JsonObject).kind) : names}`)
      }
      if (gameThingOf(shape.defs)) ['minecraft:thing', 'nowhere:thing', '#minecraft:things'].forEach((n) => put(path, n))
      if (/^#?[a-z0-9_.-]+:/.test(value)) put(path, value.replace(':', '_'), 'no namespace')
    }
  })
  return out
}

/** A small fixed number for a text, so the same changes are kept each time. */
function mark(text: string): number {
  let h = 2166136261
  for (let i = 0; i < text.length; i++) h = Math.imul(h ^ text.charCodeAt(i), 16777619)
  return (h ^ (h >>> 13)) >>> 0
}

/** What a change tries: the field (of its piece, if it stands in one) and the value, whatever the file. */
function trial(file: Json, a: Altered): string {
  let from = 0
  let piece = ''
  a.path.forEach((_, i) => {
    const at = getAt(file, a.path.slice(0, i))
    if (isObject(at) && typeof at.piece === 'string') [from, piece] = [i, at.piece]
  })
  const place = a.path.slice(from).map((s) => (typeof s === 'number' ? '*' : s.includes(':') || s.includes('/') || s.includes('|') ? 'name' : s))
  const to = a.sort ?? (Array.isArray(a.to) ? `list of ${a.to.length === 0 ? 'none' : 'some'}` : isObject(a.to) ? `object ${String(a.to.piece ?? '')}` : JSON.stringify(a.to))
  return [a.kind, piece, ...place, to].join(' ')
}

/** Every change to every file of these namespaces, or one of each sort: the same place and the same value in two files tell nothing twice. */
export function alterations(world: World, namespaces: readonly string[], each: 'every' | 'sort' = 'sort'): Altered[] {
  // A control group lives on its status, and other files on theirs: a file is tried once for each kind that names it.
  const named = new Map<string, Set<Kind>>()
  for (const [key, { refs }] of readWorld(world)) for (const r of refs) if (!r.soft) named.set(`${r.kind} ${r.id}`, (named.get(`${r.kind} ${r.id}`) ?? new Set()).add(key.split(' ')[0] as Kind))
  // The kinds the editor only reads are tried too: what it says of them decides whether a file that names one can be saved.
  const all = ALL_KINDS.flatMap((kind) =>
    [...(world.files.get(kind) ?? [])]
      .filter(([id]) => namespaces.includes(id.split(':')[0]!))
      .flatMap(([id, f]) => changesOf(world, kind, id, f as JsonObject).map((a) => ({ a, sort: `${trial(f, a)} for ${[...(named.get(`${kind} ${id}`) ?? [])].toSorted().join()}`, at: mark(`${kind} ${id} ${toPointer(a.path)} ${JSON.stringify(a.to)}`) }))),
  )
  all.sort((x, y) => x.at - y.at)
  const seen = new Set<string>()
  return all.filter(({ sort }) => each === 'every' || (!seen.has(sort) && seen.add(sort))).map(({ a }) => a)
}

export function withChange(world: World, { kind, id, path, to }: Altered): World {
  const files = new Map(world.files)
  const file = files.get(kind)!.get(id)!
  files.set(kind, new Map(files.get(kind)).set(id, setAt(file, path, to)))
  return { ...world, files }
}

const isRefused = (r: Reading, key: string) => r.get(key)!.problems.length > 0

export function record(world: World, a: Altered): Recorded {
  const reading = readWorld(withChange(world, a))
  const own = `${a.kind} ${a.id}`
  const others = [...reading.keys()].filter((k) => k !== own && isRefused(reading, k)).length
  const reports = [...reading.values()].filter((v) => v.problems.length === 0).reduce((n, v) => n + v.notes.filter((x) => x.rule === 'report').length, 0)
  return [own, toPointer(a.path), a.to === undefined ? null : { is: a.to }, isRefused(reading, own), others, reports]
}

