// A spell's tree of pieces: each piece by its place (`cast/on_hit/0`), as
// Cantrip names them, and what a pair makes of the tree.
import { getAt, isObject, setAt, type Json, type JsonObject, type Path } from '../components/editor/pointer.ts'
import { shapeAt, type SchemaFiles } from '../components/editor/schema.ts'
import { full, pieceDef, short } from './data.ts'

export interface Place {
  piece: string
  call: JsonObject
  path: Path
  /** Inside a pulse, where nothing may cast or leave something behind. */
  inPulse: boolean
}

/** The names of a piece's settings and lists, and which of them a pair may change or add to; undefined for another mod's piece. */
export function pieceFields(schemas: SchemaFiles, piece: string): { settings: string[]; lists: string[]; open: string[]; adds: string[]; says?: string } | undefined {
  const def = pieceDef(schemas, short(full(piece)))
  if (!def || !isObject(def.schema) || !isObject(def.schema.properties)) return undefined
  const names = (at: string): string[] => {
    const d = pieceDef(schemas, at)
    return d ? [...shapeAt(schemas, [d], undefined).fields.keys()] : []
  }
  const fields = shapeAt(schemas, [def], undefined).fields
  const lists = [...fields].filter(([, at]) => shapeAt(schemas, at, undefined).types[0] === 'array' && shapeAt(schemas, at, undefined).defs.some((d) => d === 'pieceList' || d === 'pulseList')).map(([k]) => k)
  const name = short(full(piece))
  return { settings: [...fields.keys()].filter((k) => k !== 'piece' && !lists.includes(k)), lists, open: names(`${name}_open`), adds: names(`${name}_adds`), says: def.schema.description as string | undefined }
}

export const LISTS = ['on_hit', 'each_pulse', 'on_end', 'do']
export const listsOf = (call: JsonObject): [string, Json[]][] => LISTS.flatMap((l) => (Array.isArray(call[l]) ? [[l, call[l]] as [string, Json[]]] : []))
export const isPulse = (piece: string, list: string): boolean => (full(piece) === 'cantrip:zone' || full(piece) === 'cantrip:pool') && list === 'each_pulse'

/** Every piece of a tree by its place, the root first. */
export function piecesOf(root: Json | undefined, inPulse = false, at: Path = ['cast']): Map<string, Place> {
  const out = new Map<string, Place>()
  const visit = (call: Json | undefined, path: Path, pulse: boolean): void => {
    if (!isObject(call) || typeof call.piece !== 'string') return
    out.set(path.join('/'), { piece: full(call.piece), call, path, inPulse: pulse })
    for (const [list, kids] of listsOf(call)) kids.forEach((k, i) => visit(k, [...path, list, i], pulse || isPulse(call.piece as string, list)))
  }
  visit(root, at, inPulse)
  return out
}

/** Every piece in a list of calls, at any depth. */
export const flat = (calls: Json | undefined): JsonObject[] =>
  (Array.isArray(calls) ? calls : [calls]).flatMap((c) => (isObject(c) ? [c, ...listsOf(c).flatMap(([, kids]) => flat(kids))] : []))

/** `add_children`'s key: a list of the spell's root (`on_hit`) or of a piece (`cast/on_hit/0|on_hit`). */
export const splitList = (key: string): { place: string; list: string } => {
  const bar = key.indexOf('|')
  return bar < 0 ? { place: 'cast', list: key } : { place: key.slice(0, bar), list: key.slice(bar + 1) }
}

/** What a pair changes of each piece: `settings` are the root's, and `piece_settings` win over them. */
export function settingsOf(pair: JsonObject): Map<string, JsonObject> {
  const out = new Map<string, JsonObject>()
  if (isObject(pair.settings)) out.set('cast', pair.settings)
  if (isObject(pair.piece_settings)) for (const [place, change] of Object.entries(pair.piece_settings)) if (isObject(change)) out.set(place, { ...out.get(place), ...change })
  return out
}

/** The spell's tree with a pair's settings and pieces in it. */
export function mergedCast(cast: Json, pair: JsonObject): Json {
  let out = cast
  for (const [place, change] of settingsOf(pair)) {
    const path = steps(place)
    const call = getAt(out, path)
    if (isObject(call)) out = path.length === 0 ? { ...call, ...change } : setAt(out, path, { ...call, ...change })
  }
  if (isObject(pair.add_children))
    // Of `on_hit` and `cast|on_hit`, one list, the last holds.
    for (const [key, calls] of new Map(Object.entries(pair.add_children).map(([k, v]) => [Object.values(splitList(k)).join('|'), v]))) {
      const { place, list } = splitList(key)
      const path = steps(place)
      const call = getAt(out, path)
      if (!isObject(call) || !Array.isArray(calls)) continue
      const next = { ...call, [list]: [...(Array.isArray(call[list]) ? call[list] : []), ...calls] }
      out = path.length === 0 ? next : setAt(out, path, next)
    }
  return out
}

/** `cast/on_hit/0` as steps from the root. */
export const steps = (place: string): Path =>
  place
    .split('/')
    .slice(1)
    .map((s) => (/^\d+$/.test(s) ? Number(s) : s))
