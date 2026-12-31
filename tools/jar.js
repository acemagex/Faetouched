// Reads mod jars without the traps of unzip, strings and a missing javap. Every
// search says how many entries it looked at, so an empty result can't pass for
// a clean scan. Search also opens gzipped entries and nested archives.
//
//   node tools/jar.js list  <mod> [regex]   the jar's own entries, filtered
//   node tools/jar.js read  <mod> <entry>   print one of them
//   node tools/jar.js class <mod> <class>   javap -c -p (a.b.C or a/b/C)
//   node tools/jar.js grep  <mod> <regex>   search entry names and contents
//   node tools/jar.js grep  --all <regex>   the same over every mod
//
// <mod> is a path to a jar, a whole file name, or the start of one in
// minecraft/mods, disabled jars included. The classes of a mod whose developer
// refuses it (closed-jars.js) stay closed: class says why, grep names the jar. A name matching two jars is an error,
// never a guess. Exit 0: found. 1: nothing found. 2: couldn't look, or nothing
// found with entries skipped, which proves nothing.
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const { spawnSync } = require('child_process');
const { prismPath } = require('./prism-data.js');
const { closedWhy } = require('./closed-jars.js');

// The mods folder: this checkout's, or, in a task worktree (which has no jars,
// since they aren't in git), the main folder's, found through git's common
// directory (B-056: a delegated builder works in a worktree). Read-only either way.
function modsFolder(root = path.join(__dirname, '..')) {
  const own = path.join(root, 'minecraft', 'mods');
  const hasJars = (dir) => { try { return fs.readdirSync(dir).some((f) => JAR.test(f)); } catch { return false; } };
  if (hasJars(own)) return own;
  try {
    const common = spawnSync('git', ['-C', root, 'rev-parse', '--path-format=absolute', '--git-common-dir'], { encoding: 'utf8' });
    const main = common.status === 0 ? path.join(path.dirname(common.stdout.trim()), 'minecraft', 'mods') : '';
    if (main && path.resolve(main) !== path.resolve(own) && hasJars(main)) return main;
  } catch { /* no git: keep this checkout's folder */ }
  return own;
}
let modsCache = '';
const MODS = () => modsCache || (modsCache = modsFolder());
const JAR = /\.jar(\.disabled)?$/i;

// The central directory, read directly: it lists every entry, at any depth.
function readEntries(buf) {
  let end = -1;
  for (let i = buf.length - 22; i >= 0 && i >= buf.length - 22 - 65535; i--) {
    if (buf.readUInt32LE(i) === 0x06054b50) {
      end = i;
      break;
    }
  }
  if (end < 0) throw new Error('not a zip file');
  const count = buf.readUInt16LE(end + 10);
  const offset = buf.readUInt32LE(end + 16);
  if (count === 0xffff || offset === 0xffffffff) throw new Error('zip64 archives are not supported');
  const entries = [];
  let p = offset;
  for (let i = 0; i < count; i++) {
    if (buf.readUInt32LE(p) !== 0x02014b50) throw new Error(`bad central directory at entry ${i}`);
    const nameLength = buf.readUInt16LE(p + 28);
    entries.push({
      name: buf.toString('utf8', p + 46, p + 46 + nameLength),
      method: buf.readUInt16LE(p + 10),
      packed: buf.readUInt32LE(p + 20),
      size: buf.readUInt32LE(p + 24),
      start: buf.readUInt32LE(p + 42),
    });
    p += 46 + nameLength + buf.readUInt16LE(p + 30) + buf.readUInt16LE(p + 32);
  }
  return entries;
}

function readEntry(buf, entry) {
  const data = entry.start + 30 + buf.readUInt16LE(entry.start + 26) + buf.readUInt16LE(entry.start + 28);
  const packed = buf.subarray(data, data + entry.packed);
  if (entry.method === 0) return packed;
  if (entry.method === 8) return zlib.inflateRawSync(packed);
  throw new Error(`${entry.name}: compression method ${entry.method} is not supported`);
}

// A name matching two jars is refused: a loose match once read the wrong mod.
function findJar(mod, folder = MODS()) {
  if (fs.existsSync(mod) && fs.statSync(mod).isFile()) return mod;
  const jars = fs.readdirSync(folder).filter((f) => JAR.test(f));
  const want = mod.toLowerCase();
  const exact = jars.filter((f) => f.toLowerCase() === want);
  if (exact.length === 1) return path.join(folder, exact[0]);
  const hits = jars.filter((f) => {
    const name = f.toLowerCase();
    return name.startsWith(want) && !/[a-z]/.test(name[want.length] || '');
  });
  if (hits.length === 1) return path.join(folder, hits[0]);
  if (hits.length === 0) {
    const cut = jars.filter((f) => f.toLowerCase().startsWith(want));
    throw new Error(`no jar in ${folder} starts with "${mod}"${cut.length ? ` as a whole word; it begins the name of ${cut.slice(0, 4).join(', ')}` : ''}`);
  }
  throw new Error(`"${mod}" matches ${hits.length} jars: ${hits.join(', ')}`);
}

// Mods ship gzip that strict readers refuse. BWG's structures stop on a sync
// flush (`00 00 ff ff`) with no final block or trailer, so that exact ending is
// accepted; any other stream must finish, so a file cut short fails and is
// reported, not read as whole. Two of Twilight Forest's have bytes after the
// trailer: with no optional header fields the stream starts at byte 10, and a
// raw read ignores what follows its end. A second gzip member would be ignored
// too; no entry in the pack has one.
function gunzip(data) {
  if (data[2] !== 8) throw new Error('gzip method is not deflate');
  const synced = data.length > 4 && data.readUInt32BE(data.length - 4) === 0xffff;
  const finishFlush = synced ? zlib.constants.Z_SYNC_FLUSH : zlib.constants.Z_FINISH;
  if (data[3] === 0) return zlib.inflateRawSync(data.subarray(10), { finishFlush });
  return zlib.gunzipSync(data, { finishFlush });
}

// A search's regex: `^` and `$` work on each line of a text file.
const searchRegex = (source) => new RegExp(source, 'm');

// Found, nothing found, or couldn't look: entries skipped leave a miss unproven.
const grepExit = (hits, skipped) => (hits ? 0 : skipped ? 2 : 1);

// Searches one archive and those inside it. Returns entries looked at, so the
// caller can tell "searched and found nothing" from "searched nothing". What an
// entry is comes from its bytes, not its name: `.nbt` files are gzipped, and
// nested archives needn't be called `.jar`.
function searchZip(buf, label, regex, hits, shut = undefined) {
  const stats = { entries: 0, jars: 0, skipped: [], unopened: [], closed: [] };
  const why = shut || closedWhy(buf);
  if (why && !shut) stats.closed.push(`${label}: ${why}`);
  for (const entry of readEntries(buf)) {
    if (entry.name.endsWith('/') || (why && entry.name.endsWith('.class'))) continue;
    stats.entries++;
    const where = `${label}!${entry.name}`;
    if (regex.test(entry.name)) hits.push(`${where}: name`);
    let data;
    try {
      data = readEntry(buf, entry);
      if (data[0] === 0x1f && data[1] === 0x8b) data = gunzip(data);
    } catch (err) {
      stats.skipped.push(`${where}: ${err.message}`);
      continue;
    }
    if (data.length > 3 && data.readUInt32LE(0) === 0x04034b50) {
      try {
        const inner = searchZip(data, where, regex, hits, why);
        stats.jars += inner.jars + 1;
        stats.entries += inner.entries;
        stats.skipped.push(...inner.skipped);
        stats.unopened.push(...inner.unopened);
        stats.closed.push(...inner.closed);
        continue;
      } catch (err) {
        // A jar or zip that won't open is a gap in the search. Another format
        // built on zip, such as damaged Krita art in Effortless Building, is
        // named and counted, and its bytes are searched, but what's compressed
        // inside isn't: it stays out of the exit code, or every clean scan of
        // the pack would exit 2.
        if (/\.(jar|zip)$/i.test(entry.name)) {
          stats.skipped.push(`${where}: ${err.message}`);
          continue;
        }
        stats.unopened.push(`${where}: ${err.message}`);
      }
    }
    // latin1 keeps every byte, for class files and NBT; UTF-8 finds text such
    // as a Russian language file, which latin1 would turn to noise.
    const m = regex.exec(data.toString('latin1')) || regex.exec(data.toString('utf8'));
    if (m) hits.push(`${where}: ${m[0].replace(/[\x00-\x1f\x7f]/g, '.').slice(0, 100)}`);
  }
  return stats;
}

function javapPath() {
  const exe = process.platform === 'win32' ? 'javap.exe' : 'javap';
  return prismPath('java', 'java-runtime-delta', 'bin', exe);
}

// Stops at a jar whose code stays closed.
function mayRead(buf, file) {
  const why = closedWhy(buf);
  if (why) throw new Error(`${path.basename(file)} stays closed: ${why}. Its other files can be read, but no class and no jar inside it`);
}

function main(argv) {
  const [command, mod, arg] = argv;
  if (command === 'list' && mod) {
    const entries = readEntries(fs.readFileSync(findJar(mod)));
    const regex = arg ? new RegExp(arg) : null;
    const shown = entries.filter((e) => !regex || regex.test(e.name));
    shown.forEach((e) => console.log(`${String(e.size).padStart(9)}  ${e.name}`));
    console.log(`${shown.length} of ${entries.length} entries`);
    return shown.length ? 0 : 1;
  }
  if (command === 'read' && mod && arg) {
    const buf = fs.readFileSync(findJar(mod));
    const entry = readEntries(buf).find((e) => e.name === arg);
    if (!entry) {
      console.error(`no entry "${arg}": try list`);
      return 1;
    }
    if (/\.(class|jar)$/i.test(arg)) mayRead(buf, findJar(mod));
    process.stdout.write(readEntry(buf, entry));
    return 0;
  }
  if (command === 'class' && mod && arg) {
    mayRead(fs.readFileSync(findJar(mod)), findJar(mod));
    const javap = javapPath();
    if (!fs.existsSync(javap)) throw new Error(`no javap at ${javap}`);
    const r = spawnSync(javap, ['-c', '-p', '-cp', findJar(mod), arg.replace(/\.class$/, '').replace(/\//g, '.')], { encoding: 'utf8', maxBuffer: 1 << 28 });
    process.stdout.write(r.stdout || '');
    process.stderr.write(r.stderr || '');
    return r.status === 0 ? 0 : 1;
  }
  if (command === 'grep' && mod && arg) {
    const regex = searchRegex(arg);
    const jars = mod === '--all' ? fs.readdirSync(MODS()).filter((f) => JAR.test(f)).map((f) => path.join(MODS(), f)) : [findJar(mod)];
    const hits = [];
    const total = { entries: 0, jars: 0, skipped: [], unopened: [], closed: [] };
    for (const jar of jars) {
      try {
        const s = searchZip(fs.readFileSync(jar), path.basename(jar), regex, hits);
        total.entries += s.entries;
        total.jars += s.jars;
        total.skipped.push(...s.skipped);
        total.unopened.push(...s.unopened);
        total.closed.push(...s.closed);
      } catch (err) {
        total.skipped.push(`${path.basename(jar)}: ${err.message}`);
      }
    }
    hits.forEach((h) => console.log(h));
    total.skipped.forEach((s) => console.log(`SKIPPED ${s}`));
    total.unopened.forEach((s) => console.log(`NOT OPENED ${s}`));
    total.closed.forEach((s) => console.log(`LEFT CLOSED, classes not searched ${s}`));
    console.log(`${hits.length} hits in ${total.entries} entries of ${jars.length} jars, ${total.jars} nested, ${total.skipped.length} skipped, ${total.unopened.length} not opened, ${total.closed.length} left closed`);
    if (total.entries === 0) throw new Error('searched nothing');
    // Of one mod asked for by name, a miss proves nothing when its classes stayed closed.
    return grepExit(hits.length, total.skipped.length + (mod === '--all' ? 0 : total.closed.length));
  }
  console.error('usage: node tools/jar.js list|read|class|grep <mod> [regex|entry|class]');
  return 2;
}

// Before the start, since closed-jars.js asks for them while this file runs.
module.exports = { modsFolder, findJar, grepExit, readEntries, readEntry, searchRegex, searchZip };

if (require.main === module) {
  try {
    process.exitCode = main(process.argv.slice(2));
  } catch (err) {
    console.error(`jar.js: ${err.message}`);
    process.exitCode = 2;
  }
}
