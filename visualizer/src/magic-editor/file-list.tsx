// Every file the editor works on, by kind, with what is changed, new or refused.
import { useMemo, useState } from 'react'
import { ChevronRight, Plus, TriangleAlert } from 'lucide-react'
import { IconButton, TextInput } from '@/components/editor/controls'
import { cn } from '@/lib/utils'
import { compareIds, EDITED, EDITED_KINDS, kindWord, type Kind } from './data'
import { diskFile, uidOf } from './drafts'
import { aKind } from './form'
import { keyOf } from './rules'
import { isChanged, parsedOnce } from './state'
import { useKnown, type Known } from './store'

export interface Row {
  uid: string
  kind: Kind
  id: string
  name?: string
  mark?: 'new' | 'changed' | 'goes' | 'own'
  refused: boolean
  /** The editor can't read it; whether Cantrip can is another matter. */
  unread: boolean
}

export function rowsOf(known: Known, kind: Kind): Row[] {
  const { state, work, reading, names } = known
  const drafts = work.drafts.filter((d) => d.kind === kind)
  const ids = new Set([...state.files.filter((f) => f.kind === kind).map((f) => f.id), ...drafts.map((d) => d.id)])
  return [...ids].toSorted(compareIds).flatMap((id): Row[] => {
    const draft = drafts.find((d) => d.id === id)
    const file = diskFile(state, kind, id)
    const unread = !draft && file !== undefined && 'broken' in parsedOnce(file)
    // Taken back before it was ever saved.
    if (draft?.gone && draft.base === null) return []
    const changed = draft && isChanged(state, draft)
    return [
      {
        uid: draft?.uid ?? uidOf(kind, id),
        kind,
        id,
        name: names.get(`${kind} ${id}`),
        refused: !draft?.gone && (reading.get(keyOf(kind, id))?.problems.length ?? 0) > 0,
        unread,
        ...(draft?.gone ? { mark: 'goes' } : draft?.base === null ? { mark: 'new' } : changed ? { mark: 'changed' } : !draft && file?.own ? { mark: 'own' } : {}),
      },
    ]
  })
}

const MARKS = { new: 'new', changed: 'changed', goes: 'goes', own: 'Cantrip’s' }

export function FileList({ open, onOpen, onNew, className }: { open?: string; onOpen(uid: string): void; onNew(kind: Kind): void; className?: string }) {
  const known = useKnown()
  const [text, setText] = useState('')
  const [shut, setShut] = useState<readonly Kind[]>([])
  const rows = useMemo(() => new Map(EDITED_KINDS.map((k) => [k, rowsOf(known, k)])), [known])
  const words = text.toLowerCase().split(/\s+/).filter(Boolean)
  return (
    <nav aria-label="Files" className={cn('flex min-h-0 flex-col', className)}>
      <div className="border-b p-2" data-own-undo>
        <TextInput aria-label="Find a file" placeholder="Find a file by name or ID" value={text || undefined} onChange={(v) => setText(typeof v === 'string' ? v : '')} />
      </div>
      <div className="relative min-h-0 flex-1 overflow-y-auto p-2">
        {EDITED_KINDS.map((kind) => {
          const all = rows.get(kind)!
          const shown = all.filter((r) => words.every((w) => r.id.includes(w) || r.name?.toLowerCase().includes(w)))
          if (words.length > 0 && shown.length === 0) return null
          const isOpen = words.length > 0 || !shut.includes(kind)
          return (
            <section key={kind} className="mb-1.5">
              <div className="flex items-center gap-1">
                <button type="button" aria-expanded={isOpen} title={EDITED[kind]!.says} onClick={() => setShut(isOpen ? [...shut, kind] : shut.filter((k) => k !== kind))} className="flex min-w-0 flex-1 items-center gap-1 rounded-md px-1 py-1 text-left text-sm font-medium outline-none hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50">
                  <ChevronRight className={cn('size-3.5 shrink-0 text-muted-foreground transition-transform', isOpen && 'rotate-90')} />
                  {EDITED[kind]!.many}
                  <span className="text-xs font-normal text-muted-foreground tabular-nums">{all.length}</span>
                </button>
                <IconButton label={`New ${kindWord(kind)}`} onClick={() => onNew(kind)}>
                  <Plus />
                </IconButton>
              </div>
              {isOpen && (
                <ul className="ml-3 border-l pl-1">
                  {shown.map((r) => (
                    <li key={r.uid}>
                      <button
                        type="button"
                        aria-current={r.uid === open ? 'true' : undefined}
                        title={r.id}
                        onClick={() => onOpen(r.uid)}
                        className={cn('flex w-full items-baseline gap-2 rounded-md px-2 py-0.5 text-left text-sm outline-none hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50', r.uid === open && 'bg-muted font-medium shadow-[inset_2px_0_0_var(--hl)]')}
                      >
                        <span className={cn('min-w-0 truncate', !r.name && 'font-mono text-xs', r.mark === 'goes' && 'line-through')}>{r.name ?? r.id.replace(/^faetouched:/, '')}</span>
                        {r.name && <span className="min-w-0 truncate font-mono text-xs text-muted-foreground">{r.id.replace(/^faetouched:/, '')}</span>}
                        <span className="ml-auto flex shrink-0 items-center gap-1 text-xs text-muted-foreground">
                          {(r.refused || r.unread) && <TriangleAlert className="size-3.5 self-center text-destructive" aria-label={r.refused ? 'Cantrip would refuse it' : 'The editor can’t work on it'} />}
                          {r.mark && <span className={cn(r.mark !== 'own' && 'text-hl')}>{MARKS[r.mark]}</span>}
                        </span>
                      </button>
                    </li>
                  ))}
                  {shown.length === 0 && (
                    <li className="px-2 py-0.5 text-xs text-muted-foreground">
                      None yet.{' '}
                      <button type="button" className="underline underline-offset-2 hover:text-foreground" onClick={() => onNew(kind)}>
                        Make {aKind(kind)}
                      </button>
                    </li>
                  )}
                </ul>
              )}
            </section>
          )
        })}
      </div>
    </nav>
  )
}
