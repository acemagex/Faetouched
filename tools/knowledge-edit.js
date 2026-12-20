// Small, safe edits to knowledge files whose lines are too long to read or edit whole
// (knowledge/now.md has had single lines of 40 KB and more). Every change fails unless its
// target occurs exactly once, and nothing is written when a check fails.
//
//   node tools/knowledge-edit.js find <file> <text> [before] [after]
//       every place the text occurs: line, column, and the text around it (default 200 before, 400 after)
//   node tools/knowledge-edit.js outline <file> <line number>
//       every **bold phrase** of one line with its column, to see a long line's structure
//   node tools/knowledge-edit.js slice <file> <line number> <from column> <to column>
//       one part of one line
//   node tools/knowledge-edit.js replace <file> <old text file> <new text file>
//       replaces the old text (the whole content of that file, one trailing newline dropped) with the new;
//       the old text must occur exactly once. Write the two texts with the Write tool, so no shell quoting
//       or escaping touches them.
//   node tools/knowledge-edit.js stamp <tool/model-id> <file>...
//       sets each file's `generated: { by: ..., at: ... }` line to the given writer and the clock's time in
//       UTC; each file must have exactly one such line. Example: stamp claude-code/claude-opus-5-5 knowledge/now.md
//
// Exit 0 done, 1 the target was not found exactly once (or not at all for find), 2 bad usage.
'use strict';
const fs = require('fs');

function fail(code, text) { console.error(text); process.exit(code); }
function read(file) {
  try { return fs.readFileSync(file, 'utf8'); } catch (err) { return fail(2, `cannot read ${file}: ${err.message}`); }
}
function lineOf(file, n) {
  const line = read(file).split('\n')[Number(n) - 1];
  if (line === undefined) fail(1, `${file} has no line ${n}`);
  return line.replace(/\r$/, '');
}
function oneText(file) { return read(file).replace(/\r?\n$/, ''); }

const [cmd, ...args] = process.argv.slice(2);
if (cmd === 'find' && args.length >= 2) {
  const [file, needle] = args;
  const before = Number(args[2] || 200);
  const after = Number(args[3] || 400);
  let hits = 0;
  read(file).split('\n').forEach((line, i) => {
    let at = line.indexOf(needle);
    while (at !== -1) {
      hits++;
      console.log(`--- line ${i + 1} col ${at} (line length ${line.length})`);
      console.log(line.slice(Math.max(0, at - before), at + after));
      at = line.indexOf(needle, at + needle.length);
    }
  });
  console.log(`hits: ${hits}`);
  process.exit(hits ? 0 : 1);
} else if (cmd === 'outline' && args.length === 2) {
  const line = lineOf(args[0], args[1]);
  const re = /\*\*([^*]{1,160})\*\*/g;
  let m;
  while ((m = re.exec(line)) !== null) console.log(String(m.index).padStart(6), m[1]);
  console.log('length', line.length);
} else if (cmd === 'slice' && args.length === 4) {
  console.log(lineOf(args[0], args[1]).slice(Number(args[2]), Number(args[3])));
} else if (cmd === 'replace' && args.length === 3) {
  const [file, oldFile, newFile] = args;
  const text = read(file);
  const from = oneText(oldFile);
  const to = oneText(newFile);
  if (!from) fail(2, 'the old text is empty');
  const parts = text.split(from);
  if (parts.length !== 2) fail(1, `${file}: the old text occurs ${parts.length - 1} time(s), not once; nothing written`);
  fs.writeFileSync(file, parts.join(to));
  console.log(`${file}: replaced ${from.length} characters with ${to.length}`);
} else if (cmd === 'stamp' && args.length >= 2) {
  const [by, ...files] = args;
  if (!/^[a-z-]+\/[a-z0-9.-]+$/.test(by)) fail(2, `the writer must look like claude-code/claude-opus-5-5, not ${by}`);
  const at = new Date().toISOString().replace(/\.\d+Z$/, 'Z');
  const done = [];
  for (const file of files) {
    const lines = read(file).split('\n');
    const hits = lines.map((l, i) => (l.startsWith('generated: {') ? i : -1)).filter((i) => i >= 0);
    if (hits.length !== 1) fail(1, `${file}: ${hits.length} generated lines, not one; nothing written`);
    const cr = lines[hits[0]].endsWith('\r') ? '\r' : '';
    lines[hits[0]] = `generated: { by: ${by}, at: ${at} }${cr}`;
    done.push([file, lines.join('\n')]);
  }
  for (const [file, text] of done) { fs.writeFileSync(file, text); console.log(`stamped ${file} (${at})`); }
} else {
  fail(2, 'usage: node tools/knowledge-edit.js find|outline|slice|replace|stamp ... (see the header of this file)');
}
