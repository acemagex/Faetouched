// One plant: what it is called, how each stage looks, its traits, what its neighbours do, what a harvest leaves. The traits'
// fields come from the mod's schema; what a number does in the garden is worked out beside it with the garden's own rules.
import type { ReactNode } from 'react'
import { ArrowRight, Copy, Plus, Trash2 } from 'lucide-react'
import { ChoiceInput, Field, goTo, IconButton, NumberInput, TextInput, type Suggestion } from '@/components/editor/controls'
import { Fields, FormProvider, type PlaceProps } from '@/components/editor/form'
import { isObject, samePath, toPointer, type Json, type Path } from '@/components/editor/pointer'
import { locate, type Problem } from '@/components/editor/schema'
import { ProblemList } from '@/components/editor/problem-list'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { refKey, usePack } from '@/lib/data'
import { copyToClipboard } from '@/lib/jump'
import { cn } from '@/lib/utils'
import { ART } from './art'
import { LookPicture, lookOf, useDesk, usePicture } from './desk'
import { isExample } from './examples'
import { addPair, edited, idOf, PACK, pairsOf, removePairs, removePlant, setName, shownName, speciesFile, type PairAt } from './garden'
import { modelFile, nameKey, ownModel, spelled, STAGES } from './looks'
import { round } from './plot'
import { SPECIES_SCHEMA } from './problems'
import { brushPrice, groupMultiplier, pollTicks, TPS, type Species } from './rules'

const at = (all: readonly Problem[], path: Path) => all.filter((p) => samePath(p.path, path))

function Section({ title, children, about }: { title: string; children: ReactNode; about?: ReactNode }) {
  return (
    <section className="rounded-xl border bg-card p-4">
      <h2 className="font-heading text-base font-semibold">{title}</h2>
      {about && <p className="mt-0.5 mb-3 text-sm text-muted-foreground">{about}</p>}
      <div className={cn(!about && 'mt-3')}>{children}</div>
    </section>
  )
}

export function PlantForm({ name }: { name: string }) {
  const { garden, checked, change, open, words } = useDesk()
  const value = garden.species[name]
  const id = idOf(PACK, name)
  const shown = shownName(PACK, garden, name)
  const nameAt: Path = ['names', name]
  const typed = garden.names[name]
  const strike = () => {
    change((g) => removePlant(PACK, g, name), `Take out ${shown}`)
    open(undefined)
  }
  const pairs = pairsOf(garden).filter((p) => p.parents.includes(id) || p.child === id).length
  const mine = (p: Problem) => ['species', 'names'].includes(String(p.path[0])) && p.path[1] === name
  return (
    <div className="space-y-4">
      <header className="flex items-start gap-3">
        <span className="size-16 shrink-0 rounded-lg border bg-card">
          <LookPicture look={lookOf(useDesk(), name, 3)} />
        </span>
        <div className="min-w-0 flex-1">
          <h1 className="flex flex-wrap items-center gap-2 font-heading text-xl font-semibold">
            {shown}
            {isExample(name) && <Badge variant="outline">example</Badge>}
          </h1>
          <p className="truncate font-mono text-xs text-muted-foreground" title={speciesFile(PACK, name)}>
            {id}
          </p>
        </div>
        <Button size="sm" variant="destructive" title={`Its file goes when you save, and ${pairs === 0 ? 'it is in no pair' : `so ${pairs === 1 ? 'does the pair' : `do the ${pairs} pairs`} it is in`}. Undo brings it back.`} onClick={strike}>
          <Trash2 />
          Take out
        </Button>
      </header>
      <ProblemList tone="note" title="Worth a look" problems={checked.notes.filter(mine).map((p) => ({ ...p, path: [] }))} onGo={() => goTo(nameAt)} />
      <Section title="Name">
        <Field path={nameAt} label="What players read" problems={at(checked.problems, nameAt)} help={`On its seeds and in the garden. Left empty, it is called ${spelled(id)}, from its file's name. Trellis has one name for a plant, none for its stages.`}>
          {(tied) => <TextInput {...tied} value={typeof typed === 'string' ? typed : undefined} placeholder={spelled(id)} onChange={(v) => change((g) => setName(g, name, typeof v === 'string' ? v : ''), 'Name', `${toPointer(nameAt)}`)} />}
        </Field>
        <p className="mt-1 font-mono text-[11px] text-muted-foreground">{nameKey(id)}</p>
      </Section>
      <Looks name={name} value={value} />
      <Traits name={name} value={value} />
      <Neighbours name={name} />
      <Leaves name={name} value={value} />
      <p className="px-1 text-xs text-muted-foreground">Saved in {speciesFile(PACK, name)}. {words.plant(id)} in a running game: <code>/reload</code> reads its traits and pairs again, F3+T its name and art.</p>
    </div>
  )
}

// ---- looks -----------------------------------------------------------------------------------------------------------

function Looks({ name, value }: { name: string; value: Json }) {
  const desk = useDesk()
  const id = idOf(PACK, name)
  const model = isObject(value) && typeof value.model === 'string' ? value.model : ''
  const files = STAGES.map((stage) => ({ stage, own: ownModel('plant', id, model, `_${stage}`) }))
  const missing = files.filter((f) => f.own === null || !(f.own in desk.models))
  const dry = ownModel('plant', id, model, '_dry')
  const others = Object.keys(desk.garden.species).filter((n) => {
    const v = desk.garden.species[n]
    return n !== name && isObject(v) && model !== '' && v.model === model
  })
  return (
    <Section title="Looks" about="A plant grows through four stages. A stage with no art of its own yet is drawn with a stand-in of Trellis's, here as in the game.">
      <div className="grid grid-cols-5 gap-2">
        {STAGES.map((stage) => (
          <StagePicture key={stage} name={name} stage={stage} label={stage === 3 ? 'Stage 4, fully grown' : `Stage ${stage + 1}`} />
        ))}
        <StagePicture name={name} stage={3} dry label="Dry" />
      </div>
      <div className="mt-3">
        <Traits name={name} value={value} only={['model']} />
      </div>
      {others.length > 0 && <p className="mt-2 text-xs text-muted-foreground">Shares its art with {others.map((n) => shownName(PACK, desk.garden, n)).join(', ')}.</p>}
      {missing.length > 0 && model !== '' && (
        <div className="mt-3 rounded-lg border border-dashed p-3 text-sm">
          <h3 className="font-medium">{missing.length === STAGES.length ? 'No art yet.' : `${missing.length} of 4 stages ${missing.length === 1 ? 'has' : 'have'} no art yet.`} It belongs here:</h3>
          <ul className="mt-1.5 space-y-0.5">
            {missing.map(({ stage, own }) => own && <PathLine key={stage} what={`Stage ${stage + 1}`} path={fileOf(own)} />)}
            {dry && !(dry in desk.models) && <PathLine what="Dry" path={fileOf(dry)} note="if you like: without it, the plant is drawn browned and drooping" />}
          </ul>
          <p className="mt-2 text-xs text-muted-foreground">
            These are block models, as Blockbench exports them; their textures go under <code>{ART}{PACK.ns}/textures/</code>, where the model says. The round arrow at the top reads the files again and shows new art.
          </p>
        </div>
      )}
    </Section>
  )
}
/** From the repository's root. */
const fileOf = (model: string) => ART + modelFile(model).slice('assets/'.length)

function StagePicture({ name, stage, dry = false, label }: { name: string; stage: number; dry?: boolean; label: string }) {
  const look = lookOf(useDesk(), name, stage, dry)
  const shown = usePicture(look)
  return (
    <figure className="min-w-0 text-center">
      <div className={cn('mx-auto aspect-square max-w-28 rounded-lg border bg-background/60', look.standIn && 'border-dashed border-muted-foreground/60')}>
        <LookPicture look={look} alt={`${label}${look.standIn ? ', a stand-in' : ''}`} />
      </div>
      <figcaption className="mt-1 text-xs">
        {label}
        <span className="block text-muted-foreground">{look.standIn ? 'stand-in' : dry && look.withered ? 'browned' : 'own art'}</span>
        {!look.standIn && shown?.notes.map((n) => <span key={n} className="block text-left break-words text-destructive">{n}</span>)}
      </figcaption>
    </figure>
  )
}

function PathLine({ what, path, note }: { what: string; path: string; note?: string }) {
  return (
    <li className="flex flex-wrap items-center gap-x-2">
      <span className="w-12 shrink-0 text-xs text-muted-foreground">{what}</span>
      <IconButton label={`Copy the path: ${what}`} className="size-5" onClick={() => copyToClipboard(path)}>
        <Copy />
      </IconButton>
      <code className="min-w-0 flex-1 basis-64 font-mono text-xs break-all">{path}</code>
      {note && <span className="basis-full pl-21 text-xs text-muted-foreground">({note})</span>}
    </li>
  )
}

// ---- traits ------------------------------------------------------------------------------------------------------------

const LABELS: Record<string, string> = {
  tier: 'Tier', difficulty: 'Difficulty', plot: 'Room it needs', water: 'Water lasts', growth: 'One stage takes', hardiness: 'Hardiness', fertility: 'Crossbreeding takes', mana: 'Mana', wilt: 'Lives on when dry',
  model: 'Name of its art', produce: 'Item it leaves',
}
const UNITS: Record<string, string> = { plot: 'tiles', water: 'seconds', growth: 'seconds', fertility: 'seconds', wilt: 'seconds', mana: 'mana' }

function Traits({ name, value, only }: { name: string; value: Json; only?: readonly string[] }) {
  const { schemas, checked, change, items } = useDesk()
  const pack = usePack()
  const { settings } = checked.data
  const here: Path = ['species', name]
  const n = (key: string) => (isObject(value) && typeof value[key] === 'number' ? value[key] : 0)
  const HELP: Record<string, () => string> = {
    tier: () => 'From 1 to 11. A garden is as high as the highest seed brought to it.',
    difficulty: () => `A try at breeding this plant costs ${round(n('difficulty') * settings.prices.brushPerDifficulty)} mana. The harder a plant, the rarer a summons brings its seed.`,
    plot: () => 'Shown to players, and kept free where gardens are made. No rule counts it.',
    water: () => 'From full to dry, with no weed beside it.',
    growth: () => `Three of them to fully grown: ${round(n('growth') * 3)} seconds, longer when it stands dry. Watering it before it is thirsty saves ${settings.waterBoost} seconds each time, unless it was bred in that garden.`,
    wilt: () => 'Then it dies.',
    hardiness: () => `A pest of strength 1 eats for ${round(settings.eatSeconds * n('hardiness'))} seconds until it is gone, half as long while it crossbreeds.`,
    fertility: () => 'Two parents take the mean of both their times.',
    model: () => 'Its model files are called after this. Plants with one name share their art.',
    produce: () => 'What a fully grown plant leaves beside its seeds when it is broken by hand after the garden. Left out: seeds alone.',
    mana: () => 'For one plant, harvested in the garden.',
  }
  const suggestions = (): readonly Suggestion[] => [...items].map((v) => ({ value: v, name: pack.names[refKey({ kind: 'item', id: v })] }))
  const draw = ({ path, value: v, label }: PlaceProps) => {
    const key = String(path.at(-1))
    if (!(key in UNITS) || typeof v === 'object') return undefined
    return (
      <Field path={path} label={label} help={HELP[key]?.()} problems={at(checked.problems, path)} required={v === undefined}>
        {(tied) => <NumberInput {...tied} value={v} unit={UNITS[key]} onChange={(next) => change((g) => edited(g, path, next), LABELS[key], toPointer(path))} />}
      </Field>
    )
  }
  const fields = (
    <FormProvider
      files={schemas}
      problems={checked.problems}
      onChange={(path, next, what) => change((g) => edited(g, path, next), what, toPointer(path))}
      label={(_, key) => LABELS[key]}
      help={(path) => HELP[String(path.at(-1))]?.()}
      suggest={(path) => (path.at(-1) === 'produce' ? suggestions() : undefined)}
      draw={draw}
    >
      <Fields path={here} from={[locate(schemas, SPECIES_SCHEMA)]} value={value} only={only} except={only ? undefined : ['model', 'mana', 'produce']} />
    </FormProvider>
  )
  if (only) return fields
  return (
    <Section title="Traits">
      {at(checked.problems, here).length > 0 && <ProblemList className="mb-3" problems={at(checked.problems, here)} />}
      <div className="[&>div]:grid [&>div]:grid-cols-1 [&>div]:gap-x-5 [&>div]:gap-y-4 [&>div]:space-y-0 @lg/form:[&>div]:grid-cols-2">{fields}</div>
    </Section>
  )
}

// ---- neighbours --------------------------------------------------------------------------------------------------------

function Neighbours({ name }: { name: string }) {
  const { garden, checked, change, words } = useDesk()
  const id = idOf(PACK, name)
  const all = pairsOf(garden)
  const known = new Set(Object.keys(garden.species).map((n) => idOf(PACK, n)))
  const breeds = all.filter((p) => p.parents.includes(id))
  const from = all.filter((p) => p.child === id && !p.parents.includes(id))
  // a pair that names no plant of the garden would show nowhere
  const lost = all.filter((p) => ![...p.parents, p.child].some((x) => known.has(x)))
  const free = Object.keys(garden.species)
    .map((n) => idOf(PACK, n))
    .find((other) => other !== id && !breeds.some((p) => p.parents.includes(other)))
  const files = Object.keys(garden.pairs)
  const fileProblems = checked.problems.filter((p) => p.path[0] === 'pairs' && p.path.length <= 3)
  const kind = checked.data.species.get(id)
  return (
    <Section title="Neighbours" about="Trellis's plants have no likes or dislikes of their own. What stands on the four tiles beside a plant matters in these ways, and no other.">
      {fileProblems.length > 0 && <ProblemList className="mb-3" problems={fileProblems} />}
      <h3 className="text-sm font-medium">{words.plant(id)} breeds</h3>
      <p className="text-xs text-muted-foreground">Fully grown beside the other parent, for mana. It gives one seed of the child; both parents stay.</p>
      <ul className="mt-2 space-y-2">
        {breeds.map((p) => (
          <PairRow key={`${p.file} ${p.index}`} pair={p} />
        ))}
      </ul>
      {breeds.length === 0 && <p className="mt-1 text-sm text-muted-foreground">With no plant yet.</p>}
      <Button size="xs" variant="outline" className="mt-2" disabled={free === undefined} onClick={() => change((g) => addPair(g, id, free!, ''), 'Add a pair')}>
        <Plus />
        Add a pair
      </Button>
      <h3 className="mt-4 text-sm font-medium">{words.plant(id)} comes from</h3>
      {from.length === 0 && <p className="mt-1 text-sm text-muted-foreground">No pair gives it.</p>}
      <ul className="mt-2 space-y-2">
        {from.map((p) => (
          <PairRow key={`${p.file} ${p.index}`} pair={p} />
        ))}
      </ul>
      {lost.length > 0 && (
        <>
          <h3 className="mt-4 text-sm font-medium">Pairs with no plant of the garden</h3>
          <ul className="mt-2 space-y-2">
            {lost.map((p) => (
              <PairRow key={`${p.file} ${p.index}`} pair={p} />
            ))}
          </ul>
        </>
      )}
      {files.length > 1 && <p className="mt-2 text-xs text-muted-foreground">Pairs stand in {files.length} files; the game reads them as one table. A new pair goes into {files[0]}.json.</p>}
      {kind && <Beside kind={kind} />}
    </Section>
  )
}

/** What the other kinds of neighbour do to this plant, in its own numbers. */
function Beside({ kind }: { kind: Species }) {
  const { checked, words } = useDesk()
  const { settings, weeds, pests } = checked.data
  const by = (n: number) => groupMultiplier(settings, n)
  const most = Math.ceil((settings.harvestMax - 1) / settings.harvestStep) + 1
  return (
    <>
      <h3 className="mt-4 text-sm font-medium">Besides</h3>
      <dl className="mt-1 space-y-1.5 text-sm [&_dd]:text-muted-foreground">
        <div>
          <dt>Its own kind helps</dt>
          <dd>
            Fully grown plants of one kind, joined side by side, are harvested as one
            {by(2) > 1 ? `: two give ${round(by(2))} times the mana each, three ${round(by(3))} times${most > 3 ? `, and ${most} or more ${round(settings.harvestMax)} times` : ''}` : ', but the garden\'s settings give no more mana for it'}.
          </dd>
        </div>
        <div>
          <dt>A weed hinders</dt>
          <dd>It drinks along: {[...weeds.values()].map((w) => `beside ${words.weed(w.id)} its water lasts ${round(kind.water / (1 + w.damage))} s`).join(', ')}, in place of {round(kind.water)} s.</dd>
        </div>
        <div>
          <dt>A pest hinders</dt>
          <dd>It eats the plant: {[...pests.values()].map((p) => `${words.pest(p.id)} in ${round((settings.eatSeconds * kind.hardiness) / p.strength)} s`).join(', ')}.</dd>
        </div>
      </dl>
    </>
  )
}

function PairRow({ pair }: { pair: PairAt }) {
  const { garden, checked, change, words } = useDesk()
  const here: Path = ['pairs', pair.file, 'pairs', pair.index]
  const choices = Object.keys(garden.species)
    .map((n) => ({ value: idOf(PACK, n) as Json, label: shownName(PACK, garden, n) }))
    .toSorted((a, b) => a.label.localeCompare(b.label))
  const spot = (path: Path, value: string, label: string) => (
    <Field path={path} label={label} problems={at(checked.problems, path)} className="min-w-28 flex-1 [&>div:first-child]:sr-only">
      {(tied) => <ChoiceInput {...tied} clearable={false} value={value === '' ? undefined : value} placeholder="choose a plant" choices={choices} onChange={(v) => change((g) => edited(g, path, v), label)} />}
    </Field>
  )
  const { data } = checked
  const [a, b] = pair.parents
  const sound = [a, b, pair.child].every((x) => data.species.has(x))
  const notes = at(checked.notes, [...here, 'child'])
  return (
    <li className="rounded-lg border bg-background/50 p-2">
      <div className="flex flex-wrap items-start gap-1.5">
        {spot([...here, 'parents', 0], a, 'One parent')}
        <Plus className="mt-2 size-4 shrink-0 text-muted-foreground" aria-hidden />
        {spot([...here, 'parents', 1], b, 'Other parent')}
        <ArrowRight className="mt-2 size-4 shrink-0 text-muted-foreground" aria-hidden />
        {spot([...here, 'child'], pair.child, 'Child')}
        <IconButton label={`Take out the pair of ${words.plant(a)} and ${words.plant(b)}`} className="mt-1" onClick={() => change((g) => removePairs(g, (p) => p.file === pair.file && p.index === pair.index), 'Take out a pair')}>
          <Trash2 />
        </IconButton>
      </div>
      {sound && (
        <p className="mt-1 text-xs text-muted-foreground">
          {round(brushPrice(data, pair.child))} mana, {round(pollTicks(data, a, b) / TPS)} seconds.
        </p>
      )}
      {at(checked.problems, here).map((p) => (
        <p key={p.message} className="mt-1 text-xs text-destructive">
          {p.message}
        </p>
      ))}
      {notes.map((p) => (
        <p key={p.message} className="mt-1 text-xs">
          {p.message}
        </p>
      ))}
    </li>
  )
}

// ---- harvest -----------------------------------------------------------------------------------------------------------

function Leaves({ name, value }: { name: string; value: Json }) {
  const { checked, words } = useDesk()
  const kind = checked.data.species.get(idOf(PACK, name))
  const { settings } = checked.data
  const produce = isObject(value) && typeof value.produce === 'string' ? value.produce : ''
  return (
    <Section title="What a harvest leaves">
      <Traits name={name} value={value} only={['mana']} />
      {kind && (
        <table className="mt-2 text-sm tabular-nums">
          <caption className="sr-only">Mana by how many are harvested together</caption>
          <tbody>
            <tr className="text-xs text-muted-foreground">
              <th className="pr-4 text-left font-normal">Harvested together</th>
              {[1, 2, 3, 5, 9].map((n) => (
                <td key={n} className="px-2 text-right">
                  {n}
                </td>
              ))}
            </tr>
            <tr>
              <th className="pr-4 text-left text-xs font-normal text-muted-foreground">Mana in all</th>
              {[1, 2, 3, 5, 9].map((n) => (
                <td key={n} className="px-2 text-right">
                  {round(n * kind.mana * groupMultiplier(settings, n))}
                </td>
              ))}
            </tr>
          </tbody>
        </table>
      )}
      <div className="mt-4">
        <Traits name={name} value={value} only={['produce']} />
      </div>
      <p className="mt-3 text-sm">
        By hand, after the garden: fully grown, two seeds of {words.plant(idOf(PACK, name))}
        {produce && ` and one ${produce}`}; younger, one seed.
      </p>
    </Section>
  )
}
