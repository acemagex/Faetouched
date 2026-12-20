// The biome shots review page (B-024): each biome's candidate screenshots,
// taken in game by zz_biome_shots.js. The pick flow goes through the biomes
// one at a time: choose one of the shots (or mark the biome for disable, or
// flag it for a screenshot taken by hand, saved as
// minecraft/screenshots/<manualFile>), then
// drag the ring to frame the part the bubble shows, and confirm. The list
// below it shows every biome and reopens one in the flow; "Check again" goes
// through the picked biomes in the current filter to keep or change each pick
// (the New shots filter gives the picked biomes shot again by /biome shots reshoot or far, and the Surface
// filter every biome /biome shots surface shot, those marked for disable too). Picks are saved at
// once to visualizer/biome-picks.json by the dev server (vite.config.ts); the
// bubbles show them after the next data build. Each biome shows its worldgen
// conditions (biome-conditions.ts); the overworld balance chart (biome-balance.tsx)
// counts them, and clicking a segment reviews that portion.
import { useEffect, useMemo, useRef, useState, type PointerEvent as ReactPointerEvent } from 'react'
import { Link, useNavigate, useSearch } from '@tanstack/react-router'
import { ArrowLeft, Ban, Camera, Check, ExternalLink, History, Play, RefreshCw, X } from 'lucide-react'
import { cn } from '@/lib/utils'
import { prettyId, usePack } from '@/lib/data'
import { cropBox, manualFile, RING, type Crop, type Pick, type Shot, type ShotsState } from '@/shared/biome-shots'
import { conditions, isClimate, OVERWORLD } from '@/shared/biome-conditions'
import type { Biome } from '@/shared/data'
import type { BiomeShotsSearch } from '@/router'
import { BiomeBalance, STATUSES, type Status } from './biome-balance'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { EmptyState, ErrorState, Loading } from '@/components/states'

const FILTERS = { unpicked: 'To do', fresh: 'New shots', surface: 'Surface', picked: 'Picked', manual: 'Manual', disable: 'Disable', none: 'No shots', all: 'All' } as const
type Filter = keyof typeof FILTERS | 'nopick'
type Entry = NonNullable<ShotsState['log']>['biomes'][string]

const src = (file: string) => `/biome-shots/${file}`

function useShotsSearch() {
  const search = useSearch({ from: '/biome-shots' }) as BiomeShotsSearch
  const navigate = useNavigate({ from: '/biome-shots' })
  const set = (patch: Partial<BiomeShotsSearch>) => navigate({ search: (prev: BiomeShotsSearch) => ({ ...prev, ...patch }), replace: true })
  return [search, set] as const
}

function useShotsState() {
  const [state, setState] = useState<ShotsState>()
  const [error, setError] = useState<string>()
  useEffect(() => {
    fetch('/__biome-shots')
      .then((r) => (r.ok ? (r.json() as Promise<ShotsState>) : Promise.reject(new Error(`${r.status} ${r.statusText}`))))
      .then(setState, (e: unknown) => setError(e instanceof Error ? e.message : String(e)))
  }, [])
  const pick = async (biome: string, pick: Pick | null) => {
    const r = await fetch('/__biome-picks', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ biome, pick }) })
    if (!r.ok) {
      setError(r.status === 409 ? 'biome-picks.json is damaged, so nothing was saved' : `saving the pick failed: ${r.status}`)
      return undefined
    }
    const next = (await r.json()) as ShotsState
    setState(next)
    return next
  }
  return { state, error, pick }
}

/** What a biome still needs: a shot chosen, or its manual screenshot framed. */
function todo(state: ShotsState, id: string, e: Entry) {
  const p = state.picks[id]
  if (!p) return e.shots.some((s) => s.ok) || state.manual.includes(id)
  return p === 'manual' && state.manual.includes(id)
}

/** The images a biome can be shown with: its captured shots, then its manual screenshot if there is one. */
function candidates(state: ShotsState, id: string, e: Entry) {
  const files = e.shots.filter((s) => s.ok).map((s) => ({ file: s.file, shot: s as Shot | undefined }))
  if (state.manual.includes(id)) files.push({ file: manualFile(id), shot: undefined })
  return files
}

/** Whether a key press is the flow's: not typing, no modifier (Alt+Left is the browser's back), no open palette or menu. */
const flowKey = (e: KeyboardEvent) => !(e.target instanceof HTMLInputElement || e.ctrlKey || e.metaKey || e.altKey || document.querySelector('[role="dialog"], [role="menu"]'))

/** The bubble's view of a crop: a circle of the given size. */
function CropPreview({ file, crop, aspect, size }: { file: string; crop: Crop; aspect: number; size: number }) {
  const box = cropBox(crop, aspect, size / 2, size / 2, size / 2)
  return (
    <div className="relative shrink-0 overflow-hidden rounded-full border bg-muted" style={{ width: size, height: size }}>
      <img src={src(file)} alt="" className="absolute max-w-none" style={{ left: box.x, top: box.y, width: box.width, height: box.height }} />
    </div>
  )
}

/** The chosen image with a fixed-size ring to drag; the area outside the ring is dimmed. */
function Framer({ file, initial, onConfirm, onBack }: { file: string; initial?: Crop; onConfirm(crop: Crop): void; onBack(): void }) {
  const [aspect, setAspect] = useState<number>()
  const [crop, setCrop] = useState<Crop>(initial ?? { x: 0.5, y: 0.5 })
  const area = useRef<HTMLDivElement>(null)
  const dragging = useRef(false)
  // The ring stays inside the image: half its width (as a fraction of the image's) from each side.
  const halfW = aspect ? RING / aspect / 2 : 0
  const clamp = (c: Crop): Crop => ({ x: Math.min(1 - halfW, Math.max(halfW, c.x)), y: Math.min(1 - RING / 2, Math.max(RING / 2, c.y)) })
  useEffect(() => {
    if (aspect) setCrop((c) => clamp(c))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [aspect])

  const moveTo = (e: ReactPointerEvent) => {
    const r = area.current!.getBoundingClientRect()
    setCrop(clamp({ x: (e.clientX - r.left) / r.width, y: (e.clientY - r.top) / r.height }))
  }
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (!flowKey(e)) return
      const step = e.shiftKey ? 0.1 : 0.02
      const nudge = { ArrowLeft: [-step, 0], ArrowRight: [step, 0], ArrowUp: [0, -step], ArrowDown: [0, step] }[e.key]
      if (nudge) setCrop((c) => clamp({ x: c.x + nudge[0], y: c.y + nudge[1] }))
      else if (e.key === 'Enter' && !e.repeat) onConfirm(crop)
      else if (e.key === 'Escape') onBack()
      else if (!/^[0-9]$/.test(e.key)) return // digits stop here: 1-4 would switch tabs mid-framing
      e.preventDefault()
    }
    window.addEventListener('keydown', onKey, true) // before the app's shortcuts (1-4 switch tabs)
    return () => window.removeEventListener('keydown', onKey, true)
  })

  return (
    <div className="flex min-h-0 flex-1 flex-col items-center gap-3">
      <div
        ref={area}
        className="relative max-h-full cursor-move touch-none overflow-hidden rounded-md select-none"
        style={{ aspectRatio: aspect ?? 16 / 9, width: `min(100%, calc((100vh - 13rem) * ${aspect ?? 16 / 9}))` }}
        onPointerDown={(e) => {
          dragging.current = true
          e.currentTarget.setPointerCapture(e.pointerId)
          moveTo(e)
        }}
        onPointerMove={(e) => dragging.current && moveTo(e)}
        onPointerUp={() => (dragging.current = false)}
      >
        <img src={src(file)} alt="" draggable={false} className="size-full" onLoad={(e) => setAspect(e.currentTarget.naturalWidth / e.currentTarget.naturalHeight)} />
        {aspect && (
          <div
            className="pointer-events-none absolute rounded-full border-2 border-white shadow-[0_0_0_9999px_rgb(0_0_0/0.55)]"
            style={{ left: `${(crop.x - halfW) * 100}%`, top: `${(crop.y - RING / 2) * 100}%`, width: `${halfW * 200}%`, height: `${RING * 100}%` }}
          />
        )}
      </div>
      <div className="flex items-center gap-3">
        {aspect && <CropPreview file={file} crop={crop} aspect={aspect} size={72} />}
        <Button variant="ghost" onClick={onBack}>
          <ArrowLeft /> Back <kbd className="text-muted-foreground">Esc</kbd>
        </Button>
        <Button onClick={() => onConfirm(crop)} disabled={!aspect}>
          <Check /> Confirm <kbd className="opacity-70">Enter</kbd>
        </Button>
        <span className="text-xs text-muted-foreground">Drag the ring, or use the arrow keys (Shift for bigger steps).</span>
      </div>
    </div>
  )
}

/**
 * How common each condition is in one dimension: among all its biomes, and
 * among the ones kept so far (picked or flagged manual; not those marked for
 * disable).
 */
interface DimCoverage {
  total: number
  kept: number
  words: Map<string, { all: number; kept: number }>
}

function coverageOf(state: ShotsState, biomes: [string, Entry][], biomeOf: (id: string) => Biome | undefined) {
  const byDim = new Map<string, DimCoverage>()
  for (const [id, e] of biomes) {
    const dim = e.dim ?? ''
    const c = byDim.get(dim) ?? { total: 0, kept: 0, words: new Map() }
    byDim.set(dim, c)
    const p = state.picks[id]
    const kept = !!p && p !== 'disable'
    c.total++
    if (kept) c.kept++
    for (const w of conditions(biomeOf(id))) {
      const n = c.words.get(w) ?? { all: 0, kept: 0 }
      c.words.set(w, n)
      n.all++
      if (kept) n.kept++
    }
  }
  return byDim
}

/** Kept biomes needed before shares are compared: with fewer, every condition would look lacking. */
const MIN_KEPT = 10

/** A condition is lacking when the kept biomes have it at under half the rate all of the dimension's biomes do. */
function lacking(c: DimCoverage | undefined, w: string) {
  const n = c?.words.get(w)
  if (!c || !n || c.kept < MIN_KEPT) return undefined
  const keptShare = n.kept / c.kept
  const allShare = n.all / c.total
  const pct = (x: number) => `${Math.round(x * 100)}%`
  const detail = `kept: ${n.kept} of ${c.kept} (${pct(keptShare)}); all in this dimension: ${n.all} of ${c.total} (${pct(allShare)})`
  return { short: keptShare < allShare / 2, detail }
}

function Conditions({ biome, coverage }: { biome: Biome | undefined; coverage?: DimCoverage }) {
  const words = conditions(biome)
  const climate = biome?.climate ? `Temperature ${biome.climate.temperature}, downfall ${biome.climate.downfall}. ` : ''
  if (!words.length) return null
  return (
    <span className="inline-flex flex-wrap gap-1">
      {words.map((w) => {
        const l = lacking(coverage, w)
        return (
          <span
            key={w}
            className={cn(
              'rounded px-1.5 text-[11px]',
              isClimate(w) ? 'bg-hl/20 text-foreground' : 'bg-muted text-muted-foreground',
              l?.short && 'font-medium text-foreground ring-1 ring-amber-500',
            )}
            title={`${climate}${l?.short ? 'Lacking among the kept biomes. ' : ''}${l?.detail ?? `Kept biomes are compared once ${MIN_KEPT} are picked.`}`}
          >
            {l?.short && '▲ '}
            {w}
          </span>
        )
      })}
    </span>
  )
}

/** The keys that choose a shot in the flow, in order (a reshoot has twelve, far eight). */
const SHOT_KEYS = '1234567890-='

const shotWord = (i: number) => (i < 0 ? 'an earlier shot' : `shot ${SHOT_KEYS[i] ?? i + 1}`)

/** A pick in words, for the flow's header when checking a biome again. */
const pickWords = (p: Pick | undefined, state: ShotsState, id: string, entry: Entry) =>
  !p ? 'not picked' : p === 'disable' ? 'marked for disable' : p === 'manual' ? 'manual' : `${shotWord(candidates(state, id, entry).findIndex((f) => f.file === p.file))}, framed`

/** One biome in the pick flow: choose one of its images (or mark it for disable or a manual screenshot), then frame it. */
function PickFlow({
  id,
  name,
  biome,
  coverage,
  entry,
  state,
  progress,
  redo,
  onSave,
  onKeep,
  onClose,
}: {
  id: string
  name: string
  biome: Biome | undefined
  /** Its dimension's coverage, to mark the conditions the kept biomes lack. */
  coverage: DimCoverage | undefined
  entry: Entry
  state: ShotsState
  progress: string
  /** Checking picks again: the current pick is shown and can be kept as it is. */
  redo: boolean
  onSave(pick: Pick): void
  onKeep(): void
  onClose(): void
}) {
  const current = state.picks[id]
  const files = candidates(state, id, entry)
  const cols = files.length > 4 ? 4 : 2
  // A manual screenshot waiting to be framed opens straight in the framer (not when checking again: the grid shows the choice).
  const [chosen, setChosen] = useState<string | undefined>(!redo && current === 'manual' && state.manual.includes(id) ? manualFile(id) : undefined)
  useEffect(() => {
    if (chosen) return
    const onKey = (e: KeyboardEvent) => {
      if (e.repeat || !flowKey(e)) return // a held key must not run on through the next biomes
      const n = SHOT_KEYS.indexOf(e.key)
      const key = e.key.toLowerCase()
      if (n >= 0 && n < files.length) setChosen(files[n].file)
      else if (key === 'd') onSave('disable')
      else if (key === 'm') onSave('manual')
      else if (key === 'k' && redo && current) onKeep()
      else if (e.key === 'Escape') onClose()
      else if (!/^[0-9]$/.test(e.key)) return // digits stop here: past the last shot, 1-4 would switch tabs
      e.preventDefault()
    }
    window.addEventListener('keydown', onKey, true) // before the app's shortcuts (1-4 switch tabs)
    return () => window.removeEventListener('keydown', onKey, true)
  })

  return (
    <div className="flex h-full flex-col gap-3 p-3">
      <div className="flex flex-wrap items-baseline gap-x-3 gap-y-1">
        <Button variant="ghost" size="sm" onClick={onClose}>
          <X /> Close
        </Button>
        <span className="text-lg font-medium">{name}</span>
        <span className="font-mono text-xs text-muted-foreground">{id}</span>
        <span className="text-xs text-muted-foreground">{entry.dim ? prettyId(entry.dim) : ''}</span>
        <Conditions biome={biome} coverage={coverage} />
        {entry.notes.length > 0 && <span className="text-xs text-muted-foreground">{entry.notes.join('; ')}</span>}
        {redo && <span className="rounded bg-muted px-1.5 text-sm">Now: {pickWords(current, state, id, entry)}</span>}
        <span className="ml-auto text-sm text-muted-foreground tabular-nums">{progress}</span>
      </div>
      {chosen ? (
        <Framer
          key={chosen}
          file={chosen}
          initial={typeof current === 'object' && current.file === chosen ? current.crop : undefined}
          // Three decimals (under a pixel) keep biome-picks.json readable.
          onConfirm={(crop) => onSave({ file: chosen, crop: { x: Math.round(crop.x * 1000) / 1000, y: Math.round(crop.y * 1000) / 1000 } })}
          onBack={() => setChosen(undefined)}
        />
      ) : (
        <div className="flex min-h-0 flex-1 flex-col items-center gap-3">
          {/* Four shots in two rows; a reshoot's twelve and far's eight in rows of four, one row per place. */}
          <div
            className={cn('grid gap-3', cols === 4 ? 'grid-cols-4' : 'grid-cols-2')}
            style={{ width: `min(100%, calc((100vh - 14rem) / ${Math.ceil(files.length / cols)} * 16 / 9 * ${cols}))` }}
          >
            {files.map((f, i) => (
              <button
                key={f.file}
                className={cn(
                  'relative aspect-video overflow-hidden rounded-md border bg-muted outline-offset-2 hover:outline-3 hover:outline-hl',
                  typeof current === 'object' && current.file === f.file && 'outline-3 outline-hl/60',
                )}
                onClick={() => setChosen(f.file)}
                title={f.shot ? `spot ${f.shot.spot} · ${f.shot.mode} · yaw ${f.shot.yaw}°, ${f.shot.pitch}° down` : 'The manual screenshot'}
              >
                <img src={src(f.file)} alt="" className="size-full object-cover" />
                <span className="absolute top-1.5 left-1.5 rounded bg-black/60 px-1.5 text-sm text-white">{SHOT_KEYS[i] ?? i + 1}</span>
                {!f.shot && <span className="absolute top-1.5 right-1.5 rounded bg-black/60 px-1.5 text-xs text-white">manual</span>}
                {f.shot?.rendered === 'timeout' && <span className="absolute right-1.5 bottom-1.5 rounded bg-black/60 px-1.5 text-xs text-white">still rendering</span>}
              </button>
            ))}
          </div>
          <div className="flex items-center gap-3">
            {redo && current && (
              <Button onClick={onKeep} title="Leave this pick as it is and go to the next">
                <Check /> Keep as is <kbd className="opacity-70">K</kbd>
              </Button>
            )}
            <Button variant={current === 'disable' ? 'secondary' : 'outline'} onClick={() => onSave('disable')} title="The biome is to be turned off in the worldgen: no picture">
              <Ban /> Mark for disable <kbd className="text-muted-foreground">D</kbd>
            </Button>
            <Button variant={current === 'manual' ? 'secondary' : 'ghost'} onClick={() => onSave('manual')} title={`None of these: take one by hand and save it as minecraft/screenshots/${manualFile(id)}`}>
              <Camera /> Manual <kbd className="text-muted-foreground">M</kbd>
            </Button>
            <span className="text-xs text-muted-foreground">Click a shot or press its key.</span>
          </div>
        </div>
      )}
    </div>
  )
}

function ShotThumb({ shot, picked, onOpen }: { shot: Shot; picked: boolean; onOpen(): void }) {
  return (
    <figure className="w-60 shrink-0">
      <button
        className={cn('block aspect-video w-full overflow-hidden rounded-md border bg-muted outline-offset-2', picked ? 'outline-3 outline-hl' : 'hover:outline-2 hover:outline-hl/50')}
        onClick={onOpen}
        title={picked ? 'The picked shot (click to frame it again)' : 'Pick and frame this shot'}
      >
        {shot.ok ? <img src={src(shot.file)} alt="" loading="lazy" className="size-full object-cover" /> : <span className="text-xs text-muted-foreground">not captured</span>}
      </button>
      <figcaption className="mt-1 flex items-center gap-1 text-[11px] text-muted-foreground">
        <span className="truncate">
          spot {shot.spot} · {shot.mode} · yaw {shot.yaw}°, {shot.pitch}° down{shot.rendered === 'timeout' ? ' · still rendering' : ''}
        </span>
        {shot.ok && (
          <a href={src(shot.file)} target="_blank" rel="noreferrer" className="ml-auto shrink-0 hover:text-foreground" title="Open full size">
            <ExternalLink className="size-3" />
          </a>
        )}
      </figcaption>
    </figure>
  )
}

export function BiomeShotsPage() {
  const pack = usePack()
  const [search, set] = useShotsSearch()
  const { state, error, pick } = useShotsState()
  const [rebuilding, setRebuilding] = useState(false)
  const [done, setDone] = useState<string>()
  const filter: Filter = search.filter ?? 'unpicked'
  const nameOf = (id: string) => pack.biomesById.get(id)?.name ?? prettyId(id)

  // Every biome in the order the flow and the list go through them.
  const ordered = useMemo(
    () => (state?.log ? Object.entries(state.log.biomes).sort(([a, ea], [b, eb]) => (ea.dim ?? '').localeCompare(eb.dim ?? '') || a.localeCompare(b)) : []),
    [state],
  )
  const hasTag = (id: string, e: Entry) => !search.tag || (e.dim === OVERWORLD && conditions(pack.biomesById.get(id)).includes(search.tag))
  const hasText = (id: string) => (search.q ?? '').toLowerCase().split(/\s+/).filter(Boolean).every((w) => `${id} ${nameOf(id)}`.toLowerCase().includes(w))
  const matches = (s: ShotsState, f: Filter, id: string, e: Entry) => {
    const p = s.picks[id]
    const shots = e.shots.some((x) => x.ok)
    if (f === 'unpicked') return todo(s, id, e)
    if (f === 'fresh') return typeof p === 'object' && p.file !== manualFile(id) && !e.shots.some((x) => x.file === p.file)
    if (f === 'surface') return (e.surface ?? 0) > 0
    if (f === 'picked') return typeof p === 'object'
    if (f === 'manual') return p === 'manual'
    if (f === 'disable') return p === 'disable'
    if (f === 'none') return !shots
    if (f === 'nopick') return !p
    return true
  }
  const rows = useMemo(() => {
    if (!state) return []
    return ordered.filter(([id, e]) => hasText(id) && hasTag(id, e) && matches(state, filter, id, e))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [ordered, state, pack, filter, search.q, search.tag])
  // Recounted on every saved pick, so the lacking marks follow the picking.
  const coverage = useMemo(() => (state ? coverageOf(state, ordered, (id) => pack.biomesById.get(id)) : new Map<string, DimCoverage>()), [state, ordered, pack])

  if (error) return <ErrorState title="The shots could not be loaded or saved." message={error.startsWith('biome-picks') ? `${error}.` : `${error}. The review page needs the dev server (npm run dev).`} />
  if (!state) return <Loading>Loading the shots…</Loading>
  if (state.picksBroken) return <ErrorState title="The picks could not be read." message="visualizer/biome-picks.json is damaged, so nothing can be saved over it. Repair it (git has the last committed copy) and reload." />
  if (!state.log)
    return (
      <EmptyState title="No shots yet.">
        Take them in game: in a test world with cheats on, run /biome shots start (minecraft/kubejs/server_scripts/zz_biome_shots.js). The run log appears in minecraft/local/visualizer/biome-shots.json.
      </EmptyState>
    )

  const left = ordered.filter(([id, e]) => todo(state, id, e))
  const pickable = ordered.filter(([id, e]) => e.shots.some((s) => s.ok) || state.manual.includes(id)).length
  // The next biome still to do after `after` in the list order (wrapping), or the first one.
  const nextTodo = (s: ShotsState, after?: string) => {
    const i = after ? ordered.findIndex(([id]) => id === after) : -1
    const rest = [...ordered.slice(i + 1), ...ordered.slice(0, i + 1)]
    return rest.find(([id, e]) => id !== after && todo(s, id, e))?.[0]
  }
  // Checking again: the picked biomes the list shows (from To do, which lists none, every picked biome),
  // in list order from the first; the pass ends at the last (no wrapping).
  const inCheck = (s: ShotsState, id: string, e: Entry) => !!s.picks[id] && hasText(id) && hasTag(id, e) && (filter === 'unpicked' || matches(s, filter, id, e))
  const picked = ordered.filter(([id, e]) => inCheck(state, id, e))
  const nextPicked = (s: ShotsState, after?: string) => {
    const i = after ? ordered.findIndex(([id]) => id === after) : -1
    return ordered.slice(i + 1).find(([id, e]) => inCheck(s, id, e))?.[0]
  }
  const open = (id: string | undefined, redo?: boolean) => {
    setDone(id ? undefined : redo ? 'Checked them all again.' : 'Nothing left to pick.')
    set({ biome: id, redo: (id && redo) || undefined })
  }
  // The overworld's biomes for the chart, and what the review decided for each.
  const statusOf = (id: string): Status => {
    const p = state.picks[id]
    return !p ? 'open' : p === 'manual' ? 'manual' : p === 'disable' ? 'disable' : 'kept'
  }
  const balance = ordered.filter(([, e]) => e.dim === OVERWORLD).map(([id]) => ({ id, status: statusOf(id), words: conditions(pack.biomesById.get(id)) }))
  const FILTER_OF: Record<Status, NonNullable<BiomeShotsSearch['filter']>> = { kept: 'picked', manual: 'manual', disable: 'disable', open: 'nopick' }
  // A decided portion opens straight in the flow; undecided ones may have no shots, so they only list.
  const review = (word: string, status: Status) => {
    const first = status === 'open' ? undefined : balance.find((b) => b.status === status && b.words.includes(word) && hasText(b.id))?.id
    setDone(undefined)
    set({ tag: word, filter: FILTER_OF[status], biome: first, redo: first ? true : undefined })
  }
  const statusOfFilter = (Object.keys(FILTER_OF) as Status[]).find((k) => FILTER_OF[k] === filter)
  const redoAt = search.biome ? picked.findIndex(([id]) => id === search.biome) : -1
  const rebuild = async () => {
    setRebuilding(true)
    await fetch('/__data/rebuild', { method: 'POST' }).catch(() => undefined)
    location.reload()
  }

  const flowEntry = search.biome ? state.log.biomes[search.biome] : undefined
  if (search.biome && flowEntry)
    return (
      <PickFlow
        key={search.biome}
        id={search.biome}
        name={nameOf(search.biome)}
        biome={pack.biomesById.get(search.biome)}
        coverage={coverage.get(flowEntry.dim ?? '')}
        entry={flowEntry}
        state={state}
        progress={
          search.redo
            ? `checking again: ${picked.length - Math.max(redoAt, 0)} left`
            : `${pickable - left.length} of ${pickable} done · ${left.length} left`
        }
        redo={!!search.redo}
        onSave={async (p) => {
          const next = await pick(search.biome!, p)
          if (next) open(search.redo ? nextPicked(next, search.biome) : nextTodo(next, search.biome), search.redo)
        }}
        onKeep={() => open(nextPicked(state, search.biome), true)}
        onClose={() => set({ biome: undefined, redo: undefined })}
      />
    )

  return (
    <div className="flex h-full flex-col">
      <div className="flex flex-wrap items-center gap-2 border-b px-3 py-1.5 text-sm">
        <Link to="/biomes" className="flex items-center gap-1 rounded-md px-2 py-1 text-muted-foreground hover:bg-muted hover:text-foreground">
          <ArrowLeft className="size-4" /> Biomes
        </Link>
        <Button size="sm" onClick={() => open(nextTodo(state))} disabled={left.length === 0}>
          <Play /> {left.length ? `Pick (${left.length} left)` : 'All picked'}
        </Button>
        <Button variant="outline" size="sm" onClick={() => open(nextPicked(state), true)} disabled={picked.length === 0} title="Go through the picked biomes listed here (from To do, every picked biome), and keep or change each pick">
          <History /> Check again ({picked.length})
        </Button>
        <div className="flex gap-1">
          {(Object.keys(FILTERS) as (keyof typeof FILTERS)[]).map((f) => (
            <Button key={f} variant={f === filter ? 'secondary' : 'ghost'} size="sm" onClick={() => set({ filter: f === 'unpicked' ? undefined : f })}>
              {FILTERS[f]} <span className="text-muted-foreground tabular-nums">{ordered.filter(([id, e]) => hasText(id) && hasTag(id, e) && matches(state, f, id, e)).length}</span>
            </Button>
          ))}
        </div>
        {search.tag && (
          <Button variant="secondary" size="sm" onClick={() => set({ tag: undefined, filter: filter === 'nopick' ? undefined : search.filter })} title="Show every biome again">
            {search.tag}
            {filter === 'nopick' ? ` · ${STATUSES.open}` : ''} <X />
          </Button>
        )}
        <Input data-search className="max-w-xs" placeholder="Search biomes…" value={search.q ?? ''} onChange={(e) => set({ q: e.target.value || undefined })} />
        <span className="ml-auto text-xs whitespace-nowrap text-muted-foreground">Picks show on the bubbles after a rebuild.</span>
        <Button variant="outline" size="sm" onClick={rebuild} disabled={rebuilding}>
          <RefreshCw className={cn(rebuilding && 'animate-spin')} /> Rebuild
        </Button>
      </div>
      {done && <div className="border-b bg-muted px-3 py-2 text-sm">{done} Rebuild to see the pictures on the bubbles.</div>}
      <div className="min-h-0 flex-1 overflow-y-auto">
        <BiomeBalance
          biomes={balance}
          isLacking={(w) => !!lacking(coverage.get(OVERWORLD), w)?.short}
          selected={search.tag ? { word: search.tag, status: statusOfFilter } : undefined}
          onPick={review}
        />
        {rows.length === 0 && <EmptyState title="Nothing here." />}
        {rows.map(([id, e]) => {
          const p = state.picks[id]
          return (
            <div key={id} className="flex gap-4 border-b px-3 py-3">
              <div className="w-56 shrink-0 text-sm">
                <div className="flex items-start gap-2">
                  {typeof p === 'object' && <PickedPreview file={p.file} crop={p.crop} />}
                  <div className="min-w-0">
                    <button className="text-left font-medium hover:underline" onClick={() => open(id, !!p && !todo(state, id, e))} title="Open in the pick flow">
                      {nameOf(id)}
                    </button>
                    <div className="truncate font-mono text-[11px] text-muted-foreground">{id}</div>
                    <div className="mt-1 text-xs text-muted-foreground">
                      {e.dim ? prettyId(e.dim) : ''} · {e.status}
                    </div>
                    <div className="mt-1">
                      <Conditions biome={pack.biomesById.get(id)} coverage={coverage.get(e.dim ?? '')} />
                    </div>
                  </div>
                </div>
                {e.notes.length > 0 && <div className="mt-1 text-xs text-muted-foreground">{e.notes.join('; ')}</div>}
                <div className="mt-2 flex gap-1">
                  <Button variant={p === 'manual' ? 'secondary' : 'outline'} size="sm" onClick={() => pick(id, 'manual')} title={`Take this one by hand; save it as minecraft/screenshots/${manualFile(id)}`}>
                    <Camera /> Manual
                  </Button>
                  <Button variant={p === 'disable' ? 'secondary' : 'outline'} size="sm" onClick={() => pick(id, 'disable')} title="The biome is to be turned off in the worldgen: no picture">
                    <Ban /> Disable
                  </Button>
                  {p && (
                    <Button variant="ghost" size="sm" onClick={() => pick(id, null)}>
                      <X /> Clear
                    </Button>
                  )}
                </div>
                {p === 'manual' && (
                  <div className="mt-1 text-[11px] text-muted-foreground">
                    {state.manual.includes(id) ? 'Manual screenshot found: open the biome to frame it.' : <>Save it as <span className="font-mono break-all">{manualFile(id)}</span> in minecraft/screenshots/.</>}
                  </div>
                )}
              </div>
              <div className="flex min-w-0 flex-wrap gap-3">
                {e.shots.length === 0 && <span className="self-center text-sm text-muted-foreground">No shots ({e.status}).</span>}
                {e.shots.map((s) => (
                  <ShotThumb key={s.file} shot={s} picked={typeof p === 'object' && p.file === s.file} onOpen={() => s.ok && open(id, !!p && !todo(state, id, e))} />
                ))}
              </div>
            </div>
          )
        })}
      </div>
    </div>
  )
}

/** A picked shot's crop as the bubble shows it (the aspect is read once the image loads). */
function PickedPreview({ file, crop }: { file: string; crop: Crop }) {
  const [aspect, setAspect] = useState<number>()
  if (!aspect) return <img src={src(file)} alt="" className="hidden" onLoad={(e) => setAspect(e.currentTarget.naturalWidth / e.currentTarget.naturalHeight)} />
  return <CropPreview file={file} crop={crop} aspect={aspect} size={40} />
}
