// A staff as Cantrip keeps one. There is no file for a whole staff: it is an
// item, and its parts stand in the item's `cantrip:staff` component
// (staff/StaffData.java), each gem a whole item stack with its spell in
// `cantrip:cut_gem` (staff/CutGem.java). This writes that form, and the command
// that gives the item in the game.
import { isObject, type Json, type JsonObject } from '../components/editor/pointer.ts'
import { FACES, type Staff } from './bench.ts'
import type { SchemaFiles } from '../components/editor/schema.ts'
import { fileOf, schemaPath, type World } from './data.ts'

/** The pack's staff item (kubejs/startup_scripts/faetouched_cantrip.js). */
export const STAFF_ITEM = 'faetouched:cantrip_staff'

/** The component as Cantrip writes it, always with four faces; or why it can't be written: a spell with no gem has no item to sit in. */
export function componentOf(world: World, staff: Staff): { value: JsonObject; missing: string[] } {
  const missing: string[] = []
  const faces = Array.from({ length: FACES }, (_, i): JsonObject => {
    const { spell, glyph } = staff.faces[i] ?? {}
    const file = spell ? fileOf(world, 'spell', spell) : undefined
    const gem = isObject(file) && typeof file.gem === 'string' ? fileOf(world, 'gem', file.gem) : undefined
    const cut = isObject(gem) ? gem.cut : undefined
    if (spell && typeof cut !== 'string') missing.push(`Face ${i + 1}: ${spell} names no gem that is there, so no cut item can hold it.`)
    return {
      ...(glyph && { glyph }),
      ...(spell && typeof cut === 'string' && { gem: { id: cut, count: 1, components: { 'cantrip:cut_gem': { format: 1, spell } } } }),
    }
  })
  const { frame, wood, enchantment } = staff
  return { value: { format: 1, ...(frame && { frame }), ...(wood && { wood }), ...(enchantment && { enchantment }), faces }, missing }
}

/** The staff a component stands for. */
export function staffOf(component: Json): Staff {
  const c = isObject(component) ? component : {}
  const text = (v: Json | undefined) => (typeof v === 'string' ? v : undefined)
  const faces = Array.from({ length: FACES }, (_, i) => {
    const face = Array.isArray(c.faces) ? c.faces[i] : undefined
    if (!isObject(face)) return {}
    const components = isObject(face.gem) ? face.gem.components : undefined
    const cut = isObject(components) ? components['cantrip:cut_gem'] : undefined
    const spell = isObject(cut) ? text(cut.spell) : undefined
    const glyph = text(face.glyph)
    return { ...(spell && { spell }), ...(glyph && { glyph }) }
  })
  const [frame, wood, enchantment] = [text(c.frame), text(c.wood), text(c.enchantment)]
  return { ...(frame && { frame }), ...(wood && { wood }), ...(enchantment && { enchantment }), faces }
}

/**
 * `/give` for the staff; the game reads a component as SNBT, which takes JSON's own form. It goes to the nearest
 * player: in the chat that is whoever types it, and a command block has no `@s`.
 */
export const giveCommand = (component: JsonObject): string => `/give @p ${STAFF_ITEM}[cantrip:staff=${JSON.stringify(component)}]`
/** As much as the game's chat line takes. A command block takes 32,500. */
export const CHAT_TAKES = 256

/**
 * The Heddle outcomes that make this staff in the game, in the order they can run; undefined where this Cantrip has
 * none (they come with 0.7.0). What runs them, and what it costs, is the pack's: a sequence, a loot table, a machine.
 */
export function makingOf(schemas: SchemaFiles, staff: Staff): JsonObject[] | undefined {
  const rules = schemas[schemaPath('rules')]
  const defs = isObject(rules) && isObject(rules.$defs) ? rules.$defs : {}
  if (!('cantripMakeStaff' in defs)) return undefined
  const { frame, wood, enchantment, faces } = staff
  return [
    ...(frame ? [{ type: 'cantrip:make_staff', frame, ...(wood && { wood }) }] : []),
    ...faces.flatMap(({ glyph }, i) => (glyph ? [{ type: 'cantrip:carve_glyph', glyph, face: i + 1 }] : [])),
    ...(enchantment ? [{ type: 'cantrip:enchant_staff', enchantment }] : []),
    ...faces.flatMap(({ spell }) => (spell ? [{ type: 'cantrip:cut_gem', spell }] : [])),
  ]
}
