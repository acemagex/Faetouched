// Places inside a JSON value, and changing one without touching the rest. Every
// change gives a new value (the old one stays, so undo is free) and keeps the
// order of the keys, so a saved file differs only where the author changed it.

/** The way to a value inside a file: `['cast', 'on_hit', 0, 'element']`. */
export type Path = readonly (string | number)[]

export type Json = null | boolean | number | string | Json[] | { [key: string]: Json }
export type JsonObject = { [key: string]: Json }

export const isObject = (v: unknown): v is JsonObject => typeof v === 'object' && v !== null && !Array.isArray(v)

/** The value at a place, or undefined where there is none. */
export function getAt(value: Json | undefined, path: Path): Json | undefined {
  let at: Json | undefined = value
  for (const step of path) {
    if (Array.isArray(at) && typeof step === 'number') at = at[step]
    else if (isObject(at) && Object.hasOwn(at, String(step))) at = at[String(step)]
    else return undefined
  }
  return at
}

/**
 * The value with `next` at a place; `undefined` takes the place out. Missing
 * objects and lists on the way are made. A new key goes last, or where `order`
 * says (the schema's own order, so a new file reads as the documents do).
 */
export function setAt(value: Json | undefined, path: Path, next: Json | undefined, order?: readonly string[]): Json {
  if (path.length === 0) {
    if (next === undefined) throw new Error('The whole value cannot be taken out')
    return next
  }
  const [step, ...rest] = path
  if (typeof step === 'number') {
    const list = Array.isArray(value) ? [...value] : []
    if (rest.length === 0 && next === undefined) list.splice(step, 1)
    else list[step] = setAt(list[step], rest, next, order)
    return list
  }
  const from: JsonObject = isObject(value) ? value : {}
  if (rest.length === 0 && next === undefined) {
    if (!Object.hasOwn(from, step)) return from
    const { [step]: _gone, ...kept } = from
    return kept
  }
  const child = setAt(Object.hasOwn(from, step) ? from[step] : undefined, rest, next, order)
  if (Object.hasOwn(from, step) || !order || rest.length > 0) return { ...from, [step]: child }
  return insertKey(from, step, child, order)
}

/** Puts a new key before the first key that `order` lists after it. */
export function insertKey(from: JsonObject, key: string, value: Json, order: readonly string[]): JsonObject {
  const rank = order.indexOf(key)
  if (rank < 0) return { ...from, [key]: value }
  const out: JsonObject = {}
  let placed = false
  for (const [k, v] of Object.entries(from)) {
    if (!placed && order.indexOf(k) > rank) {
      out[key] = value
      placed = true
    }
    out[k] = v
  }
  if (!placed) out[key] = value
  return out
}

/** Renames a key and leaves it where it stands (a map's keys are the author's own words). */
export function renameKey(from: JsonObject, key: string, to: string): JsonObject {
  return Object.fromEntries(Object.entries(from).map(([k, v]) => [k === key ? to : k, v]))
}

/** The list with one entry moved up or down; past an end nothing changes. */
export function moveItem<T>(list: readonly T[], from: number, by: number): T[] {
  const out = [...list]
  const to = from + by
  if (to < 0 || to >= out.length) return out
  const [item] = out.splice(from, 1)
  out.splice(to, 0, item!)
  return out
}

/** `/cast/on_hit/0`, as JSON Pointer writes it (RFC 6901). */
export const toPointer = (path: Path): string => path.map((s) => '/' + String(s).replaceAll('~', '~0').replaceAll('/', '~1')).join('')

export const samePath = (a: Path, b: Path): boolean => a.length === b.length && a.every((s, i) => s === b[i])

/** Whether a place is inside another, or is it. */
export const isUnder = (path: Path, root: Path): boolean => path.length >= root.length && root.every((s, i) => s === path[i])

/** Two JSON values are the same whatever order their keys stand in. */
export function sameJson(a: Json | undefined, b: Json | undefined): boolean {
  if (a === b) return true
  if (Array.isArray(a) && Array.isArray(b)) return a.length === b.length && a.every((v, i) => sameJson(v, b[i]))
  if (isObject(a) && isObject(b)) {
    const keys = Object.keys(a)
    return keys.length === Object.keys(b).length && keys.every((k) => Object.hasOwn(b, k) && sameJson(a[k], b[k]))
  }
  return false
}
