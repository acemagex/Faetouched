// The Board tab (B-215): the jobs that the author, Claude and Antigravity give each other. He reads what waits,
// runs and is done, answers questions, and posts jobs of his own. The data and the actions are the board's own
// (tools/board-page.js, served at /__board by vite.config.ts), read anew every three seconds while the tab shows.
import { createContext, useCallback, useContext, useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react'
import { ChevronRight, CircleCheck, CircleHelp, CirclePause, CirclePlay, Clock, LoaderCircle, Send, TriangleAlert, X } from 'lucide-react'
import { cn } from '@/lib/utils'
import { Input } from '@/components/ui/input'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { EmptyState, ErrorState, Loading } from '@/components/states'
import { NAMES, WAKE, hearing, span, standing, type BoardAction, type BoardJob, type BoardView, type Side } from '@/shared/board'

const AREA =
  'w-full rounded-lg border border-input bg-transparent px-2.5 py-1.5 text-sm outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 dark:bg-input/30'

type Act = (a: BoardAction) => Promise<boolean>
/** Something he clicked is under way: every button of the board waits for it. */
const Busy = createContext(false)

function useBoard() {
  const [view, setView] = useState<BoardView>()
  const [broken, setBroken] = useState<string>()
  const [said, setSaid] = useState<{ ok: boolean; text: string }>()
  const load = useCallback(async () => {
    try {
      const r = await fetch('/__board')
      if (!r.ok) throw new Error(`the visualizer's server answered ${r.status}`)
      setView((await r.json()) as BoardView)
      setBroken(undefined)
    } catch (e) {
      setBroken(e instanceof Error ? e.message : String(e))
    }
  }, [])
  useEffect(() => {
    void load()
    const t = setInterval(() => document.visibilityState === 'visible' && void load(), 3000)
    return () => clearInterval(t)
  }, [load])
  const [busy, setBusy] = useState(false)
  // A second click comes before the buttons are drawn anew, so a ref holds it back, not the state. It holds on for
  // a moment after the list is drawn anew: the list has moved, and a double click would hit the next job's button.
  const under = useRef(false)
  const act: Act = async (a) => {
    if (under.current) return false
    under.current = true
    setBusy(true)
    try {
      const r = await fetch('/__board', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(a) })
      const b = (await r.json()) as { ok: boolean; text: string }
      setSaid(b)
      await load()
      return b.ok
    } catch (e) {
      setSaid({ ok: false, text: e instanceof Error ? e.message : String(e) })
      return false
    } finally {
      setTimeout(() => {
        under.current = false
        setBusy(false)
      }, 700)
    }
  }
  return { view, broken, said, clear: () => setSaid(undefined), act, busy }
}

function Hearing({ side, view }: { side: Side; view: BoardView }) {
  const h = hearing(side, view.listeners[side], view.at)
  return (
    <div className="min-w-0 text-sm">
      <div className="flex items-center gap-2">
        <span className={cn('size-2 shrink-0 rounded-full', h.ok ? 'bg-raw' : 'bg-destructive')} />
        {h.text}
      </div>
      {!h.ok && <div className="pl-4 text-muted-foreground">{WAKE[side]}</div>}
    </div>
  )
}

const ICON = { waiting: Clock, running: LoaderCircle, stuck: TriangleAlert, done: CircleCheck, closed: X }
function StateIcon({ j }: { j: BoardJob }) {
  const Icon = j.to === 'author' && j.state === 'waiting' ? CircleHelp : j.failed ? TriangleAlert : ICON[j.state]
  const bad = j.state === 'stuck' || j.failed
  return <Icon className={cn('mt-0.5 size-4 shrink-0', bad ? 'text-destructive' : j.state === 'done' ? 'text-raw' : j.state === 'running' ? 'text-hl motion-safe:animate-spin' : 'text-muted-foreground')} />
}

function Fact({ name, children }: { name: string; children: ReactNode }) {
  return (
    <div className="flex gap-2">
      <dt className="w-24 shrink-0 text-muted-foreground">{name}</dt>
      <dd className="min-w-0 break-words">{children}</dd>
    </div>
  )
}

function Job({ j, now, act, startOpen }: { j: BoardJob; now: string; act: Act; startOpen?: boolean }) {
  const [open, setOpen] = useState(Boolean(startOpen))
  const [answer, setAnswer] = useState('')
  const busy = useContext(Busy)
  const question = j.to === 'author' && j.state === 'waiting'
  return (
    <li className="px-3 py-2">
      <button type="button" className="flex w-full items-start gap-2 rounded text-left outline-none focus-visible:ring-3 focus-visible:ring-ring/50" onClick={() => setOpen(!open)} aria-expanded={open}>
        <StateIcon j={j} />
        <span className="min-w-0 flex-1">
          <span className="font-medium break-words">{j.title}</span>
          <span className="block text-sm text-muted-foreground">{standing(j, now)}</span>
        </span>
        <span className="shrink-0 text-xs text-muted-foreground">
          {j.id} · {NAMES[j.from]} → {NAMES[j.to]}
        </span>
        <ChevronRight className={cn('mt-0.5 size-4 shrink-0 text-muted-foreground transition-transform', open && 'rotate-90')} />
      </button>
      {open && (
        <div className="mt-2 space-y-3 pl-6 text-sm">
          {j.text && <p className="max-w-prose break-words whitespace-pre-wrap">{j.text}</p>}
          {question && (
            <form
              className="max-w-prose space-y-2"
              onSubmit={(e) => {
                e.preventDefault()
                void act({ do: 'answer', id: j.id, text: answer })
              }}
            >
              <textarea className={cn(AREA, 'min-h-16')} value={answer} onChange={(e) => setAnswer(e.target.value)} maxLength={8000} placeholder="Your answer" aria-label={`Your answer to ${j.id}`} />
              <div className="flex gap-2">
                <Button type="submit" size="sm" disabled={busy || !answer.trim()}>
                  <Send /> Answer
                </Button>
                <Button type="button" size="sm" variant="outline" disabled={busy} onClick={() => void act({ do: 'close', id: j.id })} title="Takes it off the board; whoever asked is told that you leave it open">
                  Dismiss
                </Button>
              </div>
            </form>
          )}
          {j.report && (
            <div className="max-w-prose rounded-md border bg-card/50 p-3">
              <div className="mb-1 font-medium">{j.to === 'author' ? 'Answer' : 'Report'}</div>
              <p className="break-words whitespace-pre-wrap">{j.report}</p>
            </div>
          )}
          <dl className="space-y-0.5">
            {j.because && <Fact name="Comes from">{j.because}</Fact>}
            {j.from !== 'author' && (j.item || j.word) && <Fact name="Serves">{j.item ?? `your words: “${j.word}”`}</Fact>}
            {j.files.length > 0 && <Fact name="Files">{j.files.join(', ')}</Fact>}
            {j.needs.length > 0 && <Fact name="Opens">{j.needs.map((n) => n[0].toUpperCase() + n.slice(1)).join(', ')}</Fact>}
            {j.since && j.ended && j.state === 'done' && j.to !== 'author' && <Fact name="Took">{span(j.since, j.ended)}</Fact>}
            {j.ran && (
              <Fact name="Ran on">
                {j.ran.models.join(', ')}, {j.ran.tokens.toLocaleString()} tokens
              </Fact>
            )}
          </dl>
          {j.state === 'stuck' && <p className="max-w-prose text-muted-foreground">Its chat may still be running; you can stop it in its own window. Then post the job again or close it.</p>}
          {(j.state !== 'done' || j.failed) && !question && (
            <div className="flex gap-2">
              {(j.state === 'stuck' || j.state === 'closed' || j.failed) && (
                <Button size="sm" variant="outline" disabled={busy} onClick={() => void act({ do: 'again', id: j.id })}>
                  Post again
                </Button>
              )}
              {j.state !== 'closed' && j.state !== 'done' && (
                <Button size="sm" variant="outline" disabled={busy} onClick={() => void act({ do: 'close', id: j.id })} title={j.state === 'running' ? 'Takes it off the board; a chat that is at work goes on until you stop it' : 'Takes it off the board'}>
                  Close job
                </Button>
              )}
            </div>
          )}
        </div>
      )}
    </li>
  )
}

function List({ title, jobs, now, act, startOpen }: { title: string; jobs: BoardJob[]; now: string; act: Act; startOpen?: boolean }) {
  if (!jobs.length) return null
  return (
    <section>
      <h2 className="mb-2 font-heading text-lg font-medium">{title}</h2>
      <ul className="divide-y rounded-lg border">
        {jobs.map((j) => (
          <Job key={j.id} j={j} now={now} act={act} startOpen={startOpen} />
        ))}
      </ul>
    </section>
  )
}

function Post({ act }: { act: Act }) {
  const [to, setTo] = useState<Side>('claude')
  const [title, setTitle] = useState('')
  const [text, setText] = useState('')
  const [needs, setNeeds] = useState<string[]>([])
  const busy = useContext(Busy)
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (await act({ do: 'post', to, title, text, needs })) {
      setTitle('')
      setText('')
      setNeeds([])
    }
  }
  return (
    <form onSubmit={(e) => void submit(e)} className="space-y-3 rounded-lg border bg-card/50 p-3">
      <h2 className="font-heading text-lg font-medium">Post a job</h2>
      <div className="flex gap-2" role="group" aria-label="Who does it">
        {(['claude', 'antigravity'] as const).map((s) => (
          <Button key={s} type="button" size="sm" variant={to === s ? 'default' : 'outline'} aria-pressed={to === s} onClick={() => setTo(s)}>
            {NAMES[s]}
          </Button>
        ))}
      </div>
      <Input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={100} placeholder="What you want, in a few words" aria-label="What you want" />
      <textarea className={cn(AREA, 'min-h-24')} value={text} onChange={(e) => setText(e.target.value)} maxLength={8000} placeholder="Anything more they should know" aria-label="Details" />
      {to === 'antigravity' && (
        <div className="space-y-1 text-sm">
          <div className="text-muted-foreground">Does it work in one of these? Then it starts once that program is closed.</div>
          {(['blockbench', 'cascadeur'] as const).map((n) => (
            <label key={n} className="mr-4 inline-flex items-center gap-1.5">
              <input type="checkbox" className="accent-primary" checked={needs.includes(n)} onChange={(e) => setNeeds(e.target.checked ? [...needs, n] : needs.filter((x) => x !== n))} />
              {n[0].toUpperCase() + n.slice(1)}
            </label>
          ))}
        </div>
      )}
      <Button type="submit" size="sm" disabled={busy || !title.trim()}>
        <Send /> Post job
      </Button>
    </form>
  )
}

export function BoardTab() {
  const { view, broken, said, clear, act, busy } = useBoard()
  if (!view) return broken ? <div className="p-4"><ErrorState title="The board cannot be read" message={`${broken}\nIt needs the visualizer started with npm run dev.`} /></div> : <div className="p-4"><Loading>Reading the board…</Loading></div>
  const needsYou = view.open.filter((j) => j.to === 'author' || j.state === 'stuck')
  const going = view.open.filter((j) => !needsYou.includes(j))
  return (
    <Busy value={busy}>
    <div className="h-full overflow-auto">
      <div className="mx-auto grid max-w-6xl gap-6 p-4 lg:grid-cols-[minmax(0,1fr)_20rem]">
        <div className="min-w-0 space-y-6">
          {broken && <ErrorState title="The board cannot be read just now; this is what it was" message={broken} />}
          {said && (
            <div role="status" className={cn('flex items-start gap-2 rounded-md border p-2 text-sm', said.ok ? 'bg-card/50' : 'border-destructive/40 bg-destructive/10')}>
              <span className="min-w-0 flex-1 break-words">{said.text}</span>
              <Button size="icon-xs" variant="ghost" onClick={clear} title="Dismiss">
                <X />
              </Button>
            </div>
          )}
          {view.paused && (
            <div className="flex flex-wrap items-center gap-2 rounded-md border border-hl/50 bg-hl/10 p-3 text-sm">
              <CirclePause className="size-4 text-hl" />
              <span className="min-w-0 flex-1">
                Paused {span(view.paused.at, view.at)} ago{view.paused.by === 'watcher' ? ' by the board itself' : ''}
                {view.paused.why && `: ${view.paused.why}`}. Nothing new starts; chats at work go on.
              </span>
              <Button size="sm" disabled={busy} onClick={() => void act({ do: 'resume' })}>
                <CirclePlay /> Resume
              </Button>
            </div>
          )}
          <List title="Needs you" jobs={needsYou} now={view.at} act={act} startOpen />
          <List title="Under way" jobs={going} now={view.at} act={act} />
          {view.open.length === 0 && (
            <section className="rounded-lg border p-6">
              <EmptyState title="No open jobs">Post one here, or say “put on the board for Neon: …” in any chat.</EmptyState>
            </section>
          )}
          <List title="Finished" jobs={view.past} now={view.at} act={act} />
        </div>
        <aside className="space-y-4">
          <section className="space-y-3 rounded-lg border bg-card/50 p-3">
            <Hearing side="claude" view={view} />
            <Hearing side="antigravity" view={view} />
            <div className="flex items-center gap-2">
              {!view.paused && (
                <Button size="sm" variant="outline" disabled={busy} onClick={() => void act({ do: 'pause' })} title="Nothing new starts on either side until you resume">
                  <CirclePause /> Pause the board
                </Button>
              )}
              {view.chatsToday > 0 && (
                <Badge variant="outline" title={`Chats the board started in Antigravity today. It stops at ${view.chatsADay}, in case something runs away.`}>
                  {view.chatsToday} {view.chatsToday === 1 ? 'chat' : 'chats'} today
                </Badge>
              )}
            </div>
          </section>
          <Post act={act} />
        </aside>
      </div>
    </div>
    </Busy>
  )
}
