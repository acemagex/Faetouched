// Plants made in the editor, step by step as the author would, and the text the editor saves for them. The mod's own loader
// reads that text in its tests (suite/trellis: PreviewReadersTest, from src/test/resources/preview/editor.json), so a file
// the editor writes is one Trellis takes. garden.test.ts holds editor.json to what the editor writes now; after a change
// that is meant, write it again and let the mod read it:
//   node visualizer/src/garden-editor/made.ts
//   sh suite/gradlew -p suite :trellis:test
import { readdirSync, readFileSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { fileURLToPath } from 'node:url'
import type { Json } from '../components/editor/pointer.ts'
import { addExamples } from './examples.ts'
import { addPair, addPlant, edited, openGarden, setName, written, type Garden, type Place, type Texts } from './garden.ts'

const ROOT = fileURLToPath(new URL('../../../', import.meta.url))
export const MADE = join(ROOT, 'suite/trellis/src/test/resources/preview/editor.json')

/** The mod's own starting garden, which stands in for the pack's: it is what the mod's tests load. */
export const STARTING: Place = { ns: 'trellis_test', data: 'suite/trellis/src/main/resources/data/trellis_test/trellis/' }

/** Every file of a garden, as the dev server gives them. */
export function textsOf(place: Place): Texts {
  const files = readdirSync(join(ROOT, place.data), { recursive: true, encoding: 'utf8' }).filter((f) => f.endsWith('.json'))
  const out: Texts = Object.fromEntries(files.map((f) => [place.data + f.replaceAll('\\', '/'), '']))
  for (const f of [place.lang, place.known]) if (f) out[f] = ''
  for (const f of Object.keys(out)) out[f] = readFileSync(join(ROOT, f), 'utf8')
  return out
}

export function makePlants(garden: Garden): Garden {
  const id = (name: string) => `${STARTING.ns}:${name}`
  // the three examples, with the pair that breeds the third
  let g = addExamples(STARTING, garden)
  // one of the author's own, from another plant, every field typed over
  g = addPlant(STARTING, g, 'made_in_the_editor', 'Made in the Editor', garden.species.dewcap as { [key: string]: Json })
  const typed: [string, Json][] = [['tier', 4], ['difficulty', 7], ['plot', 6], ['water', 42.5], ['growth', 0.05], ['hardiness', 1.25], ['fertility', 33.3], ['mana', 0], ['wilt', 12], ['produce', 'minecraft:wheat']]
  for (const [key, value] of typed) g = edited(g, ['species', 'made_in_the_editor', key], value)
  g = edited(g, ['species', 'made_in_the_editor', 'model'], 'shared/tall_stem')
  g = setName(STARTING, g, 'made_in_the_editor', 'Something else')
  return addPair(g, id('emberpod'), id('dewcap'), id('made_in_the_editor'))
}

/** The file the mod's test reads: the saved texts, and what must come of them, written by hand from the steps above. */
export function madeFile(): string {
  // a checkout on Windows may have other line endings, which the editor would keep
  const texts = Object.fromEntries(Object.entries(textsOf(STARTING)).map(([f, t]) => [f, t.replaceAll('\r\n', '\n')]))
  const garden = makePlants(openGarden(STARTING, texts).garden)
  const files = Object.fromEntries(written(STARTING, texts, garden).map((c) => [c.file.slice(STARTING.data.length, -'.json'.length), c.after]))
  const about = 'Files as the plant editor saves them (visualizer/src/garden-editor/made.ts makes the plants and writes this): the mod must load them whole, and read what was typed.'
  const read = {
    'trellis_test:example_sprout': 'tier 1, difficulty 1, plot 4, water 45, growth 15, hardiness 2, fertility 40, mana 1, wilt 45, model example_sprout, produce , bred from []',
    'trellis_test:example_reed': 'tier 2, difficulty 4, plot 8, water 30, growth 40, hardiness 3, fertility 60, mana 9, wilt 30, model example_reed, produce , bred from []',
    'trellis_test:example_crown':
      'tier 3, difficulty 5, plot 8, water 50, growth 30, hardiness 4, fertility 70, mana 8, wilt 30, model example_crown, produce , bred from [trellis_test:example_sprout x trellis_test:example_reed]',
    'trellis_test:made_in_the_editor':
      'tier 4, difficulty 7, plot 6, water 42.5, growth 0.05, hardiness 1.25, fertility 33.3, mana 0, wilt 12, model shared/tall_stem, produce minecraft:wheat, bred from [trellis_test:emberpod x trellis_test:dewcap]',
  }
  return JSON.stringify({ about, files, items: ['minecraft:wheat'], read }, null, 2) + '\n'
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  writeFileSync(MADE, madeFile())
  console.log(`Written: ${MADE}\nNow let the mod read it: sh suite/gradlew -p suite :trellis:test`)
}
