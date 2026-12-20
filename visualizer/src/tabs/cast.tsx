// The Cast & places tab (B-198): structured planning sheets for every faction,
// rule, boss, mob, NPC, structure, biome and world feature in Faetouched.
//
// Reads and writes visualizer/cast-and-places.json through the Vite dev server
// (GET /__cast, POST /__cast/mutate) using a per-entry serialized save queue
// (src/lib/cast-store.ts). Field definitions live in src/shared/cast.ts.
import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { useNavigate, useSearch } from '@tanstack/react-router'
import { Dialog } from '@base-ui/react/dialog'
import {
  ArrowUpRight,
  Check,
  ChevronLeft,
  ChevronRight,
  Circle,
  CircleCheck,
  CircleDot,
  CircleHelp,
  Copy,
  Link2,
  LoaderCircle,
  Pencil,
  Plus,
  RotateCcw,
  Trash2,
  TriangleAlert,
  X,
} from 'lucide-react'
import { cn } from '@/lib/utils'
import { copyToClipboard } from '@/lib/jump'
import {
  ENTRY_KINDS,
  KIND_META,
  SIDEBAR_GROUPS,
  entryProgress,
  formatFieldValue,
  hiddenFilledFields,
  isFieldFilled,
  normalizeKinds,
  sectionsForKinds,
  sidebarGroupOf,
  unresolvedQuestionCount,
  type CastEntry,
  type EntryKind,
  type FieldDef,
  type FieldValue,
  type OpenQuestion,
  type ProgressStatus,
} from '@/shared/cast'
import { effectiveEntry, hasDraft, useCastStore, type EntrySaveState } from '@/lib/cast-store'
import type { CastSearch } from '@/router'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Badge } from '@/components/ui/badge'
import { EmptyState, ErrorState, Loading } from '@/components/states'

// --- URL search helper ---------------------------------------------------------------------

function useCastSearch() {
  const search = useSearch({ from: '/cast' }) as CastSearch
  const navigate = useNavigate({ from: '/cast' })
  const set = (patch: Partial<CastSearch>, replace?: boolean) =>
    navigate({
      search: (prev: CastSearch) => ({ ...prev, ...patch }),
      replace: replace ?? ('q' in patch),
    })
  return [search, set] as const
}

// --- Styling helpers -----------------------------------------------------------------------

const CONTROL_BASE =
  'w-full rounded-lg border border-input bg-transparent px-2.5 py-1.5 text-sm transition-colors outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:pointer-events-none disabled:opacity-50 dark:bg-input/30'

const SELECT_CLS = 'h-8 w-full rounded-md border border-input bg-background px-2 text-sm outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50'

function formatTime(ts: number): string {
  const d = new Date(ts)
  return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
}

function formatDate(iso: string): string {
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return iso
  return d.toLocaleDateString([], { month: 'short', day: 'numeric' })
}

function StatusIcon({ status, className }: { status: ProgressStatus; className?: string }) {
  if (status === 'ready') return <CircleCheck className={cn('size-3.5 shrink-0 text-raw', className)} />
  if (status === 'part_filled') return <CircleDot className={cn('size-3.5 shrink-0 text-hl', className)} />
  return <Circle className={cn('size-3.5 shrink-0 text-muted-foreground/45', className)} />
}

// --- Field controls ------------------------------------------------------------------------

function NumberField({
  id,
  field,
  value,
  onChange,
  onBlur,
}: {
  id: string
  field: FieldDef
  value: number | undefined
  onChange(val: number | null): void
  onBlur(): void
}) {
  const [text, setText] = useState(() => (value === undefined ? '' : String(value)))
  const focused = useRef(false)

  useEffect(() => {
    if (!focused.current) setText(value === undefined ? '' : String(value))
  }, [value])

  return (
    <Input
      id={id}
      type="number"
      className="max-w-44 tabular-nums"
      value={text}
      min={field.min}
      max={field.max}
      step={field.step ?? 'any'}
      placeholder={field.placeholder ?? 'Not set'}
      onFocus={() => {
        focused.current = true
      }}
      onChange={(e) => {
        const raw = e.target.value
        setText(raw)
        if (raw.trim() === '') {
          onChange(null)
          return
        }
        const n = Number(raw)
        if (Number.isFinite(n)) onChange(n)
      }}
      onBlur={() => {
        focused.current = false
        if (text.trim() === '') {
          setText('')
          if (value !== undefined) onChange(null)
        } else {
          const n = Number(text)
          if (Number.isFinite(n)) {
            setText(String(n))
            if (n !== value) onChange(n)
          } else {
            setText(value === undefined ? '' : String(value))
          }
        }
        onBlur()
      }}
    />
  )
}

function FieldRow({
  entryId,
  field,
  value,
  onChange,
  onBlur,
}: {
  entryId: string
  field: FieldDef
  value: FieldValue | undefined
  onChange(val: FieldValue | null, immediate?: boolean): void
  onBlur(): void
}) {
  const inputId = `cast-${entryId}-${field.id}`
  const filled = isFieldFilled(value)

  const renderControl = () => {
    if (field.type === 'text') {
      const str = typeof value === 'string' ? value : ''
      return (
        <Input
          id={inputId}
          value={str}
          placeholder={field.placeholder ?? ''}
          onChange={(e) => onChange(e.target.value, false)}
          onBlur={onBlur}
        />
      )
    }

    if (field.type === 'textarea') {
      const str = typeof value === 'string' ? value : ''
      return (
        <textarea
          id={inputId}
          rows={field.rows ?? 2}
          className={cn(CONTROL_BASE, 'min-h-[3.5rem] resize-y leading-relaxed')}
          value={str}
          placeholder={field.placeholder ?? ''}
          onChange={(e) => onChange(e.target.value, false)}
          onBlur={onBlur}
        />
      )
    }

    if (field.type === 'select') {
      const str = typeof value === 'string' ? value : ''
      return (
        <select
          id={inputId}
          className={cn(CONTROL_BASE, 'h-8 max-w-md bg-background py-0', !str && 'text-muted-foreground')}
          value={str}
          onChange={(e) => onChange(e.target.value || null, true)}
        >
          <option value="">— Not set —</option>
          {(field.options ?? []).map((opt) => (
            <option key={opt.value} value={opt.value}>
              {opt.label}
            </option>
          ))}
        </select>
      )
    }

    if (field.type === 'multiselect') {
      const chosen = Array.isArray(value) ? value : []
      const toggle = (optValue: string) => {
        const next = chosen.includes(optValue) ? chosen.filter((v) => v !== optValue) : [...chosen, optValue]
        onChange(next.length > 0 ? next : null, true)
      }
      return (
        <div className="flex flex-wrap gap-1.5" role="group" aria-labelledby={`${inputId}-label`}>
          {(field.options ?? []).map((opt) => {
            const active = chosen.includes(opt.value)
            return (
              <button
                key={opt.value}
                type="button"
                aria-pressed={active}
                onClick={() => toggle(opt.value)}
                className={cn(
                  'inline-flex items-center gap-1 rounded-md border px-2.5 py-1 text-xs transition-colors outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/50',
                  active
                    ? 'border-hl/70 bg-hl/15 font-medium text-foreground'
                    : 'border-border bg-background text-muted-foreground hover:bg-muted hover:text-foreground',
                )}
              >
                {active && <Check className="size-3 text-hl" />}
                {opt.label}
              </button>
            )
          })}
        </div>
      )
    }

    if (field.type === 'boolean') {
      const bool = typeof value === 'boolean' ? value : undefined
      return (
        <div className="inline-flex items-center gap-1.5" role="group" aria-labelledby={`${inputId}-label`}>
          <div className="inline-flex overflow-hidden rounded-md border border-border">
            <button
              type="button"
              aria-pressed={bool === true}
              onClick={() => onChange(bool === true ? null : true, true)}
              className={cn(
                'px-3 py-1 text-xs font-medium transition-colors outline-none focus-visible:ring-2 focus-visible:ring-ring/50',
                bool === true ? 'bg-primary text-primary-foreground' : 'bg-background text-muted-foreground hover:bg-muted hover:text-foreground',
              )}
            >
              Yes
            </button>
            <button
              type="button"
              aria-pressed={bool === false}
              onClick={() => onChange(bool === false ? null : false, true)}
              className={cn(
                'border-l border-border px-3 py-1 text-xs font-medium transition-colors outline-none focus-visible:ring-2 focus-visible:ring-ring/50',
                bool === false ? 'bg-secondary font-semibold text-foreground' : 'bg-background text-muted-foreground hover:bg-muted hover:text-foreground',
              )}
            >
              No
            </button>
          </div>
          {bool !== undefined ? (
            <button
              type="button"
              onClick={() => onChange(null, true)}
              className="text-xs text-muted-foreground hover:text-foreground hover:underline"
            >
              Clear
            </button>
          ) : (
            <span className="text-xs text-muted-foreground">Not set</span>
          )}
        </div>
      )
    }

    // field.type === 'number'
    return (
      <NumberField
        key={`${entryId}:${field.id}`}
        id={inputId}
        field={field}
        value={typeof value === 'number' ? value : undefined}
        onChange={(n) => onChange(n, false)}
        onBlur={onBlur}
      />
    )
  }

  return (
    <div className={cn('grid gap-2 px-4 py-3 md:grid-cols-[15.5rem_1fr] md:gap-5', filled && 'bg-raw/[0.025]')}>
      <div className="min-w-0">
        <label
          id={`${inputId}-label`}
          htmlFor={field.type === 'multiselect' || field.type === 'boolean' ? undefined : inputId}
          className="flex items-baseline gap-1.5 text-sm font-medium text-foreground"
        >
          <span>{field.label}</span>
          {field.optional && <span className="text-[11px] font-normal text-muted-foreground">(optional)</span>}
        </label>
        {field.hint && <p className="mt-0.5 text-xs leading-snug text-muted-foreground">{field.hint}</p>}
      </div>
      <div className="min-w-0">{renderControl()}</div>
    </div>
  )
}

// --- Dialogs (Add & Remove) ----------------------------------------------------------------

function AddEntryDialog({
  open,
  onOpenChange,
  onCreated,
}: {
  open: boolean
  onOpenChange(open: boolean): void
  onCreated(entry: CastEntry): void
}) {
  const addEntry = useCastStore((s) => s.addEntry)
  const [name, setName] = useState('')
  const [kinds, setKinds] = useState<EntryKind[]>(['mob'])
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string>()
  const nameRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    if (!open) return
    setName('')
    setKinds(['mob'])
    setError(undefined)
    setSubmitting(false)
  }, [open])

  const toggleKind = (k: EntryKind) => {
    setKinds((prev) => {
      if (prev.includes(k)) return prev.length > 1 ? prev.filter((x) => x !== k) : prev
      return normalizeKinds([...prev, k])
    })
  }

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    const trimmed = name.trim()
    if (!trimmed) {
      setError('Give the entry a name.')
      return
    }
    setSubmitting(true)
    setError(undefined)
    const res = await addEntry(trimmed, kinds)
    setSubmitting(false)
    if (!res.ok) {
      setError(res.error)
      return
    }
    onOpenChange(false)
    onCreated(res.entry)
  }

  return (
    <Dialog.Root open={open} onOpenChange={onOpenChange}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-50 bg-background/60 backdrop-blur-[2px] transition-opacity data-ending-style:opacity-0 data-starting-style:opacity-0" />
        <Dialog.Popup
          initialFocus={nameRef}
          className="fixed top-[14vh] left-1/2 z-50 w-[min(32rem,calc(100vw-2rem))] -translate-x-1/2 rounded-xl border bg-popover p-5 text-popover-foreground shadow-2xl transition-[opacity,transform] data-ending-style:scale-[0.98] data-ending-style:opacity-0 data-starting-style:scale-[0.98] data-starting-style:opacity-0"
        >
          <Dialog.Title className="font-heading text-lg font-semibold">Add cast or place entry</Dialog.Title>
          <p className="mt-1 text-xs text-muted-foreground">Pick one or more kinds so the form shows only the fields that fit.</p>
          <form onSubmit={submit} className="mt-4 space-y-4">
            <div>
              <label htmlFor="cast-new-name" className="block text-xs font-medium text-muted-foreground">
                Name
              </label>
              <Input
                ref={nameRef}
                id="cast-new-name"
                className="mt-1"
                placeholder="e.g. Redcap, Cailleach, Sunken Hollow…"
                value={name}
                onChange={(e) => setName(e.target.value)}
                disabled={submitting}
              />
            </div>
            <div>
              <div className="text-xs font-medium text-muted-foreground">Kind(s) — pick all that apply</div>
              <div className="mt-1.5 flex flex-wrap gap-1.5">
                {ENTRY_KINDS.map((k) => {
                  const active = kinds.includes(k)
                  const meta = KIND_META[k]
                  return (
                    <button
                      key={k}
                      type="button"
                      title={meta.description}
                      aria-pressed={active}
                      onClick={() => toggleKind(k)}
                      className={cn(
                        'inline-flex items-center gap-1 rounded-md border px-2.5 py-1 text-xs transition-colors',
                        active
                          ? 'border-hl/70 bg-hl/15 font-medium text-foreground'
                          : 'border-border bg-background text-muted-foreground hover:bg-muted hover:text-foreground',
                      )}
                    >
                      {active && <Check className="size-3 text-hl" />}
                      {meta.label}
                    </button>
                  )
                })}
              </div>
            </div>
            {error && <p className="text-xs text-destructive">{error}</p>}
            <div className="flex justify-end gap-2 pt-1">
              <Button type="button" variant="ghost" onClick={() => onOpenChange(false)} disabled={submitting}>
                Cancel
              </Button>
              <Button type="submit" disabled={submitting || !name.trim()}>
                {submitting ? <LoaderCircle className="animate-spin" /> : <Plus />}
                Add entry
              </Button>
            </div>
          </form>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}

function DeleteEntryDialog({
  entry,
  backlinkCount,
  onClose,
  onDeleted,
}: {
  entry: CastEntry | null
  backlinkCount: number
  onClose(): void
  onDeleted(deletedId: string): void
}) {
  const deleteEntry = useCastStore((s) => s.deleteEntry)
  const [removing, setRemoving] = useState(false)
  const [error, setError] = useState<string>()

  useEffect(() => {
    setError(undefined)
    setRemoving(false)
  }, [entry?.id])

  const filledCount = entry ? Object.values(entry.fields).filter((v) => isFieldFilled(v)).length : 0

  const confirm = async () => {
    if (!entry) return
    setRemoving(true)
    setError(undefined)
    const res = await deleteEntry(entry.id)
    setRemoving(false)
    if (!res.ok) {
      setError(res.error)
      return
    }
    const id = entry.id
    onClose()
    onDeleted(id)
  }

  return (
    <Dialog.Root open={entry !== null} onOpenChange={(open) => !open && onClose()}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-50 bg-background/60 backdrop-blur-[2px] transition-opacity data-ending-style:opacity-0 data-starting-style:opacity-0" />
        <Dialog.Popup className="fixed top-[18vh] left-1/2 z-50 w-[min(28rem,calc(100vw-2rem))] -translate-x-1/2 rounded-xl border bg-popover p-5 text-popover-foreground shadow-2xl transition-[opacity,transform] data-ending-style:scale-[0.98] data-ending-style:opacity-0 data-starting-style:scale-[0.98] data-starting-style:opacity-0">
          <Dialog.Title className="font-heading text-lg font-semibold">Remove “{entry?.name}”?</Dialog.Title>
          <p className="mt-2 text-sm text-muted-foreground">
            This removes the entry from <code className="font-mono text-xs">visualizer/cast-and-places.json</code>
            {filledCount > 0 ? ` along with ${filledCount} answered ${filledCount === 1 ? 'field' : 'fields'}` : ''}
            {entry?.authorNote ? ' and its original note' : ''}.
            {backlinkCount > 0 ? ` Links to it from ${backlinkCount} other ${backlinkCount === 1 ? 'entry' : 'entries'} will also be cleared.` : ''}
          </p>
          <p className="mt-1.5 text-xs text-muted-foreground">You can still recover earlier committed versions through git.</p>
          {error && <p className="mt-2 text-xs text-destructive">{error}</p>}
          <div className="mt-4 flex justify-end gap-2">
            <Button type="button" variant="ghost" onClick={onClose} disabled={removing}>
              Cancel
            </Button>
            <Button type="button" variant="destructive" onClick={confirm} disabled={removing}>
              {removing ? <LoaderCircle className="animate-spin" /> : <Trash2 />}
              Remove entry
            </Button>
          </div>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}

// --- Save Status Pill ----------------------------------------------------------------------

function SavePill({
  saveState,
  updatedAt,
  onSaveNow,
}: {
  saveState: EntrySaveState | undefined
  updatedAt: string | undefined
  onSaveNow(): void
}) {
  const phase = saveState?.phase ?? 'idle'
  if (phase === 'saving') {
    return (
      <span className="inline-flex items-center gap-1.5 text-xs text-muted-foreground" role="status">
        <LoaderCircle className="size-3.5 animate-spin" />
        Saving…
      </span>
    )
  }
  if (phase === 'dirty') {
    return (
      <span className="inline-flex items-center gap-1.5 text-xs text-hl" role="status">
        <span className="size-2 rounded-full bg-hl" />
        Unsaved…
        <button type="button" onClick={onSaveNow} className="underline hover:text-foreground">
          Save now
        </button>
      </span>
    )
  }
  if (phase === 'error') {
    return (
      <span className="inline-flex items-center gap-1.5 text-xs font-medium text-destructive" role="alert">
        <TriangleAlert className="size-3.5" />
        Save failed
        <button type="button" onClick={onSaveNow} className="underline">
          Retry
        </button>
      </span>
    )
  }
  if (phase === 'conflict') {
    return (
      <span className="inline-flex items-center gap-1.5 text-xs font-medium text-destructive" role="alert">
        <TriangleAlert className="size-3.5" />
        Conflict — not saved
      </span>
    )
  }
  if (phase === 'saved' && saveState?.savedAt) {
    return (
      <span className="inline-flex items-center gap-1 text-xs text-raw" role="status" title={`Saved at ${formatTime(saveState.savedAt)}`}>
        <Check className="size-3.5" />
        Saved · {formatTime(saveState.savedAt)}
      </span>
    )
  }
  return (
    <span className="text-xs text-muted-foreground">
      {updatedAt ? `Edited ${formatDate(updatedAt)}` : 'Seeded from 2026-12-14 notes'}
    </span>
  )
}

// --- Entry Detail Pane ---------------------------------------------------------------------

function EntryDetail({
  entry,
  allEntries,
  backlinks,
  saveState,
  position,
  totalShown,
  canStep,
  onStep,
  onOpenEntry,
  onRequestDelete,
}: {
  entry: CastEntry
  allEntries: CastEntry[]
  backlinks: CastEntry[]
  saveState: EntrySaveState | undefined
  /** Its place in the list, or -1 when the filters no longer match it. */
  position: number
  totalShown: number
  canStep: boolean
  onStep(delta: number): void
  onOpenEntry(id: string): void
  onRequestDelete(): void
}) {
  const setField = useCastStore((s) => s.setField)
  const setMeta = useCastStore((s) => s.setMeta)
  const flushEntry = useCastStore((s) => s.flushEntry)
  const acceptDiskVersion = useCastStore((s) => s.acceptDiskVersion)
  const overwriteWithMine = useCastStore((s) => s.overwriteWithMine)
  const recreateFromConflict = useCastStore((s) => s.recreateFromConflict)

  const draft = useCastStore((s) => s.drafts[entry.id])
  const setDraft = useCastStore((s) => s.setDraft)
  const renaming = draft?.name !== undefined
  const nameDraft = draft?.name ?? entry.name
  const setNameDraft = (name: string | undefined) => setDraft(entry.id, { name })
  const questionDraft = draft?.question ?? ''
  const setQuestionDraft = (question: string) => setDraft(entry.id, { question })
  const [editingKinds, setEditingKinds] = useState(false)
  const [addingLink, setAddingLink] = useState(false)
  const [copied, setCopied] = useState(false)
  const copyTimerRef = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)

  useEffect(() => () => {
    if (copyTimerRef.current !== undefined) clearTimeout(copyTimerRef.current)
  }, [])

  const entryById = useMemo(() => new Map(allEntries.map((e) => [e.id, e])), [allEntries])
  const sections = useMemo(() => sectionsForKinds(entry.kinds), [entry.kinds])
  const progress = useMemo(() => entryProgress(entry), [entry])
  const hidden = useMemo(() => hiddenFilledFields(entry), [entry])
  const unresolvedCount = useMemo(() => unresolvedQuestionCount(entry), [entry])

  const linkable = useMemo(
    () =>
      allEntries
        .filter((other) => other.id !== entry.id && !entry.links.includes(other.id))
        .sort((a, b) => a.name.localeCompare(b.name)),
    [allEntries, entry.id, entry.links],
  )

  const commitRename = () => {
    const trimmed = nameDraft.trim()
    setNameDraft(undefined)
    if (!trimmed || trimmed === entry.name) return
    setMeta(entry.id, { name: trimmed }, true)
  }

  const toggleKind = (kind: EntryKind) => {
    const has = entry.kinds.includes(kind)
    if (has && entry.kinds.length === 1) return
    const next = normalizeKinds(has ? entry.kinds.filter((k) => k !== kind) : [...entry.kinds, kind])
    setMeta(entry.id, { kinds: next }, true)
  }

  const addLink = (targetId: string) => {
    if (!targetId || entry.links.includes(targetId)) return
    setMeta(entry.id, { links: [...entry.links, targetId] }, true)
    setAddingLink(false)
  }

  const removeLink = (targetId: string) => {
    setMeta(entry.id, { links: entry.links.filter((l) => l !== targetId) }, true)
  }

  const addQuestion = (e: FormEvent) => {
    e.preventDefault()
    const text = questionDraft.trim()
    if (!text) return
    const next: OpenQuestion[] = [...entry.openQuestions, { id: `q-${Date.now().toString(36)}`, text, resolved: false }]
    setMeta(entry.id, { openQuestions: next }, true)
    setQuestionDraft('')
  }

  const toggleQuestion = (qid: string) => {
    const next = entry.openQuestions.map((q) => (q.id === qid ? { ...q, resolved: !q.resolved } : q))
    setMeta(entry.id, { openQuestions: next }, true)
  }

  const removeQuestion = (qid: string) => {
    const next = entry.openQuestions.filter((q) => q.id !== qid)
    setMeta(entry.id, { openQuestions: next }, true)
  }

  const copyId = () => {
    copyToClipboard(entry.id)
    setCopied(true)
    if (copyTimerRef.current !== undefined) clearTimeout(copyTimerRef.current)
    copyTimerRef.current = setTimeout(() => setCopied(false), 1200)
  }

  const hasConflict = saveState?.phase === 'conflict'
  const hasError = saveState?.phase === 'error'
  const conflictDeleted = hasConflict && saveState?.conflictEntry === null

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      {/* Sticky Entry Header */}
      <div className="shrink-0 border-b bg-card/70 px-5 py-3">
        <div className="mx-auto max-w-4xl space-y-2.5">
          {/* Top toolbar row: Prev/Next, Save status, Ready toggle, Remove */}
          <div className="flex flex-wrap items-center gap-2">
            <div className="flex items-center gap-1">
              <Button variant="outline" size="icon-sm" onClick={() => onStep(-1)} disabled={!canStep} title="Previous entry (Alt+↑)">
                <ChevronLeft />
              </Button>
              <span className="min-w-12 text-center text-xs text-muted-foreground tabular-nums">
                {position >= 0 ? position + 1 : '–'} / {totalShown}
              </span>
              <Button variant="outline" size="icon-sm" onClick={() => onStep(1)} disabled={!canStep} title="Next entry (Alt+↓)">
                <ChevronRight />
              </Button>
            </div>

            <SavePill
              saveState={saveState}
              updatedAt={entry.updatedAt}
              onSaveNow={() => void flushEntry(entry.id)}
            />

            <div className="ml-auto flex items-center gap-2">
              <Button
                type="button"
                size="sm"
                variant="outline"
                aria-pressed={entry.ready}
                onClick={() => setMeta(entry.id, { ready: !entry.ready }, true)}
                className={cn(
                  entry.ready && 'border-raw/50 bg-raw/15 text-raw hover:bg-raw/20 hover:text-raw',
                )}
                title="Mark this entry ready for a coding agent to build (you always control this flag)"
              >
                {entry.ready ? <CircleCheck className="size-3.5" /> : <Circle className="size-3.5" />}
                {entry.ready ? 'Ready to build' : 'Mark ready to build'}
              </Button>
              <Button
                type="button"
                size="icon-sm"
                variant="ghost"
                className="text-muted-foreground hover:text-destructive"
                onClick={onRequestDelete}
                title="Remove this entry"
              >
                <Trash2 />
              </Button>
            </div>
          </div>

          {/* Title + ID + Rename */}
          <div className="flex flex-wrap items-center gap-2">
            {renaming ? (
              <div className="flex min-w-0 flex-1 items-center gap-1.5">
                <Input
                  autoFocus
                  className="max-w-md font-heading text-lg font-semibold"
                  value={nameDraft}
                  onChange={(e) => setNameDraft(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter') {
                      e.preventDefault()
                      commitRename()
                    } else if (e.key === 'Escape') {
                      e.preventDefault()
                      setNameDraft(undefined)
                    }
                  }}
                />
                <Button type="button" size="sm" onClick={commitRename} disabled={!nameDraft.trim()}>
                  <Check /> Save
                </Button>
                <Button
                  type="button"
                  size="sm"
                  variant="ghost"
                  onClick={() => setNameDraft(undefined)}
                >
                  Cancel
                </Button>
              </div>
            ) : (
              <>
                <h1 className="font-heading text-2xl leading-tight font-semibold tracking-tight">{entry.name}</h1>
                <Button
                  type="button"
                  variant="ghost"
                  size="icon-xs"
                  className="text-muted-foreground"
                  onClick={() => setNameDraft(entry.name)}
                  title="Rename entry"
                >
                  <Pencil />
                </Button>
                <span className="inline-flex items-center gap-1 rounded bg-muted px-1.5 py-0.5 font-mono text-[11px] text-muted-foreground">
                  {entry.id}
                  <button type="button" onClick={copyId} className="hover:text-foreground" title="Copy entry ID">
                    {copied ? <Check className="size-3 text-raw" /> : <Copy className="size-3" />}
                  </button>
                </span>
                <span className="ml-auto text-xs text-muted-foreground tabular-nums">
                  {progress.filled} / {progress.total} fields filled
                </span>
              </>
            )}
          </div>

          {/* Kind badges + inline multi-kind editor */}
          <div className="space-y-2">
            <div className="flex flex-wrap items-center gap-1.5">
              {entry.kinds.map((k) => (
                <Badge key={k} variant="secondary" title={KIND_META[k].description}>
                  {KIND_META[k].label}
                </Badge>
              ))}
              <button
                type="button"
                onClick={() => setEditingKinds((v) => !v)}
                className="ml-1 text-xs text-muted-foreground underline decoration-dotted hover:text-foreground"
              >
                {editingKinds ? 'Done changing kinds' : 'Change kinds'}
              </button>
            </div>

            {editingKinds && (
              <div className="rounded-lg border bg-background/80 p-3">
                <div className="mb-2 text-xs text-muted-foreground">
                  Pick every kind that applies (at least one). Switching kinds never deletes saved answers.
                </div>
                <div className="flex flex-wrap gap-1.5">
                  {ENTRY_KINDS.map((k) => {
                    const active = entry.kinds.includes(k)
                    const onlyOne = active && entry.kinds.length === 1
                    const meta = KIND_META[k]
                    return (
                      <button
                        key={k}
                        type="button"
                        disabled={onlyOne}
                        aria-pressed={active}
                        title={onlyOne ? 'Every entry needs at least one kind' : meta.description}
                        onClick={() => toggleKind(k)}
                        className={cn(
                          'inline-flex items-center gap-1 rounded-md border px-2.5 py-1 text-xs transition-colors',
                          active
                            ? 'border-hl/70 bg-hl/15 font-medium text-foreground'
                            : 'border-border bg-card text-muted-foreground hover:bg-muted hover:text-foreground',
                          onlyOne && 'cursor-not-allowed opacity-75',
                        )}
                      >
                        {active && <Check className="size-3 text-hl" />}
                        {meta.label}
                      </button>
                    )
                  })}
                </div>
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Scrollable Body */}
      <div className="min-h-0 flex-1 overflow-y-auto px-5 py-5">
        <div className="mx-auto max-w-4xl space-y-6 pb-10">
          {/* Conflict / Error Alert */}
          {(hasError || hasConflict) && (
            <div className="rounded-lg border border-destructive/40 bg-destructive/10 p-3.5 text-sm" role="alert">
              <div className="flex items-center gap-2 font-medium text-destructive">
                <TriangleAlert className="size-4 shrink-0" />
                {hasConflict ? 'Another tab or edit changed this entry' : 'Could not save your latest edits'}
              </div>
              <p className="mt-1 text-xs text-foreground/85">{saveState?.message}</p>
              <p className="mt-0.5 text-xs text-muted-foreground">Your unsaved text is still on this page.</p>
              <div className="mt-2.5 flex flex-wrap gap-2">
                {hasError && (
                  <Button type="button" size="sm" onClick={() => void flushEntry(entry.id)}>
                    <RotateCcw /> Retry save
                  </Button>
                )}
                {hasConflict && !conflictDeleted && (
                  <>
                    <Button type="button" size="sm" variant="outline" onClick={() => acceptDiskVersion(entry.id)}>
                      Reload latest from disk
                    </Button>
                    <Button type="button" size="sm" onClick={() => void overwriteWithMine(entry.id)}>
                      Save my edits anyway
                    </Button>
                  </>
                )}
                {conflictDeleted && (
                  <>
                    <Button
                      type="button"
                      size="sm"
                      onClick={async () => {
                        const created = await recreateFromConflict(entry.id)
                        if (created) onOpenEntry(created.id)
                      }}
                    >
                      <Plus /> Recreate entry with my edits
                    </Button>
                    <Button type="button" size="sm" variant="outline" onClick={() => acceptDiskVersion(entry.id)}>
                      Discard
                    </Button>
                  </>
                )}
              </div>
            </div>
          )}

          {/* Author's Original Note + Linked Entries */}
          <section className="rounded-lg border border-l-3 border-l-hl bg-card/70 p-4">
            {entry.authorNote ? (
              <div>
                <div className="text-[11px] font-medium tracking-wide text-muted-foreground uppercase">
                  Your original note (2026-12-14 · read-only)
                </div>
                <p className="mt-1.5 text-sm leading-relaxed text-foreground">{entry.authorNote}</p>
              </div>
            ) : (
              <div className="text-xs text-muted-foreground">Added directly in the visualizer (no 2026-12-14 scratchpad note).</div>
            )}

            {/* Linked entries + backlinks */}
            <div className="mt-3 flex flex-wrap items-center gap-1.5 border-t pt-3 text-xs">
              <span className="inline-flex items-center gap-1 font-medium text-muted-foreground">
                <Link2 className="size-3.5" />
                Links:
              </span>
              {entry.links.length === 0 && backlinks.length === 0 && !addingLink && (
                <span className="text-muted-foreground">None yet.</span>
              )}
              {entry.links.map((targetId) => {
                const target = entryById.get(targetId)
                return (
                  <span
                    key={targetId}
                    className="inline-flex items-center overflow-hidden rounded-full border border-border bg-background text-xs"
                  >
                    <button
                      type="button"
                      onClick={() => onOpenEntry(targetId)}
                      className="inline-flex items-center gap-1 px-2 py-0.5 hover:bg-muted"
                      title={`Open ${target?.name ?? targetId}`}
                    >
                      {target?.name ?? targetId}
                      <ArrowUpRight className="size-3 text-muted-foreground" />
                    </button>
                    <button
                      type="button"
                      onClick={() => removeLink(targetId)}
                      className="border-l border-border px-1.5 py-0.5 text-muted-foreground hover:bg-muted hover:text-destructive"
                      title={`Remove link to ${target?.name ?? targetId}`}
                    >
                      <X className="size-3" />
                    </button>
                  </span>
                )
              })}
              {backlinks.map((src) => (
                <button
                  key={`back-${src.id}`}
                  type="button"
                  onClick={() => onOpenEntry(src.id)}
                  className="inline-flex items-center gap-1 rounded-full border border-dashed border-border bg-muted/40 px-2 py-0.5 text-xs text-muted-foreground hover:bg-muted hover:text-foreground"
                  title={`Linked from ${src.name} — click to open`}
                >
                  from {src.name}
                  <ArrowUpRight className="size-3" />
                </button>
              ))}
              {addingLink ? (
                <span className="inline-flex items-center gap-1">
                  <select
                    autoFocus
                    className="h-6 rounded border border-input bg-background px-1.5 text-xs"
                    defaultValue=""
                    onChange={(e) => {
                      if (e.target.value) addLink(e.target.value)
                    }}
                    onBlur={() => setAddingLink(false)}
                  >
                    <option value="">Choose an entry…</option>
                    {linkable.map((other) => (
                      <option key={other.id} value={other.id}>
                        {other.name}
                      </option>
                    ))}
                  </select>
                  <button
                    type="button"
                    onClick={() => setAddingLink(false)}
                    className="text-muted-foreground hover:text-foreground"
                  >
                    <X className="size-3.5" />
                  </button>
                </span>
              ) : (
                linkable.length > 0 && (
                  <button
                    type="button"
                    onClick={() => setAddingLink(true)}
                    className="inline-flex items-center gap-0.5 rounded-full border border-dashed border-border px-2 py-0.5 text-muted-foreground hover:bg-muted hover:text-foreground"
                  >
                    <Plus className="size-3" /> Link entry
                  </button>
                )
              )}
            </div>
          </section>

          {/* Open Questions */}
          <section
            className={cn(
              'rounded-lg border p-4',
              unresolvedCount > 0 ? 'border-hl/50 bg-hl/[0.06]' : 'border-border bg-card/40',
            )}
          >
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-1.5 text-xs font-medium tracking-wide uppercase">
                <CircleHelp className={cn('size-3.5', unresolvedCount > 0 ? 'text-hl' : 'text-muted-foreground')} />
                <span className={unresolvedCount > 0 ? 'text-foreground' : 'text-muted-foreground'}>
                  Open questions
                </span>
                {unresolvedCount > 0 && (
                  <Badge variant="outline" className="border-hl/60 text-hl">
                    {unresolvedCount} unanswered
                  </Badge>
                )}
              </div>
            </div>

            {entry.openQuestions.length > 0 && (
              <ul className="mt-2.5 space-y-1.5">
                {entry.openQuestions.map((q) => (
                  <li key={q.id} className="flex items-start gap-2 text-sm">
                    <button
                      type="button"
                      onClick={() => toggleQuestion(q.id)}
                      className={cn(
                        'mt-0.5 shrink-0 rounded-full p-0.5 transition-colors',
                        q.resolved ? 'text-raw hover:text-muted-foreground' : 'text-hl hover:text-raw',
                      )}
                      title={q.resolved ? 'Mark unanswered again' : 'Mark resolved'}
                    >
                      {q.resolved ? <CircleCheck className="size-4" /> : <CircleHelp className="size-4" />}
                    </button>
                    <span className={cn('min-w-0 flex-1 leading-snug', q.resolved && 'text-muted-foreground line-through')}>
                      {q.text}
                    </span>
                    <span className="shrink-0 text-[11px] text-muted-foreground">
                      {q.resolved ? 'resolved' : 'unanswered'}
                    </span>
                    <button
                      type="button"
                      onClick={() => removeQuestion(q.id)}
                      className="shrink-0 text-muted-foreground hover:text-destructive"
                      title="Remove question"
                    >
                      <X className="size-3.5" />
                    </button>
                  </li>
                ))}
              </ul>
            )}

            <form onSubmit={addQuestion} className="mt-2.5 flex items-center gap-2">
              <Input
                className="h-7 text-xs"
                placeholder="Note an open question to decide or check later…"
                value={questionDraft}
                onChange={(e) => setQuestionDraft(e.target.value)}
              />
              <Button type="submit" size="xs" variant="outline" disabled={!questionDraft.trim()}>
                <Plus /> Add
              </Button>
            </form>
          </section>

          {/* Field Tables by Section */}
          {sections.map((section) => {
            const secFilled = section.fields.filter((f) => isFieldFilled(entry.fields[f.id])).length
            return (
              <section key={section.id} className="space-y-2">
                <div className="flex items-baseline justify-between gap-2 px-0.5">
                  <h2 className="text-xs font-medium tracking-wide text-muted-foreground uppercase">{section.title}</h2>
                  <span className="text-xs text-muted-foreground tabular-nums">
                    {secFilled} / {section.fields.length}
                  </span>
                </div>
                <div className="divide-y divide-border overflow-hidden rounded-lg border bg-card">
                  {section.fields.map((field) => (
                    <FieldRow
                      key={field.id}
                      entryId={entry.id}
                      field={field}
                      value={entry.fields[field.id]}
                      onChange={(val, immediate) => setField(entry.id, field.id, val, immediate)}
                      onBlur={() => void flushEntry(entry.id)}
                    />
                  ))}
                </div>
              </section>
            )
          })}

          {/* Preserved answers from previous kinds (never lost on re-kind) */}
          {hidden.length > 0 && (
            <details className="rounded-lg border border-dashed bg-muted/30 p-3.5 text-sm">
              <summary className="cursor-pointer text-xs font-medium text-muted-foreground select-none hover:text-foreground">
                Preserved answers from other kinds ({hidden.length}) — still saved in cast-and-places.json
              </summary>
              <dl className="mt-3 divide-y divide-border/60">
                {hidden.map((h) => (
                  <div key={h.id} className="flex items-start gap-3 py-2 text-xs">
                    <dt className="w-44 shrink-0 font-medium text-muted-foreground">{h.def?.label ?? h.id}</dt>
                    <dd className="min-w-0 flex-1 whitespace-pre-wrap text-foreground/85">
                      {formatFieldValue(h.id, h.value)}
                    </dd>
                    <button
                      type="button"
                      onClick={() => setField(entry.id, h.id, null, true)}
                      className="shrink-0 text-muted-foreground hover:text-destructive"
                      title="Delete this preserved answer"
                    >
                      Clear
                    </button>
                  </div>
                ))}
              </dl>
            </details>
          )}

          {/* Bottom footer navigation */}
          <div className="flex flex-wrap items-center justify-between gap-2 border-t pt-4">
            <Button type="button" variant="outline" size="sm" onClick={() => onStep(-1)} disabled={!canStep}>
              <ChevronLeft /> Previous entry
            </Button>
            <Button
              type="button"
              size="sm"
              variant={entry.ready ? 'outline' : 'default'}
              onClick={() => setMeta(entry.id, { ready: !entry.ready }, true)}
              className={cn(entry.ready && 'border-raw/50 bg-raw/15 text-raw hover:bg-raw/20 hover:text-raw')}
            >
              {entry.ready ? <CircleCheck className="size-3.5" /> : <Circle className="size-3.5" />}
              {entry.ready ? 'Ready to build' : 'Mark ready to build'}
            </Button>
            <Button type="button" variant="outline" size="sm" onClick={() => onStep(1)} disabled={!canStep}>
              Next entry <ChevronRight />
            </Button>
          </div>
        </div>
      </div>
    </div>
  )
}

// --- Main Tab ------------------------------------------------------------------------------

export function CastTab() {
  const { entries, loaded, loading, broken, missing, loadError, pending, inFlight, saveState, load, refreshClean, flushAll } =
    useCastStore()

  useEffect(() => {
    void load()
  }, [load])

  // Flush pending saves when leaving the tab; refresh clean entries on focus.
  // Closing or hiding the page is handled in cast-store.ts, for every tab.
  useEffect(() => {
    const onFocus = () => {
      void refreshClean()
    }
    window.addEventListener('focus', onFocus)
    return () => {
      window.removeEventListener('focus', onFocus)
      flushAll(false)
    }
  }, [flushAll, refreshClean])

  if (broken) {
    return (
      <div className="mx-auto max-w-3xl p-6">
        <ErrorState
          title="visualizer/cast-and-places.json is damaged, so nothing can be saved over it."
          message={`${loadError ?? 'Could not parse JSON.'}\n\nRepair the file (git holds the last committed copy) and reload.`}
        />
      </div>
    )
  }
  if (loadError) {
    return (
      <div className="mx-auto max-w-3xl p-6">
        <ErrorState title="Could not load Cast & places" message={loadError} />
        <Button variant="outline" size="sm" className="mt-3" onClick={() => void load(true)}>
          Try again
        </Button>
      </div>
    )
  }
  if (!loaded || loading) {
    return (
      <div className="grid h-full place-items-center">
        <Loading>Loading cast and places…</Loading>
      </div>
    )
  }
  if (missing) {
    return (
      <EmptyState title="No cast-and-places.json yet">
        Expected <code>visualizer/cast-and-places.json</code>. Start the app with <code>npm run dev</code> from the pack folder.
      </EmptyState>
    )
  }

  return <CastView serverEntries={entries} pending={pending} inFlight={inFlight} saveState={saveState} />
}

function CastView({
  serverEntries,
  pending,
  inFlight,
  saveState,
}: {
  serverEntries: CastEntry[]
  pending: ReturnType<typeof useCastStore.getState>['pending']
  inFlight: ReturnType<typeof useCastStore.getState>['inFlight']
  saveState: ReturnType<typeof useCastStore.getState>['saveState']
}) {
  const [search, set] = useCastSearch()
  const flushAll = useCastStore((s) => s.flushAll)
  const drafts = useCastStore((s) => s.drafts)
  const [addOpen, setAddOpen] = useState(false)
  const [deleting, setDeleting] = useState<CastEntry | null>(null)
  const listRef = useRef<HTMLDivElement>(null)

  const effectiveEntries = useMemo(
    () => serverEntries.map((e) => effectiveEntry(e, inFlight[e.id], pending[e.id])),
    [serverEntries, inFlight, pending],
  )

  const progressMap = useMemo(() => {
    const m = new Map<string, ReturnType<typeof entryProgress>>()
    for (const e of effectiveEntries) m.set(e.id, entryProgress(e))
    return m
  }, [effectiveEntries])

  const counts = useMemo(() => {
    let ready = 0
    let part = 0
    let untouched = 0
    let questions = 0
    let failed = 0
    for (const e of effectiveEntries) {
      const p = progressMap.get(e.id)!.status
      if (p === 'ready') ready++
      else if (p === 'part_filled') part++
      else untouched++
      if (unresolvedQuestionCount(e) > 0) questions++
      const ph = saveState[e.id]?.phase
      if (ph === 'error' || ph === 'conflict') failed++
    }
    return { ready, part, untouched, questions, failed, total: effectiveEntries.length }
  }, [effectiveEntries, progressMap, saveState])

  // Backlinks map: targetId -> entries that link to it (excluding ones target already links back to).
  const backlinksMap = useMemo(() => {
    const m = new Map<string, CastEntry[]>()
    for (const src of effectiveEntries) {
      for (const targetId of src.links) {
        const list = m.get(targetId)
        if (list) list.push(src)
        else m.set(targetId, [src])
      }
    }
    return m
  }, [effectiveEntries])

  const qTokens = useMemo(
    () => (search.q ?? '').trim().toLowerCase().split(/\s+/).filter(Boolean),
    [search.q],
  )

  const filtered = useMemo(() => {
    return effectiveEntries.filter((e) => {
      if (search.kind && !e.kinds.includes(search.kind)) return false
      if (search.status && progressMap.get(e.id)!.status !== search.status) return false
      if (search.questions && unresolvedQuestionCount(e) === 0) return false
      if (qTokens.length > 0) {
        const haystack = [
          e.name,
          e.id,
          e.authorNote ?? '',
          ...e.kinds.map((k) => KIND_META[k].label),
          ...e.openQuestions.map((oq) => oq.text),
          ...Object.entries(e.fields).map(([k, v]) => formatFieldValue(k, v)),
        ]
          .join(' ')
          .toLowerCase()
        if (!qTokens.every((t) => haystack.includes(t))) return false
      }
      return true
    })
  }, [effectiveEntries, progressMap, search.kind, search.status, search.questions, qTokens])

  // Visual list order (either grouped by category in default order, or sorted flat).
  const grouped = useMemo(() => {
    if (search.sort === 'name') {
      const sorted = [...filtered].sort((a, b) => a.name.localeCompare(b.name))
      return [{ id: 'all', label: '', items: sorted }]
    }
    if (search.sort === 'least') {
      const sorted = [...filtered].sort((a, b) => {
        const pa = progressMap.get(a.id)!
        const pb = progressMap.get(b.id)!
        if (a.ready !== b.ready) return a.ready ? 1 : -1
        const ra = pa.total > 0 ? pa.filled / pa.total : 1
        const rb = pb.total > 0 ? pb.filled / pb.total : 1
        return ra - rb || pa.filled - pb.filled || a.name.localeCompare(b.name)
      })
      return [{ id: 'all', label: '', items: sorted }]
    }
    const buckets = new Map<string, CastEntry[]>()
    for (const g of SIDEBAR_GROUPS) buckets.set(g.id, [])
    for (const e of filtered) buckets.get(sidebarGroupOf(e.kinds))!.push(e)
    return SIDEBAR_GROUPS.map((g) => ({ id: g.id, label: g.label, items: buckets.get(g.id)! })).filter((g) => g.items.length > 0)
  }, [filtered, progressMap, search.sort])

  const flatShown = useMemo(() => grouped.flatMap((g) => g.items), [grouped])

  // The open entry is held by id and stays open when the filters or the sort stop
  // matching it: typing is what changes that, and switching entries under the
  // author's cursor would put the rest of the word into another entry.
  const [heldId, setHeldId] = useState<string>()
  const current =
    effectiveEntries.find((e) => e.id === search.entry) ?? effectiveEntries.find((e) => e.id === heldId) ?? flatShown[0]
  const currentId = current?.id
  useEffect(() => setHeldId(currentId), [currentId])
  const selectedIndex = useMemo(() => flatShown.findIndex((e) => e.id === currentId), [flatShown, currentId])

  // Where the open entry last stood in the list, so stepping on from one that
  // has dropped out of it carries on from there.
  const lastIndexRef = useRef(0)
  useEffect(() => {
    lastIndexRef.current = 0
  }, [search.q, search.kind, search.status, search.questions, search.sort])
  useEffect(() => {
    if (selectedIndex >= 0) lastIndexRef.current = selectedIndex
  }, [selectedIndex, search.q, search.kind, search.status, search.questions, search.sort])
  const canStep = flatShown.length > (selectedIndex >= 0 ? 1 : 0)

  const openEntry = (id: string) => {
    flushAll(false)
    const inView = flatShown.some((e) => e.id === id)
    if (inView) {
      set({ entry: id }, false)
    } else {
      // Clear filters when following a link to an entry hidden by the current filter.
      set({ entry: id, q: undefined, kind: undefined, status: undefined, questions: undefined }, false)
    }
  }

  const step = (delta: number) => {
    if (!canStep) return
    flushAll(false)
    const n = flatShown.length
    // Out of the list: the entry now at its old place is the next one.
    const target = selectedIndex >= 0 ? selectedIndex + delta : lastIndexRef.current + (delta > 0 ? delta - 1 : delta)
    const next = flatShown[((target % n) + n) % n]
    set({ entry: next.id }, false)
  }

  // Keyboard navigation: Alt+Up / Alt+Down works anywhere (even while typing);
  // [ and ] (or j and k) step entries when focus is outside inputs and dialogs.
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (document.querySelector('[role="dialog"], [role="menu"]')) return
      if (e.altKey && !e.ctrlKey && !e.metaKey) {
        if (e.key === 'ArrowDown') {
          e.preventDefault()
          step(1)
        } else if (e.key === 'ArrowUp') {
          e.preventDefault()
          step(-1)
        }
        return
      }
      if (e.ctrlKey || e.metaKey || e.altKey) return
      const target = e.target as HTMLElement | null
      if (target?.closest('input, textarea, select, [contenteditable]')) return
      if (e.key === ']' || e.key === 'j') {
        e.preventDefault()
        step(1)
      } else if (e.key === '[' || e.key === 'k') {
        e.preventDefault()
        step(-1)
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  })

  // Keep active row scrolled into view in the sidebar.
  useEffect(() => {
    listRef.current?.querySelector('[data-selected="true"]')?.scrollIntoView({ block: 'nearest' })
  }, [current?.id])

  const hasFilters = !!(search.q || search.kind || search.status || search.questions)
  const readyPct = counts.total > 0 ? (counts.ready / counts.total) * 100 : 0
  const partPct = counts.total > 0 ? (counts.part / counts.total) * 100 : 0

  const currentBacklinks = useMemo(() => {
    if (!current) return []
    const outgoing = new Set(current.links)
    return (backlinksMap.get(current.id) ?? []).filter((src) => !outgoing.has(src.id))
  }, [backlinksMap, current])

  return (
    <div className="flex h-full min-h-0 flex-col md:flex-row">
      {/* Left Sidebar */}
      <aside className="flex max-h-[42vh] min-h-0 flex-col border-b bg-sidebar/40 md:max-h-none md:w-80 md:shrink-0 md:border-r md:border-b-0">
        <div className="space-y-2 border-b p-2.5">
          {/* Overall progress + Add button */}
          <div className="flex items-center justify-between gap-2">
            <div className="min-w-0 flex-1">
              <div className="flex items-baseline justify-between text-xs">
                <span className="font-medium text-foreground tabular-nums">
                  {counts.ready} / {counts.total} ready
                </span>
                <span className="text-[11px] text-muted-foreground tabular-nums">
                  {counts.part} part · {counts.untouched} untouched
                </span>
              </div>
              <div className="mt-1 flex h-1.5 w-full overflow-hidden rounded-full bg-muted">
                <div className="h-full bg-raw transition-[width]" style={{ width: `${readyPct}%` }} />
                <div className="h-full bg-hl/70 transition-[width]" style={{ width: `${partPct}%` }} />
              </div>
            </div>
            <Button type="button" size="sm" variant="outline" onClick={() => setAddOpen(true)} title="Add a new entry">
              <Plus /> New
            </Button>
          </div>

          {counts.failed > 0 && (
            <div className="flex items-center gap-1.5 rounded-md border border-destructive/40 bg-destructive/10 px-2 py-1 text-xs text-destructive">
              <TriangleAlert className="size-3.5 shrink-0" />
              {counts.failed} {counts.failed === 1 ? 'entry has' : 'entries have'} unsaved errors
            </div>
          )}

          {/* Search box (/ focuses via shortcuts.ts) */}
          <Input
            data-search
            placeholder="Search names, notes, answers… (/)"
            value={search.q ?? ''}
            onChange={(e) => set({ q: e.target.value || undefined }, true)}
          />

          {/* Progress filter pills */}
          <div className="flex flex-wrap gap-1">
            {(
              [
                { value: undefined, label: 'All', count: counts.total },
                { value: 'untouched', label: 'Untouched', count: counts.untouched },
                { value: 'part_filled', label: 'Part filled', count: counts.part },
                { value: 'ready', label: 'Ready', count: counts.ready },
              ] as const
            ).map((pill) => {
              const active = search.status === pill.value
              return (
                <button
                  key={pill.label}
                  type="button"
                  onClick={() => set({ status: pill.value }, true)}
                  className={cn(
                    'rounded-md px-2 py-0.5 text-xs transition-colors',
                    active ? 'bg-secondary font-medium text-foreground' : 'text-muted-foreground hover:bg-muted hover:text-foreground',
                  )}
                >
                  {pill.label} <span className="text-[11px] opacity-75 tabular-nums">{pill.count}</span>
                </button>
              )
            })}
            <button
              type="button"
              onClick={() => set({ questions: search.questions ? undefined : true }, true)}
              className={cn(
                'inline-flex items-center gap-1 rounded-md px-2 py-0.5 text-xs transition-colors',
                search.questions
                  ? 'bg-hl/20 font-medium text-foreground'
                  : 'text-muted-foreground hover:bg-muted hover:text-foreground',
              )}
              title="Only entries with unanswered open questions"
            >
              <CircleHelp className="size-3 text-hl" />
              Open <span className="text-[11px] opacity-75 tabular-nums">{counts.questions}</span>
            </button>
          </div>

          {/* Kind + Sort dropdowns */}
          <div className="grid grid-cols-2 gap-1.5">
            <select
              className={SELECT_CLS}
              value={search.kind ?? ''}
              onChange={(e) => set({ kind: (e.target.value || undefined) as EntryKind | undefined }, true)}
              title="Filter by kind"
            >
              <option value="">Every kind</option>
              {ENTRY_KINDS.map((k) => (
                <option key={k} value={k}>
                  {KIND_META[k].label}
                </option>
              ))}
            </select>
            <select
              className={SELECT_CLS}
              value={search.sort ?? ''}
              onChange={(e) => set({ sort: (e.target.value || undefined) as CastSearch['sort'] }, true)}
              title="Sort order"
            >
              <option value="">Grouped</option>
              <option value="least">Least filled first</option>
              <option value="name">Name A–Z</option>
            </select>
          </div>

          <div className="flex items-center justify-between text-[11px] text-muted-foreground">
            <span className="tabular-nums">
              {flatShown.length} of {counts.total} shown
            </span>
            {hasFilters && (
              <button
                type="button"
                onClick={() => set({ q: undefined, kind: undefined, status: undefined, questions: undefined }, true)}
                className="underline hover:text-foreground"
              >
                Clear filters
              </button>
            )}
          </div>
        </div>

        {/* Scrollable entry list */}
        <div ref={listRef} className="min-h-0 flex-1 overflow-y-auto">
          {flatShown.length === 0 ? (
            <div className="p-4 text-center text-xs text-muted-foreground">No entries match these filters.</div>
          ) : (
            grouped.map((group) => (
              <div key={group.id}>
                {group.label && (
                  <div className="sticky top-0 z-10 border-y border-border/60 bg-sidebar/95 px-3 py-1 text-[10px] font-medium tracking-wider text-muted-foreground uppercase backdrop-blur-[2px]">
                    {group.label} · {group.items.length}
                  </div>
                )}
                {group.items.map((e) => {
                  const p = progressMap.get(e.id)!
                  const st = saveState[e.id]?.phase
                  const qCount = unresolvedQuestionCount(e)
                  const selected = e.id === current?.id
                  return (
                    <button
                      key={e.id}
                      type="button"
                      data-selected={selected}
                      onClick={() => openEntry(e.id)}
                      className={cn(
                        'flex w-full items-center gap-2 px-3 py-1.5 text-left text-sm hover:bg-muted',
                        selected && 'bg-muted font-medium shadow-[inset_2px_0_0_var(--hl)]',
                      )}
                    >
                      <StatusIcon status={p.status} />
                      <span className="min-w-0 flex-1 truncate">{e.name}</span>
                      {(st === 'error' || st === 'conflict') && (
                        <span className="size-2 shrink-0 rounded-full bg-destructive" title="Unsaved error or conflict" />
                      )}
                      {hasDraft(drafts[e.id], e.name) && (
                        <span title="A question or new name typed here is not added yet">
                          <Pencil className="size-3 shrink-0 text-hl" />
                        </span>
                      )}
                      {(st === 'dirty' || st === 'saving') && (
                        <span className="size-2 shrink-0 rounded-full bg-hl" title="Saving changes…" />
                      )}
                      {qCount > 0 && (
                        <span className="shrink-0 text-[11px] font-semibold text-hl" title={`${qCount} unanswered open question${qCount > 1 ? 's' : ''}`}>
                          ?
                        </span>
                      )}
                      <span className="shrink-0 text-[11px] text-muted-foreground tabular-nums">
                        {p.filled}/{p.total}
                      </span>
                    </button>
                  )
                })}
              </div>
            ))
          )}
        </div>
      </aside>

      {/* Main Detail Panel */}
      {current ? (
        <EntryDetail
          key={current.id}
          entry={current}
          allEntries={effectiveEntries}
          backlinks={currentBacklinks}
          saveState={saveState[current.id]}
          position={selectedIndex}
          totalShown={flatShown.length}
          canStep={canStep}
          onStep={step}
          onOpenEntry={openEntry}
          onRequestDelete={() => setDeleting(current)}
        />
      ) : (
        <EmptyState
          title={counts.total === 0 ? 'No entries yet' : 'No entry matches these filters'}
          action={
            hasFilters ? (
              <Button variant="outline" size="sm" onClick={() => set({ q: undefined, kind: undefined, status: undefined, questions: undefined }, true)}>
                Clear filters
              </Button>
            ) : (
              <Button size="sm" onClick={() => setAddOpen(true)}>
                <Plus /> Add entry
              </Button>
            )
          }
        />
      )}

      <AddEntryDialog
        open={addOpen}
        onOpenChange={setAddOpen}
        onCreated={(created) => {
          set({ entry: created.id, q: undefined, kind: undefined, status: undefined, questions: undefined }, false)
        }}
      />

      <DeleteEntryDialog
        entry={deleting}
        backlinkCount={deleting ? (backlinksMap.get(deleting.id)?.length ?? 0) : 0}
        onClose={() => setDeleting(null)}
        onDeleted={(deletedId) => {
          const remaining = flatShown.filter((e) => e.id !== deletedId)
          const next = remaining.length > 0 ? remaining[Math.min(Math.max(selectedIndex, 0), remaining.length - 1)] : undefined
          set({ entry: next?.id }, true)
        }}
      />
    </div>
  )
}
