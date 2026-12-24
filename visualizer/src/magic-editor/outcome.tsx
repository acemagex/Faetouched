// Beside the open file: what it comes to with the rest as it stands now, and
// which other files name it.
import { ArrowRight } from 'lucide-react'
import { ChoiceInput } from '@/components/editor/controls'
import { isObject, type Json, type JsonObject } from '@/components/editor/pointer'
import { cn } from '@/lib/utils'
import { FACES, outcomeOf, type FaceOutcome } from './bench'
import { compareIds, EDITED, kindWord, type Kind } from './data'
import { uidOf } from './drafts'
import { keyOf } from './rules'
import { statWords, useKnown, type Known } from './store'
import { BonusWords, Named, PieceWords, Stats } from './words'

const label = (known: Known, kind: Kind, id: string): string => {
  const name = known.names.get(`${kind} ${id}`)
  return name ? `${name} (${id.replace(/^faetouched:/, '')})` : id
}
/** Every file of a kind to choose from, by its name. */
export const choicesOf = (known: Known, kind: Kind, only?: (file: JsonObject) => boolean) =>
  [...(known.world.files.get(kind) ?? [])]
    .filter(([, f]) => isObject(f) && (!only || only(f)))
    .toSorted(([a], [b]) => compareIds(a, b))
    .map(([id]) => ({ value: id, label: label(known, kind, id) }))

/** One face of a staff that has nothing else. */
const face = (known: Known, spell: string, glyph?: string, parts: { frame?: string; wood?: string } = {}): FaceOutcome =>
  outcomeOf(known.world, known.reading, { ...parts, faces: Array.from({ length: FACES }, (_, i) => (i === 0 ? { spell, ...(glyph && { glyph }) } : {})) }).faces[0]!

export interface OutcomeProps {
  kind: Kind
  id: string
  value: Json
  onOpen(uid: string): void
  onNewPair(spell: string, glyph: string): void
}

export function Outcome({ kind, id, value, onOpen, onNewPair }: OutcomeProps) {
  const known = useKnown()
  const refused = (known.reading.get(keyOf(kind, id))?.problems.length ?? 0) > 0
  const file: JsonObject = isObject(value) ? value : {}
  return (
    <div className="space-y-5 text-sm">
      {refused ? (
        <p className="text-muted-foreground">Cantrip would refuse this file as it is now, so it comes to nothing yet.</p>
      ) : (
        <>
          {kind === 'spell' && <SpellOutcome known={known} id={id} file={file} onOpen={onOpen} onNewPair={onNewPair} />}
          {kind === 'pair' && <PairOutcome known={known} file={file} />}
          {kind === 'glyph' && <GlyphOutcome known={known} id={id} onOpen={onOpen} onNewPair={onNewPair} />}
          {(kind === 'frame' || kind === 'wood') && <PartOutcome known={known} kind={kind} id={id} file={file} />}
          {kind === 'curio_source' && (
            <Block title="What it makes">
              <PieceList calls={effectOf(known, file)} />
              <p className="mt-1 text-muted-foreground">A curio result worn beside it adds its own pieces. With none, it makes nothing.</p>
            </Block>
          )}
          {kind === 'enchantment' && (
            <Block title="When its bearer breaks an enemy">
              <PieceList calls={file.break_effect} />
            </Block>
          )}
        </>
      )}
      <NamedBy known={known} kind={kind} id={id} onOpen={onOpen} pairsAbove={!refused && (kind === 'spell' || kind === 'glyph')} />
    </div>
  )
}

export function Block({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section>
      <h3 className="mb-1 font-heading text-base font-semibold">{title}</h3>
      {children}
    </section>
  )
}

export const PieceList = ({ calls }: { calls: Json | undefined }) => (
  <div className="space-y-1">
    {(Array.isArray(calls) ? calls : calls === undefined ? [] : [calls]).map((c, i) => (
      <PieceWords key={i} call={c} />
    ))}
  </div>
)

export const HELD = { windup: 'Held until it goes off.', stream: 'Held, and it casts at every pulse.' }

function SpellOutcome({ known, id, file, onOpen, onNewPair }: { known: Known; id: string; file: JsonObject } & Pick<OutcomeProps, 'onOpen' | 'onNewPair'>) {
  const alone = face(known, id)
  const pairs = pairsOf(known, (p) => p.spell === id)
  return (
    <>
      <Block title="Alone, with no glyph">
        <PieceWords call={file.cast} />
        {alone.held && <p className="mt-1 text-muted-foreground">{HELD[alone.held]}</p>}
        <div className="mt-2">
          <Stats face={alone} />
        </div>
      </Block>
      <Block title="With a glyph">
        <ul className="space-y-0.5">
          {pairs.map(([pid, p]) => (
            <li key={pid}>
              <Go onClick={() => onOpen(uidOf('pair', pid))}>
                <Named kind="glyph" id={String(p.glyph)} />
              </Go>
            </li>
          ))}
        </ul>
        {pairs.length === 0 && <p className="text-muted-foreground">Every glyph sleeps on this spell: no pair names it.</p>}
        <NewPair choices={choicesOf(known, 'glyph').filter((c) => !pairs.some(([, p]) => p.glyph === c.value))} what="glyph" onPick={(glyph) => onNewPair(id, glyph)} />
      </Block>
    </>
  )
}

const pairsOf = (known: Known, only: (pair: JsonObject) => boolean): [string, JsonObject][] =>
  [...(known.world.files.get('pair') ?? [])].flatMap(([id, p]) => (isObject(p) && only(p) ? [[id, p] as [string, JsonObject]] : [])).toSorted(([a], [b]) => compareIds(a, b))

function PairOutcome({ known, file }: { known: Known; file: JsonObject }) {
  const spell = String(file.spell)
  const alone = face(known, spell)
  const both = face(known, spell, String(file.glyph))
  const added = both.tags.filter((t) => !alone.tags.includes(t))
  return (
    <Block title="The spell with and without it">
      <PieceWords call={both.cast} />
      {added.length > 0 && (
        <p className="mt-1 text-muted-foreground">
          It is now also:{' '}
          {added.map((t, i) => (
            <span key={t}>
              {i > 0 && ', '}
              <Named kind="tag" id={t} />
            </span>
          ))}
        </p>
      )}
      {both.triggers.map((t, i) => (
        <div key={i} className="mt-1">
          <span className="text-muted-foreground">{isObject(t) ? `on ${String(t.on).replace('cantrip:', '').replaceAll('_', ' ')}` : ''}</span>
          <PieceList calls={isObject(t) ? t.do : undefined} />
        </div>
      ))}
      <div className="mt-2">
        <Stats face={both} before={alone} />
      </div>
    </Block>
  )
}

function GlyphOutcome({ known, id, onOpen, onNewPair }: { known: Known; id: string } & Pick<OutcomeProps, 'onOpen' | 'onNewPair'>) {
  const pairs = pairsOf(known, (p) => p.glyph === id)
  return (
    <Block title="What it does, spell by spell">
      <ul className="space-y-0.5">
        {pairs.map(([pid, p]) => (
          <li key={pid}>
            <Go onClick={() => onOpen(uidOf('pair', pid))}>
              <Named kind="spell" id={String(p.spell)} />
            </Go>
          </li>
        ))}
      </ul>
      <p className="mt-1 text-muted-foreground">On every other spell it sleeps.</p>
      <NewPair choices={choicesOf(known, 'spell').filter((c) => !pairs.some(([, p]) => p.spell === c.value))} what="spell" onPick={(spell) => onNewPair(spell, id)} />
    </Block>
  )
}

/** Which spells a frame's or a wood's bonuses reach, and what they come to. */
function PartOutcome({ known, kind, id, file }: { known: Known; kind: 'frame' | 'wood'; id: string; file: JsonObject }) {
  const bonuses = (Array.isArray(file.bonuses) ? file.bonuses : []).filter(isObject)
  const spells = [...(known.world.files.get('spell')?.keys() ?? [])].toSorted(compareIds)
  const rows = spells.flatMap((spell) => {
    const [without, withIt] = [face(known, spell), face(known, spell, undefined, { [kind]: id })]
    const changed = withIt.stats.flatMap((l) => {
      const was = without.stats.find((b) => b.stat === l.stat)?.value
      return l.parts.length > 0 ? [{ stat: l.stat, was, is: l.value }] : []
    })
    return changed.length > 0 ? [{ spell, changed }] : []
  })
  return (
    <Block title="What it helps">
      <ul className="list-inside list-disc">
        {bonuses.map((b, i) => (
          <li key={i}>
            <BonusWords bonus={b} />
          </li>
        ))}
      </ul>
      {bonuses.length === 0 && <p className="text-muted-foreground">It has no bonus.</p>}
      {bonuses.length > 0 && (
        <table className="mt-2 w-full">
          <thead className="text-left text-xs text-muted-foreground">
            <tr>
              <th className="py-1 pr-3 font-normal">Spell, with no glyph</th>
              <th className="py-1 font-normal">Changes</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((r) => (
              <tr key={r.spell} className="border-t align-baseline">
                <td className="py-1 pr-3">
                  <Named kind="spell" id={r.spell} />
                </td>
                <td className="py-1">
                  {r.changed.map((c) => (
                    <span key={c.stat} className="mr-3 inline-block whitespace-nowrap tabular-nums">
                      <span className="text-muted-foreground">{statWords(known.state, c.stat)}</span> {c.was} <ArrowRight className="inline size-3 text-muted-foreground" aria-label="to" /> <span className="font-medium">{c.is}</span>
                    </span>
                  ))}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {bonuses.length > 0 && rows.length === 0 && <p className="mt-1 text-muted-foreground">No spell there is now has what these bonuses ask for.</p>}
    </Block>
  )
}

function NewPair({ choices, what, onPick }: { choices: { value: string; label: string }[]; what: string; onPick(id: string): void }) {
  if (choices.length === 0) return null
  return <ChoiceInput aria-label={`Design a pair with another ${what}`} className="mt-2 h-7 w-auto max-w-full text-xs" value={undefined} placeholder={`Design it with another ${what}…`} choices={choices} onChange={(v) => typeof v === 'string' && onPick(v)} />
}

/** A link inside the page. */
export function Go({ onClick, className, children }: { onClick(): void; className?: string; children: React.ReactNode }) {
  return (
    <button type="button" onClick={onClick} className={cn('rounded text-left underline decoration-foreground/30 underline-offset-3 outline-none hover:decoration-foreground focus-visible:ring-3 focus-visible:ring-ring/50', className)}>
      {children}
    </button>
  )
}

/** The files that name this one: what a change here reaches, and what stands in the way of taking it out. */
function NamedBy({ known, kind, id, onOpen, pairsAbove }: { known: Known; kind: Kind; id: string; onOpen(uid: string): void; pairsAbove: boolean }) {
  const above = (key: string) => pairsAbove && key.startsWith('pair ')
  const by = [...known.reading].filter(([key, v]) => key !== keyOf(kind, id) && !above(key) && v.refs.some((r) => r.kind === kind && r.id === id)).map(([key]) => key.split(' ') as [Kind, string])
  return (
    <Block title="Named by">
      {by.length === 0 && <p className="text-muted-foreground">{pairsAbove ? 'No file beside the pairs above.' : 'No other file.'}</p>}
      <ul className="space-y-0.5">
        {by.slice(0, 40).map(([k, i]) => (
          <li key={`${k} ${i}`}>
            <span className="text-muted-foreground">{kindWord(k)}</span>{' '}
            {EDITED[k] ? (
              <Go onClick={() => onOpen(uidOf(k, i))}>
                <Named kind={k} id={i} />
              </Go>
            ) : (
              <Named kind={k} id={i} />
            )}
          </li>
        ))}
      </ul>
      {by.length > 40 && <p className="text-muted-foreground">and {by.length - 40} more.</p>}
    </Block>
  )
}


/** The named effect's delivery with the source's own settings over it. */
function effectOf(known: Known, source: JsonObject): Json | undefined {
  const effect = known.world.files.get('named_effect')?.get(String(source.effect))
  const deliver = isObject(effect) ? effect.deliver : undefined
  return isObject(deliver) ? { ...deliver, ...(isObject(source.settings) ? source.settings : {}) } : undefined
}
