// A box with a list: type to search it, or type something the list hasn't. Every choice can carry a line on what it is.
import { useMemo, useRef, useState } from 'react'
import { Autocomplete } from '@base-ui/react/autocomplete'
import { ChevronsUpDown } from 'lucide-react'
import { cn } from '@/lib/utils'
import { MOST, search, type Choice } from './ids.ts'

export const BOX =
  'h-8 w-full min-w-0 rounded-lg border border-input bg-transparent px-2.5 py-1 text-sm transition-colors outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:pointer-events-none disabled:opacity-50 aria-invalid:border-destructive dark:bg-input/30'

export function Pick({
  value,
  choices,
  onChange,
  label,
  placeholder,
  invalid,
  disabled,
  mono,
  className,
  whole,
}: {
  value: string
  choices: readonly Choice[]
  onChange(value: string): void
  /** What a screen reader calls it. */
  label: string
  placeholder?: string
  invalid?: boolean
  disabled?: boolean
  mono?: boolean
  className?: string
  /** Only a whole name counts: what is typed is told when it is picked, or when the box is left. For a choice that brings or drops other settings. */
  whole?: boolean
}) {
  // Until something is typed the whole list shows, whatever the box holds.
  const [typed, setTyped] = useState(false)
  const input = useRef<HTMLInputElement>(null)
  const [open, setOpen] = useState(false)
  // With `whole`, what stands in the box before it counts.
  const [own, setOwn] = useState<string>()
  const text = own ?? value
  const tell = () => {
    if (own !== undefined && own !== value) onChange(own)
    setOwn(undefined)
  }
  const shown = useMemo(() => search(choices, typed ? text : ''), [choices, typed, text])
  const more = !typed && choices.length > MOST
  return (
    <Autocomplete.Root
      items={choices}
      filteredItems={shown}
      value={text}
      onValueChange={(v, details) => {
        // With its list shut, Escape would empty the box: nothing is lost by a key that only closes things.
        if (details.reason === 'escape-key') return
        const typing = details.reason === 'input-change'
        setTyped(typing)
        if (whole && typing) return setOwn(v)
        setOwn(undefined)
        onChange(v)
      }}
      onOpenChange={(now) => {
        setOpen(now)
        if (!now) setTyped(false)
      }}
      itemToStringValue={(c: Choice) => c.value}
      // Once something is typed, Enter takes the first that fits, and the list shows which that is.
      autoHighlight
      openOnInputClick
      disabled={disabled}
    >
      <div className={cn('relative min-w-0', className)}>
        <Autocomplete.Input
          ref={input}
          aria-label={label}
          aria-invalid={invalid || undefined}
          placeholder={placeholder}
          spellCheck={false}
          data-own-undo={own !== undefined || undefined}
          onBlur={tell}
          onKeyDown={(e) => {
            if (e.key === 'Enter' && !open) tell()
          }}
          className={cn(BOX, 'pr-8', mono && 'font-mono text-xs')}
        />
        <ChevronsUpDown className="pointer-events-none absolute top-1/2 right-2 size-3.5 -translate-y-1/2 text-muted-foreground" />
      </div>
      <Autocomplete.Portal>
        <Autocomplete.Positioner sideOffset={4} align="start" className="z-50 outline-none">
          <Autocomplete.Popup className="max-h-[min(22rem,var(--available-height))] w-[max(var(--anchor-width),18rem)] max-w-[min(32rem,var(--available-width))] overflow-y-auto rounded-lg border bg-popover p-1 text-popover-foreground shadow-xl">
            <Autocomplete.Empty>
              <div className="px-2 py-1.5 text-xs text-muted-foreground empty:hidden">Nothing in the list matches this.</div>
            </Autocomplete.Empty>
            <Autocomplete.List>
              {(c: Choice) => (
                <Autocomplete.Item key={c.value} value={c} className="cursor-default rounded-md px-2 py-1 text-sm outline-none select-none data-highlighted:bg-accent data-highlighted:text-accent-foreground">
                  <span className="flex items-baseline gap-2">
                    <span className={cn('min-w-0 break-all', mono && 'font-mono text-xs')}>{c.value}</span>
                    {c.label && <span className="ml-auto shrink-0 text-xs text-muted-foreground">{c.label}</span>}
                  </span>
                  {c.about && <span className="mt-0.5 line-clamp-2 block text-xs text-muted-foreground">{c.about}</span>}
                </Autocomplete.Item>
              )}
            </Autocomplete.List>
            {more && <div className="px-2 py-1 text-xs text-muted-foreground">{choices.length.toLocaleString()} in all: type to search them.</div>}
          </Autocomplete.Popup>
        </Autocomplete.Positioner>
      </Autocomplete.Portal>
    </Autocomplete.Root>
  )
}
