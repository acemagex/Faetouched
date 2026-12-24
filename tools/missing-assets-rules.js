// The checks behind tools/missing-assets.js: what a pack of assets names and does
// not have. They work on a "world" (see makeWorld), so the tests can build one
// from a few made-up files, and the tool from every jar the game loads.
//
// Each finding is { kind, id, missing, by, layer, note }:
//   kind     one of KINDS below
//   id       what a player would point at: a block, an item, a sound, a name
//   missing  the file or key that isn't there
//   by       the file or class that names it
//   layer    the pack that holds `by`
const { PART } = require('./class-steps');

// What a missing thing of each kind looks or sounds like in the game, and whether
// the game's own log says so. "start" kinds are loaded at the start, so the log is
// the judge: a finding of ours it does not repeat was made at run time after all.
const KINDS = {
  'blockstate': { see: 'the whole block is the purple and black cube', log: 'start' },
  'block model': { see: 'the block, or one state of it, is the purple and black cube', log: 'start' },
  'item model': { see: 'the item is the purple and black cube', log: 'start' },
  'parent model': { see: 'the model is the purple and black cube', log: 'start' },
  'model texture': { see: 'some faces are purple and black', log: 'start' },
  'texture slot': { see: 'some faces are purple and black', log: 'never' },
  'empty item': { see: 'the item is invisible', log: 'never' },
  'break particles': { see: 'breaking or running over the block throws purple and black bits', log: 'never' },
  'atlas sprite': { see: 'a sprite is purple and black', log: 'start' },
  'particle sprite': { see: 'the particle is purple and black', log: 'start' },
  'sound file': { see: 'the sound is silent, or one of its variants never plays', log: 'start' },
  'sound of an event': { see: 'the sound never plays', log: 'start' },
  'sound event': { see: 'nothing is heard', log: 'when played' },
  'subtitle': { see: 'with subtitles on, a raw key', log: 'never' },
  'name': { see: 'a raw key such as item.mod.thing instead of a name', log: 'never' },
  'particle': { see: 'nothing is thrown, or the file is refused', log: 'never' },
  'block name': { see: "a raw key in Jade, where picking the block gives no named item, and on EMI's Block Drops page, where the block has no item", log: 'never' },
  'text in data': { see: 'a raw key instead of a text', log: 'never' },
  'text in code': { see: 'a raw key instead of a text', log: 'never' },
  'key binding': { see: 'a raw key in the controls screen', log: 'never' },
  'effect icon': { see: 'the effect has a purple and black icon', log: 'never' },
  'painting': { see: 'the painting is purple and black', log: 'never' },
  'trim': { see: 'the trim is purple and black on worn armour', log: 'never' },
  'banner pattern': { see: 'the pattern is purple and black', log: 'never' },
  'worn armour': { see: 'worn armour is purple and black', log: 'when shown' },
  'sign or boat': { see: 'the sign or boat is purple and black', log: 'when shown' },
  'texture in code': { see: 'whatever is drawn with it is purple and black', log: 'when shown' },
  'model in code': { see: 'whatever is drawn with it is not drawn, or the game stops', log: 'when shown' },
  'animation': { see: 'the movement never plays', log: 'when shown' },
  'texture in data': { see: 'whatever is drawn with it is purple and black', log: 'when shown' },
  'font picture': { see: 'letters or symbols are boxes', log: 'start' },
  'shader': { see: 'an effect is not drawn', log: 'start' },
  'animated texture': { see: 'the texture jumps or stands still', log: 'start' },
  'mod logo': { see: 'no picture in the mod list', log: 'when shown' },
  'broken file': { see: 'the game skips the file', log: 'start' },
  'file name': { see: 'the game skips the file', log: 'start' },
};

const ID = /^(?:([a-z0-9_.-]+):)?([a-z0-9_./-]+)$/;

// "stone" -> "minecraft:stone"; undefined for what is no ID.
function fullId(id, space = 'minecraft') {
  const m = typeof id === 'string' && ID.exec(id);
  return m ? `${m[1] || space}:${m[2]}` : undefined;
}
const file = (id, folder, end) => { const [space, path] = id.split(':'); return `assets/${space}/${folder}/${path}${end}`; };
const values = (o) => (Array.isArray(o) ? o : o && typeof o === 'object' ? Object.values(o) : []);

// JSON as the game reads it: a byte-order mark, comments and trailing commas pass.
function looseJson(text) {
  if (text.charCodeAt(0) === 0xfeff) text = text.slice(1);
  try { return JSON.parse(text); } catch { /* the game is laxer: try again without comments and stray commas */ }
  let out = '';
  for (let i = 0; i < text.length;) {
    const c = text[i];
    if (c === '"') {
      let j = i + 1;
      while (j < text.length && text[j] !== '"') j += text.charCodeAt(j) === 92 ? 2 : 1;
      out += [...text.slice(i, j + 1)].map((x) => (x < ' ' ? JSON.stringify(x).slice(1, -1) : x)).join('');
      i = j + 1;
    } else if (c === '/' && text[i + 1] === '/') {
      while (i < text.length && text[i] !== String.fromCharCode(10)) i++;
    } else if (c === '/' && text[i + 1] === '*') {
      i = text.indexOf('*/', i);
      i = i < 0 ? text.length : i + 2;
    } else if (c === ',' && /^\s*[}\]]/.test(text.slice(i + 1, i + 200))) i++;
    else { out += c; i++; }
  }
  try { return JSON.parse(out); } catch (err) {
    // The game stops reading where the first value ends.
    const at = /after JSON at position (\d+)/.exec(err.message);
    if (!at) throw err;
    return JSON.parse(out.slice(0, Number(at[1])));
  }
}

// layers: [{ id, files: Map(path -> { text?, png?, size }), code?: [facts], logo? }], the lowest first.
// registries: { item: Set, block: Set, entity_type: Set, ... }, whatever is known of them.
function makeWorld(layers, registries = {}) {
  const top = new Map();
  layers.forEach((layer) => { for (const [path, entry] of layer.files) top.set(path, { layer, entry }); });
  const parsed = new Map();
  const broken = [];
  const parse = (layer, path, entry) => {
    if (!entry || entry.text === undefined) return undefined;
    const key = `${layer.id}|${path}`;
    if (!parsed.has(key)) {
      let json;
      try { json = looseJson(entry.text); } catch (err) { broken.push({ layer, path, why: err.message.split(String.fromCharCode(10))[0].slice(0, 120) }); }
      parsed.set(key, json);
    }
    return parsed.get(key);
  };
  const world = {
    layers, registries, broken, top,
    has: (path) => top.has(path),
    layerOf: (path) => (top.get(path) || {}).layer,
    entry: (path) => (top.get(path) || {}).entry,
    json: (path) => { const t = top.get(path); return t && parse(t.layer, path, t.entry); },
    stack: (path) => layers.filter((l) => l.files.has(path)).map((layer) => ({ layer, json: parse(layer, path, layer.files.get(path)) })),
    paths: (regex) => [...top.keys()].filter((p) => regex.test(p)),
  };
  return world;
}

// ---- pictures the game packs together ("atlases") -----------------------------------------------------------

function atlases(world) {
  const textures = [];
  for (const path of world.top.keys()) {
    const m = /^assets\/([^/]+)\/textures\/(.+)\.png$/.exec(path);
    if (m) textures.push([m[1], m[2]]);
  }
  const made = new Map();
  const missing = [];
  const sprites = (name) => {
    if (made.has(name)) return made.get(name);
    const set = new Set();
    made.set(name, set);
    for (const { layer, json } of world.stack(`assets/minecraft/atlases/${name}.json`)) {
      for (const s of (json && json.sources) || []) {
        const type = String(s.type).replace(/^minecraft:/, '');
        const need = (res) => {
          const id = fullId(res);
          if (id && world.has(file(id, 'textures', '.png'))) return true;
          missing.push({ kind: 'atlas sprite', id: id || String(res), missing: id ? file(id, 'textures', '.png') : String(res), by: `assets/minecraft/atlases/${name}.json`, layer: layer.id });
          return false;
        };
        if (type === 'directory') {
          const from = `${s.source}/`;
          for (const [space, path] of textures) if (path.startsWith(from)) set.add(`${space}:${s.prefix || ''}${path.slice(from.length)}`);
        } else if (type === 'single') {
          if (need(s.resource)) set.add(fullId(s.sprite || s.resource));
        } else if (type === 'unstitch') {
          if (need(s.resource)) for (const r of s.regions || []) set.add(fullId(r.sprite));
        } else if (type === 'paletted_permutations') {
          need(s.palette_key);
          for (const t of s.textures || []) {
            if (!need(t)) continue;
            for (const [key, palette] of Object.entries(s.permutations || {})) if (need(palette)) set.add(`${fullId(t)}_${key}`);
          }
        } else if (type === 'filter') {
          const p = s.pattern || {};
          for (const id of [...set]) {
            const [space, path] = id.split(':');
            if ((!p.namespace || new RegExp(p.namespace).test(space)) && (!p.path || new RegExp(p.path).test(path))) set.delete(id);
          }
        }
      }
    }
    return set;
  };
  return { sprites, missing };
}

// ---- blocks, items and their models ------------------------------------------------------------------------

const BUILT_IN = /^minecraft:builtin\//;

// The narrow sides of a flat element have no area, so what they are drawn with is never seen.
function hasArea(e, side) {
  if (!Array.isArray(e.from) || !Array.isArray(e.to)) return true;
  const [x, y, z] = e.from.map((v, i) => Math.abs(v - e.to[i]) > 1e-6);
  return { up: x && z, down: x && z, north: x && y, south: x && y, east: y && z, west: y && z }[side] !== false;
}

// Nor is a face that another element of the model stands against and covers whole.
const turned = (e) => !!(e.rotation && e.rotation.angle);
function isHidden(e, side, elements) {
  const axis = { up: 1, down: 1, north: 2, south: 2, east: 0, west: 0 }[side];
  if (axis === undefined || turned(e) || !Array.isArray(e.from) || !Array.isArray(e.to)) return false;
  const outward = side === 'up' || side === 'south' || side === 'east';
  const low = (o, a) => Math.min(o.from[a], o.to[a]);
  const high = (o, a) => Math.max(o.from[a], o.to[a]);
  const at = outward ? high(e, axis) : low(e, axis);
  return elements.some((o) => o !== e && !turned(o) && Array.isArray(o.from) && Array.isArray(o.to)
    && (outward ? low(o, axis) <= at && high(o, axis) > at : high(o, axis) >= at && low(o, axis) < at)
    && [0, 1, 2].every((a) => a === axis || (low(o, a) <= low(e, a) && high(o, a) >= high(e, a))));
}

function modelChecks(world, art, add) {
  const blocks = art.sprites('blocks');
  const chainOf = (id, first) => {
    const chain = first ? [{ id, json: first }] : [];
    let lost;
    for (let at = first ? fullId(first.parent) : id, n = 0; at && n < 40; n++) {
      if (BUILT_IN.test(at)) { chain.push({ id: at, json: {} }); break; }
      const json = world.json(file(at, 'models', '.json'));
      if (!json) { lost = at; break; }
      chain.push({ id: at, json });
      at = json.parent ? fullId(json.parent) : undefined;
    }
    return { chain, lost };
  };
  const slot = (chain, name) => {
    name = name.replace(/^#/, '');
    for (let n = 0; n < 40; n++) {
      const holder = chain.find((m) => m.json.textures && m.json.textures[name] !== undefined);
      if (!holder) return { unset: name };
      const v = holder.json.textures[name];
      if (typeof v === 'string' && v.startsWith('#')) name = v.slice(1);
      else return { texture: fullId(v), raw: v, holder };
    }
    return { unset: name };
  };
  const seen = new Map();
  const textureCheck = (id, found, use) => {
    if (found.texture && (blocks.has(found.texture) || found.texture === 'minecraft:missingno')) return;
    const want = found.texture ? file(found.texture, 'textures', '.png') : String(found.raw);
    const note = found.texture && world.has(want) ? 'the picture exists, but its folder is not among those the game packs for models' : use;
    add({ kind: 'model texture', id, missing: want, by: found.holder.id, note });
  };

  // Every problem of one model that something in the game draws. `id` is that thing.
  function check(model, id, item, from, inside) {
    const key = `${model}|${item}`;
    if (!inside && seen.has(key)) return seen.get(key);
    if (!inside) seen.set(key, undefined);
    const { chain, lost } = chainOf(model, inside);
    if (lost) {
      add({ kind: lost === model ? (item ? 'item model' : 'block model') : 'parent model', id, missing: file(lost, 'models', '.json'), by: chain.length ? chain[chain.length - 1].id : from });
      return undefined;
    }
    const root = chain[chain.length - 1];
    const loader = chain.find((m) => m.json.loader);
    const drawnFaces = new Set();
    if (loader) loaderCheck(loader, chain, id, item);
    else if (/builtin\/generated$/.test(root.id) && !chain.some((m) => values(m.json.elements).length)) {
      let layers = 0;
      while (layers < 5 && !slot(chain, `layer${layers}`).unset) { textureCheck(id, slot(chain, `layer${layers}`)); layers++; }
      if (!layers && item && !inside) add({ kind: 'empty item', id, missing: 'textures.layer0', by: model });
    } else {
      const withElements = chain.find((m) => Array.isArray(m.json.elements) && m.json.elements.length);
      const elements = withElements ? withElements.json.elements : [];
      for (const e of elements) for (const [side, f] of Object.entries(e.faces || {})) if (f && f.texture && !drawnFaces.has(f.texture) && hasArea(e, side) && !isHidden(e, side, elements)) drawnFaces.add(f.texture);
      for (const name of drawnFaces) {
        const s = slot(chain, name);
        if (s.unset) add({ kind: 'texture slot', id, missing: `#${s.unset}`, by: model });
        else textureCheck(id, s);
      }
    }
    for (const o of chain[0].json.overrides || (chain.find((m) => m.json.overrides) || { json: {} }).json.overrides || []) {
      const m = fullId(o.model);
      if (m) check(m, id, item, chain[0].id);
    }
    const particle = slot(chain, 'particle');
    if (!particle.unset) textureCheck(id, particle, 'only the bits thrown when it breaks');
    const result = { particle: !particle.unset, drawn: drawnFaces.size > 0 || !!loader, loader: !!loader };
    if (!inside) seen.set(key, result);
    return result;
  }

  function loaderCheck(loader, chain, id, item) {
    const j = loader.json;
    const inline = (m, from) => { if (m && typeof m === 'object') check(from, id, item, from, m); };
    for (const m of chain) for (const v of values(m.json.textures)) if (typeof v === 'string' && !v.startsWith('#')) textureCheck(id, { texture: fullId(v), raw: v, holder: m });
    for (const c of [...values(j.children), j.base, ...values(j.perspectives)]) inline(c, loader.id);
    if (/^(neoforge|forge):obj$/.test(j.loader) && j.model) {
      const obj = fullId(j.model);
      const path = obj && `assets/${obj.replace(':', '/')}`;
      if (!path || !world.has(path)) { add({ kind: 'model in code', id, missing: path || String(j.model), by: loader.id }); return; }
      const lib = /^mtllib\s+(\S+)/m.exec((world.entry(path) || {}).text || '');
      if (!lib) return;
      const mtl = lib[1].includes(':') ? `assets/${lib[1].replace(':', '/')}` : path.replace(/[^/]+$/, lib[1]);
      if (!world.has(mtl)) { add({ kind: 'model in code', id, missing: mtl, by: path }); return; }
      for (const m of ((world.entry(mtl) || {}).text || '').matchAll(/^\s*map_Kd\s+(\S+)/gm)) {
        if (m[1].startsWith('#')) { const s = slot(chain, m[1]); if (s.unset) add({ kind: 'texture slot', id, missing: m[1], by: mtl }); else textureCheck(id, s); }
        else textureCheck(id, { texture: fullId(m[1]), raw: m[1], holder: { id: mtl } });
      }
    }
  }

  for (const block of world.registries.block || []) {
    const path = file(block, 'blockstates', '.json');
    const files = world.stack(path).filter((s) => s.json);
    if (!files.length) { add({ kind: 'blockstate', id: block, missing: path, by: 'the block registry' }); continue; }
    const variants = {};
    const parts = [];
    for (const { json } of files) {
      Object.assign(variants, json.variants || {});
      for (const p of json.multipart || []) parts.push(p.apply);
      for (const t of values(json.ctm_textures)) if (fullId(t) && !blocks.has(fullId(t))) add({ kind: 'model texture', id: block, missing: file(fullId(t), 'textures', '.png'), by: path });
    }
    const bare = new Set();
    let asked = 0;
    [...Object.values(variants), ...parts].forEach((v, n) => {
      (Array.isArray(v) ? v : [v]).forEach((m, nth) => {
        if (!m || !m.model) return;
        const r = check(fullId(m.model), block, false, path);
        // The bits come from a variant's first model, and from the first part of a block made of parts.
        if (nth || (n > 0 && n >= Object.keys(variants).length)) return;
        asked++;
        if (r && r.drawn && !r.particle && !r.loader) bare.add(fullId(m.model));
      });
    });
    if (bare.size) add({ kind: 'break particles', id: block, missing: 'textures.particle', by: [...bare][0], note: `${bare.size} model${bare.size > 1 ? 's' : ''}, ${asked} states or parts looked at` });
  }
  for (const item of world.registries.item || []) check(file(item, 'item', '').replace(/^assets\/([^/]+)\//, '$1:'), item, true, 'the item registry');
}

// ---- sounds -------------------------------------------------------------------------------------------------

function sounds(world) {
  const events = new Map();
  for (const path of world.paths(/^assets\/[^/]+\/sounds\.json$/)) {
    const space = path.split('/')[1];
    for (const { layer, json } of world.stack(path)) {
      for (const [name, e] of Object.entries(json || {})) {
        const id = `${space}:${name}`;
        const old = events.get(id);
        const now = { layer, by: path, subtitle: e.subtitle || (old && !e.replace ? old.subtitle : undefined), sounds: old && !e.replace ? [...old.sounds] : [] };
        for (const s of e.sounds || []) now.sounds.push(typeof s === 'string' ? { name: s, type: 'file' } : { name: s.name, type: s.type || 'file' });
        events.set(id, now);
      }
    }
  }
  return events;
}

function soundChecks(world, events, words, add) {
  for (const [id, e] of events) {
    let live = 0;
    const gone = [];
    for (const s of e.sounds) {
      const want = fullId(s.name);
      const ok = want && (s.type === 'event' ? events.has(want) : world.has(file(want, 'sounds', '.ogg')));
      if (ok) live++;
      else gone.push({ kind: s.type === 'event' ? 'sound of an event' : 'sound file', id, missing: !want ? String(s.name) : s.type === 'event' ? want : file(want, 'sounds', '.ogg'), by: e.by, layer: e.layer.id });
    }
    for (const g of gone) add({ ...g, note: live ? `${live} of its ${e.sounds.length} variants play` : 'it is silent' });
    if (e.subtitle && !words.has(e.subtitle)) add({ kind: 'subtitle', id, missing: e.subtitle, by: e.by, layer: e.layer.id });
  }
}

// ---- data files ---------------------------------------------------------------------------------------------

// Whether a data file loads in this pack: its conditions, where they can be told from here.
function loads(world, json) {
  const mods = world.mods;
  const test = (c) => {
    const type = String(c.type || c.condition || '').replace(/^[^:]+:/, '');
    if (type === 'mod_loaded') return !mods || mods.has(c.modid);
    if (type === 'any_mods_loaded') return !mods || values(c.values).some((m) => mods.has(m));
    if (type === 'all_mods_loaded') return !mods || values(c.values).every((m) => mods.has(m));
    if (type === 'item_exists') return !world.registries.item || world.registries.item.has(fullId(c.item));
    if (type === 'not') return !test(c.value || {});
    if (type === 'and' || type === 'all') return values(c.values || c.conditions).every(test);
    if (type === 'or' || type === 'any') return values(c.values || c.conditions).some(test);
    if (type === 'false') return false;
    return true;
  };
  return values(json['neoforge:conditions'] || json['fabric:load_conditions'] || (Array.isArray(json.conditions) && json.conditions.every((c) => c && /:(mod_loaded|not|and|or|item_exists)$/.test(c.type || '')) ? json.conditions : [])).every(test);
}

const SOUND_KEY = /^(sound|sound_event|sound_id|[a-z_]+_sound)$/;

function dataChecks(world, art, events, words, add) {
  const inData = { biome: [], particle: [] };
  for (const [path, { layer }] of world.top) {
    const m = /^data\/([^/]+)\/(.+)\.json$/.exec(path);
    if (!m || /(^|\/)(tags|recipe|recipes|loot_table|loot_tables)\//.test(`${m[2]}/`)) continue;
    const json = world.json(path);
    if (!json || typeof json !== 'object' || !loads(world, json)) continue;
    const id = `${m[1]}:${m[2].replace(/^[^/]+\//, '')}`;
    const folder = m[2].split('/')[0];
    const finding = { id, by: path, layer: layer.id };
    if (/^worldgen\/biome\//.test(m[2])) inData.biome.push({ id: `${m[1]}:${m[2].slice(15)}`, layer: layer.id, path });
    if (folder === 'painting_variant' && json.asset_id) {
      const want = file(fullId(json.asset_id), 'textures/painting', '.png');
      if (!world.has(want)) add({ ...finding, kind: 'painting', missing: want });
      for (const end of ['title', 'author']) { const key = `painting.${id.replace(':', '.').replace(/\//g, '.')}.${end}`; if (!words.has(key)) add({ ...finding, kind: 'text in data', missing: key }); }
    }
    if (folder === 'trim_pattern' && json.asset_id) {
      const a = fullId(json.asset_id);
      for (const end of ['', '_leggings']) { const want = `${a.split(':')[0]}:trims/models/armor/${a.split(':')[1]}${end}`; if (![...art.sprites('armor_trims')].some((s) => s.startsWith(`${want}_`))) add({ ...finding, kind: 'trim', missing: file(want, 'textures', '.png') }); }
    }
    if (folder === 'trim_material' && json.asset_name && ![...art.sprites('armor_trims')].some((s) => s.endsWith(`_${json.asset_name}`))) add({ ...finding, kind: 'trim', missing: `the colours "${json.asset_name}" in atlases/armor_trims.json` });
    if (folder === 'banner_pattern' && json.asset_id) {
      const a = fullId(json.asset_id);
      for (const [atlas, dir] of [['banner_patterns', 'banner'], ['shield_patterns', 'shield']]) if (!art.sprites(atlas).has(`${a.split(':')[0]}:entity/${dir}/${a.split(':')[1]}`)) add({ ...finding, kind: 'banner pattern', missing: `assets/${a.split(':')[0]}/textures/entity/${dir}/${a.split(':')[1]}.png` });
      if (json.translation_key && !words.has(`${json.translation_key}.white`)) add({ ...finding, kind: 'text in data', missing: `${json.translation_key}.<colour>` });
    }
    if (folder === 'wolf_variant') for (const k of ['wild_texture', 'tame_texture', 'angry_texture']) if (fullId(json[k]) && !world.has(file(fullId(json[k]), 'textures', '.png'))) add({ ...finding, kind: 'texture in data', missing: file(fullId(json[k]), 'textures', '.png') });
    if (folder === 'weapon_attributes') {
      for (const a of (json.attributes && json.attributes.attacks) || []) {
        if (a.animation && !world.has(file(fullId(a.animation), 'player_animations', '.json')) && !world.has(file(fullId(a.animation), 'player_animation', '.json'))) add({ ...finding, kind: 'animation', missing: file(fullId(a.animation), 'player_animations', '.json') });
        if (a.swing_sound && a.swing_sound.id && !events.has(fullId(a.swing_sound.id))) add({ ...finding, kind: 'sound event', missing: fullId(a.swing_sound.id) });
      }
    }
    walk(json, (key, v, o) => {
      if (key === 'translate' && typeof v === 'string' && o.fallback === undefined && /^[\w.-]+\.[\w./-]+$/.test(v) && !words.has(v)) add({ ...finding, kind: 'text in data', missing: v });
      else if (SOUND_KEY.test(key) && fullId(v) && /[:.]/.test(v) && !events.has(fullId(v))) add({ ...finding, kind: 'sound event', missing: fullId(v) });
      else if (/^particles?(_type|_options)?$/.test(key) && particleIn(v)) inData.particle.push({ id: particleIn(v), by: path, layer: layer.id });
      else if (typeof v === 'string') pictureIn(world, v, m[1], (missing) => add({ ...finding, kind: 'texture in data', missing }));
    });
  }
  return inData;
}

// "x:mist", { type: "x:mist" } or, in a biome, { options: { type: "x:mist" } }
const particleIn = (v) => (v && typeof v === 'object' ? fullId(v.type) || (v.options && fullId(v.options.type)) : fullId(v));

function walk(o, each) {
  if (!o || typeof o !== 'object') return;
  for (const [key, v] of Object.entries(o)) {
    each(key, v, o);
    walk(v, each);
  }
}

// A whole picture path in a text ("mod:textures/gui/x.png"), and whether it is there.
function pictureIn(world, v, space, report) {
  const m = /^(?:([a-z0-9_.-]+):)?(textures\/[a-z0-9_./-]+\.png)$/.exec(v);
  if (!m) return;
  if (m[1] ? world.has(`assets/${m[1]}/${m[2]}`) : [space, 'minecraft'].some((s) => world.has(`assets/${s}/${m[2]}`))) return;
  report(`assets/${m[1] || space}/${m[2]}`);
}

// Particles that a data file or a script of ours names. A particle is known by its picture list, by
// the code that registers it, or as one of the game's own that need no picture list.
const BARE_PARTICLES = 'block block_marker falling_dust dust_pillar item item_slime item_cobweb item_snowball elder_guardian explosion_emitter gust_emitter_large gust_emitter_small vibration'.split(' ');
function particleChecks(world, registered, named, add) {
  const known = new Set(BARE_PARTICLES.map((n) => `minecraft:${n}`));
  for (const path of world.paths(/^assets\/[^/]+\/particles\/.+\.json$/)) known.add(path.replace(/^assets\/([^/]+)\/particles\/(.+)\.json$/, '$1:$2'));
  for (const id of (registered.get('PARTICLE_TYPE') || new Map()).keys()) known.add(id);
  for (const id of world.registries.particle_type || []) known.add(id);
  for (const p of named) if (!known.has(p.id)) add({ kind: 'particle', id: p.id, missing: 'a particle of that name', by: p.by, layer: p.layer });
}

// ---- the other asset files ----------------------------------------------------------------------------------

function assetChecks(world, art, words, add) {
  const particles = art.sprites('particles');
  for (const [path, { layer, entry }] of world.top) {
    const m = /^assets\/([^/]+)\/([^/]+)\/(.+)$/.exec(path);
    if (!m) continue;
    const [, space, folder, rest] = m;
    const finding = { by: path, layer: layer.id };
    if (folder === 'particles' && rest.endsWith('.json')) {
      const json = world.json(path);
      for (const t of (json && json.textures) || []) if (!particles.has(fullId(t))) add({ ...finding, kind: 'particle sprite', id: `${space}:${rest.slice(0, -5)}`, missing: fullId(t) ? file(fullId(t), 'textures/particle', '.png') : String(t) });
    } else if (folder === 'font' && rest.endsWith('.json')) {
      const json = world.json(path);
      for (const p of (json && json.providers) || []) {
        const f = fullId(p.file || p.hex_file || p.id);
        if (!f) continue;
        const type = String(p.type).replace(/^minecraft:/, '');
        const want = type === 'bitmap' ? `assets/${f.replace(':', '/textures/')}` : type === 'ttf' ? `assets/${f.replace(':', '/font/')}` : type === 'reference' ? file(f, 'font', '.json') : `assets/${f.replace(':', '/')}`;
        if (!world.has(want)) add({ ...finding, kind: 'font picture', id: `${space}:${rest.slice(0, -5)}`, missing: want });
      }
    } else if (folder === 'shaders' && /^core\/.+\.json$/.test(rest)) {
      const json = world.json(path) || {};
      for (const [k, end] of [['vertex', '.vsh'], ['fragment', '.fsh']]) {
        const f = fullId(json[k]);
        const own = !String(json[k]).includes(':') && world.has(`assets/${space}/shaders/core/${json[k]}${end}`);
        if (f && !own && !world.has(file(f, 'shaders/core', end))) add({ ...finding, kind: 'shader', id: `${space}:${rest.slice(0, -5)}`, missing: file(f, 'shaders/core', end) });
      }
    } else if (folder === 'shaders' && /^post\/.+\.json$/.test(rest)) {
      const json = world.json(path) || {};
      for (const pass of json.passes || []) {
        const f = fullId(pass.name);
        if (f && !world.has(file(f, 'shaders/program', '.json'))) add({ ...finding, kind: 'shader', id: `${space}:${rest.slice(0, -5)}`, missing: file(f, 'shaders/program', '.json') });
      }
    } else if (folder === 'shaders' && /^program\/.+\.json$/.test(rest)) {
      const json = world.json(path) || {};
      for (const [k, end] of [['vertex', '.vsh'], ['fragment', '.fsh']]) {
        const f = fullId(json[k]);
        if (f && !world.has(file(f, 'shaders/program', end))) add({ ...finding, kind: 'shader', id: `${space}:${rest.slice(0, -5)}`, missing: file(f, 'shaders/program', end) });
      }
    } else if (folder === 'textures' && rest.endsWith('.png.mcmeta')) {
      const png = world.entry(path.slice(0, -7));
      const json = world.json(path);
      if (!png || !png.png || !json || !json.animation) continue;
      const a = json.animation;
      const w = a.width || (a.height ? png.png.w : Math.min(png.png.w, png.png.h));
      const h = a.height || (a.width ? png.png.h : Math.min(png.png.w, png.png.h));
      if (png.png.w % w || png.png.h % h) { add({ ...finding, kind: 'animated texture', id: path.slice(0, -7), missing: `a size of whole frames: ${png.png.w}x${png.png.h} in frames of ${w}x${h}` }); continue; }
      const frames = (png.png.w / w) * (png.png.h / h);
      const over = (a.frames || []).map((f) => (typeof f === 'object' ? f.index : f)).filter((i) => i >= frames);
      if (over.length) add({ ...finding, kind: 'animated texture', id: path.slice(0, -7), missing: `frame ${over.join(', ')} of ${frames} (they are counted from 0)` });
    } else if (folder === 'textures' && rest.endsWith('.png') && entry.png && !entry.png.w) {
      add({ ...finding, kind: 'broken file', id: path, missing: 'a picture the game can read' });
    } else if (folder === 'sounds' && entry.size === 0) {
      add({ ...finding, kind: 'broken file', id: path, missing: 'a sound: the file is empty' });
    } else if (rest.endsWith('.json') && !['models', 'blockstates', 'lang', 'atlases', 'tips'].includes(folder)) {
      const json = world.json(path);
      if (json) walk(json, (key, v) => { if (typeof v === 'string') pictureIn(world, v, space, (missing) => add({ ...finding, kind: 'texture in data', id: path, missing })); });
    }
  }
}

// ---- names --------------------------------------------------------------------------------------------------

function wordsOf(world, language = 'en_us') {
  const words = new Map();
  for (const path of world.paths(new RegExp(`^assets/[^/]+/lang/${language}\\.json$`))) {
    for (const { json } of world.stack(path)) for (const [k, v] of Object.entries(json || {})) words.set(k, typeof v === 'string' ? v : '');
  }
  return words;
}

function nameChecks(world, words, inData, effects, add) {
  const key = (kind, id) => `${kind}.${id.replace(':', '.').replace(/\//g, '.')}`;
  const { item = new Set(), block = new Set(), entity_type: entity = new Set() } = world.registries;
  for (const id of item) if (!words.has(key('item', id)) && !(block.has(id) && words.has(key('block', id)))) add({ kind: 'name', id, missing: block.has(id) ? key('block', id) : key('item', id), by: 'the item registry', note: 'item' });
  for (const id of block) if (!item.has(id) && !words.has(key('block', id))) add({ kind: 'block name', id, missing: key('block', id), by: 'the block registry' });
  for (const id of entity) if (!words.has(key('entity', id))) add({ kind: 'name', id, missing: key('entity', id), by: 'the entity registry', note: 'entity' });
  for (const b of inData.biome) if (!words.has(key('biome', b.id))) add({ kind: 'name', id: b.id, missing: key('biome', b.id), by: b.path, layer: b.layer, note: 'biome' });
  for (const [id, e] of effects) {
    if (!words.has(key('effect', id))) add({ kind: 'name', id, missing: key('effect', id), by: e.by, layer: e.layer, note: 'effect' });
    if (!world.has(file(id, 'textures/mob_effect', '.png'))) add({ kind: 'effect icon', id, missing: file(id, 'textures/mob_effect', '.png'), by: e.by, layer: e.layer });
  }
}

// Signs and boats: their pictures are found by the wood's name, which the blocks' and items' names carry.
function woodChecks(world, add) {
  const { item = new Set(), block = new Set() } = world.registries;
  const one = (id, wanted) => { if (!wanted.some((w) => world.has(w))) add({ kind: 'sign or boat', id, missing: wanted[0], by: 'its name' }); };
  for (const id of block) {
    const [space, path] = id.split(':');
    const hang = /^(.*?)_?hanging_sign$/.exec(path);
    const sign = !hang && !/_wall_/.test(path) && /^(.*)_sign$/.exec(path);
    if (space === 'minecraft' || /_wall_/.test(path)) continue;
    if (hang && hang[1]) one(id, [`assets/${space}/textures/entity/signs/hanging/${hang[1]}.png`]);
    else if (sign && block.has(`${space}:${sign[1]}_wall_sign`)) one(id, [`assets/${space}/textures/entity/signs/${sign[1]}.png`]);
  }
  for (const id of item) {
    const [space, path] = id.split(':');
    const boat = /^(.*?)_(chest_)?boat$/.exec(path);
    if (space !== 'minecraft' && boat && !block.has(id)) one(id, [`assets/${space}/textures/entity/${boat[2] ? 'chest_boat' : 'boat'}/${boat[1]}.png`, `assets/${space}/textures/entity/boat/${boat[2] || ''}${boat[1]}.png`, `assets/${space}/textures/entity/boat/${boat[1]}${boat[2] ? '_chest' : ''}.png`, `assets/${space}/textures/entity/${boat[2] ? 'chest_' : ''}boat/${path}.png`]);
  }
}

// ---- the mods' code -----------------------------------------------------------------------------------------

// Facts of one class that the checks below want: [{ type, value, cls }]. Read once
// while its jar is open, since keeping 70,000 classes would take the memory of a game.
const TEXT_CALL = /^(net\/minecraft\/network\/chat\/(Component|MutableComponent)\.translatable|net\/minecraft\/client\/resources\/language\/I18n\.get|net\/minecraft\/class_2561\.method_4347[01]|net\/minecraft\/class_2561\.method_43469|net\/minecraft\/class_1074\.method_4662)$/;
const PATH_TEXT = /^(?:[a-z0-9_.-]+:)?[a-z0-9_./\u0001-]*\/[a-z0-9_./\u0001-]*\.(?:png|json|obj|ogg)$/;
const SPRITE_TEXT = /^(?:[a-z0-9_.-]+:)?[a-z0-9_]+(?:\/[a-z0-9_]+)+$/;
const DRAWS_SPRITES = /(GuiGraphics\.blitSprite|WidgetSprites\.<init>)$/;
const CONSTANT = /^[A-Z][A-Z0-9_]*$/;
const ANIMATE = /RawAnimation\.then(Loop|Play|PlayAndHold|PlayXTimes)$/;
const INTERESTING = /translatable$|I18n\.get$|class_2561|class_1074|DeferredRegister|Registry\.register|KeyMapping\.<init>|RawAnimation|ArmorMaterial\$Layer\.<init>|Defaulted\w*GeoModel\.<init>|EmiRecipeCategory\.<init>|RangedAttribute\.<init>/;

function classFacts(c) {
  const facts = [];
  if (c.strings.some((s) => PATH_TEXT.test(s))) {
    const ways = new Map();
    const reads = new Set();
    for (const { steps } of c.methods()) {
      steps.forEach((s, i) => {
        if (s.op === 'get') reads.add(`${s.owner}.${s.name}`);
        if (s.op !== 'text' || !PATH_TEXT.test(s.value)) return;
        const before = steps[i - 1];
        const named = before && before.op === 'text' && /^[a-z0-9_.-]+$/.test(before.value) && steps[i + 1] && steps[i + 1].op === 'call' && /^\(Ljava\/lang\/String;Ljava\/lang\/String;\)/.test(steps[i + 1].desc);
        const put = steps.slice(i + 1, i + 5).find((x) => x.op === 'put');
        const fact = { type: 'path', value: s.value, space: named ? before.value : undefined, field: put && CONSTANT.test(put.name) ? `${put.owner}.${put.name}` : undefined, cls: c.name };
        ways.set(`${fact.value}|${fact.space}|${fact.field}`, fact);
      });
    }
    for (const f of ways.values()) facts.push(reads.has(f.field) ? { ...f, field: undefined } : f);
    for (const s of new Set(c.strings)) if (PATH_TEXT.test(s) && ![...ways.values()].some((f) => f.value === s)) facts.push({ type: 'path', value: s, cls: c.name });
  }
  const refs = [...c.refs];
  if (refs.some((r) => DRAWS_SPRITES.test(r))) for (const s of new Set(c.strings)) if (SPRITE_TEXT.test(s)) facts.push({ type: 'sprite', value: s, cls: c.name });
  if (!refs.some((r) => INTERESTING.test(r))) return facts;
  for (const m of c.methods()) {
    const steps = m.steps;
    const push = (type, value) => { if (value) facts.push({ type, value, cls: c.name }); };
    for (let i = 0; i < steps.length; i++) {
      const s = steps[i];
      if (s.op === 'put' && i > 0) {
        // DeferredRegister.create(Registries.MOB_EFFECT, "mod"), kept in a field
        const make = steps.slice(Math.max(0, i - 6), i);
        const create = make.findIndex((x) => x.op === 'call' && /DeferredRegister(\$\w+)?$/.test(x.owner) && /^create/.test(x.name));
        const kind = make.find((x) => x.op === 'get' && /\/(BuiltIn)?Registries$/.test(x.owner));
        const space = make.find((x) => x.op === 'text');
        if (create >= 0 && kind) facts.push({ type: 'register', value: `${s.owner}.${s.name}`, registry: kind.name, space: space && space.value, cls: c.name });
        continue;
      }
      if (s.op !== 'call') continue;
      const full = `${s.owner}.${s.name}`;
      if (TEXT_CALL.test(full)) {
        // One argument: the text just before. With a list of parts: the text before the list is made.
        let j = i - 1;
        if (/\[Ljava\/lang\/Object;/.test(s.desc)) { while (j >= 0 && steps[j].op !== 'array') j--; j--; }
        if (j >= 0 && steps[j].op === 'text') push('text', steps[j].value);
      } else if (/DeferredRegister(\$\w+)?$/.test(s.owner) && /^register/.test(s.name)) {
        for (let j = i - 1; j >= 0 && j > i - 12; j--) {
          if (steps[j].op === 'get' && steps[j + 1].op === 'text') { facts.push({ type: 'registered', value: steps[j + 1].value, field: `${steps[j].owner}.${steps[j].name}`, cls: c.name }); break; }
        }
      } else if (/^net\/minecraft\/core\/Registry$/.test(s.owner) && /^register/.test(s.name)) {
        for (let j = i - 1; j >= 0 && j > i - 16; j--) {
          if (steps[j].op !== 'get' || !/\/BuiltInRegistries$/.test(steps[j].owner)) continue;
          const texts = steps.slice(j, i).filter((x) => x.op === 'text');
          if (texts.length) facts.push({ type: 'registered', value: texts[texts.length > 1 && !texts[0].value.includes('/') && steps.slice(j, i).some((x) => x.op === 'call' && x.name === 'fromNamespaceAndPath') ? 1 : 0].value, registry: steps[j].name, cls: c.name });
          break;
        }
      } else if (ANIMATE.test(full)) {
        for (let j = i - 1; j >= 0 && j > i - 4; j--) if (steps[j].op === 'text') { push('animation', steps[j].value); break; }
      } else if (s.name === '<init>' && INTERESTING.test(full)) {
        let j = i - 1;
        for (let deep = 0; j >= 0; j--) {
          if (steps[j].op === 'call' && steps[j].name === '<init>' && steps[j].owner === s.owner) deep++;
          if (steps[j].op === 'new' && steps[j].owner === s.owner && deep-- === 0) break;
        }
        const texts = steps.slice(Math.max(0, j), i).filter((x) => x.op === 'text').map((x) => x.value);
        const type = /KeyMapping$/.test(s.owner) ? 'key' : /Layer$/.test(s.owner) ? 'armour' : /EmiRecipeCategory$/.test(s.owner) ? 'emi' : /RangedAttribute$/.test(s.owner) ? 'attribute' : 'geo';
        if (texts.length) facts.push({ type, value: type === 'geo' || type === 'armour' || type === 'emi' ? texts.join('|') : texts[0], last: texts[texts.length - 1], owner: s.owner, ending: /Ljava\/lang\/String;Z\)/.test(s.desc), cls: c.name });
      }
    }
  }
  return facts;
}

// The same facts from one of our own scripts.
function scriptFacts(text, name) {
  const facts = [];
  const bare = text.replace(/^\s*\/\/.*$/gm, '');
  for (const m of bare.matchAll(/(['"])((?:[a-z0-9_.-]+:)?(?:textures|geo|animations|models|sounds)\/[a-z0-9_./-]+\.(?:png|json|ogg))\1/g)) facts.push({ type: 'path', value: m[2], cls: name });
  for (const m of bare.matchAll(/\.translat(?:e|able)\(\s*(['"])([^'"]+)\1/g)) facts.push({ type: 'text', value: m[2], cls: name });
  for (const m of bare.matchAll(/particles?\s*[:(,]\s*(['"])([a-z0-9_.-]+:[a-z0-9_./-]+)\1/gi)) facts.push({ type: 'particle', value: m[2], cls: name });
  for (const m of bare.matchAll(/\bsound\w*\s*[:(]\s*(['"])([a-z0-9_.-]+:[a-z0-9_./-]+)\1/gi)) facts.push({ type: 'sound', value: m[2], cls: name });
  return facts;
}

// The constants of other classes that a class reads, so that one nobody reads can be told.
function constantsRead(c) {
  const read = [];
  for (const r of c.refs) {
    const dot = r.lastIndexOf('.');
    if (CONSTANT.test(r.slice(dot + 1)) && r.slice(0, dot) !== c.name && !/^(net\/minecraft|com\/mojang|java)\//.test(r)) read.push(r);
  }
  return read;
}

const KEY_LIKE = /^[a-z][\w-]*(\.[\w/-]+)+$/i;

function codeChecks(world, events, words, add) {
  const fields = new Map();
  for (const l of world.layers) for (const f of l.code || []) if (f.type === 'register') fields.set(f.value, f);
  const registered = new Map();
  const spritePaths = [...world.top.keys()];
  const animations = new Map();
  const spacesHere = new Set([...spritePaths.map((p) => p.split('/')[1]), ...world.layers.flatMap((l) => l.mods || [])]);
  for (const layer of world.layers) {
    if (!layer.code) continue;
    const spaces = [...new Set([...(layer.mods || [layer.id]), ...(layer.spaces || [])])];
    const finding = (f) => ({ by: f.cls, layer: layer.id });
    const geoAnimations = () => {
      if (!animations.has(layer)) {
        const names = new Set();
        for (const p of layer.files.keys()) if (/\/(animations|player_animations?)\/.*\.json$/.test(p)) for (const a of Object.keys((world.json(p) || {}).animations || {})) names.add(a);
        animations.set(layer, names);
      }
      return animations.get(layer);
    };
    for (const f of layer.code) {
      if (f.type === 'path') {
        if (f.field && !world.layers.some((l) => l.reads && l.reads.has(f.field))) continue;
        const m = /^(?:([a-z0-9_.-]+):)?\/?(.+)$/.exec(f.value);
        if (f.space && !m[1]) m[1] = f.space;
        let path = m[2];
        let where = m[1] ? [m[1]] : [...spaces, 'minecraft'];
        const a = /^assets\/([^/]+)\/(.+)$/.exec(path);
        if (a) { where = [a[1]]; path = a[2]; }
        if (!/^(textures|geo|animations|models|sounds|particles|font|shaders|geckolib|blockstates)\//.test(path)) continue;
        if (path.includes(PART) || where[0].includes(PART)) {
          const re = new RegExp(`^assets/${where.length === 1 && !where[0].includes(PART) ? where[0] : '[^/]+'}/${path.split(PART).map((x) => x.replace(/[.\\+*?^$()[\]{}|]/g, '\\$&')).join('.*')}$`);
          if (spritePaths.some((p) => re.test(p))) continue;
          add({ ...finding(f), kind: 'texture in code', id: f.cls, missing: `assets/${where[0].split(PART).join('*')}/${path.split(PART).join('*')}`, note: 'a name built from parts: no file fits it' });
          continue;
        }
        if (where.some((s) => world.has(`assets/${s}/${path}`)) || path.startsWith('textures/atlas/')) continue;
        if ((m[1] || a) && !spacesHere.has(where[0])) continue;
        const elsewhere = !m[1] && !a && spritePaths.find((p) => p.endsWith(`/${path}`) && p.startsWith('assets/') && p.split('/').length === path.split('/').length + 2);
        if (elsewhere) continue;
        add({ ...finding(f), kind: path.startsWith('textures/') ? 'texture in code' : path.startsWith('animations/') ? 'animation' : 'model in code', id: f.cls, missing: `assets/${where[0]}/${path}` });
      } else if (f.type === 'sound') {
        if (!events.has(f.value)) add({ ...finding(f), kind: 'sound event', id: f.cls, missing: f.value });
      } else if (f.type === 'sprite') {
        const [, space, path] = /^(?:([a-z0-9_.-]+):)?(.+)$/.exec(f.value);
        if (space && !spacesHere.has(space)) continue;
        if ((space ? [space] : [...spaces, 'minecraft']).some((s) => ['textures/gui/sprites/', 'textures/', ''].some((d) => world.has(`assets/${s}/${d}${path}.png`)))) continue;
        add({ ...finding(f), kind: 'texture in code', id: f.cls, missing: `assets/${space || spaces[0]}/textures/gui/sprites/${path}.png`, note: 'if this text is a sprite of a screen' });
      } else if (f.type === 'text') {
        if (KEY_LIKE.test(f.value) && !f.value.includes(PART) && !words.has(f.value) && !/\s/.test(f.value)) add({ ...finding(f), kind: 'text in code', id: f.cls, missing: f.value });
        else if (f.value.includes(PART) && /^[a-z]/i.test(f.value) && f.value.includes('.')) {
          const re = new RegExp(`^${f.value.split(PART).map((x) => x.replace(/[.\\+*?^$()[\]{}|]/g, '\\$&')).join('.*')}$`);
          if (![...words.keys()].some((k) => re.test(k))) add({ ...finding(f), kind: 'text in code', id: f.cls, missing: f.value.split(PART).join('*'), note: 'a key built from parts: no text fits it' });
        }
      } else if (f.type === 'key') {
        for (const k of new Set([f.value, f.last])) if (KEY_LIKE.test(k) && !/^key\.(keyboard|mouse)\./.test(k) && !words.has(k)) add({ ...finding(f), kind: 'key binding', id: k, missing: k });
      } else if (f.type === 'attribute') {
        if (KEY_LIKE.test(f.value) && !words.has(f.value)) add({ ...finding(f), kind: 'name', id: f.value, missing: f.value, note: 'attribute' });
      } else if (f.type === 'armour') {
        const texts = f.value.split('|').filter((t) => !spaces.includes(t));
        const end = texts.length > 1 && f.ending ? texts.pop() : '';
        const id = texts.length && fullId(texts.pop(), spaces[0]);
        if (id && ![id.split(':')[0], ...spaces].some((s) => world.has(`assets/${s}/textures/models/armor/${id.split(':')[1]}_layer_1${end}.png`))) add({ ...finding(f), kind: 'worn armour', id, missing: file(id, 'textures/models/armor', `_layer_1${end}.png`) });
      } else if (f.type === 'geo') {
        const sub = /Entity/.test(f.owner) ? 'entity' : /Block/.test(f.owner) ? 'block' : 'item';
        const id = f.value.split('|').map((t) => fullId(t, spaces[0])).filter(Boolean).pop();
        if (id && !world.has(file(id, `geo/${sub}`, '.geo.json'))) add({ ...finding(f), kind: 'model in code', id, missing: file(id, `geo/${sub}`, '.geo.json') });
      } else if (f.type === 'animation') {
        if (!f.value.includes(PART) && geoAnimations().size && !geoAnimations().has(f.value)) add({ ...finding(f), kind: 'animation', id: f.cls, missing: `an animation named "${f.value}"` });
      } else if (f.type === 'emi') {
        const id = f.value.split('|').map((t) => fullId(t, spaces[0])).filter(Boolean).pop();
        const key = id && `emi.category.${id.replace(':', '.').replace(/\//g, '.')}`;
        if (key && !spaces.some((s) => words.has(`emi.category.${s}.${id.split(':')[1].replace(/\//g, '.')}`)) && !words.has(key)) add({ ...finding(f), kind: 'text in code', id, missing: key, note: 'a recipe tab in EMI' });
      } else if (f.type === 'registered') {
        const reg = f.registry || (fields.get(f.field) || {}).registry;
        const space = (fields.get(f.field) || {}).space || spaces[0];
        const id = reg && fullId(f.value, ID.test(space || '') ? space : spaces[0]);
        if (id && !f.value.includes(PART)) { if (!registered.has(reg)) registered.set(reg, new Map()); registered.get(reg).set(id, { by: f.cls, layer: layer.id }); }
      }
    }
  }
  return registered;
}

// Effects are in no dump of ours: those the code registers, and those a language file names.
function effectsOf(world, words, registered) {
  const effects = new Map(registered.get('MOB_EFFECT') || []);
  for (const k of words.keys()) {
    const m = /^effect\.([a-z0-9_-]+)\.([a-z0-9_/]+)$/.exec(k);
    if (m && !effects.has(`${m[1]}:${m[2]}`) && (world.mods ? world.mods.has(m[1]) || m[1] === 'minecraft' : true) && m[2] !== 'empty' && !/^(none|description|desc|tooltip)$/.test(m[2])) effects.set(`${m[1]}:${m[2]}`, { by: `the name ${k}`, layer: undefined, guess: true });
  }
  return effects;
}

// ---- all of them --------------------------------------------------------------------------------------------

function scan(world) {
  const found = new Map();
  const add = (f) => {
    if (!KINDS[f.kind]) throw new Error(`no such kind: ${f.kind}`);
    const key = `${f.kind}|${f.id}|${f.missing}`;
    const old = found.get(key);
    if (old) { old.times++; return; }
    if (!f.layer) {
      const at = f.id && ID.test(f.id) && f.id.includes(':') ? f.id.split(':')[0] : undefined;
      const by = f.by && ID.test(f.by) && f.by.includes(':') ? world.layerOf(file(f.by, 'models', '.json')) : world.layerOf(f.by);
      const own = by || world.layers.find((l) => at && (l.id === at || (l.mods || []).includes(at)));
      f.layer = own ? own.id : at || '?';
    }
    found.set(key, { ...f, times: 1 });
  };
  const words = wordsOf(world);
  const art = atlases(world);
  const events = sounds(world);
  modelChecks(world, art, add);
  soundChecks(world, events, words, add);
  const inData = dataChecks(world, art, events, words, add);
  assetChecks(world, art, words, add);
  const registered = codeChecks(world, events, words, add);
  const inCode = world.layers.flatMap((l) => (l.code || []).filter((f) => f.type === 'particle').map((f) => ({ id: f.value, by: f.cls, layer: l.id })));
  particleChecks(world, registered, [...inData.particle, ...inCode], add);
  nameChecks(world, words, inData, effectsOf(world, words, registered), add);
  woodChecks(world, add);
  for (const m of art.missing) add(m);
  for (const l of world.layers) {
    if (l.logo && !l.logo.there) add({ kind: 'mod logo', id: l.id, missing: l.logo.file, by: 'its mods.toml', layer: l.id });
    for (const p of l.badNames || []) add({ kind: 'file name', id: p, missing: 'a name in small letters without spaces', by: p, layer: l.id });
  }
  for (const b of world.broken) add({ kind: 'broken file', id: b.path, missing: `readable JSON: ${b.why}`, by: b.path, layer: b.layer.id });
  return { findings: [...found.values()], events, words, registered, counts: { textures: world.paths(/\.png$/).length, sounds: events.size, words: words.size } };
}

module.exports = { KINDS, atlases, classFacts, constantsRead, fullId, looseJson, makeWorld, scan, scriptFacts };
