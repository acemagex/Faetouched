// Caves proposal: writes one cave variant as an overlay for tools/headless-test.js, or with --pack into the pack itself.
//
//   node prototypes/caves/build.js --out <dir> [--bc <d>] [--cavern <d>] [--cavern-chance <n>] [--cheese <d>] [--zones ..]
//   node prototypes/caves/build.js --pack --bc 0.03 --zones 256,96,100,0.22     (option A, adopted 2026-11-21)
//   node prototypes/caves/build.js --pack --zones 256,96,0,0.945                (cave biomes at 85%, 2026-11-22: whole cells)
//
//   --pack            write into minecraft/ (kubejs/data/... and config/alexscaves_biome_generation/) instead of an
//                     overlay, without the sampler; refuses if the cave_zone injector folder already exists (recycle it
//                     first with tools/recycle.ps1 to regenerate)
//   --out             overlay folder to write (must be new or empty); gets kubejs/server_scripts/zz_cave_share.js
//                     (the sampler) and kubejs/data/... for the settings below
//   --bc <d>          subtract d from the noise_threshold of Better Caves' two cave carvers (lower = more carving:
//                     CaveCarver carves only where every noise value is at or above the threshold)
//   --cavern <d>      subtract d from the noise_threshold of its two cavern carvers
//   --cavern-chance n set cavern_spawn_chance (jar: 23)
//   --cheese <d>      wrap terralith:overworld/reference/cave_cheese with add(wrapped, d) through Lithostitched's
//                     wrap_density_function (negative d = more air in cheese caves; vanilla types only, for C2ME)
//   --wrap "df=d,..." add d to named density functions (wrap_density_function)
//   --tunnel p,hmin,hmax,vmin,vmax   a wide vanilla-type tunnel carver beside Better Caves
//   --pillar-xz n     Terralith's pillars with the pillar noise's xz_scale n (25: Terralith's)
//   --bc-xz s, --bc-y s   multiply the cave carvers' xz_compression / y_compression by s (smaller = wider / taller tunnels)
//   --zone-depth d    the zones' climate depth cut (default -0.2, real depth >= 0.19)
//   --zones h,v,r,share   cave biome zones (see zones() below): cells h x v blocks, zone radius r (0: whole cells), share of cells
//                     with a zone; biomes from cave-biomes.json; also disables the three Alex's Caves biomes
// The Better Caves file is the jar's better_cave.json with only those fields changed, so it overrides the jar's
// configured carver by ID from kubejs/data/bettercaves/.
'use strict';
const fs = require('fs');
const path = require('path');
const jar = require('../../tools/jar.js');

const root = path.resolve(__dirname, '..', '..');
const BC_JAR = path.join(root, 'minecraft', 'mods', 'YungsBetterCaves-1.21.1-NeoForge-3.1.6.jar');
const BC_FILE = 'data/bettercaves/worldgen/configured_carver/better_cave.json';
const SAMPLER = path.join(__dirname, 'overlay', 'kubejs', 'server_scripts', 'zz_cave_share.js');

function parse(argv) {
  const o = {};
  const names = { '--pack': 'pack', '--out': 'out', '--bc': 'bc', '--cavern': 'cavern', '--cavern-chance': 'cavernChance', '--cheese': 'cheese', '--zones': 'zones', '--bc-xz': 'bcXz', '--bc-y': 'bcY', '--zone-depth': 'zoneDepth', '--wrap': 'wrap', '--tunnel': 'tunnel', '--pillar-xz': 'pillarXz' };
  for (let i = 0; i < argv.length; i++) {
    const k = names[argv[i]];
    if (!k || (k !== 'pack' && i + 1 >= argv.length)) { console.error(`bad argument ${argv[i]}: see the header of build.js`); process.exit(2); }
    if (k === 'pack') { o.pack = true; continue; }
    if (k === 'zones') {
      o.zones = argv[++i].split(',').map(Number);
      if (o.zones.length !== 4 || !o.zones.every(Number.isFinite)) { console.error('--zones is h,v,r,share'); process.exit(2); }
      continue;
    }
    o[k] = k === 'out' || k === 'wrap' || k === 'tunnel' ? argv[++i] : Number(argv[++i]);
    if (k !== 'out' && k !== 'wrap' && k !== 'tunnel' && !Number.isFinite(o[k])) { console.error(`${argv[i - 1]} needs a number`); process.exit(2); }
  }
  if (o.pack && o.out) { console.error('--pack and --out exclude each other'); process.exit(2); }
  if (o.pack) o.out = path.join(root, 'minecraft');
  if (!o.out) { console.error('--out or --pack is required'); process.exit(2); }
  return o;
}

function write(file, data) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, typeof data === 'string' ? data : JSON.stringify(data, null, 2) + '\n');
}

const r3 = (v) => Math.round(v * 1000) / 1000;
const r6 = (v) => Math.round(v * 1e6) / 1e6;

// Cave biome zones. 1) The router's depth (read only by the biome lookup and the aquifers' deep-dark rule) becomes
// -max(depth, 0) - 0.01, so no climate window, TerraBlender region, Regions Unexplored rule or Alex's Caves condition
// (depth >= 0.15) places a cave biome any more: underground takes the biome of the surface above. 2) A lithostitched:
// cellular grid (h x v blocks; v 0 for 2D) gives each cell a value; a cell with value < share holds a zone, the points
// within r blocks of its centre (distance_1) where the climate key depth <= -0.2 (real depth >= 0.19). Never read depth
// through the named minecraft:overworld/depth: it reruns Terralith's offset spline per lookup (10x slower, zones1).
// 3) One force_placement per cave biome takes a slice of [0, share) by weight. Injector keys that are density functions are evaluated outside C2ME's
// compiler (the pools finding, 2026-11-20); the router wrap is vanilla types only.
const DF = 'kubejs/data/faetouched/worldgen/density_function/cave_zone';
const INJ = 'kubejs/data/faetouched/lithostitched/biome_injector/cave_zone';
function zones(o) {
  const [h, v, r, share] = o.zones; // r 0: whole cells, no distance key
  const zd = o.zoneDepth !== undefined ? o.zoneDepth : -0.2; // climate depth cut: -0.2 is real depth >= 0.19
  const spec = JSON.parse(fs.readFileSync(path.join(__dirname, 'cave-biomes.json'), 'utf8'));
  const grid = v > 0 ? { horizontal: h, vertical: v } : { horizontal: h }; // v 0: 2D cells, whole columns
  const cell = (ret) => ({ type: 'lithostitched:cellular', grid_dimensions: grid, jitter: 0.4, return_type: ret, salt: 4417 });
  if (r > 0) write(path.join(o.out, DF, 'dist.json'), cell('distance_1')); // whole cells (r 0) need no distance
  // cell_value is the same for every point of a cell; used as it is (the pools scramble it, which evaluates the
  // cellular grid twice per lookup)
  write(path.join(o.out, DF, 'pick.json'), cell('cell_value'));
  write(path.join(o.out, 'kubejs/data/faetouched/lithostitched/worldgen_modifier/cave_depth.json'), {
    type: 'lithostitched:wrap_noise_router',
    dimension: 'minecraft:overworld',
    target: 'depth',
    priority: 1000,
    // -max(depth, 0) - 0.01: every cave window (depth >= 0.15) and Alex's Caves' test fail, the surface biome's depth
    // point 0 is nearest, and the injectors below read the free climate key (depth <= -0.2 is real depth >= 0.19).
    // Above the terrain (water over an ocean floor, air) real depth is negative; plain -depth turned that positive and
    // put lush caves on the ocean surface (zones2, 2026-11-21), so it is clamped to 0 first and reads -0.01.
    wrapper_function: { type: 'minecraft:add', argument1: { type: 'minecraft:mul', argument1: { type: 'minecraft:max', argument1: { type: 'lithostitched:wrapped_marker' }, argument2: 0 }, argument2: -1 }, argument2: -0.01 },
  });
  const inj = (b, priority, params) => write(path.join(o.out, INJ, b.biome.replace(/[:/]/g, '_') + '.json'), { type: 'lithostitched:force_placement', dimension: 'minecraft:overworld', biome: b.biome, priority: priority, parameters: params });
  // special rules, priority 890 so they win over the even slices (lower runs first):
  //   deep_ocean: every zone cell under deep ocean (Abyssal Chasm lives on the deep ocean floor; a slice of its own
  //     filled only where its cells fell under deep ocean, 0.17% in run optionA)
  //   window: placed by its own climate window, outside the zones (used for deep dark until it was removed, 2026-11-22; unused now)
  for (const b of spec.biomes.filter((x) => x.rule === 'deep_ocean')) inj(b, 890, Object.assign({ depth: { max_inclusive: zd } }, b.conditions || {}, r > 0 ? { 'faetouched:cave_zone/dist': { max_inclusive: r } } : {}, { 'faetouched:cave_zone/pick': { max_inclusive: share } }));
  for (const b of spec.biomes.filter((x) => x.rule === 'window')) inj(b, 890, b.parameters);
  const pool = spec.biomes.filter((x) => !x.rule);
  const total = pool.reduce((s, b) => s + (b.weight || 1), 0);
  let at = 0;
  for (const b of pool) {
    const lo = at;
    at += (share * (b.weight || 1)) / total;
    // ParameterMap keeps the keys in a HashMap, so they are checked in hash order (the first miss stops)
    const params = Object.assign({ depth: { max_inclusive: zd } }, b.conditions || {}, r > 0 ? { 'faetouched:cave_zone/dist': { max_inclusive: r } } : {}, {
      'faetouched:cave_zone/pick': { min_inclusive: r6(lo), max_inclusive: r6(at) },
    });
    inj(b, 900, params);
  }
  // the three biomes the author disables: Alex's Caves' own switch (the depth wrap already stops its placement)
  for (const id of spec.disabled) {
    const name = id.split(':')[1];
    const src = path.join(root, 'minecraft', 'config', 'alexscaves_biome_generation', name + '.json');
    // a one-line text change, so the rest of Alex's Caves' file keeps its own formatting
    const text = fs.readFileSync(src, 'utf8');
    const from = '"disabled_completely": false';
    if (text.includes('"disabled_completely": true')) { write(path.join(o.out, 'config', 'alexscaves_biome_generation', name + '.json'), text); continue; } // already off
    if (text.split(from).length !== 2) throw new Error(src + ': expected one ' + from);
    write(path.join(o.out, 'config', 'alexscaves_biome_generation', name + '.json'), text.split(from).join('"disabled_completely": true'));
  }
  return `zones: cells ${h}x${v}, r ${r}, share ${share}, ${pool.length} in the pool, ${spec.biomes.length - pool.length} by special rules, ${spec.disabled.length} disabled`;
}

async function main() {
  const o = parse(process.argv.slice(2));
  if (o.pack) {
    if (o.zones && fs.existsSync(path.join(o.out, INJ))) { console.error(`${path.join(o.out, INJ)} exists: recycle it first to regenerate`); process.exit(2); }
  } else if (fs.existsSync(o.out) && fs.readdirSync(o.out).length) { console.error(`${o.out} is not empty`); process.exit(2); }
  const done = [];
  if (!o.pack) { write(path.join(o.out, 'kubejs', 'server_scripts', 'zz_cave_share.js'), fs.readFileSync(SAMPLER, 'utf8')); done.push('sampler'); }
  if (o.bc !== undefined || o.cavern !== undefined || o.cavernChance !== undefined || o.bcXz !== undefined || o.bcY !== undefined) {
    const buf = fs.readFileSync(BC_JAR);
    const entry = jar.readEntries(buf).find((e) => e.name === BC_FILE);
    if (!entry) throw new Error(`${BC_FILE} not in ${BC_JAR}`);
    const bc = JSON.parse(jar.readEntry(buf, entry).toString('utf8'));
    const cfg = bc.config;
    if (cfg.cave_layers.length !== 1 || cfg.cavern_layers.length !== 1) throw new Error('unexpected Better Caves layout');
    for (const c of cfg.cave_layers[0].carvers) {
      if (o.bc !== undefined) c.advanced.noise_threshold = r3(c.advanced.noise_threshold - o.bc);
      // the noise is read at (x * xz_compression, y * y_compression, z * xz_compression): a smaller value makes wider
      // (xz) or taller (y) tunnels, spaced further apart, at about the same share of open space
      if (o.bcXz !== undefined) c.xz_compression = r3(c.xz_compression * o.bcXz);
      if (o.bcY !== undefined) c.y_compression = r3(c.y_compression * o.bcY);
    }
    for (const c of cfg.cavern_layers[0].carvers) if (o.cavern !== undefined) c.advanced.noise_threshold = r3(c.advanced.noise_threshold - o.cavern);
    if (o.cavernChance !== undefined) cfg.cavern_layers[0].cavern_spawn_chance = o.cavernChance;
    write(path.join(o.out, 'kubejs', BC_FILE), bc);
    done.push(`better_cave: caves ${cfg.cave_layers[0].carvers.map((c) => c.advanced.noise_threshold + ' xz ' + c.xz_compression + ' y ' + c.y_compression).join('/')}, caverns ${cfg.cavern_layers[0].carvers.map((c) => c.advanced.noise_threshold).join('/')} at chance ${cfg.cavern_layers[0].cavern_spawn_chance}`);
  }
  if (o.cheese !== undefined) {
    write(path.join(o.out, 'kubejs', 'data', 'faetouched', 'lithostitched', 'worldgen_modifier', 'cave_cheese.json'), {
      type: 'lithostitched:wrap_density_function',
      target_function: 'terralith:overworld/reference/cave_cheese',
      wrapper_function: { type: 'minecraft:add', argument1: { type: 'lithostitched:wrapped_marker' }, argument2: o.cheese },
    });
    done.push(`cave_cheese + ${o.cheese}`);
  }
  // --wrap "df=d,df=d": add d to named density functions (wrap_density_function, vanilla add only, for C2ME); a
  // negative d means more air where that function carves (noodle, spaghetti_2d: thicker noise tunnels)
  if (o.wrap) {
    for (const part of o.wrap.split(',')) {
      const [df, d] = part.split('=');
      if (!/^[a-z0-9_]+:[a-z0-9_\/]+$/.test(df) || !Number.isFinite(Number(d))) throw new Error('--wrap needs df=d pairs: ' + part);
      write(path.join(o.out, 'kubejs', 'data', 'faetouched', 'lithostitched', 'worldgen_modifier', 'cave_wrap_' + df.replace(/[:/]/g, '_') + '.json'), {
        type: 'lithostitched:wrap_density_function',
        target_function: df,
        wrapper_function: { type: 'minecraft:add', argument1: { type: 'lithostitched:wrapped_marker' }, argument2: Number(d) },
      });
      done.push(df + ' + ' + d);
    }
  }
  // --tunnel "p,hmin,hmax,vmin,vmax": a second, wide tunnel carver beside Better Caves: vanilla's minecraft:cave type
  // (worm tunnels and rooms) with larger radius multipliers (vanilla: h 0.7-1.4, v 0.8-1.3, probability 0.15), kept
  // below Y 40 so it rarely opens the surface, added to #minecraft:is_overworld like Better Caves' own carvers
  if (o.tunnel) {
    const [p, hmin, hmax, vmin, vmax] = o.tunnel.split(',').map(Number);
    if (![p, hmin, hmax, vmin, vmax].every(Number.isFinite)) throw new Error('--tunnel is p,hmin,hmax,vmin,vmax');
    write(path.join(o.out, 'kubejs/data/faetouched/worldgen/configured_carver/great_tunnel.json'), {
      type: 'minecraft:cave',
      config: {
        probability: p,
        y: { type: 'minecraft:uniform', min_inclusive: { above_bottom: 8 }, max_inclusive: { absolute: 40 } },
        yScale: { type: 'minecraft:uniform', min_inclusive: 0.3, max_exclusive: 0.9 },
        lava_level: { above_bottom: 8 },
        replaceable: '#minecraft:overworld_carver_replaceables',
        horizontal_radius_multiplier: { type: 'minecraft:uniform', min_inclusive: hmin, max_exclusive: hmax },
        vertical_radius_multiplier: { type: 'minecraft:uniform', min_inclusive: vmin, max_exclusive: vmax },
        floor_level: { type: 'minecraft:uniform', min_inclusive: -1.0, max_exclusive: -0.4 },
      },
    });
    write(path.join(o.out, 'kubejs/data/faetouched/neoforge/biome_modifier/add_great_tunnel.json'), {
      type: 'neoforge:add_carvers', biomes: '#minecraft:is_overworld', carvers: 'faetouched:great_tunnel', step: 'air',
    });
    done.push(`great_tunnel p ${p}, h ${hmin}-${hmax}, v ${vmin}-${vmax}`);
  }
  // --pillar-xz n: Terralith's cave pillars (its data/minecraft/worldgen/density_function/overworld/caves/pillars.json)
  // with the minecraft:pillar noise's xz_scale set to n (Terralith: 25). Smaller stretches the pattern sideways: wider
  // columns, spaced further apart (12: about 2x wider, about 4x fewer per area). A wrap that keeps the original can't
  // reach the noise's xz_scale inside it, so this replaces the file by its path from kubejs/data (vanilla types only).
  if (o.pillarXz !== undefined) {
    const tj = path.join(root, 'minecraft', 'mods', 'Terralith_1.21.1_v2.6.2_Neoforge.jar');
    const name = 'data/minecraft/worldgen/density_function/overworld/caves/pillars.json';
    const buf = fs.readFileSync(tj);
    const entry = jar.readEntries(buf).find((e) => e.name === name);
    if (!entry) throw new Error(name + ' not in ' + tj);
    const text = jar.readEntry(buf, entry).toString('utf8');
    const from = '"noise": "minecraft:pillar",\n          "xz_scale": 25.0,';
    if (text.split(from).length !== 2) throw new Error('pillar noise block not found once in Terralith\'s pillars.json');
    write(path.join(o.out, 'kubejs', name), text.split(from).join('"noise": "minecraft:pillar",\n          "xz_scale": ' + o.pillarXz.toFixed(1) + ','));
    done.push('pillars xz_scale ' + o.pillarXz);
  }
  if (o.zones) done.push(zones(o));
  console.log(`${o.out}: ${done.join('; ')}`);
}

main().catch((e) => { console.error(e.stack || String(e)); process.exit(1); });
