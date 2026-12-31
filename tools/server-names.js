// Tells, before any server starts, which names of ours a pack server will not know (called by tools/id-check.js).
//
// A pack server looks every name of the pack's scripts and data up in its registries, tags, recipes and loot tables
// (tools/headless-test.js). A name that none of them holds, such as a Stint sequence, a client model or a sound of
// sounds.json, must stand on its list, or the run fails there: by the words `# held by nothing: <what it is>` behind it in
// an extra-ids file, or under ignoreIds in tools/headless-test.d/.
//
// So each name of ours (faetouched, kubejs, a suite mod) that the server will look up needs one of these:
//   - a dump of reference/dumps/ has it, or the server's list, or modNames;
//   - something in this repository puts it where the server looks: see `held`;
//   - its line in an extra-ids file says which registry holds it: `faetouched:thing  # held by minecraft:item`.
// Standing in an extra-ids file without such words is not enough: those lists hold names of both kinds. Other mods' names are not asked:
// what their jars hold can't be read here, and what stands in an extra-ids file was looked up there.
'use strict';

const fs = require('fs');
const path = require('path');
const server = require('./headless-test');

const OURS = ['faetouched', 'kubejs'];

// The data folders whose files the game puts into a registry, or loads as recipes or loot tables.
const HELD_FOLDERS = [
  'recipe', 'loot_table', 'banner_pattern', 'chat_type', 'damage_type', 'dimension', 'dimension_type', 'enchantment', 'enchantment_provider', 'instrument',
  'jukebox_song', 'painting_variant', 'trim_material', 'trim_pattern', 'wolf_variant', 'worldgen/[a-z_]+(?:/[a-z_]+list)?', 'neoforge/(?:biome|structure)_modifier',
  'lithostitched/[a-z_]+', 'lode/(?:vein|rod)',
].join('|');
const DATA_FILE = /^(?:minecraft\/(?:kubejs|datapacks\/[^/]+)|suite\/[^/]+\/src\/main\/resources)\/data\/([^/]+)\/(.+)\.json$/;
const HELD_FILE = new RegExp(`^(?:${HELD_FOLDERS})/(.+)$`);
const TESTS = `minecraft/kubejs/server_scripts/${server.TEST_FILES}`;
const QUOTED = /(["'])([a-z0-9_.-]+:[a-z0-9_./-]+)\1/g;

// Every name that a file of ours puts where the server looks. files: paths from the root; read(file): its text.
function held(files, read) {
  const out = new Set();
  const carried = [];
  const written = new Set();
  for (const f of files) {
    let m = DATA_FILE.exec(f);
    if (m) {
      const [, ns, rest] = m;
      const parts = rest.split('/');
      const thing = HELD_FILE.exec(rest);
      if (parts[0] === 'tags') for (let i = 2; i < parts.length; i++) out.add(`${ns}:${parts.slice(i).join('/')}`);
      else if (thing) out.add(`${ns}:${thing[1]}`);
      else if (rest.startsWith('effluvia/gas/')) out.add(`${ns}:${rest.slice(13)}`).add(`${ns}:flowing_${rest.slice(13)}`); // named after its fluid
      else if (rest.startsWith('qualia/carry/')) carried.push(`${ns}:${rest.slice(13)}`); // named after its recipe
      else if (parts.length === 1) for (const id of read(f).matchAll(/"id"\s*:\s*"([a-z0-9_.-]+:[a-z0-9_./-]+)"/g)) out.add(id[1]); // a table whose recipes a script makes
      continue;
    }
    // What has a look or a name in the game is a block, an item, an entity...
    m = /\/assets\/([^/]+)\/(?:blockstates|models\/item)\/(.+)\.json$/.exec(f);
    if (m) out.add(`${m[1]}:${m[2]}`);
    else if (/\/assets\/[^/]+\/lang\/en_us\.json$/.test(f)) {
      for (const k of read(f).matchAll(/"(?:item|block|entity|effect|enchantment|fluid|fluid_type|attribute)\.([a-z0-9_]+)\.([a-z0-9_/]+)"\s*:/g)) out.add(`${k[1]}:${k[2]}`);
    } else if (/^minecraft\/kubejs\/(?:startup|server)_scripts\/.*\.js$/.test(f)) scriptNames(read(f), out, f.startsWith(TESTS), written);
    else if (/^suite\/[^/]+\/src\/main\/java\/.*\.java$/.test(f)) javaNames(read(f), f.split('/')[1], out);
  }
  for (const id of carried) if (written.has(id)) out.add(id);
  return out;
}

// A script gives a name to a thing (create), a recipe (id) or a tag (add, in a script that changes tags). One behind a
// gate makes nothing on a plain server, and a test only looks, so neither counts. written: every name such a script says.
function scriptNames(text, out, isTest, written) {
  if (isTest || server.GATES.some((g) => text.includes(g))) return;
  for (const m of text.matchAll(QUOTED)) written.add(m[2]);
  const vars = new Map([...text.matchAll(/\b(?:var|let|const)\s+(\w+)\s*=\s*(["'])([a-z0-9_.-]+:[a-z0-9_./-]+)\2/g)].map((m) => [m[1], m[3]]));
  const calls = /\bServerEvents\.tags\(/.test(text) ? 'create|createCustom|id|add' : 'create|createCustom|id';
  for (const m of text.matchAll(new RegExp(`\\.(?:${calls})\\(\\s*(?:(["'])([a-z0-9_.-]+:[a-z0-9_./-]+)\\1|(\\w+))\\s*[,)]`, 'g'))) {
    const id = m[2] || vars.get(m[3]);
    if (id) out.add(id);
  }
}

// What a suite mod registers: <a DeferredRegister>.register...("name"), and a registry of its own.
function javaNames(text, mod, out) {
  const own = [...text.matchAll(/\bDeferredRegister(?:\.\w+)?(?:<[^;=]*>)?\s+(\w+)\s*=/g)].map((m) => m[1]);
  if (own.length) for (const m of text.matchAll(new RegExp(`\\b(?:${own.join('|')})\\s*\\.\\s*register\\w*\\(\\s*"([a-z0-9_./-]+)"`, 'g'))) out.add(`${mod}:${m[1]}`);
  for (const m of text.matchAll(/\bcreateRegistryKey\([^;]*?"([a-z0-9_./-]+)"\s*\)/g)) out.add(`${mod}:${m[1]}`);
}

// The names of ours a pack server will look up and not know: [{ id, file, list }], list being the file it stands in or goes into.
// files: every path git knows under minecraft/kubejs, minecraft/datapacks and suite; read(file): its text; dumps: the
// names of the game's own export; said: Map of name -> the extra-ids file it stands in and whether its line names a
// registry, { file, held }; overrides: the server's lists (readOverrides).
function unknownToServer({ files, read, dumps, said, overrides }) {
  const { ignoreIds = {}, modNames = {} } = overrides;
  const mods = new Set(files.map((f) => /^suite\/([^/]+)\/src\//.exec(f)).filter(Boolean).map((m) => m[1]));
  const ours = new Set([...OURS, ...mods]);
  const pack = files.filter((f) => /^minecraft\/(?:kubejs|datapacks)\//.test(f)).map((f) => f.slice('minecraft/'.length));
  const view = { list: (top) => pack.filter((f) => f.startsWith(`${top}/`)), read: (f) => read(`minecraft/${f}`) };
  const isJava = (f) => f.endsWith('.java');
  const known = held(files.filter((f) => !isJava(f)), read);
  for (const id of dumps) known.add(id);
  for (const [id, s] of said) if (s.held) known.add(id);
  const found = server.resolveIds(server.collectPackIds(view), { ids: known, tags: known }, ours, new Set(), Object.keys(ignoreIds), [server.TEST_DIM], modNames, server.packParts(view, modNames));
  // A mod's source is read only when a name of its own is still open: all of them take a second.
  const open = new Set(found.unresolved.map((u) => u.id.replace(/^#/, '').split(':')[0]));
  const registered = held(files.filter((f) => isJava(f) && open.has(f.split('/')[1])), read);
  return found.unresolved.filter((u) => !registered.has(u.id.replace(/^#/, ''))).map(({ id, files: where }) => {
    const bare = id.replace(/^#/, '');
    const s = said.get(bare);
    const list = s ? s.file : `extra-ids-${mods.has(bare.split(':')[0]) ? bare.split(':')[0] : '<mod or system>'}.txt`;
    return { id, file: `minecraft/${where[0]}`, list: `reference/dumps/${list}` };
  });
}

// The same as errors of id-check.js, for the pack at root. files: as above.
function checkServerNames(root, overrides, files) {
  const dir = path.join(root, 'reference', 'dumps');
  const dumps = new Set();
  const said = new Map();
  for (const name of fs.existsSync(dir) ? fs.readdirSync(dir).filter((f) => f.endsWith('.txt') && f !== 'extra-assets.txt') : []) {
    for (const line of fs.readFileSync(path.join(dir, name), 'utf8').split(/\r?\n/)) {
      const id = /^#?([a-z0-9_.-]+:[a-z0-9_./-]+)(?=\s|$)/.exec(line.trim());
      if (!id || (line.startsWith('#') && name !== 'tag-names.txt')) continue;
      if (!name.startsWith('extra-ids')) dumps.add(id[1]);
      else if (!said.has(id[1]) || !said.get(id[1]).held) said.set(id[1], { file: name, held: /\s#\s*held by (?!no(?:thing)?\b)[a-z]/.test(line) });
    }
  }
  const texts = new Map();
  const read = (f) => { if (!texts.has(f)) texts.set(f, fs.readFileSync(path.join(root, f), 'utf8').replace(/^\uFEFF/, '')); return texts.get(f); };
  return unknownToServer({ files, read, dumps, said, overrides }).map(({ id, file, list }) => ({
    file,
    line: read(file).split('\n').findIndex((l) => l.includes(id)) + 1,
    id,
    reason: `as far as this repository shows, no registry holds it, and a pack server would fail on it. Say what it is on its line in ${list}: "${id.replace(/^#/, '')}  # held by nothing: <what it is>", or, if a registry does hold it, "# held by minecraft:item"`,
  }));
}

module.exports = { checkServerNames, unknownToServer, held };
