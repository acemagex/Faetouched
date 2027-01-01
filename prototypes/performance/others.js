// Names every other program that is too big to measure beside: another game, for example, which the pause for the author's
// Minecraft does not know (2026-12-23: Path of Exile 2, 6 GB and 59% of the graphics card, while test flights stood in line).
//   node others.js           names them; exit 7 when there is one
'use strict';
const { spawnSync } = require('child_process');

const LIMIT = {
  gb: 2,   // memory one process holds
  gpu: 20, // percent of the graphics card's time for drawing, over three seconds
};
const WINDOWS_OWN = ['system', 'system idle process', 'memory compression', 'registry', 'secure system'];
const cells = (line) => line.split('","').map((c) => c.split('"').join('').trim());
const run = (exe, args) => (spawnSync(exe, args, { encoding: 'utf8', windowsHide: true, maxBuffer: 1 << 26 }).stdout || '').split(/\r?\n/);

/** Every process: { pid, name, gb }. It costs what one look for the author's game costs, so a run may ask every ten seconds. */
function processes() {
  const all = run('tasklist', ['/FO', 'CSV', '/NH']).map(cells).filter((c) => c.length >= 5)
    .map((c) => ({ pid: Number(c[1]), name: c[0].replace(/\.exe$/i, ''), gb: Number(c[4].replace(/\D/g, '')) / 2 ** 20 }));
  if (all.length < 20) throw new Error('tasklist gave no list of programs'); // never "nothing there" because the look failed
  return all;
}

/** Percent of the drawing engine's time for each pid. Video encoding is not counted: a remote screen always has some. */
function drawing() {
  const rows = run('typeperf.exe', ['\\GPU Engine(*engtype_3D)\\Utilization Percentage', '-si', '3', '-sc', '1']).map(cells).filter((c) => c.length > 1);
  if (rows.length < 2) return null; // no such counter on this computer
  const by = new Map();
  rows[0].forEach((name, i) => {
    const pid = /pid_(\d+)_/i.exec(name);
    if (pid && Number(rows[1][i]) > 0) by.set(Number(pid[1]), (by.get(Number(pid[1])) || 0) + Number(rows[1][i]));
  });
  return by;
}

/** Those over a limit, largest first, as text. `mine`: pids that belong to the run itself. `quick`: memory only. `except`: names left out. `allowed`: asked for each one that is over. */
function big({ mine = [], except = [], quick = false, allowed = () => false, list = processes(), gpu = quick ? null : drawing() } = {}) {
  return list.filter((p) => !mine.includes(p.pid) && !WINDOWS_OWN.includes(p.name.toLowerCase()) && !except.includes(p.name.toLowerCase()))
    .map((p) => ({ ...p, gpu: (gpu && gpu.get(p.pid)) || 0 }))
    .filter((p) => (p.gb > LIMIT.gb || p.gpu > LIMIT.gpu) && !allowed(p.pid))
    .sort((a, b) => b.gb - a.gb)
    .map((p) => `${p.name} (${p.gb.toFixed(1)} GB${p.gpu >= 1 ? `, ${p.gpu.toFixed(0)}% of the graphics card` : ''})`);
}

module.exports = { LIMIT, processes, drawing, big };

if (require.main === module) {
  const gpu = drawing(), found = big({ gpu });
  if (!gpu) console.log('the graphics card could not be asked: judged by memory alone');
  console.log(found.length ? `too big to measure beside: ${found.join('; ')}` : `no other program over ${LIMIT.gb} GB or ${LIMIT.gpu}% of the graphics card (${processes().length} looked at)`);
  process.exitCode = found.length ? 7 : 0;
}
