// Stub test of spike tier B (B-089; prototypes/suite-spike/tier-b.md): the gate, the server half's stamping script and
// the B2 and B5 tests' verdicts, with the game faked (a Multiblocked2 machine that runs a recipe in 10 ticks and posts the
// two events the script listens to). B1 and B4 are single API calls with simple verdicts; the stub can't say anything
// about them that their first run in game won't, so they are not faked here.
// Usage: node prototypes/test-world/stub/tierb.js             the cases
//        node prototypes/test-world/stub/tierb.js --mutants   the control: each mutant breaks one behaviour and must fail
// It fakes only what the scripts touch (no Rhino, no game): it checks the scripts' logic, not KubeJS's or MBD2's API names.
'use strict';
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const { spawnSync } = require('child_process');

const DIR = path.join(__dirname, '../../../minecraft/kubejs/server_scripts/test_world');
const FILES = ['runner.js', 'spike_tier_b.js', 'tests/b2_machine_stamps_output.js', 'tests/b5_callback_cost.js'];

// --- Mutants (the control): [name, file, from, to]; each must make some case fail ---
const MUTANTS = [
  ['gate ignored by the server half', 'spike_tier_b.js', 'if (SPIKE_B_ON) {', 'if (true) {'],
  ['runner gate always open', 'runner.js', "  if (name == 'spike-b') {\n    try {", "  if (true) return true\n  if (name == 'spike-b') {\n    try {"],
  ['runner gate open on a missing file', 'runner.js', "      return text != 'null' && text.length > 0\n    } catch (err) { return false }\n  }\n  return false", "      return text.length > 0\n    } catch (err) { return false }\n  }\n  return false"],
  ['stale mark: the input is never read', 'spike_tier_b.js', "        server.persistentData.putInt(SPIKE_B2_KEY_MARK, typeof mark == 'number' ? mark : -1)\n", ''],
  ['fluid never stamped', 'spike_tier_b.js', '          tank.setFluid(stamped)\n', ''],
  ['item never stamped', 'spike_tier_b.js', '        if (mark >= 0 && !st.isEmpty()) st.set(TwDataComponents.CUSTOM_DATA, spikeMarkTag(mark))\n', ''],
  ['outputs not emptied between runs', 'tests/b2_machine_stamps_output.js', "        slot('out_item').extractItem(0, 64, false)\n        tank().setFluid(FluidStackClass.EMPTY)\n", ''],
  ['item row passes whatever it carries', 'tests/b2_machine_stamps_output.js', "run.item.mark === run.mark ? 'pass' : 'fail'", "'pass'"],
  ['script errors not reported', 'tests/b2_machine_stamps_output.js', '      if (errors.length) {', '      if (false) {'],
  ['a run that never ends passes', 'tests/b2_machine_stamps_output.js', "          t.done('error', 'run ' + runs.length + ' never finished", "          t.done('pass', 'run ' + runs.length + ' never finished"],
  ['no registration check', 'tests/b2_machine_stamps_output.js', 'if (!TwRegistries.BLOCK.keySet().contains(twRl(SPIKE_MACHINE_ID))) {', 'if (false) {'],
  ['B5 call count unchecked', 'tests/b5_callback_cost.js', '    if (calls != expected) {', '    if (false) {'],
  ['B5 budget ignored', 'tests/b5_callback_cost.js', '    if (msPerTick < BUDGET_MS) t.pass', '    if (true) t.pass'],
];

function sources() {
  const m = process.env.TIERB_MUTANT ? MUTANTS.find((x) => x[0] === process.env.TIERB_MUTANT) : null;
  return FILES.map((f) => {
    let text = fs.readFileSync(path.join(DIR, f), 'utf8');
    if (m && m[1] === f) text = text.split(m[2]).join(m[3]);
    return { f, text };
  });
}

if (process.argv[2] === '--mutants') {
  let bad = 0;
  for (const [name, file, from] of MUTANTS) {
    const n = fs.readFileSync(path.join(DIR, file), 'utf8').split(from).length - 1;
    if (n !== 1) { console.log('SKIP ' + name + ': matched ' + n + ' times in ' + file); bad++; continue; }
    const r = spawnSync(process.execPath, [__filename], { encoding: 'utf8', env: Object.assign({}, process.env, { TIERB_MUTANT: name }) });
    const caught = r.status !== 0;
    console.log((caught ? 'caught  ' : 'MISSED  ') + name + (caught ? ': ' + ((r.stdout.split('\n').find((l) => l.startsWith('FAIL')) || r.stderr.split('\n')[0] || '').slice(0, 160)) : ''));
    if (!caught) bad++;
  }
  console.log(bad ? bad + ' not caught' : 'every mutant caught (' + MUTANTS.length + ')');
  process.exit(bad ? 1 : 0);
}

let failures = 0;
const check = (cond, what) => { console.log((cond ? 'ok   ' : 'FAIL ') + what); if (!cond) failures++; };

// --- Fakes ---

class Tag {
  constructor(m) { this.m = new Map(m || []); }
  contains(k) { return this.m.has(k); }
  getInt(k) { return this.m.has(k) ? this.m.get(k) : 0; }
  putInt(k, v) { this.m.set(k, Number(v)); }
  copy() { return new Tag(this.m); }
}
const CUSTOM_DATA = { name: 'minecraft:custom_data' };
const CustomData = { of: (tag) => ({ copyTag: () => tag.copy() }) };
const item = (id) => ({ id });

class Stack {
  constructor(it, count, comps) { this.it = it; this.count = count; this.comps = new Map(comps || []); }
  get(type) { return this.comps.has(type.name) ? this.comps.get(type.name) : null; }
  set(type, v) { this.comps.set(type.name, v); }
  isEmpty() { return this.count <= 0 || this.it == null; }
  getCount() { return this.count; }
  getItem() { return this.it; }
  copy() { return new Stack(this.it, this.count, this.comps); }
}
const EMPTY_ITEM = () => new Stack(null, 0);
class FStack {
  constructor(fluid, amount, comps) { this.fluid = fluid; this.amount = amount; this.comps = new Map(comps || []); }
  get(type) { return this.comps.has(type.name) ? this.comps.get(type.name) : null; }
  set(type, v) { this.comps.set(type.name, v); }
  isEmpty() { return this.amount <= 0 || this.fluid == null; }
  getFluid() { return this.fluid; }
  getAmount() { return this.amount; }
  copy() { return new FStack(this.fluid, this.amount, this.comps); }
}
const FLUID_EMPTY = new FStack(null, 0);

function slot() {
  return {
    stack: EMPTY_ITEM(),
    getStackInSlot() { return this.stack; },
    insertItem(i, st, sim) { if (!this.stack.isEmpty()) return st; if (!sim) this.stack = st.copy(); return EMPTY_ITEM(); },
    extractItem(i, n, sim) { const out = this.stack; if (!sim) this.stack = EMPTY_ITEM(); return out; },
  };
}

// opts: gate ('open' | 'shut' | 'broken'), machineFile (bool), recipeType (bool), machineRuns (bool), mbd (bool: MBD2 events
// exist), brokenFinish (bool: the out_fluid trait has no storages), clockStep (ms a clock read advances), itemSetIgnored
// (bool: the output ingot ignores component writes), scriptThrows (bool: the input slot throws while the start event runs),
// forEachSkips (bool: ArrayList.forEach calls nothing)
function world(opts) {
  const pd = new Map();
  const machines = new Map();
  const recipes = new Set();
  const server = {
    tick: 0, log: [],
    persistentData: { contains: (k) => pd.has(k), getString: (k) => pd.get(k), putString: (k, v) => pd.set(k, String(v)), putInt: (k, v) => pd.set(k, Number(v)), getInt: (k) => pd.get(k), remove: (k) => pd.delete(k), _map: pd },
    getTickCount: () => server.tick,
    getWorldData: () => ({ getLevelName: () => 'tierb' }),
    getServerDirectory: () => { throw new Error('Class not allowed'); },
    isDedicated: () => false,
    getPlayerList: () => ({ getPlayers: () => ({ size: () => 0, get: () => null }) }),
    getRecipeManager: () => ({ byKey: (rl) => ({ isPresent: () => recipes.has(String(rl)) }) }),
    runCommandSilent: (c) => {
      const m = / run setblock (-?\d+) (-?\d+) (-?\d+) (\S+) replace$/.exec(c);
      if (m && m[4] === 'faetouched:spike_machine' && opts.machineFile) machines.set(m[1] + ',' + m[2] + ',' + m[3], machine());
      return 1;
    },
  };
  const lvl = (dim) => ({
    getDimension: () => dim,
    getSharedSpawnPos: () => ({ getX: () => 0, getY: () => -60, getZ: () => 0 }),
    getBlockEntity: (pos) => { const mc = machines.get(pos.key); return mc ? { getMetaMachine: () => mc } : null; },
    getChunkSource: () => ({ getChunkNow: () => ({}) }),
    isClientSide: () => false,
    getServer: () => server,
  });
  const levels = [lvl('minecraft:overworld'), lvl('faetouched:testlab')];
  server.getAllLevels = () => ({ iterator: () => { let i = 0; return { hasNext: () => i < levels.length, next: () => levels[i++] }; } });

  const handlers = {};
  const mbd = {};
  function machine() {
    const traits = { in_item: { storage: slot() }, out_item: { storage: slot() }, out_fluid: { storages: [{ fluid: FLUID_EMPTY, getFluid() { return this.fluid; }, setFluid(f) { this.fluid = f; } }] } };
    if (opts.brokenFinish) traits.out_fluid = {};
    return { traits, working: 0, getTraitByName: (n) => traits[n] || null, getLevel: () => levels[1] };
  }
  // The machine's recipe logic, much simplified: a run starts when the input holds raw iron and both outputs are empty
  // (a marked output refuses a plain one: B6/B7, known from the code), takes the input, and ends 10 ticks later.
  const fire = (ev, mc) => { if (mbd[ev]) mbd[ev]({ event: { machine: mc } }); };
  function tickMachines() {
    if (!opts.machineRuns || !recipes.has('faetouched:spike_b2')) return;
    machines.forEach((mc) => {
      const t = mc.traits;
      if (mc.working > 0) {
        if (--mc.working > 0) return;
        t.out_item.storage.stack = new Stack(item('minecraft:iron_ingot'), 1);
        if (opts.itemSetIgnored) t.out_item.storage.stack.set = () => {};
        if (t.out_fluid.storages) t.out_fluid.storages[0].fluid = new FStack('minecraft:water', 100);
        fire('onRecipeFinish', mc);
        return;
      }
      const tank = t.out_fluid.storages ? t.out_fluid.storages[0].fluid : FLUID_EMPTY;
      if (t.in_item.storage.stack.isEmpty() || !t.out_item.storage.stack.isEmpty() || !tank.isEmpty()) return;
      const read = t.in_item.storage.getStackInSlot;
      if (opts.scriptThrows) t.in_item.storage.getStackInSlot = () => { throw new Error('slot read refused'); };
      fire('onBeforeRecipeWorking', mc);
      t.in_item.storage.getStackInSlot = read;
      t.in_item.storage.stack = EMPTY_ITEM();
      mc.working = 10;
    });
  }

  let clock = 0;
  const on = (ev) => (fn) => { handlers[ev] = fn; };
  const ctx = {
    console: { info: (s) => server.log.push(String(s)), error: (s) => server.log.push('ERROR ' + s) },
    Java: {
      loadClass: (n) => {
        if (n === 'net.minecraft.core.BlockPos') return function (x, y, z) { this.key = x + ',' + y + ',' + z; };
        if (n === 'net.minecraft.world.item.ItemStack') return function (it, count) { return new Stack(it, count); };
        if (n === 'net.minecraft.core.component.DataComponents') return { CUSTOM_DATA, POTION_CONTENTS: { name: 'minecraft:potion_contents' } };
        if (n === 'net.minecraft.world.item.component.CustomData') return CustomData;
        if (n === 'net.minecraft.nbt.CompoundTag') return function () { return new Tag(); };
        if (n === 'net.minecraft.resources.ResourceLocation') return { parse: (s) => String(s) };
        if (n === 'net.minecraft.core.registries.BuiltInRegistries') {
          return {
            ITEM: { get: (rl) => item(String(rl)), getKey: (it) => it == null ? 'minecraft:air' : it.id },
            FLUID: { getKey: (f) => String(f) },
            BLOCK: { keySet: () => ({ contains: (rl) => String(rl) === 'faetouched:spike_machine' ? !!opts.machineFile : true }) },
          };
        }
        if (n === 'net.neoforged.neoforge.fluids.FluidStack') return { EMPTY: FLUID_EMPTY };
        if (n === 'java.util.ArrayList') return function () { const a = []; return { add: (x) => a.push(x), forEach: (fn) => { if (!opts.forEachSkips) a.forEach((x) => fn(x)); }, size: () => a.length }; };
        return new Proxy(function () {}, { get: () => ({}) });
      },
    },
    ServerEvents: { loaded: on('loaded'), tick: on('tick'), commandRegistry: on('commands'), recipes: on('recipes'), modifyRecipeResult: (id, fn) => { handlers['modify ' + id] = fn; } },
    PlayerEvents: { loggedIn: on('loggedIn') },
    JsonIO: {
      write: () => {},
      readString: (p) => {
        if (String(p) !== 'local/spike.json') return 'null';
        if (opts.gate === 'broken') throw new Error('Unterminated object');
        return opts.gate === 'open' ? '{"on":true}' : 'null';
      },
    },
    Text: { of: (s) => ({ s, gold() { return this; }, white() { return this; }, gray() { return this; }, aqua() { return this; }, red() { return this; }, green() { return this; }, yellow() { return this; }, underlined() { return this; }, clickOpenFile() { return this; }, clickCopy() { return this; }, clickSuggestCommand() { return this; }, hover() { return this; } }), empty: () => ({}), joinSep: () => ({}) },
    Fluid: { of: (id, amount) => ({ id, amount }) },
    Utils: { getSystemTime: () => (clock += (opts.clockStep || 1)) },
  };
  if (opts.mbd !== false) ctx.MBDMachineEvents = { onBeforeRecipeWorking: (id, fn) => { if (id === 'faetouched:spike_machine') mbd.onBeforeRecipeWorking = fn; }, onRecipeFinish: (id, fn) => { if (id === 'faetouched:spike_machine') mbd.onRecipeFinish = fn; } };
  vm.createContext(ctx);
  for (const s of sources()) vm.runInContext(s.text, ctx, { filename: s.f });

  // The recipes event: what the server half adds.
  if (handlers.recipes) {
    const chain = (onId) => { const c = new Proxy({}, { get: (o, k) => (k === 'id' ? (id) => { onId(String(id)); return c; } : () => c) }); return c; };
    const event = {
      recipes: { faetouched: { spike_run: () => { if (!opts.recipeType) throw new Error('spike_run is not a function'); return chain((id) => recipes.add(id)); } } },
      shapeless: () => chain((id) => recipes.add(id)),
    };
    handlers.recipes(event);
  }
  return {
    server, handlers, mbd, recipes, ctx,
    run(ids, maxTicks) {
      pd.set('faetouched_testworld_request', ids);
      for (server.tick = 1; server.tick < (maxTicks || 1500); server.tick++) {
        handlers.tick({ server });
        tickMachines();
        if (pd.has('faetouched_testworld_report') && JSON.parse(pd.get('faetouched_testworld_report')).finished) break;
      }
      const report = JSON.parse(pd.get('faetouched_testworld_report'));
      return Object.fromEntries(report.tests.map((t) => [t.id, t]));
    },
  };
}

const ok = { gate: 'open', machineFile: true, recipeType: true, machineRuns: true };

// --- The gate shut: nothing of tier B is registered, and its tests are skipped ---
for (const gate of ['shut', 'broken']) {
  const w = world(Object.assign({}, ok, { gate }));
  check(!w.handlers.recipes && !Object.keys(w.handlers).some((k) => /^modify /.test(k)) && !w.mbd.onBeforeRecipeWorking && !w.mbd.onRecipeFinish, 'gate ' + gate + ': the server half registers no recipe, no result handler and no machine handler');
  const by = w.run('B2,B5');
  check(by.B2.status === 'skipped' && /gate off: spike-b/.test(by.B2.note) && by.B5.status === 'skipped', 'gate ' + gate + ': B2 and B5 are skipped with the gate named: ' + by.B2.note);
}

// --- The gate open, everything in place: both runs stamped, item and fluid ---
{
  const w = world(ok);
  check(w.recipes.has('faetouched:spike_b2') && w.recipes.has('faetouched:spike_b1') && typeof w.handlers['modify faetouched:spike_b1'] == 'function' && w.mbd.onRecipeFinish, 'gate open: both recipes, the result handler and the machine handlers are registered');
  const by = w.run('B2,B5');
  const rows = by.B2.rows.map((r) => r.name + '=' + r.status);
  check(by.B2.status === 'pass' && by.B2.rows.length === 4 && by.B2.rows.every((r) => r.status === 'pass'), 'B2 passes with four passing rows: ' + by.B2.status + ' ' + rows.join(', ') + ' ' + by.B2.note);
  const runs = by.B2.data.runs || [];
  check(runs.length === 2 && runs[0].item.mark === 1 && runs[1].item.mark === 2 && runs[1].fluid.mark === 2, 'the data keeps each run\'s output and the trace: ' + JSON.stringify(runs.map((r) => [r.item.mark, r.fluid.mark])));
  check(runs.length === 2 && runs[1].trace.some((e) => e.event === 'onRecipeFinish' && e.itemBefore.mark === null), 'the trace shows the output came out of the machine plain, before the stamp');
  check(!w.server.persistentData.contains('faetouched_spike_b2_trace'), 'B2\'s cleanup removes the stamping script\'s scratch keys');
  check(by.B5.status === 'pass' && by.B5.data.calls === by.B5.data.rounds * 300 && by.B5.data.totalMs >= 100, 'B5 times whole rounds to at least 100 ms and passes under budget: ' + by.B5.note);
}

// --- B5 over budget fails, and says the number ---
{
  const w = world(Object.assign({}, ok, { clockStep: 40 }));
  const by = w.run('B5');
  check(by.B5.status === 'fail' && /ms a tick/.test(by.B5.note), 'B5 over budget fails with its number: ' + by.B5.note);
}

// --- Setup faults are errors, never a pass or a fail ---
{
  const by = world(Object.assign({}, ok, { machineFile: false })).run('B2');
  check(by.B2.status === 'error' && /not registered/.test(by.B2.note), 'no machine file: B2 is an error: ' + by.B2.note);
}
{
  const w = world(Object.assign({}, ok, { recipeType: false }));
  const by = w.run('B2');
  check(by.B2.status === 'error' && /not loaded/.test(by.B2.note) && w.server.log.some((l) => /ERROR \[spike\] the B2 machine recipe could not be made/.test(l)), 'no recipe type at launch: logged, and B2 is an error: ' + by.B2.note);
}
{
  const by = world(Object.assign({}, ok, { machineRuns: false })).run('B2');
  check(by.B2.status === 'error' && /never finished/.test(by.B2.note), 'a machine that never runs: B2 is an error: ' + by.B2.note);
}
{
  const by = world(Object.assign({}, ok, { brokenFinish: true })).run('B2');
  check(by.B2.status === 'error', 'a machine without its fluid trait: B2 is an error: ' + by.B2.status + ' ' + by.B2.note);
}

// --- No stamping script at all (MBD2's events missing): the outputs come out plain, and B2 fails, saying so ---
{
  const w = world(Object.assign({}, ok, { mbd: false }));
  const by = w.run('B2');
  check(by.B2.status === 'fail' && by.B2.rows.some((r) => /never fired/.test(r.note)) && w.server.log.some((l) => /MBDMachineEvents is missing/.test(l)), 'no machine events: B2 fails and the rows say the events never fired: ' + by.B2.status + ' ' + (by.B2.rows[0] || {}).note);
}

// --- The item write doesn't stick but the fluid's does: the item rows fail on their own ---
{
  const by = world(Object.assign({}, ok, { itemSetIgnored: true })).run('B2');
  const st = Object.fromEntries(by.B2.rows.map((r) => [r.name, r.status]));
  check(by.B2.status === 'fail' && st['run 1 item'] === 'fail' && st['run 2 item'] === 'fail' && st['run 1 fluid'] === 'pass', 'an item write that doesn\'t stick: the item rows fail, the fluid rows pass: ' + JSON.stringify(st));
}

// --- The stamping script throws: an error (the script's fault), not a fail ---
{
  const by = world(Object.assign({}, ok, { scriptThrows: true })).run('B2');
  check(by.B2.status === 'error' && by.B2.rows.some((r) => r.status === 'error' && /slot read refused/.test(r.note)), 'a stamping script that throws: B2 is an error naming the throw: ' + by.B2.status + ' ' + ((by.B2.rows[0] || {}).note || by.B2.note));
}

// --- B5's callbacks never run: the call count catches it ---
{
  const by = world(Object.assign({}, ok, { forEachSkips: true })).run('B5');
  check(by.B5.status === 'error' && /ran 0 times/.test(by.B5.note), 'B5 with callbacks that never run is an error, not a cheap pass: ' + by.B5.note);
}

console.log(failures ? failures + ' FAILED' : 'all passed');
process.exit(failures ? 1 : 0);
