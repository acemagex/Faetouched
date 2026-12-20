// Tests for tools/game-guard.js's running-game check (B-092, moved from tools/spike.js by B-201), on made-up process lists: nothing is installed or removed.
//   node tools/test-game-guard.js            the cases below
//   node tools/test-game-guard.js --live     also ask the real process list, and print what it says (a control while the
//                                       game is open: it must refuse; with the game closed it must not)
const assert = require('assert');
const path = require('path');
const s = require('./game-guard.js');

let passed = 0;
function test(name, fn) {
  try {
    fn();
    passed++;
  } catch (e) {
    console.error(`FAIL ${name}\n  ${e.message}`);
    process.exitCode = 1;
  }
}

const MAIN = 'C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\instances\\Faetouched';
const java = (pid, cmd, name = 'javaw.exe') => ({ pid, name, cmd });
// The shape of Prism's launch line for this instance (abridged): the game folder inside the instance.
const GAME = java(14092, 'C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\java\\java-runtime-delta\\bin\\javaw.exe -Xmx12G -Djava.library.path=' + MAIN + '\\natives -cp ... io.github.zekerzhayard.forgewrapper.installer.Main --gameDir ' + MAIN + '\\minecraft --assetIndex 17');

test('an idle game is found by its process, whatever its log says', () => {
  assert.throws(() => s.refuseIfGameRunning(MAIN, () => [GAME]), /the game is running \(pid 14092\)/);
});

test('the main folder in forward slashes or another case still matches', () => {
  assert.throws(() => s.refuseIfGameRunning(MAIN.replace(/\\/g, '/').toLowerCase(), () => [GAME]), /pid 14092/);
});

test('no Java process: allowed', () => {
  assert.doesNotThrow(() => s.refuseIfGameRunning(MAIN, () => []));
});

test('a Java process of something else (Gradle, a language server): allowed', () => {
  const gradle = java(222, 'C:\\jdk\\bin\\java.exe -Xmx1G -cp gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain build', 'java.exe');
  assert.doesNotThrow(() => s.refuseIfGameRunning(MAIN, () => [gradle]));
});

test('the headless server from its scratch folder is not this instance\'s game: allowed', () => {
  const server = java(333, 'C:\\jdk\\bin\\java.exe @user_jvm_args.txt @libraries/net/neoforged/neoforge/21.1.265/win_args.txt nogui', 'java.exe');
  assert.doesNotThrow(() => s.refuseIfGameRunning(MAIN, () => [server]));
});

test('the process list can\'t be read: refused, never taken as closed', () => {
  assert.throws(() => s.refuseIfGameRunning(MAIN, () => { throw new Error('Get-CimInstance failed'); }), /could not check whether the game is running/);
});

if (process.argv.includes('--live')) {
  const main = s.mainFolder();
  try {
    s.refuseIfGameRunning(main);
    console.log(`live: no game of ${path.basename(main)} found running`);
  } catch (e) {
    console.log(`live: ${e.message}`);
  }
}

console.log(`${passed} tests passed${process.exitCode ? ', some failed' : ''}`);
