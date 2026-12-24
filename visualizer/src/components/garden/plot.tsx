// The growth preview: plants set on a small plot, a slider through time, and beside it why each plant does as it does.
// Everything shown is read from src/shared/garden/preview.ts, which plays the plot with Trellis's rules.
import { useDeferredValue, useEffect, useMemo, useState } from 'react'
import { Bug, CircleDashed, Eraser, Eye, Heart, Pause, Play, RotateCcw, Sprout, Trees } from 'lucide-react'
import { cn } from '@/lib/utils'
import { examplePlan, leftBehind, longEnough, preview, reasons, said, type Moment, type Plan, type PlanTile, type Preview } from '@/shared/garden/preview'
import { secs } from '@/shared/garden/session'
import { TPS } from '@/shared/garden/defs'
import { modelFile, ownModel, plantLooks, weedLook } from '@/shared/garden/looks'
import { ASSETS } from '@/shared/garden/files'
import { useGardenStore, type Garden } from '@/lib/garden-store'
import { Button } from '@/components/ui/button'
import { Switch } from '@/components/ui/switch'
import { CONTROL, Drawing } from './bits'
import { SpeciesSelect } from './plant-form'

type Tool = 'look' | 'plant' | 'weed' | 'ring' | 'pest' | 'breed' | 'erase'
const TOOLS: { key: Tool; label: string; icon: typeof Eye; hint: string }[] = [
  { key: 'look', label: 'Look', icon: Eye, hint: 'Click a plant to see what helps and hinders it.' },
  { key: 'plant', label: 'Plant', icon: Sprout, hint: 'Click a tile to set the chosen plant there. The outer ring takes none.' },
  { key: 'weed', label: 'Weed', icon: Trees, hint: 'Click a tile to set a weed there, or to take it away.' },
  { key: 'ring', label: 'Fairy ring', icon: CircleDashed, hint: 'Click a tile to make its soil a fairy ring, or plain again.' },
  { key: 'pest', label: 'Pest', icon: Bug, hint: 'Click a plant to set a pest eating it from the start, or to chase it off.' },
  { key: 'breed', label: 'Breed', icon: Heart, hint: 'Click a plant, then its neighbour: the brush is used once both are grown and the mana is there. The same two again: not any more.' },
  { key: 'erase', label: 'Clear', icon: Eraser, hint: 'Click a tile to empty it.' },
]

const HOW = { helps: 'Helps', hinders: 'Hinders', could: 'Could be' } as const
const HOW_COLOUR = { helps: 'text-emerald-700 dark:text-emerald-400', hinders: 'text-destructive', could: 'text-muted-foreground' } as const
const STROKE = { helps: 'oklch(0.65 0.16 150)', hinders: 'oklch(0.6 0.2 27)', could: 'oklch(0.65 0.03 160)' } as const

const beside = (a: [number, number], b: [number, number]) => Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) === 1
const same = (a: [number, number], b: [number, number]) => a[0] === b[0] && a[1] === b[1]
const clock = (s: number) => `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, '0')}`

export function Plot({ id, garden }: { id: string; garden: Garden }) {
  const [plan, setPlan] = useState<Plan>(() => examplePlan(garden.data, id))
  const [tool, setTool] = useState<Tool>('look')
  const [species, setSpecies] = useState(id)
  const [grown, setGrown] = useState(0)
  const [bred, setBred] = useState(false)
  const [weed, setWeed] = useState(() => [...garden.data.weeds.keys()][0] ?? '')
  const [pest, setPest] = useState(() => [...garden.data.pests.keys()][0] ?? '')
  const [first, setFirst] = useState<[number, number] | null>(null)
  const [second, setSecond] = useState(0)
  const [tile, setTile] = useState<number | null>(2 * 7 + 3)
  const [playing, setPlaying] = useState(false)

  // the numbers being typed come first; the plot follows a moment later
  const data = useDeferredValue(garden.data)
  const played = useMemo<Preview | string>(() => {
    try {
      return preview(data, plan)
    } catch (e) {
      return e instanceof Error ? e.message : String(e)
    }
  }, [data, plan])

  const last = typeof played === 'string' ? 0 : played.moments.length - 1
  const at = Math.min(second, last)
  useEffect(() => {
    if (!playing) return
    const t = setInterval(() => {
      setSecond((s) => {
        const next = Math.min(s, last) + 1
        if (next >= last) setPlaying(false)
        return Math.min(next, last)
      })
    }, 80)
    return () => clearInterval(t)
  }, [playing, last])

  const change = (p: Partial<Plan>, fit = true) => {
    const next = { ...plan, ...p }
    setPlan(fit ? { ...next, seconds: longEnough(garden.data, next) } : next)
  }
  const edge = (x: number, z: number) => x === 0 || z === 0 || x === plan.size - 1 || z === plan.size - 1

  const click = (x: number, z: number) => {
    setTile(z * plan.size + x)
    const here = plan.tiles.find((t) => t.x === x && t.z === z)
    const put = (t: PlanTile | null, breed = plan.breed) => {
      const tiles = plan.tiles.filter((o) => o !== here)
      if (t && (t.plant || t.weed || t.ring)) tiles.push(t)
      change({ tiles, breed })
    }
    const apart = plan.breed.filter((b) => !same(b.a, [x, z]) && !same(b.b, [x, z]))
    const base: PlanTile = here ?? { x, z }
    switch (tool) {
      case 'look':
        return
      case 'plant':
        if (!edge(x, z) && garden.data.species.has(species)) put({ x, z, ring: base.ring, pest: base.pest, plant: { species, ...(grown ? { grown } : {}), ...(bred ? { bred } : {}) } })
        return
      case 'weed':
        return put(base.weed === weed ? { x, z, ring: base.ring } : { x, z, ring: base.ring, weed }, apart)
      case 'ring':
        return put({ ...base, ring: !base.ring })
      case 'pest':
        if (base.plant) put({ ...base, pest: base.pest === pest ? undefined : pest })
        return
      case 'erase':
        return put(null, apart)
      case 'breed': {
        const now: [number, number] = [x, z]
        if (!base.plant) return setFirst(null)
        if (!first || !beside(first, now)) return setFirst(now)
        const pair = plan.breed.find((b) => (same(b.a, first) && same(b.b, now)) || (same(b.a, now) && same(b.b, first)))
        setFirst(null)
        return change({ breed: pair ? plan.breed.filter((b) => b !== pair) : [...plan.breed, { a: first, b: now }] })
      }
    }
  }

  const tiers = [...garden.data.tiers.keys()].sort((a, b) => a - b)
  return (
    <div className="space-y-4 p-4">
      <div className="flex flex-wrap items-center gap-2">
        <h2 className="font-heading text-xl leading-tight">Growth preview</h2>
        <div className="ml-auto flex gap-1">
          <Button variant="ghost" size="sm" onClick={() => (setPlan(examplePlan(garden.data, id)), setSecond(0))} title="Set the plot out for this plant again">
            <RotateCcw /> Example plot
          </Button>
          <Button variant="ghost" size="sm" onClick={() => change({ tiles: [], breed: [] })}>
            <Eraser /> Empty plot
          </Button>
        </div>
      </div>

      <div className="flex flex-wrap gap-1" role="group" aria-label="What a click on the plot does">
        {TOOLS.map((t) => (
          <Button key={t.key} size="sm" variant={tool === t.key ? 'default' : 'outline'} aria-pressed={tool === t.key} onClick={() => (setTool(t.key), setFirst(null))}>
            <t.icon /> {t.label}
          </Button>
        ))}
      </div>
      <div className="flex min-h-8 flex-wrap items-center gap-2 text-sm">
        {tool === 'plant' && (
          <>
            <SpeciesSelect value={species} garden={garden} label="The plant to set" onChange={setSpecies} className="w-44!" />
            <select aria-label="How far grown" className={cn(CONTROL, 'w-32')} value={grown} onChange={(e) => setGrown(Number(e.target.value))}>
              <option value={0}>as a seed</option>
              <option value={0.5}>half grown</option>
              <option value={1}>fully grown</option>
            </select>
            <label className="flex items-center gap-1.5" title="Bred in this garden: grown to the end it wins, and the can does not hurry it">
              <Switch size="sm" checked={bred} onCheckedChange={setBred} /> bred here
            </label>
          </>
        )}
        {tool === 'weed' && <TypeSelect value={weed} ids={[...garden.data.weeds.keys()]} garden={garden} label="The weed to set" onChange={setWeed} />}
        {tool === 'pest' && <TypeSelect value={pest} ids={[...garden.data.pests.keys()]} garden={garden} label="The pest to set" onChange={setPest} />}
        <span className="text-xs text-muted-foreground">{tool === 'breed' && first ? 'Now the plant beside it.' : TOOLS.find((t) => t.key === tool)!.hint}</span>
      </div>

      {typeof played === 'string' ? (
        <p className="text-sm text-destructive">The plot can’t be played: {played}.</p>
      ) : (
        <>
          <Board plan={plan} moment={played.moments[at]!} garden={{ ...garden, data }} tile={tile} first={first} edge={edge} onTile={click} />
          <div>
            <div className="flex items-center gap-2">
              <Button size="icon-sm" variant="outline" aria-label={playing ? 'Pause' : 'Play'} title={playing ? 'Pause' : 'Play'} onClick={() => (at >= last && !playing && setSecond(0), setPlaying(!playing))}>
                {playing ? <Pause /> : <Play />}
              </Button>
              <input type="range" aria-label="Time in the garden" aria-valuetext={`${at} seconds`} className="min-w-0 flex-1 accent-(--hl)" min={0} max={last} value={at} onChange={(e) => (setPlaying(false), setSecond(Number(e.target.value)))} />
              <output className="w-24 text-right text-sm tabular-nums">
                {clock(at)} / {clock(last)}
              </output>
            </div>
            <div className="mt-2 flex flex-wrap items-center gap-x-4 gap-y-2 text-sm">
              <label className="flex items-center gap-1.5" title="The can goes to the driest plant when it is nearly dry, while it has a charge">
                <Switch size="sm" checked={plan.watered} onCheckedChange={(watered) => change({ watered }, false)} /> watered
              </label>
              <label className="flex items-center gap-1.5" title="Weeds also come up on their own, as often as the tier says">
                <Switch size="sm" checked={plan.wild} onCheckedChange={(wild) => change({ wild }, false)} /> wild weeds
              </label>
              <label className="flex items-center gap-1.5">
                Tier
                <select className={cn(CONTROL, 'w-16')} value={plan.tier} onChange={(e) => change({ tier: Number(e.target.value) }, false)}>
                  {tiers.map((t) => (
                    <option key={t}>{t}</option>
                  ))}
                </select>
              </label>
              <span className="text-muted-foreground">
                Mana {played.moments[at]!.frame.mana}, can {played.moments[at]!.frame.charges[1]?.[0] ?? 0} of {played.moments[at]!.frame.charges[1]?.[1] ?? 0}
              </span>
            </div>
          </div>
          <Why plan={plan} moment={played.moments[at]!} garden={{ ...garden, data }} tile={tile} />
          <End plan={plan} played={played} garden={{ ...garden, data }} at={at} onSecond={(s) => (setPlaying(false), setSecond(s))} />
          <p className="text-xs text-muted-foreground">Not shown: how pests walk about, and the tools a player would use on weeds and pests. A pest set here eats where it is put.</p>
        </>
      )}
    </div>
  )
}

function TypeSelect({ value, ids, garden, label, onChange }: { value: string; ids: string[]; garden: Garden; label: string; onChange: (id: string) => void }) {
  return (
    <select aria-label={label} className={cn(CONTROL, 'w-44')} value={value} onChange={(e) => onChange(e.target.value)}>
      {ids.map((i) => (
        <option key={i} value={i}>
          {garden.typeName(i)}
        </option>
      ))}
    </select>
  )
}

function Board({ plan, moment, garden, tile, first, edge, onTile }: { plan: Plan; moment: Moment; garden: Garden; tile: number | null; first: [number, number] | null; edge: (x: number, z: number) => boolean; onTile: (x: number, z: number) => void }) {
  const models = useGardenStore((s) => s.models)
  const has = (m: string) => models.has(m)
  const { size } = plan
  const { data } = garden
  const plants = new Map(moment.frame.plants.map((p) => [p.at[1] * size + p.at[0], p]))
  const weeds = new Map(moment.frame.weeds.map((w) => [w.at[1] * size + w.at[0], w]))
  const eaten = new Map(moment.frame.pests.filter((p) => !p.gone && p.eating).map((p) => [p.eating![1] * size + p.eating![0], p]))
  const rings = new Set(plan.tiles.filter((t) => t.ring).map((t) => t.z * size + t.x))
  const why = tile === null ? [] : reasons(data, plan, moment, tile, garden.nameOf, garden.typeName).filter((r) => r.from !== null)
  const middle = (i: number) => ({ x: (i % size) + 0.5, y: Math.floor(i / size) + 0.5 })
  return (
    <div className="relative mx-auto w-full max-w-[34rem]">
      <div className="grid gap-px overflow-hidden rounded-lg border bg-border" style={{ gridTemplateColumns: `repeat(${size}, minmax(0, 1fr))` }}>
        {Array.from({ length: size * size }, (_, i) => {
          const x = i % size
          const z = Math.floor(i / size)
          const p = plants.get(i)
          const w = weeds.get(i)
          const pest = eaten.get(i)
          const s = p && data.species.get(p.species)
          const looks = s && p ? plantLooks(has, s.id, s.model, garden.placeOf(s.id), { stage: p.stage, dry: p.dry }) : w ? [weedLook(has, w.type, data.weeds.get(w.type)?.model ?? '', garden.weedPlace(w.type), w.health)] : null
          const words = [
            s && p ? `${garden.nameOf(s.id)}, stage ${p.stage}${p.dry ? ', dry' : ''}${p.pollinating ? ', being bred' : ''}${p.group > 0 ? ', ready to harvest' : ''}` : '',
            w ? garden.typeName(w.type) : '',
            pest ? `${garden.typeName(pest.type)} eating` : '',
            rings.has(i) ? 'fairy ring' : '',
          ].filter(Boolean)
          return (
            <button
              key={i}
              type="button"
              data-tile={`${x},${z}`}
              onClick={() => onTile(x, z)}
              aria-pressed={tile === i}
              aria-label={`Column ${x + 1}, row ${z + 1}: ${words.join('; ') || (edge(x, z) ? 'edge' : 'empty')}`}
              title={words.join('\n') || (edge(x, z) ? 'The edge: weeds grow here, plants don’t' : 'Empty soil')}
              className={cn(
                'relative aspect-square outline-none focus-visible:ring-3 focus-visible:ring-ring focus-visible:ring-inset',
                edge(x, z) ? 'bg-[#86915a] dark:bg-[#3c4630]' : 'bg-[#a07c58] dark:bg-[#4b3727]',
                tile === i && 'z-10 ring-3 ring-hl ring-inset',
                first && same(first, [x, z]) && 'ring-3 ring-pink-500 ring-inset',
              )}
            >
              {rings.has(i) && <span className="absolute inset-[7%] rounded-full border-2 border-dashed border-violet-300/90" />}
              {looks && <Drawing looks={looks} alt="" className="absolute inset-0 size-full" />}
              {p && looks?.[0]?.placeholder && <span className="absolute top-0.5 left-0.5 rounded-sm bg-black/55 px-1 text-[9px] leading-tight text-white">stand-in</span>}
              <span className="absolute top-0.5 right-0.5 flex gap-0.5">
                {pest && <Mark label="being eaten" className="bg-red-700"><Bug className="size-3" /></Mark>}
                {p?.pollinating && <Mark label="being bred" className="bg-pink-700"><Heart className="size-3" /></Mark>}
                {p && p.group > 0 && <Mark label="ready to harvest" className="bg-emerald-800"><span className="px-0.5 text-[10px] leading-3 font-bold">{p.group}</span></Mark>}
              </span>
              {p && s && (
                <span className="absolute inset-x-1 bottom-1 space-y-0.5">
                  <Bar share={p.prog / (3 * secs(s.growth))} className="bg-lime-400" />
                  <Bar share={p.dry ? 1 - p.dry_ticks / secs(s.wilt) : p.water / secs(s.water)} className={p.dry ? 'bg-red-500' : 'bg-sky-400'} />
                </span>
              )}
              {pest && <span className="absolute inset-x-1 bottom-0"><Bar share={pest.meal} className="bg-red-500" /></span>}
            </button>
          )
        })}
      </div>
      <svg className="pointer-events-none absolute inset-0 z-20 size-full" viewBox={`0 0 ${size} ${size}`} aria-hidden>
        {plan.breed.map((b, k) => (
          <line key={`b${k}`} x1={b.a[0] + 0.5} y1={b.a[1] + 0.5} x2={b.b[0] + 0.5} y2={b.b[1] + 0.5} stroke="oklch(0.72 0.2 350)" strokeWidth={0.05} strokeDasharray="0.1 0.08" />
        ))}
        {tile !== null &&
          why.map((r, k) => {
            const a = middle(r.from!)
            const b = middle(tile)
            return <line key={k} x1={a.x} y1={a.y} x2={b.x} y2={b.y} stroke={STROKE[r.how]} strokeWidth={0.09} strokeLinecap="round" opacity={r.how === 'could' ? 0.5 : 0.9} />
          })}
      </svg>
      <p className="mt-1.5 flex flex-wrap gap-x-3 gap-y-0.5 text-xs text-muted-foreground">
        <Key className="bg-lime-400">grown</Key>
        <Key className="bg-sky-400">water</Key>
        <Key className="bg-red-500">dry: time left</Key>
        <span>A number: how many are harvested together.</span>
      </p>
    </div>
  )
}

const Mark = ({ label, className, children }: { label: string; className: string; children: React.ReactNode }) => (
  <span title={label} className={cn('grid min-w-4 place-items-center rounded-sm p-0.5 text-white', className)}>
    {children}
  </span>
)
const Bar = ({ share, className }: { share: number; className: string }) => (
  <span className="block h-1 overflow-hidden rounded-full bg-black/45">
    <span className={cn('block h-full', className)} style={{ width: `${Math.max(0, Math.min(1, share)) * 100}%` }} />
  </span>
)
const Key = ({ className, children }: { className: string; children: React.ReactNode }) => (
  <span className="inline-flex items-center gap-1">
    <span className={cn('h-1.5 w-4 rounded-full', className)} />
    {children}
  </span>
)

function Why({ plan, moment, garden, tile }: { plan: Plan; moment: Moment; garden: Garden; tile: number | null }) {
  const models = useGardenStore((s) => s.models)
  const p = tile === null ? undefined : moment.frame.plants.find((o) => o.at[1] * plan.size + o.at[0] === tile)
  if (!p) return <p className="text-sm text-muted-foreground">Click a plant to see what helps it, what hinders it, and why.</p>
  const s = garden.data.species.get(p.species)!
  const list = reasons(garden.data, plan, moment, tile!, garden.nameOf, garden.typeName)
  const own = ownModel(s.id, s.model, `_${p.stage}`)
  return (
    <section aria-label={`Why ${garden.nameOf(s.id)} does as it does`}>
      <h3 className="font-heading text-base">
        {garden.nameOf(s.id)}, stage {p.stage} of 3
      </h3>
      {(['helps', 'hinders', 'could'] as const).map((how) => {
        const of = list.filter((r) => r.how === how)
        return of.length ? (
          <div key={how} className="mt-1.5 grid grid-cols-[5rem_1fr] gap-x-2 text-sm">
            <span className={cn('font-medium', HOW_COLOUR[how])}>{HOW[how]}</span>
            <ul className="space-y-0.5">
              {of.map((r, k) => (
                <li key={k}>{r.text}</li>
              ))}
            </ul>
          </div>
        ) : null
      })}
      {own !== null && !models.has(own) && (
        <p className="mt-2 text-xs text-muted-foreground">
          This stage is a stand-in. Its drawing belongs at{' '}
          <code className="break-all">
            {ASSETS}/{modelFile(own)}
          </code>
        </p>
      )}
    </section>
  )
}

function End({ plan, played, garden, at, onSecond }: { plan: Plan; played: Preview; garden: Garden; at: number; onSecond: (s: number) => void }) {
  const end = played.moments.at(-1)!
  const left = leftBehind(garden.data, end)
  const total = end.groups.reduce((n, g) => n + g.mana, 0)
  return (
    <div className="grid grid-cols-[repeat(auto-fit,minmax(15rem,1fr))] gap-4">
      <section>
        <h3 className="font-heading text-base">The harvest at the end</h3>
        {end.groups.length === 0 ? (
          <p className="mt-1 text-sm text-muted-foreground">Nothing is ready to harvest at {clock(end.second)}.</p>
        ) : (
          <table className="mt-1 w-full text-sm">
            <tbody>
              {end.groups.map((g) => (
                <tr key={g.tiles[0]} className="border-b">
                  <td className="py-1">
                    {g.tiles.length} {garden.nameOf(g.species)}
                  </td>
                  <td className="text-right text-muted-foreground">×{Math.round(g.multiplier * 100) / 100}</td>
                  <td className="w-20 text-right tabular-nums">{g.mana} mana</td>
                </tr>
              ))}
              <tr className="font-medium">
                <td className="py-1" colSpan={2}>
                  Together
                </td>
                <td className="text-right tabular-nums">{total} mana</td>
              </tr>
            </tbody>
          </table>
        )}
        {left.length > 0 && (
          <>
            <h4 className="mt-3 text-sm font-medium">Taken up after the garden instead</h4>
            <ul className="mt-1 text-sm">
              {left.map((l) => (
                <li key={l.species}>
                  {l.plants} {garden.nameOf(l.species)}: {l.seeds} seed{l.seeds === 1 ? '' : 's'}
                  {l.items > 0 && (
                    <>
                      , {l.items} <code className="text-xs">{l.produce}</code>
                    </>
                  )}
                </li>
              ))}
            </ul>
          </>
        )}
      </section>
      <section>
        <h3 className="font-heading text-base">What happens</h3>
        {played.story.length === 0 && <p className="mt-1 text-sm text-muted-foreground">Nothing yet: set some plants.</p>}
        <ol className="mt-1 max-h-56 overflow-y-auto text-sm">
          {played.story.map((h, k) => {
            const s = Math.ceil(h.tick / TPS)
            return (
              <li key={k}>
                <button type="button" className={cn('flex w-full gap-2 rounded px-1 text-left hover:bg-muted', s > at && 'text-muted-foreground')} onClick={() => onSecond(s)} title="Go to this moment">
                  <span className="w-10 shrink-0 text-right tabular-nums">{clock(s)}</span>
                  <span>
                    {said(h, garden.nameOf, garden.typeName)} <span className="text-xs text-muted-foreground">({(h.at % plan.size) + 1}, {Math.floor(h.at / plan.size) + 1})</span>
                  </span>
                </button>
              </li>
            )
          })}
        </ol>
      </section>
    </div>
  )
}
