// Holds memory, to see what the game does when Windows has little left. node ballast.js <free GB to leave> <minutes>
// It takes memory until only so much is free, touches it now and then so that Windows keeps it in use, and gives it back at the end.
'use strict';
const os = require('os');
const leave = Number(process.argv[2]) * 2 ** 30, minutes = Number(process.argv[3] || 10);
if (!(leave >= 2 ** 30) || !(minutes > 0 && minutes <= 30)) { console.log('usage: node ballast.js <free GB to leave, 1 or more> <minutes, at most 30>'); process.exit(1); }
const STEP = 256 * 2 ** 20, held = [];
const end = Date.now() + minutes * 60000;
let at = 0;
const timer = setInterval(() => {
  if (Date.now() > end) { clearInterval(timer); return; }
  // slowly up to the mark, and back down when the game needs more than that
  if (os.freemem() > leave + STEP) held.push(Buffer.alloc(STEP, 1));
  else if (os.freemem() < leave / 2 && held.length) held.pop();
  if (held.length) { const b = held[at++ % held.length]; for (let i = 0; i < b.length; i += 4096) b[i]++; }
}, 100);
setInterval(() => { if (Date.now() < end) console.log(`${new Date().toLocaleTimeString('en-GB')} holding ${(held.length / 4).toFixed(1)} GB, ${(os.freemem() / 2 ** 30).toFixed(1)} GB free`); else process.exit(0); }, 10000);
