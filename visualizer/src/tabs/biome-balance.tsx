// The overworld's balance on the biome shots page (B-024): how many biomes have
// each worldgen condition, split by what the review decided. Clicking a segment
// re-reviews that portion. Colours validated for both themes and colour-blind
// readers; the undecided segment is neutral, and every segment is named on hover.
import { useMemo, useState } from 'react'
import { cn } from '@/lib/utils'
import { LAND, MOISTURE, TEMPERATURE } from '@/shared/biome-conditions'

export const STATUSES = { kept: 'Kept', manual: 'Manual', disable: 'For disable', open: 'No pick' } as const
export type Status = keyof typeof STATUSES

const COLOR: Record<Status, string> = { kept: '#2f9a82', manual: '#b98225', disable: '#9468cc', open: 'color-mix(in oklab, var(--muted-foreground) 45%, transparent)' }

const GROUPS = [
  { title: 'Temperature', words: TEMPERATURE as readonly string[] },
  { title: 'Moisture', words: MOISTURE as readonly string[] },
  { title: 'Landform', words: Object.keys(LAND) },
]

export interface BalanceBiome {
  status: Status
  words: readonly string[]
}

export function BiomeBalance({
  biomes,
  isLacking,
  selected,
  onPick,
}: {
  biomes: readonly BalanceBiome[]
  /** The kept biomes' share of a condition is short of the dimension's. */
  isLacking(word: string): boolean
  selected?: { word: string; status?: Status }
  onPick(word: string, status: Status): void
}) {
  const [hover, setHover] = useState<string>()
  const counts = useMemo(() => {
    const out = new Map<string, Record<Status, number>>()
    for (const b of biomes) {
      for (const w of b.words) {
        const c = out.get(w) ?? { kept: 0, manual: 0, disable: 0, open: 0 }
        out.set(w, c)
        c[b.status]++
      }
    }
    return out
  }, [biomes])
  const total = (w: string) => Object.values(counts.get(w) ?? {}).reduce((a, n) => a + n, 0)
  // One scale for every bar, so lengths compare across the groups.
  const max = Math.max(1, ...[...counts.keys()].map(total))

  const row = (w: string) => {
    const c = counts.get(w)
    const n = total(w)
    return (
      <div key={w} className="flex h-5 items-center gap-2 text-xs">
        <span className={cn('w-20 shrink-0 truncate text-right', isLacking(w) ? 'font-medium text-foreground' : 'text-muted-foreground')} title={isLacking(w) ? 'Lacking among the kept biomes' : undefined}>
          {isLacking(w) && '▲ '}
          {w}
        </span>
        <div className="flex h-4 min-w-0 flex-1 items-stretch gap-0.5">
          {c &&
            (Object.keys(STATUSES) as Status[])
              .filter((s) => c[s] > 0)
              .map((s, i, shown) => {
                const label = `${w}: ${STATUSES[s]} ${c[s]} of ${n}. ${s === 'open' ? 'Click to list them.' : 'Click to review them.'}`
                const on = selected?.word === w && selected.status === s
                return (
                  <button
                    key={s}
                    aria-label={label}
                    className={cn('min-w-1 cursor-pointer outline-offset-1 hover:brightness-125', i === shown.length - 1 && 'rounded-r', on && 'outline-2 outline-hl')}
                    style={{ width: `${(c[s] / max) * 100}%`, background: COLOR[s] }}
                    onClick={() => onPick(w, s)}
                    onMouseEnter={() => setHover(label)}
                    onMouseLeave={() => setHover(undefined)}
                    onFocus={() => setHover(label)}
                    onBlur={() => setHover(undefined)}
                  />
                )
              })}
        </div>
        <span className="w-7 shrink-0 text-right text-muted-foreground tabular-nums">{n}</span>
      </div>
    )
  }

  return (
    <section className="border-b px-3 py-2" aria-label="Overworld biomes by condition">
      <div className="mb-1.5 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs">
        <span className="font-medium">Overworld balance</span>
        {(Object.keys(STATUSES) as Status[]).map((s) => (
          <span key={s} className="flex items-center gap-1 text-muted-foreground">
            <span className="size-2.5 rounded-sm" style={{ background: COLOR[s] }} /> {STATUSES[s]}
          </span>
        ))}
        <span className="min-h-4 text-foreground">{hover ?? <span className="text-muted-foreground">Click a segment to review that portion. ▲ marks what the kept biomes lack.</span>}</span>
      </div>
      <div className="grid gap-x-8 gap-y-2 md:grid-cols-2">
        <div className="min-w-0 space-y-2">
          {GROUPS.slice(0, 2).map((g) => (
            <div key={g.title}>
              <div className="mb-0.5 text-[11px] text-muted-foreground">{g.title}</div>
              {g.words.map(row)}
            </div>
          ))}
        </div>
        <div className="min-w-0">
          <div className="mb-0.5 text-[11px] text-muted-foreground">{GROUPS[2].title}</div>
          {GROUPS[2].words.map(row)}
        </div>
      </div>
    </section>
  )
}
