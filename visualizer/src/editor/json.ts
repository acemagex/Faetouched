// JSON values and places in them, for the editors (src/editor/). A place is a list
// of keys and indexes; every change here gives a new value and leaves the old one as it was,
// so an earlier state can be kept for undo without copying anything.

export type Json = null | boolean | number | string | Json[] | { [key: string]: Json }
export type JsonObject = { [key: string]: Json }
export type Seg = string | number
export type At = readonly Seg[]

export function isObject(v: unknown): v is JsonObject {
  return v !== null && typeof v === 'object' && !Array.isArray(v)
}

export function sameJson(a: Json | undefined, b: Json | undefined): boolean {
  if (a === b) return true
  if (a === undefined || b === undefined) return false
  if (Array.isArray(a)) return Array.isArray(b) && a.length === b.length && a.every((x, i) => sameJson(x, b[i]))
  if (!isObject(a) || !isObject(b)) return false
  const keys = Object.keys(a)
  return keys.length === Object.keys(b).length && keys.every((k) => Object.hasOwn(b, k) && sameJson(a[k], b[k]))
}

export function getAt(value: Json | undefined, at: At): Json | undefined {
  let cur = value
  for (const seg of at) {
    if (Array.isArray(cur)) cur = typeof seg === 'number' ? cur[seg] : undefined
    else if (isObject(cur)) cur = Object.hasOwn(cur, String(seg)) ? cur[String(seg)] : undefined
    else return undefined
  }
  return cur
}

/** The value with `next` at a place; missing objects on the way are made. */
export function setAt(value: Json | undefined, at: At, next: Json): Json {
  if (at.length === 0) return next
  const [seg, ...rest] = at
  if (typeof seg === 'number') {
    const list = Array.isArray(value) ? value.slice() : []
    list[seg] = setAt(list[seg], rest, next)
    return list
  }
  const obj = isObject(value) ? value : {}
  return { ...obj, [seg]: setAt(Object.hasOwn(obj, seg) ? obj[seg] : undefined, rest, next) }
}

/** The value without what stands at a place (a list closes up). */
export function removeAt(value: Json, at: At): Json {
  const last = at[at.length - 1]
  const holder = getAt(value, at.slice(0, -1))
  if (Array.isArray(holder) && typeof last === 'number') return setAt(value, at.slice(0, -1), holder.filter((_, i) => i !== last))
  if (isObject(holder) && typeof last === 'string') return setAt(value, at.slice(0, -1), Object.fromEntries(Object.entries(holder).filter(([k]) => k !== last)))
  return value
}

/** The object at a place with one key renamed, in its old position. Another entry of the new name would be lost, so then nothing changes. */
export function renameKey(value: Json, at: At, from: string, to: string): Json {
  const obj = getAt(value, at)
  if (!isObject(obj) || !Object.hasOwn(obj, from) || Object.hasOwn(obj, to)) return value
  return setAt(value, at, Object.fromEntries(Object.entries(obj).map(([k, v]) => [k === from ? to : k, v])))
}

export function insertItem(value: Json, at: At, index: number, item: Json): Json {
  const list = getAt(value, at)
  const old = Array.isArray(list) ? list : []
  return setAt(value, at, [...old.slice(0, index), item, ...old.slice(index)])
}

export function moveItem(value: Json, at: At, from: number, to: number): Json {
  const list = getAt(value, at)
  if (!Array.isArray(list) || from === to || to < 0 || to >= list.length || from < 0 || from >= list.length) return value
  const out = list.slice()
  out.splice(to, 0, ...out.splice(from, 1))
  return setAt(value, at, out)
}

/** A file's text: two spaces and a final newline, as the pack's data files are written. */
export function toText(value: Json): string {
  return JSON.stringify(value, null, 2) + '\n'
}

/** A place as one string, for a list's keys and to compare two. */
export function atKey(at: At): string {
  return JSON.stringify(at)
}

export function startsWith(at: At, head: At): boolean {
  return head.length <= at.length && head.every((s, i) => s === at[i])
}
