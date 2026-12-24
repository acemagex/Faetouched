// The layers of a moment: each folded to one line (what it is, its colour, when
// it plays), opened to its fields in groups, with the fields it does not use as
// buttons. A field the schema gains later shows up under "Other".
import { useState } from 'react'
import { ArrowDown, ArrowUp, ChevronRight, Copy, Plus, Trash2 } from 'lucide-react'
import { ChoiceInput, Errors, IconButton, placeId } from '@/components/editor/controls'
import { Fields, keyWords, useForm, type PlaceProps } from '@/components/editor/form'
import { insertKey, isObject, isUnder, moveItem, samePath, type Json, type JsonObject, type Path } from '@/components/editor/pointer'
import { shapeAt, type Located } from '@/components/editor/schema'
import { cn } from '@/lib/utils'
import { lifeOf } from './colour'
import { STARTS } from './fields'
import { costOf, costWords, HELD_TICKS, MOMENTS, settle, spanOf, WHATS, type World } from './rules'

const GROUPS: { name: string; keys: string[] }[] = [
  { name: 'What', keys: ['note', 'from', 'sprite', 'particle', 'photon'] },
  { name: 'When and how many', keys: ['start', 'length', 'burst', 'every', 'rate'] },
  { name: 'Look', keys: ['life', 'size', 'vary', 'colour', 'color', 'opacity', 'glow', 'spin', 'stretch', 'facing'] },
  { name: 'Place and motion', keys: ['shape', 'radius', 'speed', 'push', 'lift', 'drag', 'swirl', 'follow'] },
]
const GROUPED = new Set(GROUPS.flatMap((g) => g.keys))
/** A burst that is not repeated is there at once: nothing is let go after it. */
const once = (l: JsonObject) => l.rate === undefined && !l.every && !('photon' in l)
const short = (v: Json | undefined): string => (typeof v === 'string' ? v : JSON.stringify(v))

/** One layer's fields: in an effect, or a layer file's own. */
export function LayerFields({ path, from, value, world }: { path: Path; from: readonly Located[]; value: JsonObject; world: World }) {
  const { files, onChange, disabled } = useForm()
  const shape = shapeAt(files, from, value)
  const all = [...shape.fields.keys()]
  // A box that is emptied to type something else stays while the cursor is in it.
  const [typing, setTyping] = useState<string | null>(null)
  const used = all.filter((k) => value[k] !== undefined || (k === typing && !shape.banned.has(k)))
  const base = typeof value.from === 'string' ? settle(world, { from: value.from }) : undefined
  const free = (k: string) => value[k] === undefined && !shape.banned.has(k) && !(k === 'color' || (k === 'colour' && value.color !== undefined))
  const add = (key: string) => {
    let from = value
    // It draws one thing: the new one takes the other's place.
    if ((WHATS as readonly string[]).includes(key)) from = Object.fromEntries(Object.entries(value).filter(([k]) => !(WHATS as readonly string[]).includes(k)))
    const start = (base?.ok && base.value[key]) || STARTS[key] || (shape.fields.get(key) && shapeAt(files, shape.fields.get(key)!, undefined).types[0] === 'integer' ? 1 : '')
    onChange(path, insertKey(from, key, start, all), `Add ${keyWords(key).toLowerCase()}`)
  }
  const groups = [...GROUPS, { name: 'Other', keys: all.filter((k) => !GROUPED.has(k)) }]
  const strangers = Object.keys(value).some((k) => !shape.fields.has(k))
  return (
    <div className="space-y-4">
      {base?.ok && (
        <p className="text-xs text-muted-foreground">
          <code className="font-mono">{String(value.from)}</code> gives it{' '}
          {Object.entries(base.value)
            .filter(([k]) => k !== 'note' && value[k] === undefined)
            .map(([k, v]) => `${keyWords(k).toLowerCase()} ${short(v)}`)
            .join('; ') || 'nothing that is not written here'}
          .
        </p>
      )}
      {groups.map((g) => {
        const here = g.keys.filter((k) => used.includes(k))
        const more = g.keys.filter((k) => shape.fields.has(k) && (free(k) || ((WHATS as readonly string[]).includes(k) && value[k] === undefined)))
        if (here.length === 0 && (more.length === 0 || disabled)) return null
        return (
          <section key={g.name} aria-label={g.name}>
            <div className="mb-2 flex flex-wrap items-center gap-1 border-b pb-1">
              <h4 className="mr-2 text-xs font-medium text-muted-foreground">{g.name}</h4>
              {!disabled &&
                more.map((k) => (
                  <button key={k} type="button" onClick={() => add(k)} aria-label={`Add ${keyWords(k).toLowerCase()}`} className="inline-flex items-center gap-0.5 rounded-md px-1.5 py-0.5 text-xs text-muted-foreground outline-none hover:bg-muted hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50">
                    <Plus className="size-3" aria-hidden />
                    {keyWords(k).toLowerCase()}
                  </button>
                ))}
            </div>
            <div className="grid gap-x-6 gap-y-4 *:min-w-0 sm:grid-cols-2">
              {here.map((k) => (
                <div key={k} onFocus={(e) => setTyping(e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement ? k : null)} onBlur={(e) => e.currentTarget.contains(e.relatedTarget) || setTyping(null)}>
                  <Fields path={path} from={from} value={value} only={[k]} />
                </div>
              ))}
            </div>
          </section>
        )
      })}
      {strangers && <Fields path={path} from={from} value={value} except={all} />}
    </div>
  )
}

/** A moment's layers, or a plain effect's. */
export function Layers({ place, from, world }: { place: PlaceProps; from: readonly Located[]; world: World }) {
  const { path, value, name } = place
  const { onChange, problems, disabled } = useForm()
  const list = Array.isArray(value) ? value : []
  const word = path.at(-1)
  const held = MOMENTS.some((m) => m.word === word && m.held)
  const run = held ? HELD_TICKS : 0
  const cost = list.length > 0 ? costOf(world, list, run) : null
  const help = place.from.map((f) => (isObject(f.schema) ? f.schema.description : undefined)).find((d) => typeof d === 'string')
  // The strip of a held moment shows its first two seconds; the others show all there is.
  const spans = list.map((l) => {
    const s = settle(world, l)
    return s.ok ? { ...spanOf(s.value, held ? 40 : 0), ...(once(s.value) && { lets: 0 }), colour: lifeOf(s.value.colour), of: s.value } : null
  })
  const end = Math.max(1, ...spans.map((s) => (s ? s.start + s.lets + s.life : 0)))
  const add = (layer: Json, what: string) => onChange(path, [...list, layer], what)
  return (
    <section id={placeId(path)} className="scroll-mt-20 rounded-lg border p-3">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
        <h3 className="text-sm font-medium">{place.label}</h3>
        <p className="text-xs text-muted-foreground">{String(help ?? '')}</p>
        {!disabled && (
          <ChoiceInput
            aria-label={`Add a layer to ${name.toLowerCase()}`}
            className="ml-auto h-7 w-auto text-xs"
            value={undefined}
            placeholder="Add a layer…"
            choices={[{ value: '', label: 'a new one' }, ...[...world.layers.keys()].toSorted().map((id) => ({ value: id, label: `from ${id}` }))]}
            onChange={(id) => typeof id === 'string' && add(id === '' ? (held ? { rate: 20 } : { burst: 8 }) : { from: id }, `Add a layer to ${name.toLowerCase()}`)}
          />
        )}
      </div>
      <Errors problems={problems.filter((p) => samePath(p.path, path))} />
      {list.length > 0 && (
        <>
          <ol className="mt-2 space-y-1.5">
            {list.map((layer, i) => (
              <Layer key={i} path={[...path, i]} from={from} value={layer} world={world} span={spans[i] ?? null} end={end} last={i === list.length - 1} count={list.length} onList={(next, what) => onChange(path, next.length > 0 ? next : undefined, what)} list={list} />
            ))}
          </ol>
          <p className="mt-2 text-xs text-muted-foreground">
            {cost ? `At its most: ${costWords(cost)}.` : 'What it costs shows once every layer can be read.'} The strips span {held ? 'the first ' : ''}
            {(end / 20).toFixed(1)} seconds.
          </p>
        </>
      )}
    </section>
  )
}

interface LayerProps {
  path: Path
  from: readonly Located[]
  value: Json
  world: World
  span: { start: number; lets: number; life: number; colour: string; of: JsonObject } | null
  end: number
  last: boolean
  count: number
  list: Json[]
  onList(next: Json[], what: string): void
}

function Layer({ path, from, value, world, span, end, last, count, list, onList }: LayerProps) {
  const { problems, disabled } = useForm()
  const [open, setOpen] = useState(count === 1)
  const i = Number(path.at(-1))
  const wrong = problems.filter((p) => isUnder(p.path, path)).length
  const o = isObject(value) ? value : {}
  const draws = span ? (span.of.photon ?? (isObject(span.of.particle) ? span.of.particle.type : undefined) ?? (Array.isArray(span.of.sprite) ? span.of.sprite[0] : span.of.sprite) ?? 'minecraft:glow') : undefined
  const title = short(o.note ?? o.from ?? draws ?? `Layer ${i + 1}`)
  const pct = (n: number) => `${(n / end) * 100}%`
  // One with something wrong stays open: the list of problems leads to its fields.
  const shown = open || wrong > 0
  return (
    <li id={shown ? undefined : placeId(path)} className="rounded-lg border bg-background/50">
      <div className="flex items-center gap-2 px-2 py-1">
        <button type="button" aria-expanded={shown} onClick={() => setOpen(!shown)} className="flex min-w-0 flex-1 items-center gap-2 rounded-md text-left text-sm outline-none focus-visible:ring-3 focus-visible:ring-ring/50">
          <ChevronRight aria-hidden className={cn('size-4 shrink-0 text-muted-foreground transition-transform motion-reduce:transition-none', shown && 'rotate-90')} />
          <span aria-hidden className="size-3.5 shrink-0 rounded-full border" style={{ background: span?.colour }} />
          <span className="min-w-0 truncate" title={title}>
            {title}
          </span>
          {wrong > 0 && <span className="shrink-0 text-xs text-destructive">{wrong} to put right</span>}
          {span && (
            <span className="relative ml-auto hidden h-3 w-40 shrink-0 overflow-hidden rounded-sm bg-muted sm:block" title={`Begins at tick ${span.start}, lets go ${span.lets === 0 ? 'at once' : `for ${span.lets} ticks`}; each is there for up to ${span.life}`}>
              <span className="absolute inset-y-0 bg-hl/35" style={{ left: pct(span.start), width: pct(span.lets + span.life) }} />
              <span className="absolute inset-y-0 min-w-0.5 bg-hl" style={{ left: pct(span.start), width: pct(span.lets) }} />
            </span>
          )}
        </button>
        {!disabled && (
          <span className="flex shrink-0">
            <IconButton label={`Move layer ${i + 1} up`} disabled={i === 0} onClick={() => onList(moveItem(list, i, -1), 'Move a layer')}>
              <ArrowUp />
            </IconButton>
            <IconButton label={`Move layer ${i + 1} down`} disabled={last} onClick={() => onList(moveItem(list, i, 1), 'Move a layer')}>
              <ArrowDown />
            </IconButton>
            <IconButton label={`Copy layer ${i + 1}`} onClick={() => onList(list.toSpliced(i + 1, 0, value), 'Copy a layer')}>
              <Copy />
            </IconButton>
            <IconButton label={`Take out layer ${i + 1}`} onClick={() => onList(list.toSpliced(i, 1), 'Take out a layer')}>
              <Trash2 />
            </IconButton>
          </span>
        )}
      </div>
      {shown && (
        <div id={placeId(path)} className="scroll-mt-20 border-t p-3">
          <Errors problems={problems.filter((p) => samePath(p.path, path))} />
          {isObject(value) ? <LayerFields path={path} from={from} value={value} world={world} /> : <code className="text-xs">{JSON.stringify(value)}</code>}
        </div>
      )}
    </li>
  )
}
