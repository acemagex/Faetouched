// The history strip in the header: the last few jumps made from a menu or a
// "show in" button, newest on the right. A click returns to that view as the
// jump first opened it (back and forward restore everything since). Kept in
// the URL, so it survives reloads and bookmarks.
import { usePack } from '@/lib/data'
import { parseHistory } from '@/lib/links'
import { entryName, useHistory, useJump } from '@/lib/jump'
import { isRefKey, refOf } from '@/shared/keys'
import { RefIcon } from '@/components/slot'

export function HistoryStrip() {
  const pack = usePack()
  const jumps = useHistory() ?? []
  const jump = useJump()
  const entries = jumps.flatMap((j) => {
    const h = parseHistory(j)
    const to = h && h.link.go(pack, h.key, h.all)
    return h && to ? [{ ...h, to, raw: j }] : []
  })
  if (!entries.length) return null
  return (
    <div className="ml-3 flex min-w-0 flex-1 items-center gap-1 overflow-x-auto [scrollbar-width:none]" aria-label="Recent jumps">
      <span className="shrink-0 text-xs text-muted-foreground">Recent:</span>
      {entries.map(({ link, key, all, to, raw }) => (
        <button
          key={raw}
          data-entry={key}
          title={`${link.label}: ${entryName(pack, key)}${all ? ' (everything shown)' : ''}`}
          className="flex max-w-40 shrink-0 items-center gap-1 rounded-md border px-1.5 py-0.5 text-xs text-muted-foreground hover:bg-muted hover:text-foreground"
          onClick={() => jump(link.id, key, to, all, false)}
        >
          <link.icon className="size-3 shrink-0" />
          {isRefKey(key) && <RefIcon r={refOf(key)} size={16} />}
          <span className="truncate">{entryName(pack, key)}</span>
        </button>
      ))}
    </div>
  )
}
