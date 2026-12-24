// A form drawn from the suite's schemas: every field the schema names, with the
// schema's own words as its help, and errors at the field. An editor passes the
// schema files, says what an ID may be (`suggest`) and draws the places that
// deserve better than a plain field itself (`draw`).
import { createContext, useContext, useState, type ReactNode } from 'react'
import { ArrowDown, ArrowUp, Plus, Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'
import { ChoiceInput, ClearButton, Errors, Field, IconButton, JsonInput, Notes, NumberInput, placeId, SuggestInput, TextInput, YesNoInput, type Suggestion } from './controls'
import type { BrokenText } from './json-text'
import { insertKey, isObject, isUnder, moveItem, renameKey, samePath, type Json, type JsonObject, type Path } from './pointer'
import { formOf, inWords, shapeAt, startForm, startValue, type Located, type Problem, type SchemaFiles, type Shape, type Words } from './schema'

/** What a form knows and does; the same for every place in it. */
export interface FormSetup {
  files: SchemaFiles
  words?: Words
  /** Every problem of the whole value; each field shows its own. */
  problems: readonly Problem[]
  /** What is allowed and still worth knowing; each field shows its own, under what is wrong with it. */
  notes?: readonly Problem[]
  /** Puts `next` at a place (`undefined`: takes it out). `what` names the change for undo. */
  onChange(path: Path, next: Json | undefined, what: string): void
  /**
   * Text in a JSON box that does not parse: it can't be in the value, so the editor is told, and gives it back with
   * `broken` when the box is drawn again. `stillBroken` in json-text.ts says which texts still count.
   */
  onBroken?(path: Path, broken: BrokenText | null): void
  broken?(path: Path): BrokenText | undefined
  /** Known values for a text field, or the names a map's keys may have (`isKey`). */
  suggest?(path: Path, shape: Shape, isKey?: boolean): readonly Suggestion[] | undefined
  label?(path: Path, key: string): string | undefined
  help?(path: Path, shape: Shape): ReactNode
  /** Draws a place itself; `undefined` leaves it to the form. */
  draw?(place: PlaceProps, shape: Shape): ReactNode | undefined
  /** What a new entry of a list holds at first; `undefined` leaves it to the schema's own start. */
  start?(path: Path, shape: Shape): Json | undefined
  disabled?: boolean
}

export interface PlaceProps {
  path: Path
  /** Every schema that speaks of this place. */
  from: readonly Located[]
  value: Json | undefined
  label: ReactNode
  /** The label as plain text, for buttons. */
  name: string
  required?: boolean
  /** In a list: no label of its own, no clear button. */
  bare?: boolean
}

const Setup = createContext<FormSetup | null>(null)

export function useForm(): FormSetup {
  const setup = useContext(Setup)
  if (!setup) throw new Error('A form field outside a SchemaForm')
  return setup
}

/** `damage_types` as a label: "Damage types". */
export const keyWords = (key: string): string => {
  const bare = key.includes(':') ? key : key.replaceAll('_', ' ')
  return bare.charAt(0).toUpperCase() + bare.slice(1)
}

export function SchemaForm({ at, value, children, ...setup }: FormSetup & { at: Located; value: Json; children?: ReactNode }) {
  return <Setup value={setup}>{children ?? <Fields path={[]} from={[at]} value={value} />}</Setup>
}

/** For an editor that lays out its own fields: the setup without the form. */
export const FormProvider = ({ children, ...setup }: FormSetup & { children: ReactNode }) => <Setup value={setup}>{children}</Setup>

const own = (problems: readonly Problem[], path: Path) => problems.filter((p) => samePath(p.path, path))

/** What a JSON box needs to tell the editor of text that does not parse, and to get it back. */
export const brokenAt = (setup: FormSetup, path: Path) => ({ onBroken: (b: BrokenText | null) => setup.onBroken?.(path, b), broken: setup.broken && (setup.broken(path) ?? null) })

/** Beyond this many fields, the unused ones wait behind "Add a field". */
const SHOWN_AT_ONCE = 9

/** An object's fields, in the schema's order; keys the schema doesn't know stay visible, as JSON. */
export function Fields({ path, from, value, only, except }: { path: Path; from: readonly Located[]; value: Json | undefined; only?: readonly string[]; except?: readonly string[] }) {
  const setup = useForm()
  const shape = shapeAt(setup.files, from, value)
  const object: JsonObject = isObject(value) ? value : {}
  const listed = [...shape.fields].filter(([key]) => (!only || only.includes(key)) && !except?.includes(key))
  // The American spelling of a field stands in the schemas beside the other: it is drawn only where it is used.
  const twin = (key: string) => key === 'color' && shape.fields.has('colour') && object.color === undefined
  const barred = (key: string) => shape.banned.has(key) && object[key] === undefined
  const unused = listed.filter(([key]) => object[key] === undefined && !shape.required.has(key) && !twin(key) && !barred(key))
  // A field that has held something stays while the form is open: emptied, it would else go from under the cursor.
  const [met, setMet] = useState<ReadonlySet<string>>(new Set())
  if (Object.keys(object).some((key) => !met.has(key))) setMet(new Set([...met, ...Object.keys(object)]))
  const waiting = listed.length <= SHOWN_AT_ONCE ? [] : unused.filter(([key]) => !met.has(key) && ![...setup.problems, ...(setup.notes ?? [])].some((p) => isUnder(p.path, [...path, key])))
  const shown = listed.filter(([key]) => !twin(key) && !barred(key) && !waiting.some(([k]) => k === key) && !(key === 'colour' && object.color !== undefined))
  const strangers = only ? [] : Object.keys(object).filter((key) => !shape.fields.has(key) && !except?.includes(key))
  return (
    <div className="space-y-4">
      {shown.map(([key, at]) => (
        <Place key={key} path={[...path, key]} from={at} value={object[key]} label={setup.label?.([...path, key], key) ?? keyWords(key)} name={setup.label?.([...path, key], key) ?? keyWords(key)} required={shape.required.has(key)} />
      ))}
      {waiting.length > 0 && !setup.disabled && (
        <ChoiceInput
          aria-label="Add a field"
          className="h-7 w-auto text-xs"
          value={undefined}
          placeholder="Add a field…"
          choices={waiting.map(([key]) => ({ value: key, label: setup.label?.([...path, key], key) ?? keyWords(key) }))}
          onChange={(key) => {
            if (typeof key !== 'string') return
            const start = startValue(setup.files, shape.fields.get(key)!)
            setup.onChange(path, insertKey(object, key, start, [...shape.fields.keys()]), `Add ${keyWords(key).toLowerCase()}`)
          }}
        />
      )}
      {!shape.others && strangers.map((key) => <Stranger key={key} path={[...path, key]} name={key} value={object[key]!} />)}
    </div>
  )
}

/** A key the schema doesn't know: shown as it is, with the reason and a way out. */
function Stranger({ path, name, value }: { path: Path; name: string; value: Json }) {
  const setup = useForm()
  const { problems, onChange, disabled } = setup
  return (
    <Field path={path} label={<code className="font-mono text-xs">{name}</code>} problems={own(problems, path)} aside={!disabled && <ClearButton label={name} onClear={() => onChange(path, undefined, `Take out ${name}`)} />}>
      {(tied) => <JsonInput {...tied} {...brokenAt(setup, path)} needed value={value} disabled={disabled} onChange={(v) => onChange(path, v, name)} />}
    </Field>
  )
}

/** One place of the value, drawn as what its schemas say it holds. */
export function Place(props: PlaceProps) {
  const setup = useForm()
  const { path, from, value, label, name, required, bare } = props
  const shape = shapeAt(setup.files, from, value)
  const drawn = setup.draw?.(props, shape)
  if (drawn !== undefined) return drawn
  if (shape.constant !== undefined && value !== undefined && own(setup.problems, path).length === 0) return null

  const problems = own(setup.problems, path)
  const notes = own(setup.notes ?? [], path)
  const help = bare ? undefined : (setup.help?.(path, shape) ?? shape.description)
  // An entry, a row or a form's own box keeps its place when it is emptied: the next letter belongs there too.
  const set = (next: Json | undefined) => setup.onChange(path, next === undefined && bare ? '' : next, name)
  const clear = !bare && !required && value !== undefined && !setup.disabled && <ClearButton label={name} onClear={() => setup.onChange(path, undefined, name)} />
  const kind = kindOf(shape, value)

  if (kind === 'object' || kind === 'list' || kind === 'map') {
    const Inside = kind === 'object' ? Fields : kind === 'list' ? List : MapRows
    const empty = value === undefined
    return (
      <section id={placeId(path)} className={cn('relative min-w-0 scroll-mt-20', !bare && 'rounded-lg border p-3')}>
        {!bare && (
          <div className="flex min-h-5 items-center gap-2">
            <h3 className="text-sm font-medium">{label}</h3>
            {required && empty && <span className="text-xs text-muted-foreground">needed</span>}
            <span className="ml-auto flex items-center gap-1">
              {empty && !setup.disabled && (
                <Button type="button" size="xs" variant="outline" onClick={() => setup.onChange(path, startOf(setup.files, from, kind), `Add ${name.toLowerCase()}`)}>
                  <Plus />
                  Add
                </Button>
              )}
              {clear}
            </span>
          </div>
        )}
        {help && <p className="mt-0.5 text-xs text-muted-foreground">{help}</p>}
        <Errors problems={problems} />
        <Notes notes={notes} />
        {!empty && (
          <div className={cn(!bare && 'mt-3')}>
            <Inside path={path} from={from} value={value} />
          </div>
        )}
      </section>
    )
  }

  if (kind === 'forms') return <Forms {...props} shape={shape} help={help} problems={problems} notes={notes} clear={clear} />

  const fallback = kind === 'yesno' ? { true: 'yes', false: 'no' }[shape.fallback ?? ''] : shape.fallback
  const placeholder = fallback === undefined ? (shape.range ? shape.range.words : undefined) : `${fallback} if left out`
  return (
    <Field path={path} label={label} help={help} problems={problems} notes={notes} required={required && value === undefined} aside={clear} className={bare ? '[&>div:first-child]:sr-only' : undefined}>
      {(tied) => {
        const input = { ...tied, value, onChange: set, disabled: setup.disabled }
        if (kind === 'choice') return <ChoiceInput {...input} clearable={!required && !bare} placeholder={placeholder ?? 'not set'} choices={shape.choices!.map((c) => ({ value: c, label: typeof c === 'string' ? c.replaceAll('_', ' ') : JSON.stringify(c) }))} />
        if (kind === 'yesno') return <YesNoInput {...input} clearable={!required && !bare} placeholder={placeholder ?? 'not set'} />
        if (kind === 'number') return <NumberInput {...input} placeholder={placeholder} />
        if (kind === 'json') return <JsonInput {...input} {...brokenAt(setup, path)} needed={bare} />
        const suggestions = setup.suggest?.(path, shape)
        if (suggestions) return <SuggestInput {...input} suggestions={suggestions} placeholder={placeholder} />
        return <TextInput {...input} placeholder={placeholder} />
      }}
    </Field>
  )
}

type Kind = 'object' | 'list' | 'map' | 'forms' | 'choice' | 'yesno' | 'number' | 'text' | 'json'

function kindOf(shape: Shape, value: Json | undefined): Kind {
  const type = shape.types[0]
  const fits = (k: Kind, right: boolean): Kind => (value === undefined || right ? k : 'json')
  if (shape.choices) return 'choice'
  if (shape.forms && shape.types.length === 0) return 'forms'
  if (type === 'object' && shape.fields.size > 0) return fits('object', isObject(value))
  if (type === 'object' && shape.others) return fits('map', isObject(value))
  if (type === 'array' && shape.items) return fits('list', Array.isArray(value))
  if (type === 'boolean') return fits('yesno', typeof value === 'boolean')
  if (type === 'number' || type === 'integer') return typeof value === 'object' ? 'json' : 'number'
  if (type === 'string') return typeof value === 'object' ? 'json' : 'text'
  return 'json'
}

const startOf = (files: SchemaFiles, from: readonly Located[], kind: Kind): Json => {
  const start = startValue(files, from)
  return kind === 'list' ? (Array.isArray(start) ? start : []) : isObject(start) ? start : {}
}

/** Several forms ("a number, or a rule"): which one, and then that form's own field. */
function Forms({ shape, help, problems, notes, clear, ...place }: PlaceProps & { shape: Shape; help: ReactNode; problems: readonly Problem[]; notes: readonly Problem[]; clear: ReactNode }) {
  const setup = useForm()
  const forms = shape.forms!
  const [before, setBefore] = useState(-1)
  const at = place.value === undefined ? -1 : formOf(setup.files, forms, place.value, before)
  if (at !== before) setBefore(at)
  const constant = at >= 0 && 'const' in Object(forms[at]!.schema)
  return (
    <section id={placeId(place.path)} className="relative min-w-0 scroll-mt-20">
      <div className="mb-1 flex min-h-5 items-center gap-2">
        <span className={cn('text-sm font-medium', place.bare && 'sr-only')}>{place.label}</span>
        {place.required && place.value === undefined && <span className="text-xs text-muted-foreground">needed</span>}
        <span className="ml-auto flex items-center gap-1">{clear}</span>
      </div>
      <div className="flex items-start gap-2">
        <ChoiceInput
          aria-label={`What ${place.name.toLowerCase()} is`}
          className="w-auto max-w-56 shrink-0"
          disabled={setup.disabled}
          clearable={!place.required && !place.bare}
          placeholder={shape.fallback === undefined ? 'not set' : `${shape.fallback} if left out`}
          value={at < 0 ? undefined : at}
          choices={forms.map((f, i) => ({ value: i, label: inWords(setup.files, f, setup.words) }))}
          onChange={(i) => setup.onChange(place.path, i === undefined ? undefined : startForm(setup.files, forms, i as number), place.name)}
        />
        {at >= 0 && !constant && (
          <div className="min-w-0 flex-1">
            <Place {...place} from={[forms[at]!]} bare />
          </div>
        )}
      </div>
      {at < 0 && <Errors problems={problems} />}
      {(at < 0 || constant) && <Notes notes={notes} />}
      {help && <p className="mt-1 text-xs text-muted-foreground">{help}</p>}
    </section>
  )
}

function List({ path, from, value }: { path: Path; from: readonly Located[]; value: Json | undefined }) {
  const setup = useForm()
  const list = Array.isArray(value) ? value : []
  const items = shapeAt(setup.files, from, value).items!
  const name = keyWords(String(path.at(-1) ?? 'entry'))
  const plain = !list.some((v) => typeof v === 'object')
  return (
    <div className="space-y-2">
      {list.map((v, i) => (
        <div key={i} className={cn('flex items-start gap-1', !plain && 'rounded-lg border bg-background/50 p-3')}>
          <div className="min-w-0 flex-1">
            <Place path={[...path, i]} from={items} value={v} label={`${name}, entry ${i + 1}`} name={`${name}, entry ${i + 1}`} required bare />
          </div>
          {!setup.disabled && (
            <span className="flex h-8 items-center">
              <IconButton label={`Move entry ${i + 1} up`} disabled={i === 0} onClick={() => setup.onChange(path, moveItem(list, i, -1), `Move in ${name.toLowerCase()}`)}>
                <ArrowUp />
              </IconButton>
              <IconButton label={`Move entry ${i + 1} down`} disabled={i === list.length - 1} onClick={() => setup.onChange(path, moveItem(list, i, 1), `Move in ${name.toLowerCase()}`)}>
                <ArrowDown />
              </IconButton>
              <IconButton label={`Take out entry ${i + 1}`} onClick={() => setup.onChange(path, list.toSpliced(i, 1), `Take one out of ${name.toLowerCase()}`)}>
                <Trash2 />
              </IconButton>
            </span>
          )}
        </div>
      ))}
      {!setup.disabled && (
        <Button type="button" size="xs" variant="outline" onClick={() => setup.onChange(path, [...list, setup.start?.([...path, list.length], shapeAt(setup.files, items, undefined)) ?? startValue(setup.files, items)], `Add to ${name.toLowerCase()}`)}>
          <Plus />
          Add {list.length === 0 ? 'one' : 'another'}
        </Button>
      )}
    </div>
  )
}

/** An object whose keys are the author's: a stat's name and its number, a tag and its bonus. */
function MapRows({ path, from, value }: { path: Path; from: readonly Located[]; value: Json | undefined }) {
  const setup = useForm()
  const [adding, setAdding] = useState('')
  const object: JsonObject = isObject(value) ? value : {}
  const shape = shapeAt(setup.files, from, value)
  const keys = shapeAt(setup.files, shape.keys ?? [], undefined)
  const known = setup.suggest?.(path, keys, true)
  const add = (key: string) => {
    const name = key.trim()
    if (name === '' || Object.hasOwn(object, name)) return
    setup.onChange(path, { ...object, [name]: startValue(setup.files, shape.others!) }, `Add ${name}`)
    setAdding('')
  }
  return (
    <div className="space-y-2">
      {Object.entries(object).map(([key, v], i) => {
        const nested = typeof v === 'object'
        return (
          <div key={i} className={cn('min-w-0', nested && 'rounded-lg border bg-background/50 p-3')}>
            <div className={cn('flex items-start gap-2', nested && 'flex-wrap')}>
              <KeyInput name={key} known={known} disabled={setup.disabled} taken={(to) => to !== key && Object.hasOwn(object, to)} onRename={(to) => setup.onChange(path, renameKey(object, key, to), `Rename ${key}`)} />
              <div className={cn('min-w-0 flex-1', nested && 'order-last basis-full')}>
                <Place path={[...path, key]} from={shape.others!} value={v} label={setup.label?.([...path, key], key) ?? key} name={setup.label?.([...path, key], key) ?? key} required bare />
              </div>
              {!setup.disabled && (
                <span className={cn('flex h-8 items-center', nested && 'ml-auto')}>
                  <IconButton label={`Take out ${key}`} onClick={() => setup.onChange([...path, key], undefined, `Take out ${key}`)}>
                    <Trash2 />
                  </IconButton>
                </span>
              )}
            </div>
          </div>
        )
      })}
      {!setup.disabled && (
        <div className="flex max-w-sm items-center gap-2">
          <SuggestInput data-own-undo aria-label="A name to add" value={adding || undefined} placeholder="A name to add" suggestions={(known ?? []).filter((s) => !Object.hasOwn(object, s.value))} onChange={(v) => setAdding(typeof v === 'string' ? v : '')} onEnter={add} />
          <Button type="button" size="xs" variant="outline" disabled={adding.trim() === '' || Object.hasOwn(object, adding.trim())} onClick={() => add(adding)}>
            <Plus />
            Add
          </Button>
        </div>
      )}
    </div>
  )
}

/** A map's key, renamed when the cursor leaves it (renaming at each letter would make a key of every half-typed word). */
function KeyInput({ name, known, disabled, taken, onRename }: { name: string; known?: readonly Suggestion[]; disabled?: boolean; taken(to: string): boolean; onRename(to: string): void }) {
  const [text, setText] = useState<string | null>(null)
  const shown = text ?? name
  const clash = text !== null && taken(text.trim())
  const done = () => {
    const to = text?.trim()
    if (to && to !== name && !clash) onRename(to)
    setText(null)
  }
  return (
    <span className="w-44 shrink-0" onBlur={done} data-own-undo={text !== null || undefined}>
      <SuggestInput aria-label={`Name of ${name}`} aria-invalid={clash || undefined} value={shown} disabled={disabled} suggestions={known ?? []} onChange={(v) => setText(typeof v === 'string' ? v : '')} onEnter={done} />
    </span>
  )
}
