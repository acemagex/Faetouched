// The ratio planner: pick an item and a rate, and see how often each recipe of
// its chain must run, how many machines that takes at a rotation speed, their
// stress, and the slowest speed that still keeps up. The arithmetic is in
// src/shared/ratio-plan.ts, Create's timing in src/shared/create-rates.ts
// (read from Create 6.0.10's code; nothing timed in game).
//
// The graph here is built in the browser from the app's recipes. The app has no
// loot or worldgen data, so anything no recipe makes counts as a raw material,
// and so does an item only a loop of recipes makes (raw iron and its block).
import { useMemo } from 'react'
import { useNavigate, useSearch } from '@tanstack/react-router'
import { X } from 'lucide-react'
import { displayName, usePack, type Pack } from '@/lib/data'
import { refOf } from '@/shared/keys.ts'
import type { Recipe } from '@/shared/data.ts'
import { buildGraph, reach, type Graph, type Reach } from '@/shared/recipe-graph.ts'
import * as rates from '@/shared/create-rates.ts'
import { plan, type PlanLine } from '@/shared/ratio-plan.ts'
import { RefIcon } from '@/components/slot'
import { EmptyState } from '@/components/states'
import { Input } from '@/components/ui/input'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { ItemPicker } from '@/tabs/tree-start'
import type { RatiosSearch } from '@/router'

const PER = { s: 1, m: 60, h: 3600 } as const
const PER_LABEL = { s: 'second', m: 'minute', h: 'hour' } as const

/** The pack's recipes as a graph, with a source for everything no recipe makes. */
function packGraph(pack: Pack): { g: Graph; r: Reach } {
  const first = buildGraph({ recipes: pack.recipes, tags: pack.tags })
  const sources: Recipe[] = []
  first.keys.forEach((key, n) => {
    if (first.producers[n].length) return
    sources.push({ id: `source:${key}`, type: 'source:raw', serializer: 'source:raw', inputs: [], outputs: [{ alts: [refOf(key)] }], adapter: 'source', extras: { cost: 0 }, inScope: false } as unknown as Recipe)
  })
  const g = buildGraph({ recipes: [...pack.recipes, ...sources], tags: pack.tags })
  return { g, r: reach(g) }
}

const num = (v: number, digits = 2) => (v >= 100 ? Math.round(v).toLocaleString() : v.toLocaleString(undefined, { maximumFractionDigits: digits }))

function NumberField({ label, value, min, max, step, onChange, title }: { label: string; value: number; min: number; max?: number; step?: number; onChange(v: number): void; title?: string }) {
  return (
    <label className="flex items-center gap-1.5 text-sm text-muted-foreground" title={title}>
      {label}
      <Input
        type="number"
        className="w-24"
        value={value}
        min={min}
        max={max}
        step={step ?? 1}
        onChange={(e) => {
          const v = Number(e.target.value)
          if (Number.isFinite(v) && v >= min && (max === undefined || v <= max)) onChange(v)
        }}
      />
    </label>
  )
}

export function RatiosTab() {
  const pack = usePack()
  const search = useSearch({ from: '/ratios' }) as RatiosSearch
  const navigate = useNavigate({ from: '/ratios' })
  const set = (patch: Partial<RatiosSearch>, replace = true) => navigate({ search: (prev: RatiosSearch) => ({ ...prev, ...patch }), replace })

  const { g, r } = useMemo(() => packGraph(pack), [pack])
  const per = search.per ?? 'm'
  const rate = search.rate ?? 60
  const rpm = search.rpm ?? 64
  const stack = search.stack ?? 1
  const target = search.item ? g.index.get(search.item) : undefined

  const result = useMemo(() => {
    if (target === undefined) return undefined
    const given = new Set<number>()
    for (const k of search.given ?? []) {
      const n = g.index.get(k)
      if (n !== undefined) given.add(n)
    }
    const choose = new Map<number, number>()
    const byId = new Map(g.recipes.map((x) => [x.id, x.index]))
    for (const [k, id] of Object.entries(search.pick ?? {})) {
      const n = g.index.get(k)
      const ri = byId.get(id)
      if (n !== undefined && ri !== undefined) choose.set(n, ri)
    }
    return plan(g, r, rates, target, rate / PER[per], { rpm, stack, given, choose })
  }, [g, r, target, rate, per, rpm, stack, search.given, search.pick])

  const name = (node: number) => displayName(pack, refOf(g.keys[node]))
  const unit = (node: number) => (g.keys[node].startsWith('fluid:') ? ' mB' : '')
  const shown = (perSecond: number) => num(perSecond * PER[per])
  const give = (node: number) => set({ given: [...new Set([...(search.given ?? []), g.keys[node]])] }, false)
  const ungive = (node: number) => {
    const rest = (search.given ?? []).filter((k) => k !== g.keys[node])
    set({ given: rest.length ? rest : undefined }, false)
  }
  const pick = (node: number, recipeId: string) => {
    const next = { ...(search.pick ?? {}) }
    if (g.recipes[r.via[node]]?.id === recipeId) delete next[g.keys[node]]
    else next[g.keys[node]] = recipeId
    set({ pick: Object.keys(next).length ? next : undefined }, false)
  }

  const controls = (
    <div className="flex flex-wrap items-center gap-3 border-b bg-card/40 px-3 py-2">
      <ItemPicker
        onPick={(key) => {
          if (key.startsWith('item:') || key.startsWith('fluid:')) set({ item: key, given: undefined, pick: undefined }, false)
        }}
      />
      <NumberField label="Rate" value={rate} min={0.001} step={1} onChange={(v) => set({ rate: v })} />
      <label className="flex items-center gap-1.5 text-sm text-muted-foreground">
        per
        <select className="h-8 rounded-md border bg-background px-2 text-sm text-foreground" value={per} onChange={(e) => set({ per: e.target.value as keyof typeof PER })}>
          {(Object.keys(PER) as (keyof typeof PER)[]).map((k) => (
            <option key={k} value={k}>
              {PER_LABEL[k]}
            </option>
          ))}
        </select>
      </label>
      <NumberField label="RPM" value={rpm} min={1} max={rates.PACK_CONFIG.maxRpm} onChange={(v) => set({ rpm: Math.round(v) })} title="The rotation speed every machine is given" />
      <NumberField label="Stack" value={stack} min={1} max={64} onChange={(v) => set({ stack: Math.round(v) })} title="Items that arrive together: crushing wheels and fans work a whole stack at once" />
    </div>
  )

  if (target === undefined || !result) {
    return (
      <div className="flex h-full flex-col">
        {controls}
        <EmptyState title={search.item ? 'No recipe mentions that item' : 'Pick an item to plan'}>
          Choose an item or fluid and a rate. The planner follows its shortest recipe chain and sizes each step from Create's own timing.
        </EmptyState>
      </div>
    )
  }

  const line = (l: PlanLine) => {
    const t = l.timing
    const options = g.producers[l.makes].map((i) => g.recipes[i]).filter((x) => x.cost === 1)
    const out = l.recipe.outputs.find((o) => o.node === l.makes)
    return (
      <tr key={l.recipe.id} className="border-b align-middle">
        <td className="py-1.5 pr-3">
          <div className="flex items-center gap-2">
            <RefIcon r={refOf(g.keys[l.makes])} size={24} />
            <div className="min-w-0">
              <div className="truncate font-medium">{name(l.makes)}</div>
              {options.length > 1 ? (
                <select className="max-w-72 rounded border bg-background text-xs text-muted-foreground" value={l.recipe.id} onChange={(e) => pick(l.makes, e.target.value)} title="The recipe that makes it">
                  {options.map((o) => (
                    <option key={o.id} value={o.id}>
                      {o.id}
                    </option>
                  ))}
                </select>
              ) : (
                <div className="truncate text-xs text-muted-foreground">{l.recipe.id}</div>
              )}
            </div>
          </div>
        </td>
        <td className="pr-3 text-right tabular-nums">
          {shown(l.runs * (out?.qty ?? 1))}
          {unit(l.makes)}
        </td>
        <td className="pr-3">
          {t ? (
            <span className="flex items-center gap-1.5" title={t.note}>
              <RefIcon r={{ kind: 'item', id: t.machine }} size={20} />
              <span className="font-medium tabular-nums">× {l.machines}</span>
              <span className="text-xs text-muted-foreground tabular-nums">({num(l.exact)})</span>
              {!t.confirmed && <Badge variant="outline">unconfirmed</Badge>}
            </span>
          ) : (
            <span className="text-xs text-muted-foreground" title="This recipe type's machine is not modelled: no machine count, no stress">
              {l.recipe.type} · not timed
            </span>
          )}
        </td>
        <td className="pr-3 text-right text-muted-foreground tabular-nums">{t && Number.isFinite(t.ticks) ? `${t.ticks} t${t.runs > 1 ? ` / ${t.runs}` : ''}` : t ? 'never' : ''}</td>
        <td className="pr-3 text-right tabular-nums">{t?.usesRpm ? (l.rpmNeeded ?? `> ${rates.PACK_CONFIG.maxRpm}`) : ''}</td>
        <td className="pr-3 text-right tabular-nums">{t && l.stress > 0 ? num(l.stress, 0) : ''}</td>
        <td className="text-right">
          {l.makes !== result.target && (
            <Button variant="ghost" size="sm" onClick={() => give(l.makes)} title="Take this item as given (bought or made elsewhere): its line and everything only it needs leave the plan">
              Given
            </Button>
          )}
        </td>
      </tr>
    )
  }

  return (
    <div className="flex h-full flex-col">
      {controls}
      <div className="min-h-0 flex-1 overflow-y-auto p-4">
        <div className="mb-3 flex flex-wrap items-center gap-x-6 gap-y-1">
          <h2 className="flex items-center gap-2 font-heading text-lg font-semibold">
            <RefIcon r={refOf(g.keys[result.target])} size={28} />
            {num(rate)}
            {unit(result.target)} {name(result.target)} a {PER_LABEL[per]}
          </h2>
          <span className="text-sm">
            Stress at {rpm} RPM: <b className="tabular-nums">{num(result.stress, 0)} SU</b>
          </span>
          <span className="text-sm" title="Each line's machines slowed to the lowest speed that still keeps up">
            At each line's slowest speed: <b className="tabular-nums">{num(result.stressNeeded, 0)} SU</b>
          </span>
          {result.unmodelled > 0 && <Badge variant="outline">{result.unmodelled} step{result.unmodelled > 1 ? 's' : ''} not timed</Badge>}
          {result.truncated && <Badge variant="destructive">cut short: a loop in the chain</Badge>}
        </div>
        <table className="w-full max-w-6xl text-sm">
          <thead>
            <tr className="border-b text-left text-xs text-muted-foreground">
              <th className="py-1 font-normal">Step</th>
              <th className="pr-3 text-right font-normal">Per {PER_LABEL[per]}</th>
              <th className="font-normal">Machines (exact)</th>
              <th className="pr-3 text-right font-normal" title="Ticks for one cycle of one machine, and the recipe runs it completes">
                Cycle
              </th>
              <th className="pr-3 text-right font-normal" title="The slowest speed at which that many machines keep up">
                Min RPM
              </th>
              <th className="pr-3 text-right font-normal">Stress (SU)</th>
              <th />
            </tr>
          </thead>
          <tbody>{result.lines.map(line)}</tbody>
        </table>
        {result.lines.length === 0 && <p className="mt-2 text-sm text-muted-foreground">Nothing to build: this item is a raw material here.</p>}

        <div className="mt-6 grid max-w-6xl gap-6 md:grid-cols-2">
          <section>
            <h3 className="mb-1 text-sm font-semibold">Comes in from outside, per {PER_LABEL[per]}</h3>
            <ul className="text-sm">
              {result.raw.map((x) => (
                <li key={x.node} className="flex items-center gap-2 py-0.5">
                  <RefIcon r={refOf(g.keys[x.node])} size={20} />
                  <span className="w-20 text-right tabular-nums">
                    {shown(x.rate)}
                    {unit(x.node)}
                  </span>
                  <span className="truncate">{name(x.node)}</span>
                  {x.why === 'given' && (
                    <Button variant="ghost" size="icon-sm" onClick={() => ungive(x.node)} title="Plan this item's own chain again">
                      <X />
                    </Button>
                  )}
                </li>
              ))}
            </ul>
          </section>
          {result.byproducts.length > 0 && (
            <section>
              <h3 className="mb-1 text-sm font-semibold" title="Other outputs of the chain's recipes; they are not taken off any demand">
                Left over, per {PER_LABEL[per]}
              </h3>
              <ul className="text-sm">
                {result.byproducts.map((x) => (
                  <li key={x.node} className="flex items-center gap-2 py-0.5">
                    <RefIcon r={refOf(g.keys[x.node])} size={20} />
                    <span className="w-20 text-right tabular-nums">
                      {shown(x.rate)}
                      {unit(x.node)}
                    </span>
                    <span className="truncate">{name(x.node)}</span>
                  </li>
                ))}
              </ul>
            </section>
          )}
        </div>
        <p className="mt-6 max-w-3xl text-xs text-muted-foreground">
          Timing is Create 6.0.10's own arithmetic, read from its code and not timed in game: each figure is a machine's shortest cycle, so real lines run a little slower. Fans work every stack in their air stream, so one fan per stack is a
          ceiling. Not counted: fuel, heat, belts, the Mechanical Crafter, add-on machines, by-products fed back in. Chance outputs count at their average.
        </p>
      </div>
    </div>
  )
}
