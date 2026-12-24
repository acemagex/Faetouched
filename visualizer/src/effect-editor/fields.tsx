// The fields of an effect that deserve better than the plain form: a value that
// is one number or a curve, a least and a most, colours, a vanilla particle.
// What each may hold is the schema's word; here is only how it is drawn, and
// what a change of form keeps of the old value.
import { useState, type ReactNode } from 'react'
import { Minus, Plus } from 'lucide-react'
import { ChoiceInput, ClearButton, Errors, Field, IconButton, JsonInput, NumberInput, placeId, SuggestInput, TextInput } from '@/components/editor/controls'
import { brokenAt, Place, useForm, type PlaceProps } from '@/components/editor/form'
import { isObject, isUnder, samePath, type Json, type Path } from '@/components/editor/pointer'
import { formOf, type Shape } from '@/components/editor/schema'
import { cn } from '@/lib/utils'
import { isHex, lifeOf, toCss } from './colour'
import { curve } from './rules'
import { VANILLA_PARTICLES } from './vanilla'

/** What a field starts with when it is added: something that shows. */
export const STARTS: Record<string, Json> = {
  sprite: 'minecraft:glow',
  particle: { type: 'minecraft:flame' },
  burst: 8,
  every: 10,
  rate: 20,
  life: 10,
  length: 10,
  shape: 'ball',
  radius: 0.25,
  speed: 2,
  push: 1,
  lift: -5,
  drag: 0.5,
  swirl: 90,
  size: 0.2,
  vary: 0.3,
  colour: 'gem',
  opacity: 1,
  spin: 90,
  stretch: 0.05,
  facing: 'flat',
  glow: false,
  follow: true,
}

/** A value's first number (or colour, or picture), whatever form it has. */
function first(v: Json | undefined, usual: Json): Json {
  if (Array.isArray(v)) return first(v[0], usual)
  if (isObject(v)) return Array.isArray(v.points) && Array.isArray(v.points[0]) ? (v.points[0][1] ?? usual) : (v.of ?? usual)
  return v ?? usual
}

interface Ways {
  /** What each of the schema's forms is called, in its order. */
  labels: string[]
  /** The second form is a row of numbers: a name for each where their number is fixed. */
  numbers?: string[]
  /** The value in another form, keeping what it can of the old one. */
  turn(to: number, value: Json | undefined): Json
}

const curveWays = (usual: Json): Ways => ({
  labels: ['one number', 'evenly over time', 'points and easing'],
  numbers: [],
  turn(to, value) {
    const one = first(value, usual)
    if (to === 0) return one
    const points = isObject(value) && Array.isArray(value.points) ? value.points : null
    if (to === 1) return points ? points.map((p) => (Array.isArray(p) ? (p[1] ?? one) : one)) : [one, 0]
    return { points: Array.isArray(value) && value.length > 1 ? value.map((v, i) => [Math.round((i / (value.length - 1)) * 100) / 100, v]) : [[0, one], [1, one]] }
  },
})
const spanWays = (usual: Json): Ways => ({ labels: ['the same for all', 'least and most'], numbers: ['least', 'most'], turn: (to, value) => (to === 0 ? first(value, usual) : [first(value, usual), first(value, usual)]) })

const WAYS: Record<string, Ways> = {
  rate: curveWays(20),
  size: curveWays(0.2),
  opacity: curveWays(1),
  life: spanWays(10),
  speed: spanWays(2),
  spin: spanWays(90),
  colours: { labels: ['one colour', 'over its life'], turn: (to, value) => (to === 0 ? (Array.isArray(value) ? (value[0] ?? 'gem') : 'gem') : [value ?? 'gem', '#FFFFFF']) },
  colour: { labels: ['a colour', 'moved towards another'], turn: (to, value) => (to === 0 ? first(value, 'gem') : { of: first(value, 'gem'), towards: '#FFFFFF', by: 0.5 }) },
}
const SPRITE: Ways = { labels: ['one picture', 'shown in turn'], turn: (to, value) => (to === 0 ? first(value, 'minecraft:glow') : [first(value, 'minecraft:glow')]) }

/** Draws the places this file knows; undefined leaves one to the form. */
export function drawField(place: PlaceProps, shape: Shape): ReactNode | undefined {
  const def = shape.defs[0]
  const key = place.path.at(-1)
  const ways = key === 'sprite' ? SPRITE : def && Object.hasOwn(WAYS, def) ? WAYS[def] : undefined
  if (ways && shape.forms?.length === ways.labels.length) return <Several {...place} shape={shape} ways={ways} />
  if (def === 'named' || def === 'hex') return <Colour {...place} help={shape.description} named={def === 'named'} />
  if (key === 'particle' && (place.value === undefined || isObject(place.value))) return <Particle {...place} help={shape.description} />
  if (place.path.at(-2) === 'points' && Array.isArray(place.value)) return <Point {...place} value={place.value} />
  return undefined
}

function Several({ shape, ways, ...place }: PlaceProps & { shape: Shape; ways: Ways }) {
  const setup = useForm()
  const forms = shape.forms!
  const { path, value, name, bare } = place
  const at = value === undefined ? -1 : formOf(setup.files, forms, value)
  const isCurve = ways.labels.length === 3
  return (
    <section id={placeId(path)} className="relative min-w-0 scroll-mt-20">
      <div className="mb-1 flex min-h-5 items-center gap-2">
        <span className={cn('text-sm font-medium', bare && 'sr-only')}>{place.label}</span>
        <ChoiceInput
          aria-label={`What ${name.toLowerCase()} is`}
          className="h-6 w-auto max-w-48 py-0 text-xs"
          disabled={setup.disabled}
          clearable={false}
          value={at < 0 ? undefined : at}
          choices={ways.labels.map((label, i) => ({ value: i, label }))}
          onChange={(i) => typeof i === 'number' && i !== at && setup.onChange(path, ways.turn(i, value), name)}
        />
        {isCurve && <Spark value={value} />}
        {shape.defs[0] === 'colours' && <span aria-hidden className="h-3 w-16 rounded-sm border" style={{ background: lifeOf(value) }} />}
        <span className="ml-auto">{!bare && value !== undefined && !setup.disabled && <ClearButton label={name} onClear={() => setup.onChange(path, undefined, name)} />}</span>
      </div>
      {at === 1 && ways.numbers && Array.isArray(value) ? <Numbers path={path} value={value} name={name} words={ways.numbers} /> : at >= 0 && <Place path={path} from={[forms[at]!]} value={value} label={place.label} name={name} bare />}
      {at < 0 && <Errors problems={setup.problems.filter((p) => samePath(p.path, path))} />}
      {!bare && shape.description && <p className="mt-1 text-xs text-muted-foreground">{shape.description}</p>}
    </section>
  )
}

/** The numbers of a short list side by side: a least and a most, or values evenly over time. */
function Numbers({ path, value, name, words }: { path: Path; value: Json[]; name: string; words: string[] }) {
  const { onChange, problems, disabled } = useForm()
  const fixed = words.length > 0 && value.length === words.length
  const wrong = problems.filter((p) => isUnder(p.path, path))
  return (
    <div>
      <div className="flex flex-wrap items-center gap-1.5">
        {value.map((v, i) => (
          <span key={i} id={placeId([...path, i])} className="flex items-center gap-1 text-xs text-muted-foreground">
            {fixed && words[i]}
            <NumberInput aria-label={`${name}, ${fixed ? words[i] : `value ${i + 1} of ${value.length}`}`} aria-invalid={wrong.some((p) => p.path.length === path.length || p.path[path.length] === i) || undefined} className="w-16 text-foreground" disabled={disabled} value={v} onChange={(next) => onChange([...path, i], next ?? '', name)} />
          </span>
        ))}
        {!fixed && !disabled && (
          <>
            <IconButton label={`Add a value to ${name.toLowerCase()}`} onClick={() => onChange(path, [...value, value.at(-1) ?? 0], `Add to ${name.toLowerCase()}`)}>
              <Plus />
            </IconButton>
            <IconButton label={`Take the last value out of ${name.toLowerCase()}`} disabled={value.length < 3} onClick={() => onChange(path, value.slice(0, -1), `Take one out of ${name.toLowerCase()}`)}>
              <Minus />
            </IconButton>
          </>
        )}
      </div>
      <Errors problems={wrong} />
    </div>
  )
}

/** The curve as the game will read it, from its start at the left to its end. */
function Spark({ value }: { value: Json | undefined }) {
  const c = curve(value, 0)
  if (!c || c.every((v) => v === c[0])) return null
  const top = Math.max(...c)
  const low = Math.min(...c, 0)
  return (
    <svg aria-hidden viewBox="0 0 64 16" preserveAspectRatio="none" className="h-4 w-16 text-hl">
      <polyline fill="none" stroke="currentColor" strokeWidth="1.5" points={c.map((v, i) => `${i * 2},${15 - ((v - low) / (top - low)) * 14}`).join(' ')} />
    </svg>
  )
}

/** "gem", "wood" or a fixed colour, typed or picked. */
function Colour({ path, value, label, name, bare, required, help, named }: PlaceProps & { help?: string; named: boolean }) {
  const { onChange, problems, disabled } = useForm()
  const set = (next: Json | undefined) => onChange(path, next, name)
  return (
    <Field path={path} label={label} help={bare ? undefined : help} required={required && value === undefined} problems={problems.filter((p) => samePath(p.path, path))} className={bare ? '[&>div:first-child]:sr-only' : undefined}>
      {(tied) => (
        <span className="flex items-center gap-1.5">
          <input type="color" aria-label={`Pick ${name.toLowerCase()}`} disabled={disabled} className="h-8 w-10 shrink-0 cursor-pointer rounded-lg border border-input bg-transparent p-0.5" value={(typeof value === 'string' && toCss(value)) || '#000000'} onChange={(e) => set(e.target.value.toUpperCase())} />
          <TextInput {...tied} value={value} disabled={disabled} placeholder={named ? 'gem, wood or #RRGGBB' : '#RRGGBB'} onChange={set} className="font-mono text-xs" />
          {named &&
            ['gem', 'wood'].map((w) => (
              <button key={w} type="button" disabled={disabled} aria-pressed={value === w} onClick={() => set(w)} className="flex h-8 shrink-0 items-center gap-1 rounded-lg border px-2 text-xs outline-none hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50 disabled:opacity-60 aria-pressed:bg-secondary">
                <span aria-hidden className="size-2.5 rounded-full" style={{ background: toCss(w)! }} />
                {w}
              </button>
            ))}
          {isHex(value) && <span className="sr-only">fixed</span>}
        </span>
      )}
    </Field>
  )
}

/** A vanilla particle: its type from the list, and the options some of them want. */
function Particle({ path, value, label, name, help }: PlaceProps & { help?: string }) {
  const setup = useForm()
  const { onChange, problems, disabled } = setup
  const now = isObject(value) ? value : {}
  const { type, ...options } = now
  const [odd, setOdd] = useState(false)
  const at = (key?: string) => problems.filter((p) => samePath(p.path, key ? [...path, key] : path))
  const clear = value !== undefined && !disabled && <ClearButton label={name} onClear={() => onChange(path, undefined, name)} />
  return (
    <section className="min-w-0 space-y-2 rounded-lg border p-3">
      <Field path={[...path, 'type']} label={label} help={help} problems={[...at(), ...at('type')]} aside={clear}>
        {(tied) => <SuggestInput {...tied} value={type} disabled={disabled} suggestions={VANILLA_PARTICLES.map((v) => ({ value: v }))} onChange={(v) => onChange(path, { type: v ?? '', ...options }, name)} />}
      </Field>
      <Field path={[...path, 'options']} label="Its options" help="Only some particles have any. A dust: {&quot;color&quot;: [1, 0.5, 0], &quot;scale&quot;: 1}." problems={odd ? [{ path, rule: 'json', message: 'The options are an object, { ... }: what you typed was left out.' }] : at('options')}>
        {(tied) => <JsonInput {...tied} value={Object.keys(options).length > 0 ? options : undefined} disabled={disabled} {...brokenAt(setup, [...path, 'options'])} onChange={(v) => {
              setOdd(v !== undefined && !isObject(v))
              if (v === undefined || isObject(v)) onChange(path, { ...(type !== undefined && { type }), ...v }, name)
            }} />}
      </Field>
    </section>
  )
}

/** One point of a curve: when, and what it is then. */
function Point({ path, value, name }: Omit<PlaceProps, 'value'> & { value: Json[] }) {
  const { onChange, problems, disabled } = useForm()
  const set = (i: number, next: Json | undefined) => onChange(path, value.toSpliced(i, 1, next ?? ''), name)
  return (
    <div id={placeId(path)} className="scroll-mt-20">
      <div className="flex items-center gap-2 text-xs whitespace-nowrap text-muted-foreground">
        at
        <NumberInput aria-label={`${name}: when, 0 to 1`} className="w-16 text-foreground" disabled={disabled} value={value[0]} onChange={(v) => set(0, v)} />
        it is
        <NumberInput aria-label={`${name}: value`} className="w-16 text-foreground" disabled={disabled} value={value[1]} onChange={(v) => set(1, v)} />
      </div>
      <Errors problems={problems.filter((p) => isUnder(p.path, path))} />
    </div>
  )
}
