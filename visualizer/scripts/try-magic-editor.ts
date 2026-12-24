// Tries the Magic editor in a real browser, as the author would use it: makes a
// gem, a spell, a glyph, their pair, a frame, a wood and a staff through the
// forms, saves them, and compares the files with the recorded ones that
// Cantrip's own loader reads in its tests (suite/cantrip/src/test/resources/editor/made).
// Every save goes into a temporary folder, never into the pack.
//
//   node visualizer/scripts/try-magic-editor.ts                    the trial
//   node visualizer/scripts/try-magic-editor.ts --shots <folder>   pictures of it, light and dark
//
// It needs Playwright and its Chromium, which are not among the visualizer's packages:
// `npm install -g playwright` and `playwright install chromium`, once.
import assert from 'node:assert/strict'
import { execSync } from 'node:child_process'
import { cpSync, existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { createServer } from 'vite'
import { toPointer, type Json, type Path } from '../src/components/editor/pointer.ts'
import { MADE, MADE_STAFF, RECORDED, ROOT, sampleRoot } from '../src/magic-editor/record.ts'
import { LANG_FILE, PACK_DATA, STAVES_FILE } from '../src/magic-editor/state.ts'

const HERE = dirname(fileURLToPath(import.meta.url))
const PORT = 5191
const shots = process.argv.includes('--shots') ? resolve(process.argv[process.argv.indexOf('--shots') + 1] ?? '.') : undefined

// ---------- Playwright, loosely typed: it is no package of the visualizer's ----------

interface Locator {
  click(o?: object): Promise<void>
  fill(text: string): Promise<void>
  press(key: string): Promise<void>
  check(): Promise<void>
  uncheck(): Promise<void>
  count(): Promise<number>
  first(): Locator
  last(): Locator
  nth(i: number): Locator
  locator(css: string): Locator
  getByRole(role: string, o?: object): Locator
  getByLabel(text: string | RegExp, o?: object): Locator
  getByText(text: string | RegExp, o?: object): Locator
  selectOption(o: object): Promise<unknown>
  innerText(): Promise<string>
  inputValue(): Promise<string>
  getAttribute(name: string): Promise<string | null>
  isDisabled(): Promise<boolean>
  waitFor(o?: object): Promise<void>
  scrollIntoViewIfNeeded(): Promise<void>
  evaluate<T>(f: (el: HTMLElement) => T): Promise<T>
}
interface Page extends Pick<Locator, 'locator' | 'getByRole' | 'getByLabel' | 'getByText'> {
  goto(url: string): Promise<void>
  reload(): Promise<void>
  route(url: string, f: (route: { request(): { url(): string }; fulfill(o: object): Promise<void> }) => unknown): Promise<void>
  on(event: string, f: (x: { type(): string; text(): string; message: string }) => void): void
  setDefaultTimeout(ms: number): void
  keyboard: { press(key: string): Promise<void> }
  screenshot(o: object): Promise<void>
  waitForTimeout(ms: number): Promise<void>
  evaluate<T>(f: () => T): Promise<T>
  close(): Promise<void>
}
interface Browser {
  newPage(o: object): Promise<Page>
  close(): Promise<void>
}
function playwright(): { chromium: { launch(): Promise<Browser> } } {
  const require = createRequire(import.meta.url)
  try {
    return require('playwright')
  } catch {
    try {
      return require(join(execSync('npm root -g', { encoding: 'utf8' }).trim(), 'playwright'))
    } catch {
      console.error('Playwright is not here: npm install -g playwright, then playwright install chromium.')
      process.exit(1)
    }
  }
}

// ---------- The app without the game's export ----------

const NO_PACK: Record<string, unknown> = {
  meta: { exportedAt: new Date().toISOString(), builtAt: new Date().toISOString(), counts: {}, scope: { roots: [], alwaysNamespaces: [], excludedNamespaces: [], excludedTypes: [], variantMods: [] }, warnings: [] },
  recipes: [],
  types: [],
  mods: {},
  names: {},
  tags: {},
  icons: {},
  links: {},
  biomes: { biomes: [], mobs: {}, veins: [] },
}
const section = (entries: object[] = []) => ({ notes: '', entries, nextId: entries.length + 1 })
const NOTES = {
  file: {
    version: 1,
    about: 'A sample for the trial.',
    sections: {
      frames: section([{ id: 'frame-1', name: 'Note frame', fields: [{ label: 'Range', text: '+15%' }, { label: 'Pattern', text: 'faetouched:note_frame' }, { label: 'Feel', text: 'light in the hand' }] }]),
      woods: section(),
      gems: section(),
      glyphs: section(),
      enchantments: section(),
      curios: section(),
    },
  },
  broken: false,
}

const wrong: string[] = []
async function open(browser: Browser, theme: 'light' | 'dark', size = { width: 1440, height: 1000 }, scale = 1): Promise<Page> {
  const page = await browser.newPage({ viewport: size, colorScheme: theme, deviceScaleFactor: scale })
  page.setDefaultTimeout(5000)
  page.on('pageerror', (e) => wrong.push(e.message))
  page.on('console', (m) => (m.type() === 'error' || m.type() === 'warning') && !m.text().includes('404') && wrong.push(m.text()))
  await page.route('**/data/*.json', (r) => {
    const name = /data\/(\w+)\.json/.exec(r.request().url())![1]!
    return r.fulfill(name in NO_PACK ? { json: NO_PACK[name] } : { status: 404, body: '' })
  })
  await page.route('**/__magic', (r) => r.fulfill({ json: NOTES }))
  await page.goto(`http://localhost:${PORT}/magic-editor`)
  await page.getByRole('heading', { name: 'Magic editor' }).waitFor()
  await page.getByRole('heading', { name: 'How this works' }).waitFor()
  return page
}

// ---------- Filling in a form, by what stands on the page ----------

const at = (page: Page, path: Path): Locator => page.locator(`[id=${JSON.stringify('at' + toPointer(path))}]`)
const words = (key: string) => (key[0]!.toUpperCase() + key.slice(1)).replaceAll('_', ' ')

async function type(input: Locator, text: string): Promise<void> {
  await input.fill(text)
  await input.press('Tab')
}

/** Makes sure a place is drawn: some fields wait behind "Add a field", and a map's rows are added by name. */
async function reach(page: Page, path: Path): Promise<Locator> {
  const place = at(page, path)
  if ((await place.count()) > 0) return place
  const around = path.length > 1 ? at(page, path.slice(0, -1)) : page.locator('main')
  const key = path.at(-1)!
  if (typeof key === 'number') await around.getByRole('button', { name: /^Add (one|another)$/ }).last().click()
  else if (path.length > 1 && (await around.getByLabel('A name to add', { exact: true }).count()) > 0) {
    const name = around.getByLabel('A name to add', { exact: true }).last()
    await name.fill(key)
    await name.press('Enter')
  } else await around.getByLabel('Add a field', { exact: true }).last().selectOption({ label: words(key) })
  await place.waitFor()
  return place
}

/** Picks the entry of a drop-down whose words fit. */
async function choose(select: Locator, fits: (text: string) => boolean): Promise<void> {
  const all = await select.evaluate((el) => [...(el as HTMLSelectElement).options].map((o) => [o.value, o.textContent ?? ''] as const))
  const found = all.find(([value, text]) => value !== '' && fits(text))
  assert.ok(found, `one of the choices fits: ${all.map(([, text]) => text).join(', ')}`)
  await select.selectOption({ value: found[0] })
}

async function fill(page: Page, path: Path, value: Json): Promise<void> {
  const place = await reach(page, path)
  if (typeof value === 'object' && value !== null) {
    const piece = !Array.isArray(value) && typeof value.piece === 'string' ? value.piece : undefined
    if (piece) {
      const pick = place.getByLabel(/^Piece of /).first()
      const label = words(piece.replace('cantrip:', ''))
      await choose(pick, (text) => text === label || text === `${label} (delivers)`)
    } else {
      const add = place.getByRole('button', { name: 'Add', exact: true }).first()
      const empty = (await place.locator('input, select, textarea').count()) === 0
      if (empty && (await add.count()) > 0) await add.click()
    }
    for (const [key, v] of Object.entries(value)) if (key !== 'piece') await fill(page, [...path, Array.isArray(value) ? Number(key) : key], v)
    return
  }
  const which = place.getByLabel(/^What .* is$/)
  if ((await which.count()) > 0) await choose(which.first(), (text) => (typeof value === 'number' ? /\bnumber\b/.test(text) : text.includes(String(value))))
  const input = place.locator('input:not([type=color]), textarea')
  if ((await input.count()) > 0) return type(input.first(), String(value))
  const plain = place.getByLabel(/^What .* is$/)
  if ((await plain.count()) < (await place.locator('select').count())) await choose(place.locator('select').last(), (text) => text === String(value).replaceAll('_', ' '))
}

const list = (page: Page) => page.getByRole('navigation', { name: 'Files' })
const say = (text: string) => console.log(`ok  ${text}`)

// ---------- The trial ----------

async function trial(browser: Browser, root: string): Promise<void> {
  const page = await open(browser, 'light')
  const kinds = { gem: 'gem', recharge: 'recharge profile', spell: 'spell', glyph: 'glyph', pair: 'pair', frame: 'frame', wood: 'wood' } as Record<string, string>
  for (const made of MADE) {
    await list(page).getByRole('button', { name: `New ${kinds[made.kind]}`, exact: true }).click()
    await page.getByLabel('ID', { exact: true }).waitFor()
    if (made.name) await type(page.getByLabel(made.kind === 'pair' ? 'In words' : 'Name', { exact: true }), made.name)
    await type(page.getByLabel('ID', { exact: true }), made.id)
    if (made.kind === 'gem') {
      // Something Cantrip would refuse first: it must be said at the field, in words.
      await fill(page, ['colour'], 'blue')
      const said = await at(page, ['colour']).innerText()
      assert.match(said, /“blue”/, `the colour's field says what is wrong with it: ${said}`)
      say('a wrong colour is said at its field')
    }
    for (const [path, to] of made.fields) await fill(page, path, to)
    const left = await page.getByText(/^Cantrip would refuse this file: /).count()
    assert.equal(left, 0, `${made.kind} ${made.id} has nothing left to put right`)
  }
  say('seven files filled in through their forms')

  // A click on a problem leads to its field, and the page keeps its frame.
  const tag = ['bonuses', 0, 'tag']
  await fill(page, tag, 'cantrip:nothing')
  await page.getByRole('button', { name: /^bonuses \/ 1 \/ tag: / }).click()
  await page.waitForTimeout(600)
  assert.equal(await page.evaluate(() => document.scrollingElement!.scrollTop + document.querySelector('main')!.scrollTop), 0, 'only the form scrolls')
  assert.ok(await at(page, tag).locator('input').first().evaluate((el) => el === document.activeElement), 'the cursor stands in the field')
  await page.keyboard.press('Control+z')
  assert.equal(await at(page, tag).locator('input').first().inputValue(), 'cantrip:ice')
  say('a problem leads to its field')

  // Undo goes back through the files, redo forth again.
  const last = at(page, ['resistances', 'cantrip:ice']).locator('input')
  await page.keyboard.press('Control+z')
  assert.equal(await last.inputValue(), '0', 'undo gives the last number its first value again')
  await page.keyboard.press('Control+y')
  assert.equal(await last.inputValue(), '10')
  say('undo and redo')

  // The bench.
  await page.getByRole('button', { name: 'Staff bench', exact: true }).click()
  const pick = (label: string, id: string, around: Page | Locator = page) => choose(around.getByLabel(label, { exact: true }), (text) => text.includes(id))
  await pick('Frame', MADE_STAFF.frame!)
  await pick('Wood', MADE_STAFF.wood!)
  const face = page.getByRole('region', { name: 'Face 1' })
  await pick('Spell', MADE_STAFF.faces[0]!.spell!, face)
  await pick('Glyph', MADE_STAFF.faces[0]!.glyph!, face)
  const rows = (await face.innerText()).replace(/\s+/g, ' ')
  // 6 × (100 − 40 + 50) / 100 = 6.6, a whole stat rounds up; 24 × 1.25 = 30; 1 + 2 = 3. EditorFilesTest finds the same.
  for (const [stat, n] of [['Damage', 7], ['Range', 30], ['Shots', 3], ['Charges', 8]]) assert.match(rows, new RegExp(`${stat} ${n}\\b`), `${stat} comes to ${n}: ${rows}`)
  say('the bench comes to 7 damage, 3 shots, range 30')

  // Saving: left out, a gem takes its spell's save with it.
  await page.getByRole('button', { name: 'Compare and save' }).click()
  const dialog = page.getByRole('dialog')
  await dialog.getByLabel(/^gem/).uncheck()
  await dialog.getByText('These files need one you have left out:').waitFor()
  assert.ok(await dialog.getByRole('button', { name: /^Save \d files/ }).isDisabled(), 'nothing can be saved then')
  await dialog.getByLabel(/^gem/).check()
  assert.equal(existsSync(join(root, PACK_DATA)), false, 'nothing is written before the button')
  await dialog.getByRole('button', { name: 'Save 7 files' }).click()
  await dialog.waitFor({ state: 'detached' })
  say('a save shows what goes, and refuses a spell without its gem')

  // What stands on disk is what the recorded files hold, and Cantrip's tests read those.
  const recorded = join(ROOT, RECORDED, 'made')
  const names = (folder: string) => readdirSync(folder, { recursive: true, encoding: 'utf8' }).map((f) => f.replaceAll('\\', '/')).filter((f) => f.endsWith('.json')).toSorted()
  assert.deepEqual(names(join(root, PACK_DATA)), names(join(recorded, 'data')), 'the same files')
  for (const f of names(join(recorded, 'data'))) assert.equal(readFileSync(join(root, PACK_DATA, f), 'utf8'), readFileSync(join(recorded, 'data', f), 'utf8'), f)
  assert.equal(readFileSync(join(root, LANG_FILE), 'utf8'), readFileSync(join(recorded, 'en_us.json'), 'utf8'), 'the language file')
  say('the saved files are the ones Cantrip’s loader accepts in its tests')

  // The staff.
  await page.getByLabel('Name', { exact: true }).fill('Made staff')
  await page.getByRole('button', { name: 'Keep this staff' }).click()
  await dialog.getByRole('button', { name: 'Keep it' }).click()
  await dialog.waitFor({ state: 'detached' })
  const kept = JSON.parse(readFileSync(join(root, STAVES_FILE), 'utf8')) as { staves: { name: string; staff: Json }[] }
  assert.deepEqual(kept.staves, [{ name: 'Made staff', staff: JSON.parse(readFileSync(join(recorded, 'staff.json'), 'utf8')) as Json }])
  say('the kept staff is the component Cantrip’s codec reads')

  // Undo after a save makes drafts of what was; redo, or dropping them, leaves the files alone.
  const wood = join(root, PACK_DATA, 'cantrip_made/cantrip/wood/cherry.json')
  const saved = readFileSync(wood, 'utf8')
  // Four parts were put on the bench since the last number was typed.
  for (let i = 0; i < 5; i++) await page.getByRole('button', { name: /^Undo: / }).click()
  await page.getByText('One file not saved').waitFor()
  assert.equal(await last.inputValue(), '0', 'the open file is the one the step changed')
  assert.equal(readFileSync(wood, 'utf8'), saved, 'undo writes nothing by itself')
  for (let i = 0; i < 5; i++) await page.getByRole('button', { name: /^Redo: / }).click()
  await page.getByText('One file not saved').waitFor({ state: 'detached' })
  say('undo after a save')

  // A file that changes under a draft.
  const gem = join(root, PACK_DATA, 'cantrip_made/cantrip/gem/shard.json')
  await list(page).getByRole('button', { name: /^Made gem/ }).click()
  await fill(page, ['colour'], '#112233')
  const before = readFileSync(gem, 'utf8')
  const outside = before.replace('#4FB8A8', '#445566')
  assert.notEqual(outside, before)
  writeFileSync(gem, outside)
  await page.evaluate(() => void window.dispatchEvent(new Event('focus')))
  await page.getByText('The file on disk is no longer the one this draft began from.').waitFor()
  await page.getByRole('button', { name: 'Compare and save' }).click()
  await dialog.getByText('the file changed since you began', { exact: false }).waitFor()
  await dialog.getByRole('button', { name: 'Back to editing' }).click()
  assert.equal(readFileSync(gem, 'utf8'), outside, 'the other program’s text stands')
  await page.getByRole('button', { name: 'Take the file’s' }).click()
  assert.equal(await at(page, ['colour']).locator('input').first().inputValue(), '#445566')
  say('a file changed by another program is never written over unseen')

  // One click from a note to a draft.
  await page.getByRole('button', { name: 'Your notes', exact: true }).click()
  await page.getByRole('button', { name: 'Make a frame' }).click()
  assert.equal(await page.getByLabel('Name', { exact: true }).inputValue(), 'Note frame')
  assert.equal(await at(page, ['pattern']).locator('input').inputValue(), 'faetouched:note_frame')
  assert.equal(await at(page, ['bonuses', 0, 'percent']).locator('input').inputValue(), '15')
  await page.getByText('light in the hand').first().waitFor()
  say('a note becomes a draft, and what no field holds stands beside it')

  // The drafts outlive the page.
  await page.reload()
  await page.getByText('One file not saved').waitFor()
  assert.equal(await page.getByLabel('Name', { exact: true }).inputValue(), 'Note frame')
  say('a reload keeps the drafts')

  // Nobody else's page can save.
  const body = JSON.stringify({ changes: [{ file: `${PACK_DATA}/x/cantrip/tag/y.json`, before: null, after: '{"format":1,"kind":"element"}' }] })
  for (const headers of [{ 'Content-Type': 'application/json', Origin: 'https://example.com' }, { 'Content-Type': 'text/plain' }]) assert.equal((await fetch(`http://localhost:${PORT}/__magic-editor/save`, { method: 'POST', headers: headers as Record<string, string>, body })).status, 403)
  assert.equal(existsSync(join(root, PACK_DATA, 'x')), false)
  say('a request from another site is refused')
  await page.close()
}

// ---------- Pictures ----------

async function pictures(browser: Browser, folder: string): Promise<void> {
  mkdirSync(folder, { recursive: true })
  for (const theme of ['light', 'dark'] as const) {
    const page = await open(browser, theme, { width: 1360, height: 900 }, 2)
    const shot = async (name: string) => {
      await page.waitForTimeout(300)
      await page.screenshot({ path: join(folder, `${name}-${theme}.jpg`), type: 'jpeg', quality: 50 })
    }
    await page.getByRole('button', { name: 'Open the example: A whole staff' }).click()
    await page.getByRole('heading', { name: 'Staff bench' }).waitFor()
    await shot('bench')
    await list(page).getByRole('button', { name: /^Example bolt/ }).click()
    await fill(page, ['damage_types', 0], 'cantrip:fire')
    await page.getByLabel('Name', { exact: true }).evaluate((el) => el.closest('.overflow-y-auto')!.scrollTo(0, 0))
    await shot('spell')
    for (let i = 0; i < 2; i++) await page.getByRole('button', { name: /^Undo: / }).click()
    await list(page).getByRole('button', { name: /^S1/ }).click()
    await fill(page, ['stats', 'damage'], 8)
    await type(page.getByLabel('Name', { exact: true }), 'Example name')
    await page.getByRole('button', { name: 'Compare and save' }).click()
    await page.getByRole('dialog').waitFor()
    await shot('compare')
    await page.close()
  }
  console.log(`Pictures in ${folder}`)
}

// ---------- ----------

const root = sampleRoot()
if (shots) {
  // The pack's own data makes the pictures; it is copied, so nothing can be saved into it.
  for (const f of [PACK_DATA + '/faetouched/cantrip', LANG_FILE, 'reference/dumps']) cpSync(join(ROOT, f), join(root, f), { recursive: true })
}
process.env.MAGIC_EDITOR_ROOT = root
const server = await createServer({ configFile: join(HERE, '../vite.config.ts'), root: join(HERE, '..'), server: { port: PORT, strictPort: true }, logLevel: 'error' })
await server.listen()
const browser = await playwright().chromium.launch()
try {
  if (shots) await pictures(browser, shots)
  else await trial(browser, root)
  assert.deepEqual(wrong, [], 'the page reports no error')
} finally {
  await browser.close()
  await server.close()
  rmSync(root, { recursive: true, force: true })
}
