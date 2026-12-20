// Small pieces the professions tab's views and detail panel share (B-040): the
// professions' colours, the selection, and clickable names that are entries
// (right-click for their links, like everything else in the visualizer).
import type { ReactNode } from 'react'
import { useNavigate, useSearch } from '@tanstack/react-router'
import { cn } from '@/lib/utils'
import type { QuestsSearch } from '@/router'
import { matKey, PROF_CODES, profName, type ProfessionsIndex } from '@/shared/professions'

/** One hue per profession, in PROFS order; mid lightness reads in both themes. */
const HUES = [35, 0, 250, 135, 300, 275, 75, 190, 55]
export const profColor = (code: string | undefined, alpha = 1) => {
  const i = code ? PROF_CODES.indexOf(code) : -1
  return i < 0 ? `oklch(0.6 0 0 / ${alpha})` : `oklch(0.66 0.14 ${HUES[i]} / ${alpha})`
}
/** Path A and path B. */
export const SIDE_COLOR = { A: 'oklch(0.68 0.13 230)', B: 'oklch(0.68 0.13 25)' } as const
export const REWARD_COLOR: Record<string, string> = { filler: 'oklch(0.7 0.12 150)', frame: 'oklch(0.66 0.12 260)', gear: 'oklch(0.7 0.13 70)', modulator: 'oklch(0.66 0.16 330)' }

export function useQuests() {
  const search = useSearch({ from: '/quests' }) as QuestsSearch
  const navigate = useNavigate({ from: '/quests' })
  const set = (patch: Partial<QuestsSearch>, replace = false) => navigate({ search: (prev: QuestsSearch) => ({ ...prev, ...patch }), replace })
  /** Select an entry (and a step of it); clicking the selected one again closes it. */
  const select = (key: string, step?: number) => set(search.sel === key && search.step === step && !search.quest ? { sel: undefined, step: undefined } : { sel: key, step, quest: undefined })
  return { search, set, select }
}

/** A profession's three letters on its colour. */
export function ProfChip({ code, className, full }: { code: string; className?: string; full?: boolean }) {
  return (
    <span
      data-entry={`prof:${code}`}
      title={profName(code)}
      className={cn('inline-flex shrink-0 items-center rounded px-1 font-mono text-[10px] leading-4 font-semibold text-white', className)}
      style={{ background: profColor(code) }}
    >
      {full ? profName(code) : code}
    </span>
  )
}

/** A clickable design entry: selects it, and right-click offers its links. */
export function EntryLink({ k, step, children, className, title }: { k: string; step?: number; children: ReactNode; className?: string; title?: string }) {
  const { search, select } = useQuests()
  const on = search.sel === k && (step === undefined || search.step === step)
  return (
    <button
      type="button"
      data-entry={k}
      title={title}
      onClick={(e) => {
        e.stopPropagation()
        select(k, step)
      }}
      className={cn('cursor-pointer text-left underline decoration-dotted decoration-foreground/30 underline-offset-2 hover:decoration-foreground', on && 'text-hl decoration-hl', className)}
    >
      {children}
    </button>
  )
}

/** A material's name in a step: a link when the palette knows it (a gas in its colour), plain otherwise. */
export function MatName({ ix, name }: { ix: ProfessionsIndex; name: string }) {
  const m = ix.materials.get(name)
  if (!m) return <span className="text-muted-foreground">{name}</span>
  return (
    <EntryLink k={matKey(m.name)} className={m.form === 'gas' ? 'text-fluid' : m.form === 'fluid' ? 'text-fluid/80' : undefined} title={`${m.form}, from ${m.src}`}>
      {name}
    </EntryLink>
  )
}

/** A list of material names, comma-separated, each a link. */
export function MatList({ ix, names }: { ix: ProfessionsIndex; names: readonly string[] }) {
  if (!names.length) return <span className="text-muted-foreground">nothing</span>
  return (
    <>
      {names.map((n, i) => (
        <span key={i}>
          {i > 0 && ', '}
          <MatName ix={ix} name={n} />
        </span>
      ))}
    </>
  )
}
