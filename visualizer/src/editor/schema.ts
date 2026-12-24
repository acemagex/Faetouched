// What a mod's own JSON schemas (suite/<mod>/schemas/) allow at one place of a file, in the
// form an editor needs: which keys may stand here, what each may be, its limits and its help text.
// Nothing about any mod is written down here: a schema that changes changes the editor.
//
// How a schema's writer steers the editor, in plain JSON Schema:
// - "description" is a field's help text, "title" its name.
// - A definition whose name ends in "Id" says what an ID points at: a field that is
//   { "$ref": "common.schema.json#/$defs/spellId" } gets the list of spells ("spell" is the kind's name, "item" the game's items).
// - anyOf (or oneOf) of { "const", "description" } is a list of choices with a line on each; a "pattern" beside them lets
//   other text stand too.
// - allOf of { "if": { "properties": { "piece": { "const": "x" } } }, "then": ... } gives the keys that belong to that choice.
import { createValidator, type JsonSchema, type SchemaProblem, type Validator } from '../../../tools/lib/json-schema.mjs'
import { isObject, type Json, type JsonObject } from './json.ts'
import { isLikeNumber } from './typed.ts'

/** One mod's schemas and those they lean on, by their path from the repository's root. */
export type SchemaFiles = Readonly<Record<string, JsonSchema>>

/** A schema, and the file its relative $refs are read from. */
export interface Part {
  schema: JsonSchema
  file: string
}

/** What holds at a place: every part of it at once. */
export type Where = readonly Part[]

export interface Option {
  value: Json
  about?: string
}

export interface Prop {
  key: string
  where: Where
  required: boolean
}

/** One of several forms a value may take ("a number" or "a rule"). */
export interface Form {
  label: string
  about?: string
  where: Where
  /** The narrower place it begins as when it is chosen: the same, but for one form of a choice within a choice. */
  begin: Where
}

export type JsonType = 'null' | 'boolean' | 'object' | 'array' | 'number' | 'integer' | 'string'

export interface Shape {
  title?: string
  about?: string
  /** The definitions it came through, outermost first: ["spellId", "id"]. */
  refs: string[]
  /** What it may be; null for anything. */
  types: JsonType[] | null
  fixed?: Json
  start?: Json
  options: Option[]
  /** Whether other text than the options may stand here. */
  open: boolean
  min?: number
  max?: number
  above?: number
  below?: number
  /** The patterns a text here is held to. */
  patterns: string[]
  minItems: number
  maxItems?: number
  props: Prop[]
  /** What a key that is not listed holds; false: no such key; null: anything. */
  rest: Where | false | null
  /** What such a key itself must be. */
  keys: Where | null
  items: Where | null
  /** Keys that may not stand here as the value is now. */
  shut: string[]
  /** Groups of keys of which one is needed; `only`: no more than one. */
  oneOf: { keys: string[]; only: boolean }[]
  forms: Form[]
  /** The form the value has now, -1 for none. */
  form: number
  /** Keys whose value decides which other keys belong, with what the schema says of each value. */
  switches: Map<string, Option[]>
  never: boolean
}

export class Schemas {
  readonly files: SchemaFiles
  private readonly validator: Validator

  constructor(files: SchemaFiles) {
    this.files = files
    this.validator = createValidator({
      resolveFile: (base, relative) => (relative ? resolvePath(base, relative) : base),
      loadSchema: (file) => {
        const s = files[file]
        if (s === undefined) throw new Error(`The schema ${file} is not among the ones loaded.`)
        return s
      },
    })
  }

  /** A whole file's schema as a place. */
  root(file: string): Where {
    return [{ schema: this.files[file] ?? false, file }]
  }

  /** What is wrong with a value, in the validator's own terms (plain.ts says it in words). */
  errors(where: Where, value: unknown): SchemaProblem[] {
    return where.flatMap((p) => this.validator.validate(value, p.schema, p.file))
  }

  fits(where: Where, value: unknown): boolean {
    return where.every((p) => this.validator.validate(value, p.schema, p.file).length === 0)
  }

  resolve(part: Part): Part & { name: string } {
    const ref = (part.schema as { $ref: string }).$ref
    const t = this.validator.resolveRef(ref, part.file)
    return { schema: t.schema, file: t.file, name: t.pointer.split('/').pop() ?? '' }
  }

  /** `picked`: the form chosen on the page, for a value that fits none yet: an empty box can be a number's or a text's. */
  shape(where: Where, value: Json | undefined, picked?: number): Shape {
    return new Reading(this, value, picked).read(where)
  }
}

function resolvePath(base: string, relative: string): string {
  const out = base.split('/').slice(0, -1)
  for (const seg of relative.split('/')) {
    if (seg === '..') out.pop()
    else if (seg !== '.') out.push(seg)
  }
  return out.join('/')
}

const asList = (v: unknown): unknown[] => (Array.isArray(v) ? v : v === undefined ? [] : [v])
const record = (v: unknown): Record<string, JsonSchema> => (isObject(v) ? (v as unknown as Record<string, JsonSchema>) : {})
const words = (v: unknown): string | undefined => (typeof v === 'string' && v !== '' ? v : undefined)

/** The choices a pattern like ^(cantrip:)?(cast|hit|kill)$ spells out, or none. */
export function choicesOfPattern(pattern: string): string[] {
  const m = /^\^(?:\([^()|]+\)\?)?\((?:\?:)?([\w.|-]+)\)\$$/.exec(pattern)
  return m ? m[1].split('|') : []
}

const PRESENCE = new Set(['required', 'not', 'title', 'description', '$comment'])

class Reading {
  private readonly out: Shape = {
    refs: [], types: null, options: [], open: false, patterns: [], minItems: 0, props: [], rest: null, keys: null, items: null, shut: [],
    oneOf: [], forms: [], form: -1, switches: new Map(), never: false,
  }
  private readonly schemas: Schemas
  private readonly value: Json | undefined
  private readonly picked: number | undefined
  private depth = 0

  constructor(schemas: Schemas, value: Json | undefined, picked?: number) {
    this.schemas = schemas
    this.picked = picked
    this.value = value
  }

  read(where: Where): Shape {
    for (const p of where) this.visit(p)
    // A key that is allowed nowhere and also absent is only noise.
    const props = new Map(this.out.props.map((p) => [p.key, p]))
    for (const [key, options] of this.out.switches) if (!props.has(key) && options.length > 0) this.out.props.push({ key, where: [], required: false })
    return this.out
  }

  private prop(key: string): { key: string; where: Part[]; required: boolean } {
    let p = this.out.props.find((x) => x.key === key)
    if (!p) this.out.props.push((p = { key, where: [], required: false }))
    return p as { key: string; where: Part[]; required: boolean }
  }

  private visit(part: Part): void {
    const { schema: s, file } = part
    const out = this.out
    if (s === true) return
    if (s === false) {
      out.never = true
      return
    }
    if (++this.depth > 200) throw new Error(`${file}: a schema that leads back to itself`)
    const here = (schema: unknown): Part => ({ schema: schema as JsonSchema, file })
    out.title ??= words(s.title)
    out.about ??= words(s.description)
    if ('default' in s) out.start ??= s.default as Json
    if (typeof s.$ref === 'string') {
      const t = this.schemas.resolve(part)
      out.refs.push(t.name)
      this.visit(t)
    }
    if (s.type !== undefined) {
      const types = asList(s.type) as JsonType[]
      out.types = out.types === null ? types : meet(out.types, types)
    }
    if ('const' in s) out.fixed = s.const as Json
    if (Array.isArray(s.enum)) this.choices((s.enum as Json[]).map((value) => ({ value })))
    if (typeof s.minimum === 'number') out.min = Math.max(out.min ?? -Infinity, s.minimum)
    if (typeof s.maximum === 'number') out.max = Math.min(out.max ?? Infinity, s.maximum)
    if (typeof s.exclusiveMinimum === 'number') out.above = Math.max(out.above ?? -Infinity, s.exclusiveMinimum)
    if (typeof s.exclusiveMaximum === 'number') out.below = Math.min(out.below ?? Infinity, s.exclusiveMaximum)
    if (typeof s.pattern === 'string') {
      out.patterns.push(s.pattern)
      const list = choicesOfPattern(s.pattern)
      if (list.length > 0) this.choices(list.map((value) => ({ value })))
    }
    if (typeof s.minItems === 'number') out.minItems = Math.max(out.minItems, s.minItems)
    if (typeof s.maxItems === 'number') out.maxItems = Math.min(out.maxItems ?? Infinity, s.maxItems)
    if (s.items !== undefined) out.items = [...(out.items ?? []), here(s.items)]
    for (const [key, sub] of Object.entries(record(s.properties))) this.prop(key).where.push(here(sub))
    for (const key of asList(s.required) as string[]) this.prop(key).required = true
    if (s.propertyNames !== undefined) out.keys = [...(out.keys ?? []), here(s.propertyNames)]
    if (s.additionalProperties === false) out.rest = false
    else if (isObject(s.additionalProperties) && out.rest !== false) out.rest = [...(out.rest ?? []), here(s.additionalProperties)]
    for (const sub of Object.values(record(s.patternProperties))) if (sub !== true) out.rest = [...(out.rest || []), here(sub)]
    if (isObject(s.dependentRequired) && isObject(this.value)) {
      for (const [key, needs] of Object.entries(s.dependentRequired)) if (Object.hasOwn(this.value, key)) for (const n of needs as string[]) this.prop(n).required = true
    }
    if (s.not !== undefined) this.not(s.not as JsonSchema)
    for (const sub of asList(s.allOf)) this.visit(here(sub))
    if (s.if !== undefined) this.condition(here(s.if), s.then, s.else, here)
    if (Array.isArray(s.anyOf)) this.either(s.anyOf.map(here), false)
    if (Array.isArray(s.oneOf)) this.either(s.oneOf.map(here), true)
  }

  private choices(list: Option[]): void {
    const { options } = this.out
    if (options.length === 0) options.push(...list)
    else {
      // Two lists at one place: only what both hold, with the help text of whichever has one.
      const both = options.flatMap((o) => {
        const x = list.find((l) => l.value === o.value)
        return x ? [{ value: o.value, about: o.about ?? x.about }] : []
      })
      options.splice(0, options.length, ...both)
    }
  }

  private not(s: JsonSchema): void {
    if (typeof s === 'boolean') return
    for (const sub of asList(s.anyOf)) this.not(sub as JsonSchema)
    const keys = asList(s.required) as string[]
    if (keys.length === 1) this.out.shut.push(keys[0])
    else if (keys.length === 2 && isObject(this.value)) {
      for (const [i, k] of keys.entries()) if (Object.hasOwn(this.value, k)) this.out.shut.push(keys[1 - i])
    }
  }

  private condition(test: Part, then: unknown, other: unknown, here: (s: unknown) => Part): void {
    // "if piece is x": x is one of that key's choices, whatever it is now.
    const props = Object.entries(record((test.schema as JsonObject).properties)).filter(([, v]) => isObject(v) && ('const' in v || 'enum' in v))
    if (props.length === 1 && then !== undefined) {
      const [key, v] = props[0]
      const about = this.aboutOf(here(then))
      const list = this.out.switches.get(key) ?? []
      this.out.switches.set(key, list)
      const values = 'const' in (v as object) ? [(v as { const: Json }).const] : ((v as unknown as { enum: Json[] }).enum)
      for (const value of values) if (!list.some((o) => o.value === value)) list.push({ value, about })
    }
    const branch = this.schemas.fits([test], this.value) ? then : other
    if (branch !== undefined) this.visit(here(branch))
  }

  private aboutOf(part: Part): string | undefined {
    const s = part.schema
    if (typeof s === 'boolean') return undefined
    return words(s.description) ?? (typeof s.$ref === 'string' ? this.aboutOf(this.schemas.resolve(part)) : undefined)
  }

  private either(parts: Part[], only: boolean): void {
    const out = this.out
    if (parts.every((p) => isObject(p.schema) && Object.keys(p.schema).every((k) => PRESENCE.has(k)))) {
      const each = parts.map((p) => asList((p.schema as JsonObject).required) as string[])
      const keys = each.flat()
      if (keys.length > 0) out.oneOf.push({ keys, only })
      // "colour" or "color", not both: with one there, the other has no place.
      const value = this.value
      if (only && isObject(value) && each.every((k) => k.length === 1)) {
        const there = keys.find((k) => Object.hasOwn(value, k))
        if (there !== undefined) out.shut.push(...keys.filter((k) => k !== there))
      }
      return
    }
    // Every form a text with a list or a pattern: one box with choices.
    const texts = parts.map((p) => this.text(p))
    if (texts.every((t) => t !== null)) {
      this.choices(texts.flatMap((t) => t.options))
      if (texts.some((t) => t.open)) out.open = true
      return
    }
    const forms = this.formsOf(parts)
    let form = this.value === undefined ? -1 : forms.findIndex((f) => this.schemas.fits([...f.where, ...f.begin], this.value))
    if (form < 0 && this.value !== undefined) form = this.picked !== undefined && this.picked < forms.length ? this.picked : this.nearest(forms)
    if (form >= 0) this.visit(forms[form].where[0])
    // Set after the visit: a form that is a choice itself has its own among these. Of two sets side by side the later is the narrower.
    out.forms = forms
    out.form = form
  }

  /** The forms side by side. One that is a choice of forms itself ("a quantity": a number, or a rule) gives each of its own. */
  private formsOf(parts: readonly Part[]): Form[] {
    const out: Form[] = []
    // A plain number is a plain number, whichever of the forms it came by.
    const isNew = (label: string) => !PLAIN.has(label) || !out.some((o) => o.label === label)
    for (const p of parts) {
      const shape = new Reading(this.schemas, undefined).read([p])
      const own: Form = { label: labelOf(shape), about: shape.about, where: [p], begin: [p] }
      const inner = shape.forms.length > 1 ? shape.forms.filter((x) => isNew(x.label)) : [own].filter((x) => isNew(x.label))
      for (const x of inner) out.push(x === own ? own : { label: inner.length === 1 ? own.label : x.label, about: x.about ?? own.about, where: [p], begin: x.begin })
    }
    return out
  }

  /** The form a value that fits none is nearest to: of its type, with the most of its keys. */
  private nearest(forms: readonly Form[]): number {
    let best = -1
    let score = 0
    forms.forEach((f, i) => {
      const shape = new Reading(this.schemas, undefined).read(f.begin)
      const v = this.value
      if (typeof v === 'string' && isLikeNumber(v)) {
        // An empty box, "-" or "1,000": a number (or, empty, a text) still to come, never the one fixed word beside them.
        if (best < 0 && shape.fixed === undefined && (shape.types ?? ['string']).some((t) => t === 'number' || t === 'integer' || (t === 'string' && v === ''))) best = i
        return
      }
      // 0.5 is a whole number gone wrong, not another form; and a fixed word is no home for a number.
      if (shape.types !== null && !shape.types.some((t) => isType(v, t === 'integer' ? 'number' : t))) return
      if (shape.fixed !== undefined && typeof shape.fixed !== typeof v) return
      const own = isObject(v) ? shape.props.filter((p) => Object.hasOwn(v, p.key)).length : 0
      if (1 + own > score) {
        score = 1 + own
        best = i
      }
    })
    return best
  }

  /** A schema that is only a text: its choices, and whether other text may stand; null if it is anything else. */
  private text(part: Part): { options: Option[]; open: boolean } | null {
    const s = part.schema
    if (typeof s === 'boolean') return null
    if (typeof s.$ref === 'string' && Object.keys(s).every((k) => k === '$ref' || k === 'description' || k === 'title')) return this.text(this.schemas.resolve(part))
    const about = words(s.description)
    if (typeof s.const === 'string') return { options: [{ value: s.const, about }], open: false }
    if (Array.isArray(s.enum) && s.enum.every((x) => typeof x === 'string')) return { options: (s.enum as string[]).map((value) => ({ value })), open: false }
    if (Array.isArray(s.anyOf)) {
      const all = s.anyOf.map((x) => this.text({ schema: x as JsonSchema, file: part.file }))
      return all.every((x) => x !== null) ? { options: all.flatMap((x) => x.options), open: all.some((x) => x.open) } : null
    }
    // A pattern beside a list of choices lets other text stand (the same names with a namespace, say).
    if (typeof s.pattern === 'string' && (s.type === undefined || s.type === 'string')) return { options: [], open: true }
    return null
  }
}

function meet(a: JsonType[], b: JsonType[]): JsonType[] {
  const both = a.filter((t) => b.includes(t))
  if (a.includes('number') && b.includes('integer') || b.includes('number') && a.includes('integer')) both.push('integer')
  return [...new Set(both)]
}

export function isType(v: Json | undefined, t: JsonType): boolean {
  if (t === 'null') return v === null
  if (t === 'array') return Array.isArray(v)
  if (t === 'object') return isObject(v)
  if (t === 'integer') return Number.isInteger(v)
  return typeof v === t
}

const TYPE_WORDS: Record<JsonType, string> = {
  null: 'nothing', boolean: 'yes or no', object: 'settings', array: 'a list', number: 'a number', integer: 'a whole number', string: 'text',
}

const PLAIN = new Set([TYPE_WORDS.number, TYPE_WORDS.integer, TYPE_WORDS.boolean, TYPE_WORDS.string])

function labelOf(s: Shape): string {
  if (s.title) return s.title
  if (s.fixed !== undefined) return String(s.fixed)
  if (s.options.length > 0 && !s.open && s.options.length <= 6) return s.options.map((o) => String(o.value)).join(' or ')
  if (s.refs.length > 0 && s.types === null) return `a ${humanize(s.refs[0]).toLowerCase()}`
  const need = s.props.filter((p) => p.required).map((p) => humanize(p.key).toLowerCase())
  if (need.length > 0 && need.length <= 2) return need.join(' and ')
  return (s.types ?? []).map((t) => TYPE_WORDS[t]).join(' or ') || 'anything'
}

/** A key as a person reads it: "num_projectiles" is "Num projectiles". */
export function humanize(key: string): string {
  const s = key.replace(/([a-z])([A-Z])/g, '$1 $2').replace(/[_/]+/g, ' ').trim()
  return s === '' ? key : s[0].toUpperCase() + s.slice(1)
}

/** What an ID at this place points at ("spell", "item"), from the definition it came through, or nothing. */
export function pointsAt(shape: Shape): string | undefined {
  const name = shape.refs.find((r) => r.length > 2 && r.endsWith('Id'))
  return name?.slice(0, -2)
}

/** What to begin with: every needed key, and nothing guessed: what only the author can say is empty ("Fill this in."). */
export function starter(schemas: Schemas, where: Where, given: Json | undefined = undefined): Json {
  const s = schemas.shape(where, given)
  if (s.fixed !== undefined) return s.fixed
  if (given === undefined && s.start !== undefined) return s.start
  if (s.forms.length > 0 && s.form < 0) return starter(schemas, s.forms[0].begin, given)
  const types = s.types ?? (s.props.length > 0 ? ['object'] : s.items ? ['array'] : ['string'])
  if (types.includes('object') && (given === undefined || isObject(given))) {
    let value: JsonObject = isObject(given) ? { ...given } : {}
    // What is needed can depend on what has just been filled in.
    for (let round = 0; round < 40; round++) {
      const now = schemas.shape(where, value)
      const missing = now.props.find((p) => p.required && !Object.hasOwn(value, p.key) && !now.shut.includes(p.key))
        ?? now.oneOf.filter((g) => !g.keys.some((k) => Object.hasOwn(value, k))).map((g) => now.props.find((p) => p.key === g.keys[0]))[0]
      if (!missing) break
      value = { ...value, [missing.key]: starter(schemas, missing.where) }
    }
    return value
  }
  if (types.includes('array')) return s.items && s.minItems > 0 ? Array.from({ length: s.minItems }, () => starter(schemas, s.items as Where)) : []
  // A text, a number, a choice: only the author can say. An empty text is what an empty box holds, a number's too.
  if (types.length === 1 && types[0] === 'boolean') return false
  return types.length === 1 && types[0] === 'null' ? null : ''
}

/** The key's value set in an object, and every key that no longer belongs taken out (a bolt's "spread" when it becomes a line). */
export function setSwitch(schemas: Schemas, where: Where, value: JsonObject, key: string, next: Json): { value: JsonObject; dropped: string[] } {
  const bare = { ...value, [key]: next }
  const now = schemas.shape(where, bare)
  const known = new Set(now.props.map((p) => p.key))
  const dropped = Object.keys(bare).filter((k) => k !== key && now.rest === false && (!known.has(k) || now.shut.includes(k)))
  const kept = Object.fromEntries(Object.entries(bare).filter(([k]) => !dropped.includes(k)))
  return { value: starter(schemas, where, kept) as JsonObject, dropped }
}
