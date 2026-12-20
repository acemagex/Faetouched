import { createContext, useContext } from 'react'
import { cn } from '@/lib/utils'
import { displayName, iconFile, isTag, refKey, usePack } from '@/lib/data'
import type { Ref, Slot } from '@/shared/data'
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip'

/** Highlight mode: the highlighted key, and the tags it belongs to (their slots are matches through a tag). */
export interface HighlightMark {
  key: string
  tags: ReadonlySet<string>
}
export const HighlightContext = createContext<HighlightMark | undefined>(undefined)

/**
 * An icon's image URLs, bottom layer first: an Icon Exporter file under
 * /icons/, or texture layers the data build copied (`textures/...`, joined by
 * `+`; scripts/lib/textures.ts).
 */
const iconSources = (file: string) =>
  file.startsWith('textures/') ? file.split('+').map((layer) => `/data/${layer}`) : [`/icons/${encodeURIComponent(file)}`]

/**
 * An item, fluid or tag icon from Icon Exporter or its texture fallback, or a lettered tile. Every
 * icon is an entry: right-click opens its menu. Under highlight mode, the
 * highlighted key is outlined, and a tag containing it gets a dashed outline.
 */
export function RefIcon({ r, size = 32, className }: { r: Ref; size?: number; className?: string }) {
  const pack = usePack()
  const hl = useContext(HighlightContext)
  const file = iconFile(pack, r)
  const fluid = r.kind === 'fluid' || r.kind === 'fluid_tag'
  const key = refKey(r)
  const mark = hl && (key === hl.key ? 'direct' : hl.tags.has(key) ? 'tag' : undefined)
  return (
    <span
      data-entry={r.kind === 'other' ? undefined : key}
      className={cn(
        mark === 'direct' && 'outline-2 outline-offset-1 outline-hl',
        mark === 'tag' && 'outline-1 outline-offset-1 outline-dashed outline-hl',
        'relative inline-flex shrink-0 items-center justify-center rounded-sm',
        isTag(r) && 'ring-1 ring-tag/60',
        !file && 'bg-muted text-muted-foreground text-[10px] font-medium',
        className,
      )}
      style={{ width: size, height: size }}
    >
      {file ? (
        iconSources(file).map((src, i) => (
          <img key={src} src={src} alt="" width={size} height={size} className={i ? 'absolute inset-0' : undefined} style={{ imageRendering: 'pixelated' }} loading="lazy" />
        ))
      ) : (
        displayName(pack, r).replace('#', '').slice(0, 2)
      )}
      {fluid && <span className="absolute -right-0.5 -bottom-0.5 size-2 rounded-full bg-fluid" />}
    </span>
  )
}

function quantity(s: Slot): string | undefined {
  if (s.amount !== undefined) return `${s.amount} mB`
  if (s.count !== undefined && s.count !== 1) return `×${s.count}`
}

/** A compact slot: the first alternative's icon with its quantity. */
export function SlotChip({ slot }: { slot: Slot }) {
  const pack = usePack()
  const first = slot.alts[0]
  if (!first) return null
  const q = quantity(slot)
  return (
    <Tooltip>
      <TooltipTrigger render={<span className="relative inline-flex" />}>
        <RefIcon r={first} size={24} />
        {q && <span className="absolute -right-1 -bottom-1 rounded bg-background/90 px-0.5 text-[9px] leading-tight">{q.replace(' mB', '')}</span>}
      </TooltipTrigger>
      <TooltipContent>
        {displayName(pack, first)}
        {slot.alts.length > 1 && ` (+${slot.alts.length - 1} more)`}
        {q && ` ${q}`}
        {slot.chance !== undefined && ` ${Math.round(slot.chance * 100)}%`}
      </TooltipContent>
    </Tooltip>
  )
}

/** A full slot for the detail panel: every alternative, quantity, chance. */
export function SlotRow({ slot }: { slot: Slot }) {
  const pack = usePack()
  const q = quantity(slot)
  return (
    <div className="flex items-start gap-2 py-1">
      <div className="flex flex-wrap gap-1">
        {slot.alts.slice(0, 8).map((a) => (
          <RefIcon key={refKey(a)} r={a} />
        ))}
      </div>
      <div className="min-w-0 text-sm">
        <div className="truncate">
          {slot.alts.map((a) => displayName(pack, a)).slice(0, 3).join(' or ')}
          {slot.alts.length > 3 && ` or ${slot.alts.length - 3} more`}
        </div>
        <div className="text-muted-foreground text-xs">
          {[q, slot.chance !== undefined && `${Math.round(slot.chance * 100)}% chance`, slot.note, ...slot.alts.filter(isTag).map((a) => `${pack.tags[refKey(a)]?.length ?? '?'} in ${a.id}`)]
            .filter(Boolean)
            .join(' · ')}
        </div>
        <div className="text-muted-foreground/70 font-mono text-[11px] truncate">{slot.alts.map((a) => (isTag(a) ? '#' : '') + a.id).join(', ')}</div>
      </div>
    </div>
  )
}
