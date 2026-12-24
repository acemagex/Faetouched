// Three examples to look at, to change or to throw away. They are nobody's
// design: every name says "example", and none is a file until the author saves it.
import type { JsonObject } from '../components/editor/pointer.ts'
import type { Staff } from './bench.ts'
import type { Kind } from './data.ts'

export interface ExampleFile {
  kind: Kind
  id: string
  name: string
  value: JsonObject
}
export interface Example {
  title: string
  says: string
  files: ExampleFile[]
  staff?: Staff
}

const gem: ExampleFile = {
  kind: 'gem',
  id: 'faetouched:example_gem',
  name: 'Example gem',
  value: { format: 1, raw: ['minecraft:prismarine_shard'], cut: 'minecraft:prismarine_crystals', colour: '#4FB8A8' },
}
const recharge: ExampleFile = {
  kind: 'recharge',
  id: 'faetouched:example_recharge',
  name: '',
  value: { format: 1, time: { every: 60, amount: 1 }, rest: 'all' },
}
const bolt: ExampleFile = {
  kind: 'spell',
  id: 'faetouched:example_bolt',
  name: 'Example bolt',
  value: {
    format: 1,
    gem: gem.id,
    tags: ['cantrip:projectile', 'cantrip:ice'],
    damage_types: ['cantrip:ice'],
    stats: { damage: 5, range: 24, num_projectiles: 1, max_charges: 8 },
    recharge: recharge.id,
    cast: { piece: 'cantrip:bolt', on_hit: [{ piece: 'cantrip:damage' }] },
  },
}
const glyph: ExampleFile = { kind: 'glyph', id: 'faetouched:example_glyph', name: 'Example glyph', value: { format: 1, paths: 'faetouched:example_glyph' } }
const pair: ExampleFile = {
  kind: 'pair',
  id: 'faetouched:example_glyph_bolt',
  name: 'three bolts, each a little weaker',
  value: { format: 1, spell: bolt.id, glyph: glyph.id, stats: { num_projectiles: { flat: 2 }, damage: { flat: -2 } }, settings: { spread: 10 } },
}
const frame: ExampleFile = {
  kind: 'frame',
  id: 'faetouched:example_frame',
  name: 'Example frame',
  value: { format: 1, pattern: 'faetouched:example_stave', bonuses: [{ scope: 'global', stat: 'cantrip:range', percent: 25 }] },
}
const wood: ExampleFile = {
  kind: 'wood',
  id: 'faetouched:example_wood',
  name: 'Example wood',
  value: { format: 1, logs: ['minecraft:cherry_log', 'minecraft:stripped_cherry_log'], bonuses: [{ scope: 'tag', tag: 'cantrip:ice', stat: 'cantrip:damage', percent: 40 }], resistances: { 'cantrip:ice': 10 } },
}

export const EXAMPLES: readonly Example[] = [
  { title: 'A gem and the spell cut into it', says: 'A gem type, a recharge profile and a plain ice bolt.', files: [gem, recharge, bolt] },
  { title: 'A glyph and what it does to that spell', says: 'The same bolt, and a pair that makes it three weaker ones.', files: [gem, recharge, bolt, glyph, pair] },
  {
    title: 'A whole staff',
    says: 'A frame and a wood too, put together on the staff bench with the bolt and its glyph.',
    files: [gem, recharge, bolt, glyph, pair, frame, wood],
    staff: { frame: frame.id, wood: wood.id, faces: [{ spell: bolt.id, glyph: glyph.id }, {}, {}, {}] },
  },
]
