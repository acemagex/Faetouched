// The plot: plants set on tiles, a slider through the garden's time, who helps or hinders whom, and the harvest. All of it
// is a run of the garden's own rules (plot.ts, rules.ts) that starts again at each change; the slider picks a second of it.
import { useDeferredValue, useEffect, useId, useMemo, useRef, useState, type ReactNode } from 'react'
import { Bug, CircleDashed, Droplet, Droplets, Eraser, Flag, Heart, Minus, MousePointer2, Pause, Play, Plus, Scissors, SkipForward, Sparkles, Sprout, Wheat, type LucideIcon } from 'lucide-react'
import { CONTROL, IconButton } from '@/components/editor/controls'
import { Button } from '@/components/ui/button'
import { Switch } from '@/components/ui/switch'
import { cn } from '@/lib/utils'
import { LookPicture, lookOf, lookOfWeed, useDesk } from './desk'
import { idOf, nameOf, PACK } from './garden'
import { boardIndex, harvestAt, LEAST, MOST, round, runPlot, shownMana, startPlot, tierOf, tileKey, type EventKind, type Frame, type Harvest, type Plot, type Run, type Tile } from './plot'
import { CAN, drain, ripe, stageOf, TPS, type Cell } from './rules'
import { allTies, tiesOn, type Tie, type Tone } from './why'

type Brush = 'look' | 'plant' | 'bred' | 'ring' | 'weed' | 'pest' | 'clear'

const clock = (second: number) => `${Math.floor(second / 60)}:${String(Math.floor(second % 60)).padStart(2, '0')}`
const SELECT = cn(CONTROL, 'h-7 w-auto text-xs [&_option]:bg-popover [&_option]:text-popover-foreground')

/** How the ties are told apart: by mark and word, and by colour besides. */
const TONES: Record<Tone, { icon: LucideIcon; word: string; look: string }> = {
  helps: { icon: Plus, word: 'Helps', look: 'border-raw bg-card text-raw' },
  hinders: { icon: Minus, word: 'Hinders', look: 'border-destructive bg-card text-destructive' },
  breeds: { icon: Heart, word: 'Breeds', look: 'border-tag bg-card text-tag' },
}
const EVENT_ICONS: Record<EventKind, LucideIcon> = { ripe: Wheat, dry: Droplet, wilted: Minus, eaten: Bug, cross: Heart, seed: Sprout, harvest: Scissors, weed: Sprout, cut: Scissors, pest: Bug, won: Flag }

export function PlotView() {
  const desk = useDesk()
  const { plot, changePlot, checked, words, opened } = desk
  const set = (next: Partial<Plot>, what: string, key?: string) => changePlot((p) => ({ ...p, ...next }), what, key)
  const later = useDeferredValue(useMemo(() => ({ data: checked.data, plot, words }), [checked.data, plot, words]))
  const run = useMemo(() => runPlot(later.data, later.plot, later.words), [later])

  const [second, setSecond] = useState(0)
  const [playing, setPlaying] = useState(false)
  const [speed, setSpeed] = useState(10)
  const now = Math.min(second, run.length)
  usePlay(playing, speed, run.length, now, setSecond, () => setPlaying(false))
  const frame = run.frames[now]
  const last = run.frames[run.length]

  const [brush, setBrush] = useState<Brush>('look')
  const [chosen, setChosen] = useState<{ plant: string; when: string | undefined }>()
  // the brush is the open plant until another is chosen
  const plant = (chosen?.when === opened ? chosen?.plant : undefined) ?? (opened ? idOf(PACK, opened) : [...checked.data.species.keys()][0])
  const weeds = [...checked.data.weeds.keys()]
  const pests = [...checked.data.pests.keys()]
  const [weed, setWeed] = useState(weeds[0])
  const [pest, setPest] = useState(pests[0])
  const [at, setAt] = useState<{ x: number; z: number } | null>({ x: 1, z: 1 })

  const use = (x: number, z: number) => {
    setAt({ x, z })
    const key = tileKey(x, z)
    const tile: Tile = plot.tiles[key] ?? {}
    const put = (next: Tile, what: string) => {
      const { [key]: _, ...others } = plot.tiles
      set({ tiles: Object.keys(next).length === 0 ? others : { ...others, [key]: next } }, what)
    }
    if ((brush === 'plant' || brush === 'bred') && plant) put({ ...(tile.ring && { ring: true }), plant: { id: plant, bred: brush === 'bred' ? 1 : 0 } }, `Plant ${words.plant(plant)}`)
    if (brush === 'ring') {
      const { ring, ...bare } = tile
      put(ring ? bare : { ...bare, ring: true }, ring ? 'Take the fairy ring away' : 'Fairy ring')
    }
    if (brush === 'weed' && weed) put({ ...(tile.ring && { ring: true }), weed }, `Weed ${words.weed(weed)}`)
    if (brush === 'pest' && pest && tile.plant) put({ ...tile, pest: { type: pest, at: Math.max(1, now) } }, `Pest ${words.pest(pest)}`)
    if (brush === 'clear') put({}, 'Clear a tile')
  }
  // of the plot that was played: after a change of its size, that is for a moment still the one before
  const tile = at && at.x < later.plot.width && at.z < later.plot.depth ? boardIndex(later.plot, at.x, at.z) : null

  const brushes: { id: Brush; icon: LucideIcon; label: string; about: string }[] = [
    { id: 'look', icon: MousePointer2, label: 'Look', about: 'Click a tile to see what acts on it' },
    { id: 'plant', icon: Sprout, label: 'Plant', about: 'From a seed brought along' },
    { id: 'bred', icon: Heart, label: 'Bred plant', about: 'From a seed bred in this garden: watering does not speed it, and grown up, it can win' },
    { id: 'ring', icon: CircleDashed, label: 'Fairy ring', about: 'What grows from it counts twice in a harvest' },
    { id: 'weed', icon: Sprout, label: 'Weed', about: 'It drinks from the plants beside it' },
    { id: 'pest', icon: Bug, label: 'Pest', about: 'It reaches the plant at the moment shown, and eats' },
    { id: 'clear', icon: Eraser, label: 'Clear', about: 'Empties the tile' },
  ]
  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center gap-1" role="group" aria-label="What a click on a tile does">
        {brushes.map(({ id, icon: Icon, label, about }) => (
          <Button key={id} size="xs" variant={brush === id ? 'default' : 'outline'} aria-pressed={brush === id} title={about} onClick={() => setBrush(id)}>
            <Icon />
            {label}
          </Button>
        ))}
      </div>
      <div className="flex min-h-7 flex-wrap items-center gap-2 text-xs text-muted-foreground">
        {(brush === 'plant' || brush === 'bred') && (
          <select aria-label="Which plant" className={SELECT} value={plant} onChange={(e) => setChosen({ plant: e.target.value, when: opened })}>
            {[...checked.data.species.keys()].map((id) => (
              <option key={id} value={id}>
                {words.plant(id)}
              </option>
            ))}
            {plant && !checked.data.species.has(plant) && <option value={plant}>{words.plant(plant)} (has a mistake)</option>}
          </select>
        )}
        {brush === 'weed' && <Pick label="Which weed" all={weeds} value={weed} called={words.weed} onPick={setWeed} />}
        {brush === 'pest' && <Pick label="Which pest" all={pests} value={pest} called={words.pest} onPick={setPest} />}
        {brushes.find((b) => b.id === brush)!.about}
        {brush === 'pest' && ` (${clock(Math.max(1, now))})`}.
      </div>

      <Board run={run} frame={frame} plot={later.plot} selected={tile} onUse={use} />

      <Time run={run} now={now} playing={playing} speed={speed} onSeek={setSecond} onPlay={() => (!playing && now >= run.length && setSecond(0), setPlaying(!playing))} onSpeed={setSpeed} />
      {run.unknown.length > 0 && (
        <p role="alert" className="text-sm text-destructive">
          Left out of the plot: {run.unknown.map((id) => (nameOf(PACK, id)! in desk.garden.species ? `${words.plant(id)}, which has something to put right` : `${words.plant(id)}, which the garden no longer has`)).join('; ')}.
        </p>
      )}

      <div className="flex flex-wrap gap-x-5 gap-y-1 text-sm">
        <span title="A harvest pays for crossbreeding">
          Mana <b className="tabular-nums">{shownMana(frame.mana)}</b>
        </span>
        <span>
          Can <b className="tabular-nums">{frame.can}</b> of {checked.data.settings.caps[CAN]}
        </span>
        <span>
          Seeds bred <b>{frame.hand.length === 0 ? 'none' : frame.hand.map((h) => `${h.count} ${words.plant(h.id)}`).join(', ')}</b>
        </span>
      </div>

      {tile !== null && <TileCard frame={frame} tile={tile} />}
      <div className="grid gap-3 sm:grid-cols-2">
        <HarvestCard title={now === run.length ? `The harvest at the end, ${clock(now)}` : `Harvested now, at ${clock(now)}`} frame={frame} />
        {now < run.length && <HarvestCard title={`The harvest at the end, ${clock(run.length)}`} frame={last} />}
      </div>
      <Events run={run} now={now} onGo={(e) => (setSecond(Math.ceil(e.second)), e.tile !== null && setAt({ x: (e.tile % frame.width) - 1, z: Math.floor(e.tile / frame.width) - 1 }))} />
      <Tending plot={plot} run={run} onSet={set} onStart={() => changePlot(() => startPlot(checked.data), 'The first plot again')} />
    </div>
  )
}

function Pick({ label, all, value, called, onPick }: { label: string; all: readonly string[]; value: string | undefined; called(id: string): string; onPick(id: string): void }) {
  return (
    <select aria-label={label} className={SELECT} value={value} onChange={(e) => onPick(e.target.value)}>
      {all.map((id) => (
        <option key={id} value={id}>
          {called(id)}
        </option>
      ))}
    </select>
  )
}

/** Moves the slider while it plays: `speed` garden seconds a second. */
function usePlay(playing: boolean, speed: number, length: number, now: number, onSecond: (s: number) => void, onEnd: () => void) {
  const from = useRef(now)
  from.current = now
  const end = useRef(onEnd)
  end.current = onEnd
  useEffect(() => {
    if (!playing) return
    const every = Math.max(50, 1000 / speed)
    const step = (speed * every) / 1000
    let whole = from.current
    let set = from.current
    const timer = setInterval(() => {
      // moved by hand meanwhile: on from there
      if (from.current !== set) whole = from.current
      whole += step
      set = Math.min(length, Math.floor(whole))
      onSecond(set)
      if (set >= length) end.current()
    }, every)
    return () => clearInterval(timer)
  }, [playing, speed, length, onSecond])
}

// ---- the board -----------------------------------------------------------------------------------------------------------

/** The edge is drawn this wide, against a tile of 1: nothing is planted there, but weeds come up. */
const EDGE = 0.42
const EMPTY_CELL: Cell = { edge: false, ring: false, weed: null, plant: null }

/** The middle of the n-th column or row, in tiles. */
const middle = (n: number, tiles: number) => (n === 0 ? EDGE / 2 : n === tiles + 1 ? EDGE + tiles + EDGE / 2 : EDGE + n - 0.5)

function Board({ run, frame, plot, selected, onUse }: { run: Run; frame: Frame; plot: Plot; selected: number | null; onUse(x: number, z: number): void }) {
  const { words } = useDesk()
  const { width, depth } = plot
  const [w, d] = [width + 2 * EDGE, depth + 2 * EDGE]
  const ties = useMemo(() => allTies(frame, words), [frame, words])
  // one mark between two tiles, though both plants are told of it
  const marks = new Map<string, Tie>()
  for (const t of ties) if (t.from !== t.to) marks.set(`${Math.min(t.from, t.to)} ${Math.max(t.from, t.to)} ${t.tone}`, t)
  const spot = (i: number) => ({ x: middle(i % frame.width, width), z: middle(Math.floor(i / frame.width), depth) })
  const standIns = new Set(frame.cells.flatMap((c) => (c.plant ? [c.plant.species] : [])))
  return (
    <figure>
      <div className="relative mx-auto w-full rounded-lg border bg-raw/10 select-none" style={{ aspectRatio: `${w} / ${d}`, maxWidth: `${w * 5.5}rem` }}>
        <div className="grid size-full" style={{ gridTemplateColumns: `${EDGE}fr repeat(${width}, 1fr) ${EDGE}fr`, gridTemplateRows: `${EDGE}fr repeat(${depth}, 1fr) ${EDGE}fr` }}>
          {frame.cells.map((cell, i) => {
            const [x, z] = [(i % frame.width) - 1, Math.floor(i / frame.width) - 1]
            return cell.edge ? <span key={i} className="min-h-0 min-w-0 overflow-hidden">{cell.weed && <WeedPicture cell={cell} />}</span> : <TileButton key={i} frame={frame} cell={cell ?? EMPTY_CELL} x={x} z={z} selected={selected === i} onUse={() => onUse(x, z)} />
          })}
        </div>
        {[...marks.values()].map((t) => {
          const [a, b] = [spot(t.from), spot(t.to)]
          const { icon: Icon, look } = TONES[t.tone]
          return (
            <span key={`${t.from} ${t.to} ${t.tone}`} aria-hidden title={t.text} className={cn('pointer-events-none absolute z-10 grid size-5 -translate-1/2 place-items-center rounded-full border-2 shadow-sm', look)} style={{ left: `${((a.x + b.x) / 2 / w) * 100}%`, top: `${((a.z + b.z) / 2 / d) * 100}%` }}>
              <Icon className="size-3" strokeWidth={3} />
            </span>
          )
        })}
      </div>
      <figcaption className="mt-1.5 flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-muted-foreground">
        {(Object.keys(TONES) as Tone[]).map((tone) => {
          const { icon: Icon, word, look } = TONES[tone]
          return (
            <span key={tone} className="inline-flex items-center gap-1">
              <span className={cn('grid size-4 place-items-center rounded-full border-2', look)}>
                <Icon className="size-2.5" strokeWidth={3} />
              </span>
              {word}
            </span>
          )
        })}
        {standIns.size > 0 && (
          <span className="inline-flex items-center gap-1">
            <span className="size-4 rounded border border-dashed border-foreground/60" />A stand-in: no art yet
          </span>
        )}
        {run.won && now(run, frame) && <span className="font-medium text-foreground">This garden is won.</span>}
      </figcaption>
    </figure>
  )
}
const now = (run: Run, frame: Frame) => frame === run.frames[run.length]

const percent = (share: number) => Math.round(Math.max(0, Math.min(1, share)) * 100)

/** What stands on a tile, in words, for the card and for a screen reader. */
function useTileWords(frame: Frame, i: number): { title: string; lines: string[] } {
  const { words } = useDesk()
  const cell = frame.cells[i]
  const { data } = frame
  const lines: string[] = []
  if (cell.plant) {
    const p = cell.plant
    const kind = data.species.get(p.species)!
    const stage = stageOf(data, p)
    const stands = p.poll ? 'crossbreeding' : p.dry ? 'dry' : stage === 3 ? 'fully grown' : `${percent(p.prog / ripe(data, p.species))}% grown`
    lines.push(p.dry ? `Dry for ${round(p.dryTicks / TPS)} of ${round(kind.wilt)} s.` : `Water for ${round(p.water / TPS / drain(frame, i))} s more.`)
    if (p.magical) lines.push(`From a seed bred in this garden, round ${p.round}.`)
    if (p.defended) lines.push('Defended: it can be neither harvested nor crossbred until it is grown.')
    return { title: `${words.plant(p.species)}, stage ${stage + 1} of 4, ${stands}`, lines }
  }
  if (cell.weed) return { title: `${words.weed(cell.weed.type)}, a weed`, lines: [`${cell.weed.health} cut${cell.weed.health === 1 ? '' : 's'} of the scythe take it away.`] }
  return { title: cell.ring ? 'An empty fairy ring' : 'An empty tile', lines }
}

function TileButton({ frame, cell, x, z, selected, onUse }: { frame: Frame; cell: Cell; x: number; z: number; selected: boolean; onUse(): void }) {
  const desk = useDesk()
  const i = boardIndex({ width: frame.width - 2 }, x, z)
  const { title } = useTileWords(frame, i)
  const p = cell.plant
  const name = p && nameOf(PACK, p.species)
  const look = p && name ? lookOf(desk, name, stageOf(frame.data, p), p.dry) : null
  const kind = p && frame.data.species.get(p.species)!
  const pest = frame.pests.find((q) => q.eating === i)
  return (
    <button
      type="button"
      aria-pressed={selected}
      aria-label={`Tile ${x + 1} across, ${z + 1} down: ${title}${pest ? `, eaten by ${desk.words.pest(pest.type)}` : ''}`}
      title={title}
      onClick={onUse}
      className={cn(
        'relative m-px min-h-0 min-w-0 overflow-hidden rounded-md border bg-[color-mix(in_oklch,var(--hl)_16%,var(--card))] outline-none hover:border-foreground/40 focus-visible:z-20 focus-visible:ring-3 focus-visible:ring-ring',
        look?.standIn && 'border-dashed border-foreground/45',
        selected && 'z-10 ring-2 ring-hl',
      )}
    >
      {(cell.ring || p?.enchanted) && <span className={cn('absolute inset-[12%] rounded-full border-2 border-dotted border-tag', p && 'top-[60%]')} />}
      {look && <span className="absolute inset-x-0 top-0 bottom-1.5"><LookPicture look={look} /></span>}
      {cell.weed && <WeedPicture cell={cell} />}
      {p && kind && (
        <span className="absolute inset-x-1 bottom-1 space-y-0.5" aria-hidden>
          {pest && <Bar share={1 - pest.meal} className="bg-destructive" />}
          {!p.dry && <Bar share={p.water / (kind.water * TPS)} className="bg-fluid" />}
        </span>
      )}
      <span className="absolute top-0.5 right-0.5 flex flex-col items-end gap-0.5 [&_svg]:size-3.5" aria-hidden>
        {p?.dry && <Droplets className="text-destructive" />}
        {p?.enchanted && <Sparkles className="text-tag" />}
        {pest && <Bug className="text-destructive" />}
      </span>
      {p?.magical && <Heart className="absolute top-0.5 left-0.5 size-3 text-tag" aria-hidden />}
    </button>
  )
}
const Bar = ({ share, className }: { share: number; className: string }) => (
  <span className="block h-1 overflow-hidden rounded-full bg-foreground/15">
    <span className={cn('block h-full rounded-full', className)} style={{ width: `${percent(share)}%` }} />
  </span>
)
function WeedPicture({ cell }: { cell: Cell }) {
  const desk = useDesk()
  return cell.weed && <span className="block size-full"><LookPicture look={lookOfWeed(desk, cell.weed.type, cell.weed.health)} /></span>
}

// ---- time ---------------------------------------------------------------------------------------------------------------

const SPEEDS = [1, 5, 10, 30, 60]

function Time({ run, now: second, playing, speed, onSeek, onPlay, onSpeed }: { run: Run; now: number; playing: boolean; speed: number; onSeek(s: number): void; onPlay(): void; onSpeed(s: number): void }) {
  const next = run.events.find((e) => Math.ceil(e.second) > second)
  return (
    <div className="flex items-center gap-2">
      <Button size="icon-sm" aria-label={playing ? 'Stop' : 'Play'} title={playing ? 'Stop' : 'Play'} onClick={onPlay}>
        {playing ? <Pause /> : <Play />}
      </Button>
      <div className="min-w-0 flex-1">
        <input type="range" min={0} max={run.length} value={second} aria-label="Time in the garden" aria-valuetext={`${clock(second)} of ${clock(run.length)}`} className="block w-full accent-primary" onChange={(e) => onSeek(Number(e.target.value))} />
        <div className="relative mx-2 h-1.5" aria-hidden>
          {run.events.map((e, i) => (
            <span key={i} className={cn('absolute h-1.5 w-px', ['dry', 'wilted', 'eaten', 'weed', 'pest'].includes(e.kind) ? 'bg-destructive' : 'bg-raw')} style={{ left: `${(e.second / run.length) * 100}%` }} />
          ))}
        </div>
      </div>
      <span className="shrink-0 text-sm tabular-nums">
        {clock(second)} <span className="text-muted-foreground">/ {clock(run.length)}</span>
      </span>
      <IconButton label={next ? `To what happens next, at ${clock(next.second)}` : 'Nothing happens after this'} disabled={!next} onClick={() => next && onSeek(Math.ceil(next.second))}>
        <SkipForward />
      </IconButton>
      <select aria-label="How fast it plays" className={SELECT} value={speed} onChange={(e) => onSpeed(Number(e.target.value))}>
        {SPEEDS.map((s) => (
          <option key={s} value={s}>
            {s}×
          </option>
        ))}
      </select>
    </div>
  )
}

// ---- what the moment holds -------------------------------------------------------------------------------------------------

function Card({ title, children, className }: { title: ReactNode; children: ReactNode; className?: string }) {
  return (
    <section className={cn('rounded-lg border bg-card p-3 text-sm', className)}>
      <h3 className="font-medium">{title}</h3>
      {children}
    </section>
  )
}

function TileCard({ frame, tile }: { frame: Frame; tile: number }) {
  const { words, open, garden } = useDesk()
  const { title, lines } = useTileWords(frame, tile)
  const plant = frame.cells[tile].plant
  const name = plant && nameOf(PACK, plant.species)
  // two neighbours of its own kind say the same thing
  const ties = [...new Map(tiesOn(frame, tile, words).map((t) => [t.text, t])).values()]
  return (
    <Card
      title={
        <span className="flex items-center gap-2">
          {title}
          {name && name in garden.species && (
            <Button size="xs" variant="ghost" className="ml-auto" onClick={() => open(name)}>
              Edit it
            </Button>
          )}
        </span>
      }
    >
      {lines.length > 0 && <p className="mt-0.5 text-muted-foreground">{lines.join(' ')}</p>}
      {plant && (
        <ul className="mt-2 space-y-1.5" aria-label="Who helps and who hinders it">
          {ties.map((t) => {
            const { icon: Icon, word, look } = TONES[t.tone]
            return (
              <li key={t.text} className="flex gap-2">
                <span className={cn('mt-0.5 grid size-4 shrink-0 place-items-center rounded-full border-2', look)}>
                  <Icon className="size-2.5" strokeWidth={3} aria-hidden />
                </span>
                <span>
                  <span className="sr-only">{word}: </span>
                  {t.text}
                </span>
              </li>
            )
          })}
          {ties.length === 0 && <li className="text-muted-foreground">Nothing beside it helps or hinders it.</li>}
        </ul>
      )}
    </Card>
  )
}

function HarvestCard({ title, frame }: { title: string; frame: Frame }) {
  const { words } = useDesk()
  const h: Harvest = useMemo(() => harvestAt(frame), [frame])
  const notYet = new Map<string, number>()
  for (const n of h.not) {
    const text = `${words.plant(n.id)}, since ${n.why}`
    notYet.set(text, (notYet.get(text) ?? 0) + 1)
  }
  return (
    <Card title={title}>
      {h.groups.length === 0 && h.not.length === 0 && <p className="mt-1 text-muted-foreground">No plant stands.</p>}
      <ul className="mt-1.5 space-y-1">
        {h.groups.map((g) => (
          <li key={g.tiles[0]} className="flex gap-3">
            <span className="min-w-0 flex-1">
              {g.tiles.length} {words.plant(g.id)}
              {g.tiles.length > 1 && ' together'}
              {g.enchanted > 0 && <span className="text-muted-foreground">, {g.enchanted} from a fairy ring</span>}
            </span>
            <span className="tabular-nums">{round(g.gain)} mana</span>
          </li>
        ))}
        {h.groups.length > 1 && (
          <li className="flex border-t pt-1 font-medium">
            <span className="flex-1">In all</span>
            <span className="tabular-nums">{round(h.mana)} mana</span>
          </li>
        )}
      </ul>
      {h.not.length > 0 && (
        <p className="mt-1.5 text-xs text-muted-foreground">
          Not yet: {[...notYet].map(([text, n]) => (n > 1 ? `${n} × ${text}` : text)).join('; ')}.
        </p>
      )}
      {h.leaves.length > 0 && (
        <p className="mt-1.5 text-xs text-muted-foreground">
          By hand after the garden: {h.leaves.map((l) => `${l.seeds} seed${l.seeds === 1 ? '' : 's'} of ${words.plant(l.id)}${l.items > 0 ? ` and ${l.items} ${l.produce}` : ''}`).join(', ')}.
        </p>
      )}
    </Card>
  )
}

function Events({ run, now: second, onGo }: { run: Run; now: number; onGo(e: Run['events'][number]): void }) {
  const at = run.events.findLastIndex((e) => e.second <= second)
  return (
    <details className="rounded-lg border bg-card p-3 text-sm" open>
      <summary className="cursor-pointer font-medium">What happens ({run.events.length})</summary>
      {run.events.length === 0 && <p className="mt-1 text-muted-foreground">Nothing, so far: set a plant on a tile.</p>}
      <ol className="mt-1.5 max-h-56 overflow-y-auto">
        {run.events.map((e, i) => {
          const Icon = EVENT_ICONS[e.kind]
          return (
            <li key={i}>
              <button type="button" aria-current={i === at ? 'step' : undefined} className={cn('flex w-full items-start gap-2 rounded px-1 py-0.5 text-left outline-none hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50', e.second > second && 'text-muted-foreground', i === at && 'bg-muted')} onClick={() => onGo(e)}>
                <span className="w-10 shrink-0 text-right text-xs leading-5 tabular-nums">{clock(e.second)}</span>
                <Icon className="mt-0.5 size-3.5 shrink-0" aria-hidden />
                {e.text}
              </button>
            </li>
          )
        })}
      </ol>
    </details>
  )
}

// ---- how it is tended ------------------------------------------------------------------------------------------------------

/** A number of the plot. What is typed stays as typed, and counts as soon as it is one the plot can have. */
function PlotNumber({ label, value, from, to, auto, whole, onSet }: { label: string; value: number | null; from: number; to: number; auto: number | null; whole: boolean; onSet(v: number | null): void }) {
  const id = useId()
  const [draft, setDraft] = useState<{ text: string; of: number | null } | null>(null)
  // undone meanwhile: what was typed is gone too
  const typed = draft && draft.of === value ? draft.text : null
  const fits = (n: number) => Number.isFinite(n) && n >= from && n <= to && (!whole || Number.isInteger(n))
  const wrong = typed !== null && (typed.trim() === '' ? auto === null : !fits(Number(typed)))
  const says = `From ${from} to ${to}${auto === null ? '' : '; empty for the garden\'s own'}`
  return (
    <div className="flex items-center justify-between gap-2" title={says}>
      <div>
        <label htmlFor={id}>{label}</label>
        {wrong && <p id={`${id}-wrong`} role="alert" className="text-xs text-destructive">{says}.</p>}
      </div>
      <input
        id={id}
        type="text"
        inputMode="decimal"
        autoComplete="off"
        aria-invalid={wrong || undefined}
        aria-describedby={wrong ? `${id}-wrong` : undefined}
        className={cn(CONTROL, 'h-7 w-20 text-right text-xs tabular-nums')}
        value={typed ?? value ?? ''}
        placeholder={auto === null ? undefined : String(auto)}
        onBlur={() => setDraft(null)}
        onChange={(e) => {
          const text = e.target.value
          const n = text.trim() === '' ? null : Number(text)
          const counts = n === null ? auto !== null : fits(n)
          setDraft({ text, of: counts ? n : value })
          if (counts && n !== value) onSet(n)
        }}
      />
    </div>
  )
}

function Tending({ plot, run, onSet, onStart }: { plot: Plot; run: Run; onSet(next: Partial<Plot>, what: string, key?: string): void; onStart(): void }) {
  const { checked } = useDesk()
  const { care } = plot
  const tiers = [...checked.data.tiers.keys()]
  const number = (label: string, value: number | null, from: number, to: number, auto: number | null, set: (v: number | null) => Partial<Plot>, whole = true) => (
    <PlotNumber key={label} {...{ label, value, from, to, auto, whole }} onSet={(v) => onSet(set(v), label, `plot ${label}`)} />
  )
  const yesNo = (label: string, value: boolean, set: (v: boolean) => Partial<Plot>) => (
    <label className="flex items-center justify-between gap-2">
      {label}
      <Switch size="sm" checked={value} onCheckedChange={(v) => onSet(set(v), label)} />
    </label>
  )
  return (
    <details className="rounded-lg border bg-card p-3 text-sm" open>
      <summary className="cursor-pointer font-medium">The garden and who tends it</summary>
      <div className="mt-2 grid gap-x-6 gap-y-2 sm:grid-cols-2">
        <label className="flex items-center justify-between gap-2">
          Watered
          <select className={SELECT} value={care.water} onChange={(e) => onSet({ care: { ...care, water: e.target.value as Plot['care']['water'] } }, 'Watered')}>
            <option value="never">never</option>
            <option value="thirsty">when it runs low</option>
            <option value="always">as often as it goes</option>
          </select>
        </label>
        {yesNo('Neighbours are crossbred', care.cross, (cross) => ({ care: { ...care, cross } }))}
        {yesNo('Ripe plants are harvested', care.harvest, (harvest) => ({ care: { ...care, harvest } }))}
        {yesNo('Weeds are cut', care.weeds, (weeds) => ({ care: { ...care, weeds } }))}
        {yesNo('New weeds come', plot.weedsCome, (weedsCome) => ({ weedsCome }))}
        {number('Luck (another number, other weeds)', plot.luck, 1, 9999, null, (v) => ({ luck: v! }))}
        {number('Tiles across', plot.width, LEAST, MOST, null, (v) => ({ width: v! }))}
        {number('Tiles down', plot.depth, LEAST, MOST, null, (v) => ({ depth: v! }))}
        <label className="flex items-center justify-between gap-2">
          Tier of the garden
          <select className={SELECT} value={plot.tier ?? ''} onChange={(e) => onSet({ tier: e.target.value === '' ? null : Number(e.target.value) }, 'Tier of the garden')}>
            <option value="">its plants' ({tierOf(checked.data, { ...plot, tier: null })})</option>
            {tiers.map((t) => (
              <option key={t} value={t}>
                {t}
              </option>
            ))}
          </select>
        </label>
        {number('Mana at the start', plot.mana, 0, 9999, checked.data.settings.startMana, (mana) => ({ mana }))}
        {number('Minutes', plot.minutes, 1, 60, round(run.tier.timer / 60), (minutes) => ({ minutes }), false)}
      </div>
      <p className="mt-3 text-xs text-muted-foreground">
        A garden of tier {run.tier.tier} is won by a plant bred through {run.tier.rounds} round{run.tier.rounds === 1 ? '' : 's'}; the plants here can breed through {run.reach}. Every rule and number is Trellis's own. The preview's part is only who tends the plants, and when a pest comes: in the game pests walk to a plant, here they reach it when you say.
      </p>
      <Button size="xs" variant="outline" className="mt-2" onClick={onStart}>
        The first plot again
      </Button>
    </details>
  )
}
