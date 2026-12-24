// Loaded into every process of the editor tests (tools/test-editors.js): writes down each path of the repository that they
// look at, whether by import or through node:fs, there or not. A listed folder ends in a slash.
import fs from 'node:fs'
import { registerHooks, syncBuiltinESMExports } from 'node:module'
import { join, relative, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const ROOT = resolve(import.meta.dirname, '..')
const seen = new Set()
const append = fs.appendFileSync
const out = join(process.env.EDITOR_TESTS_TRACE, `${process.pid}.txt`)

function note(file, folder = false) {
  if (file instanceof URL) file = fileURLToPath(file)
  if (typeof file !== 'string') return // an open file's number, whose opening was seen
  const path = relative(ROOT, resolve(file)).replaceAll('\\', '/')
  if (path.startsWith('../') || /^[A-Za-z]:/.test(path) || path === '..') return
  const line = folder ? `${path}/` : path
  if (seen.has(line)) return
  seen.add(line)
  append(out, `${line}\n`) // at once: a test process may end without a last event
}

const FOLDERS = ['readdirSync', 'readdir', 'opendirSync', 'opendir', 'cpSync', 'cp', 'watch']
const FILES = ['readFileSync', 'readFile', 'existsSync', 'exists', 'statSync', 'stat', 'lstatSync', 'lstat', 'accessSync', 'access', 'openSync', 'open', 'copyFileSync', 'copyFile', 'createReadStream', 'realpathSync', 'realpath']
for (const [names, folder] of [[FOLDERS, true], [FILES, false]])
  for (const on of [fs, fs.promises])
    for (const name of names) {
      const was = on[name]
      if (typeof was !== 'function') continue
      on[name] = Object.assign(function (file, ...rest) {
        note(file, folder)
        return was.call(this, file, ...rest)
      }, was)
    }
syncBuiltinESMExports()

registerHooks({
  load(url, context, next) {
    if (url.startsWith('file:')) note(new URL(url.split('?')[0]))
    return next(url, context)
  },
})
