// One file's form: the shared schema form with what Cantrip's files need on
// top: a piece with its own settings, what a pair may change of its spell's
// pieces, a colour, a rule of Heddle's.
import { useMemo, type ReactNode } from 'react'
import { ChoiceInput, CONTROL, Errors, Field, JsonInput, Notes, placeId, TextInput, type Suggestion } from '@/components/editor/controls'
import { brokenAt, Fields, keyWords, Place, SchemaForm, useForm, type PlaceProps } from '@/components/editor/form'
import type { BrokenText } from '@/components/editor/json-text'
import { getAt, isObject, samePath, setAt, toPointer, type Json, type JsonObject, type Path } from '@/components/editor/pointer'
import { shapeAt, startValue, type Located, type Problem, type SchemaFiles, type Shape } from '@/components/editor/schema'
import { cn } from '@/lib/utils'
import { fileOf, full, kindWord, pieceDef, schemaOf, schemaPath, short, WORDS, type Kind, type World } from './data'
import { fileKindOf, gameThingOf } from './rules'
import { useKnown, type Known } from './store'
import { LISTS, pieceFields, piecesOf, type Place as PiecePlace } from './tree'

/** The schemas that speak of a place inside a value. */
export function schemasAt(files: SchemaFiles, from: readonly Located[], value: Json, path: Path): readonly Located[] | undefined {
  let at: readonly Located[] | undefined = from
  let here: Json | undefined = value
  for (const step of path) {
    if (!at) return undefined
    const shape: Shape = shapeAt(files, at, here)
    at = typeof step === 'number' ? shape.items : (shape.fields.get(step) ?? shape.others)
    here = here === undefined ? undefined : getAt(here, [step])
  }
  return at
}

/** The pieces the root of a file's own tree has: a pair's are its spell's. */
function piecesFor(world: World, kind: Kind, value: Json): Map<string, PiecePlace> {
  const spell = kind === 'pair' && isObject(value) && typeof value.spell === 'string' ? fileOf(world, 'spell', value.spell) : undefined
  return isObject(spell) ? piecesOf(spell.cast) : new Map()
}

/** Every value a place may have, for the list under its field. */
export function suggestionsFor(known: Known, kind: Kind, value: Json, path: Path, shape: Shape, isKey?: boolean): Suggestion[] | undefined {
  const { world, names, state } = known
  if (kind === 'pair' && isKey && path.length === 1) {
    const places = piecesFor(world, kind, value)
    if (path[0] === 'piece_settings') return [...places].map(([place, p]) => ({ value: place, name: keyWords(short(p.piece)) }))
    if (path[0] === 'add_children')
      return [...places].flatMap(([place, p]) => (pieceFields(world.schemas, p.piece)?.adds ?? []).map((list) => ({ value: place === 'cast' ? list : `${place}|${list}`, name: `${keyWords(short(p.piece))}, ${list.replaceAll('_', ' ')}` })))
  }
  const files = fileKindOf(shape.defs)
  if (files) {
    const short_ = shape.defs.some((d) => d.endsWith('Name'))
    return [...(world.files.get(files) ?? [])].map(([id, f]) => ({ value: short_ ? short(id) : id, name: names.get(`${files} ${id}`), ...(files === 'tag' && isObject(f) && typeof f.kind === 'string' && { note: f.kind.replaceAll('_', ' ') }) }))
  }
  if (shape.choices) return shape.choices.filter((c) => typeof c === 'string').map((c) => ({ value: c }))
  const thing = gameThingOf(shape.defs)
  const list = thing && thing !== 'mob_effect' ? state.lists[thing] : undefined
  if (list) return plain(list)
  if (typeof path.at(-1) !== 'number') return undefined
  // An entry of a list of items or blocks, each an ID or a tag.
  const around = schemasAt(world.schemas, [schemaOf(world.schemas, kind)], value, path.slice(0, -1))
  const defs = around ? shapeAt(world.schemas, around, undefined).defs : []
  const what = defs.includes('items') ? 'item' : defs.includes('blocks') ? 'block' : undefined
  return what && state.lists[what] ? [...plain(state.lists[what]), ...plain(state.lists.tag ?? [], '#')] : undefined
}
const lists = new WeakMap<readonly string[], Suggestion[]>()
function plain(ids: readonly string[], before = ''): Suggestion[] {
  let at = lists.get(ids)
  if (!at) lists.set(ids, (at = ids.map((id) => ({ value: before + id }))))
  return at
}

interface FileFormProps {
  kind: Kind
  value: Json
  problems: readonly Problem[]
  notes?: readonly Problem[]
  onChange(path: Path, next: Json | undefined, what: string): void
  onBroken?(path: Path, broken: BrokenText | null): void
  broken?(path: Path): BrokenText | undefined
  disabled?: boolean
}

export function FileForm({ kind, value, problems, notes, onChange, onBroken, broken, disabled }: FileFormProps) {
  const known = useKnown()
  const { schemas } = known.world
  const at = useMemo(() => schemaOf(schemas, kind), [schemas, kind])
  return (
    <SchemaForm
      at={at}
      value={value}
      files={schemas}
      words={WORDS}
      problems={problems}
      notes={notes}
      disabled={disabled}
      onBroken={onBroken}
      broken={broken}
      onChange={(path, next, what) => {
        // A new field takes the place the schema gives it, so files of one kind read alike.
        const around = next === undefined ? undefined : schemasAt(schemas, [at], value, path.slice(0, -1))
        const order = around ? [...shapeAt(schemas, around, getAt(value, path.slice(0, -1))).fields.keys()] : undefined
        onChange(path, path.length === 0 ? next : setAt(value, path, next, order), what)
      }}
      suggest={(path, shape, isKey) => suggestionsFor(known, kind, value, path, shape, isKey)}
      draw={(place, shape) => draw(known.world, kind, value, place, shape)}
      // A new piece says that it waits to be chosen; the first of the list would pass for a choice.
      start={(_, shape) => (shape.defs.some((d) => PIECE_CALLS.includes(d)) ? {} : undefined)}
    />
  )
}

const PIECE_CALLS = ['pieceCall', 'pulseCall', 'loneCall']
const RULES = ['quantity', 'condition', 'outcome']
const COLOUR = '^#[0-9A-Fa-f]{6}$'

function draw(world: World, kind: Kind, root: Json, place: PlaceProps, shape: Shape): ReactNode | undefined {
  if (shape.defs.some((d) => PIECE_CALLS.includes(d))) return <PieceCall {...place} shape={shape} />
  if (shape.defs.some((d) => RULES.includes(d))) return <Rule {...place} shape={shape} />
  if (shape.pattern === COLOUR) return <Colour {...place} shape={shape} />
  const open = openAt(world, kind, root, place.path)
  // Drawn once with what the piece opens; the second time round it is the form's.
  if (open && place.from[0]?.at !== open.from?.at) return <OpenSettings {...place} open={open.from} piece={open.piece} help={shape.description} />
  return undefined
}

/** Where a pair or a curio source changes a piece: which piece, and the schema of what it lets others change. */
function openAt(world: World, kind: Kind, root: Json, path: Path): { from?: Located; piece: string } | undefined {
  if (!isObject(root)) return undefined
  let piece: string | undefined
  if (kind === 'pair' && path.length === 1 && path[0] === 'settings') piece = piecesFor(world, kind, root).get('cast')?.piece
  if (kind === 'pair' && path.length === 2 && path[0] === 'piece_settings') piece = piecesFor(world, kind, root).get(String(path[1]))?.piece
  if (kind === 'curio_source' && path.length === 1 && path[0] === 'settings') {
    const effect = typeof root.effect === 'string' ? fileOf(world, 'named_effect', root.effect) : undefined
    const deliver = isObject(effect) ? effect.deliver : undefined
    piece = isObject(deliver) && typeof deliver.piece === 'string' ? deliver.piece : undefined
  }
  if (!piece || !pieceFields(world.schemas, piece)) return undefined
  return { from: pieceDef(world.schemas, `${short(full(piece))}_open`), piece: full(piece) }
}

function OpenSettings({ open, piece, help, ...place }: PlaceProps & { open?: Located; piece: string; help?: string }) {
  const name = keyWords(short(piece))
  if (!open)
    return (
      <section id={placeId(place.path)} className={cn('relative scroll-mt-20', !place.bare && 'rounded-lg border p-3')}>
        <h3 className={cn('text-sm font-medium', place.bare && 'sr-only')}>{place.label}</h3>
        <p className="mt-0.5 text-xs text-muted-foreground">Cantrip lets nothing of {name} be changed from outside its spell.</p>
      </section>
    )
  return (
    <div>
      <Place {...place} from={[open]} label={place.bare ? place.label : `${String(place.label)} of ${name}`} />
      {!place.bare && help && <p className="mt-1 px-3 text-xs text-muted-foreground">{help}</p>}
    </div>
  )
}

/** One piece: what it is, its own settings, and the pieces it sets off. */
function PieceCall({ path, from, value, label, name, required, bare, shape }: PlaceProps & { shape: Shape }) {
  const { files, problems, notes, onChange, disabled } = useForm()
  const call: JsonObject = isObject(value) ? value : {}
  const id = typeof call.piece === 'string' ? full(call.piece) : undefined
  const defs = files[schemaPath('pieces')] as { $defs: Record<'delivery' | 'effect', { enum: string[] }> }
  const known = id ? pieceFields(files, id) : undefined
  const says = known?.says
  // A call may hold any list, for the pieces of other mods; Cantrip's own run the ones they name.
  const others = known ? LISTS.filter((l) => !known.lists.includes(l) && call[l] === undefined) : []
  const here = [...path, 'piece']
  const mine = (p: Problem) => samePath(p.path, path) || samePath(p.path, here)
  const wrong = problems.filter(mine)
  const pick = (next: string) => {
    const def = pieceDef(files, short(next))
    const fields = def && shapeAt(files, [def], undefined).fields
    const start = def ? startValue(files, [def]) : {}
    // What both pieces know stays: the pieces set off on a hit, a radius.
    const kept = Object.fromEntries(Object.entries(call).filter(([k]) => k !== 'piece' && fields?.has(k)))
    onChange(path, { ...(isObject(start) ? start : {}), ...kept, piece: next }, `Piece: ${short(next)}`)
  }
  return (
    <section id={placeId(path)} className={cn('relative min-w-0 scroll-mt-20', !bare && 'rounded-lg border p-3')}>
      <h3 className={cn('text-sm font-medium', bare && 'sr-only')}>{label}</h3>
      {!bare && shape.description && <p className="mt-0.5 text-xs text-muted-foreground">{shape.description}</p>}
      <div id={placeId(here)} className={cn('flex flex-wrap items-center gap-2', !bare && 'mt-3')}>
        <span className="text-sm font-medium">Piece</span>
        <ChoiceInput
          aria-label={bare ? `Piece of ${name.toLowerCase()}` : `Piece of the ${name.toLowerCase()}`}
          aria-invalid={wrong.length > 0 || undefined}
          className="w-auto min-w-40"
          disabled={disabled}
          clearable={false}
          placeholder={required ? 'choose one' : 'not set'}
          value={id}
          choices={[...defs.$defs.delivery.enum.map((p) => ({ value: p, label: `${keyWords(short(p))} (delivers)` })), ...defs.$defs.effect.enum.map((p) => ({ value: p, label: keyWords(short(p)) }))]}
          onChange={(v) => typeof v === 'string' && pick(v)}
        />
        {says && <span className="min-w-0 flex-1 basis-60 text-xs text-muted-foreground">{says}</span>}
      </div>
      <Errors problems={wrong} />
      <Notes notes={(notes ?? []).filter(mine)} />
      {id && (
        <div className="mt-3">
          <Fields path={path} from={from} value={call} except={['piece', ...others]} />
        </div>
      )}
    </section>
  )
}

/** A rule of Heddle's: its own pages describe it, and it is written as JSON here. */
function Rule({ path, value, label, name, required, bare, shape }: PlaceProps & { shape: Shape }) {
  const setup = useForm()
  const { problems, onChange, disabled } = setup
  const what = { quantity: 'quantity', condition: 'condition', outcome: 'outcome' }[shape.defs.find((d) => RULES.includes(d))!]
  return (
    <Field path={path} label={label} required={required && value === undefined} problems={problems.filter((p) => toPointer(p.path).startsWith(toPointer(path)))} help={`A Heddle ${what}, as JSON (suite/heddle/docs/). This editor has no form for one.`} className={bare ? '[&>div:first-child]:sr-only' : undefined}>
      {(tied) => <JsonInput {...tied} {...brokenAt(setup, path)} needed={bare} value={value} disabled={disabled} onChange={(v) => onChange(path, v, name)} />}
    </Field>
  )
}

function Colour({ path, value, label, name, required, shape }: PlaceProps & { shape: Shape }) {
  const { problems, onChange, disabled } = useForm()
  const valid = typeof value === 'string' && new RegExp(COLOUR).test(value)
  return (
    <Field path={path} label={label} required={required && value === undefined} help={shape.description} problems={problems.filter((p) => samePath(p.path, path))}>
      {(tied) => (
        <span className="flex items-center gap-2">
          <TextInput {...tied} value={value} disabled={disabled} placeholder="#7a3fd1" className="max-w-40 font-mono text-xs" onChange={(v) => onChange(path, v, name)} />
          <input type="color" aria-label={`Pick the ${name.toLowerCase()}`} disabled={disabled} className={cn(CONTROL, 'h-8 w-12 cursor-pointer p-1')} value={valid ? value.toLowerCase() : '#808080'} onChange={(e) => onChange(path, e.target.value.toUpperCase(), name)} />
        </span>
      )}
    </Field>
  )
}

/** The word for a kind with its article: "a spell", "an enchantment". */
export const aKind = (kind: Kind): string => `${/^[aeiou]/.test(kindWord(kind)) ? 'an' : 'a'} ${kindWord(kind)}`
