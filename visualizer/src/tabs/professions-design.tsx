// The professions tab's structural views (B-040): the 9-by-9 pair matrix with
// the trios as triangles on a ring, and the tier lanes, each primary split into
// its two paths with the tier's pair and trio chains as edges between columns.
import { useState } from 'react'
import { cn } from '@/lib/utils'
import { coreKey, pathKey, PROFS, PROF_CODES, tierName, type Chain, type ProfessionsIndex } from '@/shared/professions'
import { EmptyState } from '@/components/states'
import { EntryLink, ProfChip, profColor, REWARD_COLOR, SIDE_COLOR, useQuests } from '@/components/prof-bits'

const CHAIN_TIERS = [2, 3, 4, 5]

function TierPicker({ value, onChange, tiers, allLabel }: { value: number | undefined; onChange(t: number | undefined): void; tiers: number[]; allLabel?: string }) {
  return (
    <div className="flex items-center gap-1 text-sm">
      {allLabel && (
        <button type="button" onClick={() => onChange(undefined)} className={cn('rounded-md px-2 py-0.5 hover:bg-muted', value === undefined && 'bg-muted font-medium')}>
          {allLabel}
        </button>
      )}
      {tiers.map((t) => (
        <button key={t} type="button" onClick={() => onChange(t)} className={cn('rounded-md px-2 py-0.5 hover:bg-muted', value === t && 'bg-muted font-medium')} title={tierName(t)}>
          T{t}
        </button>
      ))}
    </div>
  )
}

function RewardKey() {
  return (
    <div className="flex flex-wrap items-center gap-3 text-xs text-muted-foreground">
      Reward:
      {Object.entries(REWARD_COLOR).map(([t, c]) => (
        <span key={t} className="inline-flex items-center gap-1">
          <span className="inline-block size-2.5 rounded-sm" style={{ background: c }} />
          {t}
        </span>
      ))}
    </div>
  )
}

// --- The pair matrix ----------------------------------------------------------------------

export function PairMatrix({ ix }: { ix: ProfessionsIndex }) {
  const { search, set, select } = useQuests()
  const [hover, setHover] = useState<string>()
  const chains = ix.file.chains
  if (!chains.length)
    return <EmptyState title="No pair or trio chains in this build">The pair and trio files (prototypes/professions/v2/pairs-*.json, trios-*.json) weren't found when the data was built.</EmptyState>
  const pairOf = (a: string, b: string, t: number) => chains.find((c) => c.kind === 'pair' && c.tier === t && c.profs.includes(a) && c.profs.includes(b))
  const triosWith = (a: string, b: string, t: number) => chains.filter((c) => c.kind === 'trio' && c.tier === t && c.profs.includes(a) && c.profs.includes(b))
  const ringTier = search.tier && search.tier >= 2 ? search.tier : 2

  return (
    <div className="flex flex-wrap gap-8 p-4">
      <div>
        <div className="mb-2 flex items-baseline gap-3">
          <h3 className="font-heading text-lg">Pairs</h3>
          <span className="text-xs text-muted-foreground">above the diagonal: one chain per tier (2 to 5); below: how many trios share both</span>
        </div>
        <table className="border-separate border-spacing-0.5 text-xs">
          <thead>
            <tr>
              <th />
              {PROFS.map((p) => (
                <th key={p.code} className={cn('px-0.5 pb-1', hover === p.code && 'text-hl')} onMouseEnter={() => setHover(p.code)} onMouseLeave={() => setHover(undefined)}>
                  <ProfChip code={p.code} />
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {PROFS.map((row, i) => (
              <tr key={row.code}>
                <th className="pr-1 text-right" onMouseEnter={() => setHover(row.code)} onMouseLeave={() => setHover(undefined)}>
                  <ProfChip code={row.code} full />
                </th>
                {PROFS.map((col, j) => {
                  const lit = hover === row.code || hover === col.code
                  if (i === j) return <td key={col.code} className="size-14 rounded-md" style={{ background: profColor(row.code, 0.25) }} />
                  if (i < j)
                    return (
                      <td key={col.code} className={cn('size-14 rounded-md border bg-card p-1 align-middle', lit && 'border-hl')}>
                        <div className="grid grid-cols-2 gap-0.5">
                          {CHAIN_TIERS.map((t) => {
                            const c = pairOf(row.code, col.code, t)
                            const on = c && search.sel === c.key
                            return c ? (
                              <button
                                key={t}
                                type="button"
                                data-entry={c.key}
                                title={`T${t}: ${c.name} (${c.reward.type})`}
                                onClick={() => select(c.key)}
                                className={cn('h-5 rounded-sm text-[9px] leading-5 font-semibold text-white', on && 'ring-2 ring-hl')}
                                style={{ background: REWARD_COLOR[c.reward.type] }}
                              >
                                {t}
                              </button>
                            ) : (
                              <span key={t} className="h-5 rounded-sm border border-dashed text-center text-[9px] leading-5 text-muted-foreground" title={`T${t}: no pair chain`}>
                                {t}
                              </span>
                            )
                          })}
                        </div>
                      </td>
                    )
                  const counts = CHAIN_TIERS.map((t) => triosWith(row.code, col.code, t).length)
                  return (
                    <td key={col.code} className={cn('size-14 rounded-md text-center text-[10px] text-muted-foreground', lit && 'bg-hl/10')} title={`Trios with both ${row.code} and ${col.code}, tiers 2-5: ${counts.join(', ')}`}>
                      {counts.join(' ')}
                    </td>
                  )
                })}
              </tr>
            ))}
          </tbody>
        </table>
        <div className="mt-2">
          <RewardKey />
        </div>
      </div>
      <TrioRing ix={ix} tier={ringTier} onTier={(t) => set({ tier: t })} hover={hover} setHover={setHover} />
    </div>
  )
}

function TrioRing({ ix, tier, onTier, hover, setHover }: { ix: ProfessionsIndex; tier: number; onTier(t: number): void; hover?: string; setHover(p?: string): void }) {
  const { search, select } = useQuests()
  const trios = ix.file.chains.filter((c) => c.kind === 'trio' && c.tier === tier)
  const R = 150
  const pt = (code: string) => {
    const a = -Math.PI / 2 + (PROF_CODES.indexOf(code) * 2 * Math.PI) / 9
    return [R * Math.cos(a), R * Math.sin(a)] as const
  }
  const selTrio = trios.find((c) => c.key === search.sel)
  const lit = (c: Chain) => c.key === search.sel || (hover !== undefined && c.profs.includes(hover))
  return (
    <div>
      <div className="mb-2 flex items-baseline gap-3">
        <h3 className="font-heading text-lg">Trios</h3>
        <TierPicker value={tier} onChange={(t) => t && onTier(t)} tiers={CHAIN_TIERS} />
        <span className="text-xs text-muted-foreground">{trios.length} chains</span>
      </div>
      <svg width={2 * R + 120} height={2 * R + 60} viewBox={`${-R - 60} ${-R - 30} ${2 * R + 120} ${2 * R + 60}`}>
        {trios
          .slice()
          .sort((a, b) => Number(lit(a)) - Number(lit(b)))
          .map((c) => {
            const pts = c.profs.map(pt)
            const on = lit(c)
            return (
              <polygon
                key={c.key}
                data-entry={c.key}
                points={pts.map((p) => p.join(',')).join(' ')}
                fill={REWARD_COLOR[c.reward.type]}
                fillOpacity={on ? 0.35 : 0.05}
                stroke={REWARD_COLOR[c.reward.type]}
                strokeOpacity={on ? 1 : 0.35}
                strokeWidth={c.key === search.sel ? 3 : on ? 2 : 1}
                className="cursor-pointer"
                onClick={() => select(c.key)}
              >
                <title>{`${c.name} (${c.profs.join(' + ')}, ${c.reward.type})`}</title>
              </polygon>
            )
          })}
        {PROFS.map((p) => {
          const [x, y] = pt(p.code)
          return (
            <g key={p.code} transform={`translate(${x},${y})`} onMouseEnter={() => setHover(p.code)} onMouseLeave={() => setHover(undefined)} data-entry={`prof:${p.code}`} className="cursor-default">
              <circle r={15} fill={profColor(p.code)} stroke={hover === p.code ? 'var(--hl)' : 'none'} strokeWidth={3} />
              <text textAnchor="middle" dy="0.35em" className="fill-white text-[10px] font-semibold">
                {p.code}
              </text>
              <text textAnchor="middle" y={x === 0 && y < 0 ? -22 : 28} className="fill-muted-foreground text-[10px]">
                {p.name}
              </text>
            </g>
          )
        })}
      </svg>
      <ul className="max-h-60 w-[420px] space-y-0.5 overflow-y-auto text-xs">
        {trios.map((c) => (
          <li key={c.key} className={cn('flex items-center gap-1', selTrio === c && 'text-hl')} onMouseEnter={() => setHover(undefined)}>
            <span className="inline-block size-2 shrink-0 rounded-sm" style={{ background: REWARD_COLOR[c.reward.type] }} />
            <EntryLink k={c.key}>{c.name}</EntryLink>
            <span className="text-muted-foreground">{c.profs.join(' + ')}</span>
          </li>
        ))}
      </ul>
    </div>
  )
}

// --- Tier lanes ---------------------------------------------------------------------------

const COL = 200

export function TierLanes({ ix }: { ix: ProfessionsIndex }) {
  const { search, set } = useQuests()
  const hide = new Set(search.hide ?? [])
  const tiers = search.tier ? [search.tier] : [1, 2, 3, 4, 5]
  const toggle = (k: 'pair' | 'trio') => {
    const next = new Set(hide)
    if (next.has(k)) next.delete(k)
    else next.add(k)
    set({ hide: next.size ? [...next] : undefined })
  }
  return (
    <div className="p-4">
      <div className="mb-3 flex flex-wrap items-center gap-4">
        <TierPicker value={search.tier} onChange={(t) => set({ tier: t })} tiers={[1, 2, 3, 4, 5]} allLabel="All tiers" />
        <label className="flex items-center gap-1 text-sm">
          <input type="checkbox" checked={!hide.has('pair')} onChange={() => toggle('pair')} /> pair chains
        </label>
        <label className="flex items-center gap-1 text-sm">
          <input type="checkbox" checked={!hide.has('trio')} onChange={() => toggle('trio')} /> trio chains
        </label>
        <RewardKey />
      </div>
      <div className="space-y-6" style={{ width: COL * 9 }}>
        {tiers.map((t) => (
          <Lane key={t} ix={ix} tier={t} hide={hide} />
        ))}
      </div>
    </div>
  )
}

function Lane({ ix, tier, hide }: { ix: ProfessionsIndex; tier: number; hide: Set<string> }) {
  const { search, select } = useQuests()
  const [hover, setHover] = useState<string>()
  const pairs = hide.has('pair') ? [] : ix.file.chains.filter((c) => c.kind === 'pair' && c.tier === tier)
  const trios = hide.has('trio') ? [] : ix.file.chains.filter((c) => c.kind === 'trio' && c.tier === tier)
  const cx = (code: string) => PROF_CODES.indexOf(code) * COL + COL / 2
  const arcH = (c: Chain) => 14 + Math.abs(PROF_CODES.indexOf(c.profs[0]) - PROF_CODES.indexOf(c.profs[1])) * 12
  const pairBand = pairs.length ? 14 + 8 * 12 + 8 : 0
  const trioBand = trios.length ? trios.length * 7 + 12 : 0
  const lit = (c: Chain) => c.key === search.sel || c.key === hover
  return (
    <section>
      <h3 className="mb-1 font-heading text-lg">
        Tier {tier} · {tierName(tier)}
      </h3>
      <div className="grid" style={{ gridTemplateColumns: `repeat(9, ${COL}px)` }}>
        {PROFS.map((p) => {
          const prim = ix.primaries.get(`${p.code}.${tier}`)
          return (
            <div key={p.code} className="mr-1.5 rounded-md border bg-card p-2 text-xs" style={{ borderTop: `3px solid ${profColor(p.code)}` }}>
              <div className="flex items-center justify-between gap-1">
                <ProfChip code={p.code} full />
                <EntryLink k={coreKey(p.code, tier)} className="text-[11px]">
                  core
                </EntryLink>
              </div>
              {prim ? (
                <>
                  <div className="mt-1 font-medium">{prim.title}</div>
                  <div className="mt-0.5 line-clamp-3 text-[11px] text-muted-foreground italic" title={prim.question}>
                    {prim.question}
                  </div>
                  <div className="mt-1.5 grid grid-cols-2 gap-1">
                    {(['A', 'B'] as const).map((side) => (
                      <div key={side} className="rounded border-l-2 pl-1" style={{ borderColor: SIDE_COLOR[side] }}>
                        <EntryLink k={pathKey(p.code, tier, side)} className="font-medium">
                          {prim[side].name}
                        </EntryLink>
                        <div className="text-[10px] text-muted-foreground">{prim[side].steps.length} steps</div>
                      </div>
                    ))}
                  </div>
                </>
              ) : (
                <div className="mt-1 text-muted-foreground">no primary</div>
              )}
            </div>
          )
        })}
      </div>
      {(pairBand > 0 || trioBand > 0) && (
        <svg width={COL * 9} height={pairBand + trioBand} className="mt-1 overflow-visible">
          {PROFS.map((p) => (
            <line key={p.code} x1={cx(p.code)} x2={cx(p.code)} y1={0} y2={pairBand + trioBand} stroke={profColor(p.code)} strokeOpacity={0.25} />
          ))}
          {pairs
            .slice()
            .sort((a, b) => Number(lit(a)) - Number(lit(b)))
            .map((c) => {
              const [x1, x2] = [cx(c.profs[0]), cx(c.profs[1])].sort((a, b) => a - b)
              return (
                <path
                  key={c.key}
                  data-entry={c.key}
                  d={`M${x1},2 Q${(x1 + x2) / 2},${arcH(c) * 2} ${x2},2`}
                  fill="none"
                  stroke={REWARD_COLOR[c.reward.type]}
                  strokeOpacity={lit(c) ? 1 : 0.55}
                  strokeWidth={lit(c) ? 4 : 1.75}
                  className="cursor-pointer"
                  onClick={() => select(c.key)}
                  onMouseEnter={() => setHover(c.key)}
                  onMouseLeave={() => setHover(undefined)}
                >
                  <title>{`${c.name} (${c.profs.join(' + ')}, ${c.reward.type})`}</title>
                </path>
              )
            })}
          {trios.map((c, k) => {
            const y = pairBand + 8 + k * 7
            const xs = c.profs.map(cx).sort((a, b) => a - b)
            return (
              <g key={c.key} data-entry={c.key} className="cursor-pointer" onClick={() => select(c.key)} onMouseEnter={() => setHover(c.key)} onMouseLeave={() => setHover(undefined)}>
                <title>{`${c.name} (${c.profs.join(' + ')}, ${c.reward.type})`}</title>
                <line x1={xs[0]} x2={xs[2]} y1={y} y2={y} stroke={REWARD_COLOR[c.reward.type]} strokeOpacity={lit(c) ? 1 : 0.5} strokeWidth={lit(c) ? 3 : 1.25} />
                {xs.map((x) => (
                  <path key={x} d={`M${x},${y - 3.5}L${x + 3.5},${y + 3}L${x - 3.5},${y + 3}Z`} fill={REWARD_COLOR[c.reward.type]} />
                ))}
                <rect x={xs[0]} y={y - 3.5} width={xs[2] - xs[0]} height={7} fill="transparent" />
              </g>
            )
          })}
        </svg>
      )}
      {hover && <div className="mt-1 text-xs text-muted-foreground">{ix.chains.get(hover)?.name}</div>}
    </section>
  )
}
