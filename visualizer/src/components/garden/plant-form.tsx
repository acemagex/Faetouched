// One plant's form: its name, its numbers, who it breeds with, what it leaves and how it looks at each stage. Every
// change goes to the store at once and is read back through the mod's own checks, whose words stand at the field.
import { useMemo, useState } from 'react'
import { Copy, Plus, Trash2 } from 'lucide-react'
import { ASSETS, dataPath, language, languagePath, pairEntries, pairsFile, withField, withName, withPair, type PairEntry, type SpeciesField } from '@/shared/garden/files'
import type { Json, JsonObject } from '@/shared/garden/defs'
import { modelFile, plantFiles, plantLooks } from '@/shared/garden/looks'
import { nameKey, spelled } from '@/shared/garden/names'
import { useGardenStore, type Garden } from '@/lib/garden-store'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { CONTROL, Drawing, Field, Messages, NumberBox, saidAt, type Said } from './bits'

interface Num {
  field: SpeciesField
  label: string
  unit?: string
  help: string
}

const GROWTH: Num[] = [
  { field: 'growth', label: 'Growth', unit: 'seconds a stage', help: 'It grows through three stages, so fully grown takes three times this.' },
  { field: 'water', label: 'Water', unit: 'seconds', help: 'How long one watering lasts with nothing drinking beside it.' },
  { field: 'wilt', label: 'Wilt', unit: 'seconds', help: 'How long it stands dry before it dies.' },
]
const PLACE: Num[] = [
  { field: 'tier', label: 'Tier', unit: '1 to 11', help: 'The highest tier among the seeds brought is the garden’s tier.' },
  { field: 'difficulty', label: 'Difficulty', help: 'Breeding it costs this times the brush’s price, and a summoned seed is it less often the higher this is.' },
  { field: 'plot', label: 'Plot', unit: 'tiles', help: 'How much garden the plant asks for.' },
]
const NEIGHBOURS: Num[] = [
  { field: 'fertility', label: 'Fertility', unit: 'seconds', help: 'How long breeding takes: the mean of the two parents’.' },
  { field: 'hardiness', label: 'Hardiness', help: 'How long a pest needs to eat it: twice as much takes twice as long.' },
]

const STAGES = ['Seedling (stage 0)', 'Stage 1', 'Stage 2', 'Fully grown (stage 3)', 'Dry']

function parse(text: string | undefined): JsonObject | null {
  try {
    const o = JSON.parse(text ?? '') as Json
    return typeof o === 'object' && o !== null && !Array.isArray(o) ? o : null
  } catch {
    return null
  }
}

export function PlantForm({ id, garden, onCopy, onRemoved }: { id: string; garden: Garden; onCopy: () => void; onRemoved: () => void }) {
  const texts = useGardenStore((s) => s.texts)
  const saved = useGardenStore((s) => s.saved)
  const edit = useGardenStore((s) => s.edit)
  const path = dataPath('species', id)
  const text = texts[path] ?? ''
  const file = useMemo(() => parse(text), [text])
  const was = useMemo(() => parse(saved[path]), [saved, path])
  const names = useMemo(() => language(texts), [texts])
  const savedNames = useMemo(() => language(saved), [saved])
  const findings = garden.findings.filter((f) => f.kind === 'species' && f.id === id)
  const title = garden.nameOf(id)

  if (!file) {
    const why = garden.broken.find((b) => b.path === path)?.message ?? 'It is no JSON object.'
    return (
      <div className="p-4">
        <h2 className="font-heading text-xl">{title}</h2>
        <Messages problems={[`${path} can't be read: ${why} Mend it by hand; it is read again when you come back to this window.`]} />
      </div>
    )
  }

  const set = (field: SpeciesField, value: Json | undefined) => edit(`${title}: ${field}`, { [path]: withField(text, field, value) }, `${path}#${field}`)
  const changed = (field: SpeciesField) => JSON.stringify(file[field]) !== JSON.stringify(was?.[field])
  const known = new Set<string>([...GROWTH, ...PLACE, ...NEIGHBOURS].map((n) => n.field).concat(['mana', 'model', 'produce'] as never[]))
  const elsewhere = findings.filter((f) => !known.has(f.field))
  const number = (n: Num) => (
    <Field key={n.field} label={n.label} unit={n.unit} help={n.help} said={saidAt(findings, n.field)} changed={changed(n.field)}>
      {(a) => <NumberBox key={path} {...a} value={typeof file[n.field] === 'number' ? (file[n.field] as number) : undefined} onNumber={(v) => set(n.field, v)} />}
    </Field>
  )

  const remove = () => {
    const files: Record<string, string | null> = { [path]: null }
    const language = languagePath(id)
    if (texts[language] !== undefined && names[nameKey('species', id)] !== undefined) files[language] = withName(texts[language], id, '')
    // its pairs go with it, from the last of a file to the first so that the places still fit
    for (const p of pairEntries(texts).reverse()) {
      if (p.a !== id && p.b !== id && p.child !== id) continue
      const now = p.file in files ? files[p.file] : texts[p.file]
      files[p.file] = withPair(now ?? undefined, p.at, null)
    }
    edit(`${title}: taken out`, files)
    onRemoved()
  }

  return (
    <div className="space-y-6 p-4">
      <div>
        <div className="flex flex-wrap items-center gap-2">
          <h2 className="font-heading text-xl leading-tight">{title}</h2>
          {was === null && <Badge>new</Badge>}
          <div className="ml-auto flex gap-1">
            <Button variant="ghost" size="sm" onClick={onCopy} title="Make a new plant from this one's numbers">
              <Copy /> Copy
            </Button>
            <Button variant="ghost" size="sm" onClick={remove} title="Take this plant and its pairs out (undo brings them back; nothing is on disk until you save)">
              <Trash2 /> Take out
            </Button>
          </div>
        </div>
        <code className="text-xs text-muted-foreground">{id}</code>
        <Messages problems={elsewhere.filter((f) => f.refused).map((f) => f.message)} warnings={elsewhere.filter((f) => !f.refused).map((f) => f.message)} />
        <div className="mt-3">
          <Field label="Name" help={`The line ${nameKey('species', id)} in the language file. Empty, the plant is called ${spelled(id)}.`} changed={names[nameKey('species', id)] !== savedNames[nameKey('species', id)]}>
            {(a) => (
              <input
                {...a}
                className={CONTROL}
                value={names[nameKey('species', id)] ?? ''}
                placeholder={spelled(id)}
                onChange={(e) => edit(`${title}: name`, { [languagePath(id)]: withName(texts[languagePath(id)], id, e.target.value) }, `${path}#name`)}
              />
            )}
          </Field>
        </div>
      </div>

      <Section title="Growing">
        <div className="grid grid-cols-[repeat(auto-fit,minmax(9rem,1fr))] gap-3">{GROWTH.map(number)}</div>
      </Section>
      <Section title="Its place in the garden">
        <div className="grid grid-cols-[repeat(auto-fit,minmax(9rem,1fr))] gap-3">{PLACE.map(number)}</div>
      </Section>
      <Section title="Neighbours" note="A plant is helped by others of its kind (a bigger harvest) and by a kind it breeds with; weeds beside it drink its water. Trellis knows no other wishes.">
        <div className="grid grid-cols-[repeat(auto-fit,minmax(9rem,1fr))] gap-3">{NEIGHBOURS.map(number)}</div>
        <Pairs id={id} garden={garden} />
      </Section>
      <Section title="Harvest" note="Taken up by hand after the garden, a plant leaves one seed, or two seeds and its item once fully grown.">
        <div className="grid grid-cols-[repeat(auto-fit,minmax(9rem,1fr))] gap-3">
          {number({ field: 'mana', label: 'Mana', help: `What one plant gives in the garden. Each more of its kind beside it adds ×${garden.data.settings.harvestStep}, to ×${garden.data.settings.harvestMax}.` })}
          <Field label="Item it leaves" help="Such as minecraft:wheat. Empty: seeds alone." said={saidAt(findings, 'produce')} changed={changed('produce')}>
            {(a) => <input {...a} className={CONTROL} spellCheck={false} value={typeof file['produce'] === 'string' ? file['produce'] : ''} onChange={(e) => set('produce', e.target.value.trim() === '' ? undefined : e.target.value.trim())} />}
          </Field>
        </div>
      </Section>
      <Section title="Looks">
        <Field label="Model name" help="Where its drawings are looked for. Empty: by the plant’s ID." said={saidAt(findings, 'model')} changed={changed('model')}>
          {(a) => <input {...a} className={CONTROL} spellCheck={false} value={typeof file['model'] === 'string' ? file['model'] : ''} onChange={(e) => set('model', e.target.value.trim() === '' ? undefined : e.target.value.trim())} />}
        </Field>
        <Stages id={id} model={typeof file['model'] === 'string' ? file['model'] : ''} garden={garden} />
      </Section>
    </div>
  )
}

function Section({ title, note, children }: { title: string; note?: string; children: React.ReactNode }) {
  return (
    <section>
      <h3 className="border-b pb-1 font-heading text-base">{title}</h3>
      {note && <p className="mt-1.5 text-xs text-muted-foreground">{note}</p>}
      <div className="mt-3 space-y-3">{children}</div>
    </section>
  )
}

/** Each stage as the game would draw it now, and for one without a drawing the file that would replace the stand-in. */
function Stages({ id, model, garden }: { id: string; model: string; garden: Garden }) {
  const models = useGardenStore((s) => s.models)
  const place = garden.placeOf(id)
  return (
    <ul className="space-y-2">
      {plantFiles(id, model).map((f, k) => {
        const own = f.model !== null && models.has(f.model)
        const looks = plantLooks((m) => models.has(m), id, model, place, { stage: f.end === '_dry' ? 3 : k, dry: f.end === '_dry' })
        return (
          <li key={f.end} className="flex gap-3">
            <Drawing looks={looks} alt={STAGES[k]!} className={`size-16 shrink-0 rounded-md bg-muted ${own ? '' : 'outline-2 -outline-offset-2 outline-dashed outline-hl/70'}`} />
            <div className="min-w-0 text-sm">
              <div className="font-medium">
                {STAGES[k]} {own ? <Badge variant="secondary">drawn</Badge> : <Badge variant="outline">{f.needed ? 'stand-in' : 'browned'}</Badge>}
              </div>
              {f.model === null ? (
                <p className="text-xs text-destructive">This model name can’t be a file: small letters, digits, _ - . and / only.</p>
              ) : (
                <>
                  <code className="text-xs break-all text-muted-foreground">
                    {ASSETS}/{modelFile(f.model)}
                  </code>
                  {!f.needed && !own && <p className="text-xs text-muted-foreground">Not needed: without it a dry plant is its own drawing, browned and drooping.</p>}
                </>
              )}
            </div>
          </li>
        )
      })}
    </ul>
  )
}

/** The pairs a plant is in, as a parent or as what comes of them. */
function Pairs({ id, garden }: { id: string; garden: Garden }) {
  const texts = useGardenStore((s) => s.texts)
  const edit = useGardenStore((s) => s.edit)
  const mine = useMemo(() => pairEntries(texts).filter((p) => p.a === id || p.b === id || p.child === id), [texts, id])
  const [fresh, setFresh] = useState<{ a: string; b: string; child: string } | null>(null)
  const put = (p: PairEntry, to: { a: string; b: string; child: string } | null) => edit(to ? 'a pair changed' : 'a pair taken out', { [p.file]: withPair(texts[p.file], p.at, to) })
  const said = (p: PairEntry): Said => {
    const about = garden.findings.filter((f) => f.kind === 'pairs' && dataPath('pairs', f.id) === p.file && (f.field === `pairs.${p.at}` || f.field.startsWith(`pairs.${p.at}.`)))
    return { problems: about.filter((f) => f.refused).map((f) => f.message), warnings: about.filter((f) => !f.refused).map((f) => f.message) }
  }
  return (
    <div>
      <div className="flex items-center gap-2">
        <h4 className="text-sm font-medium">Breeding</h4>
        {!fresh && (
          <Button variant="ghost" size="xs" onClick={() => setFresh({ a: id, b: '', child: '' })}>
            <Plus /> Add a pair
          </Button>
        )}
      </div>
      {mine.length === 0 && !fresh && <p className="text-xs text-muted-foreground">It breeds with nothing, and nothing breeds into it.</p>}
      <ul className="mt-1 space-y-2">
        {mine.map((p) => {
          const s = said(p)
          return (
            <li key={`${p.file}#${p.at}`}>
              <PairRow pair={p} garden={garden} onChange={(to) => put(p, to)} onRemove={() => put(p, null)} />
              <Messages problems={s.problems} warnings={s.warnings} />
            </li>
          )
        })}
        {fresh && (
          <li>
            <PairRow
              pair={fresh}
              garden={garden}
              onRemove={() => setFresh(null)}
              onChange={(to) => {
                if (!to.a || !to.b || !to.child) return setFresh(to)
                const file = pairsFile(texts, id.slice(0, id.indexOf(':')))
                edit('a pair added', { [file]: withPair(texts[file], 'new', to) })
                setFresh(null)
              }}
            />
            <p className="mt-1 text-xs text-muted-foreground">It is added once all three are chosen.</p>
          </li>
        )}
      </ul>
    </div>
  )
}

function PairRow({ pair, garden, onChange, onRemove }: { pair: { a: string; b: string; child: string }; garden: Garden; onChange: (p: { a: string; b: string; child: string }) => void; onRemove: () => void }) {
  const { a, b, child } = pair
  const pick = (value: string, label: string, put: (v: string) => void) => <SpeciesSelect value={value} garden={garden} label={label} onChange={put} />
  return (
    <div className="flex items-center gap-1.5 text-sm">
      {pick(a, 'One parent', (v) => onChange({ a: v, b, child }))}
      <span aria-hidden>×</span>
      {pick(b, 'The other parent', (v) => onChange({ a, b: v, child }))}
      <span aria-hidden>→</span>
      {pick(child, 'What comes of them', (v) => onChange({ a, b, child: v }))}
      <Button variant="ghost" size="icon-xs" onClick={onRemove} title="Take this pair out" aria-label="Take this pair out">
        <Trash2 />
      </Button>
    </div>
  )
}

export function SpeciesSelect({ value, garden, label, onChange, className }: { value: string; garden: Garden; label: string; onChange: (id: string) => void; className?: string }) {
  const all = [...garden.data.species.keys()].sort((a, b) => garden.nameOf(a).localeCompare(garden.nameOf(b)))
  return (
    <select aria-label={label} title={value || label} className={`${CONTROL} ${className ?? ''}`} value={value} onChange={(e) => onChange(e.target.value)}>
      {value === '' && <option value="">choose…</option>}
      {value !== '' && !garden.data.species.has(value) && <option value={value}>{value} (not loaded)</option>}
      {all.map((s) => (
        <option key={s} value={s}>
          {garden.nameOf(s)}
        </option>
      ))}
    </select>
  )
}
