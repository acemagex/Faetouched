// The Magic tab (B-234): the author fills out the parts of Cantrip, the pack's
// magic mod, for an AI session to read and build from later. Six collapsible
// sections (Frames, Woods, Gems, Glyphs, Enchantments, Curios), each with its
// notes and its entries; an entry is a name and any number of fields, and a
// field is a label and its text. Everything is plain text.
//
// Reads and writes visualizer/magic-system.json through the dev server
// (GET /__magic, POST /__magic/mutate) by way of src/lib/magic-store.ts; the
// file's shape and every change are in src/shared/magic.ts.
import { useEffect, useLayoutEffect, useMemo, useRef, useState, type ComponentProps, type FormEvent } from 'react'
import { useNavigate, useSearch } from '@tanstack/react-router'
import { Dialog } from '@base-ui/react/dialog'
import { ArrowDown, ArrowUp, Check, ChevronRight, Copy, LoaderCircle, Pencil, Plus, Trash2, TriangleAlert, X } from 'lucide-react'
import { cn } from '@/lib/utils'
import {
  labelSuggestions,
  labelsToCopy,
  SECTION_KEYS,
  SECTION_META,
  type MagicEntry,
  type MagicField,
  type MagicFile,
  type MagicSection,
  type SectionKey,
} from '@/shared/magic'
import { useMagicStore, type MagicSavePhase } from '@/lib/magic-store'
import type { MagicSearch } from '@/router'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Badge } from '@/components/ui/badge'
import { ErrorState, Loading } from '@/components/states'

const CONTROL_BASE =
  'w-full min-w-0 rounded-lg border border-input bg-transparent px-2.5 py-1.5 text-sm transition-colors outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:pointer-events-none disabled:opacity-50 dark:bg-input/30'

const DIALOG_BACKDROP =
  'fixed inset-0 z-50 bg-background/60 backdrop-blur-[2px] transition-opacity data-ending-style:opacity-0 data-starting-style:opacity-0'
const DIALOG_POPUP =
  'fixed top-[18vh] left-1/2 z-50 w-[min(28rem,calc(100vw-2rem))] -translate-x-1/2 rounded-xl border bg-popover p-5 text-popover-foreground shadow-2xl transition-[opacity,transform] data-ending-style:scale-[0.98] data-ending-style:opacity-0 data-starting-style:scale-[0.98] data-starting-style:opacity-0'

const plural = (n: number, one: string, many = `${one}s`) => `${n} ${n === 1 ? one : many}`

function formatTime(ts: number): string {
  return new Date(ts).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
}

// --- What is open: sections in the URL (and this browser), entries in this browser ----------

const SECTIONS_KEY = 'faetouched-visualizer-magic-sections'
const ENTRIES_KEY = 'faetouched-visualizer-magic-entries'

function readStored(key: string): string[] | undefined {
  try {
    const raw = localStorage.getItem(key)
    if (raw === null) return undefined
    const v: unknown = JSON.parse(raw)
    return Array.isArray(v) ? v.filter((x): x is string => typeof x === 'string') : undefined
  } catch {
    return undefined
  }
}

function writeStored(key: string, list: readonly string[]) {
  try {
    localStorage.setItem(key, JSON.stringify(list))
  } catch {
    // Not remembered past this page.
  }
}

const isSectionKey = (s: string): s is SectionKey => (SECTION_KEYS as readonly string[]).includes(s)

/** The open sections: the URL's, else the last ones open in this browser, else the first section that holds entries. */
function useOpenSections(file: MagicFile) {
  const search = useSearch({ from: '/magic' }) as MagicSearch
  const navigate = useNavigate({ from: '/magic' })
  const open = useMemo<SectionKey[]>(() => {
    if (search.open) return search.open
    const stored = readStored(SECTIONS_KEY)
    if (stored) return stored.filter(isSectionKey)
    const first = SECTION_KEYS.find((k) => file.sections[k].entries.length > 0)
    return first ? [first] : []
    // Only the URL's value is watched: the default is picked once, and every later change goes through the URL.
  }, [search.open])
  const setOpen = (next: SectionKey[]) => {
    const ordered = SECTION_KEYS.filter((k) => next.includes(k))
    writeStored(SECTIONS_KEY, ordered)
    void navigate({ search: (prev: MagicSearch) => ({ ...prev, open: ordered }), replace: true })
  }
  const toggle = (k: SectionKey) => setOpen(open.includes(k) ? open.filter((x) => x !== k) : [...open, k])
  return { open, setOpen, toggle }
}

function useOpenEntries() {
  const [open, setOpenState] = useState<string[]>(() => readStored(ENTRIES_KEY) ?? [])
  const setOpen = (next: string[]) => {
    setOpenState(next)
    writeStored(ENTRIES_KEY, next)
  }
  return {
    isOpen: (id: string) => open.includes(id),
    toggle: (id: string) => setOpen(open.includes(id) ? open.filter((x) => x !== id) : [...open, id]),
    show: (id: string) => {
      if (!open.includes(id)) setOpen([...open, id])
    },
  }
}

// --- Controls ------------------------------------------------------------------------------

/** A text area that grows with its content, so long text never scrolls inside a box. */
function GrowingTextarea({ value, className, ...props }: ComponentProps<'textarea'> & { value: string }) {
  const ref = useRef<HTMLTextAreaElement>(null)
  const fit = () => {
    const el = ref.current
    if (!el) return
    el.style.height = 'auto'
    const border = el.offsetHeight - el.clientHeight
    el.style.height = `${el.scrollHeight + border}px`
  }
  useLayoutEffect(fit, [value])
  useEffect(() => {
    // A narrower window wraps the text onto more lines.
    window.addEventListener('resize', fit)
    return () => window.removeEventListener('resize', fit)
  }, [])
  return <textarea ref={ref} rows={2} value={value} className={cn(CONTROL_BASE, 'resize-none overflow-hidden leading-relaxed', className)} {...props} />
}

function IconButton({ label, children, ...props }: ComponentProps<typeof Button> & { label: string }) {
  return (
    <Button type="button" variant="ghost" size="icon-sm" title={label} aria-label={label} {...props}>
      {children}
    </Button>
  )
}

// The field to focus once it appears (a field just added): `<entry id>:<index>`.
let focusNext: string | null = null

function SaveStatus({ phase, message, savedAt, onRetry }: { phase: MagicSavePhase; message?: string; savedAt?: number; onRetry(): void }) {
  if (phase === 'saving')
    return (
      <span className="inline-flex items-center gap-1.5 text-xs text-muted-foreground" role="status">
        <LoaderCircle className="size-3.5 animate-spin" />
        Saving…
      </span>
    )
  if (phase === 'unsaved')
    return (
      <span className="inline-flex items-center gap-1.5 text-xs text-hl" role="status">
        <span className="size-2 rounded-full bg-hl" />
        Unsaved…
        <button type="button" onClick={onRetry} className="underline hover:text-foreground">
          Save now
        </button>
      </span>
    )
  if (phase === 'error')
    return (
      <span className="inline-flex min-w-0 flex-wrap items-center gap-1.5 text-xs font-medium text-destructive" role="alert">
        <TriangleAlert className="size-3.5 shrink-0" />
        <span className="min-w-0 break-words">{message ?? 'Save failed'}</span>
        <button type="button" onClick={onRetry} className="underline">
          Retry
        </button>
      </span>
    )
  if (phase === 'saved' && savedAt)
    return (
      <span className="inline-flex items-center gap-1 text-xs text-raw" role="status">
        <Check className="size-3.5" />
        Saved · {formatTime(savedAt)}
      </span>
    )
  return <span className="text-xs text-muted-foreground">Every change saves by itself</span>
}

// --- Delete an entry -----------------------------------------------------------------------

function DeleteEntryDialog({ target, onClose }: { target: { section: SectionKey; entry: MagicEntry } | null; onClose(): void }) {
  const change = useMagicStore((s) => s.change)
  const [error, setError] = useState<string>()
  useEffect(() => setError(undefined), [target?.entry.id])
  const entry = target?.entry
  const filled = entry ? entry.fields.filter((f) => f.label.trim() || f.text.trim()).length : 0
  const confirm = () => {
    if (!target) return
    const r = change({ op: 'delete_entry', section: target.section, id: target.entry.id })
    if (!r.ok) return setError(r.error)
    onClose()
  }
  return (
    <Dialog.Root open={target !== null} onOpenChange={(open) => !open && onClose()}>
      <Dialog.Portal>
        <Dialog.Backdrop className={DIALOG_BACKDROP} />
        <Dialog.Popup className={DIALOG_POPUP}>
          <Dialog.Title className="font-heading text-lg font-semibold break-words">Delete “{entry?.name}”?</Dialog.Title>
          <p className="mt-2 text-sm text-muted-foreground">
            This removes it from <code className="font-mono text-xs">visualizer/magic-system.json</code>
            {filled > 0 ? `, with its ${plural(filled, 'field')}` : ''}. Git keeps earlier committed versions.
          </p>
          {error && <p className="mt-2 text-xs text-destructive">{error}</p>}
          <div className="mt-4 flex justify-end gap-2">
            <Button type="button" variant="ghost" onClick={onClose}>
              Cancel
            </Button>
            <Button type="button" variant="destructive" onClick={confirm}>
              <Trash2 />
              Delete
            </Button>
          </div>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}

// --- A field -------------------------------------------------------------------------------

function FieldRow({
  section,
  entryId,
  index,
  count,
  field,
  listId,
  readOnly,
}: {
  section: SectionKey
  entryId: string
  index: number
  count: number
  field: MagicField
  listId: string
  readOnly: boolean
}) {
  const change = useMagicStore((s) => s.change)
  const flush = useMagicStore((s) => s.flush)
  const labelRef = useRef<HTMLInputElement>(null)
  useEffect(() => {
    if (focusNext === `${entryId}:${index}`) {
      focusNext = null
      labelRef.current?.focus()
    }
  }, [entryId, index])
  const base = { section, id: entryId, index }
  return (
    <div className="grid grid-cols-1 items-start gap-1.5 rounded-lg border border-border/60 bg-background/40 p-2 sm:grid-cols-[minmax(7rem,13rem)_minmax(0,1fr)_auto]">
      <Input
        ref={labelRef}
        value={field.label}
        list={listId}
        placeholder="Label"
        aria-label={`Label of field ${index + 1}`}
        readOnly={readOnly}
        className="font-medium"
        onChange={(e) => change({ op: 'set_field', ...base, label: e.target.value }, { debounce: true })}
        onBlur={() => flush()}
      />
      <GrowingTextarea
        value={field.text}
        placeholder="Text"
        aria-label={`Text of field ${index + 1}${field.label ? ` (${field.label})` : ''}`}
        readOnly={readOnly}
        onChange={(e) => change({ op: 'set_field', ...base, text: e.target.value }, { debounce: true })}
        onBlur={() => flush()}
      />
      <div className="flex justify-end gap-0.5">
        <IconButton label="Move field up" disabled={readOnly || index === 0} onClick={() => change({ op: 'move_field', ...base, dir: 'up' })}>
          <ArrowUp />
        </IconButton>
        <IconButton label="Move field down" disabled={readOnly || index === count - 1} onClick={() => change({ op: 'move_field', ...base, dir: 'down' })}>
          <ArrowDown />
        </IconButton>
        <IconButton label="Delete field" disabled={readOnly} className="hover:text-destructive" onClick={() => change({ op: 'delete_field', section, id: entryId, index })}>
          <Trash2 />
        </IconButton>
      </div>
    </div>
  )
}

// --- An entry ------------------------------------------------------------------------------

function EntryCard({
  sectionKey,
  section,
  entry,
  index,
  open,
  readOnly,
  onToggle,
  onShow,
  onDelete,
}: {
  sectionKey: SectionKey
  section: MagicSection
  entry: MagicEntry
  index: number
  open: boolean
  readOnly: boolean
  onToggle(): void
  onShow(id: string): void
  onDelete(): void
}) {
  const change = useMagicStore((s) => s.change)
  const [renaming, setRenaming] = useState<string | null>(null)
  // Escape cancels; the blur that follows must not save the name after all.
  const renameCancelled = useRef(false)
  const [error, setError] = useState<string>()
  const listId = `magic-labels-${entry.id}`
  const suggestions = useMemo(() => labelSuggestions(section, entry.id), [section, entry.id])
  const sources = section.entries.filter((e) => e.id !== entry.id && e.fields.some((f) => f.label.trim()))
  const count = section.entries.length

  const finishRename = () => {
    if (renaming === null || renameCancelled.current) return
    const name = renaming.trim()
    setRenaming(null)
    if (!name || name === entry.name) return
    const r = change({ op: 'rename_entry', section: sectionKey, id: entry.id, name })
    setError(r.ok ? undefined : r.error)
  }

  const run = (r: { ok: true; created?: string } | { ok: false; error: string }) => {
    setError(r.ok ? undefined : r.error)
    return r
  }

  return (
    <div className="rounded-lg border bg-card">
      <div className="flex flex-wrap items-center gap-1 px-1.5 py-1">
        {renaming !== null ? (
          <form
            className="flex min-w-0 flex-1 basis-48 items-center gap-1"
            onSubmit={(e) => {
              e.preventDefault()
              finishRename()
            }}
          >
            <Input
              autoFocus
              value={renaming}
              aria-label="New name"
              onChange={(e) => setRenaming(e.target.value)}
              onBlur={finishRename}
              onKeyDown={(e) => {
                if (e.key === 'Escape') {
                  e.preventDefault()
                  renameCancelled.current = true
                  setRenaming(null)
                }
              }}
            />
          </form>
        ) : (
          <button
            type="button"
            onClick={onToggle}
            aria-expanded={open}
            className="flex min-w-0 flex-1 basis-48 items-center gap-1.5 rounded-md px-1.5 py-1 text-left outline-none hover:bg-muted/60 focus-visible:ring-2 focus-visible:ring-ring/50"
          >
            <ChevronRight className={cn('size-4 shrink-0 text-muted-foreground transition-transform', open && 'rotate-90')} />
            <span className="min-w-0 font-medium break-words">{entry.name}</span>
            <span className="shrink-0 text-xs text-muted-foreground">{plural(entry.fields.length, 'field')}</span>
          </button>
        )}
        <div className="ml-auto flex shrink-0 items-center gap-0.5">
          <IconButton
            label="Rename"
            disabled={readOnly}
            onClick={() => {
              renameCancelled.current = false
              setRenaming(entry.name)
            }}
          >
            <Pencil />
          </IconButton>
          <IconButton
            label="Duplicate"
            disabled={readOnly}
            onClick={() => {
              const r = run(change({ op: 'duplicate_entry', section: sectionKey, id: entry.id }))
              if (r.ok && r.created) onShow(r.created)
            }}
          >
            <Copy />
          </IconButton>
          <IconButton label="Move up" disabled={readOnly || index === 0} onClick={() => run(change({ op: 'move_entry', section: sectionKey, id: entry.id, dir: 'up' }))}>
            <ArrowUp />
          </IconButton>
          <IconButton label="Move down" disabled={readOnly || index === count - 1} onClick={() => run(change({ op: 'move_entry', section: sectionKey, id: entry.id, dir: 'down' }))}>
            <ArrowDown />
          </IconButton>
          <IconButton label="Delete" disabled={readOnly} className="hover:text-destructive" onClick={onDelete}>
            <Trash2 />
          </IconButton>
        </div>
      </div>
      {error && <p className="px-3 pb-1.5 text-xs text-destructive">{error}</p>}
      {open && (
        <div className="space-y-2 border-t px-2 py-2 sm:px-3">
          <datalist id={listId}>
            {suggestions.map((s) => (
              <option key={s} value={s} />
            ))}
          </datalist>
          {entry.fields.length === 0 && <p className="px-1 text-xs text-muted-foreground">No fields yet.</p>}
          {entry.fields.map((f, i) => (
            <FieldRow key={i} section={sectionKey} entryId={entry.id} index={i} count={entry.fields.length} field={f} listId={listId} readOnly={readOnly} />
          ))}
          <div className="flex flex-wrap items-center gap-2 pt-0.5">
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={readOnly}
              onClick={() => {
                // Set before the change: the new row may appear before this handler ends.
                focusNext = `${entry.id}:${entry.fields.length}`
                const r = run(change({ op: 'add_field', section: sectionKey, id: entry.id }))
                if (!r.ok) focusNext = null
              }}
            >
              <Plus />
              Add field
            </Button>
            {sources.length > 0 && (
              <select
                aria-label="Add the same fields as another entry"
                disabled={readOnly}
                value=""
                className="h-7 max-w-full min-w-0 rounded-md border border-border bg-background px-2 text-[0.8rem] text-muted-foreground outline-none hover:bg-muted focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50"
                onChange={(e) => {
                  const from = e.target.value
                  if (from) run(change({ op: 'copy_labels', section: sectionKey, id: entry.id, from }))
                }}
              >
                <option value="">Add the same fields as …</option>
                {sources.map((s) => {
                  const n = labelsToCopy(entry, s)
                  return (
                    <option key={s.id} value={s.id} disabled={n === 0}>
                      {s.name} ({n === 0 ? 'nothing new' : `+${plural(n, 'label')}`})
                    </option>
                  )
                })}
              </select>
            )}
          </div>
        </div>
      )}
    </div>
  )
}

// --- A section -----------------------------------------------------------------------------

function AddEntryForm({ sectionKey, readOnly, onAdded }: { sectionKey: SectionKey; readOnly: boolean; onAdded(id: string): void }) {
  const change = useMagicStore((s) => s.change)
  const [name, setName] = useState<string | null>(null)
  const [error, setError] = useState<string>()
  const one = SECTION_META[sectionKey].one
  if (name === null)
    return (
      <Button type="button" variant="outline" size="sm" disabled={readOnly} onClick={() => setName('')}>
        <Plus />
        Add entry
      </Button>
    )
  const submit = (e: FormEvent) => {
    e.preventDefault()
    const r = change({ op: 'add_entry', section: sectionKey, name })
    if (!r.ok) return setError(r.error)
    setName(null)
    setError(undefined)
    if (r.created) onAdded(r.created)
  }
  return (
    <form onSubmit={submit} className="flex flex-wrap items-center gap-1.5">
      <Input
        autoFocus
        value={name}
        placeholder={`Name of the new ${one}`}
        aria-label={`Name of the new ${one}`}
        className="max-w-sm min-w-0 flex-1 basis-48"
        onChange={(e) => setName(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === 'Escape') {
            e.preventDefault()
            setName(null)
            setError(undefined)
          }
        }}
      />
      <Button type="submit" size="sm" disabled={!name.trim()}>
        <Plus />
        Add
      </Button>
      <IconButton
        label="Cancel"
        onClick={() => {
          setName(null)
          setError(undefined)
        }}
      >
        <X />
      </IconButton>
      {error && <p className="w-full text-xs text-destructive">{error}</p>}
    </form>
  )
}

function SectionPanel({
  sectionKey,
  section,
  open,
  readOnly,
  onToggle,
  entries,
  onDelete,
}: {
  sectionKey: SectionKey
  section: MagicSection
  open: boolean
  readOnly: boolean
  onToggle(): void
  entries: ReturnType<typeof useOpenEntries>
  onDelete(entry: MagicEntry): void
}) {
  const change = useMagicStore((s) => s.change)
  const flush = useMagicStore((s) => s.flush)
  const meta = SECTION_META[sectionKey]
  const notesId = `magic-notes-${sectionKey}`
  return (
    <section className="rounded-xl border bg-card/60">
      <button
        type="button"
        onClick={onToggle}
        aria-expanded={open}
        className="flex w-full items-center gap-2 rounded-xl px-3 py-2.5 text-left outline-none hover:bg-muted/50 focus-visible:ring-2 focus-visible:ring-ring/50"
      >
        <ChevronRight className={cn('size-4 shrink-0 text-muted-foreground transition-transform', open && 'rotate-90')} />
        <span className="font-heading text-lg leading-tight font-semibold">{meta.label}</span>
        <Badge variant="secondary" className="tabular-nums">
          {plural(section.entries.length, 'entry', 'entries')}
        </Badge>
        {!open && section.notes.trim() && <span className="ml-auto truncate text-xs text-muted-foreground">has notes</span>}
      </button>
      {open && (
        <div className="space-y-3 border-t px-2 pt-2.5 pb-3 sm:px-3">
          <div>
            <label htmlFor={notesId} className="block px-0.5 text-xs font-medium text-muted-foreground">
              Notes for this kind
            </label>
            <GrowingTextarea
              id={notesId}
              className="mt-1"
              value={section.notes}
              readOnly={readOnly}
              placeholder={`Rules that hold for every ${meta.one}`}
              onChange={(e) => change({ op: 'set_notes', section: sectionKey, notes: e.target.value }, { debounce: true })}
              onBlur={() => flush()}
            />
          </div>
          {section.entries.length > 0 && (
            <div className="space-y-1.5">
              {section.entries.map((e, i) => (
                <EntryCard
                  key={e.id}
                  sectionKey={sectionKey}
                  section={section}
                  entry={e}
                  index={i}
                  open={entries.isOpen(e.id)}
                  readOnly={readOnly}
                  onToggle={() => entries.toggle(e.id)}
                  onShow={entries.show}
                  onDelete={() => onDelete(e)}
                />
              ))}
            </div>
          )}
          <AddEntryForm sectionKey={sectionKey} readOnly={readOnly} onAdded={entries.show} />
        </div>
      )}
    </section>
  )
}

// --- The tab -------------------------------------------------------------------------------

export function MagicTab() {
  const status = useMagicStore((s) => s.status)
  const loadError = useMagicStore((s) => s.loadError)
  const view = useMagicStore((s) => s.view)
  const load = useMagicStore((s) => s.load)
  const refresh = useMagicStore((s) => s.refresh)
  const flush = useMagicStore((s) => s.flush)

  useEffect(() => {
    void load()
  }, [load])

  // Send what is waiting when leaving the tab; take in edits made elsewhere on focus.
  // Closing or hiding the page is handled in magic-store.ts, for every tab.
  useEffect(() => {
    const onFocus = () => void refresh()
    window.addEventListener('focus', onFocus)
    return () => {
      window.removeEventListener('focus', onFocus)
      flush()
    }
  }, [flush, refresh])

  if (status === 'broken')
    return (
      <div className="mx-auto max-w-3xl p-6">
        <ErrorState
          title="visualizer/magic-system.json can't be read, so nothing will be saved over it."
          message={`${loadError ?? ''}\n\nRepair the file (git holds the last committed copy) and reload.`}
        />
      </div>
    )
  if (status === 'error')
    return (
      <div className="mx-auto max-w-3xl p-6">
        <ErrorState title="Could not load the magic system" message={loadError ?? ''} />
        <Button variant="outline" size="sm" className="mt-3" onClick={() => void load(true)}>
          Try again
        </Button>
      </div>
    )
  if (status === 'loading' || !view)
    return (
      <div className="grid h-full place-items-center">
        <Loading>Loading the magic system…</Loading>
      </div>
    )
  return <MagicView file={view} readOnly={status === 'readonly'} />
}

function MagicView({ file, readOnly }: { file: MagicFile; readOnly: boolean }) {
  const phase = useMagicStore((s) => s.phase)
  const message = useMagicStore((s) => s.message)
  const savedAt = useMagicStore((s) => s.savedAt)
  const flush = useMagicStore((s) => s.flush)
  const sections = useOpenSections(file)
  const entries = useOpenEntries()
  const [deleting, setDeleting] = useState<{ section: SectionKey; entry: MagicEntry } | null>(null)

  return (
    <div className="h-full overflow-x-hidden overflow-y-auto">
      <div className="mx-auto max-w-4xl space-y-3 px-2 py-3 sm:px-4 sm:py-5">
        <header className="flex flex-wrap items-end justify-between gap-x-4 gap-y-1 px-1">
          <div className="min-w-0">
            <h1 className="font-heading text-2xl leading-tight font-semibold">Magic</h1>
            <p className="text-sm text-muted-foreground">
              Cantrip's parts, in your words. Saved to <code className="font-mono text-xs break-all">visualizer/magic-system.json</code> for an AI to read later.
            </p>
          </div>
          {!readOnly && <SaveStatus phase={phase} message={message} savedAt={savedAt} onRetry={() => flush()} />}
        </header>
        {readOnly && (
          <div className="rounded-md border border-hl/50 bg-hl/10 p-3 text-sm" role="status">
            <div className="font-medium">Read-only: no dev server.</div>
            <p className="mt-0.5 text-muted-foreground">
              This is the file as it was when the app was built, and nothing here can be changed. To fill it out, start the visualizer with{' '}
              <code className="font-mono text-xs">npm run dev</code>.
            </p>
          </div>
        )}
        <div className="flex justify-end gap-1 px-1 text-xs">
          <button type="button" className="text-muted-foreground underline-offset-2 hover:text-foreground hover:underline" onClick={() => sections.setOpen([...SECTION_KEYS])}>
            Open all
          </button>
          <span className="text-muted-foreground">·</span>
          <button type="button" className="text-muted-foreground underline-offset-2 hover:text-foreground hover:underline" onClick={() => sections.setOpen([])}>
            Close all
          </button>
        </div>
        {SECTION_KEYS.map((k) => (
          <SectionPanel
            key={k}
            sectionKey={k}
            section={file.sections[k]}
            open={sections.open.includes(k)}
            readOnly={readOnly}
            onToggle={() => sections.toggle(k)}
            entries={entries}
            onDelete={(entry) => setDeleting({ section: k, entry })}
          />
        ))}
      </div>
      <DeleteEntryDialog target={deleting} onClose={() => setDeleting(null)} />
    </div>
  )
}
