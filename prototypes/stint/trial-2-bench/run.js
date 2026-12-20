#!/usr/bin/env node
// B-145: compiles the second drawing trial's four pure classes (suite/spike/.../client/CellGrid, CellMesher, CellRay,
// TraceJudge) with CellBench.java, using the JDK tools/fixes.js finds, and runs the bench: checks of the cell ray,
// the chip, the mesher and the trace judge, and the re-mesh times quoted in prototypes/stint/trial-2.md.
//
//   node prototypes/stint/trial-2-bench/run.js [--java <JDK folder>]
//
// Writes only into a temporary folder it removes afterwards. Exit 0: every check passed. 1: a check failed. 2: could not run.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..', '..', '..');
const { findJdk } = require(path.join(ROOT, 'tools', 'fixes.js'));
const SRC = path.join(ROOT, 'suite', 'spike', 'src', 'main', 'java', 'net', 'faetouched', 'spike', 'client');
const PURE = ['CellGrid', 'CellMesher', 'CellRay', 'TraceJudge'].map((c) => path.join(SRC, c + '.java'));
if (!fs.existsSync(PURE[0])) {
  console.error("trial-2-bench: the four classes it compiles (suite/spike/.../client/CellGrid, CellMesher, CellRay, TraceJudge) were removed by B-201; they are in git at commit 6c179f93. Check that commit out in a scratch worktree to run this bench.");
  process.exit(2);
}

const args = process.argv.slice(2);
const javaAt = args.indexOf('--java');
let jdk;
try {
  jdk = findJdk(javaAt >= 0 ? args[javaAt + 1] : undefined);
} catch (e) {
  console.error('trial-2 bench: ' + e.message);
  process.exit(2);
}
const exe = process.platform === 'win32' ? '.exe' : '';
const out = fs.mkdtempSync(path.join(os.tmpdir(), 'b145-bench-'));
try {
  const javac = spawnSync(path.join(jdk.home, 'bin', 'javac' + exe), ['-d', out, ...PURE, path.join(__dirname, 'CellBench.java')], { stdio: 'inherit' });
  if (javac.status !== 0) {
    // no process.exit here: it would skip the finally below and leave the temporary folder behind
    console.error('trial-2 bench: javac failed (exit ' + javac.status + ')');
    process.exitCode = 2;
  } else {
    const run = spawnSync(path.join(jdk.home, 'bin', 'java' + exe), ['-cp', out, 'net.faetouched.spike.client.CellBench'], { stdio: 'inherit' });
    process.exitCode = run.status === 0 ? 0 : run.status === 1 ? 1 : 2;
  }
} finally {
  fs.rmSync(out, { recursive: true, force: true });
}
