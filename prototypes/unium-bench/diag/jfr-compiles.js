// B-109 diagnosis: lists the JIT compilations (jdk.Compilation), compilation failures and deoptimizations of the
// methods matching a regex in a flight recording, in time order, so two launches can be compared for one hot method
// (did C2 compile it, how large, with how many inlined bytes, was it thrown away).
//   node jfr-compiles.js <rec.jfr> <method regex> [--deopt]
const { spawn } = require('child_process');
const path = require('path');
const readline = require('readline');
const [file, re] = process.argv.slice(2);
const deopt = process.argv.includes('--deopt');
const rx = new RegExp(re);
const jfr = path.join(process.env.APPDATA, 'PrismLauncher', 'java', 'java-runtime-delta', 'bin', 'jfr.exe');
const events = deopt ? 'jdk.Compilation,jdk.CompilationFailure,jdk.Deoptimization' : 'jdk.Compilation,jdk.CompilationFailure';
const p = spawn(jfr, ['print', '--events', events, '--stack-depth', '3', file]);
const rl = readline.createInterface({ input: p.stdout });
let cur = null;
const rows = [];
const done = () => { if (cur && rx.test(cur.method || '')) rows.push(cur); cur = null; };
rl.on('line', (l) => {
  let m;
  if ((m = l.match(/^(jdk\.\w+) \{$/))) { done(); cur = { type: m[1].replace('jdk.', '') }; return; }
  if (!cur) return;
  if ((m = l.match(/^\s+startTime = (\S+)/))) cur.time = m[1];
  else if ((m = l.match(/^\s+duration = (.+)$/))) cur.dur = m[1].trim();
  else if ((m = l.match(/^\s+method = (.+)$/))) { if (!cur.method) cur.method = m[1].trim(); }
  else if ((m = l.match(/^\s+(compileId|compileLevel|succeded|isOsr|codeSize|inlinedBytes|reason|action|instruction|lineNumber|bci|failureMessage) = (.+)$/))) cur[m[1]] = m[2].trim();
  else if ((m = l.match(/^\s+compiler = (.+)$/))) cur.compiler = m[1].trim();
});
rl.on('close', () => {
  done();
  for (const r of rows) {
    if (r.type === 'Compilation') console.log(`${r.time} C id=${r.compileId} L${r.compileLevel} osr=${r.isOsr} ok=${r.succeded} code=${r.codeSize} inl=${r.inlinedBytes} ${r.dur}  ${r.method}`);
    else if (r.type === 'CompilationFailure') console.log(`${r.time} FAIL id=${r.compileId} ${r.failureMessage}  ${r.method}`);
    else console.log(`${r.time} DEOPT id=${r.compileId} L${r.compileLevel} ${r.reason}/${r.action} bci=${r.bci} ${r.instruction}  ${r.method}`);
  }
  console.log(`== ${rows.length} events for /${re}/`);
});