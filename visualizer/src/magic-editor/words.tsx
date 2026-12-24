// What parts do, to read: a spell's tree as nested lines, a face's numbers with
// their working. Names come from the language file; numbers are Cantrip's own
// rule (bench.ts).
import type { ReactNode } from 'react'
import { isObject, type Json, type JsonObject } from '@/components/editor/pointer'
import { keyWords } from '@/components/editor/form'
import { cn } from '@/lib/utils'
import type { FaceOutcome, Part, StatLine } from './bench'
import { full, short, type Kind } from './data'
import { statWords, useKnown } from './store'
import { listsOf } from './tree'

/** A file by its name, with its ID on hover; the ID where it has no name. */
export function Named({ kind, id, className }: { kind: Kind; id: string; className?: string }) {
  const name = useKnown().names.get(`${kind} ${full(id)}`)
  return (
    <span className={cn(!name && 'font-mono text-[0.92em]', className)} title={full(id)}>
      {name ?? short(id)}
    </span>
  )
}

const KINDS_BY_KEY: Record<string, Kind> = { element: 'element', status: 'status', spell: 'spell' }

function Setting({ name, value }: { name: string; value: Json }) {
  const said: ReactNode =
    typeof value === 'string' && KINDS_BY_KEY[name] ? <Named kind={KINDS_BY_KEY[name]} id={value} /> : typeof value === 'boolean' ? (value ? 'yes' : 'no') : typeof value === 'object' ? <code className="font-mono text-xs">{JSON.stringify(value)}</code> : typeof value === 'string' ? short(value).replaceAll('_', ' ') : String(value)
  return (
    <span className="whitespace-nowrap">
      <span className="text-muted-foreground">{name.replaceAll('_', ' ')}</span> {said}
    </span>
  )
}

/** A piece and all it sets off, a line each. */
export function PieceWords({ call }: { call: Json | undefined }) {
  if (!isObject(call) || typeof call.piece !== 'string') return <span className="text-muted-foreground">No piece yet.</span>
  const lists = listsOf(call)
  const settings = Object.entries(call).filter(([k]) => k !== 'piece' && !lists.some(([l]) => l === k))
  return (
    <div>
      <p className="flex flex-wrap gap-x-3">
        <span className="font-medium">{keyWords(short(call.piece))}</span>
        {settings.map(([k, v]) => (
          <Setting key={k} name={k} value={v} />
        ))}
      </p>
      {lists.map(([list, kids]) => (
        <div key={list} className="mt-0.5 border-l pl-3">
          <span className="text-xs text-muted-foreground">{list.replaceAll('_', ' ')}</span>
          {kids.map((k, i) => (
            <PieceWords key={i} call={k} />
          ))}
        </div>
      ))}
    </div>
  )
}

export const signed = (n: number, unit = ''): string => `${n < 0 ? '−' : '+'}${Math.abs(n)}${unit}`
const partWords = (p: Part): string => (p.rule ? 'a rule, worked out in play' : [p.percent !== 0 && signed(p.percent, '%'), p.flat !== 0 && signed(p.flat)].filter(Boolean).join(' '))

/** "6, glyph −40%, wood +50%, never below 1" */
export function working(l: StatLine): string {
  const parts = l.parts.filter((p) => p.rule || p.percent !== 0 || p.flat !== 0).map((p) => `${p.from} ${partWords(p)}`)
  const base = l.baseFrom === 'glyph' ? `${l.base} from the glyph` : l.baseFrom === 'default' ? `${l.base} (Cantrip’s own)` : String(l.base)
  return [base, ...parts, l.floored && `never below ${l.value}`].filter(Boolean).join(', ')
}

/** Every stat of a face, beside another's where one is given. */
export function Stats({ face, before }: { face: FaceOutcome; before?: FaceOutcome }) {
  const { state } = useKnown()
  const lines = face.stats.filter((l) => l.baseFrom !== 'default' || l.parts.length > 0 || before)
  const how = (l: StatLine) => (l.parts.length > 0 || l.floored || l.baseFrom !== 'spell' ? working(l) : '')
  const any = lines.some(how)
  return (
    <table className="w-full text-sm">
      <thead className="text-left text-xs text-muted-foreground">
        <tr>
          <th className="py-1 pr-3 font-normal">Stat</th>
          {before && <th className="py-1 pr-3 text-right font-normal">Without</th>}
          <th className="py-1 pr-3 text-right font-normal">{before ? 'With' : 'Comes to'}</th>
          {any && <th className="py-1 font-normal">How</th>}
        </tr>
      </thead>
      <tbody>
        {lines.map((l) => {
          const was = before?.stats.find((b) => b.stat === l.stat)?.value
          return (
            <tr key={l.stat} className="border-t align-baseline">
              <td className="py-1 pr-3" title={l.stat}>
                {keyWords(statWords(state, l.stat))}
              </td>
              {before && <td className="py-1 pr-3 text-right text-muted-foreground tabular-nums">{was ?? 'none'}</td>}
              <td className={cn('py-1 pr-3 text-right font-medium tabular-nums', before && was !== l.value && 'text-hl')}>
                {l.value}
                {l.parts.some((p) => p.rule) && '…'}
              </td>
              {any && <td className="py-1 text-xs text-muted-foreground">{how(l)}</td>}
            </tr>
          )
        })}
      </tbody>
    </table>
  )
}

/** A bonus in words: "+50% damage to Sorcery spells". */
export function BonusWords({ bonus }: { bonus: JsonObject }) {
  const { state } = useKnown()
  const amount = [bonus.percent, bonus.flat].map((v, i) => (v === undefined ? false : typeof v === 'number' ? signed(v, i === 0 ? '%' : '') : 'a rule’s')).filter(Boolean)
  return (
    <>
      {amount.join(' ')} {statWords(state, String(bonus.stat ?? '?'))}{' '}
      {bonus.scope === 'tag' && typeof bonus.tag === 'string' ? (
        <>
          to every <Named kind="tag" id={bonus.tag} /> spell
        </>
      ) : (
        'to every spell'
      )}
    </>
  )
}
