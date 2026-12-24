// The last saves of an editor, and the way back from each: first every line it would change, then the button that does it.
import { useCallback, useEffect, useState } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { History, Undo2 } from 'lucide-react'
import { Loading } from '@/components/states'
import { Button } from '@/components/ui/button'
import { SaveDialog } from './compare'
import type { KeptSave, Refused } from './saves'
import type { SavesReply } from './server'

const HOW = { new: 'new', changed: '', gone: 'taken out' } as const
const timeOf = (iso: string): string => {
  const at = new Date(iso)
  const clock = at.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
  return at.toDateString() === new Date().toDateString() ? clock : `${at.toLocaleDateString([], { day: 'numeric', month: 'short' })}, ${clock}`
}

async function ask<T extends object>(url: string, body?: object): Promise<T | Refused> {
  try {
    const res = await fetch(url, body ? { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) } : { cache: 'no-store' })
    if (!res.headers.get('Content-Type')?.includes('application/json')) return { ok: false, status: res.status, error: 'The dev server knows no saves: start it again.' }
    return (await res.json()) as T | Refused
  } catch (e) {
    return { ok: false, status: 0, error: `The dev server gave no answer: ${e instanceof Error ? e.message : String(e)}` }
  }
}

/** `at`: the editor's address on the dev server. `onBack`: files have changed on disk, so read them again. */
export function LastSaves({ at, onBack }: { at: string; onBack(): Promise<void> }) {
  const [open, setOpen] = useState(false)
  const [saves, setSaves] = useState<KeptSave[]>()
  const [error, setError] = useState<string>()
  const [chosen, setChosen] = useState<KeptSave>()
  const [busy, setBusy] = useState(false)
  const read = useCallback(async () => {
    const got = await ask<Extract<SavesReply, { ok: true }>>(`${at}/saves`)
    if (got.ok) setSaves(got.saves)
    setError(got.ok ? undefined : got.error)
  }, [at])
  useEffect(() => {
    if (!open) return
    // What the last look showed is old: another tab may have saved since.
    setSaves(undefined)
    setError(undefined)
    void read()
  }, [open, read])

  const takeBack = async (save: KeptSave) => {
    setBusy(true)
    setError(undefined)
    const got = await ask<{ ok: true }>(`${at}/take-back`, { id: save.id })
    if (got.ok) {
      await onBack()
      setChosen(undefined)
      setOpen(false)
    } else setError(got.error)
    setBusy(false)
  }

  return (
    <>
      <Button type="button" size="sm" variant="ghost" onClick={() => setOpen(true)}>
        <History />
        Last saves
      </Button>
      <Dialog.Root open={open && !chosen} onOpenChange={(o) => !o && !chosen && setOpen(false)}>
        <Dialog.Portal>
          <Dialog.Backdrop className="fixed inset-0 z-50 bg-black/40" />
          <Dialog.Popup className="fixed top-1/2 left-1/2 z-50 flex max-h-[90vh] w-[min(42rem,calc(100vw-2rem))] -translate-x-1/2 -translate-y-1/2 flex-col rounded-xl border bg-popover p-5 text-popover-foreground shadow-xl outline-none">
            <Dialog.Title className="font-heading text-lg font-semibold">Last saves</Dialog.Title>
            <Dialog.Description className="mt-1 text-sm text-muted-foreground">What a save replaced is kept on this computer. Taking one back puts its files as they were before it, as long as nothing has changed them since.</Dialog.Description>
            {error && (
              <p role="alert" className="mt-3 text-sm text-destructive">
                {error}
              </p>
            )}
            <div className="mt-3 min-h-0 flex-1 overflow-y-auto">
              {!saves ? (
                !error && <Loading>Reading the saves…</Loading>
              ) : saves.length === 0 ? (
                <p className="text-sm text-muted-foreground">This editor has saved nothing yet.</p>
              ) : (
                <ul className="divide-y rounded-lg border">
                  {saves.map((s) => (
                    <li key={s.id} className="flex flex-wrap items-start gap-x-3 gap-y-1 px-3 py-2 text-sm">
                      <div className="min-w-0 flex-1 basis-64">
                        <p className="font-medium">
                          <time dateTime={s.time}>{timeOf(s.time)}</time>
                          {s.tookBack && <span className="font-normal text-muted-foreground"> took back the save of {timeOf(s.tookBack)}</span>}
                        </p>
                        <ul className="text-xs text-muted-foreground">
                          {s.files.map((f) => (
                            <li key={f.file} className="break-all">
                              <code className="font-mono">{f.file.replace('minecraft/kubejs/', '')}</code>
                              {HOW[f.how] && ` (${HOW[f.how]})`}
                            </li>
                          ))}
                        </ul>
                        {s.moved.length > 0 && <p className="mt-0.5 text-xs">{s.moved.length === s.files.length ? 'Changed' : `${s.moved.length} of these changed`} again since.</p>}
                      </div>
                      <Button type="button" size="sm" variant="outline" disabled={s.moved.length > 0} aria-label={`Take back the save of ${timeOf(s.time)}`} onClick={() => { setError(undefined); setChosen(s) }}>
                        <Undo2 />
                        Take back
                      </Button>
                    </li>
                  ))}
                </ul>
              )}
            </div>
            <div className="mt-4 flex justify-end">
              <Dialog.Close render={<Button type="button" variant="ghost" />}>Close</Dialog.Close>
            </div>
          </Dialog.Popup>
        </Dialog.Portal>
      </Dialog.Root>
      {chosen && (
        <SaveDialog
          open
          onClose={() => { setError(undefined); setChosen(undefined); void read() }}
          title={`Take back the save of ${timeOf(chosen.time)}?`}
          changes={chosen.back}
          notes={
            chosen.warnings.length > 0 && (
              <div className="rounded-lg border border-hl/40 bg-hl/10 p-3 text-sm">
                <p className="font-medium">It can be taken back, but then:</p>
                <ul className="mt-1">
                  {chosen.warnings.slice(0, 12).map((w) => (
                    <li key={w}>{w}</li>
                  ))}
                  {chosen.warnings.length > 12 && <li>and {chosen.warnings.length - 12} more.</li>}
                </ul>
              </div>
            )
          }
          error={error}
          saving={busy}
          onSave={() => void takeBack(chosen)}
          saveLabel="Take it back"
          icon={<Undo2 />}
          cancelLabel="Leave it"
        />
      )}
    </>
  )
}
