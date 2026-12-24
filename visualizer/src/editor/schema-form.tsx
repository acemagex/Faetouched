// A form drawn from a mod's own JSON schema (schema.ts): one row for each setting, with the control its type asks
// for, its help text and what is wrong with it beneath it. It knows no mod: what a page adds is what the lists hold
// (`choices`), and, if it likes, its own row for one kind of place (`row`).
import { createContext, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { ArrowDown, ArrowUp, Braces, ChevronRight, Plus, X } from 'lucide-react'
import { cn } from '@/lib/utils'
import { Button } from '@/components/ui/button'
import { Switch } from '@/components/ui/switch'
import { atKey, getAt, insertItem, isObject, moveItem, removeAt, renameKey, sameJson, setAt, startsWith, type At, type Json, type JsonObject } from './json.ts'
import type { Choice } from './ids.ts'
import { BOX, Pick } from './pick.tsx'
import type { Problem } from './plain.ts'
import { humanize, pointsAt, setSwitch, starter, type Schemas, type Shape, type Where } from './schema.ts'
import { readNumber } from './typed.ts'

export interface RowProps {
  at: At
  value: Json | undefined
  shape: Shape
  label: string
  /** The form's own control for it, for a page that only adds to it. */
  control: ReactNode
}

export interface FormProps {
  schemas: Schemas
  where: Where
  value: Json
  problems: readonly Problem[]
  /** `fold`: the box being typed in; typing on there is one step to undo. */
  onEdit(label: string, change: (value: Json) => Json, fold?: string): void
  /** What an ID that points at a kind ("spell", "item") can be. */
  choices?(kind: string): readonly Choice[]
  /** A page's own control at a place, or null for the form's. */
  row?(props: RowProps): ReactNode | null
  /** A place the page shows in its own way, elsewhere: the form leaves it out. */
  skip?(at: At): boolean
  readOnly?: boolean
}

type Ctx = Omit<FormProps, 'where'> & { byAt: ReadonlyMap<string, readonly Problem[]> }
const FormContext = createContext<Ctx | null>(null)
const useForm = () => useContext(FormContext) as Ctx

const NONE: readonly Problem[] = []

export function SchemaForm({ where, ...props }: FormProps) {
  const byAt = useMemo(() => {
    const m = new Map<string, Problem[]>()
    for (const p of props.problems) m.set(atKey(p.at), [...(m.get(atKey(p.at)) ?? []), p])
    return m
  }, [props.problems])
  return (
    <FormContext.Provider value={{ ...props, byAt }}>
      <Notes at={[]} />
      <Group where={where} at={[]} value={props.value} flat />
    </FormContext.Provider>
  )
}

/** What is wrong at exactly this place. */
function Notes({ at, className }: { at: At; className?: string }) {
  const { byAt } = useForm()
  const list = byAt.get(atKey(at)) ?? NONE
  if (list.length === 0) return null
  return (
    <ul className={cn('space-y-0.5', className)} role="alert">
      {list.map((p) => (
        <li key={p.text} className="text-xs font-medium text-destructive">
          {p.text}
        </li>
      ))}
    </ul>
  )
}

/** How many faults a folded part hides. */
function Hidden({ at }: { at: At }) {
  const { problems } = useForm()
  const n = problems.filter((p) => p.at.length > at.length && startsWith(p.at, at)).length
  return n === 0 ? null : <span className="rounded-full bg-destructive/15 px-1.5 text-xs font-medium text-destructive">{n} to fix</span>
}

function Small({ label, onClick, disabled, children }: { label: string; onClick(): void; disabled?: boolean; children: ReactNode }) {
  return (
    <Button type="button" variant="ghost" size="icon-xs" title={label} aria-label={label} onClick={onClick} disabled={disabled} className="text-muted-foreground">
      {children}
    </Button>
  )
}

/** Whether a value is small enough to stand on its label's line. */
function isInline(shape: Shape, value: Json | undefined): boolean {
  if (isObject(value) || Array.isArray(value)) return false
  return shape.forms.length > 1 || !(shape.types?.length === 1 && (shape.types[0] === 'object' || shape.types[0] === 'array'))
}

/** A setting's name. A title that came with a choice inside it ("Bolt") goes behind the setting's own: "Cast: Bolt". */
const plainName = (shape: Shape, key: string) => (shape.title && shape.switches.size > 0 ? `${humanize(key)}: ${shape.title}` : (shape.title ?? humanize(key)))

/** An object's settings: one row each, chips for what may be added, and rows with a name of their own where any key goes. */
function Group({ where, at, value, flat }: { where: Where; at: At; value: Json; /** Without the line at its side: the whole file, or a box of its own. */ flat?: boolean }) {
  const { schemas, onEdit, readOnly, byAt, skip } = useForm()
  const shape = useMemo(() => schemas.shape(where, value), [schemas, where, value])
  // Where the schema says nothing of other keys, any may stand: the mod may know more than its schema says.
  const undecided = isObject(value) && [...shape.switches.keys()].some((k) => value[k] === undefined || value[k] === '')
  const other: Where | null = shape.rest === false || undecided ? null : (shape.rest ?? [])
  if (!isObject(value) || (shape.props.length === 0 && shape.rest === false)) return <Field where={where} at={at} value={value} label="Value" bare />
  const listed = new Set(shape.props.map((p) => p.key))
  const props = shape.props.filter((p) => !skip?.([...at, p.key]))
  const open = props.filter((p) => !shape.shut.includes(p.key))
  const here = props.filter((p) => Object.hasOwn(value, p.key) || (p.required && !shape.shut.includes(p.key)) || byAt.has(atKey([...at, p.key])))
  const absent = open.filter((p) => !here.includes(p))
  const own = Object.keys(value).filter((k) => !listed.has(k) && !skip?.([...at, k]))
  const add = (key: string, w: Where) => onEdit(`Add ${humanize(key)}`, (v) => setAt(v, [...at, key], starter(schemas, w)))
  /** Another choice: its settings come, and those that belong only to the old one go. Gives the names of the ones that went. */
  const choose = (key: string, s: Shape, next: string): readonly string[] => {
    // A slip of the hand is no choice: it is said to be wrong, and takes nothing with it.
    const known = narrowed(s, shape.switches.get(key) ?? []).some((o) => o.value === next)
    const dropped = known ? setSwitch(schemas, where, value, key, next).dropped : []
    onEdit(`${humanize(key)}: ${next}${dropped.length > 0 ? `, without ${dropped.map(humanize).join(', ').toLowerCase()}` : ''}`, (v) => {
      const now = getAt(v, at) as JsonObject
      return setAt(v, at, known ? setSwitch(schemas, where, now, key, next).value : { ...now, [key]: next })
    })
    return dropped
  }
  return (
    <div className={cn('space-y-2.5', !flat && 'border-l-2 border-border/70 pl-3')}>
      {here.map((p) => {
        const s = schemas.shape(p.where, value[p.key])
        // A needed key that can only be one thing ("format": 1) is no question to ask, as long as it is that.
        if (p.required && s.fixed !== undefined && sameJson(value[p.key], s.fixed) && !shape.switches.has(p.key)) return null
        return (
          <Row
            key={p.key}
            where={p.where}
            at={[...at, p.key]}
            value={value[p.key]}
            label={plainName(s, p.key)}
            missing={!Object.hasOwn(value, p.key)}
            options={shape.switches.get(p.key)}
            onAdd={() => add(p.key, p.where)}
            onRemove={p.required && !shape.shut.includes(p.key) ? undefined : () => onEdit(`Take out ${humanize(p.key)}`, (v) => removeAt(v, [...at, p.key]))}
            onSwitch={shape.switches.has(p.key) ? (next) => choose(p.key, s, next) : undefined}
          />
        )
      })}
      {own.map((key, i) =>
        other ? (
          <Row
            // The row stays while its name is typed: its place among the others is what it is known by.
            key={`own-${i}`}
            where={other}
            at={[...at, key]}
            value={value[key]}
            label={humanize(key)}
            name={<KeyBox at={at} name={key} keys={shape.keys} />}
            onRemove={() => onEdit(`Take out ${key}`, (v) => removeAt(v, [...at, key]))}
          />
        ) : (
          <Row key={key} where={[]} at={[...at, key]} value={value[key]} label={humanize(key)} unknown onRemove={() => onEdit(`Take out ${key}`, (v) => removeAt(v, [...at, key]))} />
        ),
      )}
      {!readOnly && (absent.length > 0 || other) && (
        <div className="flex flex-wrap items-center gap-1">
          {absent.map((p) => {
            const s = schemas.shape(p.where, undefined)
            return (
              <Button key={p.key} type="button" variant="outline" size="xs" title={s.about ?? `Add ${p.key}`} onClick={() => add(p.key, p.where)} className="border-dashed font-normal text-muted-foreground">
                <Plus /> {plainName(s, p.key)}
              </Button>
            )
          })}
          {other && (
            <Button
              type="button"
              variant="outline"
              size="xs"
              disabled={Object.hasOwn(value, '')}
              title={shape.rest ? undefined : 'The schema leaves other settings open here: for one the mod knows and the form doesn\'t.'}
              onClick={() => onEdit('Add an entry', (v) => setAt(v, [...at, ''], starter(schemas, other)))}
              className="border-dashed font-normal text-muted-foreground"
            >
              <Plus /> {shape.rest ? 'Entry' : 'Another setting'}
            </Button>
          )}
        </div>
      )}
      {absent.length === 0 && here.length === 0 && own.length === 0 && !shape.rest && <p className="text-xs text-muted-foreground">Nothing to set here.</p>}
    </div>
  )
}

/** The name of an entry in a group where any name goes: a list of what it can be, where the schema says. */
function KeyBox({ at, name, keys }: { at: At; name: string; keys: Where | null }) {
  const { schemas, onEdit, readOnly, byAt, value, choices } = useForm()
  const [refused, setRefused] = useState<string>()
  useEffect(() => setRefused(undefined), [name])
  const shape = useMemo(() => (keys ? schemas.shape(keys, name) : null), [schemas, keys, name])
  const siblings = getAt(value, at)
  const list = useMemo(() => {
    const all = shape ? listOf(shape, choices) : []
    return isObject(siblings) ? all.filter((c) => c.value === name || !Object.hasOwn(siblings, c.value)) : all
  }, [shape, choices, siblings, name])
  const about = list.find((c) => c.value === name)?.about
  const change = (next: string) => {
    if (next === name || !isObject(siblings)) return
    if (Object.hasOwn(siblings, next)) return setRefused(next)
    onEdit(`Name ${next}`, (v) => renameKey(v, at, name, next))
    // JSON objects put whole numbers first: the rows change places, so nothing typed next may land in another one.
    if (/^\d+$/.test(next)) setTimeout(() => (document.activeElement as HTMLElement | null)?.blur())
  }
  return (
    <div className="min-w-0 space-y-1">
      <Pick value={name} choices={list} onChange={change} whole label="Name" placeholder="Name" mono disabled={readOnly} invalid={refused !== undefined || byAt.has(atKey([...at, name]))} />
      {refused !== undefined && <p className="text-xs font-medium text-destructive">There is a {refused} already, so this one keeps its name.</p>}
      {about && <p className="text-xs text-pretty text-muted-foreground">{about}</p>}
    </div>
  )
}

function Row({
  where,
  at,
  value,
  label,
  name,
  missing,
  unknown,
  options,
  onAdd,
  onRemove,
  onSwitch,
}: {
  where: Where
  at: At
  value: Json | undefined
  label: string
  name?: ReactNode
  missing?: boolean
  /** A key the schema doesn't know. */
  unknown?: boolean
  options?: Shape['options']
  onAdd?(): void
  onRemove?(): void
  onSwitch?(next: string): readonly string[]
}) {
  const { schemas, readOnly } = useForm()
  const shape = useMemo(() => schemas.shape(where, value), [schemas, where, value])
  const [folded, setFolded] = useState(at.length > 4)
  const inline = missing || unknown || isInline(shape, value)
  const chosen = options?.find((o) => o.value === value)
  const about = shape.about
  const body = missing ? (
    <Button type="button" variant="outline" size="sm" onClick={onAdd} disabled={readOnly}>
      <Plus /> Add it
    </Button>
  ) : unknown ? (
    <code className="block truncate py-1.5 font-mono text-xs text-muted-foreground">{JSON.stringify(value)}</code>
  ) : (
    <Field where={where} at={at} value={value as Json} label={label} options={options} onSwitch={onSwitch} />
  )
  const remove = onRemove && !readOnly && (
    <Small label={`Take out ${label}`} onClick={onRemove}>
      <X />
    </Small>
  )
  if (inline) {
    return (
      <div className="grid grid-cols-1 items-start gap-x-3 gap-y-1 sm:grid-cols-[minmax(7rem,11rem)_minmax(0,1fr)]" data-at={atKey(at)}>
        <div className={cn('min-w-0', !name && 'sm:pt-1.5')}>{name ?? <Label at={at} label={label} />}</div>
        <div className="min-w-0 space-y-1">
          <div className="flex items-start gap-1">
            <div className="min-w-0 flex-1">{body}</div>
            {remove}
          </div>
          <Notes at={at} />
          {(chosen?.about ?? about) && <p className="text-xs leading-snug text-muted-foreground">{chosen?.about ?? about}</p>}
        </div>
      </div>
    )
  }
  return (
    <div className="space-y-1.5" data-at={atKey(at)}>
      <div className="flex items-center gap-1.5">
        <button type="button" onClick={() => setFolded(!folded)} aria-expanded={!folded} aria-label={`${folded ? 'Show' : 'Hide'} ${label}`} className="flex min-w-0 items-center gap-1 rounded-md text-left outline-none focus-visible:ring-2 focus-visible:ring-ring/50">
          <ChevronRight className={cn('size-3.5 shrink-0 text-muted-foreground transition-transform', !folded && 'rotate-90')} />
          {!name && <Label at={at} label={label} />}
        </button>
        {name && <div className="w-64 min-w-0">{name}</div>}
        {folded && <span className="min-w-0 truncate text-xs text-muted-foreground">{summary(value)}</span>}
        {folded && <Hidden at={at} />}
        <span className="ml-auto">{remove}</span>
      </div>
      <Notes at={at} />
      {about && !folded && <p className="text-xs leading-snug text-muted-foreground">{about}</p>}
      {!folded && body}
    </div>
  )
}

function Label({ at, label }: { at: At; label: string }) {
  return (
    <span className="text-sm font-medium break-words" title={String(at[at.length - 1] ?? '')}>
      {label}
    </span>
  )
}

/** A folded part in a few words: what its first settings say. */
function summary(v: Json | undefined): string {
  if (Array.isArray(v)) return v.length === 0 ? 'none' : `${v.length}: ${v.map(summary).join(', ')}`
  if (isObject(v)) return Object.entries(v).slice(0, 4).map(([k, x]) => (typeof x === 'object' ? humanize(k) : `${humanize(k)} ${String(x)}`)).join(', ')
  return v === undefined ? '' : String(v)
}

function listOf(shape: Shape, choices?: (kind: string) => readonly Choice[]): Choice[] {
  const own = shape.options.filter((o) => typeof o.value === 'string').map((o) => ({ value: o.value as string, about: o.about }))
  const kind = pointsAt(shape)
  return kind && choices ? [...own, ...choices(kind)] : own
}

/** One value: the control its type asks for. */
function Field({ where, at, value, label, options, onSwitch, bare, flat }: { where: Where; at: At; value: Json; label: string; options?: Shape['options']; onSwitch?(next: string): readonly string[]; bare?: boolean; flat?: boolean }) {
  const { schemas, row } = useForm()
  // Which form was picked, for as long as the value itself does not tell.
  const [picked, setPicked] = useState<number>()
  const shape = useMemo(() => schemas.shape(where, value, picked), [schemas, where, value, picked])
  const control = (
    <>
      {shape.forms.length > 1 && <FormChooser shape={shape} at={at} label={label} onPick={setPicked} />}
      {options && onSwitch ? <SwitchBox at={at} value={value} shape={{ ...shape, options: narrowed(shape, options) }} label={label} onSwitch={onSwitch} /> : <Control where={where} at={at} value={value} shape={shape} label={label} bare={bare} flat={flat} />}
    </>
  )
  const own = row?.({ at, value, shape, label, control })
  if (own) return own
  if (shape.forms.length < 2) return <>{control}</>
  const block = isObject(value) || Array.isArray(value)
  return <div className={block ? 'space-y-1.5' : 'flex flex-wrap items-center gap-2 [&>*:nth-child(2)]:min-w-40 [&>*:nth-child(2)]:flex-1'}>{control}</div>
}

/** The choices that lead somewhere, and any the field's own list adds. */
function narrowed(shape: Shape, switches: Shape['options']): Shape['options'] {
  // The field's own list says what may stand here; what each choice leads to only adds a line on it.
  if (shape.options.length === 0) return switches
  return shape.options.map((o) => ({ value: o.value, about: o.about ?? switches.find((x) => x.value === o.value)?.about }))
}

/** Which of several forms a value takes: "a number" or "a rule". */
function FormChooser({ shape, at, label, onPick }: { shape: Shape; at: At; label: string; onPick(form: number): void }) {
  const { schemas, onEdit, readOnly } = useForm()
  return (
    <div className="inline-flex max-w-full flex-wrap gap-0.5 rounded-lg border bg-muted/40 p-0.5" role="group" aria-label={`What ${label} is`}>
      {shape.forms.map((f, i) => (
        <button
          key={`${i}-${f.label}`}
          type="button"
          title={f.about}
          disabled={readOnly}
          aria-pressed={i === shape.form}
          onClick={() => {
            if (i === shape.form) return
            onPick(i)
            onEdit(`${label}: ${f.label}`, (v) => setAt(v, at, starter(schemas, f.begin)))
          }}
          className={cn('rounded-md px-2 py-0.5 text-xs text-muted-foreground outline-none hover:text-foreground focus-visible:ring-2 focus-visible:ring-ring/50', i === shape.form && 'bg-background font-medium text-foreground shadow-sm')}
        >
          {f.label}
        </button>
      ))}
    </div>
  )
}

function Control({ where, at, value, shape, label, bare, flat }: { where: Where; at: At; value: Json; shape: Shape; label: string; bare?: boolean; flat?: boolean }) {
  const { onEdit, readOnly, byAt } = useForm()
  const types = shape.types ?? []
  const has = (t: string) => (types as string[]).includes(t)
  // A number's box stays one while it is typed in, whatever stands in it for a moment.
  const wasNumber = useRef(false)
  const typing = wasNumber.current
  wasNumber.current = false
  if (isObject(value) && (shape.props.length > 0 || shape.rest !== false)) return <Group where={where} at={at} value={value} flat={flat} />
  if (Array.isArray(value) && (shape.items || shape.types === null)) return <ListField at={at} value={value} shape={shape} label={label} />
  if (typeof value === 'boolean' || (types.length === 1 && has('boolean'))) {
    return (
      <div className="flex h-8 items-center gap-2 text-sm">
        <Switch checked={value === true} aria-label={label} disabled={readOnly} onCheckedChange={(on: boolean) => onEdit(`${label}: ${on ? 'yes' : 'no'}`, (v) => setAt(v, at, on))} />
        {value === true ? 'Yes' : 'No'}
      </div>
    )
  }
  // "permanent", chosen among the forms or the only thing there is: there is no more to say.
  if (shape.fixed !== undefined && sameJson(value, shape.fixed)) return shape.forms.length > 1 ? null : <code className="block py-1.5 font-mono text-xs">{String(shape.fixed)}</code>
  const text = typeof value === 'string'
  const number = has('number') || has('integer')
  // Nothing says whether it is a number or a text: what is typed does.
  const either = shape.options.length === 0 && shape.patterns.length === 0 && pointsAt(shape) === undefined && (number ? has('string') : types.length === 0)
  if (typeof value === 'number' || (text && (typing || either || (number && !has('string'))))) {
    wasNumber.current = true
    return <NumberBox at={at} value={value} shape={shape} label={label} either={either} />
  }
  if (text && (types.length === 0 || has('string'))) return <TextBox at={at} value={value} shape={shape} label={label} />
  // Nothing the form can draw (or a value of the wrong type): its JSON.
  return <JsonBox value={value} label={label} invalid={byAt.has(atKey(at))} readOnly={readOnly} onChange={(next) => onEdit(label, (v) => setAt(v, at, next), atKey(at))} rows={bare ? 8 : 3} />
}

function limits(s: Shape): string {
  const low = s.min ?? s.above
  const high = s.max ?? s.below
  const words = [low !== undefined && high !== undefined && s.above === undefined && s.below === undefined ? `${low} to ${high}` : [s.min !== undefined && `at least ${s.min}`, s.above !== undefined && `more than ${s.above}`, s.max !== undefined && `at most ${s.max}`, s.below !== undefined && `less than ${s.below}`].filter(Boolean).join(', ')]
  if (s.types?.length === 1 && s.types[0] === 'integer') words.push('whole')
  return words.filter(Boolean).join(', ')
}

/** A number as it is typed: "-", "1." and an empty box are steps on the way. `either`: a text may stand here too, and is said to be one. */
function NumberBox({ at, value, shape, label, either }: { at: At; value: Json; shape: Shape; label: string; either?: boolean }) {
  const { onEdit, readOnly, byAt } = useForm()
  const [text, setText] = useState(String(value))
  useEffect(() => {
    if (!sameJson(readNumber(text), value)) setText(String(value))
    // Only another value from outside (undo, say) changes what is typed.
  }, [value])
  return (
    <div className="flex items-center gap-2">
      <input
        value={text}
        inputMode={either ? undefined : 'decimal'}
        aria-label={label}
        aria-invalid={byAt.has(atKey(at)) || undefined}
        disabled={readOnly}
        className={cn(BOX, 'tabular-nums', either ? 'max-w-72' : 'max-w-36')}
        onChange={(e) => {
          setText(e.target.value)
          onEdit(label, (v) => setAt(v, at, readNumber(e.target.value)), atKey(at))
        }}
      />
      {either && typeof value === 'string' && value !== '' && <span className="text-xs text-muted-foreground">text</span>}
      {limits(shape) && <span className="text-xs text-muted-foreground">{limits(shape)}</span>}
      {shape.start !== undefined && !sameJson(shape.start, value) && <span className="text-xs text-muted-foreground">{String(shape.start)} if left out</span>}
    </div>
  )
}

/** A pattern that takes a colour like #7fd4ff. */
const isColour = (s: Shape) => s.patterns.some((p) => p.includes('#') && p.includes('{6}'))

/** A choice that decides which other settings there are. Only a whole name counts, and what went with the old one is named. */
function SwitchBox({ at, value, shape, label, onSwitch }: { at: At; value: Json; shape: Shape; label: string; onSwitch(next: string): readonly string[] }) {
  const { readOnly, byAt, choices } = useForm()
  const list = useMemo(() => listOf(shape, choices), [shape, choices])
  const [went, setWent] = useState<{ from: string; names: readonly string[] }>()
  const text = typeof value === 'string' ? value : JSON.stringify(value)
  const choose = (next: string) => {
    const names = onSwitch(next)
    setWent(names.length > 0 ? { from: next, names } : undefined)
  }
  return (
    <div className="space-y-1">
      <Pick value={text} choices={list} onChange={choose} whole label={label} mono invalid={byAt.has(atKey(at))} disabled={readOnly} />
      {went?.from === text && (
        <p className="text-xs text-hl" role="status">
          Taken out, since {went.from} has no place for it: {went.names.map((n) => humanize(n).toLowerCase()).join(', ')}. Ctrl+Z brings it back.
        </p>
      )}
    </div>
  )
}

function TextBox({ at, value, shape, label }: { at: At; value: Json; shape: Shape; label: string }) {
  const { onEdit, readOnly, byAt, choices } = useForm()
  const list = useMemo(() => listOf(shape, choices), [shape, choices])
  const set = (next: string) => onEdit(label, (v) => setAt(v, at, next), atKey(at))
  const invalid = byAt.has(atKey(at))
  const text = typeof value === 'string' ? value : JSON.stringify(value)
  if (list.length > 0) return <Pick value={text} choices={list} onChange={set} label={label} mono invalid={invalid} disabled={readOnly} />
  const colour = isColour(shape)
  return (
    <div className="flex items-center gap-2">
      {colour && (
        <input
          type="color"
          aria-label={`${label}, picked`}
          value={/^#[0-9a-fA-F]{6}$/.test(text) ? text : '#000000'}
          disabled={readOnly}
          onChange={(e) => set(e.target.value)}
          className="h-8 w-10 shrink-0 cursor-pointer rounded-lg border border-input bg-transparent p-0.5"
        />
      )}
      <input value={text} aria-label={label} aria-invalid={invalid || undefined} spellCheck={false} disabled={readOnly} placeholder={colour ? '#7fd4ff' : undefined} className={cn(BOX, colour && 'max-w-36 font-mono text-xs')} onChange={(e) => set(e.target.value)} />
    </div>
  )
}

function ListField({ at, value, shape, label }: { at: At; value: Json[]; shape: Shape; label: string }) {
  const { schemas, onEdit, readOnly } = useForm()
  const items = shape.items ?? []
  const full = shape.maxItems !== undefined && value.length >= shape.maxItems
  return (
    <ol className="space-y-1.5">
      {value.map((item, i) => {
        const here = [...at, i]
        const s = schemas.shape(items, item)
        const small = isInline(s, item)
        return (
          <li key={i} className={cn('flex items-start gap-1.5', !small && 'rounded-lg border border-border/70 bg-background/40 p-2')}>
            <div className="min-w-0 flex-1 space-y-1">
              <Notes at={here} />
              <Field where={items} at={here} value={item} label={`${label}, entry ${i + 1}`} flat />
            </div>
            {!readOnly && (
              <span className={cn('flex shrink-0', small && 'pt-1')}>
                {value.length > 1 && (
                  <>
                    <Small label={`Move entry ${i + 1} up`} disabled={i === 0} onClick={() => onEdit(`Move an entry of ${label}`, (v) => moveItem(v, at, i, i - 1))}>
                      <ArrowUp />
                    </Small>
                    <Small label={`Move entry ${i + 1} down`} disabled={i === value.length - 1} onClick={() => onEdit(`Move an entry of ${label}`, (v) => moveItem(v, at, i, i + 1))}>
                      <ArrowDown />
                    </Small>
                  </>
                )}
                <Small label={`Take out entry ${i + 1}`} onClick={() => onEdit(`Take an entry out of ${label}`, (v) => removeAt(v, here))}>
                  <X />
                </Small>
              </span>
            )}
          </li>
        )
      })}
      {!readOnly && !full && (
        <li>
          <Button type="button" variant="outline" size="xs" className="border-dashed font-normal text-muted-foreground" onClick={() => onEdit(`Add to ${label}`, (v) => insertItem(v, at, value.length, starter(schemas, items)))}>
            <Plus /> {value.length === 0 ? 'Add an entry' : 'Another'}
          </Button>
        </li>
      )}
    </ol>
  )
}

/** A value as its JSON, for what no form can draw and for whoever would rather type it. */
/** `onChange` may say why it does not take a value. */
export function JsonBox({ value, label, onChange, rows = 10, invalid, readOnly }: { value: Json; label: string; onChange(value: Json): string | void; rows?: number; invalid?: boolean; readOnly?: boolean }) {
  const [text, setText] = useState(() => JSON.stringify(value, null, 2))
  const [error, setError] = useState<string>()
  useEffect(() => {
    let mine: Json | undefined
    try {
      mine = JSON.parse(text) as Json
    } catch {
      // Half typed: only a change from outside replaces it.
    }
    if (error === undefined ? !sameJson(mine, value) : false) setText(JSON.stringify(value, null, 2))
  }, [value])
  return (
    <div className="space-y-1">
      <div className="relative">
        <Braces className="pointer-events-none absolute top-2 right-2 size-3.5 text-muted-foreground" />
        <textarea
          value={text}
          rows={Math.max(rows, Math.min(40, text.split('\n').length))}
          aria-label={`${label}, as JSON`}
          aria-invalid={invalid || error !== undefined || undefined}
          spellCheck={false}
          // While it is no JSON its text is only here: Ctrl+Z is the box's own until then.
          data-own-undo={error !== undefined || undefined}
          disabled={readOnly}
          className={cn(BOX, 'h-auto resize-y pr-8 font-mono text-xs leading-relaxed')}
          onChange={(e) => {
            setText(e.target.value)
            try {
              const next = JSON.parse(e.target.value) as Json
              setError(onChange(next) || undefined)
            } catch (x) {
              setError(`not JSON yet, ${x instanceof Error ? x.message : String(x)}`)
            }
          }}
        />
      </div>
      {error && <p className="text-xs font-medium text-destructive">Nothing is changed: {error}</p>}
    </div>
  )
}
