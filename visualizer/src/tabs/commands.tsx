// The Commands tab (B-201): every command the pack has built for itself, searchable, with a copy button.
// The data is visualizer/commands.json, the same file COMMANDS.md at the repository's root is written from
// (tools/commands.js, whose --check compares it with the code), so the tab and the file cannot differ.
import { useMemo } from 'react'
import { useNavigate, useSearch } from '@tanstack/react-router'
import { Check, Copy } from 'lucide-react'
import { useState } from 'react'
import { cn } from '@/lib/utils'
import { copyToClipboard } from '@/lib/jump'
import { Input } from '@/components/ui/input'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { EmptyState } from '@/components/states'
import source from '../../commands.json'
import type { CommandsSearch } from '@/router'

interface Command {
  cmd: string
  does: string
  side: 'server' | 'client'
  op: 0 | 2 | 4
  use: string
  switch?: string
  example?: string
  also?: string[]
}
interface Group {
  id: string
  title: string
  blurb: string
  commands: Command[]
}
interface Source {
  switches: { id: string; name: string; how: string; gates: string }[]
  aliases?: Record<string, string>
  groups: Group[]
}
const DATA = source as unknown as Source

/** Backtick spans in the source's prose, drawn as code. */
function Prose({ text }: { text: string }) {
  return (
    <>
      {text.split('`').map((part, i) =>
        i % 2 ? (
          <code key={i} className="rounded bg-muted px-1 py-px font-mono text-[0.85em]">
            {part}
          </code>
        ) : (
          <span key={i}>{part}</span>
        ),
      )}
    </>
  )
}

function CopyButton({ text, title }: { text: string; title: string }) {
  const [done, setDone] = useState(false)
  return (
    <Button
      variant="ghost"
      size="icon-xs"
      title={title}
      onClick={() => {
        copyToClipboard(text)
        setDone(true)
        setTimeout(() => setDone(false), 1200)
      }}
    >
      {done ? <Check /> : <Copy />}
    </Button>
  )
}

function Needs({ c }: { c: Command }) {
  return (
    <div className="flex flex-wrap gap-1">
      {c.side === 'client' && <Badge variant="outline" title="Runs in your own game">client</Badge>}
      {c.switch && (
        <Badge variant="secondary" className="bg-fluid/15 text-fluid" title={`Exists only when the ${c.switch} test switch is on at launch`}>
          test switch: {c.switch}
        </Badge>
      )}
      {c.op === 0 ? (
        <Badge variant="outline" title="Anyone may run it">anyone</Badge>
      ) : (
        <Badge variant="secondary" title={c.op === 2 ? 'Operator: cheats on in single player' : 'Owner or console only'}>
          op {c.op}
        </Badge>
      )}
    </div>
  )
}

function useCommandsSearch() {
  const search = useSearch({ from: '/commands' }) as CommandsSearch
  const navigate = useNavigate({ from: '/commands' })
  const set = (patch: Partial<CommandsSearch>) => navigate({ search: (prev: CommandsSearch) => ({ ...prev, ...patch }), replace: true })
  return [search, set] as const
}

export function CommandsTab() {
  const [search, set] = useCommandsSearch()
  const q = (search.q ?? '').trim().toLowerCase()
  const terms = q.split(/\s+/).filter(Boolean)
  const open = !!search.open
  const noSwitch = !!search.noswitch

  const groups = useMemo(
    () =>
      DATA.groups
        .map((g) => ({
          ...g,
          commands: g.commands.filter((c) => {
            if (open && c.op !== 0) return false
            if (noSwitch && c.switch) return false
            const hay = `${c.cmd} ${c.does} ${c.example ?? ''} ${c.switch ?? ''} ${c.side}`.toLowerCase()
            return terms.every((t) => hay.includes(t))
          }),
        }))
        .filter((g) => g.commands.length > 0),
    [q, open, noSwitch], // eslint-disable-line react-hooks/exhaustive-deps
  )
  const shown = groups.reduce((n, g) => n + g.commands.length, 0)
  const total = DATA.groups.reduce((n, g) => n + g.commands.length, 0)

  return (
    <div className="flex h-full flex-col">
      <div className="flex flex-wrap items-center gap-2 border-b px-4 py-2">
        <Input
          data-search
          value={search.q ?? ''}
          onChange={(e) => set({ q: e.target.value || undefined })}
          placeholder="Search commands: carve, qualia, calibrate…"
          className="w-80"
        />
        <Button variant={open ? 'default' : 'outline'} size="sm" onClick={() => set({ open: open ? undefined : true })} title="Only commands that need no operator rights">
          No rights needed
        </Button>
        <Button variant={noSwitch ? 'default' : 'outline'} size="sm" onClick={() => set({ noswitch: noSwitch ? undefined : true })} title="Hide the commands that exist only with a test switch on">
          Hide test-switch ones
        </Button>
        <span className="ml-auto text-xs text-muted-foreground">
          {shown} of {total} command lines · the same list as COMMANDS.md
        </span>
      </div>
      <div className="min-h-0 flex-1 overflow-auto p-4">
        <div className="mx-auto max-w-6xl space-y-8">
          {!q && !open && !noSwitch && (
            <section className="rounded-lg border bg-card/50 p-3 text-sm">
              <h2 className="mb-1 font-heading text-base font-medium">Test switches</h2>
              <p className="mb-2 text-muted-foreground">
                A <em>test switch</em> command exists only when its switch is on at launch. <b>client</b> commands run in your own game; the server ones need the rights shown.
              </p>
              <ul className="space-y-0.5">
                {DATA.switches.map((s) => (
                  <li key={s.id}>
                    <b>{s.name}</b>: <Prose text={s.how} /> <span className="text-muted-foreground">Gates <Prose text={s.gates} />.</span>
                  </li>
                ))}
              </ul>
            </section>
          )}
          {!q && !open && !noSwitch && DATA.aliases && (
            <section className="rounded-lg border bg-card/50 p-3 text-sm">
              <h2 className="mb-1 font-heading text-base font-medium">Old names</h2>
              <p className="mb-2 text-muted-foreground">These changed (B-201, B-206). Each old name still answers for one release and only says the new one.</p>
              <ul className="grid grid-cols-1 gap-x-6 gap-y-0.5 sm:grid-cols-2">
                {Object.entries(DATA.aliases).map(([o, n]) => (
                  <li key={o}>
                    <code className="font-mono text-[0.85em] text-muted-foreground">/{o}</code> → <code className="font-mono text-[0.85em]">/{n}</code>
                  </li>
                ))}
              </ul>
            </section>
          )}
          {groups.length === 0 && <EmptyState title="No command matches.">Try a shorter word, or clear the filters.</EmptyState>}
          {groups.map((g) => (
            <section key={g.id} id={g.id}>
              <h2 className="font-heading text-lg font-medium">{g.title}</h2>
              <p className="mb-2 text-sm text-muted-foreground">
                <Prose text={g.blurb} />
              </p>
              <div className="divide-y rounded-lg border">
                {g.commands.map((c) => (
                  <div key={c.cmd} className={cn('grid grid-cols-[minmax(0,2fr)_minmax(0,3fr)_auto] items-start gap-3 px-3 py-2 text-sm', c.use === 'leftover' && 'opacity-70')}>
                    <div className="flex min-w-0 items-start gap-1">
                      <code className="min-w-0 font-mono text-[0.85em] break-words">{c.cmd}</code>
                      <CopyButton text={c.example ?? c.cmd} title={c.example ? 'Copy the example' : 'Copy the command'} />
                    </div>
                    <div className="min-w-0">
                      <Prose text={c.does} />
                      {c.example && <div className="mt-0.5 font-mono text-xs break-words text-muted-foreground">e.g. {c.example}</div>}
                    </div>
                    <Needs c={c} />
                  </div>
                ))}
              </div>
            </section>
          ))}
        </div>
      </div>
    </div>
  )
}
