// The Mobs tab (B-042): every living mob in the pack, one at a time. The list on
// the left filters by text, mod, spawn category and dimension; the main panel
// shows the mob as a 3D model you can drag (src/components/mob-viewer.tsx) with
// its built-in animations, and beside it its stats, size, spawn biomes and drops.
// mobs.json is loaded here only (scripts/lib/mobs.ts builds it), so the other
// tabs never wait for it. Arrow keys (or J and K) step through the list.
import { useEffect, useMemo, useRef } from 'react'
import { Link, useNavigate, useSearch } from '@tanstack/react-router'
import { create } from 'zustand'
import { z } from 'zod'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import { cn } from '@/lib/utils'
import { displayName, usePack } from '@/lib/data'
import { MobsFile, type MobEntry, type MobsFile as MobsFileT } from '@/shared/mobs'
import type { MobsSearch } from '@/router'
import { Input } from '@/components/ui/input'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { RefIcon } from '@/components/slot'
import { EmptyState, ErrorState, Loading } from '@/components/states'
import { MobViewer } from '@/components/mob-viewer'

// --- Loading -------------------------------------------------------------------------------

interface MobsState {
  file?: MobsFileT
  error?: string
  missing?: boolean
  load(): void
}
let loading = false
const useMobsStore = create<MobsState>((set, get) => ({
  load() {
    if (get().file || loading) return
    loading = true
    fetch('/data/mobs.json')
      .then(async (res) => {
        // Vite answers a missing file with index.html: that is "not built yet".
        if (!res.ok || !res.headers.get('content-type')?.includes('json')) return set({ missing: true })
        const parsed = MobsFile.safeParse(await res.json())
        if (!parsed.success) return set({ error: `mobs.json fails its schema:\n${z.prettifyError(parsed.error)}` })
        set({ file: parsed.data })
      })
      .catch((e: unknown) => set({ error: e instanceof Error ? e.message : String(e) }))
      .finally(() => {
        loading = false
      })
  },
}))

function useMobsSearch() {
  const search = useSearch({ from: '/mobs' }) as MobsSearch
  const navigate = useNavigate({ from: '/mobs' })
  const set = (patch: Partial<MobsSearch>) => navigate({ search: (prev: MobsSearch) => ({ ...prev, ...patch }), replace: 'q' in patch })
  return [search, set] as const
}

const DIM_NAMES: Record<string, string> = {
  'minecraft:overworld': 'Overworld',
  'minecraft:the_nether': 'Nether',
  'minecraft:the_end': 'End',
  'twilightforest:twilight_forest': 'Twilight Forest',
}
const dimName = (d: string) => DIM_NAMES[d] ?? d
const NOWHERE = 'nowhere'

/** Dimensions a mob spawns in naturally (biomes the author disabled don't count). */
function mobDims(m: MobEntry): string[] {
  const s = new Set<string>()
  for (const sp of m.spawns) if (!sp.disabled) for (const d of sp.dims) s.add(d)
  return [...s]
}

// --- Detail --------------------------------------------------------------------------------

/** The game stores attributes as floats, so 0.6 arrives as 0.6000000238418579: round for display. */
const num = (v: number, places = 2) => String(Math.round(v * 10 ** places) / 10 ** places)

const STAT_LABELS: [string, string, (v: number) => string][] = [
  ['max_health', 'Health', (v) => `${num(v)} (${num(v / 2)} hearts)`],
  ['armor', 'Armour', (v) => num(v)],
  ['armor_toughness', 'Toughness', (v) => num(v)],
  ['attack_damage', 'Attack', (v) => num(v)],
  ['movement_speed', 'Speed', (v) => num(v, 3)],
  ['flying_speed', 'Flying speed', (v) => num(v, 3)],
  ['follow_range', 'Follow range', (v) => `${num(v)} blocks`],
  ['knockback_resistance', 'Knockback res.', (v) => num(v)],
  ['scale', 'Scale', (v) => num(v)],
]

function Detail({ mob }: { mob: MobEntry }) {
  const pack = usePack()
  const spawnsByDim = useMemo(() => {
    const m = new Map<string, MobEntry['spawns']>()
    for (const s of mob.spawns) {
      const key = s.dims[0] ?? NOWHERE
      const list = m.get(key) ?? []
      list.push(s)
      m.set(key, list)
    }
    for (const l of m.values()) l.sort((a, b) => b.weight - a.weight)
    // Known dimensions first (overworld, nether, end, ...), biomes generated nowhere last.
    const order = (d: string) => (d === NOWHERE ? 99 : Object.keys(DIM_NAMES).indexOf(d) + 1 || 50)
    return [...m].sort((a, b) => order(a[0]) - order(b[0]))
  }, [mob])
  return (
    <div className="space-y-4 text-sm">
      <div>
        <h2 className="font-heading text-xl font-semibold">{mob.name}</h2>
        <div className="font-mono text-xs text-muted-foreground">{mob.id}</div>
        <div className="mt-1 flex flex-wrap gap-1">
          <Badge variant="outline">{mob.mod}</Badge>
          <Badge variant="secondary">{mob.category}</Badge>
          {mob.flags.map((f) => (
            <Badge key={f} variant="outline" className="text-muted-foreground">
              {f}
            </Badge>
          ))}
        </div>
      </div>

      <section>
        <h3 className="mb-1 font-medium">Stats</h3>
        <dl className="grid grid-cols-[auto_1fr] gap-x-3 gap-y-0.5">
          {STAT_LABELS.filter(([k]) => mob.stats[k] !== undefined).map(([k, label, fmt]) => (
            <div key={k} className="contents">
              <dt className="text-muted-foreground">{label}</dt>
              <dd>{fmt(mob.stats[k])}</dd>
            </div>
          ))}
          <dt className="text-muted-foreground">Hitbox</dt>
          <dd>
            {num(mob.size.width, 3)} × {num(mob.size.height, 3)} blocks
          </dd>
        </dl>
      </section>

      <section>
        <h3 className="mb-1 font-medium">
          Spawns{' '}
          {mob.spawns.length > 0 && (
            <Link to="/biomes" search={{ hl: `mob:${mob.id}` }} className="text-xs font-normal text-muted-foreground underline">
              show in the biomes tab
            </Link>
          )}
        </h3>
        {mob.spawns.length === 0 ? (
          <p className="text-muted-foreground">No natural spawns in any biome (structures, spawners, summons or eggs only).</p>
        ) : (
          spawnsByDim.map(([dim, list]) => (
            <div key={dim} className="mb-2">
              <div className="text-xs font-medium text-muted-foreground uppercase">{dim === NOWHERE ? 'Generated nowhere' : dimName(dim)}</div>
              <ul>
                {list.map((s, i) => (
                  // A biome can list one mob twice in a group (BWG's enchanted tangle), so the index is the key.
                  <li key={i} className={cn('flex gap-2', s.disabled && 'text-muted-foreground line-through')} title={s.disabled ? 'A biome picked for disabling (decision 0012)' : undefined}>
                    <Link to="/biomes" search={{ biome: s.biome }} className="min-w-0 flex-1 truncate hover:underline">
                      {pack.biomesById.get(s.biome)?.name ?? s.biome}
                    </Link>
                    <span className="text-xs text-muted-foreground tabular-nums">
                      w{s.weight} · {s.min === s.max ? s.min : `${s.min}-${s.max}`}
                    </span>
                  </li>
                ))}
              </ul>
            </div>
          ))
        )}
      </section>

      <section>
        <h3 className="mb-1 font-medium">Drops</h3>
        {mob.drops.length === 0 ? (
          <p className="text-muted-foreground">Nothing in its loot table.</p>
        ) : (
          <ul className="space-y-0.5">
            {mob.drops.map((d, i) => (
              <li key={i} className="flex items-center gap-2">
                <RefIcon r={{ kind: d.kind === 'tag' ? 'tag' : 'item', id: d.id }} size={20} />
                <Link to="/tree" search={{ item: `${d.kind === 'tag' ? 'tag' : 'item'}:${d.id}` }} className="min-w-0 flex-1 truncate hover:underline">
                  {displayName(pack, { kind: d.kind === 'tag' ? 'tag' : 'item', id: d.id })}
                </Link>
                <span className="text-xs text-muted-foreground tabular-nums">
                  {d.count ?? '1'}
                  {d.chance !== undefined ? ` · ${Math.round(d.chance * 1000) / 10}%` : ''}
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>
      {mob.renderer && <p className="font-mono text-[11px] break-all text-muted-foreground">Renderer: {mob.renderer}</p>}
    </div>
  )
}

// --- Tab -----------------------------------------------------------------------------------

export function MobsTab() {
  const { file, error, missing, load } = useMobsStore()
  useEffect(() => load(), [load])
  if (error) return <ErrorState title="The mob catalogue didn't load" message={error} />
  if (missing)
    return (
      <EmptyState title="No mob catalogue yet">
        Run the dump in game (<code>/mobdump</code>, tools/mob-dump/README.md), then <code>npm run data</code>.
      </EmptyState>
    )
  if (!file) return <Loading>Loading the mobs…</Loading>
  return <MobsView file={file} />
}

function MobsView({ file }: { file: MobsFileT }) {
  const [search, set] = useMobsSearch()
  const q = (search.q ?? '').toLowerCase()
  const listRef = useRef<HTMLDivElement>(null)

  const mods = useMemo(() => [...new Set(file.mobs.map((m) => m.mod))].sort(), [file])
  const groups = useMemo(() => [...new Set(file.mobs.map((m) => m.category))].sort(), [file])
  const dims = useMemo(() => {
    const s = new Set<string>()
    for (const m of file.mobs) for (const d of mobDims(m)) s.add(d)
    return [...s].sort()
  }, [file])

  const shown = useMemo(
    () =>
      file.mobs.filter((m) => {
        if (search.mod && m.mod !== search.mod) return false
        if (search.cat && m.category !== search.cat) return false
        if (search.dim) {
          const d = mobDims(m)
          if (search.dim === NOWHERE ? d.length > 0 : !d.includes(search.dim)) return false
        }
        if (search.model && m.model.kind === 'none') return false
        if (q && !m.name.toLowerCase().includes(q) && !m.id.includes(q)) return false
        return true
      }),
    [file, search.mod, search.cat, search.dim, search.model, q],
  )
  const index = Math.max(
    0,
    shown.findIndex((m) => m.id === search.mob),
  )
  const mob = shown[index]
  const step = (d: number) => {
    if (!shown.length) return
    const next = shown[(index + d + shown.length) % shown.length]
    set({ mob: next.id })
  }

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const t = e.target as HTMLElement
      if (t.closest('input, textarea, select, [contenteditable]')) return
      if (e.key === 'ArrowDown' || e.key === 'ArrowRight' || e.key === 'j') {
        e.preventDefault()
        step(1)
      } else if (e.key === 'ArrowUp' || e.key === 'ArrowLeft' || e.key === 'k') {
        e.preventDefault()
        step(-1)
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  })

  // Keep the selected row in view as the arrows move it.
  useEffect(() => {
    listRef.current?.querySelector('[data-selected="true"]')?.scrollIntoView({ block: 'nearest' })
  }, [mob?.id])

  const select = 'h-8 w-full rounded-md border bg-background px-2 text-sm'
  return (
    <div className="flex h-full min-h-0 flex-col md:flex-row">
      <aside className="flex max-h-[40vh] min-h-0 flex-col border-b md:max-h-none md:w-72 md:shrink-0 md:border-r md:border-b-0">
        <div className="space-y-1.5 border-b p-2">
          <Input placeholder="Search mobs…" value={search.q ?? ''} onChange={(e) => set({ q: e.target.value || undefined })} />
          <div className="grid grid-cols-2 gap-1.5">
            <select className={select} value={search.mod ?? ''} onChange={(e) => set({ mod: e.target.value || undefined })} title="Mod">
              <option value="">Every mod</option>
              {mods.map((m) => (
                <option key={m}>{m}</option>
              ))}
            </select>
            <select className={select} value={search.cat ?? ''} onChange={(e) => set({ cat: e.target.value || undefined })} title="Spawn category">
              <option value="">Every category</option>
              {groups.map((g) => (
                <option key={g}>{g}</option>
              ))}
            </select>
            <select className={select} value={search.dim ?? ''} onChange={(e) => set({ dim: e.target.value || undefined })} title="Spawns in">
              <option value="">Anywhere</option>
              {dims.map((d) => (
                <option key={d} value={d}>
                  {dimName(d)}
                </option>
              ))}
              <option value={NOWHERE}>No natural spawns</option>
            </select>
            <label className="flex items-center gap-1 text-xs text-muted-foreground">
              <input type="checkbox" checked={!!search.model} onChange={(e) => set({ model: e.target.checked || undefined })} />
              With a model
            </label>
          </div>
          <div className="text-xs text-muted-foreground">
            {shown.length} of {file.mobs.length} mobs
            {file.warnings.length > 0 && (
              <span title={file.warnings.join('\n')} className="ml-2 underline decoration-dotted">
                {file.warnings.length} build warnings
              </span>
            )}
          </div>
        </div>
        <div ref={listRef} className="min-h-0 flex-1 overflow-y-auto">
          {shown.map((m) => (
            <button
              key={m.id}
              data-selected={m.id === mob?.id}
              onClick={() => set({ mob: m.id })}
              className={cn('flex w-full items-baseline gap-2 px-3 py-1 text-left text-sm hover:bg-muted', m.id === mob?.id && 'bg-muted font-medium shadow-[inset_2px_0_0_var(--hl)]')}
            >
              <span className="min-w-0 flex-1 truncate">{m.name}</span>
              <span className="shrink-0 text-[10px] text-muted-foreground">{m.model.kind === 'none' ? '—' : m.model.kind === 'geckolib' ? 'geo' : ''}</span>
            </button>
          ))}
        </div>
      </aside>
      {mob ? (
        <div className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto p-3 lg:flex-row lg:overflow-hidden">
          <div className="flex min-h-[360px] flex-col lg:min-h-0 lg:flex-1">
            <div className="flex items-center gap-2 pb-2">
              <Button variant="outline" size="icon-sm" onClick={() => step(-1)} title="Previous (←)">
                <ChevronLeft />
              </Button>
              <span className="text-xs text-muted-foreground tabular-nums">
                {index + 1} / {shown.length}
              </span>
              <Button variant="outline" size="icon-sm" onClick={() => step(1)} title="Next (→)">
                <ChevronRight />
              </Button>
            </div>
            <div className="min-h-0 flex-1">
              <MobViewer mob={mob} />
            </div>
          </div>
          <div className="lg:w-80 lg:shrink-0 lg:overflow-y-auto">
            <Detail mob={mob} />
          </div>
        </div>
      ) : (
        <EmptyState title="No mob matches the filters" />
      )}
    </div>
  )
}
