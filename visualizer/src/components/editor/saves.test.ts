// Saving and taking back, on a small folder with a small editor's rules, and the requests that ask for them.
import assert from 'node:assert/strict'
import fs, { existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { createServer, request } from 'node:http'
import { createRequire, syncBuiltinESMExports } from 'node:module'
import type { AddressInfo } from 'node:net'
import { dirname, join } from 'node:path'
import test from 'node:test'
import { isChanges, keptSaves, saveFiles, takeBack, type Desk, type FileChange, type SaveAnswer } from './saves.ts'
import { editorHandler, editorPlugin } from './server.ts'

const { tempDir } = createRequire(import.meta.url)('../../../../tools/temp.js') as { tempDir(prefix: string): string }

const A = 'data/a.json'
const B = 'data/deep/b.json'
const C = 'data/c.json'
/** Two files in a folder of their own. The editor writes under data/ alone, and refuses a text with "bad" in it. */
function inFolder(run: (desk: Desk, at: { read(file: string): string | null; write(file: string, text: string): void; all(): Record<string, string> }) => void | Promise<void>): Promise<void> {
  const root = tempDir('editor-saves-')
  const desk: Desk = {
    root,
    name: 'test',
    mayWrite: (file) => /^data\/([a-z]+\/)*[a-z]+\.json$/.test(file),
    judge: (changes) => (changes.some((c) => c.after?.includes('bad')) ? { status: 422, error: 'a bad text.' } : null),
    warn: () => (changes) => changes.filter((c) => c.after === null).map((c) => `${c.file} would be missed`),
  }
  const read = (file: string) => (existsSync(join(root, file)) ? readFileSync(join(root, file), 'utf8') : null)
  const write = (file: string, text: string) => {
    mkdirSync(dirname(join(root, file)), { recursive: true })
    writeFileSync(join(root, file), text)
  }
  const all = () => Object.fromEntries(readdirSync(join(root, 'data'), { recursive: true, encoding: 'utf8' }).filter((f) => f.includes('.')).toSorted().map((f) => [f.replaceAll('\\', '/'), read(`data/${f}`)!]))
  // A mark at the start, Windows' line ends, no last line end: whatever stands there comes back to the byte.
  write(A, '\uFEFF{ "a": 1 }\r\n')
  write(B, '{"b":1}')
  return (async () => run(desk, { read, write, all }))().finally(() => rmSync(root, { recursive: true, force: true }))
}
const refused = (a: SaveAnswer, status: number): string => {
  assert.ok(!a.ok && a.status === status, `refused with ${status}: ${JSON.stringify(a)}`)
  return a.error
}
/** Runs with some of Node's file functions failing, as they do where another program holds a file open. */
function failing(with_: Partial<typeof fs>, run: () => void): void {
  const before = Object.fromEntries(Object.keys(with_).map((k) => [k, fs[k as keyof typeof fs]]))
  Object.assign(fs, with_)
  syncBuiltinESMExports()
  try {
    run()
  } finally {
    Object.assign(fs, before)
    syncBuiltinESMExports()
  }
}
const denied = () => Object.assign(new Error('EPERM: operation not permitted'), { code: 'EPERM' })

test('only a list of files is a save', () => {
  const good = { file: 'a', before: null, after: 'b' }
  assert.ok(isChanges([good]))
  for (const no of [[good, 'a'], null, {}, [], [null], ['a'], [{ file: 'a', before: null }], [{ file: 1, before: null, after: 'x' }], [{ file: 'a', before: 1, after: null }], [{ file: 'a', before: null, after: null }]]) assert.ok(!isChanges(no), JSON.stringify(no)?.slice(0, 80))
})

test('a save writes every file or none, and is refused where it may not write, where a file changed, and where the editor says no', () =>
  inFolder((desk, { read, write, all }) => {
    const was = all()
    const a: FileChange = { file: A, before: read(A), after: '{ "a": 2 }' }
    assert.match(refused(saveFiles(desk, 'all'), 400), /no list of files/)
    for (const file of ['AGENTS.md', 'data/../AGENTS.json', '../x.json', 'data/X.json', '/data/a.json', 'data\\a.json']) assert.match(refused(saveFiles(desk, [a, { file, before: null, after: 'x' }]), 400), /the editor does not write/, file)
    assert.match(refused(saveFiles(desk, [a, a]), 400), /twice/)
    assert.match(refused(saveFiles(desk, [a, { file: B, before: '{"b":1}', after: 'bad' }]), 422), /^Nothing was saved: a bad text\.$/)
    assert.deepEqual(all(), was)
    assert.deepEqual(keptSaves(desk), [], 'and nothing is kept of what was not saved')

    write(B, '{"b":9}')
    const stale = saveFiles(desk, [a, { file: B, before: '{"b":1}', after: null }, { file: C, before: 'there', after: 'x' }])
    assert.match(refused(stale, 409), /b\.json, data\/c\.json changed on disk since the page read them/)
    assert.deepEqual(!stale.ok && stale.stale, [B, C])
    assert.equal(read(A), was['a.json'])

    assert.deepEqual(saveFiles(desk, [a, { file: B, before: '{"b":9}', after: null }, { file: 'data/new/one.json', before: null, after: 'new' }]), { ok: true })
    assert.deepEqual(all(), { 'a.json': '{ "a": 2 }', 'new/one.json': 'new' })
  }))

test('a hand that changes a file while the save is being checked keeps its change', () =>
  inFolder((desk, { read, write, all }) => {
    const slow: Desk = { ...desk, judge: () => (write(B, 'by hand'), null) }
    const answer = saveFiles(slow, [{ file: A, before: read(A), after: 'aa' }, { file: B, before: read(B), after: 'bb' }])
    assert.match(refused(answer, 409), /deep\/b\.json changed on disk/)
    assert.deepEqual([read(B), read(A) === 'aa', Object.keys(all()).length, keptSaves(desk)], ['by hand', false, 2, []])
  }))

test('a file that is not UTF-8 is left alone, for a text would lose its bytes', () =>
  inFolder((desk, { read }) => {
    const bytes = Buffer.from([0x22, 0xe9, 0x22])
    writeFileSync(join(desk.root, C), bytes)
    assert.match(refused(saveFiles(desk, [{ file: C, before: read(C), after: 'cc' }]), 422), /c\.json holds letters that are not UTF-8/)
    assert.ok(readFileSync(join(desk.root, C)).equals(bytes))
  }))

test('a save is taken back to the byte, once nothing has touched its files since; and that can be taken back too', () =>
  inFolder((desk, { read, write, all }) => {
    const was = all()
    assert.ok(saveFiles(desk, [{ file: A, before: read(A), after: '{ "a": 2 }' }, { file: B, before: read(B), after: null }, { file: C, before: null, after: 'c' }]).ok)
    const first = all()
    assert.ok(saveFiles(desk, [{ file: C, before: 'c', after: 'cc' }]).ok)

    // The older one's file changed again, by the newer one.
    let [newer, older] = keptSaves(desk)
    assert.deepEqual([newer!.moved, older!.moved, older!.back], [[], [C], []])
    assert.deepEqual(older!.files, [{ file: A, how: 'changed' }, { file: B, how: 'gone' }, { file: C, how: 'new' }])
    assert.match(refused(takeBack(desk, older!.id), 409), /^Nothing was taken back: data\/c\.json changed again since that save/)

    assert.deepEqual(newer!.back, [{ file: C, before: 'cc', after: 'c' }])
    assert.deepEqual(takeBack(desk, newer!.id), { ok: true })
    assert.deepEqual(all(), first)
    ;[, , older] = keptSaves(desk)
    assert.deepEqual([older!.moved, older!.warnings], [[], [`${C} would be missed`]], 'free again, and said what follows')
    assert.deepEqual(takeBack(desk, older!.id), { ok: true })
    assert.deepEqual(all(), was)

    const [back] = keptSaves(desk)
    assert.equal(back!.tookBack, older!.time)
    assert.deepEqual(takeBack(desk, back!.id), { ok: true })
    assert.deepEqual(all(), first)

    // A hand's change is never written over.
    write(A, 'by hand')
    refused(takeBack(desk, keptSaves(desk)[0]!.id), 409)
    assert.equal(read(A), 'by hand')
  }))

test('what stood there comes back even where the editor would not write it; only an ID it gave out names a save', () =>
  inFolder((desk, { read, write }) => {
    write(C, 'bad already')
    assert.ok(saveFiles(desk, [{ file: C, before: 'bad already', after: 'good' }]).ok)
    writeFileSync(join(desk.root, 'visualizer/.saves/test/note.json'), '{ "files": "none" }')
    writeFileSync(join(desk.root, 'visualizer/.saves/test/00000009_torn.json'), '{ "files": [')
    for (const id of ['note', '00000009_torn', '../../../data/a', '', undefined, 1]) assert.match(refused(takeBack(desk, id), 404), /no longer kept/, String(id))
    assert.equal(keptSaves(desk).length, 1)
    refused(takeBack({ ...desk, mayWrite: () => false }, keptSaves(desk)[0]!.id), 400)
    for (const warn of [() => { throw new Error('a torn schema') }, () => () => { throw new Error('a torn schema') }]) assert.deepEqual(keptSaves({ ...desk, warn })[0]!.warnings, ['What would be wrong then can’t be said: a torn schema'], 'and it can be taken back all the same')
    assert.ok(takeBack(desk, keptSaves(desk)[0]!.id).ok)
    assert.equal(read(C), 'bad already')
    assert.ok(readdirSync(join(desk.root, 'visualizer/.saves/test')).some((f) => f.startsWith('00000010_')), 'counted on past the one that can’t be read')
  }))

test('a hundred saves are kept, and the last twenty are shown', () =>
  inFolder((desk) => {
    for (let i = 0; i < 103; i++) assert.ok(saveFiles(desk, [{ file: C, before: i === 0 ? null : `${i - 1}`, after: `${i}` }]).ok)
    const kept = readdirSync(join(desk.root, 'visualizer/.saves/test')).toSorted()
    assert.deepEqual([kept.length, kept[0]!.slice(0, 9), kept.at(-1)!.slice(0, 9)], [100, '00000004_', '00000103_'])
    const shown = keptSaves(desk)
    assert.deepEqual([shown.length, shown[0]!.back[0]!.after], [20, '101'])
    assert.ok(shown.slice(1).every((s) => s.moved.length === 1))
  }))

test('a save stopped half way puts the others back; one that can’t be put back is named, and its text is kept', () =>
  inFolder((desk, { read, all }) => {
    const was = all()
    const changes: FileChange[] = [{ file: A, before: read(A), after: 'aa' }, { file: C, before: null, after: 'cc' }, { file: B, before: read(B), after: 'bb' }]
    const { renameSync, writeFileSync: write } = fs
    const held = ((from: string, to: string) => {
      if (to.endsWith('b.json')) throw denied()
      renameSync(from, to)
    }) as typeof renameSync
    failing({ renameSync: held }, () => assert.match(refused(saveFiles(desk, changes), 500), /^Nothing was saved: data\/deep\/b\.json can't be written; perhaps another program holds it open \(EPERM/))
    assert.deepEqual([all(), keptSaves(desk)], [was, []])

    // What goes goes last: where a text can't be written, no file has gone yet.
    const { rmSync: remove } = fs
    const removed: string[] = []
    const watched = ((file: string, how?: object) => {
      if (file.endsWith('a.json')) removed.push(file)
      remove(file, how)
    }) as typeof remove
    failing({ renameSync: held, rmSync: watched }, () => refused(saveFiles(desk, [{ file: A, before: read(A), after: null }, changes[2]!]), 500))
    assert.deepEqual([all(), removed], [was, []])

    // A file that goes and can't: what was written before it comes back, and what had gone.
    const stays = ((file: string, how?: object) => {
      if (file.endsWith('b.json')) throw denied()
      remove(file, how)
    }) as typeof remove
    failing({ rmSync: stays }, () => refused(saveFiles(desk, [changes[0]!, { file: B, before: read(B), after: null }]), 500))
    assert.deepEqual([all(), keptSaves(desk)], [was, []])
    failing({ rmSync: stays }, () => refused(saveFiles(desk, [{ file: A, before: read(A), after: null }, { file: B, before: read(B), after: null }]), 500))
    assert.deepEqual([all(), keptSaves(desk)], [was, []])

    const noBack = ((file: string, text: string, how: 'utf8') => {
      if (file.endsWith('a.json')) throw denied()
      write(file, text, how)
    }) as typeof write
    let error = ''
    failing({ renameSync: held, writeFileSync: noBack }, () => (error = refused(saveFiles(desk, changes), 500)))
    const kept = /could not be put back: data\/a\.json\. What stood there is kept in (visualizer\/\.saves\/test\/\S+\.json)\.$/.exec(error)?.[1]
    assert.ok(kept, error)
    assert.equal((JSON.parse(read(kept)!) as { files: FileChange[] }).files[0]!.before, was['a.json'])
    assert.deepEqual(all(), { ...was, 'a.json': 'aa' }, 'and no text is left lying beside its file')
  }))

test('where what it replaces can’t be kept, nothing is touched', () =>
  inFolder((desk, { read, all }) => {
    const was = all()
    const { writeFileSync: write } = fs
    const full = ((file: string, text: string, how: 'utf8') => {
      if (file.includes('.saves')) throw new Error('ENOSPC')
      write(file, text, how)
    }) as typeof write
    failing({ writeFileSync: full }, () => assert.match(refused(saveFiles(desk, [{ file: A, before: read(A), after: 'aa' }]), 500), /could not be kept \(ENOSPC\)/))
    assert.deepEqual(all(), was)
  }))

test('what a save keeps is no module of the page', () => {
  const desk: Desk = { root: '', name: 'test', mayWrite: () => false, judge: () => null }
  const plugin = editorPlugin({ at: '/__test', desk, load: () => ({}), saved: () => ({}), unwatched: ['**/more.json'] })
  const config = (plugin.config as () => { server: { watch: { ignored: string[] } } })()
  assert.deepEqual(config.server.watch.ignored, ['**/visualizer/.saves/**', '**/more.json'])
})

test('only the page itself may save or take back; the rest of the server is left alone', () =>
  inFolder(async (desk, { read }) => {
    let broken = false
    const handler = editorHandler({
      at: '/__test',
      desk,
      load: () => ({ here: read(A) }),
      saved: () => {
        if (broken) throw new Error('a torn file')
        return { now: read(A) }
      },
    })
    const server = createServer((req, res) => void handler(req as Parameters<typeof handler>[0], res, () => { res.statusCode = 418; res.end('{}') }))
    await new Promise<void>((done) => server.listen(0, '127.0.0.1', done))
    const { port } = server.address() as AddressInfo
    const home = `127.0.0.1:${port}`
    const JSON_TYPE = { 'Content-Type': 'application/json' }
    const ask = (method: string, path: string, headers: Record<string, string> = {}, body = '') =>
      new Promise<{ status: number; body: Record<string, unknown> }>((done, fail) => {
        const req = request({ host: '127.0.0.1', port, method, path, headers }, (res) => {
          let text = ''
          res.on('data', (d: Buffer) => (text += d.toString()))
          res.on('end', () => done({ status: res.statusCode!, body: JSON.parse(text) as Record<string, unknown> }))
        })
        req.on('error', fail)
        req.end(body)
      })
    try {
      const before = read(A)
      const save = (after: string) => JSON.stringify({ changes: [{ file: A, before: read(A), after }] })
      assert.deepEqual(await ask('GET', '/__test?x=1'), { status: 200, body: { here: before } })
      for (const [what, headers] of Object.entries<Record<string, string>>({
        'no origin': JSON_TYPE,
        'another site': { ...JSON_TYPE, Origin: 'https://example.com' },
        'another port of this computer': { ...JSON_TYPE, Origin: 'http://127.0.0.1:1' },
        'a site whose name leads here': { ...JSON_TYPE, Host: `example.com:${port}`, Origin: `http://example.com:${port}` },
        'a name that begins like this computer’s': { ...JSON_TYPE, Host: `localhost.example.com:${port}`, Origin: `http://localhost.example.com:${port}` },
        'a name that ends like it': { ...JSON_TYPE, Host: `not-localhost:${port}`, Origin: `http://not-localhost:${port}` },
        'a plain form': { Origin: `http://${home}`, 'Content-Type': 'text/plain' },
      }))
        for (const path of ['/__test/save', '/__test/take-back']) assert.equal((await ask('POST', path, headers, save('x'))).status, 403, `${what}: ${path}`)
      assert.equal(read(A), before)

      for (const host of [home, `localhost:${port}`, `[::1]:${port}`]) assert.equal((await ask('POST', '/__test/save', { ...JSON_TYPE, Host: host, Origin: `http://${host}` })).status, 400, `${host} is the page, though it sent nothing`)
      const own = { ...JSON_TYPE, Origin: `http://${home}` }
      for (const body of ['', '{', 'null', '[]', '{}']) assert.equal((await ask('POST', '/__test/save', own, body)).status, 400, body)
      assert.equal((await ask('POST', '/__test/save', own, save('x'.repeat(9_000_000)))).status, 413)
      assert.deepEqual(await ask('POST', '/__test/save', own, save('one')), { status: 200, body: { ok: true, now: 'one' } })
      const { saves } = (await ask('GET', '/__test/saves')).body as { saves: { id: string }[] }
      assert.deepEqual(await ask('POST', '/__test/take-back', own, JSON.stringify({ id: saves[0]!.id })), { status: 200, body: { ok: true } })
      assert.equal(read(A), before)
      broken = true
      const answer = await ask('POST', '/__test/save', own, save('two'))
      assert.deepEqual([answer.status, answer.body.error, read(A)], [500, 'The files are saved, but they can’t be read again: a torn file', 'two'])

      for (const [method, path] of [['GET', '/__test/save'], ['POST', '/__test'], ['GET', '/__tests'], ['GET', '/constructor'], ['POST', '/__test/toString']] as const) assert.equal((await ask(method, path, own)).status, 418, `${method} ${path}`)
    } finally {
      server.close()
    }
  }))

test('a file held open for a moment is tried again; any other failure is not', () =>
  inFolder((desk, at) => {
    const rename = fs.renameSync
    let tries = 0
    const held = (n: number, code: string) => ((from: string, to: string) => {
      if (++tries <= n) throw Object.assign(new Error('held'), { code })
      rename(from, to)
    }) as typeof fs.renameSync
    failing({ renameSync: held(3, 'EBUSY') }, () => assert.deepEqual(saveFiles(desk, [{ file: B, before: '{"b":1}', after: '{"b":2}' }]), { ok: true }))
    assert.equal(tries, 4)
    tries = 0
    failing({ renameSync: held(1, 'ENOSPC') }, () => refused(saveFiles(desk, [{ file: B, before: '{"b":2}', after: '{"b":3}' }]), 500))
    assert.deepEqual([tries, at.read(B)], [1, '{"b":2}'])
  }))

test('live saves of the same files are kept as one, which leads back to where they began', () =>
  inFolder((desk, at) => {
    const save = (before: string | null, after: string, live = true, file = C) => assert.deepEqual(saveFiles(desk, [{ file, before, after }], live), { ok: true })
    const kept = () => keptSaves(desk).map((s) => s.back.map((c) => [c.before, c.after]))
    save(null, '1', false)
    save('1', '2')
    save('2', '3')
    save('3', '4')
    assert.deepEqual(kept(), [[['4', '1']], []], 'the save by hand stays one of its own')
    // Another file, or a save by hand, ends the run.
    save('{"b":1}', '{"b":2}', true, B)
    save('4', '5')
    assert.equal(kept().length, 4)
    save('5', '6', false)
    save('6', '7')
    assert.equal(kept().length, 6)
    // Back where it began: nothing to take back.
    save('7', '6')
    assert.deepEqual(kept()[0], [['6', '5']])
    assert.equal(kept().length, 5)
    assert.deepEqual(takeBack(desk, keptSaves(desk)[0]!.id), { ok: true })
    assert.equal(at.read(C), '5')

    // What a hand wrote between two live saves stays the way back of the second.
    save('5', '8')
    at.write(C, 'by hand')
    save('by hand', '9')
    assert.deepEqual(kept()[0], [['9', 'by hand']])
    // So does work of long ago.
    const folder = join(desk.root, 'visualizer/.saves/test')
    const last = join(folder, readdirSync(folder).toSorted().at(-1)!)
    writeFileSync(last, readFileSync(last, 'utf8').replace(/"time": "[^"]*"/, `"time": "${new Date(Date.now() - 11 * 60_000).toISOString()}"`))
    save('9', '10')
    assert.deepEqual(kept()[0], [['10', '9']])
  }))
