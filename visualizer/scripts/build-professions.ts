// Builds public/data/professions.json alone (B-040), without the game's export:
// the professions design changes far more often than the pack. `npm run data`
// builds it too. Reads names.json from the last full build, if there is one,
// for the links into the other tabs.
//
// Run: npm run data:professions
//      PROFESSIONS_DIR=<folder> npm run data:professions   (another copy of prototypes/professions/)
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { buildProfessions, professionsDir } from './lib/professions.ts'

const APP = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const REPO = path.resolve(APP, '..')
const OUT = path.join(APP, 'public', 'data')

const namesFile = path.join(OUT, 'names.json')
const names = fs.existsSync(namesFile) ? (JSON.parse(fs.readFileSync(namesFile, 'utf8')) as Record<string, string>) : {}
if (!fs.existsSync(namesFile)) console.warn('warning: no public/data/names.json yet (run `npm run data`): no links into the other tabs')

const dir = professionsDir(REPO)
const { file, warnings } = buildProfessions(dir, REPO, names)
fs.mkdirSync(OUT, { recursive: true })
fs.writeFileSync(path.join(OUT, 'professions.json'), JSON.stringify(file))
console.log(`Built professions.json from ${dir}: ${file.primaries.length} primaries, ${file.chains.length} chains, ${file.materials.length} materials, ${file.signatures.length} signatures`)
if (file.missing.length) console.log(`missing: ${file.missing.join(', ')}`)
for (const w of warnings) console.warn('warning: ' + w)
