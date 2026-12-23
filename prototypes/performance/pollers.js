// The load that sessions waiting in the queue put on the computer, made on purpose: so many waiters, each listing all processes
// through PowerShell every five seconds, as listProcesses in tools/headless-slots.js does. For a pair: the same scene with it and without.
//   node prototypes/performance/pollers.js <waiters> <minutes> [-- command ...]    with a command it ends when the command does
'use strict';
const { spawn } = require('child_process');
const env = require('./env.js');

const cut = process.argv.indexOf('--');
const args = process.argv.slice(2, cut < 0 ? undefined : cut), command = cut < 0 ? [] : process.argv.slice(cut + 1);
const waiters = Number(args[0]), minutes = Number(args[1]);
if (!(waiters >= 1 && waiters <= 60) || !(minutes > 0 && minutes <= 60)) env.fail('pollers.js <1-60 waiters> <1-60 minutes> [-- command ...]');

const LIST = 'Get-CimInstance Win32_Process | Select-Object ProcessId,ParentProcessId,Name,CommandLine,WorkingSetSize | ConvertTo-Json -Compress';
const PAUSE = 5000;
let over = false, looks = 0, failed = 0;
const running = new Set();

function look() {
  if (over) return;
  const p = spawn('powershell', ['-NoProfile', '-NonInteractive', '-Command', LIST], { stdio: ['ignore', 'pipe', 'ignore'], windowsHide: true });
  running.add(p);
  p.stdout.resume(); // read and thrown away: it holds command lines
  p.on('error', () => { failed++; });
  p.on('close', (code) => {
    running.delete(p);
    looks++;
    if (code !== 0) failed++;
    if (!over) setTimeout(look, PAUSE);
  });
}

function end(code) {
  if (over) return;
  over = true;
  for (const p of running) p.kill();
  console.log(`${waiters} waiters: ${looks} looks, ${failed} failed`);
  process.exitCode = code;
  timer.close();
}

for (let i = 0; i < waiters; i++) setTimeout(look, i * PAUSE / waiters);
const timer = setTimeout(() => end(0), minutes * 60000);
if (command.length) {
  const c = spawn(command[0], command.slice(1), { stdio: 'inherit' });
  c.on('error', (e) => { console.error(e.message); end(1); });
  c.on('exit', (code) => end(code === null ? 1 : code));
}
