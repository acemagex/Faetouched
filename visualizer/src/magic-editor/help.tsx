// The editor's first page: how it works, in short, and three examples.
import { FlaskConical, StickyNote } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { addExample } from './drafts'
import { EXAMPLES } from './examples'
import { useEditor, useKnown } from './store'

export function Help({ onOpen, onView }: { onOpen(uid: string): void; onView(view: 'staff' | 'notes'): void }) {
  const known = useKnown()
  const li = 'pl-1'
  return (
    <div className="mx-auto max-w-3xl space-y-6 p-4 text-sm leading-relaxed">
      <header>
        <h2 className="font-heading text-xl font-semibold">How this works</h2>
        <p className="mt-0.5 text-muted-foreground">Here you make the files Cantrip {known.state.version} reads: spells, gems, glyphs, frames, woods and what they do together. Nothing is written until you press Save.</p>
      </header>
      <ol className="list-decimal space-y-2 pl-5 marker:text-muted-foreground">
        <li className={li}>
          <b className="font-medium">Begin a file.</b> Press + beside a kind in the list, open a file that is there, or make a draft of a note from the Magic tab.
        </li>
        <li className={li}>
          <b className="font-medium">Fill it in.</b> The fields, their limits and what stands under them come from Cantrip’s own schemas. What Cantrip would refuse is said at the field, and once more at the top. A click there leads to the field.
        </li>
        <li className={li}>
          <b className="font-medium">See what it comes to.</b> The right side shows the open file’s numbers. The staff bench puts a whole staff together, drafts and all.
        </li>
        <li className={li}>
          <b className="font-medium">Save.</b> First you see every line that changes, and you choose which files go. The files land in <code className="font-mono text-xs">minecraft/kubejs/data/</code>, their names in the pack’s language file. Files with something to put right can’t be saved.
        </li>
        <li className={li}>
          <b className="font-medium">Try it in the game.</b> <code className="font-mono text-xs">/reload</code> takes in new data, F3+T new names. The bench has a command that gives you the staff; most staves are too long for the chat, so it goes into a command block.
        </li>
      </ol>
      <ul className="list-disc space-y-1.5 pl-5 text-muted-foreground marker:text-muted-foreground">
        <li>Ctrl+Z undoes any step and Ctrl+Y brings it back, across all files. After a save, undo gives you the old text as a draft, which you save again. <b className="font-medium">Last saves</b> puts the files of a whole save back as they were, even days later. Your drafts stay in this browser until you save or drop them, and two windows of the editor share them.</li>
        <li>A file’s ID can change until its first save. After that, staves in a world know it by that ID.</li>
        <li>The files there now are placeholders that <code className="font-mono text-xs">prototypes/magic/pack-slice.js</code> wrote. If that script runs again, it leaves alone whatever you have changed or taken out since.</li>
        <li>
          All staves at once, ranked: <code className="font-mono text-xs">node tools/suite.js staves --data minecraft/kubejs/data</code>.
        </li>
        <li>Cantrip has no file for a whole staff, for looks beyond a frame’s pattern and a glyph’s lines, or for what a part costs. The editor has no fields for those.</li>
      </ul>
      <div className="flex flex-wrap gap-2">
        <Button type="button" variant="outline" size="sm" onClick={() => onView('notes')}>
          <StickyNote />
          Your notes
        </Button>
        <Button type="button" variant="outline" size="sm" onClick={() => onView('staff')}>
          <FlaskConical />
          Staff bench
        </Button>
      </div>
      <section>
        <h3 className="font-heading text-lg font-semibold">Three examples</h3>
        <p className="text-muted-foreground">To look at and take apart. They are not the author’s, and they stay drafts unless you save them. Undo takes them away.</p>
        <ul className="mt-2 divide-y rounded-lg border">
          {EXAMPLES.map((e) => (
            <li key={e.title} className="flex flex-wrap items-center gap-3 p-2.5">
              <span className="min-w-0 flex-1 basis-60">
                <span className="font-medium">{e.title}</span>
                <span className="block text-muted-foreground">{e.says}</span>
              </span>
              <Button
                type="button"
                size="sm"
                variant="outline"
                aria-label={`Open the example: ${e.title}`}
                onClick={() => {
                  const uid = useEditor.getState().begin((w) => addExample(known.state, w, e), `Example: ${e.title}`)
                  if (e.staff) onView('staff')
                  else onOpen(uid)
                }}
              >
                Open as drafts
              </Button>
            </li>
          ))}
        </ul>
      </section>
    </div>
  )
}
