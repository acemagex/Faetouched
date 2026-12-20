// Step 3 probe: run /biome share on the headless server with other TerraBlender region weights.
// node share-variant.js <tag> V=<vanilla> BP=<bop primary> BS=<bop secondary> BR=<bop rare> W1=<bwg1> W2=<bwg2> W3=<bwg3>
// Only the scratch server's copies change (overlay: config-edits.json for the .toml files, a whole copy of BWG's json).
const { spawnSync } = require('child_process'); const fs = require('fs'); const path = require('path');
const root = 'C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched';
const scratch = path.dirname(__filename);
const [tag, ...kv] = process.argv.slice(2);
if (!tag || !/^[a-z0-9-]+$/.test(tag)) throw new Error('tag first, lowercase');
const w = {};
for (const a of kv) { const m = /^(V|BP|BS|BR|W1|W2|W3)=(\d+)$/.exec(a); if (!m) throw new Error('bad arg ' + a); w[m[1]] = Number(m[2]); }
const overlay = path.join(scratch, 'share-overlays', tag);
if (fs.existsSync(overlay)) throw new Error('overlay exists: ' + overlay);
fs.mkdirSync(path.join(overlay, 'config', 'biomeswevegone'), { recursive: true });
const edits = [];
if ('V' in w) edits.push({ file: 'config/terrablender.toml', key: 'vanilla_overworld_region_weight', value: w.V });
if ('BP' in w) edits.push({ file: 'config/biomesoplenty/generation.toml', key: 'bop_primary_overworld_region_weight', value: w.BP });
if ('BS' in w) edits.push({ file: 'config/biomesoplenty/generation.toml', key: 'bop_secondary_overworld_region_weight', value: w.BS });
if ('BR' in w) edits.push({ file: 'config/biomesoplenty/generation.toml', key: 'bop_overworld_rare_region_weight', value: w.BR });
fs.writeFileSync(path.join(overlay, 'config-edits.json'), JSON.stringify(edits, null, 1));
const bwgFile = path.join(root, 'minecraft/config/biomeswevegone/world_generation.json');
let bwg = fs.readFileSync(bwgFile, 'utf8');
for (const [k, key] of [['W1', 'region_1_weight'], ['W2', 'region_2_weight'], ['W3', 'region_3_weight']]) {
  if (!(k in w)) continue;
  const re = new RegExp(`"${key}": \\d+`, 'g');
  const n = (bwg.match(re) || []).length; if (n !== 1) throw new Error(`${key} found ${n}x`);
  bwg = bwg.replace(re, `"${key}": ${w[k]}`);
}
fs.writeFileSync(path.join(overlay, 'config', 'biomeswevegone', 'world_generation.json'), bwg);
const collect = path.join(root, 'minecraft/local/size-tests', 'share-' + tag);
console.log('overlay', overlay, JSON.stringify(w));
const res = spawnSync('node', [path.join(root, 'tools/headless-test.js'), 'run', '--tier', 'full', '--seed', '7637826658531608882', '--overlay', overlay, '--commands', path.join(scratch, 'share-commands.json'), '--collect-dir', collect, '--timeout', '60'], { cwd: root, encoding: 'utf8', maxBuffer: 1 << 28 });
fs.writeFileSync(path.join(scratch, `share-${tag}.log`), (res.stdout || '') + (res.stderr || ''));
console.log('headless exit', res.status);
if (res.status !== 0) process.exit(res.status || 1);
const m = spawnSync('node', [path.join(scratch, 'modtotals.js'), path.join(collect, 'biome-share.json'), '--json', path.join(scratch, `mt-${tag}.json`)], { encoding: 'utf8' });
console.log(m.stdout, m.stderr);
