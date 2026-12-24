// The staff bench: a staff put together from the parts there are, drafts among
// them, and what Cantrip makes of it.
import { useState } from 'react'
import { Check, Copy, Eraser, FolderOpen, Trash2 } from 'lucide-react'
import { ChoiceInput, Field, IconButton, TextInput } from '@/components/editor/controls'
import { SaveDialog } from '@/components/editor/compare'
import { isObject } from '@/components/editor/pointer'
import { keyWords } from '@/components/editor/form'
import { Button } from '@/components/ui/button'
import { emptyStaff, outcomeOf, type FaceOutcome, type Outcome, type Staff } from './bench'
import { fileOf, kindWord, short, textsOf, type Kind } from './data'
import { uidOf } from './drafts'
import { Block, choicesOf, Go, HELD, PieceList } from './outcome'
import { CHAT_TAKES, componentOf, giveCommand, makingOf, STAFF_ITEM, staffOf } from './staff'
import { langOf, STAVES_FILE, stavesOf, stavesText, type KeptStaff } from './state'
import { useEditor, useKnown, type Known } from './store'
import { BonusWords, Named, PieceWords, signed, Stats } from './words'

interface BenchProps {
  onOpen(uid: string): void
  onNewPair(spell: string, glyph: string): void
}

const PARTS = ['frame', 'wood', 'enchantment'] as const

export function Bench({ onOpen, onNewPair }: BenchProps) {
  const known = useKnown()
  const { staff } = known.work
  const { edit } = useEditor.getState()
  const set = (next: Staff, what: string) => edit((w) => ({ ...w, staff: next }), what)
  const outcome = outcomeOf(known.world, known.reading, staff)
  const part = (kind: Kind, value: string | undefined, name: string, onChange: (id: string | undefined) => void) => (
    <Field
      path={['staff', name]}
      label={name}
      aside={value && <Go className="text-xs text-muted-foreground" onClick={() => onOpen(uidOf(kind, value))}>open</Go>}
      problems={value && known.reading.get(uidOf(kind, value))?.problems.length !== 0 ? [{ path: [], rule: 'file', message: fileOf(known.world, kind, value) !== undefined ? `Cantrip would refuse this ${kindWord(kind)} as it is now, so it does nothing.` : `There is no ${kindWord(kind)} ${value}.` }] : []}
    >
      {(tied) => <ChoiceInput {...tied} value={value} placeholder="none" choices={choicesOf(known, kind)} onChange={(v) => onChange(typeof v === 'string' ? v : undefined)} />}
    </Field>
  )
  const without = <T extends object>(from: T, key: keyof T): T => Object.fromEntries(Object.entries(from).filter(([k]) => k !== key)) as T
  const empty = PARTS.every((k) => !staff[k]) && staff.faces.every((f) => !f.spell && !f.glyph)
  return (
    <div className="mx-auto max-w-7xl space-y-5 p-4">
      <header>
        <div className="flex flex-wrap items-center gap-3">
          <h2 className="font-heading text-xl font-semibold">Staff bench</h2>
          <Button type="button" size="sm" variant="ghost" className="ml-auto" disabled={empty} onClick={() => set(emptyStaff(), 'Clear the bench')}>
            <Eraser />
            Clear the bench
          </Button>
        </div>
        <p className="mt-0.5 text-sm text-muted-foreground">Put a staff together and see what each face casts, worked out by Cantrip’s own rule. Unsaved drafts count as if they were saved.</p>
      </header>
      <div className="grid gap-4 sm:grid-cols-3">
        {PARTS.map((k) => (
          <div key={k}>{part(k, staff[k], keyWords(k), (id) => set(id ? { ...staff, [k]: id } : without(staff, k), keyWords(k)))}</div>
        ))}
      </div>
      <div className="grid items-start gap-4 lg:grid-cols-2">
        {staff.faces.map((f, i) => {
          const face = (next: Staff['faces'][number], what: string) => set({ ...staff, faces: staff.faces.map((x, n) => (n === i ? next : x)) }, what)
          return (
            <section key={i} aria-label={`Face ${i + 1}`} className="min-w-0 rounded-lg border bg-card/60 p-3">
              <h3 className="font-heading text-base font-semibold">Face {i + 1}</h3>
              <div className="mt-2 grid gap-3 sm:grid-cols-2">
                {part('spell', f.spell, 'Spell', (id) => face(id ? { ...f, spell: id } : without(f, 'spell'), `Spell of face ${i + 1}`))}
                {part('glyph', f.glyph, 'Glyph', (id) => face(id ? { ...f, glyph: id } : without(f, 'glyph'), `Glyph of face ${i + 1}`))}
              </div>
              <Face known={known} face={outcome.faces[i]!} first={staff.faces.findIndex((x) => x.spell === f.spell) + 1} onOpen={onOpen} onNewPair={onNewPair} />
            </section>
          )
        })}
      </div>
      <div className="grid items-start gap-x-8 gap-y-5 text-sm lg:grid-cols-2">
        <Gives known={known} outcome={outcome} />
        <div className="min-w-0 space-y-5">
          <Kept known={known} staff={staff} empty={empty} onTake={(s) => set(s, 'Take a kept staff')} />
          <InTheGame known={known} staff={staff} empty={empty} />
        </div>
      </div>
    </div>
  )
}

function Face({ known, face, first, onOpen, onNewPair }: { known: Known; face: FaceOutcome; first: number } & BenchProps) {
  if (face.state === 'empty') return <p className="mt-3 text-sm text-muted-foreground">{face.glyph ? 'A glyph and no gem: it casts nothing.' : 'Empty.'}</p>
  if (face.state === 'no_file') return null
  if (face.state === 'repeated') return <p className="mt-3 text-sm text-muted-foreground">Face {first} holds this spell already, so this one is left out.</p>
  const key = face.pair && textsOf('pair', face.pair)[0]!.key
  const words = key ? (known.work.drafts.find((d) => d.kind === 'pair' && d.id === face.pair)?.texts[key] ?? langOf(known.state.lang)[key]) : undefined
  return (
    <div className="mt-3 space-y-2 text-sm">
      {face.state === 'no_glyph' && <p className="text-muted-foreground">No glyph: the spell as it is.</p>}
      {face.state === 'designed' && (
        <p>
          <Go onClick={() => onOpen(uidOf('pair', face.pair!))}>
            <Named kind="pair" id={face.pair!} />
          </Go>
          {typeof words === 'string' && words !== '' && `: ${words}`}
        </p>
      )}
      {face.state === 'sleeping' && (
        <p>
          <Named kind="glyph" id={face.glyph!} /> sleeps here: no pair joins it to <Named kind="spell" id={face.spell!} />.{' '}
          <Button type="button" size="xs" variant="outline" onClick={() => onNewPair(face.spell!, face.glyph!)}>
            Design the pair
          </Button>
        </p>
      )}
      <PieceWords call={face.cast} />
      {face.triggers.map((t, i) => (
        <div key={i}>
          <span className="text-muted-foreground">{isObject(t) ? `on ${short(String(t.on)).replaceAll('_', ' ')}` : ''}</span>
          <PieceList calls={isObject(t) ? t.do : undefined} />
        </div>
      ))}
      {face.held && <p className="text-muted-foreground">{HELD[face.held]}</p>}
      <Stats face={face} />
      <p className="flex flex-wrap gap-x-2 text-xs text-muted-foreground">
        Tags:
        {face.tags.map((t) => (
          <Named key={t} kind="tag" id={t} />
        ))}
        {face.tags.length === 0 && 'none'}
        <span aria-hidden>·</span> Recharge: {face.recharge && <Named kind="recharge" id={face.recharge} />}
      </p>
    </div>
  )
}

const list = (faces: number[]): string => (faces.length === 0 ? 'reaches no face here' : `reaches face ${faces.map((f) => f + 1).join(', ')}`)

function Gives({ known, outcome }: { known: Known; outcome: Outcome }) {
  const { reach, resistances, breakEffect, breakCooldown } = outcome
  const { staff } = known.work
  return (
    <div className="min-w-0 space-y-5">
      <Block title="What the frame and the wood give">
        {reach.length + resistances.length === 0 && <p className="text-muted-foreground">Nothing: no bonus and no resistance.</p>}
        <ul>
          {reach.map((r, i) => (
            <li key={i} className="flex flex-wrap justify-between gap-x-4 border-t py-1 first:border-t-0">
              <span>
                <span className="text-muted-foreground">{r.from}</span> <BonusWords bonus={r.bonus} />
              </span>
              <span className={r.faces.length === 0 ? 'text-hl' : 'text-muted-foreground'}>{list(r.faces)}</span>
            </li>
          ))}
          {resistances.map((r) => (
            <li key={r.element} className="flex flex-wrap justify-between gap-x-4 border-t py-1 first:border-t-0">
              <span>
                {signed(r.frame + r.wood, '%')} resistance to <Named kind="element" id={r.element} />
              </span>
              <span className="text-muted-foreground">
                {[r.frame !== 0 && `frame ${signed(r.frame, '%')}`, r.wood !== 0 && `wood ${signed(r.wood, '%')}`].filter(Boolean).join(', ')}
              </span>
            </li>
          ))}
        </ul>
      </Block>
      <Block title="When its bearer breaks an enemy">
        {breakEffect ? (
          <>
            <PieceList calls={breakEffect} />
            {breakCooldown ? <p className="mt-1 text-muted-foreground">At most once in {breakCooldown} ticks.</p> : null}
          </>
        ) : (
          <p className="text-muted-foreground">{staff.enchantment ? 'Nothing: Cantrip would refuse this enchantment as it is now.' : 'Nothing: it has no enchantment.'}</p>
        )}
      </Block>
    </div>
  )
}

function Copied({ text, label }: { text: string; label: string }) {
  const [done, setDone] = useState(false)
  return (
    <Button
      type="button"
      size="sm"
      variant="outline"
      onClick={() =>
        void navigator.clipboard.writeText(text).then(() => {
          setDone(true)
          setTimeout(() => setDone(false), 1500)
        })
      }
    >
      {done ? <Check /> : <Copy />}
      {done ? 'Copied' : label}
    </Button>
  )
}

function InTheGame({ known, staff, empty }: { known: Known; staff: Staff; empty: boolean }) {
  if (empty) return null
  const { value, missing } = componentOf(known.world, staff)
  const making = makingOf(known.world.schemas, staff)
  const text = JSON.stringify(value, null, 2)
  const command = giveCommand(value)
  return (
    <Block title="In the game">
      <p className="text-muted-foreground">
        Cantrip has no file for a whole staff: it is an item (<code className="font-mono text-xs">{STAFF_ITEM}</code>), and its parts stand in the item’s <code className="font-mono text-xs">cantrip:staff</code> component. A part you have not saved is not in the game yet.
      </p>
      {missing.map((m) => (
        <p key={m} className="mt-1 text-destructive">
          {m}
        </p>
      ))}
      <div className="mt-2 flex flex-wrap gap-2">
        <Copied text={command} label="Copy the /give command" />
        <Copied text={text} label="Copy the component" />
      </div>
      <p className="mt-1 text-xs text-muted-foreground">
        {command.length <= CHAT_TAKES ? (
          'The command fits the chat.'
        ) : (
          <>
            The command has {command.length} characters, and the chat takes {CHAT_TAKES}. Paste it into a command block (<code className="font-mono">/give @s command_block</code>) and set that off with a button: the nearest player gets the staff.
          </>
        )}
      </p>
      <details className="mt-2">
        <summary className="cursor-pointer text-muted-foreground">The component</summary>
        <pre className="mt-1 max-h-80 overflow-auto rounded-lg border bg-muted/40 p-2 font-mono text-xs">{text}</pre>
      </details>
      {making ? (
        <details className="mt-2">
          <summary className="cursor-pointer text-muted-foreground">How players make it: the outcomes for a sequence, a machine or a loot table</summary>
          <pre className="mt-1 max-h-80 overflow-auto rounded-lg border bg-muted/40 p-2 font-mono text-xs">{making.map((m) => JSON.stringify(m)).join('\n')}</pre>
          <p className="mt-1 text-xs text-muted-foreground">Which work runs them, and what it costs, stands in the pack’s own files. This editor writes none of those.</p>
        </details>
      ) : (
        <p className="mt-2 text-xs text-muted-foreground">Cantrip {known.state.version} has no way to make a staff in play yet. Outcomes for that come with 0.7.0, and then stand here.</p>
      )}
    </Block>
  )
}

/** Staves worth another look, kept by name in a file of the visualizer's. */
function Kept({ known, staff, empty, onTake }: { known: Known; staff: Staff; empty: boolean; onTake(staff: Staff): void }) {
  const [name, setName] = useState('')
  const [next, setNext] = useState<{ title: string; staves: KeptStaff[]; label: string }>()
  const saving = useEditor((s) => s.saving)
  const error = useEditor((s) => s.saveError)
  const { save, clearSaveError } = useEditor.getState()
  const kept = stavesOf(known.state.staves)
  if (!Array.isArray(kept))
    return (
      <Block title="Kept staves">
        <p className="text-destructive">
          {STAVES_FILE} can’t be read, so it is left alone: {kept.broken}
        </p>
      </Block>
    )
  const { value, missing } = componentOf(known.world, staff)
  const at = name.trim()
  const again = kept.some((k) => k.name === at)
  const open = (title: string, staves: KeptStaff[], label: string) => {
    clearSaveError()
    setNext({ title, staves, label })
  }
  return (
    <Block title="Kept staves">
      <p className="text-muted-foreground">A staff to come back to, by a name of yours. The game reads none of these.</p>
      <ul className="mt-1">
        {kept.map((k) => (
          <li key={k.name} className="flex items-center gap-2 border-t py-1 first:border-t-0">
            <span className="min-w-0 break-words">{k.name}</span>
            <span className="ml-auto flex shrink-0 gap-1">
              <Button type="button" size="xs" variant="outline" onClick={() => onTake(staffOf(k.staff))}>
                <FolderOpen />
                Put on the bench
              </Button>
              <IconButton label={`Take out ${k.name}`} onClick={() => open(`Take out ${k.name}?`, kept.filter((x) => x !== k), 'Take it out')}>
                <Trash2 />
              </IconButton>
            </span>
          </li>
        ))}
      </ul>
      <div className="mt-2 flex items-end gap-2">
        <Field path={['kept', 'name']} label="Name" className="flex-1">
          {(tied) => <TextInput {...tied} data-own-undo value={name || undefined} onChange={(v) => setName(typeof v === 'string' ? v : '')} />}
        </Field>
        <Button
          type="button"
          variant="outline"
          disabled={empty || at === '' || missing.length > 0}
          onClick={() => open(again ? `Write over ${at}?` : `Keep ${at}?`, again ? kept.map((k) => (k.name === at ? { ...k, staff: value } : k)) : [...kept, { name: at, staff: value }], 'Keep it')}
        >
          {again ? 'Write over it' : 'Keep this staff'}
        </Button>
      </div>
      <SaveDialog
        open={next !== undefined}
        onClose={() => setNext(undefined)}
        title={next?.title ?? ''}
        changes={next ? [change(known, next.staves)].filter((c) => c.before !== c.after) : []}
        error={error}
        saving={saving}
        saveLabel={next?.label}
        onSave={() =>
          void save([change(known, next!.staves)], []).then((ok) => {
            if (!ok) return
            setNext(undefined)
            setName('')
          })
        }
      />
    </Block>
  )
}
const change = (known: Known, staves: readonly KeptStaff[]) => ({ file: STAVES_FILE, before: known.state.staves, after: stavesText(staves, known.state.staves) })

