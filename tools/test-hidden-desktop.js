// Tests for tools/hidden-desktop.js, with small programs in place of the game. Nothing of it can be seen or felt: the one
// window that has to come up on the desktop in use lies far outside the screen. Windows only; elsewhere the rest is left out.
//   node tools/test-hidden-desktop.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const hidden = require('./hidden-desktop.js');

process.env.FAETOUCHED_BESIDE_GAME = 'small programs of a test, and no game among them';

const TOOL = path.join(__dirname, 'hidden-desktop.js');
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const alive = (pid) => { try { process.kill(pid, 0); return true; } catch (e) { return false; } };
const until = async (what, ms = 15000) => { for (const end = Date.now() + ms; Date.now() < end; await sleep(100)) if (await what()) return true; return false; };
const there = (...command) => spawnSync(process.execPath, [TOOL, '--', ...command], { encoding: 'utf8' });
const say = (...args) => spawnSync(process.execPath, [TOOL, ...args], { encoding: 'utf8' });

const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'hidden-desktop-'));
const script = (name, text) => { const f = path.join(dir, name); fs.writeFileSync(f, text); return f; };
const POWERSHELL = ['powershell.exe', '-NoProfile', '-NonInteractive', '-Command'];
// what a game asks Windows for: to hold the mouse (all of the screens but the last column), to move it, to open the clipboard
const cs = script('try.cs', `using System; using System.Diagnostics; using System.Runtime.InteropServices; using System.Text; using System.Threading;
public static class Try {
  [StructLayout(LayoutKind.Sequential)] struct Box { public int L, T, R, B; }
  [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)] struct Startup { public int cb; public string reserved, desktop, title; public int x, y, w, h, cw, ch, fill, flags; public short show, more; public IntPtr more2, input, output, error; }
  [StructLayout(LayoutKind.Sequential)] struct Started { public IntPtr process, thread; public int pid, tid; }
  [DllImport("user32", SetLastError = true)] static extern bool ClipCursor(ref Box box); [DllImport("user32")] static extern bool GetClipCursor(out Box box); [DllImport("user32", EntryPoint = "ClipCursor")] static extern bool LetGo(IntPtr none);
  [DllImport("user32", SetLastError = true)] static extern bool SetCursorPos(int x, int y); [DllImport("user32")] static extern int GetSystemMetrics(int what);
  [DllImport("user32", SetLastError = true)] static extern bool OpenClipboard(IntPtr window);
  [DllImport("user32", CharSet = CharSet.Unicode, SetLastError = true)] static extern IntPtr CreateWindowEx(int ex, string kind, string title, uint style, int x, int y, int w, int h, IntPtr a, IntPtr b, IntPtr c, IntPtr d);
  [DllImport("kernel32", CharSet = CharSet.Unicode, SetLastError = true)] static extern bool CreateProcess(string program, StringBuilder line, IntPtr a, IntPtr b, bool inherit, int flags, IntPtr environment, string folder, ref Startup startup, out Started started);
  public static string Ask() {
    Box all, now; all.L = GetSystemMetrics(76); all.T = GetSystemMetrics(77); all.R = all.L + GetSystemMetrics(78) - 1; all.B = all.T + GetSystemMetrics(79);
    bool hold = ClipCursor(ref all); int e1 = Marshal.GetLastWin32Error(); GetClipCursor(out now); if (hold) LetGo(IntPtr.Zero);
    bool move = SetCursorPos(all.L, all.T); int e2 = Marshal.GetLastWin32Error(); bool clip = OpenClipboard(IntPtr.Zero); int e3 = Marshal.GetLastWin32Error();
    return "hold " + hold + " " + e1 + (now.R == all.R ? " HELD" : "") + ", move " + move + " " + e2 + ", clipboard " + clip + " " + e3;
  }
  // a window nobody sees or meets: a point outside every screen, never in front, not in the taskbar
  public static void Window(int ms) { CreateWindowEx(0x08000080, "Static", "a window of the test", 0x90000000, -31000, -31000, 1, 1, IntPtr.Zero, IntPtr.Zero, IntPtr.Zero, IntPtr.Zero); Thread.Sleep(ms); }
  public static void OnTheVisibleOne(string line) {
    Startup s = new Startup(); s.cb = Marshal.SizeOf(s); s.desktop = "WinSta0\\\\Default"; Started p;
    if (!CreateProcess(null, new StringBuilder(line), IntPtr.Zero, IntPtr.Zero, false, 0x08000000, IntPtr.Zero, null, ref s, out p)) throw new System.ComponentModel.Win32Exception();
    Process.GetProcessById(p.pid).WaitForExit();
  }
}
`);
const add = `Add-Type -Path '${cs}';`;
// goes to a hidden desktop as our runners do, then starts a program that says its pid and stays
const stays = script('stays.js', `const hidden = require(${JSON.stringify(TOOL)});
if (hidden.again(process.argv.slice(2))) return;
const c = require('child_process').spawn(process.execPath, ['-e', 'setInterval(() => {}, 1000)'], { stdio: 'ignore' });
console.log(JSON.stringify([process.pid, c.pid, process.env.${hidden.HERE}]));
setInterval(() => {}, 1000);
`);
const begun = []; // ended after each test, however it went
const begin = (args, stdio) => { const p = spawn(process.execPath, args, { stdio }); begun.push(p); return p; };
const start = async () => {
  const p = begin([stays], ['ignore', 'pipe', 'ignore']);
  let text = '';
  p.stdout.on('data', (d) => (text += d));
  assert.ok(await until(() => text.includes(']')), 'the script never said its pid');
  const [script_, child, desktop] = JSON.parse(text);
  return { p, pids: [script_, child], desktop };
};

const tests = {
  'an argument is quoted as Windows reads it'() {
    assert.deepStrictEqual(['a', '', 'a b', 'a"b', 'C:\\a b\\', 'a\\"b'].map(hidden.quoted), ['a', '""', '"a b"', '"a\\"b"', '"C:\\a b\\\\"', '"a\\\\\\"b"']);
  },
  'asked for the visible desktop, a script goes on here, and the word is gone'() {
    const argv = ['x', '--visible', 'y', '--visible'];
    assert.strictEqual(hidden.again(argv), false);
    assert.deepStrictEqual(argv, ['x', 'y']);
  },
};
tests['the games that count are the author\'s Minecraft and other heavy ones, and no client of ours'] = () => {
  const p = (pid, name, memGb, exe, cmd) => ({ pid, name, memGb, exe, cmd });
  const all = [
    p(1, 'javaw.exe', 8, 'C:\\java\\javaw.exe', 'javaw.exe -cp x org.prismlauncher.EntryPoint net.minecraft.client.main.Main --gameDir D:\\x'),
    p(2, 'java.exe', 8, 'C:\\java\\java.exe', 'java.exe net.minecraft.client.main.Main --gameDir D:\\y'),
    p(3, 'Big.exe', 4, 'E:\\SteamLibrary\\steamapps\\common\\A Game\\Big.exe', 'Big.exe'),
    p(4, 'Hidden.exe', 4, null, 'Hidden.exe'),
    p(5, 'node.exe', 2, 'C:\\node\\node.exe', 'node x.js'),
  ];
  assert.deepStrictEqual(hidden.played(all, { otherGames: 'off', games: ['hidden.exe'] }), ['javaw.exe, pid 1', 'Big.exe, pid 3', 'Hidden.exe, pid 4']);
  assert.deepStrictEqual(hidden.played([all[1], all[4]], {}), []);
};
const onWindows = {
  'beside a game nothing runs, and it says so with 75'() {
    const slots = JSON.stringify(path.join(__dirname, 'headless-slots.js'));
    const beside = script('beside.js', `require(${slots}).listProcesses = () => [{ pid: 7, name: 'Big.exe', memGb: 4, exe: 'E:/SteamLibrary/steamapps/common/A Game/Big.exe' }];
if (require(${JSON.stringify(TOOL)}).again([])) return;
console.log('it ran');
`);
    const r = spawnSync(process.execPath, [beside], { encoding: 'utf8', env: { ...process.env, FAETOUCHED_BESIDE_GAME: '' } });
    assert.deepStrictEqual([r.status, r.stdout], [75, ''], r.stderr);
    assert.match(r.stderr, /^GAVE UP: never ran, a game is open \(Big\.exe, pid 7\)/);
  },
  'arguments, both outputs and the exit code come through'() {
    const args = ['a b', 'c"d', 'e\\', 'f g\\', '', 'ü$env:PATH%PATH%'];
    const r = there('node', '-e', "console.log(JSON.stringify(process.argv.slice(1))); console.error('to the other'); process.exit(37)", ...args);
    assert.deepStrictEqual(JSON.parse(r.stdout), args);
    assert.match(r.stderr, /^to the other\r?\nhidden desktop: \d+ looks, no window of ours could be seen; /);
    assert.strictEqual(r.status, 37);
  },
  'a command that is not there is a failure'() {
    const r = there('no-such-program-of-ours');
    assert.strictEqual(r.status, 1, r.stderr);
    assert.match(r.stderr, /start no-such-program-of-ours/);
  },
  'Windows refuses the mouse and the clipboard, through a program in between too'() {
    const r = there('node', '-e', "process.stdout.write(require('child_process').spawnSync(process.argv[1], process.argv.slice(2), { encoding: 'utf8' }).stdout)", ...POWERSHELL, `${add} [Try]::Ask()`);
    assert.strictEqual(r.stdout.trim(), 'hold False 5, move False 5, clipboard False 5', r.stderr);
  },
  async 'a window there is listed, and close asks only a game'() {
    const p = begin([TOOL, '--', ...POWERSHELL, `${add} [Try]::Window(60000)`], 'ignore');
    assert.ok(await until(() => hidden.list().some((d) => d.windows.some((w) => w.title === 'a window of the test'))), 'never listed');
    const mine = hidden.list().find((d) => d.windows.some((w) => w.title === 'a window of the test'));
    const r = say('close', mine.name);
    assert.strictEqual(r.status, 1);
    assert.match(r.stdout, /no game there to close/);
    assert.strictEqual(say('end', mine.name).status, 0);
    assert.ok(await until(() => p.exitCode !== null), 'it runs on');
    assert.ok(!hidden.list().some((d) => d.name === mine.name), 'the desktop is still there');
  },
  'a window of ours on the desktop in use ends the run with 8'() {
    const inner = `powershell.exe -NoProfile -Command "${add} [Try]::Window(60000)"`.replace(/'/g, "''");
    const begun = Date.now();
    const r = there(...POWERSHELL, `${add} [Try]::OnTheVisibleOne('${inner}')`);
    assert.strictEqual(r.status, hidden.SHOWN, r.stderr);
    assert.match(r.stderr, /ENDED, since a window of ours could be seen: a window of the test/);
    assert.ok(Date.now() - begun < 30000);
  },
  async 'a script goes there by itself, and all of it ends with the one that asked'() {
    const { p, pids, desktop } = await start();
    assert.match(desktop, /^Faetouched-\d+$/);
    assert.ok(pids.every(alive));
    p.kill();
    assert.ok(await until(() => !pids.some(alive), 5000), 'something runs on');
  },
  async 'end takes the script and its child'() {
    const { p, pids, desktop } = await start();
    assert.strictEqual(say('end', desktop).status, 0);
    assert.ok(await until(() => !pids.some(alive), 5000), 'something runs on');
    assert.ok(await until(() => p.exitCode !== null, 5000));
    assert.notStrictEqual(p.exitCode, 0);
  },
};

(async () => {
  const all = process.platform === 'win32' ? { ...tests, ...onWindows } : tests;
  let passed = 0;
  for (const [name, test] of Object.entries(all)) {
    try {
      await test();
      passed++;
    } catch (e) {
      console.error(`FAIL ${name}\n${e.stack}`);
      process.exitCode = 1;
    }
    for (const p of begun.splice(0)) p.kill();
  }
  fs.rmSync(dir, { recursive: true, force: true });
  if (!process.exitCode) console.log(`test-hidden-desktop: ${passed} passed${process.platform === 'win32' ? '' : ` (${Object.keys(onWindows).length} need Windows)`}`);
})();
