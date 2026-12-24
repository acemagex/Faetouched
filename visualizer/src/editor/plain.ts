// The schema validator's errors in plain words, each at the field it belongs to.
import type { SchemaProblem } from '../../../tools/lib/json-schema.mjs'
import { atKey, getAt, isObject, type At, type Json } from './json.ts'
import { choicesOfPattern, humanize, type Schemas, type Where } from './schema.ts'
import { isLikeNumber } from './typed.ts'

export interface Problem {
  /** The field it belongs to; for a missing key, the key's own place. */
  at: At
  text: string
}

const TYPE_WORDS: Record<string, string> = {
  null: 'nothing', boolean: 'yes or no', object: 'a group of settings', array: 'a list', number: 'a number', integer: 'a whole number', string: 'text',
}

const or = (list: readonly string[]) => (list.length < 2 ? (list[0] ?? '') : `${list.slice(0, -1).join(', ')} or ${list[list.length - 1]}`)
const quoted = (v: unknown) => `“${typeof v === 'string' ? v : JSON.stringify(v)}”`

/** Every problem of a value, once each, in the order the validator met them. */
export function problems(schemas: Schemas, where: Where, value: Json): Problem[] {
  const out: Problem[] = []
  const seen = new Set<string>()
  // No fault may go unsaid: a save goes by this list.
  const worded = (e: SchemaProblem) => {
    const list = say(e, value)
    return list.length > 0 ? list : [{ at: place(e), text: `${e.message[0].toUpperCase()}${e.message.slice(1)}.` }]
  }
  for (const p of schemas.errors(where, value).flatMap(worded)) {
    const key = `${atKey(p.at)} ${p.text}`
    if (!seen.has(key)) out.push(p)
    seen.add(key)
  }
  // "Fill this in" says all there is to say about an empty box.
  return out.filter((p) => p.text === EMPTY || !out.some((o) => o !== p && o.text === EMPTY && atKey(o.at) === atKey(p.at)))
}

export const EMPTY = 'Fill this in.'

function place(e: SchemaProblem): At {
  return e.at.map((s) => (typeof s === 'object' ? s.key : s))
}

function say(e: SchemaProblem, root: Json): Problem[] {
  const at = place(e)
  const last = e.at[e.at.length - 1]
  const isKey = typeof last === 'object'
  const value: Json | undefined = isKey ? last.key : getAt(root, at)
  const d = e.detail ?? {}
  const one = (text: string, where: At = at): Problem[] => [{ at: where, text }]
  if (value === '' && ['type', 'pattern', 'enum', 'const', 'minLength', 'anyOf', 'oneOf'].includes(e.keyword)) return one(EMPTY)
  switch (e.keyword) {
    case 'required':
      return one(`${quoted(humanize(d.key as string))} is needed here.`, [...at, d.key as string])
    case 'dependentRequired':
      return one(`${quoted(humanize(d.because as string))} needs ${quoted(humanize(d.key as string))} beside it.`, [...at, d.key as string])
    case 'additionalProperties': {
      const near = closest(d.key as string, (d.allowed ?? []) as string[])
      return one(`${quoted(d.key)} is no setting of this${near ? `. Did you mean ${quoted(near)}?` : ' as it is now: take it out.'}`)
    }
    case 'type':
      if (typeof value === 'string' && isLikeNumber(value) && !d.expected?.includes('string')) return one(/\d/.test(value) ? `${quoted(value)} is no number here: write it without a comma, with a point for parts (1000, 0.5).` : 'Not a number yet.')
      return one(`This must be ${or((d.expected ?? []).map((t) => TYPE_WORDS[t]))}.`)
    case 'const':
    case 'enum':
      return one(notOneOf(value, (d.allowed ?? []) as Json[], isKey))
    case 'minimum':
      return one(`At least ${d.limit}.`)
    case 'maximum':
      return one(`At most ${d.limit}.`)
    case 'exclusiveMinimum':
      return one(`More than ${d.limit}.`)
    case 'exclusiveMaximum':
      return one(`Less than ${d.limit}.`)
    case 'minLength':
      return one(`At least ${d.limit} letters.`)
    case 'maxLength':
      return one(`At most ${d.limit} letters.`)
    case 'minItems':
      return one(d.limit === 1 ? 'This list needs at least one entry.' : `This list needs at least ${d.limit} entries.`)
    case 'maxItems':
      return one(`This list takes at most ${d.limit} ${d.limit === 1 ? 'entry' : 'entries'}.`)
    case 'uniqueItems':
      return one(`Entry ${(d.again ?? 0) + 1} is the same as entry ${(d.first ?? 0) + 1}.`, [...at, d.again ?? 0])
    case 'minProperties':
      return one(d.limit === 1 ? 'This needs at least one entry.' : `This needs at least ${d.limit} entries.`)
    case 'maxProperties':
      return one(`This takes at most ${d.limit} entries.`)
    case 'pattern':
      return one(patternWords(value, d.pattern as string, d.about, isKey))
    case 'not':
      return isKey ? one(`${quoted(value)} can't be a name here.`) : notWords(at, d.not, value)
    case 'anyOf':
    case 'oneOf':
      return either(e, at, value, isKey, root)
    case 'false':
      return one('Nothing may stand here.')
    default:
      return one(`${e.message[0].toUpperCase()}${e.message.slice(1)}.`)
  }
}

function patternWords(value: Json | undefined, pattern: string, about: string | undefined, isKey: boolean): string {
  const choices = choicesOfPattern(pattern)
  if (choices.length > 0) return notOneOf(value, choices, isKey)
  if (pattern.includes(':') && typeof value === 'string') {
    if (/[A-Z]/.test(value)) return `${quoted(value)}: an ID has small letters only.`
    if (/\s/.test(value)) return `${quoted(value)}: an ID has no spaces; use _ between words.`
    if (!value.includes(':')) return `${quoted(value)} needs its namespace before it, as in faetouched:${value.replace(/^#/, '')}.`
    if (value.startsWith('#') && !pattern.includes('#')) return `${quoted(value)}: a tag can't stand here, only one ID.`
    return `${quoted(value)} is no ID: small letters, digits, _ - . / and one colon.`
  }
  return `${quoted(value)} hasn't the right form${about ? `: ${about}` : '.'}`
}

function notOneOf(value: Json | undefined, allowed: readonly Json[], isKey: boolean): string {
  const names = allowed.filter((a) => typeof a === 'string') as string[]
  const near = typeof value === 'string' ? closest(value, names) : undefined
  const what = isKey ? 'no name that is known here' : 'not allowed here'
  if (near) return `${quoted(value)} is ${what}. Did you mean ${quoted(near)}?`
  if (allowed.length === 1) return `This must be ${quoted(allowed[0])}.`
  return allowed.length <= 12 ? `${quoted(value)} is ${what}: ${or(allowed.map((a) => (typeof a === 'string' ? a : JSON.stringify(a))))}.` : `${quoted(value)} is ${what}: choose one from the list.`
}

function notWords(at: At, not: unknown, value: Json | undefined): Problem[] {
  if (!isObject(not)) return [{ at, text: 'This form is not allowed.' }]
  if (Array.isArray(not.anyOf)) {
    const hit = not.anyOf.filter((n) => isObject(n) && Array.isArray(n.required) && isObject(value) && n.required.every((k) => Object.hasOwn(value, String(k))))
    return hit.flatMap((n) => notWords(at, n, value))
  }
  const keys = (Array.isArray(not.required) ? not.required : []) as string[]
  if (keys.length === 1) return [{ at: [...at, keys[0]], text: `${quoted(humanize(keys[0]))} has no place here as this is set: take it out.` }]
  if (keys.length === 2) return [{ at: [...at, keys[1]], text: `${quoted(humanize(keys[1]))} can't stand beside ${quoted(humanize(keys[0]))}: take one out.` }]
  return [{ at, text: 'This form is not allowed.' }]
}

function either(e: SchemaProblem, at: At, value: Json | undefined, isKey: boolean, root: Json): Problem[] {
  const branches = e.branches ?? []
  const here = (p: SchemaProblem) => p.at.length === e.at.length
  if (typeof value === 'string' && isLikeNumber(value)) {
    const number = branches.flat().find((p) => here(p) && p.keyword === 'type' && !p.detail?.expected?.includes('string'))
    if (number) return say(number, root)
  }
  if ((e.detail?.passed ?? 0) > 1) {
    return [{ at, text: 'Two forms at once: take one of them out.' }]
  }
  // Only keys missing: "one of these is needed".
  if (branches.every((b) => b.length > 0 && b.every((p) => p.keyword === 'required' && here(p)))) {
    const keys = [...new Set(branches.flatMap((b) => b.map((p) => p.detail?.key as string)))]
    return [{ at: [...at, keys[0]], text: `One of these is needed: ${or(keys.map((k) => humanize(k)))}.` }]
  }
  // A text that is none of the choices, and of no pattern beside them.
  const first = branches.map((b) => b[0]).filter((p) => p !== undefined)
  if (typeof value === 'string' && first.every((p) => here(p) && ['const', 'enum', 'pattern', 'type', 'anyOf', 'oneOf'].includes(p.keyword))) {
    const flat = first.flatMap((p) => (p.branches ? p.branches.map((b) => b[0]).filter((x) => x !== undefined) : [p]))
    const allowed = flat.flatMap((p) => (p.keyword === 'pattern' ? choicesOfPattern(p.detail?.pattern as string) : ((p.detail?.allowed ?? []) as Json[])))
    if (allowed.length > 0) return [{ at, text: notOneOf(value, [...new Set(allowed)], isKey) }]
    const pattern = flat.find((p) => p.keyword === 'pattern')
    if (pattern) return [{ at, text: patternWords(value, pattern.detail?.pattern as string, pattern.detail?.about, isKey) }]
  }
  // The form it comes nearest to says what is wrong: one of its own type, with the fewest and deepest faults.
  const wrongType = (b: SchemaProblem[]) =>
    b.some((p) => {
      if (!here(p)) return false
      if (p.keyword === 'type') return !(p.detail?.expected?.includes('integer') && typeof value === 'number')
      return p.keyword === 'const' && typeof p.detail?.allowed?.[0] !== typeof value
    })
  const usable = branches.filter((b) => !wrongType(b))
  if (usable.length === 0) {
    const wanted = branches.flatMap((b) => b.filter(here).flatMap((p) => (p.keyword === 'const' ? [quoted(p.detail?.allowed?.[0])] : (p.detail?.expected ?? []).map((t) => TYPE_WORDS[t]))))
    return [{ at, text: `This must be ${or([...new Set(wanted)])}.` }]
  }
  const best = usable.reduce((a, b) => (b.length < a.length ? b : a))
  return best.flatMap((p) => say(p, root))
}

/** The one of the names a slip of the hand is nearest to, if any is near. */
export function closest(word: string, names: readonly string[]): string | undefined {
  const bare = (s: string) => s.slice(s.indexOf(':') + 1).toLowerCase()
  let best: string | undefined
  let least = Math.max(1, Math.floor(bare(word).length / 3)) + 1
  for (const n of names) {
    const d = distance(bare(word), bare(n))
    if (d < least) {
      least = d
      best = n
    }
  }
  return best
}

/** How many letters to add, drop, change or swap to get from one word to the other. */
function distance(a: string, b: string): number {
  const rows = Array.from({ length: a.length + 1 }, (_, i) => [i, ...new Array<number>(b.length).fill(0)])
  for (let j = 0; j <= b.length; j++) rows[0][j] = j
  for (let i = 1; i <= a.length; i++) {
    for (let j = 1; j <= b.length; j++) {
      const change = rows[i - 1][j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1)
      rows[i][j] = Math.min(rows[i - 1][j] + 1, rows[i][j - 1] + 1, change)
      if (i > 1 && j > 1 && a[i - 1] === b[j - 2] && a[i - 2] === b[j - 1]) rows[i][j] = Math.min(rows[i][j], rows[i - 2][j - 2] + 1)
    }
  }
  return rows[a.length][b.length]
}
