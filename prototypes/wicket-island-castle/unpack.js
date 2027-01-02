// Unpacks the looks of blocks (states, models, pictures) out of the game's jar and the pack's mods into one folder outside git, so
// that the drawer can show every block of the pack. The jars are only read.
//   node prototypes/wicket-island-castle/unpack.js --mods <the mods folder> --game <minecraft-1.21.1-client.jar> [--to <folder>] [--only <part of a jar's name>] [--of <mod,mod,...>]
'use strict';
const fs = require('fs');
const path = require('path');
const { readEntries, readEntry } = require('../../tools/jar.js');

const ROOT = path.join(__dirname, '..', '..');
const WANTED = /^assets\/([^/]+)\/(blockstates\/.+\.json|models\/.+\.json|textures\/.+\.(png|mcmeta)|lang\/en_us\.json)$/;
const SKIP = /^textures\/(gui|entity|mob_effect|particle|painting|models|environment|map|misc|trims|item)\//;

function main() {
  const args = process.argv.slice(2), given = (n, other) => args.includes(n) ? args[args.indexOf(n) + 1] : other;
  const mods = given('--mods'), game = given('--game'), to = given('--to', path.join(ROOT, 'local/temp/assets'));
  if (!mods || !game) throw new Error('say where the mods and the game\'s jar lie: --mods, --game');
  const known = new Set(fs.readFileSync(path.join(ROOT, 'reference/dumps/block.txt'), 'utf8').split(/\r?\n/).filter(Boolean).map((b) => b.split(':')[0]));
  const of = given('--of') && new Set(given('--of').split(',')), jars = [game, ...fs.readdirSync(mods).filter((f) => f.endsWith('.jar') && f.includes(given('--only', ''))).sort().map((f) => path.join(mods, f))];
  let files = 0;
  for (const jar of jars) {
    const buf = fs.readFileSync(jar);
    let n = 0;
    const take = (data, label) => {
      for (const e of readEntries(data)) {
        if (/^META-INF\/jar.*\.jar$/.test(e.name)) {
          take(readEntry(data, e), label + '!' + e.name);
          continue;
        }
        const m = WANTED.exec(e.name);
        // a mod may dress the game's own blocks anew; the game's own look is kept
        if (!m || of && !of.has(m[1]) && !/moonlight|common|bclib/.test(m[1]) || !known.has(m[1]) && !/moonlight|create|common|bclib/.test(m[1]) || SKIP.test(m[2]) && m[1] !== 'minecraft' || m[1] === 'minecraft' && jar !== game) continue;
        const file = path.join(to, m[1], m[2]);
        fs.mkdirSync(path.dirname(file), { recursive: true });
        fs.writeFileSync(file, readEntry(data, e));
        n++;
      }
    };
    take(buf, path.basename(jar));
    files += n;
    if (n) console.log(`${path.basename(jar)}: ${n}`);
  }
  console.log(`${files} files in ${to}`);
}

main();
