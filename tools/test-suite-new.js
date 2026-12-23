// Tests for tools/suite-new.js, on a throwaway copy of the three files it edits. No Gradle build is run: that the shell
// it writes builds and passes every rule is shown by `node tools/suite.js check` on the shells in suite/.
//   node tools/test-suite-new.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { addMod, className } = require('./suite-new.js');
const { layoutProblems, tableProblems, SUITE_MODS } = require('./suite.js');

const ROOT = path.resolve(__dirname, '..');
const SHARED = ['suite/settings.gradle', 'suite/README.md', 'tools/suite.js'];
let passed = 0;
function test(name, fn) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'suite-new-'));
  try {
    for (const rel of SHARED) {
      fs.mkdirSync(path.dirname(path.join(root, rel)), { recursive: true });
      fs.copyFileSync(path.join(ROOT, rel), path.join(root, rel));
    }
    for (const m of SUITE_MODS) {
      fs.mkdirSync(path.join(root, 'suite', m.id), { recursive: true });
      fs.writeFileSync(path.join(root, 'suite', m.id, 'gradle.properties'), `mod_id=${m.id}\n`);
    }
    fn(root, (rel) => fs.readFileSync(path.join(root, rel), 'utf8'));
    passed++;
  } catch (e) {
    console.error(`FAIL ${name}\n  ${e.stack}`);
    process.exitCode = 1;
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
}
// The SUITE_MODS table as the edited file writes it.
function table(text) {
  const from = text.indexOf('const SUITE_MODS = [');
  const to = text.indexOf('\n];', from);
  return new Function(`${text.slice(from, to)}\n];\nreturn SUITE_MODS;`)();
}
const SPEC = { id: 'testwright', name: 'Test Wright', description: 'A mod for the test.' };

test('a new mod is registered in all three places, held out of the game, and the table and layout stay sound', (root, read) => {
  const made = addMod(root, SPEC);
  const mods = table(read('tools/suite.js'));
  assert.strictEqual(mods.length, SUITE_MODS.length + 1);
  const entry = mods[mods.length - 1];
  assert.deepStrictEqual([entry.id, entry.name, entry.requires], ['testwright', 'Test Wright', ['heddle']]);
  assert.ok(entry.notInstalled);
  assert.deepStrictEqual(tableProblems(mods), []);
  assert.deepStrictEqual(layoutProblems(path.join(root, 'suite'), mods), []);
  assert.match(read('suite/README.md'), /^\| \[Test Wright\]\(testwright\/README\.md\) \| `testwright` \|/m);
  assert.ok(made.includes('suite/testwright/src/main/java/dev/acemagex/testwright/TestWright.java'));
  assert.match(read('suite/testwright/src/main/java/dev/acemagex/testwright/TestWright.java'), /LOG\.info\("Test Wright \{\} loaded"/);
  assert.match(read('suite/testwright/src/main/templates/META-INF/neoforge.mods.toml'), /modId="\$\{mod_id\}"/);
});

test('a mod that exists, a bad id, name or description is refused and nothing changes', (root, read) => {
  const before = SHARED.map(read);
  for (const [change, re] of [[{ id: 'heddle' }, /already exists/], [{ id: 'Bad-Id' }, /the id is/], [{ name: 'lower' }, /the name starts/], [{ description: 'two\nlines' }, /one line/], [{ description: '' }, /one line/]]) {
    assert.throws(() => addMod(root, { ...SPEC, ...change }), re);
  }
  assert.deepStrictEqual(SHARED.map(read), before);
  assert.ok(!fs.existsSync(path.join(root, 'suite', 'testwright')));
});

test('a planned id leaves PLANNED_IDS; an edit that finds no place writes nothing', (root, read) => {
  const f = path.join(root, 'tools', 'suite.js');
  fs.writeFileSync(f, read('tools/suite.js').replace(/^const PLANNED_IDS = \[.*\];$/m, "const PLANNED_IDS = ['testwright', 'other'];"));
  const good = read('tools/suite.js');
  fs.writeFileSync(f, good.replace('// The suite mods another may require', '// moved'));
  assert.throws(() => addMod(root, SPEC), /expected exactly one/);
  assert.ok(!fs.existsSync(path.join(root, 'suite', 'testwright')));
  fs.writeFileSync(f, good);
  addMod(root, SPEC);
  assert.match(read('tools/suite.js'), /^const PLANNED_IDS = \['other'\];$/m);
});

test('className joins the words of a name', () => assert.strictEqual(className('Hand and Hearth'), 'HandAndHearth'));

console.log(`${passed} tests passed`);
