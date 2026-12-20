// The quest book view (B-040): the design as FTB Quests would hold it, chapter
// groups in a sidebar and each chapter a canvas of quests with FTB's shapes and
// dependency lines, placed by src/shared/quest-layout.ts. Drag to pan, wheel to
// zoom; click a quest for the detail panel (with its FTB settings).
import { useEffect, useMemo, useRef } from 'react'
import { select } from 'd3-selection'
import { zoom, zoomIdentity, type ZoomBehavior } from 'd3-zoom'
import { cn } from '@/lib/utils'
import { bookOf } from '@/lib/professions'
import { GROUPS, questFor, REWARD_SHAPE, SHAPE, type Quest, type QuestShape } from '@/shared/quest-layout'
import type { ProfessionsIndex } from '@/shared/professions'
import { profColor, REWARD_COLOR, SIDE_COLOR, useQuests } from '@/components/prof-bits'

/** Pixels per quest unit at zoom 1. */
const U = 46

const poly = (n: number, rot = -Math.PI / 2) =>
  'M' + Array.from({ length: n }, (_, i) => `${(0.5 * Math.cos(rot + (i * 2 * Math.PI) / n)).toFixed(3)},${(0.5 * Math.sin(rot + (i * 2 * Math.PI) / n)).toFixed(3)}`).join('L') + 'Z'
const gear = () => {
  const pts: string[] = []
  for (let i = 0; i < 16; i++) {
    const r = i % 2 ? 0.4 : 0.5
    const a = (i * Math.PI) / 8
    pts.push(`${(r * Math.cos(a)).toFixed(3)},${(r * Math.sin(a)).toFixed(3)}`)
  }
  return 'M' + pts.join('L') + 'Z'
}
/** Each shape in a unit box centred on 0. */
const PATH: Record<QuestShape, string> = {
  circle: 'M0.5,0A0.5,0.5 0 1 1 -0.5,0A0.5,0.5 0 1 1 0.5,0Z',
  square: 'M-0.45,-0.45H0.45V0.45H-0.45Z',
  rsquare: 'M-0.32,-0.45H0.32Q0.45,-0.45 0.45,-0.32V0.32Q0.45,0.45 0.32,0.45H-0.32Q-0.45,0.45 -0.45,0.32V-0.32Q-0.45,-0.45 -0.32,-0.45Z',
  diamond: 'M0,-0.5L0.5,0L0,0.5L-0.5,0Z',
  pentagon: poly(5),
  hexagon: poly(6, 0),
  octagon: poly(8, Math.PI / 8),
  heart: 'M0,0.42C-0.55,0.05 -0.48,-0.42 -0.22,-0.42C-0.08,-0.42 0,-0.3 0,-0.24C0,-0.3 0.08,-0.42 0.22,-0.42C0.48,-0.42 0.55,0.05 0,0.42Z',
  gear: gear(),
}

const MILESTONE = 'oklch(0.72 0.12 85)'
const fill = (q: Quest) =>
  q.kind === 'reward' && q.reward ? REWARD_COLOR[q.reward] : q.kind === 'milestone' ? MILESTONE : q.kind === 'link' && !q.prof ? 'oklch(0.72 0.12 85 / 0.4)' : profColor(q.prof, q.kind === 'link' ? 0.35 : 0.85)
const short = (s: string, n = 24) => (s.length > n ? s.slice(0, n - 1) + '…' : s)

export function QuestBook({ ix }: { ix: ProfessionsIndex }) {
  const { search, set } = useQuests()
  const book = bookOf(ix)
  const clicked = search.quest ? book.byId.get(search.quest) : undefined
  const selQuest = clicked && clicked.key === search.sel ? clicked : search.sel ? questFor(book, search.sel, search.step) : undefined
  const fromSel = selQuest?.chapter
  const chapter = book.chapters.find((c) => c.id === (search.ch ?? fromSel)) ?? book.chapters.find((c) => c.group === 'professions') ?? book.chapters[0]
  const quests = useMemo(() => book.quests.filter((q) => q.chapter === chapter?.id), [book, chapter])
  const labels = useMemo(() => book.labels.filter((l) => l.chapter === chapter?.id), [book, chapter])

  const svgRef = useRef<SVGSVGElement>(null)
  const gRef = useRef<SVGGElement>(null)
  const zoomRef = useRef<ZoomBehavior<SVGSVGElement, unknown>>(undefined)
  /** The selected entry's quest, read when a chapter opens (not on every selection, which would jump the view). */
  const focusRef = useRef<Quest | undefined>(undefined)
  focusRef.current = selQuest

  // Pan and zoom; fit the chapter's width when it changes.
  useEffect(() => {
    const svg = svgRef.current
    const g = gRef.current
    if (!svg || !g || !quests.length) return
    const { width, height } = svg.getBoundingClientRect()
    // An explicit extent: d3-zoom's default reads the SVG's relative width and throws (SVGLength) before layout.
    const z = zoom<SVGSVGElement, unknown>()
      .extent([
        [0, 0],
        [Math.max(width, 1), Math.max(height, 1)],
      ])
      .scaleExtent([0.15, 3])
      .on('zoom', (e) => g.setAttribute('transform', e.transform.toString()))
    zoomRef.current = z
    const s = select(svg).call(z).on('dblclick.zoom', null)
    const xs = [...quests.map((q) => q.x), ...labels.map((l) => l.x)]
    const ys = [...quests.map((q) => q.y), ...labels.map((l) => l.y)]
    const [x0, x1, y0, y1] = [Math.min(...xs) - 1.5, Math.max(...xs) + 3, Math.min(...ys) - 1.5, Math.max(...ys) + 1.5]
    // Fit the chapter's height and start at its left edge, so quests stay readable; pan for the rest (as in the book).
    const fitAll = Math.min(width / ((x1 - x0) * U), height / ((y1 - y0) * U))
    const k = Math.min(1.1, Math.max(fitAll, Math.min(0.75, height / ((y1 - y0) * U))))
    const top = Math.max(12, (height - (y1 - y0) * U * k) / 2)
    // Start at the left edge, or centred on the selected quest when it would be off screen.
    const focus = focusRef.current
    const left = focus && focus.chapter === quests[0].chapter && (focus.x - x0) * U * k > width - 60 ? width / 2 - focus.x * U * k : -x0 * U * k + 12
    s.call(z.transform, zoomIdentity.translate(left, -y0 * U * k + top).scale(k))
    return () => void s.on('.zoom', null)
  }, [quests, labels])

  const on = (q: Quest) =>
    clicked && clicked.key === search.sel ? q.id === clicked.id : search.sel === q.key && (search.step === undefined ? q.step === undefined || q.step === 0 : q.step === search.step)
  const byId = book.byId
  /** A dependency in another chapter is drawn from the nearest quest link to it in this one. */
  const lineFrom = (d: string, q: Quest): Quest | undefined => {
    const from = byId.get(d)
    if (!from || from.chapter === q.chapter) return from
    let best: Quest | undefined
    for (const l of quests) if (l.linkTo === d && (!best || Math.hypot(l.x - q.x, l.y - q.y) < Math.hypot(best.x - q.x, best.y - q.y))) best = l
    return best
  }

  return (
    <div className="flex h-full min-h-[480px]">
      <nav className="w-52 shrink-0 overflow-y-auto border-r p-2 text-sm">
        {GROUPS.map((g) => (
          <div key={g.id} className="mb-3">
            <div className="px-2 pb-1 text-xs font-medium tracking-wide text-muted-foreground uppercase">{g.title}</div>
            {book.chapters
              .filter((c) => c.group === g.id)
              .map((c) => (
                <button
                  key={c.id}
                  type="button"
                  data-entry={c.key}
                  onClick={() => set({ ch: c.id })}
                  className={cn('flex w-full items-center justify-between rounded-md px-2 py-1 text-left hover:bg-muted', c.id === chapter?.id && 'bg-muted font-medium')}
                >
                  <span className="truncate">{c.title}</span>
                  <span className="text-[10px] text-muted-foreground tabular-nums">{book.quests.filter((q) => q.chapter === c.id && q.kind !== 'link').length}</span>
                </button>
              ))}
            {g.id === 'crossings' && !book.chapters.some((c) => c.group === 'crossings') && <div className="px-2 text-xs text-muted-foreground">No pair or trio files in this build.</div>}
          </div>
        ))}
        <Legend />
      </nav>
      <div className="relative min-w-0 flex-1">
        <div className="pointer-events-none absolute top-2 left-3 z-10 font-heading text-lg">{chapter?.title}</div>
        <svg ref={svgRef} className="size-full cursor-grab bg-muted/20 active:cursor-grabbing" onClick={(e) => e.target === e.currentTarget && set({ sel: undefined, step: undefined, quest: undefined })}>
          <g ref={gRef}>
            {/* Dependency lines, under the quests. */}
            {quests.flatMap((q) =>
              q.deps.map((d) => {
                const from = lineFrom(d, q)
                if (!from) return null
                const lit = on(q) || on(from)
                return (
                  <line
                    key={`${d}>${q.id}`}
                    x1={from.x * U}
                    y1={from.y * U}
                    x2={q.x * U}
                    y2={q.y * U}
                    stroke={q.side ? SIDE_COLOR[q.side] : 'currentColor'}
                    strokeOpacity={lit ? 0.95 : q.side ? 0.55 : 0.25}
                    strokeWidth={lit ? 3 : 1.5}
                    strokeDasharray={q.optional ? '4 3' : undefined}
                  />
                )
              }),
            )}
            {labels.map((l, i) => (
              <text key={i} x={l.x * U} y={l.y * U} className={cn('fill-foreground', l.big ? 'text-[15px] font-medium' : 'fill-muted-foreground text-[11px]')}>
                {l.text}
              </text>
            ))}
            {quests.map((q) => {
              const r = q.size * U
              const lit = on(q)
              return (
                <g
                  key={q.id}
                  transform={`translate(${q.x * U},${q.y * U})`}
                  data-entry={q.key}
                  className="cursor-pointer"
                  onClick={(e) => {
                    e.stopPropagation()
                    set(on(q) ? { sel: undefined, step: undefined, quest: undefined } : { sel: q.key, step: q.step, quest: q.id, ch: q.chapter })
                  }}
                  onDoubleClick={() => {
                    const target = q.linkTo && byId.get(q.linkTo)
                    if (target) set({ ch: target.chapter, sel: target.key, step: target.step, quest: target.id })
                  }}
                >
                  <title>{`${q.label}${q.linkTo ? '\n(quest link: double-click to open its chapter)' : ''}${q.maxDependents ? '\n(fork: one path only)' : ''}`}</title>
                  <path
                    d={PATH[q.shape]}
                    transform={`scale(${r})`}
                    fill={fill(q)}
                    stroke={lit ? 'var(--hl)' : 'currentColor'}
                    strokeOpacity={lit ? 1 : 0.5}
                    strokeWidth={(lit ? 3 : 1) / r}
                    strokeDasharray={q.kind === 'link' ? `${3 / r} ${2 / r}` : undefined}
                  />
                  {q.kind === 'fork' && (
                    <text textAnchor="middle" dy="0.35em" className="fill-white text-[13px] font-bold">
                      1
                    </text>
                  )}
                  {q.kind === 'step' && q.side && (
                    <text textAnchor="middle" dy="0.35em" className="fill-white text-[10px] font-semibold">
                      {q.side}
                      {(q.step ?? 0) + 1}
                    </text>
                  )}
                  {q.kind === 'step' && !q.side && q.prof && (
                    <text textAnchor="middle" dy="0.35em" className="fill-white text-[8px] font-semibold">
                      {q.prof}
                    </text>
                  )}
                  {q.kind === 'link' && q.chapter === 'veil' && (
                    <text x={r / 2 + 6} dy="0.35em" className="fill-foreground/80 text-[10px]">
                      {short(q.label, 22)}
                    </text>
                  )}
                  {q.kind !== 'link' && (
                    <text y={r / 2 + 11} textAnchor="middle" className="fill-foreground/80 text-[9.5px]">
                      {short(q.label, q.kind === 'fork' ? 30 : q.kind === 'step' ? 15 : 22)}
                    </text>
                  )}
                </g>
              )
            })}
          </g>
        </svg>
        <div className="pointer-events-none absolute right-3 bottom-2 text-[11px] text-muted-foreground">Drag to pan, wheel to zoom · double-click a dashed quest link to open its chapter</div>
      </div>
    </div>
  )
}

function Legend() {
  const rows: [string, QuestShape, string][] = [
    ['shared core', SHAPE.core, profColor('MET')],
    ['fork (one path only)', SHAPE.fork, profColor('MET')],
    ['step', SHAPE.step, profColor('MET')],
    ['milestone part', SHAPE.part, profColor('MET')],
    ['milestone', SHAPE.milestone, 'oklch(0.72 0.12 85)'],
    ['filler reward', REWARD_SHAPE.filler, REWARD_COLOR.filler],
    ['frame reward', REWARD_SHAPE.frame, REWARD_COLOR.frame],
    ['gear reward', REWARD_SHAPE.gear, REWARD_COLOR.gear],
    ['modulator reward', REWARD_SHAPE.modulator, REWARD_COLOR.modulator],
  ]
  return (
    <div className="border-t px-2 pt-2 text-xs text-muted-foreground">
      <div className="pb-1 font-medium tracking-wide uppercase">Shapes</div>
      {rows.map(([label, shape, color]) => (
        <div key={label} className="flex items-center gap-2 py-0.5">
          <svg width="16" height="16" viewBox="-0.6 -0.6 1.2 1.2">
            <path d={PATH[shape]} fill={color} />
          </svg>
          {label}
        </div>
      ))}
      <div className="flex items-center gap-2 py-0.5">
        <svg width="16" height="16" viewBox="-0.6 -0.6 1.2 1.2">
          <path d={PATH.circle} fill="none" stroke="currentColor" strokeWidth="0.08" strokeDasharray="0.15 0.1" />
        </svg>
        quest link (shown here, lives elsewhere)
      </div>
      <div className="py-0.5">
        Lines: <span style={{ color: SIDE_COLOR.A }}>path A</span>, <span style={{ color: SIDE_COLOR.B }}>path B</span>, dashed: optional
      </div>
    </div>
  )
}
