// The header's data-age badge: when the game exported the data the app shows,
// and whether it has exported since (then the data is stale: rebuild). Asks
// the dev server (vite.config.ts, /__data/status) every 30 s and when the
// window regains focus; a rebuild runs `npm run data` there and reloads.
import { useEffect, useState } from 'react'
import { RefreshCw, TriangleAlert } from 'lucide-react'
import { cn } from '@/lib/utils'
import { usePack } from '@/lib/data'
import { Button } from '@/components/ui/button'
import { Loading } from '@/components/states'

interface Status {
  exportedAt: string | null
  builtFrom: string | null
  builtAt: string | null
  rebuilding: boolean
}

/** "3 min", "5 h", "2 days". */
function age(iso: string, now = Date.now()): string {
  const s = Math.max(0, (now - Date.parse(iso)) / 1000)
  if (s < 90) return 'just now'
  if (s < 5400) return `${Math.round(s / 60)} min ago`
  if (s < 129600) return `${Math.round(s / 3600)} h ago`
  return `${Math.round(s / 86400)} days ago`
}

/** Older than this, the export is called old even when the build is current. */
const OLD_DAYS = 3

function useStatus() {
  const [status, setStatus] = useState<Status>()
  useEffect(() => {
    let live = true
    const poll = () =>
      fetch('/__data/status')
        .then((r) => (r.ok ? (r.json() as Promise<Status>) : undefined))
        .then((s) => live && setStatus(s))
        .catch(() => live && setStatus(undefined)) // vite preview, or the server stopped
    poll()
    const timer = setInterval(poll, 30_000)
    window.addEventListener('focus', poll)
    return () => {
      live = false
      clearInterval(timer)
      window.removeEventListener('focus', poll)
    }
  }, [])
  return status
}

export function DataAge() {
  const pack = usePack()
  const status = useStatus()
  const [busy, setBusy] = useState(false)
  const [failed, setFailed] = useState<string>()
  const shown = pack.meta.exportedAt
  const exported = new Date(shown)
  // The game exported since the data the app has loaded was built.
  const stale = !!status?.exportedAt && Date.parse(status.exportedAt) > Date.parse(shown)
  // Built already (by /visualizer or a terminal), but this page has the old data.
  const reloadOnly = stale && status?.builtFrom === status?.exportedAt
  const old = !stale && Date.now() - exported.getTime() > OLD_DAYS * 86400_000

  const rebuild = async () => {
    setBusy(true)
    setFailed(undefined)
    try {
      if (!reloadOnly) {
        const r = (await (await fetch('/__data/rebuild', { method: 'POST' })).json()) as { ok: boolean; output: string }
        if (!r.ok) throw new Error(r.output)
      }
      location.reload()
    } catch (e) {
      setFailed(e instanceof Error ? e.message : String(e))
      setBusy(false)
    }
  }

  const title = [
    `exported by the game ${exported.toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })} (${pack.meta.exportedAt})`,
    `built ${pack.meta.builtAt}`,
    status?.exportedAt && stale && `the game exported again ${status.exportedAt}`,
    old && `older than ${OLD_DAYS} days: load a world or /reload in game, then rebuild`,
  ]
    .filter(Boolean)
    .join('\n')

  return (
    <span className="flex items-center gap-2">
      <span title={title} className={cn('flex items-center gap-1', stale && 'font-medium text-hl', old && 'text-hl/80')}>
        {(stale || old) && <TriangleAlert className="size-3.5" />}
        {stale
          ? `the game exported ${age(status!.exportedAt!)}; this data is from ${age(shown)}`
          : `data from ${age(shown)}`}
      </span>
      {busy ? (
        <Loading className="text-xs">{reloadOnly ? 'Reloading…' : 'Rebuilding…'}</Loading>
      ) : (
        stale && (
          <Button variant="outline" size="xs" onClick={rebuild} title={reloadOnly ? 'The data is rebuilt; reload the page' : 'Run npm run data, then reload'}>
            <RefreshCw /> {reloadOnly ? 'Reload' : 'Rebuild'}
          </Button>
        )
      )}
      {failed && (
        <span className="max-w-64 truncate text-destructive" title={failed}>
          Rebuild failed (hover for the output)
        </span>
      )}
    </span>
  )
}
