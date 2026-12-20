// The professions tab's other views (B-040): each signature process as a ladder
// of its modulators, the milestones' dependencies, and the materials palette
// (gases first) with where each is made and used.
import { Fragment, useMemo } from 'react'
import { ArrowRight, Search } from 'lucide-react'
import { cn } from '@/lib/utils'
import { coreKey, matKey, msKey, PROFS, sigKey, tierName, type ProfessionsIndex } from '@/shared/professions'
import { Badge } from '@/components/ui/badge'
import { Input } from '@/components/ui/input'
import { EmptyState } from '@/components/states'
import { EntryLink, MatName, ProfChip, profColor, REWARD_COLOR, useQuests } from '@/components/prof-bits'

function Filter({ placeholder }: { placeholder: string }) {
  const { search, set } = useQuests()
  return (
    <div className="relative w-72">
      <Search className="pointer-events-none absolute top-1/2 left-2 size-3.5 -translate-y-1/2 text-muted-foreground" />
      <Input data-search className="h-8 pl-7" placeholder={placeholder} value={search.q ?? ''} onChange={(e) => set({ q: e.target.value || undefined }, true)} />
    </div>
  )
}

// --- Signature ladders --------------------------------------------------------------------

export function Ladders({ ix }: { ix: ProfessionsIndex }) {
  const { search } = useQuests()
  const q = (search.q ?? '').toLowerCase()
  const sigs = ix.file.signatures.filter((s) => !q || JSON.stringify(s).toLowerCase().includes(q))
  return (
    <div className="p-4">
      <div className="mb-3 flex items-center gap-3">
        <Filter placeholder="Filter signatures and modulators…" />
        <span className="text-xs text-muted-foreground">Read bottom to top: the base process, then each modulator by the tier it arrives. Chain rewards are marked.</span>
      </div>
      {!sigs.length && <EmptyState compact title="No signature matches." />}
      <div className="grid grid-cols-[repeat(auto-fill,minmax(300px,1fr))] gap-3">
        {sigs.map((s) => {
          const rungs = [...s.modulators].reverse()
          const on = search.sel === sigKey(s.id)
          return (
            <div key={s.id} className={cn('rounded-md border bg-card p-3', on && 'border-hl')} style={{ borderLeft: `4px solid ${profColor(s.of)}` }}>
              <div className="flex items-center gap-1.5">
                <ProfChip code={s.of} />
                <EntryLink k={sigKey(s.id)} className="font-heading text-base">
                  {s.name}
                </EntryLink>
              </div>
              <ol className="mt-2 space-y-1 border-l-2 border-dashed pl-3">
                {rungs.map((m, i) => (
                  <li key={i} className="relative text-xs">
                    <span className="absolute top-1.5 -left-[17px] size-2 rounded-full" style={{ background: m.via ? REWARD_COLOR.modulator : 'var(--muted-foreground)' }} />
                    <div className="flex flex-wrap items-center gap-1">
                      <Badge variant="outline" className="h-4 px-1 text-[10px]">
                        T{m.core}
                      </Badge>
                      <Badge variant="secondary" className="h-4 px-1 text-[10px]">
                        {m.kind}
                      </Badge>
                      {m.via && (
                        <EntryLink k={m.via} className="text-[11px]">
                          chain: {ix.chains.get(m.via)?.name}
                        </EntryLink>
                      )}
                    </div>
                    <div className="mt-0.5" title={`changes: ${m.changes}\nbut: ${m.complication}`}>
                      {m.what ?? m.add}
                    </div>
                  </li>
                ))}
                <li className="relative text-xs">
                  <span className="absolute top-1.5 -left-[17px] size-2 rounded-full" style={{ background: profColor(s.of) }} />
                  <div className="flex items-center gap-1">
                    <EntryLink k={coreKey(s.of, s.core)} className="text-[11px]">
                      core {s.core}
                    </EntryLink>
                    <span className="text-muted-foreground">makes</span> <MatName ix={ix} name={s.makes} />
                  </div>
                  <div className="text-muted-foreground">{s.from}</div>
                </li>
              </ol>
            </div>
          )
        })}
      </div>
    </div>
  )
}

// --- Milestones ---------------------------------------------------------------------------

export function Milestones({ ix }: { ix: ProfessionsIndex }) {
  const { search } = useQuests()
  const ms = [...ix.file.milestones].sort((a, b) => a.after - b.after)
  return (
    <div className="p-4">
      <p className="mb-3 max-w-3xl text-xs text-muted-foreground">
        Each milestone takes one part from every profession, made on either path of its tier; finishing it opens the next tier for all nine. In the quest book each part is a quest that needs either path's last step
        (FTB's "one completed"), and the milestone needs all nine parts.
      </p>
      <div className="flex items-stretch gap-2 overflow-x-auto pb-2">
        {ms.map((m) => (
          <Fragment key={m.id}>
            <TierBox tier={m.after} />
            <ArrowRight className="mt-24 size-4 shrink-0 text-muted-foreground" />
            <div className={cn('w-72 shrink-0 rounded-md border bg-card p-3', search.sel === msKey(m.id) && 'border-hl')}>
              <div className="flex items-baseline gap-1.5">
                <span className="font-mono text-xs text-muted-foreground">{m.id}</span>
                <EntryLink k={msKey(m.id)} className="font-heading text-base">
                  {m.name}
                </EntryLink>
              </div>
              <div className="mt-1 text-xs text-muted-foreground">{m.story}</div>
              <ul className="mt-2 space-y-0.5 text-xs">
                {PROFS.map((p) => (
                  <li key={p.code} className="flex items-center gap-1.5">
                    <ProfChip code={p.code} />
                    <MatName ix={ix} name={m.parts[p.code] ?? '?'} />
                  </li>
                ))}
              </ul>
              <div className="mt-2 text-[11px] text-muted-foreground">{m.opens ? `opens tier ${m.opens} ${tierName(m.opens)}` : 'the last milestone'}</div>
            </div>
            {m.opens && <ArrowRight className="mt-24 size-4 shrink-0 text-muted-foreground" />}
          </Fragment>
        ))}
      </div>
    </div>
  )
}

function TierBox({ tier }: { tier: number }) {
  return (
    <div className="flex w-28 shrink-0 flex-col justify-center rounded-md border border-dashed p-2 text-center text-xs">
      <div className="font-heading text-sm">Tier {tier}</div>
      <div className="text-muted-foreground">{tierName(tier)}</div>
      <div className="mt-1 text-[10px] text-muted-foreground">9 cores, 9 forks</div>
    </div>
  )
}

// --- Materials ----------------------------------------------------------------------------

export function Materials({ ix }: { ix: ProfessionsIndex }) {
  const { search, set } = useQuests()
  const all = ix.file.materials
  const forms = useMemo(() => [...new Set(all.map((m) => m.form))], [all])
  const q = (search.q ?? '').toLowerCase()
  const list = all
    .filter((m) => (!search.form || m.form === search.form) && (!q || `${m.name} ${m.src} ${m.uses}`.toLowerCase().includes(q)))
    .sort((a, b) => Number(b.form === 'gas') - Number(a.form === 'gas'))
  return (
    <div className="p-4">
      <div className="mb-3 flex flex-wrap items-center gap-2">
        <Filter placeholder="Filter by name, source or use…" />
        <button type="button" onClick={() => set({ form: undefined })} className={cn('rounded-md px-2 py-0.5 text-sm hover:bg-muted', !search.form && 'bg-muted font-medium')}>
          all
        </button>
        {forms.map((f) => (
          <button key={f} type="button" onClick={() => set({ form: f })} className={cn('rounded-md px-2 py-0.5 text-sm hover:bg-muted', search.form === f && 'bg-muted font-medium', f === 'gas' && 'text-fluid')}>
            {f}
          </button>
        ))}
        <span className="text-xs text-muted-foreground">{list.length} shown</span>
      </div>
      <table className="w-full max-w-5xl text-sm">
        <thead className="text-left text-xs text-muted-foreground">
          <tr className="border-b">
            <th className="py-1 pr-3 font-medium">Name</th>
            <th className="pr-3 font-medium">Form</th>
            <th className="pr-3 font-medium">Source</th>
            <th className="pr-3 text-right font-medium">Made</th>
            <th className="pr-3 text-right font-medium">Used</th>
            <th className="pr-3 text-right font-medium">Named</th>
            <th className="font-medium">In the pack</th>
          </tr>
        </thead>
        <tbody>
          {list.map((m) => (
            <tr key={m.name} className={cn('border-b border-border/50 hover:bg-muted/40', search.sel === matKey(m.name) && 'bg-hl/10')}>
              <td className="py-0.5 pr-3">
                <MatName ix={ix} name={m.name} />
                {m.proposed && <span className="ml-1 text-[10px] text-muted-foreground">proposed</span>}
              </td>
              <td className="pr-3 text-xs text-muted-foreground">{m.form}</td>
              <td className="pr-3 text-xs">{m.src}</td>
              <td className="pr-3 text-right tabular-nums">{m.made.length || ''}</td>
              <td className="pr-3 text-right tabular-nums">{m.used.length || ''}</td>
              <td className="pr-3 text-right text-muted-foreground tabular-nums">{m.form === 'gas' ? m.mentioned.length : ''}</td>
              <td className="font-mono text-[10px] text-muted-foreground">
                {m.pack.map((k) => (
                  <span key={k} data-entry={k} className="mr-2">
                    {k.slice(k.indexOf(':') + 1)}
                  </span>
                ))}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
