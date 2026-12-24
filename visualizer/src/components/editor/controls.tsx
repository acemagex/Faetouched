// The controls a data editor is made of: one field with its label, help and
// errors, and the inputs that go in it. They hold no rules: what is allowed and
// what is wrong comes in as props.
import { useId, useMemo, useState, type ReactNode } from 'react'
import { Autocomplete } from '@base-ui/react/autocomplete'
import { Info, TriangleAlert, X } from 'lucide-react'
import { cn } from '@/lib/utils'
import type { BrokenText } from './json-text'
import { sameJson, toPointer, type Json, type Path } from './pointer'
import type { Problem } from './schema'

export const CONTROL =
  'w-full min-w-0 rounded-lg border border-input bg-transparent px-2.5 py-1 text-sm transition-colors outline-none placeholder:text-muted-foreground/70 focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:cursor-not-allowed disabled:opacity-60 aria-invalid:border-destructive aria-invalid:ring-3 aria-invalid:ring-destructive/20 dark:bg-input/30'

/** The element of a place, so a problem in a list can lead to its field. */
export const placeId = (path: Path): string => 'at' + toPointer(path)

/** Scrolls to a place's field and puts the cursor in it; for a field not drawn, to the nearest thing around it. */
export function goTo(path: Path): void {
  for (let i = path.length; i >= 0; i--) {
    const el = document.getElementById(placeId(path.slice(0, i)))
    if (!el) continue
    el.scrollIntoView({ block: 'center', behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' })
    const input = el.querySelector<HTMLElement>('input, select, textarea, button')
    input?.focus({ preventScroll: true })
    return
  }
}

/** What an input inside a `Field` needs to be tied to its label, help and errors. */
export interface Tied {
  id: string
  'aria-invalid'?: true
  'aria-describedby'?: string
}

export function Errors({ id, problems }: { id?: string; problems: readonly Problem[] }) {
  if (problems.length === 0) return null
  return (
    <div id={id} role="alert" className="mt-1 space-y-0.5 text-xs text-destructive">
      {problems.map((p) => (
        <p key={p.rule + p.message} className="flex items-start gap-1">
          <TriangleAlert className="mt-px size-3.5 shrink-0" aria-hidden />
          <span className="min-w-0 break-words">{p.message}</span>
        </p>
      ))}
    </div>
  )
}

/** What is allowed at a place and still worth knowing. */
export function Notes({ id, notes }: { id?: string; notes: readonly Problem[] }) {
  if (notes.length === 0) return null
  return (
    <div id={id} className="mt-1 space-y-0.5 text-xs">
      {notes.map((n) => (
        <p key={n.rule + n.message} className="flex items-start gap-1">
          <Info className="mt-px size-3.5 shrink-0 text-hl" aria-hidden />
          <span className="min-w-0 break-words">{n.message}</span>
        </p>
      ))}
    </div>
  )
}

interface FieldProps {
  path: Path
  label: ReactNode
  help?: ReactNode
  /** Only this place's own problems. */
  problems?: readonly Problem[]
  notes?: readonly Problem[]
  required?: boolean
  /** Shown beside the label: a clear button, a unit. */
  aside?: ReactNode
  className?: string
  children(tied: Tied): ReactNode
}

/** One labelled input with its help under it and what is wrong with it, in words. */
export function Field({ path, label, help, problems = [], notes = [], required, aside, className, children }: FieldProps) {
  const id = useId()
  const described = [help && `${id}-help`, problems.length > 0 && `${id}-errors`, notes.length > 0 && `${id}-notes`].filter(Boolean).join(' ')
  return (
    // `relative`: a hidden label is placed against the field, else it would stretch the page outside its scrolling part.
    <div id={placeId(path)} className={cn('relative min-w-0 scroll-mt-20', className)}>
      <div className="mb-1 flex min-h-5 items-center gap-2">
        <label htmlFor={id} className="text-sm font-medium" title={toPointer(path)}>
          {label}
        </label>
        {required && <span className="text-xs text-muted-foreground">needed</span>}
        {aside && <span className="ml-auto flex items-center gap-1">{aside}</span>}
      </div>
      {children({ id, ...(problems.length > 0 && { 'aria-invalid': true as const }), ...(described && { 'aria-describedby': described }) })}
      <Errors id={`${id}-errors`} problems={problems} />
      <Notes id={`${id}-notes`} notes={notes} />
      {help && (
        <p id={`${id}-help`} className="mt-1 text-xs text-muted-foreground">
          {help}
        </p>
      )}
    </div>
  )
}

/** A small button with only a picture; its label is read out and shown on hover. */
export function IconButton({ label, className, ...props }: { label: string } & React.ComponentProps<'button'>) {
  return (
    <button
      type="button"
      aria-label={label}
      title={label}
      className={cn('inline-flex size-6 shrink-0 items-center justify-center rounded-md text-muted-foreground outline-none hover:bg-muted hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 disabled:pointer-events-none disabled:opacity-40 [&_svg]:size-3.5', className)}
      {...props}
    />
  )
}

export function ClearButton({ label, onClear }: { label: string; onClear(): void }) {
  return (
    <IconButton label={`Take out ${label}`} onClick={onClear}>
      <X />
    </IconButton>
  )
}

interface InputProps<T> extends Partial<Tied> {
  value: T | undefined
  /** `undefined`: the field was emptied. */
  onChange(value: Json | undefined): void
  placeholder?: string
  disabled?: boolean
  className?: string
}

export function TextInput({ value, onChange, className, ...props }: InputProps<Json>) {
  const text = value === undefined ? '' : typeof value === 'string' ? value : JSON.stringify(value)
  return <input type="text" spellCheck={false} autoComplete="off" className={cn(CONTROL, 'h-8', className)} value={text} onChange={(e) => onChange(e.target.value === '' ? undefined : e.target.value)} {...props} />
}

/**
 * A number, typed freely. Text that is no number goes into the value as text,
 * so the field's error says so and nothing typed is thrown away unseen.
 */
export function NumberInput({ value, onChange, unit, className, ...props }: InputProps<Json> & { unit?: ReactNode }) {
  const [text, setText] = useState('')
  const shown = typeof value === 'number' ? (text !== '' && text.trim() !== '' && Number(text) === value ? text : String(value)) : value === undefined ? '' : typeof value === 'string' ? value : JSON.stringify(value)
  const input = (
    <input
      type="text"
      inputMode="decimal"
      autoComplete="off"
      className={cn(CONTROL, 'h-8 tabular-nums', className)}
      value={shown}
      onChange={(e) => {
        const next = e.target.value
        setText(next)
        const n = next.trim() === '' ? undefined : Number(next)
        onChange(n === undefined ? undefined : Number.isFinite(n) ? n : next)
      }}
      {...props}
    />
  )
  if (!unit) return input
  return (
    <span className="flex items-center gap-2">
      {input}
      <span className="shrink-0 text-xs text-muted-foreground">{unit}</span>
    </span>
  )
}

export interface Choice {
  value: Json
  label: string
}

/** One of a few set values. A value that is none of them stays visible, marked, until another is picked. */
export function ChoiceInput({ value, onChange, choices, placeholder = 'not set', className, clearable = true, ...props }: InputProps<Json> & { choices: readonly Choice[]; clearable?: boolean }) {
  const at = choices.findIndex((c) => sameJson(c.value, value))
  return (
    <select
      className={cn(CONTROL, 'h-8 [&>option]:bg-popover [&>option]:text-popover-foreground', value === undefined && 'text-muted-foreground', className)}
      value={value === undefined ? '' : at < 0 ? '?' : String(at)}
      onChange={(e) => e.target.value !== '?' && onChange(e.target.value === '' ? undefined : choices[Number(e.target.value)]!.value)}
      {...props}
    >
      {(clearable || value === undefined) && <option value="">{placeholder}</option>}
      {value !== undefined && at < 0 && <option value="?">{typeof value === 'string' ? value : JSON.stringify(value)} (not a choice)</option>}
      {choices.map((c, i) => (
        <option key={i} value={String(i)}>
          {c.label}
        </option>
      ))}
    </select>
  )
}

export function YesNoInput(props: InputProps<Json> & { clearable?: boolean }) {
  return (
    <ChoiceInput
      choices={[
        { value: true, label: 'yes' },
        { value: false, label: 'no' },
      ]}
      {...props}
    />
  )
}

export interface Suggestion {
  value: string
  /** A name to show with the ID, and search by. */
  name?: string
  /** A quiet word at the right: "Cantrip's own". */
  note?: string
}

/** At most this many are listed at once; typing narrows them. */
const LISTED = 50

/** The suggestions that hold every word typed, the ones that start so first. */
export function searchSuggestions(all: readonly Suggestion[], text: string): Suggestion[] {
  const words = text.toLowerCase().split(/\s+/).filter(Boolean)
  const found: { s: Suggestion; rank: number }[] = []
  for (const s of all) {
    const value = s.value.toLowerCase()
    const name = s.name?.toLowerCase() ?? ''
    if (!words.every((w) => value.includes(w) || name.includes(w))) continue
    const bare = value.slice(value.indexOf(':') + 1)
    const first = words[0] ?? ''
    found.push({ s, rank: bare === first || value === first ? 0 : bare.startsWith(first) || name.startsWith(first) ? 1 : 2 })
  }
  return found
    .toSorted((a, b) => a.rank - b.rank)
    .slice(0, LISTED)
    .map((f) => f.s)
}

/** Text with known values to pick from. Anything may be typed; whether it may stand is the field's errors' business. */
export function SuggestInput({ value, onChange, suggestions, placeholder, className, onEnter, ...props }: InputProps<Json> & { suggestions: readonly Suggestion[]; onEnter?(text: string): void }) {
  const text = value === undefined ? '' : typeof value === 'string' ? value : JSON.stringify(value)
  // Once a value from the list stands there, opening the list again shows all of it.
  const picked = useMemo(() => suggestions.some((s) => s.value === text), [suggestions, text])
  const shown = useMemo(() => searchSuggestions(suggestions, picked ? '' : text), [suggestions, picked, text])
  return (
    <Autocomplete.Root items={shown} mode="none" openOnInputClick value={text} onValueChange={(v) => onChange(v === '' ? undefined : v)} itemToStringValue={(s: Suggestion) => s.value}>
      <Autocomplete.Input
        spellCheck={false}
        placeholder={placeholder}
        className={cn(CONTROL, 'h-8 font-mono text-xs', className)}
        onKeyDown={(e) => {
          if (e.key === 'Enter' && onEnter && !e.currentTarget.getAttribute('aria-activedescendant')) onEnter(text)
        }}
        {...props}
      />
      <Autocomplete.Portal>
        <Autocomplete.Positioner sideOffset={4} align="start" className="z-50 outline-none">
          <Autocomplete.Popup className="max-h-72 max-w-(--available-width) min-w-(--anchor-width) overflow-y-auto rounded-lg border bg-popover p-1 text-popover-foreground shadow-lg">
            <Autocomplete.Empty className="px-2 py-1.5 text-xs text-muted-foreground empty:hidden">Nothing known fits. What you typed stays.</Autocomplete.Empty>
            <Autocomplete.List>
              {(s: Suggestion) => (
                <Autocomplete.Item key={s.value} value={s} className="flex cursor-default items-baseline gap-2 rounded-md px-2 py-1 text-sm outline-none select-none data-highlighted:bg-accent data-highlighted:text-accent-foreground">
                  {s.name && <span className="shrink-0">{s.name}</span>}
                  <span className="min-w-0 truncate font-mono text-xs text-muted-foreground">{s.value}</span>
                  {s.note && <span className="ml-auto shrink-0 pl-3 text-xs text-muted-foreground">{s.note}</span>}
                </Autocomplete.Item>
              )}
            </Autocomplete.List>
          </Autocomplete.Popup>
        </Autocomplete.Positioner>
      </Autocomplete.Portal>
    </Autocomplete.Root>
  )
}

interface JsonInputProps extends InputProps<Json> {
  /** Told while the text does not parse, and with null once it does. */
  onBroken?(broken: BrokenText | null): void
  /** Such a text, as the editor kept it (null: none), so that it outlives the box. Left out, the box keeps it itself. */
  broken?: BrokenText | null
  /** Something has to stand here: an emptied box is broken text, and not a value taken out. */
  needed?: boolean
}

/** A value as its own JSON, for what no form draws. */
export function JsonInput({ value, onChange, onBroken, broken, needed, className, ...props }: JsonInputProps) {
  const [draft, setDraft] = useState<{ text: string; over: Json | undefined; bad?: boolean } | null>(null)
  const typed = broken ?? (broken === null && draft?.bad ? null : draft)
  // A value changed from outside (undo, another field) wins over the text typed for the old one.
  const mine = typed && sameJson(typed.over, value) ? typed : null
  const text = mine ? mine.text : value === undefined ? '' : JSON.stringify(value, null, 2)
  const refuse = (next: string, message: string) => {
    setDraft({ text: next, over: value, bad: true })
    onBroken?.({ text: next, over: value, message })
  }
  return (
    <textarea
      spellCheck={false}
      rows={Math.min(16, Math.max(2, text.split('\n').length))}
      className={cn(CONTROL, 'resize-y font-mono text-xs leading-relaxed', className)}
      value={text}
      data-own-undo={mine && (broken || draft?.bad) ? true : undefined}
      onChange={(e) => {
        const next = e.target.value
        if (next.trim() === '' && needed) return refuse(next, 'Nothing stands here yet.')
        let read: Json | undefined
        try {
          read = next.trim() === '' ? undefined : (JSON.parse(next) as Json)
        } catch (error) {
          return refuse(next, `This text can't be read as JSON yet: ${(error as Error).message}`)
        }
        setDraft({ text: next, over: read })
        onBroken?.(null)
        onChange(read)
      }}
      {...props}
    />
  )
}
