// The biomes tab (decision 0010, "Biomes"): a bubble per biome, nested by
// dimension and biome mod, with the author's disabled biomes (biome-picks.json)
// in a zone of their own (d3-hierarchy circle packing, d3-zoom for pan and
// zoom; React draws the circles). Clicking a biome zooms to it and opens its
// panel: base spawns with weights and group sizes and each mob's drops,
// natural materials (ore and disk features with heights), and the Ore
// Excavation veins that can generate there. A live search and the highlight
// (`?hl=<key>`, from "Show biomes where it occurs") dim the biomes that don't match.
import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useSearch } from '@tanstack/react-router'
import { hierarchy, pack as packLayout, type HierarchyCircularNode } from 'd3-hierarchy'
import { zoom, zoomIdentity, type ZoomBehavior, type ZoomTransform } from 'd3-zoom'
import { select } from 'd3-selection'
import 'd3-transition'
import { ChevronRight, Globe, Images, Maximize, X } from 'lucide-react'
import { cn } from '@/lib/utils'
import { displayName, prettyId, usePack, type Pack } from '@/lib/data'
import { entryName } from '@/lib/jump'
import { biomesContaining, generated, inScope, OCCURS } from '@/shared/biome-index'
import { cropBox } from '@/shared/biome-shots'
import { biomeKey, isRefKey, keyKind, modKey, mobKey, refOf } from '@/shared/keys'
import type { Biome, Material, Spawn } from '@/shared/data'
import type { BiomesSearch } from '@/router'
import { Input } from '@/components/ui/input'
import { Switch } from '@/components/ui/switch'
import { Button } from '@/components/ui/button'
import { RefIcon } from '@/components/slot'
import { EmptyState } from '@/components/states'
import { EntryHeader, SectionTitle } from '@/components/entry-header'

function useBiomesSearch() {
  const search = useSearch({ from: '/biomes' }) as BiomesSearch
  const navigate = useNavigate({ from: '/biomes' })
  const set = (patch: Partial<BiomesSearch>) => navigate({ search: (prev: BiomesSearch) => ({ ...prev, ...patch }), replace: 'q' in patch })
  return [search, set] as const
}

/** The zone key for disabled biomes; not a dimension ID, so it can't collide with one. */
const DISABLED = 'faetouched:disabled'
const DIMS: Record<string, { label: string; color: string }> = {
  'minecraft:overworld': { label: 'Overworld', color: 'var(--dim-overworld)' },
  'minecraft:the_nether': { label: 'The Nether', color: 'var(--dim-nether)' },
  'minecraft:the_end': { label: 'The End', color: 'var(--dim-end)' },
  [DISABLED]: { label: 'Disabled', color: 'var(--dim-disabled)' },
  '': { label: 'Generated nowhere', color: 'var(--dim-nowhere)' },
}
/** Below this radius on screen (px) a bubble shows its colour, not its picture: the whole map stays light. */
const SHOT_MIN_RADIUS = 24
/** The zone a biome sits in: the author's disabled biomes (biome-picks.json) apart from the rest, then its first dimension. */
const dimOf = (b: Biome) => (b.disabled ? DISABLED : (b.dims[0] ?? ''))
/** Disabled by the author but still placed by some biome source: the pick isn't applied yet (tools/apply-biome-picks.js). */
const pending = (b: Biome) => !!b.disabled && generated(b)
const dimInfo = (d: string) => DIMS[d] ?? { label: prettyId(d), color: 'var(--dim-other)' }

// --- The bubbles ------------------------------------------------------------------------------

interface Datum {
  kind: 'root' | 'dim' | 'mod' | 'biome'
  label: string
  dim: string
  mod?: string
  biome?: Biome
  children?: Datum[]
}
type Node = HierarchyCircularNode<Datum>

/** Dimension, then biome mod, then biome; a biome's size grows with its spawns and materials. */
function useLayout(pack: Pack, biomes: Biome[], w: number, h: number) {
  return useMemo(() => {
    const dims = new Map<string, Map<string, Biome[]>>()
    for (const b of biomes) {
      const mods = dims.get(dimOf(b)) ?? (dims.set(dimOf(b), new Map()), dims.get(dimOf(b))!)
      const ns = b.id.slice(0, b.id.indexOf(':'))
      mods.set(ns, [...(mods.get(ns) ?? []), b])
    }
    const root: Datum = {
      kind: 'root',
      label: 'Biomes',
      dim: '',
      children: [...dims].map(([dim, mods]) => ({
        kind: 'dim',
        label: dimInfo(dim).label,
        dim,
        children: [...mods].map(([mod, list]) => ({
          kind: 'mod',
          label: pack.mods[mod]?.name ?? mod,
          dim,
          mod,
          children: list.map((b) => ({ kind: 'biome', label: b.name ?? prettyId(b.id), dim, biome: b })),
        })),
      })),
    }
    const h0 = hierarchy(root)
      .sum((d) => (d.biome ? 1 + Object.values(d.biome.spawns).reduce((n, l) => n + l.length, 0) + d.biome.materials.length : 0))
      .sort((a, b) => (b.value ?? 0) - (a.value ?? 0))
    return packLayout<Datum>().size([Math.max(w, 1), Math.max(h, 1)]).padding((n) => (n.depth === 0 ? 12 : n.depth === 1 ? 8 : 3))(h0)
  }, [pack, biomes, w, h])
}

/** Lower-cased text the search matches: the biome, its mobs, materials and veins. */
function useSearchText(pack: Pack) {
  return useMemo(() => {
    const veinName = new Map(pack.biomes.veins.map((v) => [v.id, v.name ?? '']))
    const out = new Map<Biome, string>()
    for (const b of pack.biomes.biomes) {
      const mobs = Object.values(b.spawns).flatMap((l) => l.map((s) => `${s.mob} ${pack.biomes.mobs[s.mob]?.name ?? ''}`))
      const mats = b.materials.flatMap((m) => m.blocks.map((id) => `${id} ${displayName(pack, { kind: 'item', id })}`))
      out.set(b, `${b.id} ${b.name ?? ''} ${mobs.join(' ')} ${mats.join(' ')} ${b.veins.map((v) => veinName.get(v)).join(' ')}`.toLowerCase())
    }
    return out
  }, [pack])
}

function Bubbles({ pack, biomes, matches, hlMatches }: { pack: Pack; biomes: Biome[]; matches?: Set<Biome>; hlMatches?: ReadonlyMap<Biome, number> }) {
  const [search, set] = useBiomesSearch()
  const boxRef = useRef<HTMLDivElement>(null)
  const svgRef = useRef<SVGSVGElement>(null)
  const [size, setSize] = useState({ w: 0, h: 0 })
  const [t, setT] = useState<ZoomTransform>(zoomIdentity)
  const zoomRef = useRef<ZoomBehavior<SVGSVGElement, unknown>>(null)

  useLayoutEffect(() => {
    const el = boxRef.current
    if (!el) return
    const ro = new ResizeObserver(() => setSize({ w: el.clientWidth, h: el.clientHeight }))
    ro.observe(el)
    return () => ro.disconnect()
  }, [])

  useEffect(() => {
    const svg = svgRef.current
    if (!svg) return
    const z = zoom<SVGSVGElement, unknown>()
      .scaleExtent([0.5, 60])
      .on('zoom', (e: { transform: ZoomTransform }) => setT(e.transform))
    zoomRef.current = z
    select(svg).call(z).on('dblclick.zoom', null)
  }, [])

  const root = useLayout(pack, biomes, size.w, size.h)
  const nodes = useMemo(() => root.descendants().slice(1), [root])

  /** Zooms so the node fills 1/`fill` of the view: a group fills it, a biome keeps its neighbours in sight. */
  const zoomTo = (n: Node | undefined, fill = 2.4) => {
    const svg = svgRef.current
    const z = zoomRef.current
    if (!svg || !z || !size.w) return
    const target = n ? zoomIdentity.translate(size.w / 2, size.h / 2).scale(Math.min(size.w, size.h) / (fill * n.r)).translate(-n.x, -n.y) : zoomIdentity
    select(svg).transition().duration(650).call(z.transform, target)
  }

  // The open biome, also when it arrives by a link: zoom to it once laid out.
  const open = search.biome ? nodes.find((n) => n.data.biome?.id === search.biome) : undefined
  // Only when the biome or the layout changes, not on every zoom frame.
  useEffect(() => {
    if (open) zoomTo(open, 10)
  }, [open?.data.biome?.id, root])

  const dimmed = (b: Biome) => (matches && !matches.has(b)) || (hlMatches && !hlMatches.has(b))
  return (
    <div ref={boxRef} className="relative min-w-0 flex-1 overflow-hidden">
      <svg ref={svgRef} width={size.w} height={size.h} className="block cursor-grab active:cursor-grabbing">
        <g transform={t.toString()}>
          {nodes.map((n, i) => {
            const d = n.data
            const color = dimInfo(d.dim).color
            const r = n.r * t.k
            if (d.kind !== 'biome')
              return (
                <g key={`${d.kind}:${d.dim}:${d.mod ?? ''}`} data-entry={d.kind === 'mod' ? modKey(d.mod!) : undefined}>
                  <circle
                    cx={n.x}
                    cy={n.y}
                    r={n.r}
                    fill={color}
                    fillOpacity={d.kind === 'dim' ? 0.04 : 0.06}
                    stroke={color}
                    strokeOpacity={0.35}
                    strokeWidth={1 / t.k}
                    className="cursor-zoom-in"
                    onClick={() => zoomTo(n)}
                  >
                    <title>{d.label}</title>
                  </circle>
                  {d.kind === 'mod' && r > 50 && (
                    <text x={n.x} y={n.y - n.r + 14 / t.k} textAnchor="middle" fontSize={11 / t.k} className="pointer-events-none fill-muted-foreground font-medium select-none">
                      {d.label}
                    </text>
                  )}
                </g>
              )
            const b = d.biome!
            const isOpen = b.id === search.biome
            const lit = hlMatches?.has(b) && !dimmed(b)
            // The biome's picture (B-024), loaded only once the bubble is big enough on screen to see it.
            const picture = b.image && r > SHOT_MIN_RADIUS
            return (
              <g key={b.id} data-entry={biomeKey(b.id)} className="cursor-pointer" opacity={dimmed(b) ? 0.12 : 1} onClick={() => set({ biome: b.id })}>
                {picture && (
                  <>
                    <clipPath id={`bshot-${i}`}>
                      <circle cx={n.x} cy={n.y} r={n.r} />
                    </clipPath>
                    <image
                      href={`/biome-shots/${b.image}`}
                      {...(b.imageCrop
                        ? cropBox(b.imageCrop, b.imageCrop.aspect, n.x, n.y, n.r)
                        : { x: n.x - n.r, y: n.y - n.r, width: 2 * n.r, height: 2 * n.r })}
                      preserveAspectRatio="xMidYMid slice"
                      clipPath={`url(#bshot-${i})`}
                      opacity={generated(b) ? 1 : 0.5}
                      className="pointer-events-none"
                    />
                  </>
                )}
                <circle
                  cx={n.x}
                  cy={n.y}
                  r={n.r}
                  fill={color}
                  fillOpacity={picture ? 0 : generated(b) ? 0.35 : 0.15}
                  stroke={isOpen || lit ? 'var(--hl)' : color}
                  strokeWidth={(isOpen ? 3 : lit ? 2 : pending(b) ? 2 : 1) / t.k}
                  strokeDasharray={pending(b) && !isOpen && !lit ? `${4 / t.k} ${3 / t.k}` : undefined}
                >
                  <title>{`${d.label}\n${b.id}${pending(b) ? '\nDisabled, but still generates: not applied yet' : ''}`}</title>
                </circle>
                {r > Math.max(18, d.label.length * 2.6) && (
                  <text
                    x={n.x}
                    y={n.y}
                    dy="0.35em"
                    textAnchor="middle"
                    fontSize={Math.min(11, r / 3) / t.k}
                    className="pointer-events-none fill-foreground select-none"
                    {...(picture && { stroke: 'var(--background)', strokeWidth: 3 / t.k, paintOrder: 'stroke', strokeLinejoin: 'round' as const })}
                  >
                    {d.label}
                  </text>
                )}
              </g>
            )
          })}
        </g>
      </svg>
      <div className="absolute top-3 left-3 flex flex-col gap-1 rounded-md bg-background/80 p-2 text-xs">
        {root.children?.map((n) => (
          <button key={n.data.dim} className="flex items-center gap-2 text-left hover:text-foreground" onClick={() => zoomTo(n)}>
            <span className="size-2.5 rounded-full" style={{ background: dimInfo(n.data.dim).color }} />
            {n.data.label}
            <span className="text-muted-foreground tabular-nums">{n.leaves().length}</span>
          </button>
        ))}
      </div>
      <Button variant="outline" size="sm" className="absolute bottom-3 left-3" onClick={() => zoomTo(undefined)}>
        <Maximize /> Whole map
      </Button>
      <div className="pointer-events-none absolute right-3 bottom-3 text-xs text-muted-foreground">Click a bubble to zoom in · drag to pan · scroll to zoom · right-click: links</div>
    </div>
  )
}

// --- The biome panel ---------------------------------------------------------------------------

function Section({ title, note, children }: { title: string; note?: string; children: React.ReactNode }) {
  return (
    <section className="border-b px-4 py-3">
      <SectionTitle>{title}</SectionTitle>
      {note && <p className="mt-0.5 text-[11px] text-muted-foreground">{note}</p>}
      <div className="mt-2">{children}</div>
    </section>
  )
}

function MobRow({ pack, s, total, hl }: { pack: Pack; s: Spawn; total: number; hl?: string }) {
  const mob = pack.biomes.mobs[s.mob]
  const drops = mob?.drops ?? []
  const lit = hl === mobKey(s.mob) || drops.some((d) => hl === `item:${d.id}`)
  const [open, setOpen] = useState(lit && hl !== mobKey(s.mob))
  const share = total ? Math.round((s.weight / total) * 100) : 0
  return (
    <div className={cn('rounded', lit && 'outline-1 outline-hl')}>
      <button className="flex w-full items-center gap-2 rounded px-1 py-0.5 text-left text-sm hover:bg-muted" onClick={() => setOpen(!open)}>
        <ChevronRight className={cn('size-3 shrink-0 text-muted-foreground transition-transform', open && 'rotate-90', !drops.length && 'invisible')} />
        <span data-entry={mobKey(s.mob)} className="truncate" title={s.mob}>
          {mob?.name ?? prettyId(s.mob)}
        </span>
        <span className="ml-auto flex shrink-0 items-center gap-2 text-xs text-muted-foreground tabular-nums">
          <span className="relative h-1.5 w-16 overflow-hidden rounded bg-muted" title={`weight ${s.weight} of ${total}`}>
            <span className="absolute inset-y-0 left-0 bg-raw/70" style={{ width: `${share}%` }} />
          </span>
          <span className="w-14 text-right" title={`weight ${s.weight} of ${total}`}>
            {s.weight} · {share}%
          </span>
          <span className="w-10 text-right" title="group size">
            {s.min === s.max ? s.min : `${s.min}–${s.max}`}
          </span>
        </span>
      </button>
      {open && (
        <div className="mb-1 ml-6 flex flex-wrap gap-2 py-1">
          {drops.map((d) => (
            <span key={d.kind + d.id} className={cn('flex items-center gap-1 text-xs', hl === `item:${d.id}` && 'text-hl')}>
              <RefIcon r={{ kind: d.kind, id: d.id }} size={20} />
              {displayName(pack, { kind: d.kind, id: d.id })}
              {(d.count || d.chance !== undefined) && (
                <span className="truncate text-muted-foreground">
                  {[d.count && `×${d.count}`, d.chance !== undefined && `${Math.round(d.chance * 1000) / 10}%`].filter(Boolean).join(' ')}
                </span>
              )}
            </span>
          ))}
        </div>
      )}
    </div>
  )
}

function MaterialRow({ pack, m, hl }: { pack: Pack; m: Material; hl?: string }) {
  const lit = m.blocks.some((b) => hl === `item:${b}` || hl === `block:${b}`)
  return (
    <div className={cn('flex items-center gap-2 rounded px-1 py-1', lit && 'outline-1 outline-hl')}>
      <span className="flex shrink-0 gap-0.5">
        {m.blocks.slice(0, 2).map((b) => (
          <RefIcon key={b} r={{ kind: 'item', id: b }} size={24} />
        ))}
      </span>
      <div className="min-w-0 text-sm">
        <div className="truncate">{m.blocks.map((b) => displayName(pack, { kind: 'item', id: b })).join(' / ')}</div>
        <div className="truncate text-xs text-muted-foreground">{[m.heights, m.frequency, m.kind !== 'ore' && m.kind.replace('_', ' ')].filter(Boolean).join(' · ')}</div>
        <div className="truncate font-mono text-[10px] text-muted-foreground/70">{m.feature}</div>
      </div>
    </div>
  )
}

function BiomePanel({ pack, b, hl, onClose }: { pack: Pack; b: Biome; hl?: string; onClose(): void }) {
  const categories = Object.entries(b.spawns).sort(([a], [c]) => a.localeCompare(c))
  const veins = b.veins.map((id) => pack.biomes.veins.find((v) => v.id === id)).filter((v) => v !== undefined)
  const mod = b.id.slice(0, b.id.indexOf(':'))
  // A vein filter names a biome or a biome tag.
  const filterText = (f: string) => (pack.biomesById.has(f) ? f : '#' + f.replace(/^#/, ''))
  return (
    <aside className="flex w-[28rem] shrink-0 flex-col overflow-y-auto border-l bg-card/40">
      <EntryHeader entry={biomeKey(b.id)} title={b.name ?? prettyId(b.id)} id={b.id} onClose={onClose}>
        <span data-entry={modKey(mod)}>{pack.mods[mod]?.name ?? mod}</span> · {b.dims.length ? b.dims.map((d) => dimInfo(d).label).join(', ') : 'generated nowhere (its mod or config leaves it out)'}
        {b.disabled && (
          <div className={cn('mt-1', pending(b) && 'font-medium text-[var(--dim-disabled)]')}>
            {pending(b) ? 'Disabled in biome-picks.json, but still generates: the pick is not applied yet (tools/apply-biome-picks.js).' : 'Disabled in biome-picks.json (decision 0012).'}
          </div>
        )}
        <details className="mt-1">
          <summary className="cursor-pointer">{b.tags.length} tags</summary>
          <div className="mt-1 font-mono text-[10px] leading-relaxed">{b.tags.join(', ')}</div>
        </details>
      </EntryHeader>
      {b.image && <img src={`/biome-shots/${b.image}`} alt="" className="aspect-video w-full shrink-0 border-b object-cover" />}
      <Section title="Base spawns" note="The biome's spawn lists after biome modifiers. In Control's runtime rules are not shown. Weight, share of its category, group size; click a mob for its drops.">
        {categories.length === 0 && <EmptyState compact title="None." />}
        {categories.map(([cat, list]) => {
          const total = list.reduce((n, s) => n + s.weight, 0)
          return (
            <div key={cat} className="mb-2">
              <div className="text-xs font-medium">{cat.replaceAll('_', ' ')}</div>
              {[...list]
                .sort((x, y) => y.weight - x.weight)
                .map((s, i) => (
                  <MobRow key={s.mob + i} pack={pack} s={s} total={total} hl={hl} />
                ))}
            </div>
          )
        })}
      </Section>
      <Section title="Natural materials" note="Ore, scattered ore and disk features the biome generates, with their height range and frequency.">
        {b.materials.length === 0 && <EmptyState compact title="None." />}
        {b.materials.map((m) => (
          <MaterialRow key={m.feature} pack={pack} m={m} hl={hl} />
        ))}
      </Section>
      <Section title="Ore Excavation veins" note="Create Ore Excavation veins whose biome filter lets them generate here.">
        {veins.length === 0 &&
          (pack.biomes.veins.length === 0 ? (
            <EmptyState compact title="None in the pack.">The mod's default veins are removed (faetouched_ore_excavation.js), and the pack defines none of its own yet.</EmptyState>
          ) : (
            <EmptyState compact title="None." />
          ))}
        {veins.map((v) => (
          <div key={v.id} className={cn('flex items-center gap-2 rounded px-1 py-1', v.outputs.some((o) => hl === `${o.kind}:${o.id}`) && 'outline-1 outline-hl')}>
            <span className="flex shrink-0 gap-0.5">
              {(v.outputs.length ? v.outputs : v.icon ? [{ kind: 'item' as const, id: v.icon }] : []).slice(0, 3).map((o) => (
                <RefIcon key={o.kind + o.id} r={o} size={24} />
              ))}
            </span>
            <div className="min-w-0 text-sm">
              <div className="truncate">{v.name ?? prettyId(v.id)}</div>
              <div className="truncate text-xs text-muted-foreground">
                {[v.whitelist.length && `in ${v.whitelist.map(filterText).join(', ')}`, v.blacklist.length && `not in ${v.blacklist.map(filterText).join(', ')}`, v.finite && `finite: ${v.finite}`].filter(Boolean).join(' · ')}
              </div>
            </div>
          </div>
        ))}
      </Section>
    </aside>
  )
}

// --- The tab ------------------------------------------------------------------------------------

function HighlightBanner({ pack, hl, found, showAll, onClear, onShowAll }: { pack: Pack; hl: string; found: ReadonlyMap<Biome, number>; showAll: boolean; onClear(): void; onShowAll(): void }) {
  const shown = [...found].filter(([b]) => showAll || inScope(b))
  const by = (flag: number) => shown.filter(([, f]) => f & flag).length
  const how = [
    [OCCURS.material, 'as a material'],
    [OCCURS.drop, 'as a mob drop'],
    [OCCURS.vein, 'from a vein'],
  ]
    .map(([flag, text]) => [by(flag as number), text] as const)
    .filter(([n]) => n)
    .map(([n, text]) => `${n} ${text}`)
  const hidden = found.size - shown.length
  return (
    <div className="flex items-center gap-2 border-b bg-hl/10 px-3 py-1.5 text-sm">
      <Globe className="size-4 text-hl" />
      {isRefKey(hl) && <RefIcon r={refOf(hl)} size={24} />}
      <span>
        {keyKind(hl) === 'mob' ? 'Biomes where ' : 'Biomes with '}
        <span className="font-medium">{entryName(pack, hl)}</span>
        {keyKind(hl) === 'mob' ? ' spawns' : ''}: {shown.length}
        {how.length > 0 && <span className="text-muted-foreground"> ({how.join(', ')})</span>}
      </span>
      {hidden > 0 && !showAll && (
        <Button variant="outline" size="sm" onClick={onShowAll}>
          {hidden} more generated nowhere: show
        </Button>
      )}
      <Button variant="ghost" size="sm" className="ml-auto" onClick={onClear}>
        <X /> Clear
      </Button>
    </div>
  )
}

export function BiomesTab() {
  const pack = usePack()
  const [search, set] = useBiomesSearch()
  const showAll = search.all ?? false
  // Disabled biomes always show, in their own zone; other biomes generated nowhere only with "Show everything".
  const biomes = useMemo(() => pack.biomes.biomes.filter((b) => showAll || inScope(b)), [pack, showAll])
  const text = useSearchText(pack)
  const matches = useMemo(() => {
    const words = (search.q ?? '').toLowerCase().split(/\s+/).filter(Boolean)
    return words.length ? new Set(biomes.filter((b) => words.every((w) => text.get(b)!.includes(w)))) : undefined
  }, [biomes, text, search.q])
  const hlMatches = search.hl ? biomesContaining(pack.biomeIx, search.hl) : undefined
  const open = search.biome ? pack.biomesById.get(search.biome) : undefined
  const all = pack.biomes.biomes
  const enabledCount = all.filter((b) => generated(b) && !b.disabled).length
  const disabledCount = all.filter((b) => b.disabled).length
  const pendingCount = all.filter(pending).length
  const nowhereCount = all.filter((b) => !generated(b) && !b.disabled).length
  return (
    <div className="flex h-full flex-col">
      <div className="flex items-center gap-3 border-b px-3 py-1.5 text-sm">
        <label className="flex shrink-0 items-center gap-2 whitespace-nowrap">
          <Switch checked={showAll} onCheckedChange={(v) => set({ all: v || undefined })} />
          Show everything
        </label>
        <Input data-search className="max-w-sm" placeholder="Search biomes, mobs, materials, veins…" value={search.q ?? ''} onChange={(e) => set({ q: e.target.value || undefined })} />
        <span className="truncate text-muted-foreground">
          {matches ? `${matches.size} of ${biomes.length} match. ` : ''}
          {enabledCount} biomes kept, {disabledCount} disabled
          {pendingCount > 0 && <span className="text-[var(--dim-disabled)]">{` (${pendingCount} not applied yet, dashed)`}</span>}
          {showAll ? `, ${nowhereCount} others generated nowhere (greyed)` : `; ${nowhereCount} others generated nowhere are hidden`}.
        </span>
        <Link to="/biome-shots" className="ml-auto shrink-0 rounded-md px-2 py-1 whitespace-nowrap text-muted-foreground hover:bg-muted hover:text-foreground" title="Pick each biome's picture from the shots taken in game">
          <Images className="mr-1 inline size-4" />
          Review shots
        </Link>
      </div>
      {search.hl && hlMatches && <HighlightBanner pack={pack} hl={search.hl} found={hlMatches} showAll={showAll} onClear={() => set({ hl: undefined })} onShowAll={() => set({ all: true })} />}
      <div className="flex min-h-0 flex-1">
        <Bubbles pack={pack} biomes={biomes} matches={matches} hlMatches={hlMatches} />
        {open && <BiomePanel key={open.id} pack={pack} b={open} hl={search.hl} onClose={() => set({ biome: undefined })} />}
      </div>
    </div>
  )
}
