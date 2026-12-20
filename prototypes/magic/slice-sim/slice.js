'use strict';
// B-203: the slice of Cantrip's contract, section 5, by the rules of 2.3, 2.4, 2.9, 2.10, 2.13 as reworked.
// Not the engine: a small stand-in to size the sums. Immortal dummies for ceilings, mortal ones for kills.
// B-208 (2026-12-16): the author's chain rule (2.9): one source's chain may set off another's, never its own again in the
// chain it is part of. O1 and O2 hear free hits (include_free), so a chain of one can set off the other.
// CHAINS=old replays B-203's rule (no chain starts a chain); BREAK=off is Cantrip 0.2.0's engine, which has no break yet.
const OLD = process.env.CHAINS === 'old', NOBREAK = process.env.BREAK === 'off';
// B-210 (2026-12-16): break effects counted apart (the author, 153 C); opt.roam: minions go from creature to creature; opt.bite:
// a creature bites the oldest for 10 every 40 ticks; opt.among: they stand among the creatures, so their owner's line, burst
// and zone hit them too, and a kill of one's own counts as any kill (154 A), with L3 on S2 and on S5. All off by default.
const WINDOW = 5;                          // ticks a cast's direct damage is summed over: each link of a chain runs a tick later
const ceil = (n, d) => Math.ceil(n / d - 1e-9);
const SP = {
  S1: { tags: ['sorcery', 'fire'], types: ['fire'], dmg: 6, ch: 12, cd: 0 },
  S2: { tags: ['sorcery', 'lightning'], types: ['lightning'], dmg: 10, ch: 6, cd: 30 },
  S3: { tags: ['sorcery', 'ice'], types: ['ice'], dmg: 7, ch: 5, cd: 40, radius: 3 },
  S4: { tags: ['ritualism', 'poison'], types: ['poison'], dmg: 3, ch: 4, cd: 60, radius: 2.5, dur: 160 },
  S5: { tags: ['summoning'], types: [], ch: 3, cd: 0, n: 1, mdmg: 4, mdur: 400 },
  S6: { tags: ['arcane'], types: ['arcane'], ch: 5, cd: 60 },
};
const PAIR = {
  'S1L1': { bolts: 3, flat: -2 }, 'S3L1': { rad: 1 }, 'S5L1': { n: 1 },
  'S1L2': { add: 'ice', flat: -2 }, 'S3L2': { add: 'lightning', flat: -2 },
  'S2L3': { kill: 1 }, 'S5L3': { burst: 1 },
  'S1L4': { ch: 4 }, 'S2L4': { cd: -10 }, 'S3L4': { ch: 2 }, 'S4L4': { dur: 60 }, 'S6L4': { ch: 3 },
  'S1L5': { burn: 1 }, 'S4L5': { chill: 1 },
  'S3L6': { chillx: 60 }, 'S4L6': { root: 1 }, 'S6L6': { depart: 1 },
};
const E = {
  E1: { hp: 20, r: {} },
  E2: { hp: 60, r: { physical: 50, fire: 50, ice: 50, lightning: -50 }, imm: ['poison'] },
  E3: { hp: 12, r: { dark: 75, holy: -50, arcane: 50, fire: -25 }, imm: ['poison'] },
  BOSS: { hp: 300, r: { lightning: -50 } },
};
function resolve(face, lo) {
  const s = SP[face.s], p = PAIR[face.s + face.l] || {};
  const tags = s.tags.concat(p.add ? [p.add] : []);
  const types = s.types.concat(p.add ? [p.add] : []);
  let pct = 0, flat = p.flat || 0, ch = s.ch + (p.ch || 0), dur = (s.dur || 0) + (p.dur || 0), n = (s.n || 0) + (p.n || 0), md = s.mdmg || 0;
  if (lo.frame === 'F1' && tags.includes('sorcery')) pct += 50;
  if (lo.frame === 'F2' && tags.includes('summoning')) { n += 1; md -= 1; }
  if (lo.wood === 'W1' && tags.includes('fire')) pct += 25;
  if (lo.wood === 'W2' && tags.includes('lightning')) ch += 2;
  if (lo.wood === 'W2' && tags.includes('poison')) dur += 40;
  const dmg = s.dmg ? Math.max(0, Math.ceil((s.dmg * (100 + pct) + flat * 100) / 100 - 1e-9)) : 0;
  return { id: face.s, l: face.l, p, types, dmg, ch, cd: s.cd + (p.cd || 0), radius: s.radius || 0, dur, n, md, mdur: s.mdur };
}
function fight(lo, en, count, ticks, policy, opt) {
  const faces = lo.faces.map(f => resolve(f, lo));
  const has = x => lo.cur.includes(x);
  const T = [];
  for (let i = 0; i < count; i++) T.push({ i, hp: E[en].hp, max: E[en].hp, fill: 0, broke: 0, lock: 0, fired: false, chill: 0, shock: 0, cutf: 0, burn: [], burnNext: 0, root: 0, clear: 0, held: 0, breaks: 0, tick: -1, n: 0, dead: false, dmg: 0 });
  const meter = ceil(E[en].hp * 25, 100);
  const st = { maxHit: 0, castTick: 0, castTickBE: 0, castLife: 0, allTick: 0, allTickBE: 0, free: 0, tickActs: 0, capDrops: 0, total: 0, kill: -1, be: 0, held: 0, chains: 0, broken: 0, lingers: 0, multi: 0, selfStops: 0 };
  let q = [], zones = [], minions = [], ready = faces.map(() => 0), spent = faces.map(() => 0), recover = 0, rid = 0, acts = 0;
  const roots = {}, cdn = {}, once = {};
  const pl = { wards: 0 };
  let now = 0, n2 = 0;
  const alive = () => T.filter(t => !t.dead);
  function res(t, el) {
    let r = (E[en].r[el] || 0);
    if (el === 'lightning' && t.shock > now) r -= 25;
    if (el === 'fire' && t.cutf > now) r -= 25;
    if ((E[en].imm || []).includes(el)) r = 100;
    if (el === 'physical' && r > 99) r = 99;
    return r;
  }
  function admit(root, be) {
    if (acts >= 24) { st.budget = (st.budget || 0) + 1; return false; }
    if (root.free >= 48) { st.budget = (st.budget || 0) + 1; return false; }
    acts++; root.free++; if (!be) root.other++; st.free = Math.max(st.free, root.free); st.tickActs = Math.max(st.tickActs, acts);
    return true;
  }
  function source(id, root, cool, oncePer, src, fn) {
    if (src.includes(id)) { st.selfStops++; return; }
    if ((cdn[id] || 0) > now) return;
    if (oncePer && once[id + '|' + root.id]) return;
    if (!admit(root)) return;
    cdn[id] = now + cool; if (oncePer) once[id + '|' + root.id] = 1;
    if (src.length) st.multi++;
    q.push({ at: now, fn });
  }
  function chain(root, t0, src) {
    if (!(has('R1') || has('R2'))) return;
    st.chains++;
    const order = [t0].concat(alive().filter(t => t !== t0)).slice(0, 3);
    for (const t of order) {
      if (has('R1')) hit(root, t, 3, 'lightning', { free: 1, curio: 1, src });
      if (has('R2') && !t.dead) t.shock = Math.max(t.shock, now + 100);
    }
  }
  function hit(root, t, amt, el, f) {
    f = f || {};
    const src = f.src || [], quiet = f.minion || f.dot || f.marked, heard = !quiet && (!OLD || !f.free && !f.be);   // the pulse's and the minion's marks are inherited
    if (t.dead || amt <= 0) return 0;
    if (t.tick !== now) { t.tick = now; t.n = 0; }
    if (t.n >= 8) { st.capDrops++; return 0; }
    t.n++;
    const r = res(t, el), isB = t.broke > now;
    let e = isB ? (r > 0 ? Math.trunc(r / 2) : r * 2) : r;
    if (e >= 100) return 0;
    const a = ceil(amt * (100 - e), 100);
    if (!NOBREAK && !isB && now >= t.lock) {
      t.fill += a * (r < 0 ? 2 : 1);
      if (t.fill >= meter) {
        t.broke = now + 100; t.lock = now + 200; t.fill = 0; t.fired = false; t.breaks++; st.broken++;
        if (has('O2')) f.brk = 1;
      }
    }
    if (t.broke > now && !t.fired && f.spell && !f.be && lo.ench && !(lo.ench === 'N2' && n2 > now)) {
      if (admit(root, true)) {
        t.fired = true; st.be++;
        if (lo.ench === 'N1') q.push({ at: now, fn: () => hit(root, t, 6, 'arcane', { free: 1, be: 1, marked: quiet }) });
        if (lo.ench === 'N2') { n2 = now + 100; q.push({ at: now, fn: () => { pl.wards = Math.max(pl.wards, Math.min(2, pl.wards + 1)); } }); }
      }
    }
    if (f.brk && heard && (has('R1') || has('R2'))) source('O2', root, 30, false, src, () => chain(root, t, src.concat('O2')));
    const chilled = t.chill > now;
    t.dmg += a; st.total += a; st.maxHit = Math.max(st.maxHit, a);
    const dt = now - root.t;
    if (!f.minion) {
      if (dt <= WINDOW && !f.dot) { if (f.be) { root.tkBE[t.i] += a; } else root.tk[t.i] += a; }
      root.life[t.i] += a;
    } else root.min += a;
    if (!opt.immortal) { t.hp -= a; if (t.hp <= 0) { t.dead = true; killed(root, f); if (!alive().length && st.kill < 0) st.kill = now; } }
    if (heard && chilled && has('O1') && (has('R1') || has('R2'))) source('O1', root, 20, true, src, () => chain(root, t, src.concat('O1')));
    if (!f.free && !f.minion) {
      if (f.radius && has('O3') && (has('R3') || has('R4'))) source('O3', root, 60, true, src, () => { st.lingers++; zones.push({ root, linger: 1, next: now + 20, end: now + 80 }); });
    }
    return a;
  }
  // L3 on S2: a kill by its paid cast casts a free S2; it ignores free, periodic and minions' kills.
  function killed(root, f) {
    if (f.free || f.dot || f.minion || f.s !== 'S2' || !faces.some(x => x.p.kill)) return;
    if (admit(root)) q.push({ at: now, fn: () => { root.casts++; line(root, faces.find(x => x.id === 'S2'), { spell: 1, free: 1, s: 'S2', src: f.src }); } });
  }
  function line(root, s, f) {
    for (const t of alive()) hit(root, t, s.dmg, 'lightning', f);
    if (opt.among) for (const m of minions.slice()) strike(root, m, s.dmg, f);
  }
  // One's own minion struck: nothing resists, it has no meter; its death is a kill, and L3 on S5 bursts under the killer's chain.
  function strike(root, m, amt, f) {
    if (m.hp <= 0 || amt <= 0) return;
    if (m.tick !== now) { m.tick = now; m.n = 0; }
    if (m.n >= 8) return;
    m.n++; m.hp -= amt;
    if (m.hp > 0) return;
    minions = minions.filter(x => x !== m); root.spent = true; st.spentKills = (st.spentKills || 0) + 1;
    killed(root, f); lost(root, f);
  }
  function lost(root, f) {
    if (f.free || f.dot || f.minion || !faces.some(x => x.p.burst)) return;
    if (admit(root)) q.push({ at: now, fn: () => {
      for (const t of alive()) hit(root, t, 6, 'physical', { spell: 1, free: 1 });
      if (opt.among) for (const m of minions.slice()) strike(root, m, 6, { spell: 1, free: 1 });
    } });
  }
  function hold(t, d) {                                     // the immobilizing group, clarity 100
    if (t.dead || t.root > now || t.clear > now) return;
    t.root = now + d; t.clear = now + d + 100; t.held += d;
  }
  function cast(k) {
    const s = faces[k];
    spent[k]++; ready[k] = now + s.cd; recover = now + 10;
    const root = { id: ++rid, t: now, free: 0, other: 0, casts: 0, spent: false, tk: T.map(() => 0), tkBE: T.map(() => 0), life: T.map(() => 0), min: 0, s: s.id };
    roots[rid] = root;
    const main = alive()[0]; if (!main) return;
    if (s.id === 'S1') for (let b = 0; b < (s.p.bolts || 1); b++) for (const el of s.types) { hit(root, main, s.dmg, el, { spell: 1 }); if (s.p.burn) { if (!main.burn.length) main.burnNext = now + 20; main.burn.push({ e: now + 60, root }); if (main.burn.length > 5) main.burn.shift(); } }
    if (s.id === 'S2') line(root, s, { spell: 1, s: 'S2' });
    if (s.id === 'S3') {
      for (const t of alive()) { for (const el of s.types) hit(root, t, s.dmg, el, { spell: 1, radius: 1 }); t.chill = Math.max(t.chill, now + 100 + (s.p.chillx || 0)); }
      if (opt.among) for (const m of minions.slice()) for (const el of s.types) strike(root, m, s.dmg, { spell: 1, el });
    }
    if (s.id === 'S4') zones.push({ root, s, next: now + 20, end: now + s.dur });
    if (s.id === 'S5') for (let i = 0; i < s.n; i++) if (minions.length < 8) minions.push({ root, d: s.md, next: now + 20, end: now + s.mdur, hp: lo.frame === 'F2' ? 30 : 20, no: st.made = (st.made || 0) + 1, tick: -1, n: 0 });
    if (s.id === 'S6' && s.p.depart && admit(root)) q.push({ at: now, fn: () => { for (const t of alive()) hit(root, t, 6, 'arcane', { spell: 1, free: 1 }); } });
  }
  if (opt.begin) opt.begin(T, n => { for (let i = 0; i < n; i++) minions.push({ root: { id: 0, t: -999, free: 0, other: 0, casts: 0, tk: T.map(() => 0), tkBE: T.map(() => 0), life: T.map(() => 0), min: 0 }, d: 0, next: 9999, end: 9999, hp: 5, no: i, tick: -1, n: 0 }); });
  for (now = 0; now < ticks; now++) {
    acts = 0;
    if (now >= recover) {
      const can = faces.map((s, k) => k).filter(k => now >= ready[k] && (opt.unlimited || spent[k] < faces[k].ch));
      if (can.length) { const k = policy(can, faces, { now, T, minions, zones }); if (k >= 0) cast(k); }
    }
    for (const t of T) {
      if (!t.dead && t.burn.length && now >= t.burnNext) { t.burnNext += 20; hit(t.burn[0].root, t, t.burn.length, 'fire', { spell: 1, dot: 1 }); }
      t.burn = t.burn.filter(b => b.e > now);
    }
    for (const z of zones) if (now >= z.next && now <= z.end) {
      z.next += 20;
      for (const t of alive()) {
        if (z.linger) { if (has('R3')) hit(z.root, t, 3, 'fire', { free: 1, dot: 1 }); if (has('R4')) t.cutf = Math.max(t.cutf, now + 60); }
        else { if (opt.among && t === alive()[0]) for (const m of minions.slice()) strike(z.root, m, z.s.dmg, { spell: 1, dot: 1 }); hit(z.root, t, z.s.dmg, 'poison', { spell: 1, dot: 1, radius: 1 }); if (z.s.p.chill) t.chill = Math.max(t.chill, now + 100); if (z.s.p.root) hold(t, 40); }
      }
    }
    zones = zones.filter(z => now < z.end);
    for (const m of minions) if (now >= m.next && now < m.end) { m.next += 20; const there = alive(), t = opt.roam ? there[(m.no + now / 20) % there.length | 0] : there[0]; if (t) hit(m.root, t, m.d, 'physical', { spell: 1, minion: 1 }); }
    minions = minions.filter(m => now < m.end);
    if (opt.bite && now % 40 === 39 && minions.length && alive().length) { const m = minions[0]; m.hp -= 10; if (m.hp <= 0) { minions.shift(); lost(m.root, {}); } }
    const run = q.filter(a => a.at < now); q = q.filter(a => a.at >= now);
    for (const a of run) a.fn();
    if (!opt.immortal && !alive().length) break;
  }
  for (const id in roots) {
    const r = roots[id];
    if (r.spent) {
      const mx = (k, v) => { st[k] = Math.max(st[k] || 0, v); }, sum = a => a.reduce((x, y) => x + y, 0);
      mx('ownOne', Math.max(...r.tk)); mx('ownOneBE', Math.max(...r.tk.map((x, i) => x + r.tkBE[i]))); mx('ownLife', Math.max(...r.life));
      mx('ownAll', sum(r.tk)); mx('ownAllBE', sum(r.tk) + sum(r.tkBE)); mx('ownActs', r.other); mx('ownCasts', r.casts);
      continue;
    }
    st.acts = Math.max(st.acts || 0, r.other); st.casts = Math.max(st.casts || 0, r.casts);
    for (let i = 0; i < T.length; i++) {
      st.castTick = Math.max(st.castTick, r.tk[i]); st.castTickBE = Math.max(st.castTickBE, r.tk[i] + r.tkBE[i]); st.castLife = Math.max(st.castLife, r.life[i]);
    }
    const a = r.tk.reduce((x, y) => x + y, 0), b = r.tkBE.reduce((x, y) => x + y, 0);
    st.allTick = Math.max(st.allTick, a); st.allTickBE = Math.max(st.allTickBE, a + b); st.min = Math.max(st.min || 0, r.min);
  }
  st.held = Math.max(...T.map(t => t.held));
  return st;
}
let seed = 12345; const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const pick = a => a[Math.floor(rnd() * a.length)];
function randomLoadout(noCurio) {
  const ids = Object.keys(SP).sort(() => rnd() - 0.5).slice(0, 4);
  return {
    faces: ids.map(s => ({ s, l: pick(['', 'L1', 'L2', 'L3', 'L4', 'L5', 'L6']) })), frame: pick(['', 'F1', 'F2']), wood: pick(['', 'W1', 'W2']),
    ench: pick(['', 'N1', 'N2']), cur: noCurio ? [] : ['O1', 'O2', 'O3', 'R1', 'R2', 'R3', 'R4'].filter(() => rnd() < 0.6),
  };
}
const show = l => `${l.frame || '-'} ${l.wood || '-'} ${l.ench || '-'} [${l.faces.map(f => f.s + f.l).join(' ')}] {${l.cur.join(' ')}}`;
module.exports = { fight, resolve, randomLoadout, show, E, SP, PAIR };
if (require.main === module) {
  const N = +process.argv[2] || 20000;
  for (const [en, c] of [['E1', 1], ['E2', 1], ['E3', 6]]) {
    const best = {};
    for (let i = 0; i < N; i++) {
      const lo = randomLoadout(i % 5 === 0);
      const s = fight(lo, en, c, 600, can => pick(can), { immortal: true });
      for (const k of ['maxHit', 'castTick', 'castTickBE', 'castLife', 'allTick', 'allTickBE', 'min', 'free', 'tickActs', 'capDrops', 'budget', 'held', 'chains', 'lingers', 'multi', 'selfStops']) if ((s[k] || 0) > ((best[k] || [0])[0])) best[k] = [s[k], show(lo)];
    }
    console.log('\n== ' + en + ' x' + c + ' immortal');
    for (const k in best) console.log(k.padEnd(11), String(best[k][0]).padStart(5), ' ', best[k][1]);
  }
  for (const [en, c] of [['E1', 1], ['E2', 1], ['E3', 6]]) {
    const ks = []; let b = [1e9, ''];
    for (let i = 0; i < N; i++) {
      const lo = randomLoadout(i % 5 === 0);
      const s = fight(lo, en, c, 600, can => pick(can), {});
      if (s.kill >= 0) { ks.push(s.kill); if (s.kill < b[0]) b = [s.kill, show(lo)]; }
    }
    ks.sort((x, y) => x - y);
    console.log(`\nkill ${en} x${c}: fastest ${b[0]} ticks by ${b[1]}; median ${ks[ks.length >> 1]}; killed ${ks.length}/${N}`);
  }
}
