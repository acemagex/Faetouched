// The professions tab's detail panel (B-040): any design entry (a profession,
// core, path, chain, signature, milestone or material) with its steps, and for
// a material or gas every place it is made, used or (gases) named. Names that
// match an item or fluid in the pack carry that entry's own right-click links.
import type { ReactNode } from 'react'
import { BookOpen } from 'lucide-react'
import { usePack } from '@/lib/data'
import { bookOf, useText } from '@/lib/professions'
import { questFor, questSettings } from '@/shared/quest-layout'
import {
  coreKey,
  msKey,
  parsePathKey,
  pathKey,
  PROF_KIND_LABEL,
  profEntryName,
  profName,
  sigKey,
  tierName,
  type ProfessionsIndex,
  type ProfKind,
  type Step,
  type Use,
} from '@/shared/professions'
import { isRefKey, refOf } from '@/shared/keys'
import { displayName } from '@/lib/data'
import { cn } from '@/lib/utils'
import { EntryHeader, SectionTitle } from '@/components/entry-header'
import { EmptyState } from '@/components/states'
import { RefIcon } from '@/components/slot'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { EntryLink, MatList, ProfChip, REWARD_COLOR, SIDE_COLOR, useQuests } from '@/components/prof-bits'

function Section({ title, children }: { title: ReactNode; children: ReactNode }) {
  return (
    <section className="space-y-1.5 border-b p-4 last:border-b-0">
      <SectionTitle>{title}</SectionTitle>
      {children}
    </section>
  )
}

/** One step: technique, machine, inputs → outputs, what is done. */
export function StepView({ ix, step, n, owner, on }: { ix: ProfessionsIndex; step: Step; n: number; owner: string; on?: boolean }) {
  const { select } = useQuests()
  return (
    <li
      className={cn('cursor-pointer rounded-md border p-2 text-sm hover:bg-muted/50', on && 'border-hl bg-hl/10')}
      onClick={() => select(owner, n)}
      data-step={n}
    >
      <div className="flex flex-wrap items-center gap-1.5">
        <span className="font-mono text-xs text-muted-foreground">{n + 1}</span>
        {step.by && <ProfChip code={step.by} />}
        {step.t && <Badge variant="secondary">{step.t}</Badge>}
        <span className="text-xs text-muted-foreground">{step.m}</span>
      </div>
      <div className="mt-1 text-xs">
        <MatList ix={ix} names={step.in} /> <span className="text-muted-foreground">→</span> <MatList ix={ix} names={step.out} />
      </div>
      <div className="mt-1 text-xs text-foreground/80">{step.do}</div>
    </li>
  )
}

function Steps({ ix, steps, owner }: { ix: ProfessionsIndex; steps: Step[]; owner: string }) {
  const { search } = useQuests()
  return (
    <ol className="space-y-1.5">
      {steps.map((s, i) => (
        <StepView key={i} ix={ix} step={s} n={i} owner={owner} on={search.sel === owner && search.step === i} />
      ))}
    </ol>
  )
}

/** Where a material appears, grouped; each place selects its path or chain at that step. */
function UseList({ ix, uses, empty }: { ix: ProfessionsIndex; uses: Use[]; empty: string }) {
  if (!uses.length) return <EmptyState compact title={empty} />
  return (
    <ul className="space-y-0.5 text-xs">
      {uses.map((u, i) => (
        <li key={i}>
          <EntryLink k={u.key} step={u.step >= 0 ? u.step : undefined}>
            {useText(ix, u)}
          </EntryLink>
        </li>
      ))}
    </ul>
  )
}

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="text-sm">
      <span className="text-xs text-muted-foreground">{label}: </span>
      {children}
    </div>
  )
}

function Body({ ix, k }: { ix: ProfessionsIndex; k: string }) {
  const pack = usePack()
  const kind = k.slice(0, k.indexOf(':')) as ProfKind
  const id = k.slice(k.indexOf(':') + 1)
  const f = ix.file

  switch (kind) {
    case 'prof': {
      const sigs = f.signatures.filter((s) => s.of === id)
      return (
        <>
          <Section title="Tiers">
            <ul className="space-y-1 text-sm">
              {[1, 2, 3, 4, 5].map((t) => {
                const p = ix.primaries.get(`${id}.${t}`)
                return (
                  <li key={t}>
                    <span className="text-xs text-muted-foreground">T{t} {tierName(t)} · </span>
                    <EntryLink k={coreKey(id, t)}>core</EntryLink>
                    {p && (
                      <>
                        {' · '}
                        {p.title}: <EntryLink k={pathKey(id, t, 'A')}>{p.A.name}</EntryLink> or <EntryLink k={pathKey(id, t, 'B')}>{p.B.name}</EntryLink>
                      </>
                    )}
                  </li>
                )
              })}
            </ul>
          </Section>
          <Section title="Signature processes">
            {sigs.map((s) => (
              <div key={s.id} className="text-sm">
                <EntryLink k={sigKey(s.id)}>{s.name}</EntryLink> <span className="text-xs text-muted-foreground">(core {s.core}, {s.modulators.length} modulators)</span>
              </div>
            ))}
          </Section>
          <Section title="Crossings">
            {[2, 3, 4, 5].map((t) => {
              const cs = f.chains.filter((c) => c.tier === t && c.profs.includes(id))
              return (
                <div key={t} className="text-xs">
                  <span className="text-muted-foreground">T{t}: </span>
                  {cs.length === 0 ? 'none' : cs.map((c, i) => (
                    <span key={c.key}>
                      {i > 0 && ' · '}
                      <EntryLink k={c.key}>{c.name}</EntryLink>
                    </span>
                  ))}
                </div>
              )
            })}
          </Section>
        </>
      )
    }
    case 'core': {
      const c = ix.cores.get(k)
      if (!c) return <EmptyState compact title="Not in the design." />
      const sigs = f.signatures.filter((s) => s.of === c.prof && s.core === c.tier)
      return (
        <Section title="Shared core">
          <Field label="Machines">{c.machines.join('; ')}</Field>
          {c.technique && <Field label="Technique">{c.technique}</Field>}
          <Field label="Teaches">{c.teaches}</Field>
          <Field label="Makes">
            <MatList ix={ix} names={c.makes} />
          </Field>
          {sigs.length > 0 && (
            <Field label="Founds">
              {sigs.map((s, i) => (
                <span key={s.id}>
                  {i > 0 && ', '}
                  <EntryLink k={sigKey(s.id)}>{s.name}</EntryLink>
                </span>
              ))}
            </Field>
          )}
          {c.tier <= 5 && ix.primaries.get(`${c.prof}.${c.tier}`) && (
            <Field label="Then the fork">
              <EntryLink k={pathKey(c.prof, c.tier, 'A')}>{ix.primaries.get(`${c.prof}.${c.tier}`)!.question}</EntryLink>
            </Field>
          )}
        </Section>
      )
    }
    case 'path': {
      const { prof, tier, side } = parsePathKey(k)
      const p = ix.primaries.get(`${prof}.${tier}`)
      if (!p) return <EmptyState compact title="Not in the design." />
      const other = side === 'A' ? 'B' : 'A'
      const ms = f.milestones.find((m) => m.after === tier)
      return (
        <>
          <Section title={`${p.title}: the fork`}>
            <div className="text-sm italic">{p.question}</div>
            <div className="text-xs">
              The other path: <EntryLink k={pathKey(prof, tier, other)}>{p[other].name}</EntryLink>. Before it: the <EntryLink k={coreKey(prof, tier)}>tier {tier} core</EntryLink>.
            </div>
          </Section>
          <Section title="Tradeoff">
            <div className="text-sm">{p[side].tradeoff}</div>
          </Section>
          <Section title={`Steps (${p[side].steps.length})`}>
            <Steps ix={ix} steps={p[side].steps} owner={k} />
          </Section>
          {ms && (
            <Section title="Milestone part">
              <div className="text-sm">
                <MatList ix={ix} names={[ms.parts[prof] ?? '?']} /> for <EntryLink k={msKey(ms.id)}>{ms.id} {ms.name}</EntryLink>
              </div>
            </Section>
          )}
        </>
      )
    }
    case 'chain': {
      const c = ix.chains.get(k)
      if (!c) return <EmptyState compact title="Not in the design." />
      const r = c.reward
      return (
        <>
          <Section title="Who">
            <div className="flex flex-wrap items-center gap-1 text-sm">
              {c.profs.map((p) => (
                <ProfChip key={p} code={p} full />
              ))}
              <span className="text-xs text-muted-foreground">from their tier {c.tier} cores:</span>
              {c.profs.map((p, i) => (
                <span key={p} className="text-xs">
                  {i > 0 && ', '}
                  <EntryLink k={coreKey(p, c.tier)}>{p}</EntryLink>
                </span>
              ))}
            </div>
          </Section>
          <Section title={`Steps (${c.steps.length})`}>
            <Steps ix={ix} steps={c.steps} owner={k} />
          </Section>
          <Section title="Reward">
            <div className="flex items-center gap-1.5">
              <Badge style={{ background: REWARD_COLOR[r.type], color: 'white' }}>{r.type}</Badge>
              <span className="text-sm">{r.what}</span>
            </div>
            {r.modulates && (
              <Field label="Modulates">
                <EntryLink k={sigKey(r.modulates)}>{ix.sigs.get(r.modulates)?.name ?? r.modulates}</EntryLink>
                {r.kind && <span className="text-xs text-muted-foreground"> ({r.kind})</span>}
              </Field>
            )}
            {r.add && <Field label="Adds">{r.add}</Field>}
            {r.changes && <Field label="Changes">{r.changes}</Field>}
            {r.complication && <Field label="Complication">{r.complication}</Field>}
          </Section>
        </>
      )
    }
    case 'sig': {
      const s = ix.sigs.get(id)
      if (!s) return <EmptyState compact title="Not in the design." />
      return (
        <>
          <Section title="Base">
            <Field label="Of">
              <ProfChip code={s.of} full /> from the <EntryLink k={coreKey(s.of, s.core)}>tier {s.core} core</EntryLink>
            </Field>
            <Field label="Makes">
              <MatList ix={ix} names={[s.makes]} />
            </Field>
            <Field label="From">{s.from}</Field>
          </Section>
          <Section title={`Modulators (${s.modulators.length})`}>
            <ol className="space-y-1.5">
              {s.modulators.map((m, i) => (
                <li key={i} className="rounded-md border p-2 text-xs">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <Badge variant="secondary">{m.kind}</Badge>
                    <span className="text-muted-foreground">{m.via ? `tier ${m.core} chain reward` : `core ${m.core}`}</span>
                    {m.via && <EntryLink k={m.via}>{ix.chains.get(m.via)?.name ?? m.via}</EntryLink>}
                  </div>
                  {m.what && <div className="mt-1 font-medium">{m.what}</div>}
                  <div className="mt-1">
                    <span className="text-muted-foreground">adds </span>
                    {m.add}
                  </div>
                  <div>
                    <span className="text-muted-foreground">changes </span>
                    {m.changes}
                  </div>
                  <div>
                    <span className="text-muted-foreground">but </span>
                    {m.complication}
                  </div>
                </li>
              ))}
            </ol>
          </Section>
        </>
      )
    }
    case 'ms': {
      const m = ix.milestones.get(id)
      if (!m) return <EmptyState compact title="Not in the design." />
      return (
        <>
          <Section title="Story">
            <div className="text-sm">{m.story}</div>
            <Field label="After">
              tier {m.after} {tierName(m.after)}
              {m.opens ? `; opens tier ${m.opens} ${tierName(m.opens)}` : '; the last milestone'}
            </Field>
          </Section>
          <Section title="Parts">
            <ul className="space-y-0.5 text-sm">
              {Object.entries(m.parts).map(([p, part]) => (
                <li key={p} className="flex items-center gap-1.5">
                  <ProfChip code={p} />
                  <MatList ix={ix} names={[part]} />
                  <span className="text-xs text-muted-foreground">
                    after <EntryLink k={pathKey(p, m.after, 'A')}>A</EntryLink> or <EntryLink k={pathKey(p, m.after, 'B')}>B</EntryLink>
                  </span>
                </li>
              ))}
            </ul>
          </Section>
          <Section title="How it is built">
            <div className="text-sm">{m.how}</div>
          </Section>
        </>
      )
    }
    case 'mat': {
      const m = ix.materials.get(id)
      if (!m) return <EmptyState compact title="Not in the palette." />
      return (
        <>
          <Section title="Material">
            <Field label="Form">{m.form}</Field>
            <Field label="Source">{m.src}</Field>
            <Field label="Status">
              {m.st}
              {m.proposed ? ' (a proposed gas)' : ''}
              {m.added ? ` (added in ${m.added.split('/').at(-1)})` : ''}
            </Field>
            <Field label="Planned uses">{m.uses}</Field>
          </Section>
          {m.pack.length > 0 && (
            <Section title="In the pack (same name)">
              <ul className="space-y-1">
                {m.pack.map((key) => (
                  <li key={key} data-entry={key} className="flex items-center gap-2 text-sm">
                    {isRefKey(key) && <RefIcon r={refOf(key)} size={20} />}
                    <span>{displayName(pack, refOf(key))}</span>
                    <span className="font-mono text-[10px] text-muted-foreground">{key.slice(key.indexOf(':') + 1)}</span>
                  </li>
                ))}
              </ul>
              <div className="text-[11px] text-muted-foreground">Right-click for its recipes, biomes and mod.</div>
            </Section>
          )}
          <Section title={`Made in (${m.made.length})`}>
            <UseList ix={ix} uses={m.made} empty={m.src === 'raw' || m.src === 'merchant' ? `None: it comes ${m.src === 'raw' ? 'from the world' : 'from the merchant'}.` : 'No step makes it.'} />
          </Section>
          <Section title={`Used in (${m.used.length})`}>
            <UseList ix={ix} uses={m.used} empty="No step takes it in." />
          </Section>
          {m.form === 'gas' && (
            <Section title={`Named in (${m.mentioned.length})`}>
              <UseList ix={ix} uses={m.mentioned} empty="Not named in any other step." />
            </Section>
          )}
        </>
      )
    }
  }
  return <EmptyState compact title="Unknown entry." />
}

/** The panel for the selected entry; in the quest book, also what FTB Quests would be told. */
export function ProfessionDetail({ ix, k, inBook }: { ix: ProfessionsIndex; k: string; inBook: boolean }) {
  const { search, set } = useQuests()
  const kind = k.slice(0, k.indexOf(':')) as ProfKind
  const book = bookOf(ix)
  const clicked = search.quest ? book.byId.get(search.quest) : undefined
  const quest = clicked?.key === k ? clicked : questFor(book, k, search.step)
  const sub = (() => {
    const id = k.slice(k.indexOf(':') + 1)
    if (kind === 'path') {
      const { prof, tier, side } = parsePathKey(k)
      return (
        <span className="inline-flex items-center gap-1">
          <ProfChip code={prof} /> tier {tier} {tierName(tier)}, path <b style={{ color: SIDE_COLOR[side] }}>{side}</b>
        </span>
      )
    }
    if (kind === 'chain') {
      const c = ix.chains.get(k)
      return c && `${c.kind} chain, tier ${c.tier} ${tierName(c.tier)}`
    }
    if (kind === 'core') return `${profName(id.split('.')[0])}, tier ${id.split('.')[1]}`
    return PROF_KIND_LABEL[kind]
  })()
  return (
    <div>
      <EntryHeader entry={k} title={profEntryName(ix, k)} id={k} onClose={() => set({ sel: undefined, step: undefined, quest: undefined })}>
        {sub}
      </EntryHeader>
      {quest && !inBook && (
        <div className="border-b px-4 py-2">
          <Button variant="outline" size="sm" onClick={() => set({ view: 'book', ch: quest.chapter })}>
            <BookOpen /> Show in quest book
          </Button>
        </div>
      )}
      {quest && inBook && (
        <Section title="Quest (FTB Quests)">
          <ul className="font-mono text-[11px] text-muted-foreground">
            {questSettings(quest, book).map((l) => (
              <li key={l}>{l}</li>
            ))}
          </ul>
        </Section>
      )}
      <Body ix={ix} k={k} />
    </div>
  )
}

