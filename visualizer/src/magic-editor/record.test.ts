// What Cantrip's tests check of the editor must be what the editor says today.
import assert from 'node:assert/strict'
import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import test from 'node:test'
import { RECORDED, RECORDINGS, ROOT } from './record.ts'

const AGAIN = 'Run node visualizer/src/magic-editor/record.ts, then Cantrip’s tests: they say whether the mod agrees.'
const folder = join(ROOT, RECORDED)

for (const [what, make] of Object.entries(RECORDINGS))
  test(`what Cantrip's tests read as the editor's ${what} is what it says now`, () => {
    for (const [name, text] of make()) {
      assert.ok(existsSync(join(folder, name)), `${RECORDED}/${name} is missing. ${AGAIN}`)
      const [was, now] = [readFileSync(join(folder, name), 'utf8').split('\n'), text.split('\n')]
      const at = now.findIndex((l, i) => l !== was[i])
      if (at >= 0 || was.length !== now.length) assert.fail(`${RECORDED}/${name}, line ${at + 1}, was recorded as\n  ${was[at]?.slice(0, 400)}\nand is now\n  ${now[at]?.slice(0, 400)}\n${AGAIN}`)
    }
  })

test('nothing else lies in the folder', () => {
  const names = new Set(['verdicts.json', 'staves.json', ...RECORDINGS.made().map(([name]) => name)])
  const there = readdirSync(folder, { recursive: true, encoding: 'utf8' }).map((f) => f.replaceAll('\\', '/')).filter((f) => f.endsWith('.json'))
  assert.deepEqual(there.filter((f) => !names.has(f)), [], AGAIN)
})
