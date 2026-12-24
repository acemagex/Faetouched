// The suite's JSON Schemas, read for an editor: what a place in a file may
// hold (`shapeAt`), and what is wrong with a value, in plain words at the field
// (`validate`). The rules are never copied here: an editor passes the schema
// files themselves, so a changed schema changes the form.
//
// tools/suite-schemas.js checks the suite's files on GitHub with this same code,
// and asks for `places: 'schema'`. `unsupported` lists anything a schema uses
// that this file does not know.
import { isObject, sameJson, toPointer, type Json, type Path } from './pointer.ts'

export type SchemaNode = boolean | { [keyword: string]: unknown }
/** Schema files by their path from one common folder: `cantrip/schemas/spell.schema.json`. */
export type SchemaFiles = Record<string, SchemaNode>

/** One schema inside the files, and where it stands. */
export interface Located {
  file: string
  /** JSON pointer inside the file: `/$defs/bonus`. */
  at: string
  schema: SchemaNode
}

export interface Problem {
  path: Path
  /** The schema keyword that failed, or a name of the editor's own for a check beyond the schema. */
  rule: string
  message: string
}

/** Words for what a schema only says in code; an editor passes its own. */
export interface Words {
  /**
   * Where a problem is put. Left out: at the field a form shows it at (a missing key at that key, a value that fits none of
   * several forms at what is wrong in the nearest). 'schema': where the schema says it, under its keyword.
   */
  places?: 'schema'
  /** By the name of a definition: `{ quantity: 'a Heddle quantity' }`. */
  defs?: Record<string, string>
  /** By the exact pattern. */
  patterns?: Record<string, string>
}

/** Every keyword that `validate` knows; tools/suite-schemas.js refuses a schema with any other. */
export const KEYWORDS: ReadonlySet<string> = new Set(
  `$schema $comment title description default examples $defs $ref type const enum minimum maximum exclusiveMinimum
  exclusiveMaximum minLength maxLength pattern minItems maxItems uniqueItems prefixItems items contains minContains
  maxContains required minProperties maxProperties properties patternProperties propertyNames additionalProperties
  dependentRequired allOf anyOf oneOf not if then else`.split(/\s+/),
)

const ID = 'a full ID such as minecraft:diamond: small letters, digits, _ . - and one colon'
const ID_SHORT = 'an ID in small letters, digits, _ . - and /'
/** The patterns the suite's schemas share. */
const PATTERN_WORDS: Record<string, string> = {
  '^[a-z0-9_.-]+:[a-z0-9_./-]+$': ID,
  '^([a-z0-9_.-]+:)?[a-z0-9_./-]+$': ID_SHORT,
  '^#?[a-z0-9_.-]+:[a-z0-9_./-]+$': 'a full ID such as minecraft:diamond, or a tag with # before it',
  '^#[0-9A-Fa-f]{6}$': 'a colour such as #7a3fd1',
}

// ---------- Finding schemas ----------

const unescapeStep = (s: string) => s.replaceAll('~1', '/').replaceAll('~0', '~')

export function locate(files: SchemaFiles, file: string, at = ''): Located {
  const root = files[file]
  if (root === undefined) throw new Error(`No schema file ${file}`)
  let schema: unknown = root
  for (const step of at.split('/').slice(1)) {
    schema = isObject(schema) || Array.isArray(schema) ? (schema as Record<string, unknown>)[unescapeStep(step)] : undefined
    if (schema === undefined) throw new Error(`${file} has nothing at ${at}`)
  }
  if (typeof schema !== 'boolean' && !isObject(schema)) throw new Error(`${file}#${at} is not a schema`)
  return { file, at, schema: schema as SchemaNode }
}

/** What a `$ref` in `from` names: a file beside it, a place in a file, or both. */
export function follow(files: SchemaFiles, from: Located, ref: string): Located {
  const [name = '', at = ''] = ref.split('#')
  if (name === '') return locate(files, from.file, at)
  const steps = from.file.split('/').slice(0, -1)
  for (const s of name.split('/')) {
    if (s === '..') steps.pop()
    else if (s !== '.') steps.push(s)
  }
  return locate(files, steps.join('/'), at)
}

const inside = (from: Located, ...steps: (string | number)[]): Located => ({
  file: from.file,
  at: from.at + steps.map((s) => '/' + String(s).replaceAll('~', '~0').replaceAll('/', '~1')).join(''),
  schema: steps.reduce<unknown>((v, s) => (v as Record<string | number, unknown>)[s], from.schema) as SchemaNode,
})

/** Each keyword this file does not know and each `$ref` that leads nowhere, with its place. */
export function unsupported(files: SchemaFiles): string[] {
  const found: string[] = []
  const maps = ['properties', 'patternProperties', '$defs']
  const lists = ['allOf', 'anyOf', 'oneOf', 'prefixItems']
  const single = ['items', 'contains', 'propertyNames', 'additionalProperties', 'not', 'if', 'then', 'else']
  const visit = (at: Located): void => {
    if (typeof at.schema === 'boolean') return
    for (const key of Object.keys(at.schema)) if (!KEYWORDS.has(key)) found.push(`${at.file}#${at.at}: ${key}`)
    if (typeof at.schema.$ref === 'string') {
      try {
        follow(files, at, at.schema.$ref)
      } catch (e) {
        found.push(`${at.file}#${at.at}: ${(e as Error).message}`)
      }
    }
    for (const m of maps) if (isObject(at.schema[m])) for (const k of Object.keys(at.schema[m])) visit(inside(at, m, k))
    for (const l of lists) if (Array.isArray(at.schema[l])) at.schema[l].forEach((_, i) => visit(inside(at, l, i)))
    for (const s of single) if (at.schema[s] !== undefined) visit(inside(at, s))
  }
  for (const file of Object.keys(files)) visit(locate(files, file))
  return found
}

// ---------- Checking ----------

const say = (v: unknown): string => (typeof v === 'string' ? `“${v}”` : JSON.stringify(v))
const listOf = (words: string[], last = 'or'): string => (words.length < 2 ? words.join('') : `${words.slice(0, -1).join(', ')} ${last} ${words.at(-1)}`)

const TYPE_WORDS: Record<string, string> = { null: 'nothing', boolean: 'yes or no', string: 'text', number: 'a number', integer: 'a whole number', array: 'a list', object: 'a group of fields' }

const typeOf = (v: Json): string => (v === null ? 'null' : Array.isArray(v) ? 'array' : typeof v)
const hasType = (v: Json, t: string): boolean => (t === 'integer' ? typeof v === 'number' && Number.isInteger(v) : t === 'number' ? typeof v === 'number' && Number.isFinite(v) : typeOf(v) === t)

const regexes = new Map<string, RegExp>()
function matches(pattern: string, text: string): boolean {
  let re = regexes.get(pattern)
  if (!re) regexes.set(pattern, (re = new RegExp(pattern, 'u')))
  return re.test(text)
}

/** The words a pattern allows, when it is only a list of them: `^(cantrip:)?(cast|hit)$`. */
export function patternChoices(pattern: string, value?: Json): string[] | null {
  const [, before, list] = /^\^(?:\(([a-z0-9_.-]+:)\)\?)?\(([a-z0-9_|]+)\)\$$/.exec(pattern) ?? []
  // Where the words may carry a namespace, they are offered as the value there now has them.
  const as = before && typeof value === 'string' && value.startsWith(before) ? before : ''
  return list ? list.split('|').map((w) => as + w) : null
}

function patternWords(pattern: string, words?: Words): string {
  const known = words?.patterns?.[pattern] ?? PATTERN_WORDS[pattern]
  if (known) return known
  const choices = patternChoices(pattern)
  return choices ? `one of ${choices.join(', ')}` : `text of the form ${pattern}`
}

function rangeWords(s: Record<string, unknown>): string {
  const low = s.minimum ?? s.exclusiveMinimum
  const high = s.maximum ?? s.exclusiveMaximum
  if (low !== undefined && high !== undefined) return s.exclusiveMinimum !== undefined ? `above ${low}, up to ${high}` : s.exclusiveMaximum !== undefined ? `from ${low} to below ${high}` : `from ${low} to ${high}`
  if (low !== undefined) return s.exclusiveMinimum !== undefined ? `above ${low}` : `${low} or more`
  if (high !== undefined) return s.exclusiveMaximum !== undefined ? `below ${high}` : `${high} or less`
  return ''
}

/** What a schema asks for, in a few words: "a whole number (1 or more)". */
export function inWords(files: SchemaFiles, at: Located, words?: Words): string {
  const s = at.schema
  if (typeof s === 'boolean') return s ? 'anything' : 'nothing'
  if (typeof s.$ref === 'string') {
    const def = s.$ref.split('/').at(-1)!
    return words?.defs?.[def] ?? inWords(files, follow(files, at, s.$ref), words)
  }
  if (s.const !== undefined) return say(s.const)
  if (Array.isArray(s.enum)) return listOf(s.enum.map(say))
  if (typeof s.pattern === 'string') return patternWords(s.pattern, words)
  const type = Array.isArray(s.type) ? s.type : s.type === undefined ? [] : [s.type as string]
  const range = rangeWords(s)
  if (type.length > 0) return listOf(type.map((t) => TYPE_WORDS[t as string] ?? String(t))) + (range && ` (${range})`)
  for (const key of ['anyOf', 'oneOf']) if (Array.isArray(s[key])) return listOf([...new Set(s[key].map((_, i) => inWords(files, inside(at, key, i), words)))])
  if (Array.isArray(s.required)) return listOf(s.required.map(say), 'and')
  return 'another form'
}

/** The closest of some known words to a mistyped one, when it is close. */
export function nearest(word: string, known: readonly string[]): string | undefined {
  let best: string | undefined
  let least = Math.max(1, Math.floor(word.length / 4)) + 1
  for (const k of known) {
    let row = Array.from({ length: k.length + 1 }, (_, i) => i)
    for (let i = 1; i <= word.length; i++) {
      const next = [i]
      for (let j = 1; j <= k.length; j++) next[j] = Math.min(row[j]! + 1, next[j - 1]! + 1, row[j - 1]! + (word[i - 1] === k[j - 1] ? 0 : 1))
      row = next
    }
    if (row[k.length]! < least) {
      least = row[k.length]!
      best = k
    }
  }
  return best
}

/** What is wrong with a value, at the places where it is wrong. Empty: the schema takes it. */
export function validate(files: SchemaFiles, at: Located, value: Json, words?: Words): Problem[] {
  const seen = new Set<string>()
  return check(files, at, value, [], words, new Set()).filter((p) => {
    const key = JSON.stringify([p.path, p.message])
    return !seen.has(key) && seen.add(key)
  })
}

function check(files: SchemaFiles, at: Located, value: Json, path: Path, words: Words | undefined, active: ReadonlySet<string>): Problem[] {
  const s = at.schema
  if (s === true) return []
  if (s === false) return [{ path, rule: 'false', message: 'Has no place here: take it out.' }]
  const out: Problem[] = []
  const inSchema = words?.places === 'schema'
  const add = (rule: string, message: string, where: Path = path) => void out.push({ path: where, rule, message })
  /** A schema for the same value, and one for a value inside it (where a `$ref` may come round again). */
  const same = (sub: Located) => check(files, sub, value, path, words, active)
  const within = (sub: Located, v: Json, step: string | number) => check(files, sub, v, [...path, step], words, new Set())

  if (typeof s.$ref === 'string') {
    const to = follow(files, at, s.$ref)
    const key = `${to.file}#${to.at}`
    if (active.has(key)) throw new Error(`${key} refers to itself`)
    out.push(...check(files, to, value, path, words, new Set([...active, key])))
  }
  if (s.type !== undefined) {
    const types = (Array.isArray(s.type) ? s.type : [s.type]) as string[]
    if (!types.some((t) => hasType(value, t))) {
      const { type: _, ...rest } = s
      const range = rangeWords(rest)
      add('type', `Needs ${listOf(types.map((t) => TYPE_WORDS[t] ?? t))}${range && ` (${range})`}, not ${typeof value === 'number' ? value : value === '' ? 'an empty text' : (TYPE_WORDS[typeOf(value)] ?? typeOf(value))}.`)
    }
  }
  if (s.const !== undefined && !sameJson(value, s.const as Json)) add('const', `Must be ${say(s.const)}.`)
  if (Array.isArray(s.enum) && !s.enum.some((e) => sameJson(value, e as Json))) add('enum', `${say(value)} isn't one of the choices: ${s.enum.map((e) => (typeof e === 'string' ? e : say(e))).join(', ')}.`)
  if (typeof value === 'number') {
    const low = (typeof s.minimum === 'number' && value < s.minimum && 'minimum') || (typeof s.exclusiveMinimum === 'number' && value <= s.exclusiveMinimum && 'exclusiveMinimum')
    const high = (typeof s.maximum === 'number' && value > s.maximum && 'maximum') || (typeof s.exclusiveMaximum === 'number' && value >= s.exclusiveMaximum && 'exclusiveMaximum')
    if (low || high) add((low || high) as string, `Must be ${rangeWords(s)}; this is ${value}.`)
  }
  if (typeof value === 'string') {
    const length = [...value].length
    if (typeof s.minLength === 'number' && length < s.minLength) add('minLength', s.minLength === 1 ? 'Needs some text.' : `Needs at least ${s.minLength} letters.`)
    if (typeof s.maxLength === 'number' && length > s.maxLength) add('maxLength', `At most ${s.maxLength} letters; this has ${length}.`)
    if (typeof s.pattern === 'string' && !matches(s.pattern, value)) add('pattern', `${value === '' ? 'Needs' : `${say(value)} isn't`} ${patternWords(s.pattern, words)}.`)
  }
  const here: Here = { files, at, s, path, words, inSchema, add, within, out }
  if (Array.isArray(value)) checkList(here, value)
  if (isObject(value)) checkObject(here, value)

  for (const i of indexes(s.allOf)) out.push(...same(inside(at, 'allOf', i)))
  for (const key of ['anyOf', 'oneOf'] as const) {
    const tries = indexes(s[key]).map((i) => ({ at: inside(at, key, i), problems: same(inside(at, key, i)) }))
    if (tries.length === 0) continue
    const passed = tries.filter((t) => t.problems.length === 0).length
    if (passed === 0) {
      const near = closest(files, key, tries, path, words)
      if (inSchema) add(key, `Fits no form of several. ${near.map((p) => `${toPointer(p.path) || 'Here'}: ${p.message}`).join(' ')}`)
      else out.push(...near)
    }
    else if (key === 'oneOf' && passed > 1) add('oneOf', `Fits ${passed} forms that shut each other out: keep one of ${listOf(tries.filter((t) => t.problems.length === 0).map((t) => inWords(files, t.at, words)))}.`)
  }
  if (s.not !== undefined && same(inside(at, 'not')).length === 0) {
    const banned = isObject(value) && !inSchema ? bannedKeys(files, inside(at, 'not')).filter((k) => Object.hasOwn(value, k)) : []
    if (banned.length > 0) for (const k of banned) add('not', 'Has no place with the other choices here: take it out.', [...path, k])
    else {
      // The schema's own words where it gives some: `not: { enum: [...], description: "A pulse may hold no zone." }`.
      const why = isObject(s.not) && typeof s.not.description === 'string' ? ` ${s.not.description}` : ''
      add('not', `${typeof value === 'object' ? 'This' : say(value)} is not allowed here.${why}`)
    }
  }
  if (s.if !== undefined) {
    const branch = same(inside(at, 'if')).length === 0 ? 'then' : 'else'
    if (s[branch] !== undefined) out.push(...same(inside(at, branch)))
  }
  return out
}

const indexes = (list: unknown): number[] => (Array.isArray(list) ? list.map((_, i) => i) : [])

/** The keys a `not` forbids, when that is all it says: `{ required: ["tag"] }`, or any of several. */
function bannedKeys(files: SchemaFiles, at: Located): string[] {
  const s = at.schema
  if (typeof s === 'boolean') return []
  if (Array.isArray(s.required) && s.required.length === 1) return s.required as string[]
  return indexes(s.anyOf).flatMap((i) => bannedKeys(files, inside(at, 'anyOf', i)))
}

/** The message for a value that fits none of several forms: the nearest form's own problems where one is clearly meant. */
function closest(files: SchemaFiles, rule: string, tries: { at: Located; problems: Problem[] }[], path: Path, words?: Words): Problem[] {
  const meant = tries.filter((t) => !t.problems.some((p) => p.path.length === path.length && ['type', 'const', 'enum', 'pattern', 'anyOf', 'oneOf'].includes(p.rule)))
  const best = meant.toSorted((a, b) => a.problems.length - b.problems.length)[0]
  if (best && meant.length < tries.length) return best.problems
  // Every form wants another key: `colour` or `color`.
  const wanted = tries.map((t) => (t.problems.length === 1 && t.problems[0]!.rule === 'required' ? String(t.problems[0]!.path.at(-1)) : null))
  if (wanted.every((k) => k !== null)) return [{ path: [...path, wanted[0]!], rule, message: `Needs a value${wanted.length > 1 ? ` (here, or as ${listOf(wanted.slice(1).map(say))})` : ''}.` }]
  if (best) return best.problems
  return [{ path, rule, message: `Needs ${listOf([...new Set(tries.map((t) => inWords(files, t.at, words)))])}.` }]
}

/** One value being checked, for the parts of `check` that look inside it. */
interface Here {
  files: SchemaFiles
  at: Located
  s: Record<string, unknown>
  path: Path
  words: Words | undefined
  inSchema: boolean
  add: (rule: string, message: string, where?: Path) => void
  within: (sub: Located, v: Json, step: string | number) => Problem[]
  out: Problem[]
}

function checkList({ files, at, s, words, add, within, out }: Here, value: Json[]): void {
  const entries = (n: number) => `${n} ${n === 1 ? 'entry' : 'entries'}`
  if (typeof s.minItems === 'number' && value.length < s.minItems) add('minItems', `Needs at least ${entries(s.minItems)}.`)
  if (typeof s.maxItems === 'number' && value.length > s.maxItems) add('maxItems', `Takes at most ${entries(s.maxItems)}; this has ${value.length}.`)
  if (s.uniqueItems === true) value.forEach((v, i) => value.slice(0, i).some((u) => sameJson(u, v)) && add('uniqueItems', `${typeof v === 'object' ? `Entry ${i + 1}` : say(v)} is in the list twice.`))
  const first = indexes(s.prefixItems)
  for (const i of first) if (i < value.length) out.push(...within(inside(at, 'prefixItems', i), value[i]!, i))
  if (s.items !== undefined) for (let i = first.length; i < value.length; i++) out.push(...within(inside(at, 'items'), value[i]!, i))
  if (s.contains !== undefined) {
    const fits = value.filter((v, i) => within(inside(at, 'contains'), v, i).length === 0).length
    const least = typeof s.minContains === 'number' ? s.minContains : 1
    if (fits < least) add(s.minContains === undefined ? 'contains' : 'minContains', `Needs at least ${entries(least)} that ${least === 1 ? 'is' : 'are'} ${inWords(files, inside(at, 'contains'), words)}.`)
    if (typeof s.maxContains === 'number' && fits > s.maxContains) add('maxContains', `Takes at most ${entries(s.maxContains)} that ${s.maxContains === 1 ? 'is' : 'are'} ${inWords(files, inside(at, 'contains'), words)}.`)
  }
}

function checkObject({ at, s, path, inSchema, add, within, out }: Here, value: { [key: string]: Json }): void {
  const keys = Object.keys(value)
  const missing = (rule: string, key: string, why = '') => (inSchema ? add(rule, `Needs “${key}”${why}.`) : add(rule, `Needs a value${why}.`, [...path, key]))
  for (const key of (s.required as string[] | undefined) ?? []) if (!Object.hasOwn(value, key)) missing('required', key)
  if (typeof s.minProperties === 'number' && keys.length < s.minProperties) add('minProperties', `Needs at least ${s.minProperties} of its fields.`)
  if (typeof s.maxProperties === 'number' && keys.length > s.maxProperties) add('maxProperties', `Takes at most ${s.maxProperties} fields.`)
  if (isObject(s.dependentRequired))
    for (const [key, needs] of Object.entries(s.dependentRequired))
      if (Object.hasOwn(value, key)) for (const need of needs as string[]) if (!Object.hasOwn(value, need)) missing('dependentRequired', need, `, because “${key}” has one`)
  if (s.propertyNames !== undefined) for (const key of keys) for (const p of within(inside(at, 'propertyNames'), key, inSchema ? `<key:${key}>` : key)) out.push({ ...p, rule: inSchema ? p.rule : 'propertyNames', message: `The name: ${p.message}` })
  const known = new Set<string>()
  for (const key of isObject(s.properties) ? Object.keys(s.properties) : [])
    if (Object.hasOwn(value, key)) {
      known.add(key)
      out.push(...within(inside(at, 'properties', key), value[key]!, key))
    }
  for (const pattern of isObject(s.patternProperties) ? Object.keys(s.patternProperties) : [])
    for (const key of keys)
      if (matches(pattern, key)) {
        known.add(key)
        out.push(...within(inside(at, 'patternProperties', pattern), value[key]!, key))
      }
  if (s.additionalProperties !== undefined)
    for (const key of keys) {
      if (known.has(key)) continue
      if (s.additionalProperties === false) {
        const near = nearest(key, isObject(s.properties) ? Object.keys(s.properties) : [])
        add('additionalProperties', `“${key}” isn't a field here${near ? `; did you mean “${near}”?` : ': take it out.'}`, [...path, key])
      } else out.push(...within(inside(at, 'additionalProperties'), value[key]!, key))
    }
}

// ---------- What a place may hold ----------

/** Everything the schemas say about one place, for the form that draws it. */
export interface Shape {
  /** Every schema that applies here, with `$ref`, `allOf` and the `if` that holds for this value followed. */
  parts: Located[]
  /** The names of the definitions passed on the way: `['pieceList']`. */
  defs: string[]
  description?: string
  /** What the schema says is used when the field is left out. */
  fallback?: string
  types: string[]
  constant?: Json
  choices?: Json[]
  range?: { min?: number; max?: number; words: string }
  pattern?: string
  /** An object's named fields, in the schema's order. */
  fields: Map<string, Located[]>
  required: Set<string>
  /** Fields that have no place beside what stands there now (a `not` that holds): a tag where the bonus is for all. */
  banned: Set<string>
  /** What keys outside `fields` hold: a map's values. Absent: no such keys. */
  others?: Located[]
  keys?: Located[]
  items?: Located[]
  atLeast?: number
  /** Several forms to choose from (`anyOf`, `oneOf`). */
  forms?: Located[]
}

/** The shape of a place whose value is `value` (which decides the `if`s), from all the schemas that apply to it. */
export function shapeAt(files: SchemaFiles, from: readonly Located[], value: Json | undefined): Shape {
  const shape: Shape = { parts: [], defs: [], types: [], fields: new Map(), required: new Set(), banned: new Set() }
  const add = (at: Located): void => {
    const s = at.schema
    if (typeof s === 'boolean') return
    shape.parts.push(at)
    if (typeof s.description === 'string') shape.description ??= s.description
    if (typeof s.$ref === 'string') {
      shape.defs.push(s.$ref.split('/').at(-1)!)
      add(follow(files, at, s.$ref))
    }
    if (s.type !== undefined) shape.types = narrow(shape.types, (Array.isArray(s.type) ? s.type : [s.type]) as string[])
    if (s.const !== undefined) shape.constant = s.const as Json
    if (s.default !== undefined) shape.fallback ??= typeof s.default === 'string' ? s.default : JSON.stringify(s.default)
    if (Array.isArray(s.enum)) shape.choices = shape.choices ? shape.choices.filter((c) => (s.enum as Json[]).some((e) => sameJson(e, c))) : (s.enum as Json[])
    if (typeof s.pattern === 'string') {
      shape.pattern ??= s.pattern
      shape.choices ??= patternChoices(s.pattern, value) ?? undefined
    }
    const words = rangeWords(s)
    if (words) shape.range = { min: (s.minimum ?? s.exclusiveMinimum) as number | undefined, max: (s.maximum ?? s.exclusiveMaximum) as number | undefined, words }
    for (const key of isObject(s.properties) ? Object.keys(s.properties) : []) shape.fields.set(key, [...(shape.fields.get(key) ?? []), inside(at, 'properties', key)])
    for (const key of (s.required as string[] | undefined) ?? []) shape.required.add(key)
    if (s.not !== undefined) for (const key of bannedKeys(files, inside(at, 'not'))) shape.banned.add(key)
    if (s.additionalProperties !== undefined && s.additionalProperties !== false) shape.others = [...(shape.others ?? []), inside(at, 'additionalProperties')]
    if (s.propertyNames !== undefined) shape.keys = [...(shape.keys ?? []), inside(at, 'propertyNames')]
    if (s.items !== undefined) shape.items = [...(shape.items ?? []), inside(at, 'items')]
    if (typeof s.minItems === 'number') shape.atLeast = Math.max(shape.atLeast ?? 0, s.minItems)
    for (const i of indexes(s.allOf)) add(inside(at, 'allOf', i))
    for (const key of ['anyOf', 'oneOf'] as const) {
      const forms = indexes(s[key]).map((i) => inside(at, key, i))
      // `oneOf: [{ required: [colour] }, { required: [color] }]` is a rule about fields, not a choice of forms.
      if (forms.length > 0 && !forms.every((f) => isObject(f.schema) && Object.keys(f.schema).every((k) => k === 'required'))) shape.forms ??= forms
    }
    if (s.if !== undefined && value !== undefined) {
      const branch = validate(files, inside(at, 'if'), value).length === 0 ? 'then' : 'else'
      if (s[branch] !== undefined) add(inside(at, branch))
    }
  }
  from.forEach(add)
  // "(default 8)" in a description is the schema's own word for it.
  shape.fallback ??= /\bdefault:? ([^\s;,.()]+(?:\.\d+)?)/.exec(shape.description ?? '')?.[1]
  return shape
}

const narrow = (a: string[], b: string[]): string[] => (a.length === 0 ? b : a.flatMap((t) => (b.includes(t) ? [t] : t === 'number' && b.includes('integer') ? ['integer'] : [])))

/**
 * The form of several that a value has now: the one it passes, else the one of its type. `before` is the form it had:
 * text that suits none (a number's box, emptied or half typed) stays in the box it is typed in.
 */
export function formOf(files: SchemaFiles, forms: readonly Located[], value: Json, before = -1): number {
  const problems = forms.map((f) => validate(files, f, value))
  const fits = problems.findIndex((p) => p.length === 0)
  if (fits >= 0) return fits
  if (typeof value === 'string' && before >= 0) return before
  return Math.max(0, problems.findIndex((p) => !p.some((q) => q.path.length === 0 && ['type', 'const', 'enum', 'anyOf'].includes(q.rule))))
}

/** A value to start one of several forms with: one that no other form takes for its own. */
export function startForm(files: SchemaFiles, forms: readonly Located[], i: number): Json {
  const start = startValue(files, [forms[i]!])
  return [start, {}, [], ''].find((v) => formOf(files, forms, v) === i) ?? start
}

/** A value to start a place with: what the schema fixes, its required fields, else the emptiest thing of its type. */
export function startValue(files: SchemaFiles, from: readonly Located[], depth = 0): Json {
  const shape = shapeAt(files, from, undefined)
  if (shape.constant !== undefined) return shape.constant
  if (shape.choices) return shape.choices[0] ?? ''
  if (shape.types.length === 0 && shape.forms) return startValue(files, [shape.forms[0]!], depth)
  switch (shape.types[0]) {
    case 'boolean':
      return true
    case 'number':
    case 'integer':
      return Math.max(shape.range?.min ?? 0, 0)
    case 'array':
      return shape.atLeast && shape.items && depth < 6 ? Array.from({ length: shape.atLeast }, () => startValue(files, shape.items!, depth + 1)) : []
    case 'object':
      return depth < 6 ? Object.fromEntries([...shape.fields].filter(([k]) => shape.required.has(k)).map(([k, at]) => [k, startValue(files, at, depth + 1)])) : {}
    case 'null':
      return null
    default:
      return ''
  }
}
