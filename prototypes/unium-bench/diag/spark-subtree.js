// B-109 diagnosis: in a spark profile, the time under every call of a method matching a regex (e.g.
// "CellularDensityFunction.sample"), split by the self time of each method beneath it, summed over all threads.
// Compares where a hot function's time goes between two launches.   node spark-subtree.js <profile> <regex> [--top 25]
const path = require('path');
const fs = require('fs');
const spark = require(path.join(__dirname, '..', '..', '..', 'tools', 'spark-report.js'));
const [file, re] = process.argv.slice(2);
const top = process.argv.includes('--top') ? Number(process.argv[process.argv.indexOf('--top') + 1]) : 25;
const rx = new RegExp(re);
const prof = spark.parseProfile(fs.readFileSync(file));
const self = new Map();
let total = 0, entries = 0;
const add = (k, v) => self.set(k, (self.get(k) || 0) + v);
for (const t of prof.threads) {
  const walk = (node, inside) => {
    const name = `${node.className}.${node.method}`;
    const enter = !inside && rx.test(name);
    if (enter) { total += node.time; entries++; }
    if (inside || enter) add(name, node.self);
    for (const c of node.children) walk(c, inside || enter);
  };
  for (const r of t.roots) walk(r, false);
}
console.log(`${file}: ${(total / 1000).toFixed(1)} s under /${re}/ (${entries} call-tree entries)`);
for (const [k, v] of [...self.entries()].sort((a, b) => b[1] - a[1]).slice(0, top)) console.log(`  ${(v / 1000).toFixed(1).padStart(8)} s  ${(100 * v / total).toFixed(1).padStart(5)}%  ${k}`);