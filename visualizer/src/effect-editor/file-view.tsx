// One open file: its form, what is wrong with it, what it costs, and how to see
// it in the game.
import { useState } from 'react'
import { Check, Copy, RotateCcw, Trash2 } from 'lucide-react'
import { IconButton, placeId } from '@/components/editor/controls'
import { Fields, SchemaForm, type FormSetup } from '@/components/editor/form'
import { getAt, isObject, samePath, setAt, toPointer, type Path } from '@/components/editor/pointer'
import { ProblemList } from '@/components/editor/problem-list'
import { locate } from '@/components/editor/schema'
import { EmptyState, ErrorState } from '@/components/states'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { GEM, WOOD } from './colour'
import { drawField } from './fields'
import { LayerFields, Layers } from './layers'
import { CAP, costOf, costWords, HELD_TICKS, isLayered, listsOf, schemaOf } from './rules'
import { fileAt, fromUid, isChanged, isStale, madeFrom, packFile, packPath, uidOf, valueOf, type Uid } from './state'
import { brokenIn, readingOf, useEffects, useKnown, type Known } from './store'

export function FileView({ uid, onOpen }: { uid: Uid; onOpen(uid?: Uid): void }) {
  const known = useKnown()
  const { state, drafts, world } = known
  const { kind, id } = fromUid(uid)!
  const texts = useEffects((s) => s.broken[uid])
  const work = useEffects((s) => s.history.now)
  const { put, setBroken, keepMine } = useEffects.getState()
  const draft = drafts[uid]
  const file = fileAt(state, uid)
  const mine = packFile(state, uid)
  const onDisk = file && valueOf(file)

  if (draft === null && mine)
    return (
      <EmptyState title={`${id} goes when you save.`}>
        <Button type="button" size="sm" variant="outline" className="mt-2" onClick={() => put(uid, undefined, `Keep ${id}`)}>
          Keep it
        </Button>
      </EmptyState>
    )
  if (!draft && onDisk && 'broken' in onDisk)
    return (
      <div className="p-4">
        <ErrorState title={`${file.path} can’t be read as JSON, so the editor leaves it alone.`} message={onDisk.broken} />
      </div>
    )
  const value = draft ? draft.value : onDisk && 'value' in onDisk ? onDisk.value : undefined
  if (value === undefined) return <EmptyState title="This file is not here (any more).">It may have been taken out, or undone. Pick another from the list.</EmptyState>

  const locked = !draft && !mine
  const changed = isChanged(state, drafts, uid)
  const stale = changed && isStale(state, work, uid)
  const reading = readingOf(known, kind, id, value)
  const problems = [...brokenIn(texts, value), ...reading.problems]
  const copy = () => {
    const path = id.split(':')[1]!
    let to = `faetouched:${path}`
    for (let n = 2; fileAt(state, uidOf(kind, to)) || drafts[uidOf(kind, to)]; n++) to = `faetouched:${path}_${n}`
    put(uidOf(kind, to), value, `Copy ${id}`)
    onOpen(uidOf(kind, to))
  }
  const files = state.schemas
  const layer = [locate(files, 'heddle/schemas/layer.schema.json', '/$defs/layer')]

  const suggest: FormSetup['suggest'] = (path: Path) => {
    const key = path.findLast((s) => typeof s === 'string')
    const own = (ids: readonly string[]) => ids.map((v) => ({ value: v }))
    if (key === 'from') return own([...world.layers.keys()].filter((l) => l !== id || kind !== 'layer').toSorted())
    if (key === 'sprite') return own(known.sprites)
    if (key === 'photon') return own(known.photon)
    return undefined
  }

  return (
    <div className="mx-auto grid max-w-7xl gap-x-8 gap-y-6 p-4 xl:grid-cols-[minmax(0,1fr)_22rem]">
      <div className="min-w-0 space-y-4">
        <header>
          <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
            <h2 className="font-heading text-xl font-semibold break-all">{id}</h2>
            <Badge variant="secondary">{kind === 'effect' ? 'Effect' : 'Shared layer'}</Badge>
            {locked && <Badge variant="outline">a mod’s: to look at and copy</Badge>}
            <span className="ml-auto flex gap-1">
              {changed && (
                <Button type="button" size="sm" variant="ghost" onClick={() => put(uid, undefined, `Changes to ${id}`)}>
                  <RotateCcw />
                  {mine ? 'Drop the changes' : 'Drop this draft'}
                </Button>
              )}
              <Button type="button" size="sm" variant={locked ? 'outline' : 'ghost'} onClick={copy}>
                <Copy />
                {locked ? 'Copy to the pack' : 'Copy'}
              </Button>
              {mine && (
                <Button type="button" size="sm" variant="ghost" className="hover:text-destructive" onClick={() => put(uid, null, `Take out ${id}`)}>
                  <Trash2 />
                  Take out
                </Button>
              )}
            </span>
          </div>
          <p className="mt-0.5 font-mono text-xs break-all text-muted-foreground">{locked ? file!.path : packPath(kind, id)}</p>
        </header>

        {stale && (
          <div role="alert" className="rounded-lg border border-hl/50 bg-hl/10 p-3 text-sm">
            <p className="font-medium">The file on disk is no longer the one this draft began from.</p>
            <p className="mt-0.5 text-muted-foreground">Another program changed it. If you keep your draft, “Save as I edit” goes off, and the comparison before saving shows what the draft undoes.</p>
            <div className="mt-2 flex gap-2">
              <Button type="button" size="sm" variant="outline" onClick={() => keepMine(uid)}>
                Keep my draft
              </Button>
              <Button type="button" size="sm" variant="outline" onClick={() => put(uid, undefined, `Take the file’s ${id}`)}>
                Take the file’s
              </Button>
            </div>
          </div>
        )}

        <ProblemList problems={problems} title={`Heddle would refuse this file: ${problems.length === 1 ? 'one thing' : `${problems.length} things`} to put right`} />
        <ProblemList tone="note" title="Good to know" problems={reading.notes} />

        <SchemaForm
          files={files}
          at={schemaOf(files, kind)}
          value={value}
          problems={problems}
          disabled={locked}
          suggest={suggest}
          onBroken={(path, text) => setBroken(uid, path, text)}
          broken={(path) => texts?.find((t) => samePath(t.path, path))}
          onChange={(path, next, what) => {
            // The drafts as they are now: two boxes may change in one go.
            const now = useEffects.getState().history.now.drafts[uid]?.value ?? value
            const after = setAt(now, path, next)
            put(uid, after, what, typeof getAt(after, path) === 'object' ? undefined : toPointer(path))
          }}
          start={(path) => (path.at(-2) === 'points' ? [1, 0] : path.at(-2) === 'colour' || path.at(-2) === 'color' ? 'gem' : path.at(-2) === 'sprite' ? 'minecraft:glow' : undefined)}
          draw={(place, shape) => {
            const key = place.path.length === 1 && place.path[0]
            // A file has one or the other.
            if (kind === 'effect' && isObject(value) && ((key === 'layers' && 'moments' in value && !('layers' in value)) || (key === 'moments' && 'layers' in value && !('moments' in value)))) return null
            if (shape.defs[0] === 'layers' && (place.value === undefined || Array.isArray(place.value))) return <Layers place={place} from={layer} world={world} />
            return drawField(place, shape)
          }}
        >
          {kind === 'layer' && isObject(value) ? (
            <div id={placeId([])}>
              <LayerFields path={[]} from={layer} value={value} world={world} />
            </div>
          ) : (
            <Fields path={[]} from={[schemaOf(files, kind)]} value={value} />
          )}
        </SchemaForm>
      </div>
      <aside aria-label="In the game" className="min-w-0 space-y-5 text-sm xl:sticky xl:top-4 xl:self-start">
        {kind === 'effect' ? <InGame known={known} id={id} value={value} /> : <UsedBy known={known} id={id} onOpen={onOpen} />}
      </aside>
    </div>
  )
}

function InGame({ known, id, value }: { known: Known; id: string; value: Parameters<typeof listsOf>[0] }) {
  if (!isObject(value)) return <p className="text-muted-foreground">An effect file holds an object, {'{ … }'}; this one holds something else.</p>
  if (!isLayered(value))
    return (
      <p className="text-muted-foreground">
        This file has Heddle’s older form: a Photon effect, with vanilla particles where Photon is missing. It has no moments, no live preview and no cost line. A new effect with layers can say everything it says.
      </p>
    )
  const lists = listsOf(value)
  const spell = isObject(value.moments)
  return (
    <>
      <section>
        <h3 className="font-medium">See it in the game</h3>
        <p className="mt-1 text-xs text-muted-foreground">Look at an open place and type this in chat. It plays there over and over, and each save shows at once.</p>
        <Command text={`/heddle effects preview ${id}`} />
        <Command text="/heddle effects stop" />
        <p className="mt-2 text-xs text-muted-foreground">
          Here and there the gem is <Swatch hex={GEM} /> and the wood <Swatch hex={WOOD} />. For others, write them after the command: {GEM.slice(1)} {WOOD.slice(1)}.
        </p>
      </section>
      <section>
        <h3 className="font-medium">What it costs at its most</h3>
        <dl className="mt-1 space-y-1 text-xs">
          {lists.map((l) => {
            const cost = costOf(known.world, l.layers, l.held ? HELD_TICKS : 0)
            return (
              <div key={l.name} className="grid grid-cols-[4.5rem_minmax(0,1fr)]">
                <dt className="text-muted-foreground">{l.name}</dt>
                <dd>{cost ? costWords(cost) : 'something to put right first'}</dd>
              </div>
            )
          })}
        </dl>
        <p className="mt-2 text-xs text-muted-foreground">All layered effects on screen share {CAP.toLocaleString('en')} sprites. Blending is what the graphics card pays for: few large sprites can cost more than many small ones. The preview in the game shows the measured time.</p>
      </section>
      {spell && (
        <section>
          <h3 className="font-medium">The ID of each moment</h3>
          <ul className="mt-1 space-y-0.5 font-mono text-xs text-muted-foreground">
            {lists.map((l) => (
              <li key={l.name} className="break-all">
                {id}/{l.name}
              </li>
            ))}
          </ul>
        </section>
      )}
    </>
  )
}

function UsedBy({ known, id, onOpen }: { known: Known; id: string; onOpen(uid: Uid): void }) {
  const by = madeFrom(known.world, id)
  return (
    <section>
      <h3 className="font-medium">Made from this layer</h3>
      {by.length === 0 ? (
        <p className="mt-1 text-xs text-muted-foreground">Nothing yet. An effect’s layer takes it with “from”.</p>
      ) : (
        <ul className="mt-1 space-y-0.5">
          {by.map((uid) => (
            <li key={uid}>
              <button type="button" className="rounded px-1 text-left text-xs break-all outline-none hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50" onClick={() => onOpen(uid)}>
                {uid}
              </button>
            </li>
          ))}
        </ul>
      )}
      <p className="mt-2 text-xs text-muted-foreground">A change here changes all of them, in the running game too: preview one of the effects to see it.</p>
    </section>
  )
}

const Swatch = ({ hex }: { hex: string }) => (
  <span className="whitespace-nowrap">
    <span aria-hidden className="mr-1 inline-block size-2.5 rounded-full align-middle" style={{ background: hex }} />
    <code className="font-mono">{hex}</code>
  </span>
)

function Command({ text }: { text: string }) {
  const [done, setDone] = useState(false)
  return (
    <div className="mt-1 flex items-center gap-1 rounded-lg border bg-muted/50 py-0.5 pr-1 pl-2">
      <code className="min-w-0 flex-1 font-mono text-xs break-all">{text}</code>
      <IconButton
        label={done ? 'Copied' : 'Copy the command'}
        onClick={() =>
          void navigator.clipboard.writeText(text).then(() => {
            setDone(true)
            setTimeout(() => setDone(false), 1500)
          })
        }
      >
        {done ? <Check /> : <Copy />}
      </IconButton>
    </div>
  )
}
