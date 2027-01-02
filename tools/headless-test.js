// Starts the pack as a dedicated NeoForge server with no client, in a scratch
// folder outside the project, checks what loaded, writes a report and stops
// the server. It only ever reads the pack's content: mods, configs and scripts (and the committed kinetic machine
// files, minecraft/ldlib2/assets/mbd2/create_machine/) are copied into the scratch folder, where those folders,
// ldlib2/ and the test world are made new for each run (FRESH). It writes into
// the instance only where --report or --collect-dir point.
//
//   node tools/headless-test.js setup            download and install the server (once)
//   node tools/headless-test.js mods             show which jars a run would leave out, and why
//   node tools/headless-test.js run --accept-eula  copy the pack, start, check, report, stop
//   node tools/headless-test.js hold             start the pack's server and keep it up for a player on this computer
//   node tools/headless-test.js stop             stop a held server (from any terminal)
//   node tools/headless-test.js slots [--pack-slots <1-3>]  show the slots, who holds them and the memory; cap them
//                                                (it also clears stale locks and the tickets of waiters that are gone)
//   node tools/headless-test.js slots --other-games <off|gentle|still>   what another heavy game than Minecraft does, at the
//                                               author's word only (tools/game-pause.js; off unless they chose)
//   node tools/headless-test.js whole --what "<why>" --minutes <n> [--pauses] [--first] [-- <command>]  have the whole computer: no run or build
//                                                of this tool beside it (see below)
//   node tools/headless-test.js client --gb <n> --what "<why>" --minutes <n> [--folder <folder>] -- <command>  play a test
//                                                client that measures no time; a second one may run beside it (see below)
//   node tools/headless-test.js slots [--clients <1|2>] [--client-builds <on|off>] [--client-servers <on|off>] [--tight-pairs <on|off>]  how many of them at once
//                                                (default 2), and whether builds and bare servers start beside them (default off)
//   node tools/headless-test.js place --what "<why>" --minutes <n> --memory <GB>  keep one pack slot for a program that
//                                                isn't ours, beside our runs and builds (see below)
//   node tools/headless-test.js series --what "<why>" --minutes <n> -- <command>  one bare slot for every `run --bare` the
//                                                command starts, one after another, with one wait in the queue (see below)
//
// Whole: one place in one queue for every slot at once, for work that must run alone (a timed run, a scripted client).
// Runs and builds already waiting go first, running ones finish, later ones wait. It waits while a Minecraft client runs
// outside the slots or a server is held (hold), up to --wait <min> (default 900; --no-wait: exit 2). It prints one line when it holds everything and
// one when it lets go: when its command ends, after --minutes (counted from then), when its stop file appears (the first
// line names it), or on Ctrl+C. The last three end the command and what
// it started (not a program whose own parent has ended, as after `start`). A run, bare run or build that the
// command starts works in the turn's own slots. Without a command it holds until the time or the stop file. If this
// process is killed the slots are free at once, but its command may run on. Exit: the command's own code; 1 if the time
// or the stop file ended it; 2 if it never held the computer. A script that needs the computer to itself is started
// this way; taking slots one by one jams (2026-12-23), and a process that holds one can no longer wait for another.
// When the author's game opens, the turn has two minutes and is then ended, unless --pauses says that its command stops by
// itself between two pieces (tools/whole-run.js, whileGame): then it stands still, its --minutes too, until the game has closed.
// --first: only when the author says that this one goes next. It then stands before everyone who waits, other turns too; what
// runs ends normally, and `slots` shows it as first in the line.
//
// Client: a whole turn that one other client may share, and nothing else. It waits in the whole turns' own line, ends as they do
// (stop file <scratch>/slots/client-<pid>.stop) and prints CLIENT TURN HELD and CLIENT TURN LET GO. --gb: all the memory that its command
// takes at its peak, a server it is lent included, not its heap; it starts only when that much and 4 GB more are free (2 beside another one, while nobody uses the computer), less what the
// other client may still take. The two must play in different folders: the command's own --work, or --folder. A timed run, and
// a trial in which Wicket starts its own castle, take `whole`. What the command starts finds FAETOUCHED_CLIENT_TURN set.
//
// Place: starts nothing, only keeps a pack slot and --memory GB (all the other program may use, not a heap) in the
// slots' memory rule. It waits its turn like a run, up to --wait <min> (default 240; --no-wait: exit 2), and never starts
// while a Minecraft client runs. Runs and builds go on in the other slots as memory allows; no whole turn, and so no scripted client,
// starts until it ends. It prints PLACE HELD, and PLACE LET GO when --minutes are over, its stop file
// (<scratch>/slots/place-<pid>.stop) appears or on Ctrl+C; a killed one's slot is free at once. The other program is
// never touched: end it first. Exit: 0 after the time or the stop file, 130 on Ctrl+C, 2 if it never held a place.
//
// Series: for many short bare runs in a row (a set of planted faults). It waits its turn like one bare run, up to --wait <min>
// (default 900; --no-wait: exit 2), prints SERIES HELD and starts the command; each `run --bare` in it uses the slot without
// queueing. At most 30 minutes and two series at once, so that a single run always finds a bare slot. When the time is up the slot
// is let go and the command goes on: the run in progress finishes, later ones queue one by one. Builds queue as always, so
// build before the series, not in it. When the author's game opens, its runs stop and start again as single ones do, and
// its minutes stand still. --memory <GB>: the largest heap its runs use (default 1). --client: its command starts a game client
// as well, which never works gently beside another heavy game. Ctrl+C or the stop file (named in the
// first line) ends the command too. Exit: the command's own code; 2 if it never held the slot.
// When only series keep a whole turn waiting, a series gives way before its next run (SERIES GIVES WAY) and goes on after the turn
// (SERIES GOES ON); the run waits meanwhile, and neither its --wait nor the series' minutes count that time.
//
// Giving up: a command whose wait runs out ends with the line "GAVE UP: never ran, waited <n> min, <n> ahead" and exit code
// 75, whatever its own codes above; `slots` shows when each one that waits will.
//
// Slots (B-143, tools/headless-slots.js): every run, bare run and hold takes a slot for its whole life (preparing the
// folder, the server, reading the results) and works in that slot's own server folder, <scratch>/slots/<slot>/server,
// so two runs never share one. Pack slots pack-1 to pack-3 (runs and hold; the author's cap in <scratch>/settings.json,
// written by `slots --pack-slots N`), and three bare slots (bare runs, a 1 GB heap unless --memory). A run that finds no
// free slot, or not enough memory for a new server (the rule and its numbers are at the top of headless-slots.js),
// waits its turn, oldest first, and says who holds the slots; --wait <min> (default 240) bounds the wait, --no-wait
// fails at once (exit 2). The game check below is unchanged: no server starts while the game runs, and it is made
// again once a slot is held. <scratch>/server stays the NeoForge install; copies of this tool from before B-143 still
// run their servers there, and the memory rule counts those servers by their command lines.
//
// Hold (B-121): a server the author joins from the game on this same computer, for checks only a person can make
// (the spike's A1 and C3). It differs from run in these ways, and only these:
//   - the full tier, always (the joining client has every mod; a test or light server refuses it), with the jars on
//     tools/headless-test.json's holdKeep put back: client-side by their metadata, but they register network channels
//     the client requires, so NeoForge refuses a join to a server without them (Photon, read 2026-12-08);
//   - the pack folders copied exactly as on disk (--working-tree), since the client reads them as on disk, and from
//     the instance the jars are in (--pack defaults to the folder two above --mods), so a hold started from a task
//     folder with --mods <main>/minecraft/mods copies the main folder's, as the game sees them;
//   - a flat world, no probe, no checks; bound to 127.0.0.1 as every run is, on a fixed port (--port, default 25565;
//     refused if anything answers there or holds it), whitelist off, spawn protection off, peaceful;
//   - whoever logs in from this computer is made an operator by the tool through the server console (the name is
//     read from the server's own login line, never stored by the tool or written outside the scratch folder);
//   - it runs beside the game: the client check is skipped, and instead it refuses unless the machine has the heap
//     plus 2 GB free (the game's own share is its instance.cfg MaxMemAlloc, reported);
//   - it stays up until `stop` (or "stop" typed into its terminal, or Ctrl+C), or --timeout (default 180 min);
//   - it takes a pack slot like a run (B-143), at once or not at all unless --wait is given, with its own spare in the
//     slots' memory rule (its reserve plus 0.5 GB, the same heap plus 2 GB), so runs go on in the other slots beside
//     it as memory allows; while it is up,
//     <scratch>/hold.json names it, and a second hold refuses (as do runs by copies of the tool from before B-143),
//     naming how to stop it (a pid counts only while its command line is still this tool's or a NeoForge server's:
//     Windows reuses pids).
// Its output says when it is ready, the address to join, every login, every refused connection with the server's
// line (and the client's, read from the game's own latest.log), and writes runs/<time>-hold/report.md (names as
// "player 1", ...). Lines typed into its terminal go to the server console. Exit 0: it came up and stopped
// cleanly; 1: it did not; 2: it was refused before starting.
//
// Options (all commands):
//   --scratch <dir>   where the server lives (default: ~/faetouched-headless)
//   --wait <min>      run, bare and hold: wait up to this long for a slot (default 240; whole and series: 900; hold: 0); --no-wait: fail at once.
//                     run and bare: --wait given also waits, up to as long again, for the game to be closed
//   --pack <dir>      the pack folder to test (default: the folder above tools/; for hold, the instance --mods is in)
//   --mods <dir>      the jars (default: <pack>/minecraft/mods); a worktree has none
//   --tier full|test|light   which of the playbook's drop lists to apply (default test)
//   --java <path>     a Java 21 (default: instance.cfg, then Prism's java folder, then PATH)
//   --extra-mod <jar> also put this one jar in the scratch server's mods (whatever the tier), without touching
//                     the pack: for testing a jar built in a worktree before it is installed (B-079, tools/fixes.js).
//                     May be given more than once.
//   --drop-mod <id>   leave out the jar with this mod ID (or file name prefix), whatever the tier: for an A/B
//                     with and without one mod (B-109, prototypes/unium-bench/). May be given more than once; an
//                     ID that matches no jar is refused, and a kept mod that needs it is reported as broken.
//   --jvm-prop <name=value>  pass -D<name=value> to the server's Java (run): for a mod's own switches, such as
//                     unium.leadOnServer=false (B-109). May be given more than once; plain names and values only.
// Options (run):
//   --bare            a bare server (B-094, tools/suite.js): NeoForge and the --extra-mod jars only, none of the pack's
//                     jars, configs or scripts, no probe, a flat world; it is stopped as soon as it is up, or, with
//                     --commands (B-169), once its commands have run. For showing that mods load with only their
//                     declared dependencies, and for a suite mod's own server rows (tools/suite-world.js). Needs at
//                     least one --extra-mod; not with --test-world, --collect-dir or --baseline. An --overlay is
//                     all it has beside its jars: a startup script for a mod that builds on KubeJS.
//   --accept-eula     write eula=true for the scratch server (the Minecraft EULA, aka.ms/MinecraftEULA)
//   --timeout <min>   stop the server after this long, whatever it is doing (default 25)
//   --memory <GB>     the server's heap, a whole number (default 6; 1 with --bare: give 2 if a bare run logs OutOfMemoryError)
//   --min-memory <GB> the heap the server starts with, a whole number (-Xms; default: the JVM's own, about 1/64 of the machine's
//                     memory), at most --memory: --min-memory equal to --memory pins the heap, for measuring what the
//                     collector's resizing and marking cost (B-111). The slots reserve the full --memory either way.
//   --flat            a flat test world, which is faster to make
//   --report <file>   also write the report here
//   --baseline <dir>  a visualizer export to compare recipe IDs with (default: the
//                     pack's or the jars' instance's minecraft/local/visualizer, if any)
//   --seed <n>        level-seed of the scratch world, an integer (default: the text "faetouched-headless");
//                     level-type stays minecraft:normal (or flat with --flat)
//   --overlay <dir>   after the pack folders are copied, copy <dir>'s tree over the scratch server folder
//                     (<dir>/kubejs/data/... lands in <scratch>/server/kubejs/data/...). If <dir>/config-edits.json
//                     exists (not copied) it is a list of {"file": "config/x.toml", "key": "k", "value": v}: each
//                     sets the one `k = ...` line of that .toml in the scratch copy (exactly one match or the run
//                     is refused; line endings kept; strings are quoted, numbers and booleans are not).
//                     Never writes to the pack. An overlay may not hold eula.txt, server.properties or mods/.
//   --commands <file> a JSON list of console commands, run in order once the server is up and the probe is done (a
//                     bare server has no probe: once it is up). Extra fields on a command are ignored (the suite's
//                     rows carry "id" and "watches", B-169; a bare run also prints one "console commands:" line,
//                     after its checks, saying where they stopped: commandsStopLine). The file:
//                     [{"cmd": "biome size", "waitFor": "\\[biomesize\\]", "timeoutMin": 20, "failOn": "optional regex"}]
//                     Each is sent to the server's stdin and the next waits for a console line matching its
//                     waitFor (a line matching failOn, or the timeout, fails the run). Then the server is stopped.
//                     A waitFor that names FAIL is refused unless failOn names it too, and a test row's FAIL line
//                     ("[stint-test] <row> FAIL ...") fails the run whatever the list says and whichever command is
//                     waiting (B-197). A verdict printed without that "[<mod>-test]" mark needs its own failOn.
//                     --timeout covers the whole run: make it larger than the commands' total.
//   --then <file>     bare runs only, with --commands: once those have finished and the server has stopped cleanly, start it
//                     again on the same world and run this second list (the same form): what has to come through a
//                     save and a restart (B-212). Its console output goes to the run's again/ folder.
//   --test-world <ids>  drive the test world (prototypes/test-world/README.md) on the server, B-092: add the preset's
//                     faetouched:testlab dimension to the scratch world with a datapack in world/datapacks/testlab/
//                     (so the runner treats it as a test world), then run `testworld start <ids>` (ids or a module letter,
//                     comma-separated, or "all" for a plain run) and wait for the runner's "run ... finished" line
//                     (10 min). Not with --commands. Add --collect-dir to keep local/test-world/world/latest.json.
//                     Tests that need a player get a stand-in by themselves (cantrip.standin=true); for a run without one
//                     give --jvm-prop cantrip.standin=false. What was skipped for want of a player stands in the report's
//                     first lines and above "report:"; such a run still doesn't fail.
//   --collect-dir <dir>  after the server stops, copy local/visualizer/biome-*.json (flat) and every other file the
//                     commands wrote under the server's local/ (not the probe's) into <dir>
//   --allow-client    run beside the author's game (the default is to wait until it has been closed for five
//                     minutes, tools/game-pause.js; with --no-wait, to refuse)
//   --working-tree    copy the pack folders exactly as they are on disk (see "Pinning" below)
//   --use-working <paths>  comma-separated files or folders (relative to minecraft/ or to the pack) to take from
//                     the working tree although they have uncommitted changes: the work this run is meant to test
//
// Pinning (run): other sessions edit this folder, and on 2026-11-21 an unfinished script of theirs stopped three
// runs at startup. So by default every file under the copied pack folders that git tracks and that differs from
// HEAD (changed, or deleted) gets its HEAD version in the scratch server, and the report lists them. Files git
// does not track (new work, and the configs mods write, which .gitignore keeps out) and files newly added to
// git are copied as they are. The tool's own ID and recipe checks read the same pinned versions. The overlay
// still goes on top of everything. --working-tree turns pinning off; --use-working exempts the named paths.
//
// The ID check ("Every ID the pack writes resolves"): every quoted namespace:path in the pack's kubejs/ scripts and
// data and in datapacks/ is looked up in the registries, tags, recipes and loot tables the probe dumps. A template
// pool element's `location` is not a registry ID but a structure file: it is looked up as
// data/<namespace>/structure/<path>.nbt in the pack, the kept jars and vanilla's data jar, and a missing one fails
// the check as a missing structure file (B-062). Strings that are not IDs, or exist only behind a gate a plain run
// never opens, go on ignoreIds with the reason: by a line `<name>  # held by nothing: <why>` in an extra-ids file of
// reference/dumps/, or in tools/headless-test.d/<mod or system>.json; both are read with tools/headless-test.json
// (readOverrides). tools/id-check.js asks for a missing one before any server starts. The names a mod of the suite
// defines for its own data files (Cantrip's effect pieces, stats and events) go under modNames: see isModName.
//
// Exit 0: every check passed. 1: a check failed. 2: the run could not be made.
const fs = require('fs');
const os = require('os');
const zlib = require('zlib');
const path = require('path');
const net = require('net');
const https = require('https');
const crypto = require('crypto');
const { spawn, spawnSync } = require('child_process');
const jar = require('./jar.js');
const { prismPath } = require('./prism-data.js');
const slots = require('./headless-slots.js');
const game = require('./game-pause.js');

const BARE_MEMORY_GB = 1; // a bare run's heap unless --memory says otherwise (B-143; NeoForge and a few small jars took 0.4 GB of heap, 2026-12-23)

const WHOLE_MAX_MIN = 120; // a place's too, since whole turns wait for one, and so does every run queued after them

const SERIES_MAX_MIN = 30; // a whole turn waits for a series with every other slot idle
const TURNS = ['whole', 'client']; // both are wholeCommand's

const MAVEN_HOST = 'maven.neoforged.net';
const MARKER = '.faetouched-headless';
// Copied from the pack into the server folder before each run.
const PACK_FOLDERS = ['config', 'defaultconfigs', 'kubejs', 'datapacks', 'patchouli_books', 'moonlight-global-datapacks', 'trees'];
// Never copied: these two hold credentials for local web editors (CLAUDE.md).
const SECRET_FILES = ['kubejs/config/web_server.json', 'config/resourceful-config-web.json'];
// Made new for each run.
// ldlib2: Multiblocked2's machine files (B-062: earlier runs' and overlays' test machines lingered there).
// ops.json: the game guards 16 blocks round the spawn as soon as anyone is an operator, and one run's operators made
// later runs' rows near the spawn fail in the same slot (B-182). Protection itself stays on: module H's H14 tests it.
const FIRST_LOGS = 'logs-first'; // a --then run's first start, once the second begins
const FRESH = ['ops.json', 'world', 'logs', FIRST_LOGS, 'crash-reports', 'local', 'kubejs', 'config', 'defaultconfigs', 'datapacks', 'patchouli_books', 'moonlight-global-datapacks', 'trees', 'ldlib2'];
const PROBE_NAME = 'zzz_headless_probe.js';
const ID_STRING = /(['"`])(#?[a-z0-9_.-]+:[a-z0-9_.\/-]+)\1/g;
// A structure template the game can load, in a jar or a data pack: 1.21.1's StructureTemplateManager lists only
// data/<namespace>/structure/<path>.nbt (its FileToIdConverter "structure", ".nbt"; the pre-1.21 "structures" folder
// name survives only in the world's own generated/ folder, which a fresh run has none of). B-062.
const STRUCTURE_FILE = /^data\/([a-z0-9_.-]+)\/structure\/([a-z0-9_.\/-]+)\.nbt$/;
// A template pool file in the pack's KubeJS data or in a data pack folder.
// A byte-order mark at the start of a text (some pack JSON has one), built from its code so no tool turns it into a raw byte.
const BOM_START = new RegExp('^' + String.fromCharCode(0xfeff));
const POOL_FILE = /^(kubejs|datapacks\/[^/]+)\/data\/[^/]+\/worldgen\/template_pool\/.+\.json$/;

// ---------------------------------------------------------------- arguments

// The folder that a test client plays in, since two must never share one: --folder, or the command's own --work, or the usual one
// of its runner in prototypes/. Refuses a command that can't run beside another client, before it has waited for hours.
function clientFolder(run, given) {
  if (run.includes('--press-accept')) throw new Error('--press-accept starts a castle of Wicket\'s own, a javaw.exe like the author\'s game, which ends the other client: take the whole computer (headless-test.js whole)');
  const script = run.map((a) => path.resolve(a)).find((a) => /[\\/]prototypes[\\/][^\\/]+[\\/]run\.js$/i.test(a));
  const knows = (file, word) => fs.existsSync(file) && word.test(fs.readFileSync(file, 'utf8'));
  if (script && fs.existsSync(script) && !(knows(script, /neighbours?\(/) && knows(path.resolve(script, '../../../tools/headless-slots.js'), /function neighbours\(/))) throw new Error(`${script} refuses to start beside another test client, or ends when one comes: merge main into that branch, or take the whole computer (headless-test.js whole)`);
  const at = run.indexOf('--work');
  const folder = given || at >= 0 && run[at + 1];
  if (!folder) {
    if (!script) throw new Error('client needs --folder <folder>: where its game plays, since two clients never share one (a runner\'s own --work says it too)');
    return `the usual one of ${script.split(path.sep).slice(-3).join('/')}`.toLowerCase();
  }
  // One folder may have two names: a link somewhere above it.
  let real = path.resolve(folder);
  const rest = [];
  while (!fs.existsSync(real) && path.dirname(real) !== real) {
    rest.unshift(path.basename(real));
    real = path.dirname(real);
  }
  if (fs.existsSync(real)) real = fs.realpathSync.native(real);
  const whole = path.join(real, ...rest);
  return process.platform === 'win32' ? whole.toLowerCase() : whole;
}

/** Cantrip's switch that lets a pack's own tests use a stand-in player. */
const STAND_IN = 'cantrip.standin';

function parseArgs(argv) {
  const opts = { command: argv[0], tier: 'test', timeout: 25, memory: 6 };
  if ([...TURNS, 'series'].includes(opts.command) && argv.includes('--')) {
    opts.run = argv.slice(argv.indexOf('--') + 1);
    argv = argv.slice(0, argv.indexOf('--'));
    if (!opts.run.length) throw new Error('nothing follows --: give a command, or leave -- out');
  }
  const flags = { '--accept-eula': 'acceptEula', '--flat': 'flat', '--allow-client': 'allowClient', '--working-tree': 'workingTree', '--bare': 'bare', '--no-wait': 'noWait', '--pauses': 'pauses', '--first': 'first', '--client': 'client' };
  const extraMods = [];
  const dropMods = [];
  const jvmProps = [];
  const values = { '--scratch': 'scratch', '--pack': 'pack', '--mods': 'mods', '--tier': 'tier', '--java': 'java', '--timeout': 'timeout', '--memory': 'memory', '--min-memory': 'minMemory', '--report': 'report', '--baseline': 'baseline', '--seed': 'seed', '--overlay': 'overlay', '--commands': 'commands', '--then': 'then', '--collect-dir': 'collectDir', '--use-working': 'useWorking', '--extra-mod': 'extraMod', '--test-world': 'testWorld', '--port': 'port', '--wait': 'wait', '--pack-slots': 'packSlots', '--other-games': 'otherGames', '--clients': 'clients', '--client-builds': 'clientBuilds', '--client-servers': 'clientServers', '--tight-pairs': 'tightPairs', '--what': 'what', '--minutes': 'minutes', '--gb': 'gb', '--folder': 'folder' };
  for (let i = 1; i < argv.length; i++) {
    const a = argv[i];
    if (flags[a]) opts[flags[a]] = true;
    else if (a === '--extra-mod') {
      if (i + 1 >= argv.length) throw new Error(`${a} needs a value`);
      extraMods.push(argv[++i]);
    } else if (a === '--drop-mod') {
      if (i + 1 >= argv.length) throw new Error(`${a} needs a value`);
      dropMods.push(argv[++i]);
    } else if (a === '--jvm-prop') {
      if (i + 1 >= argv.length) throw new Error(`${a} needs a value`);
      const prop = argv[++i];
      if (!/^[A-Za-z0-9_.-]+=[A-Za-z0-9_.,:-]*$/.test(prop)) throw new Error(`--jvm-prop ${prop}: expected name=value (letters, digits and . _ - , : only)`);
      jvmProps.push(prop);
    } else if (values[a]) {
      if (i + 1 >= argv.length) throw new Error(`${a} needs a value`);
      opts[values[a]] = argv[++i];
    } else throw new Error(`unknown option ${a}`);
  }
  if (!['full', 'test', 'light'].includes(opts.tier)) throw new Error('--tier is full, test or light');
  opts.timeout = Number(opts.timeout);
  opts.memory = Number(opts.memory);
  if (!(opts.timeout > 0)) throw new Error('--timeout is a number above 0');
  // Java takes whole sizes only (-Xmx2.5G: "Invalid maximum heap size"), so the heap is a whole number of GB.
  if (!(Number.isInteger(opts.memory) && opts.memory > 0)) throw new Error('--memory is a whole number of GB above 0');
  // B-143: how long a run waits for its slot (minutes; 0 or --no-wait: not at all), and the slots command's cap.
  if (opts.wait !== undefined) {
    opts.wait = Number(opts.wait);
    if (!(opts.wait >= 0)) throw new Error('--wait is a number of minutes, 0 or more');
  }
  if (opts.noWait && opts.wait !== undefined) throw new Error('--no-wait and --wait: give one');
  if (opts.packSlots !== undefined) {
    if (opts.command !== 'slots') throw new Error('--pack-slots is for the slots command: node tools/headless-test.js slots --pack-slots <1-3>');
    opts.packSlots = Number(opts.packSlots);
  }
  if (opts.otherGames !== undefined && opts.command !== 'slots') throw new Error('--other-games is for the slots command: node tools/headless-test.js slots --other-games <off|gentle|still>');
  for (const [k, flag] of [['clients', '--clients <1|2>'], ['clientBuilds', '--client-builds <on|off>'], ['clientServers', '--client-servers <on|off>'], ['tightPairs', '--tight-pairs <on|off>']]) if (opts[k] !== undefined && opts.command !== 'slots') throw new Error(`${flag.split(' ')[0]} is for the slots command: node tools/headless-test.js slots ${flag}`);
  if (opts.clients !== undefined) opts.clients = Number(opts.clients);
  for (const [k, flag] of [['clientBuilds', '--client-builds'], ['clientServers', '--client-servers'], ['tightPairs', '--tight-pairs']]) {
    if (opts[k] === undefined) continue;
    if (!['on', 'off'].includes(opts[k])) throw new Error(`${flag} is on or off`);
    opts[k] = opts[k] === 'on';
  }
  opts.memoryGiven = argv.includes('--memory');
  if ([...TURNS, 'place', 'series'].includes(opts.command)) {
    const most = opts.command === 'series' ? SERIES_MAX_MIN : WHOLE_MAX_MIN;
    opts.minutes = Number(opts.minutes);
    if (!(opts.minutes > 0 && opts.minutes <= most)) throw new Error(`${opts.command} needs --minutes <n>, above 0 and at most ${most}`);
    if (!opts.what || !opts.what.trim()) throw new Error(`${opts.command} needs --what "<why>": others waiting read it`);
  } else if (opts.what !== undefined || opts.minutes !== undefined) throw new Error('--what and --minutes are for whole, client, place and series only');
  if (opts.command === 'client') {
    if (!opts.run) throw new Error('client needs -- <command>: what starts the test client');
    opts.gb = Number(opts.gb);
    if (!(opts.gb > 0)) throw new Error('client needs --gb <n>, above 0: all the memory that its command takes at its peak, a server it is lent included');
    opts.folder = clientFolder(opts.run, opts.folder);
  } else if (opts.gb !== undefined || opts.folder !== undefined) throw new Error('--gb and --folder are for client only');
  if (opts.command === 'series') {
    if (!opts.run) throw new Error('series needs -- <command>: what starts the runs');
    if (!opts.memoryGiven) opts.memory = BARE_MEMORY_GB;
  }
  if (opts.pauses && !(opts.command === 'whole' && opts.run)) throw new Error('--pauses is for whole with a command that pauses by itself (tools/whole-run.js, whileGame)');
  if (opts.first && opts.command !== 'whole') throw new Error('--first is for whole, and only at the author\'s word');
  if (opts.client && opts.command !== 'series') throw new Error('--client is for series only: a run starts a server, and in a whole turn a client is expected');
  if (opts.command === 'place') {
    if (!opts.memoryGiven) throw new Error('place needs --memory <GB>: all the memory the other program may use');
    if (/whole computer/i.test(opts.what) || /[\r\n]/.test(opts.what)) throw new Error('a place\'s --what is one line and does not say "whole computer": scripts look for that');
  }
  // B-111: the starting heap (-Xms), checked once --memory's final value is known (below, after --bare's default).
  if (opts.minMemory !== undefined) {
    opts.minMemory = Number(opts.minMemory);
    if (!(Number.isInteger(opts.minMemory) && opts.minMemory > 0)) throw new Error('--min-memory is a whole number of GB above 0 (Java refuses -Xms2.5G)');
  }
  if (opts.seed !== undefined && !/^-?\d{1,19}$/.test(opts.seed)) throw new Error('--seed is an integer, like 7637826658531608882');
  for (const k of ['overlay', 'commands', 'then', 'collectDir']) if (opts[k] !== undefined) opts[k] = path.resolve(opts[k]);
  opts.dropMods = dropMods;
  // Forgotten, it once cost a whole turn: every test that needs a player was skipped, and the run ended well.
  if (opts.command === 'run' && opts.testWorld !== undefined && !jvmProps.some((p) => p.startsWith(`${STAND_IN}=`))) jvmProps.push(`${STAND_IN}=true`);
  opts.jvmProps = jvmProps;
  // For hold (B-121): whether these were given, since a held server has its own defaults.
  opts.timeoutGiven = argv.includes('--timeout');
  opts.tierGiven = argv.includes('--tier');
  opts.packGiven = argv.includes('--pack');
  if (opts.port !== undefined && opts.command !== 'hold') throw new Error('--port is for hold only: a run takes the port of its slot (or one the system picks if something holds that)');
  opts.extraMods = extraMods.map((p) => path.resolve(p));
  for (const p of opts.extraMods) {
    if (!/\.jar$/i.test(p)) throw new Error(`--extra-mod ${p} is not a .jar`);
    if (!fs.existsSync(p) || !fs.statSync(p).isFile()) throw new Error(`--extra-mod ${p} not found`);
  }
  if (new Set(opts.extraMods.map((p) => path.basename(p))).size !== opts.extraMods.length) throw new Error('two --extra-mod jars have the same file name');
  if (opts.extraMods.length) opts.extraMod = opts.extraMods[0];
  if (opts.bare) {
    if (!opts.extraMods.length) throw new Error('--bare needs at least one --extra-mod: it loads nothing else');
    // A commands file is not pack content (B-169): a bare server runs one once it is up, for the suite's server rows
    // and world faults (tools/suite-world.js), which need no pack.
    for (const k of ['testWorld', 'collectDir', 'baseline']) if (opts[k] !== undefined) throw new Error(`--bare runs no pack content: drop --${k.replace(/[A-Z]/g, (c) => `-${c.toLowerCase()}`)}`);
    opts.flat = true;
    if (!opts.memoryGiven) opts.memory = BARE_MEMORY_GB; // B-143: the bare slot is small
  }
  if (opts.minMemory !== undefined && opts.minMemory > opts.memory) throw new Error(`--min-memory ${opts.minMemory} is above the heap's ${opts.memory} GB (--memory)`);
  if (opts.then !== undefined && (!opts.bare || opts.commands === undefined)) throw new Error('--then is a bare run\'s second start: give --bare and --commands too');
  if (opts.testWorld !== undefined) {
    if (opts.commands !== undefined) throw new Error('--test-world makes its own console command: drop --commands');
    if (!/^(all|[A-Za-z]+[0-9]*(,[A-Za-z]+[0-9]*)*)$/.test(opts.testWorld)) throw new Error('--test-world takes test ids or module letters joined by commas (C1,B2 or C), or "all"');
  }
  if (opts.workingTree && opts.useWorking !== undefined) throw new Error('--working-tree already takes everything from the working tree: drop --use-working');
  opts.useWorking = opts.useWorking === undefined ? [] : opts.useWorking.split(',').map(normalisePackPath).filter(Boolean);
  opts.pack = path.resolve(opts.pack || path.join(__dirname, '..'));
  opts.mods = path.resolve(opts.mods || path.join(opts.pack, 'minecraft', 'mods'));
  opts.scratch = path.resolve(opts.scratch || path.join(os.homedir(), 'faetouched-headless'));
  return opts;
}

// "minecraft/kubejs/x.js", "kubejs\x.js" and "./kubejs/x.js/" all become "kubejs/x.js" (relative to minecraft/).
function normalisePackPath(p) {
  return String(p).trim().replace(/\\/g, '/').replace(/^\.\//, '').replace(/^minecraft\//, '').replace(/\/+$/, '');
}

function isInside(child, parent) {
  const rel = path.relative(parent, child);
  return rel === '' || (!rel.startsWith('..') && !path.isAbsolute(rel));
}

// The scratch folder is the only place this tool writes or deletes. It must be
// apart from the pack, from the jars' instance, and from anything that looks
// like a launcher instance or a repository.
function checkScratch(opts) {
  const s = opts.scratch;
  const instance = path.resolve(opts.mods, '..', '..');
  for (const p of [opts.pack, instance]) {
    if (isInside(s, p) || isInside(p, s)) throw new Error(`the scratch folder ${s} overlaps ${p}: choose a folder outside the pack`);
  }
  for (const f of ['instance.cfg', 'mmc-pack.json', '.git', 'saves', 'minecraft']) {
    if (fs.existsSync(path.join(s, f))) throw new Error(`${s} holds ${f}: it looks like an instance or a repository, not a scratch folder`);
  }
  if (fs.existsSync(s) && fs.readdirSync(s).length && !fs.existsSync(path.join(s, MARKER))) {
    throw new Error(`${s} exists, is not empty and was not made by this tool (no ${MARKER} file)`);
  }
}

function removeInScratch(opts, target) {
  const full = path.resolve(target);
  if (!fs.existsSync(path.join(opts.scratch, MARKER)) || !isInside(full, opts.scratch) || full === opts.scratch) {
    throw new Error(`refusing to delete ${full}: not inside a scratch folder this tool made`);
  }
  fs.rmSync(full, { recursive: true, force: true });
}

// ---------------------------------------------------------------- versions and java

function packVersions(pack) {
  const file = path.join(pack, 'mmc-pack.json');
  const parts = JSON.parse(fs.readFileSync(file, 'utf8')).components;
  const find = (uid) => (parts.find((c) => c.uid === uid) || {}).version;
  const versions = { minecraft: find('net.minecraft'), neoforge: find('net.neoforged') };
  if (!versions.minecraft || !versions.neoforge) throw new Error(`${file} names no Minecraft or NeoForge version`);
  if (!/^[0-9][0-9A-Za-z.+-]*$/.test(versions.neoforge)) throw new Error(`odd NeoForge version ${versions.neoforge}`);
  return versions;
}

function javaMajor(exe) {
  const r = spawnSync(exe, ['-version'], { encoding: 'utf8' });
  const m = /version "(\d+)/.exec(`${r.stderr || ''}${r.stdout || ''}`);
  return m ? Number(m[1]) : 0;
}

function findJava(opts) {
  const tried = [];
  const candidates = [];
  if (opts.java) candidates.push(opts.java);
  else {
    const cfg = path.join(opts.pack, 'instance.cfg');
    for (const c of [cfg, path.resolve(opts.mods, '..', '..', 'instance.cfg')]) {
      if (!fs.existsSync(c)) continue;
      const m = /^JavaPath=(.+)$/m.exec(fs.readFileSync(c, 'utf8'));
      if (m) candidates.push(m[1].trim().replace(/javaw(\.exe)?$/i, 'java$1'));
    }
    const prism = prismPath('java');
    if (fs.existsSync(prism)) {
      for (const d of fs.readdirSync(prism)) candidates.push(path.join(prism, d, 'bin', process.platform === 'win32' ? 'java.exe' : 'java'));
    }
    candidates.push('java');
  }
  for (const c of candidates) {
    const major = javaMajor(c);
    tried.push(`${c} (${major ? `Java ${major}` : 'not runnable'})`);
    if (major >= 21) return { exe: c, major };
  }
  throw new Error(`no Java 21 or later found; tried ${tried.join(', ')}. Pass --java <path>.`);
}

// ---------------------------------------------------------------- setup

function download(url, dest) {
  return new Promise((resolve, reject) => {
    const u = new URL(url);
    if (u.protocol !== 'https:' || u.hostname !== MAVEN_HOST) return reject(new Error(`refusing to download from ${u.hostname}: only ${MAVEN_HOST}`));
    https
      .get(u, (res) => {
        if (res.statusCode !== 200) {
          res.resume();
          const where = res.headers.location ? ` (redirect to ${res.headers.location}, not followed)` : '';
          return reject(new Error(`${url}: HTTP ${res.statusCode}${where}`));
        }
        const chunks = [];
        res.on('data', (c) => chunks.push(c));
        res.on('end', () => {
          const buf = Buffer.concat(chunks);
          if (dest) fs.writeFileSync(dest, buf);
          resolve(buf);
        });
      })
      .on('error', reject);
  });
}

// The server folder a run uses: its slot's (B-143), or the install's (setup, and the checks made before a slot is taken).
function serverDir(opts) {
  return opts.serverDir || path.join(opts.scratch, 'server');
}

function serverArgsFile(opts, versions) {
  const name = process.platform === 'win32' ? 'win_args.txt' : 'unix_args.txt';
  return path.join(serverDir(opts), 'libraries', 'net', 'neoforged', 'neoforge', versions.neoforge, name);
}

async function setup(opts) {
  checkScratch(opts);
  const versions = packVersions(opts.pack);
  const java = findJava(opts);
  fs.mkdirSync(opts.scratch, { recursive: true });
  fs.writeFileSync(path.join(opts.scratch, MARKER), 'Made by tools/headless-test.js of the Faetouched pack. Safe to delete as a whole.\n');
  if (fs.existsSync(serverArgsFile(opts, versions))) {
    console.log(`NeoForge ${versions.neoforge} is already installed in ${serverDir(opts)}`);
    return 0;
  }
  const dir = path.join(opts.scratch, 'installer');
  fs.mkdirSync(dir, { recursive: true });
  const name = `neoforge-${versions.neoforge}-installer.jar`;
  const url = `https://${MAVEN_HOST}/releases/net/neoforged/neoforge/${versions.neoforge}/${name}`;
  const file = path.join(dir, name);
  const wanted = String(await download(`${url}.sha1`)).trim().toLowerCase();
  const sha1 = (f) => crypto.createHash('sha1').update(fs.readFileSync(f)).digest('hex');
  if (!fs.existsSync(file) || sha1(file) !== wanted) {
    console.log(`downloading ${url}`);
    await download(url, file);
  }
  if (sha1(file) !== wanted) throw new Error(`${file}: SHA-1 ${sha1(file)} is not the ${wanted} the maven gives`);
  console.log(`installer: ${file} (${fs.statSync(file).size} bytes, SHA-1 ${wanted} matches)`);
  const server = serverDir(opts);
  fs.mkdirSync(server, { recursive: true });
  console.log('running the installer (it fetches the Minecraft server and libraries itself)...');
  const r = spawnSync(java.exe, ['-jar', file, '--install-server', server], { cwd: server, encoding: 'utf8', maxBuffer: 1 << 28 });
  fs.writeFileSync(path.join(dir, 'install-output.log'), `${r.stdout || ''}\n${r.stderr || ''}`);
  if (r.status !== 0 || !fs.existsSync(serverArgsFile(opts, versions))) {
    throw new Error(`the installer failed (exit ${r.status}); see ${path.join(dir, 'install-output.log')}`);
  }
  console.log(`installed NeoForge ${versions.neoforge} for Minecraft ${versions.minecraft} with Java ${java.major}`);
  return 0;
}

// ---------------------------------------------------------------- choosing mods

// A small reader for the parts of neoforge.mods.toml this tool needs.
function parseModsToml(text) {
  const mods = [];
  const deps = [];
  let current = null;
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim();
    const table = /^\[\[\s*([^\]]+?)\s*\]\]/.exec(line);
    if (table) {
      const name = table[1].replace(/["']/g, '');
      if (name === 'mods') mods.push((current = {}));
      else if (name.startsWith('dependencies')) deps.push((current = { owner: name.slice('dependencies.'.length) }));
      else current = null;
      continue;
    }
    if (/^\[/.test(line)) {
      current = null;
      continue;
    }
    const kv = /^([A-Za-z_]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([A-Za-z]+))/.exec(line);
    if (kv && current) current[kv[1]] = kv[2] !== undefined ? kv[2] : kv[3] !== undefined ? kv[3] : kv[4];
  }
  return {
    ids: mods.map((m) => m.modId).filter(Boolean),
    deps: deps
      .filter((d) => d.modId)
      .map((d) => ({
        owner: d.owner,
        modId: d.modId,
        side: String(d.side || 'BOTH').toUpperCase(),
        required: d.type ? String(d.type).toLowerCase() === 'required' : String(d.mandatory).toLowerCase() === 'true',
      })),
  };
}

// What one jar says about itself. `entries` is kept for the later data scan.
function readJarMeta(file) {
  const buf = fs.readFileSync(file);
  const entries = jar.readEntries(buf);
  const meta = { file: path.basename(file), path: file, ids: [], deps: [], loader: 'none', clientOnly: null };
  const toml = entries.find((e) => e.name === 'META-INF/neoforge.mods.toml');
  const fabric = entries.find((e) => e.name === 'fabric.mod.json');
  if (toml) {
    const parsed = parseModsToml(String(jar.readEntry(buf, toml)));
    meta.loader = 'neoforge';
    meta.ids = parsed.ids;
    meta.deps = parsed.deps;
    const base = parsed.deps.filter((d) => d.modId === 'minecraft' || d.modId === 'neoforge');
    if (base.length && base.every((d) => d.side === 'CLIENT')) meta.clientOnly = 'its neoforge.mods.toml asks for Minecraft and NeoForge on the client side only';
  } else if (fabric) {
    meta.loader = 'fabric';
    try {
      const j = JSON.parse(String(jar.readEntry(buf, fabric)));
      if (j.id) meta.ids = [j.id];
      if (j.environment === 'client') meta.clientOnly = 'its fabric.mod.json says environment: client';
    } catch (e) {
      meta.note = `fabric.mod.json could not be read: ${e.message}`;
    }
  }
  meta.dataFiles = entries.filter((e) => /^data\/[^/]+\/(recipe|recipes|loot_table|loot_tables)\/.+\.json$/.test(e.name)).map((e) => e.name);
  meta.structureFiles = entries.map((e) => e.name).filter((n) => STRUCTURE_FILE.test(n));
  return meta;
}

// The mods a jar brings inside itself (META-INF/jarjar/, and jars in those): NeoForge loads and lists them as well.
// Create brings Flywheel and Ponder. A nested library that is no mod has no mods.toml, and is not listed.
function nestedModIds(buf) {
  const ids = [];
  for (const e of jar.readEntries(buf)) {
    if (!/^META-INF\/jarjar\/[^/]+\.jar$/.test(e.name)) continue;
    try {
      const inner = jar.readEntry(buf, e);
      const toml = jar.readEntries(inner).find((x) => x.name === 'META-INF/neoforge.mods.toml');
      if (toml) ids.push(...parseModsToml(String(jar.readEntry(inner, toml))).ids);
      ids.push(...nestedModIds(inner));
    } catch {
      // It cannot be read here: the server has run by now, and its report must not be lost for this. If it holds a mod
      // that loaded, the check on the mod list fails and names it.
    }
  }
  return [...new Set(ids)];
}

// Prism's per-mod files: file name -> side ("client", "server", "both" or "").
function readPrismSides(modsDir) {
  const sides = {};
  const index = path.join(modsDir, '.index');
  if (!fs.existsSync(index)) return sides;
  for (const f of fs.readdirSync(index)) {
    if (!f.endsWith('.pw.toml')) continue;
    const text = fs.readFileSync(path.join(index, f), 'utf8');
    const file = /^filename\s*=\s*['"](.+?)['"]\s*$/m.exec(text);
    const side = /^side\s*=\s*['"](.*?)['"]\s*$/m.exec(text);
    if (file) sides[file[1]] = side ? side[1] : '';
  }
  return sides;
}

// The generated drop lists (knowledge/generated/testpack-drop-lists.md): tier -> [{ slug, tier, file }].
function readDropLists(playbookText) {
  const lists = { test: [], light: [] };
  const body = (/<!-- drop-lists:start -->([\s\S]*?)(<!-- drop-lists:end -->|$)/.exec(playbookText) || [])[1] || '';
  let tier = null;
  for (const line of body.split(/\r?\n/)) {
    if (/^## Disable for the test pack/.test(line)) tier = 'test';
    else if (/^## Disable for the light pack/.test(line)) tier = 'light';
    else if (/^## /.test(line)) tier = null;
    const m = /^- \[.*?\]\(([^)]+\.md)\) \((\w+)\): `(.+?)`/.exec(line);
    if (m && tier) {
      const href = m[1];
      let slug;
      const suiteM = /(?:^|\/)suite\/([^/]+)\/docs\/index\.md$/.exec(href);
      if (suiteM) slug = suiteM[1];
      else if (/(?:^|\/)fixes\/docs\/index\.md$/.test(href)) slug = 'faetouched_fixes';
      else slug = path.posix.basename(href, '.md');
      lists[tier].push({ slug, tier: m[2], file: m[3] });
    }
  }
  return lists;
}

// Decides which jars the server gets. Order: the overrides file, then what
// the mod says about itself, then the playbook's list for the tier. A mod
// that a kept mod needs on the server is put back, and so is one that a jar
// given with --extra-mod needs (`given`, their metas): a new Cantrip needs
// Photon, which says of itself that it is for the client.
function selectMods(metas, sides, dropLists, tier, overrides, given = []) {
  const drop = (overrides && overrides.drop) || {};
  const keep = (overrides && overrides.keep) || {};
  const listed = tier === 'full' ? [] : dropLists[tier] || [];
  const matches = (meta, key) => meta.ids.includes(key) || meta.file === key || meta.file.startsWith(key);
  const decisions = metas.map((meta) => {
    const d = { meta, kept: true, reason: '', source: '' };
    const set = (source, reason) => Object.assign(d, { kept: false, source, reason });
    const kKey = Object.keys(keep).find((k) => matches(meta, k));
    const dKey = Object.keys(drop).find((k) => matches(meta, k));
    const entry = listed.find((l) => l.file === meta.file) || listed.find((l) => meta.ids.includes(l.slug));
    if (kKey) d.pinned = keep[kKey];
    else if (dKey) Object.assign(set('overrides', drop[dKey]), { fixed: true });
    else if (sides[meta.file] === 'client') set('metadata', "Prism's index (from the download site) marks it client-side");
    else if (meta.clientOnly) set('metadata', meta.clientOnly);
    else if (entry) set('playbook', `tier ${entry.tier} in the test-pack playbook's list`);
    return d;
  });
  const byId = {};
  for (const d of decisions) for (const id of d.meta.ids) byId[id] = d;
  const restored = [];
  const broken = [];
  const givenIds = new Set(given.flatMap((m) => m.ids));
  const all = [...decisions, ...given.map((meta) => ({ meta, kept: true }))];
  let changed = true;
  while (changed) {
    changed = false;
    for (const d of all) {
      if (!d.kept) continue;
      for (const dep of d.meta.deps) {
        if (!dep.required || dep.side === 'CLIENT' || !d.meta.ids.includes(dep.owner)) continue;
        const target = byId[dep.modId];
        if (!target || target.kept || givenIds.has(dep.modId)) continue;
        if (target.fixed) {
          if (!broken.some((b) => b.mod === d.meta.file && b.needs === dep.modId)) broken.push({ mod: d.meta.file, needs: dep.modId });
          continue;
        }
        target.kept = true;
        target.restoredFor = d.meta.ids[0];
        restored.push(target);
        changed = true;
      }
    }
  }
  return { decisions, restored, broken };
}

// The overrides' drop and keep with each --drop-mod key added to drop. An explicit --drop-mod wins over the overrides
// file's keep (B-164): a keep entry matching the same jar is taken out, so keep.unium can't turn a run with
// --drop-mod unium (prototypes/unium-bench's "Unium out" variants) into one with Unium loaded.
function withDropMods(metas, overrides, dropMods, modsDir) {
  const drop = Object.assign({}, overrides.drop);
  const keep = Object.assign({}, overrides.keep);
  const matches = (m, k) => m.ids.includes(k) || m.file === k || m.file.startsWith(k);
  for (const key of dropMods) {
    const hit = metas.filter((m) => matches(m, key));
    if (!hit.length) throw new Error(`--drop-mod ${key} matches no jar in ${modsDir}`);
    drop[key] = 'left out by --drop-mod';
    for (const k of Object.keys(keep)) if (hit.some((m) => matches(m, k))) delete keep[k];
  }
  return { drop, keep };
}

// tools/headless-test.json, with the lists each mod or pack system keeps in a file of its own (INF-3): every
// headless-test.d/<mod>.json holds "ignoreIds" and "modNames" alone, so branches of different mods never edit the
// same list. An entry named in two files, or any other key, stops the run. A line `<name>  # held by nothing: <why>` in
// reference/dumps/extra-ids*.txt goes on ignoreIds too, so a name is written once for this check and for id-check.js.
function readOverrides(dir = __dirname) {
  const read = (f) => JSON.parse(fs.readFileSync(f, 'utf8'));
  const main = path.join(dir, 'headless-test.json');
  const out = fs.existsSync(main) ? read(main) : {};
  const more = path.join(dir, 'headless-test.d');
  for (const name of fs.existsSync(more) ? fs.readdirSync(more).filter((f) => f.endsWith('.json')).sort() : []) {
    for (const [key, entries] of Object.entries(read(path.join(more, name)))) {
      if (key !== 'ignoreIds' && key !== 'modNames') throw new Error(`tools/headless-test.d/${name}: unknown key "${key}" (ignoreIds and modNames only)`);
      out[key] = Object.assign({}, out[key]);
      for (const [id, value] of Object.entries(entries)) {
        if (Object.prototype.hasOwnProperty.call(out[key], id)) throw new Error(`tools/headless-test.d/${name}: ${key} "${id}" is already listed in another file`);
        out[key][id] = value;
      }
    }
  }
  const dumps = path.join(dir, '..', 'reference', 'dumps');
  for (const name of fs.existsSync(dumps) ? fs.readdirSync(dumps).filter((f) => /^extra-ids(-.+)?\.txt$/.test(f)).sort() : []) {
    for (const m of fs.readFileSync(path.join(dumps, name), 'utf8').matchAll(/^([a-z0-9_.-]+:[a-z0-9_./-]+)[ \t]+#[ \t]*held by nothing\b:?[ \t]*(.*?)[ \t]*\r?$/gm)) {
      if (!m[2]) throw new Error(`reference/dumps/${name}: ${m[1]} is held by nothing: say what it is, after a colon`);
      out.ignoreIds = Object.assign({ [m[1]]: m[2] }, out.ignoreIds);
    }
  }
  return out;
}

function loadSelection(opts) {
  if (!fs.existsSync(opts.mods)) throw new Error(`no mods folder at ${opts.mods}; pass --mods <dir>`);
  const files = fs.readdirSync(opts.mods).filter((f) => /\.jar$/i.test(f));
  if (!files.length) throw new Error(`no jars in ${opts.mods}; pass --mods <dir> (a worktree has none)`);
  const metas = files.map((f) => readJarMeta(path.join(opts.mods, f)));
  const dropListsFile = [
    path.join(opts.pack, 'knowledge', 'generated', 'testpack-drop-lists.md'),
    path.join(opts.pack, 'knowledge', 'playbooks', 'test-pack.md'),
  ].find((p) => fs.existsSync(p));
  const dropLists = dropListsFile ? readDropLists(fs.readFileSync(dropListsFile, 'utf8')) : { test: [], light: [] };
  const overrides = readOverrides();
  if (opts.dropMods && opts.dropMods.length) Object.assign(overrides, withDropMods(metas, overrides, opts.dropMods, opts.mods));
  // A held server (B-121) puts back the jars on holdKeep, by the same mechanism as the overrides file's keep.
  if (opts.keepMods && Object.keys(opts.keepMods).length) {
    overrides.keep = Object.assign({}, overrides.keep);
    for (const [key, why] of Object.entries(opts.keepMods)) {
      if (!metas.some((m) => m.ids.includes(key) || m.file === key || m.file.startsWith(key))) throw new Error(`holdKeep ${key} (tools/headless-test.json) matches no jar in ${opts.mods}`);
      overrides.keep[key] = why;
    }
  }
  const selection = selectMods(metas, readPrismSides(opts.mods), dropLists, opts.tier, overrides, (opts.extraMods || []).map((p) => readJarMeta(p)));
  const present = new Set(files);
  const ids = new Set(metas.flatMap((m) => m.ids));
  selection.staleListEntries = opts.tier === 'full' ? [] : dropLists[opts.tier].filter((l) => !present.has(l.file) && !ids.has(l.slug));
  selection.overrides = overrides;
  selection.playbookFound = Boolean(dropListsFile);
  return selection;
}

function printSelection(selection) {
  const dropped = selection.decisions.filter((d) => !d.kept);
  console.log(`${selection.decisions.length} jars: ${selection.decisions.length - dropped.length} kept, ${dropped.length} left out`);
  for (const source of ['overrides', 'metadata', 'playbook']) {
    const group = dropped.filter((d) => d.source === source);
    if (!group.length) continue;
    console.log(`\nLeft out by ${source} (${group.length}):`);
    for (const d of group) console.log(`  ${d.meta.file}  [${d.meta.ids.join(', ')}]  ${d.reason}`);
  }
  if (selection.restored.length) {
    console.log(`\nPut back because a kept mod needs them (${selection.restored.length}):`);
    for (const d of selection.restored) console.log(`  ${d.meta.file}  needed by ${d.restoredFor} (was: ${d.reason})`);
  }
  for (const b of selection.broken) console.log(`\nWARNING: ${b.mod} needs ${b.needs}, which the overrides file leaves out`);
  if (selection.staleListEntries.length) console.log(`\n${selection.staleListEntries.length} entries of the playbook's list match no jar (renamed or removed): ${selection.staleListEntries.map((l) => l.file).join(', ')}`);
}

// ---------------------------------------------------------------- pinning committed copies

// Reads `git diff --name-status --no-renames -z HEAD` output: [{ status: 'M', path: 'minecraft/...' }].
function parseNameStatus(text) {
  const parts = String(text).split('\0').filter((s) => s !== '');
  const out = [];
  for (let i = 0; i + 1 < parts.length; i += 2) out.push({ status: parts[i].charAt(0), path: parts[i + 1] });
  return out;
}

// Sorts the changed files into pinned (HEAD version used), kept (--use-working) and added (new to git, copied
// as they are). `changes` comes from parseNameStatus; paths are under minecraft/.
function choosePins(changes, useWorking) {
  const r = { pin: [], kept: [], added: [], unusedUseWorking: [] };
  const used = new Set();
  for (const c of changes) {
    if (!c.path.startsWith('minecraft/')) continue;
    const rel = c.path.slice('minecraft/'.length);
    if (SECRET_FILES.includes(rel)) continue;
    if (c.status === 'A') {
      r.added.push(rel);
      continue;
    }
    if (!['M', 'T', 'D'].includes(c.status)) continue;
    const exempt = useWorking.find((u) => rel === u || rel.startsWith(`${u}/`));
    if (exempt) {
      used.add(exempt);
      r.kept.push({ rel, status: c.status });
    } else r.pin.push({ rel, status: c.status });
  }
  r.unusedUseWorking = useWorking.filter((u) => !used.has(u));
  return r;
}

function git(opts, args, encoding = 'utf8') {
  const r = spawnSync('git', ['-C', opts.pack, ...args], { encoding, maxBuffer: 1 << 28 });
  if (r.error || r.status !== 0) {
    const why = r.error ? r.error.message : String(r.stderr || '').trim();
    throw new Error(`git ${args.join(' ')} failed in ${opts.pack} (${why}); run with --working-tree to copy the pack folders as they are`);
  }
  return r.stdout;
}

// The pins for this run: { files: Map(rel -> Buffer of the HEAD version), list, kept, added, unusedUseWorking, off }.
function findPins(opts) {
  const none = { files: new Map(), list: [], kept: [], added: [], unusedUseWorking: [], off: true };
  if (opts.workingTree) return none;
  const changes = parseNameStatus(git(opts, ['diff', '--name-status', '--no-renames', '-z', 'HEAD', '--', ...[...PACK_FOLDERS, ...MACHINE_FOLDERS].map((f) => `minecraft/${f}`)]));
  const chosen = choosePins(changes, opts.useWorking || []);
  const files = new Map();
  for (const p of chosen.pin) files.set(p.rel, git(opts, ['show', `HEAD:minecraft/${p.rel}`], 'buffer'));
  return { files, list: chosen.pin, kept: chosen.kept, added: chosen.added, unusedUseWorking: chosen.unusedUseWorking, off: false };
}

// The pack's minecraft/ folder as this run sees it: the working tree with the pinned files swapped in (and pinned
// deletions put back). list(dir) gives every file under dir (posix, relative to minecraft/); read(rel) its text.
function packView(packMinecraft, pinned = new Map()) {
  return {
    list(dir) {
      const out = new Set(walkFiles(path.join(packMinecraft, dir), packMinecraft, []));
      for (const rel of pinned.keys()) if (rel.startsWith(`${dir}/`)) out.add(rel);
      return [...out].sort();
    },
    read(rel) {
      return pinned.has(rel) ? pinned.get(rel).toString('utf8') : fs.readFileSync(path.join(packMinecraft, rel), 'utf8');
    },
  };
}

// ---------------------------------------------------------------- preparing the server folder

function copyTree(from, to, skip, stats) {
  fs.mkdirSync(to, { recursive: true });
  for (const entry of fs.readdirSync(from, { withFileTypes: true })) {
    const src = path.join(from, entry.name);
    const dst = path.join(to, entry.name);
    if (skip(src)) {
      stats.skipped.push(src);
      continue;
    }
    if (entry.isDirectory()) copyTree(src, dst, skip, stats);
    else if (entry.isFile()) {
      fs.copyFileSync(src, dst);
      stats.files++;
    }
  }
}

function syncMods(opts, selection) {
  const dir = path.join(serverDir(opts), 'mods');
  fs.mkdirSync(dir, { recursive: true });
  const wanted = new Map(selection.decisions.filter((d) => d.kept).map((d) => [d.meta.file, d.meta.path]));
  for (const extra of opts.extraMods || (opts.extraMod ? [opts.extraMod] : [])) {
    const name = path.basename(extra);
    if (wanted.has(name)) throw new Error(`--extra-mod ${name}: the pack's mods already hold a jar of that name`);
    wanted.set(name, extra);
  }
  let copied = 0;
  let removed = 0;
  for (const f of fs.readdirSync(dir)) {
    if (!wanted.has(f)) {
      removeInScratch(opts, path.join(dir, f));
      removed++;
    }
  }
  for (const [name, src] of wanted) {
    const dst = path.join(dir, name);
    const s = fs.statSync(src);
    if (fs.existsSync(dst)) {
      const d = fs.statSync(dst);
      if (d.size === s.size && Math.abs(d.mtimeMs - s.mtimeMs) < 2000) continue;
    }
    fs.copyFileSync(src, dst);
    fs.utimesSync(dst, s.atime, s.mtime);
    copied++;
  }
  return { kept: wanted.size, copied, removed };
}

// The port a run's server listens on (B-144): its slot's own (headless-slots.js SLOT_PORTS), which no other run of
// this tool can hold while the slot is held, so two runs side by side never pick the same one. freePort picks a port
// and lets it go before the server binds it, a minute later; it stays only as the fallback when something else holds
// the slot's port (said in the output), and for a run with no slot.
async function runPort(opts, state = portState) {
  const fixed = opts.slot ? slots.SLOT_PORTS[opts.slot.slot] : null;
  if (fixed) {
    const s = await state(fixed);
    if (s === 'free') return fixed;
    console.log(`note: slot ${opts.slot.slot}'s port ${fixed} is taken (${s}); using a free port the system picks`);
  }
  return freePort();
}

function freePort() {
  return new Promise((resolve, reject) => {
    const s = net.createServer();
    s.on('error', reject);
    s.listen(0, '127.0.0.1', () => {
      const { port } = s.address();
      s.close(() => resolve(port));
    });
  });
}

// ---------------------------------------------------------------- overlay, commands, collecting, client check

// server.properties for the scratch server. The seed is a text or an integer; level-type stays the default.
function serverProperties(opts, port) {
  return [
    'server-ip=127.0.0.1',
    `server-port=${port}`,
    'level-name=world',
    `level-seed=${opts.seed !== undefined ? opts.seed : 'faetouched-headless'}`,
    `level-type=${opts.flat ? 'minecraft\\:flat' : 'minecraft\\:normal'}`,
    'max-tick-time=-1',
    'view-distance=2',
    'simulation-distance=2',
    'enable-rcon=false',
    'enable-query=false',
    'white-list=true',
    'motd=Faetouched headless test',
  ];
}

// Sets the one `key = value` line of a TOML text. Exactly one match or an error; line endings, indentation and a
// trailing "# comment" stay. A string value is quoted, a number or boolean is written as it is.
function editTomlLine(text, key, value) {
  if (!/^[A-Za-z0-9_.-]+$/.test(key)) throw new Error(`config edit: odd key ${JSON.stringify(key)}`);
  if (!['string', 'number', 'boolean'].includes(typeof value) || (typeof value === 'number' && !Number.isFinite(value))) throw new Error(`config edit of ${key}: the value must be a string, a finite number or a boolean`);
  const lines = text.split('\n');
  const re = new RegExp(`^(\\s*${key.replace(/[.]/g, '\\.')}\\s*=\\s*)(.*?)(\\s+#.*)?$`);
  const hits = [];
  lines.forEach((l, i) => {
    const cr = l.endsWith('\r');
    if (re.test(cr ? l.slice(0, -1) : l)) hits.push(i);
  });
  if (hits.length !== 1) throw new Error(`config edit of ${key}: expected exactly one "${key} = ..." line, found ${hits.length}`);
  const i = hits[0];
  const cr = lines[i].endsWith('\r');
  const m = re.exec(cr ? lines[i].slice(0, -1) : lines[i]);
  lines[i] = m[1] + (typeof value === 'string' ? JSON.stringify(value) : String(value)) + (m[3] || '') + (cr ? '\r' : '');
  return lines.join('\n');
}

// Reads <overlay>/config-edits.json: a list of { file, key, value }. File paths are relative to the server folder
// and must name a .toml inside it.
function readConfigEdits(overlay) {
  const file = path.join(overlay, 'config-edits.json');
  if (!fs.existsSync(file)) return [];
  let list;
  try {
    list = JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch (e) {
    throw new Error(`${file} does not parse: ${e.message}`);
  }
  if (!Array.isArray(list)) throw new Error(`${file} must be a list of {file, key, value}`);
  list.forEach((e, i) => {
    if (!e || typeof e.file !== 'string' || typeof e.key !== 'string' || !('value' in e)) throw new Error(`${file}: entry ${i} needs file, key and value`);
    if (!/\.toml$/i.test(e.file) || path.isAbsolute(e.file) || e.file.split(/[\\/]/).includes('..')) throw new Error(`${file}: entry ${i}: "${e.file}" must be a relative path to a .toml file`);
  });
  return list;
}

// Files an overlay may not carry: they would accept terms or change how the tool starts the server.
const OVERLAY_REFUSED = [/^eula\.txt$/i, /^server\.properties$/i, /^mods(\/|$)/i];

// Copies the overlay tree over the server folder, then applies its config edits to the copies there.
function applyOverlay(opts, serverDir, overlay) {
  if (!fs.existsSync(overlay) || !fs.statSync(overlay).isDirectory()) throw new Error(`--overlay ${overlay} is not a folder`);
  if (isInside(overlay, opts.scratch) || isInside(opts.scratch, overlay)) throw new Error(`--overlay ${overlay} overlaps the scratch folder`);
  const files = walkFiles(overlay, overlay, []).filter((f) => f !== 'config-edits.json');
  for (const f of files) {
    if (OVERLAY_REFUSED.some((re) => re.test(f))) throw new Error(`the overlay holds ${f}: an overlay may not carry eula.txt, server.properties or mods/`);
  }
  const edits = readConfigEdits(overlay);
  const stats = { files: 0, skipped: [] };
  copyTree(overlay, serverDir, (p) => path.resolve(p) === path.resolve(overlay, 'config-edits.json'), stats);
  for (const e of edits) {
    const target = path.resolve(serverDir, e.file);
    if (!isInside(target, serverDir)) throw new Error(`config edit: ${e.file} is outside the server folder`);
    if (!fs.existsSync(target)) throw new Error(`config edit: ${e.file} is not in the scratch server (the pack has no such file)`);
    fs.writeFileSync(target, editTomlLine(fs.readFileSync(target, 'utf8'), e.key, e.value));
  }
  return { files: stats.files, edits: edits.length };
}

// ---- console commands

// Reads the --commands file: [{ cmd, waitFor, timeoutMin?, failOn? }]. Regexes are compiled here so a bad one stops the run early.
function parseCommands(text) {
  let list;
  try {
    list = JSON.parse(text);
  } catch (e) {
    throw new Error(`the commands file does not parse: ${e.message}`);
  }
  if (!Array.isArray(list) || !list.length) throw new Error('the commands file must be a non-empty list of {cmd, waitFor}');
  return list.map((c, i) => {
    if (!c || typeof c.cmd !== 'string' || !c.cmd.trim() || /[\r\n]/.test(c.cmd)) throw new Error(`command ${i + 1}: cmd must be one line of text`);
    if (typeof c.waitFor !== 'string' || !c.waitFor) throw new Error(`command ${i + 1}: waitFor must be a regex as text`);
    const timeoutMin = c.timeoutMin === undefined ? 20 : Number(c.timeoutMin);
    if (!(timeoutMin > 0)) throw new Error(`command ${i + 1}: timeoutMin must be above 0`);
    const regex = (name, v) => {
      try {
        return new RegExp(v);
      } catch (e) {
        throw new Error(`command ${i + 1}: ${name} is not a valid regex: ${e.message}`);
      }
    };
    // B-197: "(ok|FAIL)" as a waitFor took a failed row for a finished one, and the run passed
    if (/FAIL/.test(c.waitFor) && !/FAIL/.test(c.failOn || '')) throw new Error(`command ${i + 1}: waitFor names FAIL, so a failed row would count as finished: wait for the ok line, and put the FAIL line in failOn`);
    return { cmd: c.cmd.trim().replace(/^\//, ''), waitFor: regex('waitFor', c.waitFor), failOn: c.failOn ? regex('failOn', c.failOn) : null, timeoutMin };
  });
}

// A test row's line that says it failed: "[stint-test] live-remains FAIL 0 remains lie ...", "[lode-test] rod x FAIL: ...".
const ROW_FAILED = /\[[\w-]+-test\] [^:]*\bFAIL\b/;

// Runs the commands one at a time. `send(text)` writes to the server; `feed(line)` is called for each console
// line after the first command was sent; `onFinish({ ok, reason, results })` is called once. `timers` is
// injectable for tests.
function createCommandRunner(commands, send, onFinish, timers = { setTimeout, clearTimeout }, now = Date.now) {
  const results = [];
  let index = -1;
  let timer = null;
  let sentAt = 0;
  let finished = false;
  const finish = (ok, reason) => {
    if (finished) return;
    finished = true;
    timers.clearTimeout(timer);
    onFinish({ ok, reason, results });
  };
  const next = () => {
    index++;
    if (index >= commands.length) return finish(true, 'all commands finished');
    const c = commands[index];
    sentAt = now();
    console.log(`command ${index + 1} of ${commands.length}: ${c.cmd}`);
    send(c.cmd);
    timer = timers.setTimeout(() => {
      results.push({ cmd: c.cmd, status: 'timeout', seconds: (now() - sentAt) / 1000, line: '' });
      finish(false, `"${c.cmd}" printed nothing matching ${c.waitFor} within ${c.timeoutMin} minutes`);
    }, c.timeoutMin * 60000);
  };
  return {
    start: next,
    feed(line) {
      if (finished || index < 0) return;
      const c = commands[index];
      const seconds = (now() - sentAt) / 1000;
      if ((c.failOn && c.failOn.test(line)) || ROW_FAILED.test(line)) {
        timers.clearTimeout(timer);
        results.push({ cmd: c.cmd, status: 'failed', seconds, line: line.slice(0, 300) });
        return finish(false, `"${c.cmd}" failed: ${line.slice(0, 200)}`);
      }
      if (c.waitFor.test(line)) {
        timers.clearTimeout(timer);
        results.push({ cmd: c.cmd, status: 'done', seconds, line: line.slice(0, 300) });
        next();
      }
    },
    abort(reason) {
      finish(false, reason);
    },
    get finished() {
      return finished;
    },
    results,
  };
}

// ---- collecting what the commands wrote

// Every file under <server>/local (not the probe's folder) with its modified time.
function snapshotLocal(serverDir) {
  const local = path.join(serverDir, 'local');
  const out = new Map();
  for (const f of walkFiles(local, local, [])) {
    if (f.startsWith('headless/')) continue;
    out.set(f, fs.statSync(path.join(local, f)).mtimeMs);
  }
  return out;
}

// Copies local/visualizer/biome-*.json flat, and every other file that is new or changed since `before`, into dest
// (keeping its path under local/). Returns the relative names copied.
function collectLocal(serverDir, dest, before) {
  const local = path.join(serverDir, 'local');
  const after = snapshotLocal(serverDir);
  fs.mkdirSync(dest, { recursive: true });
  const copied = [];
  for (const [f, mtime] of after) {
    const biome = /^visualizer\/(biome-[^/]*\.json)$/.exec(f);
    const changed = !before.has(f) || before.get(f) !== mtime;
    if (!biome && !changed) continue;
    const to = path.join(dest, biome ? biome[1] : f);
    fs.mkdirSync(path.dirname(to), { recursive: true });
    fs.copyFileSync(path.join(local, f), to);
    copied.push(biome ? biome[1] : f);
  }
  return copied.sort();
}

// ---- a running client

// Command lines that only the game's client has.
const CLIENT_MARKERS = /neoforgeclient|forgeclient|--assetindex|fml\.startup\.client/;
// Command lines that are positively Gradle: a build's wrapper, its daemon, a test or compile worker. A build in
// suite/ or in a task worktree names the instance folder in its command line, and B-095 saw two refused as "a client
// of this pack" (2026-12-01): the wrapper, `java ... -jar <instance>\.claude\worktrees\B-095\suite\gradle\wrapper\
// gradle-wrapper.jar --no-daemon ... build`, and a test worker, `java -Dorg.gradle.internal.worker.tmpdir=<instance>\
// .claude\worktrees\B-095\suite\heddle\build\tmp\test\work @...gradle-worker-classpath...txt ...
// worker.org.gradle.process.internal.worker.GradleWorkerMain 'Gradle Test Executor 1'`.
const GRADLE_MARKERS = /gradle-wrapper\.jar|org\.gradle\.wrapper\.gradlewrappermain|org\.gradle\.launcher\.daemon\.bootstrap\.gradledaemon|worker\.org\.gradle\.process\.internal\.worker\.gradleworkermain/;

// Which of these processes ({ pid, name, cmd }) look like a Minecraft client of this pack: the command line carries
// the client markers (--assetIndex, a neoforgeclient launch target), or names the instance folder and is not
// positively Gradle.
function findClientProcesses(processes, instancePaths) {
  const norm = (s) => String(s || '').replace(/\\/g, '/').toLowerCase();
  const folders = instancePaths.map(norm).filter(Boolean);
  return processes.filter((p) => {
    const cmd = norm(p.cmd);
    if (!/java/i.test(p.name || 'java')) return false;
    if (CLIENT_MARKERS.test(cmd)) return true;
    // Positively Gradle, and no client marker: never the game, whatever folder it names.
    if (GRADLE_MARKERS.test(cmd)) return false;
    // Nor is a program started from a task worktree under the instance (another session's plain test runner, 2026-12-22):
    // the game's own command line never names one.
    if (/\/\.(claude\/worktrees|tasks)\//.test(cmd)) return false;
    return folders.some((f) => cmd.includes(f));
  });
}

// Java processes with their command lines. On Windows through PowerShell's Get-CimInstance (tasklist can't show them).
function listJavaProcesses() {
  if (process.platform === 'win32') {
    const script = slots.PS_UTF8 + "Get-CimInstance Win32_Process -Filter \"Name='java.exe' OR Name='javaw.exe'\" | Select-Object ProcessId,Name,CommandLine | ConvertTo-Json -Compress";
    const r = spawnSync('powershell', ['-NoProfile', '-NonInteractive', '-Command', script], { encoding: 'utf8', maxBuffer: 1 << 26 });
    if (r.status !== 0) throw new Error(`Get-CimInstance failed (exit ${r.status}): ${(r.stderr || '').trim().slice(0, 200)}`);
    const text = (r.stdout || '').trim();
    if (!text) return [];
    const j = JSON.parse(text);
    return (Array.isArray(j) ? j : [j]).map((p) => ({ pid: p.ProcessId, name: p.Name, cmd: p.CommandLine || '' }));
  }
  const r = spawnSync('ps', ['-axo', 'pid=,args='], { encoding: 'utf8', maxBuffer: 1 << 26 });
  if (r.status !== 0) throw new Error(`ps failed (exit ${r.status})`);
  return r.stdout.split('\n').filter((l) => /java/.test(l)).map((l) => {
    const m = /^\s*(\d+)\s+(.*)$/.exec(l);
    return { pid: Number(m[1]), name: 'java', cmd: m[2] };
  });
}

function checkNoClient(opts, deps = {}) {
  if (opts.allowClient || process.env[game.BESIDE_ENV]) return;
  let procs;
  try {
    procs = (deps.processes || slots.listProcesses)();
  } catch (e) {
    throw new Error(`could not check whether a Minecraft client is running (${e.message}); close the game and pass --allow-client to skip this check`);
  }
  // The queue's own rule, not findClientProcesses: any Java program that names the pack folder would hold up every session.
  const found = slots.authorsGame(procs, slots.locksNow(opts.scratch));
  if (found.length) {
    game.record(opts.scratch, found); // so that the wait for it costs nothing
    throw Object.assign(new Error(`the author's game is open (pid ${found.map((p) => p.pid).join(', ')}): nothing starts beside it, unless --allow-client is passed`), { clientOpen: true });
  }
}

// The probe: a server script added to the scratch copy only. It asks the
// running server what it holds and writes the answers as JSON files.
const PROBE = `// Written by tools/headless-test.js into the scratch server only. Not pack content.
var HP_DIR = 'local/headless/'
var hpDone = false

function hpSave(name, data) {
  try { JsonIO.write(HP_DIR + name + '.json', data); return true }
  catch (e) { console.error('[headless] could not write ' + name + ': ' + e); return false }
}

function hpRegistry(entry, registries, tags) {
  try {
    var name = String(entry.key().location())
    var ids = []
    entry.value().keySet().forEach(function (k) { ids.push(String(k)) })
    registries[name] = ids
    var names = []
    entry.value().getTagNames().forEach(function (k) { names.push(String(k.location())) })
    if (names.length) tags[name] = names
  } catch (e) { console.error('[headless] registry failed: ' + e) }
}

// KubeJS hides Ingredient.getItems from scripts and offers getStackArray.
function hpStacks(ing) {
  return ing.getStackArray ? ing.getStackArray() : ing.getItems()
}

function hpRecipe(holder, access, ids, problems) {
  var id = 'unknown'
  try {
    id = String(holder.id())
    ids.push(id)
    var recipe = holder.value()
    var ings = recipe.getIngredients()
    for (var i = 0; i < ings.size(); i++) {
      var ing = ings.get(i)
      if (!ing.isEmpty() && hpStacks(ing).length === 0) problems.push({ id: id, problem: 'ingredient ' + (i + 1) + ' matches no item' })
    }
  } catch (e) { problems.push({ id: id, problem: 'could not be inspected: ' + e }) }
}

function hpProbe(server) {
  if (hpDone) return
  hpDone = true
  var ok = true
  var registries = {}
  var tags = {}
  server.registryAccess().registries().forEach(function (entry) { hpRegistry(entry, registries, tags) })
  ok = hpSave('registries', registries) && ok
  ok = hpSave('tags', tags) && ok

  var ids = []
  var problems = []
  var access = server.registryAccess()
  server.getRecipeManager().getRecipes().forEach(function (holder) { hpRecipe(holder, access, ids, problems) })
  ok = hpSave('recipes', { ids: ids, problems: problems }) && ok

  var loot = []
  try {
    var Registries = Java.loadClass('net.minecraft.core.registries.Registries')
    server.reloadableRegistries().getKeys(Registries.LOOT_TABLE).forEach(function (k) { loot.push(String(k)) })
    ok = hpSave('loot_tables', { ids: loot }) && ok
  } catch (e) { console.error('[headless] loot tables failed: ' + e); ok = false }

  hpSave('done', { ok: ok, registries: Object.keys(registries).length, recipes: ids.length, loot_tables: loot.length })
  console.info('[headless] probe done: ' + Object.keys(registries).length + ' registries, ' + ids.length + ' recipes, ' + loot.length + ' loot tables')
}

ServerEvents.loaded(function (event) { hpProbe(event.server) })
ServerEvents.tick(function (event) { if (!hpDone) hpProbe(event.server) })
`;

// --test-world (B-092): the scratch world gets the test world preset's faetouched:testlab dimension through a datapack
// in world/datapacks/ (read when the world is made, which every run does: world/ is made new), so the test world's
// runner treats it as a test world. Returns what it wrote, for the report.
const TEST_PRESET = 'config/paxi/datapacks/faetouched_test_world/data/faetouched/worldgen/world_preset/test_world.json';
const TEST_DIM = 'faetouched:testlab';

// The pack's committed machine files (under minecraft/ldlib2/assets/mbd2/: Create machines, multiblocks and the block
// tests their drawings name, one folder deeper), copied
// into every run but a bare one (B-062): ldlib2/ isn't a pack folder, and without them KubeJS reports an error for the
// gas vent's recipe (found in B-089's runs). Until B-062 only --test-world copied them, and ldlib2/ was not made new,
// so a plain run registered whatever earlier runs and overlays had left there (the vent, and the test machines
// h4_machine and spike_machine). Pinning covers this folder like the pack folders.
const MACHINE_ROOT = 'ldlib2/assets/mbd2';
const MACHINE_FOLDERS = ['create_machine', 'multiblock', 'predicate'].map((f) => `${MACHINE_ROOT}/${f}`);

// The multiblocks behind a gate, by their specs: a checkout with that gate open holds their files, which are not the pack's.
function gatedMultiblocks(opts) {
  const specs = path.join(opts.pack, 'mbd2', 'machines');
  if (!fs.existsSync(specs)) return new Set();
  const all = fs.readdirSync(specs).filter((f) => f.endsWith('.json')).map((f) => JSON.parse(fs.readFileSync(path.join(specs, f), 'utf8')));
  return new Set(all.filter((s) => s.kind === 'multiblock' && s.gate).map((s) => s.name));
}

function copyMachines(opts, server) {
  const gated = gatedMultiblocks(opts);
  for (const folder of MACHINE_FOLDERS) {
    const from = path.join(opts.pack, 'minecraft', ...folder.split('/'));
    if (!fs.existsSync(from)) continue;
    const skip = (p) => !folder.endsWith('/create_machine') && gated.has(path.relative(from, p).split(path.sep)[0].replace(/[.]mb$/, ''));
    fs.cpSync(from, path.join(server, ...folder.split('/')), { recursive: true, filter: (p) => !skip(p) });
  }
}

// The machines the run holds once the pack, the pins and the overlay are in: the file names, for the report. A
// multiblock's block tests are parts of it and aren't listed.
function listMachines(server) {
  return MACHINE_FOLDERS.slice(0, 2).flatMap((folder) => {
    const dir = path.join(server, ...folder.split('/'));
    return fs.existsSync(dir) ? fs.readdirSync(dir).filter((f) => fs.statSync(path.join(dir, f)).isFile()) : [];
  }).sort();
}

function addTestWorld(opts, server) {
  const preset = path.join(server, ...TEST_PRESET.split('/')); // the copied (and pinned) pack's own preset
  if (!fs.existsSync(preset)) throw new Error(`--test-world: the test world preset ${TEST_PRESET} is not in the pack`);
  const dim = JSON.parse(fs.readFileSync(preset, 'utf8').replace(new RegExp('^' + String.fromCharCode(0xFEFF)), '')).dimensions?.[TEST_DIM];
  if (!dim) throw new Error(`--test-world: ${TEST_PRESET} has no ${TEST_DIM} dimension`);
  const pack = path.join(server, 'world', 'datapacks', 'testlab');
  fs.mkdirSync(path.join(pack, 'data', 'faetouched', 'dimension'), { recursive: true });
  fs.writeFileSync(path.join(pack, 'pack.mcmeta'), `${JSON.stringify({ pack: { pack_format: 48, description: `${TEST_DIM} for a headless test world run (tools/headless-test.js --test-world)` } }, null, 2)}\n`);
  fs.writeFileSync(path.join(pack, 'data', 'faetouched', 'dimension', 'testlab.json'), `${JSON.stringify(dim, null, 2)}\n`);
  return { dimension: TEST_DIM };
}

// The tests that were skipped because no player was there: [{ id, why }], from the runner's "[testworld] <id>: skipped - <why>".
// One skipped for a mod or a gate that is missing is no such test.
function skippedForAPlayer(log) {
  return [...log.matchAll(/\[testworld\] (\w+): skipped - ([^\r\n]*)/g)].map((m) => ({ id: m[1], why: m[2].trim() })).filter((s) => /stand-?in|nobody is near/i.test(s.why));
}
function skippedLine(skipped) {
  const why = [...new Set(skipped.map((s) => s.why))];
  return skipped.length ? `NOT TESTED, no player was there: ${skipped.map((s) => s.id).join(', ')} (${why.join('; ')})` : null;
}

// The console command a --test-world run sends: the runner logs "[testworld] run <id> finished: ..." at the end.
function testWorldCommands(ids) {
  return [{ cmd: ids === 'all' ? 'testworld start' : `testworld start ${ids}`, waitFor: /\[testworld\] run \S+ finished/, failOn: null, timeoutMin: 10 }];
}

// --accept-eula: into the slot's server folder and the install's, which is where a run looks for it before taking a
// slot (B-143).
function writeEula(opts, server) {
  const text = '# Written by tools/headless-test.js because it was run with --accept-eula (https://aka.ms/MinecraftEULA)\neula=true\n';
  for (const dir of new Set([server, path.join(opts.scratch, 'server')])) fs.writeFileSync(path.join(dir, 'eula.txt'), text);
}

async function prepare(opts, selection) {
  const server = serverDir(opts);
  for (const f of FRESH) removeInScratch(opts, path.join(server, f));
  const mods = syncMods(opts, selection);
  const source = path.join(opts.pack, 'minecraft');
  const secrets = SECRET_FILES.map((f) => path.join(source, f));
  const stats = { files: 0, skipped: [], folders: [] };
  for (const folder of PACK_FOLDERS) {
    const from = path.join(source, folder);
    if (!fs.existsSync(from)) continue;
    copyTree(from, path.join(server, folder), (p) => secrets.includes(p), stats);
    stats.folders.push(folder);
  }
  copyMachines(opts, server);
  // Committed copies over the working tree's uncommitted changes (before the probe and the overlay).
  for (const [rel, buf] of opts.pins.files) {
    const dst = path.join(server, ...rel.split('/'));
    fs.mkdirSync(path.dirname(dst), { recursive: true });
    fs.writeFileSync(dst, buf);
  }
  fs.mkdirSync(path.join(server, 'kubejs', 'server_scripts'), { recursive: true });
  fs.writeFileSync(path.join(server, 'kubejs', 'server_scripts', PROBE_NAME), PROBE);
  const testWorld = opts.testWorld ? addTestWorld(opts, server) : null;
  // The overlay (a test variant's data, config edits) goes over the copied pack folders, in the scratch server only.
  const overlay = opts.overlay ? applyOverlay(opts, server, opts.overlay) : null;
  const machines = listMachines(server);
  // A hold writes its own server.properties with its own port (25565 or --port) right after: no slot port for it
  // (a review of a262b418: the probe printed a fallback the hold never used).
  const port = opts.command === 'hold' ? null : await runPort(opts);
  if (port !== null) fs.writeFileSync(path.join(server, 'server.properties'), `${serverProperties(opts, port).join('\n')}\n`);
  if (opts.acceptEula) writeEula(opts, server);
  return { mods, copy: stats, port, overlay, testWorld, machines };
}

// ---------------------------------------------------------------- running the server

// The server's Java arguments. -Dfaetouched.slot=<slot> marks it as a slot's server (B-143), so the memory rule can
// tell other NeoForge servers (an older copy of the tool's, in <scratch>/server) from its own.
function serverJavaArgs(opts, versions, server) {
  const marker = `-D${slots.SLOT_MARKER}=${opts.slot ? opts.slot.slot : 'none'}`;
  const minHeap = opts.minMemory !== undefined ? [`-Xms${opts.minMemory}G`] : [];
  return [`-Xmx${opts.memory}G`, ...minHeap, marker, ...(opts.jvmProps || []).map((p) => `-D${p}`), `@${path.relative(server, serverArgsFile(opts, versions)).replace(/\\/g, '/')}`, 'nogui'];
}

function runServer(opts, versions, java, runDir, commands) {
  const besideGame = opts.allowClient || process.env[game.BESIDE_ENV] || process.env[slots.WHOLE_ENV];
  const small = opts.memory + (opts.bare ? slots.BARE_NONHEAP_GB : slots.NONHEAP_GB) <= slots.SMALL_GB;
  const opened = besideGame ? null : slots.gameLook(opts.scratch, { small }); // since the slot was taken: copying a pack takes a while
  if (opened && opened.open) return Promise.reject(Object.assign(new Error('not started beside the author\'s game'), { gameOpened: true }));
  return new Promise((resolve, reject) => {
    const server = serverDir(opts);
    const args = java.args || serverJavaArgs(opts, versions, server); // java.args: tests
    const consoleLog = fs.createWriteStream(path.join(runDir, 'console.log'));
    const started = Date.now();
    const child = spawn(java.exe, args, { cwd: server, stdio: ['pipe', 'pipe', 'pipe'] });
    if (opts.slot && child.pid) opts.slot.update({ serverPid: child.pid }); // the slot stays held while its server runs
    child.stdin.on('error', () => {}); // a command written as the server dies must not crash the tool
    const result = { doneSeconds: null, doneAfter: null, probe: false, stopSent: false, killed: null, exit: null, stopReason: '', commands: null, localBefore: null };
    let runner = null;
    let buffer = '';
    let stopTimer = null;
    let probeTimer = null;
    const probeFile = path.join(server, 'local', 'headless', 'done.json');

    const kill = (why) => {
      if (result.exit !== null || result.killed) return;
      result.killed = why;
      if (process.platform === 'win32') spawnSync('taskkill', ['/PID', String(child.pid), '/T', '/F']);
      else child.kill('SIGKILL');
    };
    const stop = (why) => {
      if (result.stopSent) return;
      result.stopSent = true;
      result.stopReason = why;
      try {
        child.stdin.write('stop\n');
      } catch (e) {
        /* the server already went away */
      }
      stopTimer = setTimeout(() => kill('did not stop within 3 minutes of the stop command'), 180000);
    };
    // After the probe: the console commands, if any, then the stop.
    const afterProbe = () => {
      if (!commands || !commands.length) return stop('the probe finished');
      result.localBefore = snapshotLocal(server);
      console.log(`probe done; running ${commands.length} console command(s)`);
      runner = createCommandRunner(
        commands,
        (text) => child.stdin.write(`${text}\n`),
        (outcome) => {
          result.commands = outcome;
          stop(outcome.ok ? 'the console commands finished' : `a console command failed: ${outcome.reason}`);
        }
      );
      runner.start();
    };
    const overall = setTimeout(() => {
      if (runner && !runner.finished) runner.abort(`the ${opts.timeout} minute limit ran out`);
      kill(`still running after the ${opts.timeout} minute limit`);
    }, opts.timeout * 60000);
    // The author's game opened: what is left of two minutes to end by itself, then it makes room and the run is made again
    // (inSlotAgain). In a whole turn the turn decides, and a run given --allow-client goes on.
    let forGame = null;
    const endWatch = besideGame ? () => {} : game.watch({
      look: () => slots.gameLook(opts.scratch, { small }),
      onOpen: (s) => console.log(`${s.why}. This run has ${game.GRACE_MS / 60000} minutes to end by itself`),
      onOver: () => {
        if (result.exit !== null || result.killed) return;
        forGame = 'stopped for the author\'s game';
        kill(forGame);
      },
    });
    const onExit = () => kill('this tool was interrupted');
    process.on('SIGINT', onExit);
    process.on('SIGTERM', onExit);

    const onData = (chunk) => {
      consoleLog.write(chunk);
      buffer += chunk;
      const lines = buffer.split(/\r?\n/);
      buffer = lines.pop();
      for (const line of lines) {
        const done = /Done \(([\d.]+)s\)! For help/.exec(line);
        if (done && result.doneSeconds === null) {
          result.doneSeconds = Number(done[1]);
          result.doneAfter = (Date.now() - started) / 1000;
          if (opts.bare) {
            // A bare server has no KubeJS, so no probe: its console commands, if any, run once it is up (B-169).
            if (commands && commands.length) {
              console.log(`bare server is up after ${Math.round(result.doneAfter)} s`);
              afterProbe();
            } else {
              console.log(`bare server is up after ${Math.round(result.doneAfter)} s; stopping it`);
              stop('the bare server was up');
            }
            continue;
          }
          console.log(`server is up after ${Math.round(result.doneAfter)} s; waiting for the probe`);
          const deadline = Date.now() + 120000;
          probeTimer = setInterval(() => {
            if (fs.existsSync(probeFile)) {
              result.probe = true;
              clearInterval(probeTimer);
              afterProbe();
            } else if (Date.now() > deadline) {
              clearInterval(probeTimer);
              stop('the probe wrote nothing within 2 minutes');
            }
          }, 1000);
        }
        if (/You need to agree to the EULA/.test(line)) result.eula = true;
        if (runner && !runner.finished) runner.feed(line);
      }
    };
    child.stdout.setEncoding('utf8').on('data', onData);
    child.stderr.setEncoding('utf8').on('data', onData);
    child.on('error', (e) => {
      result.error = e.message;
    });
    child.on('close', (code) => {
      result.exit = code;
      if (runner && !runner.finished) runner.abort('the server exited before the commands finished');
      if (commands && commands.length && !result.commands) result.commands = { ok: false, started: false, reason: opts.bare ? 'the commands never started (the server never came up)' : 'the commands never started (the probe did not finish)', results: [] };
      result.totalSeconds = (Date.now() - started) / 1000;
      clearTimeout(overall);
      clearTimeout(stopTimer);
      clearInterval(probeTimer);
      endWatch();
      process.removeListener('SIGINT', onExit);
      process.removeListener('SIGTERM', onExit);
      consoleLog.end(() => (forGame ? reject(Object.assign(new Error(forGame), { gameOpened: true })) : resolve(result)));
    });
  });
}

// ---------------------------------------------------------------- reading the result

const LOG_LINE = /^\[[^\]]*\] \[([^\]]*?)\/(ERROR|FATAL|WARN)\] \[([^\]]*?)\]: (.*)$/;

// Groups a server log's ERROR and FATAL lines by the logger that wrote them,
// and pulls out the data-loading failures by kind.
function scanLog(text) {
  const out = { errors: 0, warnings: 0, byLogger: {}, recipeErrors: [], dataErrors: [], lootProblems: [], tagErrors: [], modLoading: [], clientClasses: {} };
  for (const line of text.split(/\r?\n/)) {
    const m = LOG_LINE.exec(line);
    if (!m) continue;
    const [, , level, logger, message] = m;
    if (level === 'WARN') {
      out.warnings++;
      if (/loot table .*validation problem|validation problem in .*loot/i.test(message)) out.lootProblems.push(message);
      continue;
    }
    out.errors++;
    const g = out.byLogger[logger] || (out.byLogger[logger] = { count: 0, examples: [] });
    g.count++;
    if (g.examples.length < 3) g.examples.push(message.slice(0, 300));
    let r;
    if ((r = /Parsing error loading recipe (\S+?):?(?:\s|$)/.exec(message))) out.recipeErrors.push({ id: r[1], message });
    else if ((r = /Couldn't parse data file '?([^\s']+)'? from '?([^\s']+)'?/.exec(message))) out.dataErrors.push({ id: r[1], file: r[2], message });
    else if ((r = /Couldn't parse element (ResourceKey\[[^\]]*\]\S*|\S+)/.exec(message))) out.dataErrors.push({ id: r[1], file: '', message });
    else if ((r = /Couldn't load tag (\S+)/.exec(message))) {
      // KubeJS repeats the tag loader's lines under its own name: count a tag once.
      if (!out.tagErrors.includes(r[1])) out.tagErrors.push(r[1]);
    }
    else if (/loot table/i.test(message)) out.lootProblems.push(message);
    if (/Missing or unsupported mandatory dependencies|Mod loading has failed|failed to load correctly/i.test(message)) out.modLoading.push(message.slice(0, 400));
    if ((r = /Attempted to load class (\S+) for invalid dist/.exec(message))) out.clientClasses[r[1]] = (out.clientClasses[r[1]] || 0) + 1;
  }
  return out;
}

// KubeJS's own logs: one line per message, with the level in brackets.
function scanKubeLog(text) {
  const out = { errors: [], warnings: [] };
  for (const line of text.split(/\r?\n/)) {
    const m = /^\[[^\]]*\] \[(ERROR|ERR|WARN)\s*\]\s?(.*)$/.exec(line);
    if (!m) continue;
    (m[1] === 'WARN' ? out.warnings : out.errors).push(m[2].slice(0, 400));
  }
  return out;
}

function namespaceOf(id) {
  return id.replace(/^#/, '').split(':')[0];
}

// The structure templates a template pool's elements name: every string `location` under its `elements`, list
// elements' nested `elements` included. Vanilla's single and legacy elements and YUNG's API's yung_single_element
// (Either<ResourceLocation, StructureTemplate> under that key) all name the piece there; a feature element names a
// placed feature under `feature` instead, which stays a registry ID. Repeats are kept (one per occurrence); a
// location without a namespace is minecraft's. Returns null when the text is not JSON.
function poolLocations(text) {
  let pool;
  try {
    pool = JSON.parse(String(text).replace(BOM_START, ''));
  } catch {
    return null;
  }
  const out = [];
  const walk = (v) => {
    if (Array.isArray(v)) v.forEach(walk);
    else if (v && typeof v === 'object') {
      for (const [k, x] of Object.entries(v)) {
        if (k === 'location' && typeof x === 'string') out.push(x.includes(':') ? x : `minecraft:${x}`);
        else walk(x);
      }
    }
  };
  walk(pool && pool.elements);
  return out;
}

// The scanned files of the pack: its scripts and data under kubejs/ and datapacks/, as the ID check reads them.
function scannedFiles(view) {
  const out = [];
  for (const top of ['kubejs', 'datapacks']) {
    for (const rel of view.list(top)) {
      const dirs = rel.split('/').slice(1, -1);
      if (dirs.some((d) => /^(assets|client_scripts|config|logs|exported)$/.test(d)) || !/\.(js|json)$/.test(rel)) continue;
      out.push(rel);
    }
  }
  return out;
}

// Every quoted "namespace:path" in the pack's scripts and data files, except a template pool element's `location`
// (a structure file, not a registry ID: collectTemplateRefs takes those). A pool file that is not JSON is scanned
// whole, so its strings still count as IDs.
function collectPackIds(view) {
  const found = new Map();
  const add = (id, file) => {
    if (!found.has(id)) found.set(id, new Set());
    found.get(id).add(file);
  };
  for (const rel of scannedFiles(view)) {
    const text = view.read(rel);
    const skip = new Map();
    if (POOL_FILE.test(rel)) for (const loc of poolLocations(text) || []) skip.set(loc, (skip.get(loc) || 0) + 1);
    let m;
    ID_STRING.lastIndex = 0;
    while ((m = ID_STRING.exec(text))) {
      if (skip.get(m[2])) skip.set(m[2], skip.get(m[2]) - 1);
      else add(m[2], rel);
    }
  }
  return found;
}

// The structure templates the pack's template pools name: template ID -> the pool files that name it (B-062).
function collectTemplateRefs(view) {
  const found = new Map();
  for (const rel of scannedFiles(view)) {
    if (!POOL_FILE.test(rel)) continue;
    for (const id of poolLocations(view.read(rel)) || []) {
      if (!found.has(id)) found.set(id, new Set());
      found.get(id).add(rel);
    }
  }
  return found;
}

// The template ID a structure file gives, or null: "data/ns/structure/a/b.nbt" -> "ns:a/b".
function templateIdOf(entry) {
  const m = STRUCTURE_FILE.exec(entry);
  return m ? `${m[1]}:${m[2]}` : null;
}

// The structure templates the pack's own folders hold: kubejs/data/... (KubeJS serves it as a data pack) and
// datapacks/<pack>/data/..., the folders the ID check scans.
function packTemplates(view) {
  const out = new Set();
  for (const top of ['kubejs', 'datapacks']) {
    for (const rel of view.list(top)) {
      const m = /^(?:kubejs|datapacks\/[^/]+)\/(data\/.+)$/.exec(rel);
      const id = m && templateIdOf(m[1]);
      if (id) out.add(id);
    }
  }
  return out;
}

// Sorts each structure template a pool names into: a structure file exists for it (in the pack, a kept jar or
// vanilla's data), its namespace belongs to a mod left out of this run, or missing. `available(id)` says whether a
// file exists. A missing one fails the ID check with the file the game would have read.
function resolveTemplates(refs, available, droppedIds) {
  const out = { resolved: 0, missing: [], dropped: [] };
  for (const [id, files] of refs) {
    const where = [...files].sort();
    const [ns, p] = id.split(':');
    if (available(id)) out.resolved++;
    else if (droppedIds.has(ns)) out.dropped.push({ id, files: where });
    else out.missing.push({ id, files: where, file: `data/${ns}/structure/${p}.nbt` });
  }
  return out;
}

// Vanilla's data (its structure files among it): NeoForge's installer unpacks it into the server's libraries as
// net/minecraft/server/<version>-<mcp>/server-<version>-<mcp>-extra.jar. Null when there is none.
function findVanillaDataJar(serverDir) {
  const base = path.join(serverDir, 'libraries', 'net', 'minecraft', 'server');
  if (!fs.existsSync(base)) return null;
  for (const dir of fs.readdirSync(base).sort().reverse()) {
    const d = path.join(base, dir);
    if (!fs.statSync(d).isDirectory()) continue;
    const f = fs.readdirSync(d).find((n) => /^server-.+-extra\.jar$/.test(n));
    if (f) return path.join(d, f);
  }
  return null;
}

// Whether an ID is a name a mod defines for its own data files, which no registry holds (B-212): headless-test.json's
// modNames lists, under the mod's namespace, the names it knows and the folders below data/<any namespace>/<mod>/ it
// reads. The ID must be one of those names, not a #tag, and every file naming it must lie in one of those folders. A
// misspelt name, a script and a folder the mod never opens are all judged like any other ID.
// Its "rules" are those of its names that are types of Heddle rules, and the files of other mods that take such rules
// (mod -> how their names end): there these names pass too, and no other of its names does. Not where the mod itself is
// left out of the run (`namespaces`: those the server knows): the other mod still reads the file, and nobody the rule.
function isModName(id, files, modNames, namespaces) {
  const ns = namespaceOf(id);
  const mod = modNames[ns];
  if (!mod || id.startsWith('#') || !mod.names.includes(id.slice(ns.length + 1))) return false;
  const rule = Boolean(mod.rules) && namespaces.has(ns) && mod.rules.names.includes(id.slice(ns.length + 1));
  return files.every((f) => inFolderOf(f, ns, mod) || (rule && takesRulesOf(f, mod)));
}

// A data file's place, as `data/<namespace>/<mod>/<folder>/<rest>`; null for any other file.
function dataPlace(file) {
  const dirs = file.split('/');
  const at = dirs[0] === 'kubejs' ? 1 : 2;
  if (dirs[at] !== 'data' || dirs.length < at + 4) return null;
  return { ns: dirs[at + 1], mod: dirs[at + 2], folder: dirs[at + 3], rest: dirs.slice(at + 4).join('/') };
}

const inFolderOf = (file, name, mod) => { const p = dataPlace(file); return Boolean(p) && p.mod === name && mod.folders.includes(p.folder) && p.rest !== ''; };
const takesRulesOf = (file, mod) => { const p = dataPlace(file); return Boolean(p) && Boolean(mod.rules) && (mod.rules.files[p.mod] || []).some((end) => file.endsWith(end)); };

// The parts the pack itself writes for each mod of modNames, a file each, which no registry holds either: mod -> their
// IDs. kubejs/data/faetouched/cantrip/status/gored.json is faetouched:gored.
function packParts(view, modNames = {}) {
  const out = new Map(Object.keys(modNames).map((name) => [name, new Set()]));
  for (const file of scannedFiles(view)) {
    const p = dataPlace(file);
    if (p && out.has(p.mod) && p.rest.endsWith('.json') && inFolderOf(file, p.mod, modNames[p.mod])) out.get(p.mod).add(`${p.ns}:${p.rest.slice(0, -5)}`);
  }
  return out;
}

// The mod whose part an ID is, if it is named only where that mod's names may stand: in its own folders, and where its
// rules do. Undefined for any other. A part of the wrong kind, a spell where a status belongs, is not seen here.
function partOf(id, files, modNames, parts) {
  const it = [...parts].find(([name, ids]) => ids.has(id) && files.every((f) => inFolderOf(f, name, modNames[name]) || takesRulesOf(f, modNames[name])));
  return it && it[0];
}

// Sorts each ID the pack writes into: known to the server, from a mod left
// out of this run, not an ID at all (unknown namespace), or unresolved.
// testWorldOnly: IDs that only a --test-world run defines (the test world's own dimension), passed when this run is
// not one: if they don't resolve they are counted apart, not as unresolved. A --test-world run passes none, so there
// they must resolve like any other ID. (B-092's C1 test names faetouched:testlab in full, as the runner does, and
// every run without --test-world then failed this check; B-094.)
// modNames: the file's modNames. It comes before the left-out mods, so a branch's own jar of such a mod (--drop-mod and
// --extra-mod) has its names counted too. parts: packParts of the same pack; those of a mod that is not in the run go
// with what is left out.
function resolveIds(packIds, known, namespaces, droppedIds, ignore, testWorldOnly = [], modNames = {}, parts = new Map()) {
  const out = { resolved: 0, unresolved: [], dropped: [], notIds: [], ignored: [], testWorldOnly: [], byMod: [] };
  for (const [id, files] of packIds) {
    const bare = id.replace(/^#/, '');
    const ns = namespaceOf(id);
    const where = [...files].sort();
    if (ignore.includes(id) || ignore.includes(bare)) out.ignored.push({ id, files: where });
    else if (id.startsWith('#') ? known.tags.has(bare) : known.ids.has(bare) || known.tags.has(bare)) out.resolved++;
    else if (testWorldOnly.includes(bare)) out.testWorldOnly.push({ id, files: where });
    else if (isModName(id, where, modNames, namespaces) || namespaces.has(partOf(id, where, modNames, parts))) out.byMod.push({ id, files: where });
    else if (droppedIds.has(ns) || partOf(id, where, modNames, parts)) out.dropped.push({ id, files: where });
    else if (!namespaces.has(ns)) out.notIds.push({ id, files: where });
    else out.unresolved.push({ id, files: where });
  }
  return out;
}

// Compares the data files the kept jars and the pack ship with what the
// server says it loaded. `kind` is "recipe" or "loot_table".
function compareData(kind, sources, loaded, readFile) {
  const out = { expected: 0, loaded: loaded.size, missing: [], conditional: [], oldFolder: 0, oldFolderBySource: {} };
  const seen = new Set();
  for (const src of sources) {
    for (const name of src.files) {
      const m = /^data\/([^/]+)\/([^/]+)\/(.+)\.json$/.exec(name);
      if (!m) continue;
      if (m[2] === `${kind}s`) {
        out.oldFolder++;
        out.oldFolderBySource[src.label] = (out.oldFolderBySource[src.label] || 0) + 1;
        continue;
      }
      if (m[2] !== kind) continue;
      const id = `${m[1]}:${m[3]}`;
      if (seen.has(id)) continue;
      seen.add(id);
      out.expected++;
      if (loaded.has(id)) continue;
      let text = '';
      try {
        text = readFile(src, name);
      } catch (e) {
        text = '';
      }
      const entry = { id, source: src.label };
      if (/"(neoforge|fabric|forge|c):(conditions|load_conditions)"|"conditions"\s*:/.test(text)) out.conditional.push(entry);
      else out.missing.push(entry);
    }
  }
  return out;
}

function walkFiles(dir, base, out) {
  if (!fs.existsSync(dir)) return out;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) walkFiles(full, base, out);
    else out.push(path.relative(base, full).replace(/\\/g, '/'));
  }
  return out;
}

// The recipe IDs the pack's scripts name outright: .id('faetouched:...').
// The test world's tests (server_scripts/test_world/tests/) call .id('...') on their own objects, naming tests, not
// recipes (Stint's e.id('stint:session'), T1's faetouched:t_no_floor; B-144, a review of a262b418): not scanned.
const TEST_FILES = 'test_world/tests/';
// Gates (B-144): files under minecraft/local/ that only a run's --overlay puts in the server folder. Scripts that read one
// register their recipes only while it is there: H4, H12, H13 and the showcase the test world's, the factories their own.
// A new gate goes in here, or its recipes count as missing on every plain run.
const GATES = ['local/suite-test.json', 'local/first-factory.json'];
function scriptRecipeIds(view) {
  const ids = new Map();
  // The scripts that read a gate, each with the gates it reads: their recipes exist only behind them.
  ids.gatedFiles = new Map();
  const prefix = 'kubejs/server_scripts/';
  for (const rel of view.list('kubejs/server_scripts')) {
    if (!rel.endsWith('.js')) continue;
    const f = rel.slice(prefix.length);
    if (f.startsWith(TEST_FILES)) continue;
    const text = view.read(rel);
    const gates = GATES.filter((g) => text.includes(g));
    if (gates.length) ids.gatedFiles.set(f, gates);
    const re = /\.id\(\s*(['"`])([a-z0-9_.-]+:[a-z0-9_.\/-]+)\1\s*\)/g;
    let m;
    while ((m = re.exec(text))) ids.set(m[2], f);
  }
  return ids;
}

// The report's lines on the recipe IDs the scripts name: counted, the missing listed, and the gated listed apart
// (B-144). Its own function so a test reads it: a review of ff3eb55a found the gated list placed between the count and
// its else, which then told every gate-open run that no ID could be read.
function namedRecipeLines(r) {
  if (!r.named.size) return ['The scripts build their recipe IDs from parts, so none could be read from the script text.', ''];
  const L = [`Recipe IDs the scripts write out in full with \`.id('...')\`: ${r.named.size}; missing from the server: ${r.namedMissing.length}${r.namedGated.length ? `; behind a gate that is closed in this run, so not loaded and not counted as missing: ${r.namedGated.length}` : ''}.`, '', listOf(r.namedMissing, 40, (m) => `- \`${m.id}\` (${m.file})`), ''];
  if (r.namedGated.length) L.push('Behind a closed gate (not counted):', '', listOf(r.namedGated, 60, (m) => `- \`${m.id}\` (${m.file}, gate ${m.gate})`), '');
  return L;
}

// On a run where its gate stays closed, a script-named recipe missing from a script that reads the gate is gated, not
// missing; with the gate open it must exist like any other. gateOpen(gate) says which. B-144: from at least 2026-12-11 every plain run failed
// "Every pack recipe resolves" on 40 IDs: H12's 15, H13's 2 and the showcase's 18, all gated, and 5 test IDs from
// test_world/tests/ that are no recipes at all.
function splitNamedMissing(missing, gateOpen, gatedFiles) {
  const closed = (m) => (gatedFiles.get(m.file) || []).find((g) => !gateOpen(g));
  return { missing: missing.filter((m) => !closed(m)), gated: missing.filter(closed).map((m) => ({ ...m, gate: closed(m) })) };
}

// The pack's recipes that the game's export has and this server hasn't, split the same way: the author's game may have run
// with a gate open when it wrote the export (the factories', 2027-01-01: every plain run failed on their three recipes).
function splitExportMissing(baseline, named, gateOpen) {
  const pack = baseline ? baseline.missing.filter((id) => id.startsWith('faetouched:')) : [];
  return splitNamedMissing(pack.map((id) => ({ id, file: named.get(id) })), gateOpen, named.gatedFiles);
}

// The game's own export of recipes (zz_dump_visualizer.js), as a baseline.
function findBaseline(opts) {
  const candidates = opts.baseline ? [path.resolve(opts.baseline)] : [path.join(opts.pack, 'minecraft', 'local', 'visualizer'), path.resolve(opts.mods, '..', 'local', 'visualizer')];
  const dir = candidates.find((c) => fs.existsSync(path.join(c, 'recipes')));
  if (!dir) return null;
  const ids = [];
  for (const f of fs.readdirSync(path.join(dir, 'recipes'))) {
    if (f.endsWith('.json')) ids.push(...Object.keys(JSON.parse(fs.readFileSync(path.join(dir, 'recipes', f), 'utf8'))));
  }
  const meta = readJson(path.join(dir, 'meta.json'));
  return { dir, ids, exportedAt: meta && meta.exported_at };
}

function compareBaseline(baseline, loaded) {
  if (!baseline) return null;
  const known = new Set(baseline.ids);
  return {
    dir: baseline.dir,
    exportedAt: baseline.exportedAt,
    total: baseline.ids.length,
    pack: baseline.ids.filter((id) => id.startsWith('faetouched:')).length,
    missing: baseline.ids.filter((id) => !loaded.has(id)),
    extra: [...loaded].filter((id) => !known.has(id)),
  };
}

function readJson(file) {
  return fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')) : null;
}

function analyse(opts, selection, run) {
  const server = serverDir(opts);
  const view = packView(path.join(opts.pack, 'minecraft'), opts.pins ? opts.pins.files : new Map());
  const a = { checks: [] };
  const check = (name, status, summary) => a.checks.push({ name, status, summary });
  const read = (f) => (fs.existsSync(f) ? fs.readFileSync(f, 'utf8') : '');

  // 1. Did it start and stop?
  const crashDir = path.join(server, 'crash-reports');
  a.crashes = fs.existsSync(crashDir) ? fs.readdirSync(crashDir) : [];
  const said = readServerLog(server);
  a.log = scanLog(said);
  a.skipped = opts.testWorld ? skippedLine(skippedForAPlayer(said)) : null;
  if (run.doneSeconds === null) check('The server starts', 'fail', run.eula ? 'it stopped at the EULA: run with --accept-eula' : `it never reported "Done" (${run.killed || `exit code ${run.exit}`})`);
  else check('The server starts', 'pass', `"Done" after ${Math.round(run.doneAfter)} s (${run.doneSeconds} s of that making the world)`);
  if (a.crashes.length) check('No crash report', 'fail', `${a.crashes.length} written: ${a.crashes.join(', ')}`);
  else check('No crash report', 'pass', 'none written');
  if (run.killed) check('The server stops cleanly', 'fail', `it was killed: ${run.killed}`);
  else if (run.doneSeconds !== null) check('The server stops cleanly', run.exit === 0 ? 'pass' : 'fail', `exit code ${run.exit} after the stop command`);
  if (a.log.modLoading.length) check('Mods load on a server', 'fail', `${a.log.modLoading.length} mod loading errors`);
  else if (run.doneSeconds !== null) check('Mods load on a server', 'pass', `${selection.decisions.filter((d) => d.kept).length} jars loaded with no mod loading error`);
  const clientClasses = Object.keys(a.log.clientClasses);
  if (clientClasses.length) check('No client code is touched', 'warn', `${clientClasses.length} client classes were asked for on the server (NeoForge refused them and the server went on)`);
  else if (run.doneSeconds !== null) check('No client code is touched', 'pass', 'no client class was asked for');
  if (run.commands) {
    const r = run.commands.results;
    check('The console commands run', run.commands.ok ? 'pass' : 'fail', run.commands.ok ? `${r.length} commands finished, in ${r.map((c) => `${Math.round(c.seconds)} s`).join(', ')}` : run.commands.reason);
  }

  // 2. KubeJS.
  a.kube = {};
  const kubeLogs = path.join(server, 'logs', 'kubejs');
  for (const name of ['startup', 'server']) a.kube[name] = scanKubeLog(read(path.join(kubeLogs, `${name}.log`)));
  a.kubeLogsFound = fs.existsSync(kubeLogs) ? fs.readdirSync(kubeLogs) : [];
  const probeNoise = (l) => /\[headless\]/.test(l);
  const kubeErrors = [...a.kube.startup.errors, ...a.kube.server.errors].filter((l) => !probeNoise(l));
  const kubeWarnings = a.kube.startup.warnings.length + a.kube.server.warnings.length;
  if (!a.kubeLogsFound.length) check('KubeJS loads without errors', 'fail', 'KubeJS wrote no logs: it did not run');
  else check('KubeJS loads without errors', kubeErrors.length ? 'fail' : 'pass', `${kubeErrors.length} errors and ${kubeWarnings} warnings in its startup and server logs`);
  a.kubeErrors = kubeErrors;

  // 3. What the probe saw.
  const probeDir = path.join(server, 'local', 'headless');
  a.probe = readJson(path.join(probeDir, 'done.json'));
  const registries = readJson(path.join(probeDir, 'registries.json'));
  const tags = readJson(path.join(probeDir, 'tags.json'));
  const recipes = readJson(path.join(probeDir, 'recipes.json'));
  const loot = readJson(path.join(probeDir, 'loot_tables.json'));
  if (!a.probe || !registries || !recipes) {
    check('The probe reports', 'fail', 'the probe script wrote no results, so recipes, IDs and loot tables could not be checked');
    return a;
  }
  check('The probe reports', a.probe.ok ? 'pass' : 'fail', `${a.probe.registries} registries, ${a.probe.recipes} recipes, ${a.probe.loot_tables} loot tables`);

  const kept = selection.decisions.filter((d) => d.kept);
  const buffers = new Map();
  const readFile = (src, name) => {
    if (src.view) return src.view.read(`kubejs/${name}`);
    if (!buffers.has(src.path)) {
      const buf = fs.readFileSync(src.path);
      buffers.clear();
      buffers.set(src.path, { buf, entries: jar.readEntries(buf) });
    }
    const z = buffers.get(src.path);
    return String(jar.readEntry(z.buf, z.entries.find((e) => e.name === name)));
  };
  const packSource = { label: 'pack: kubejs/data', view, files: view.list('kubejs/data').map((rel) => rel.slice('kubejs/'.length)) };
  const sources = [packSource, ...kept.map((d) => ({ label: d.meta.file, path: d.meta.path, files: d.meta.dataFiles }))];

  // 4. Recipes.
  const recipeIds = new Set(recipes.ids);
  a.recipes = compareData('recipe', sources, recipeIds, readFile);
  a.recipes.total = recipes.ids.length;
  a.recipes.pack = recipes.ids.filter((id) => id.startsWith('faetouched:')).length;
  a.recipes.kubejs = recipes.ids.filter((id) => id.startsWith('kubejs:')).length;
  a.recipes.named = scriptRecipeIds(view);
  const gateOpen = (gate) => fs.existsSync(path.join(serverDir(opts), ...gate.split('/')));
  const named = splitNamedMissing([...a.recipes.named].filter(([id]) => !recipeIds.has(id)).map(([id, file]) => ({ id, file })), gateOpen, a.recipes.named.gatedFiles);
  a.recipes.namedMissing = named.missing;
  a.recipes.namedGated = named.gated;
  a.recipes.baseline = compareBaseline(findBaseline(opts), recipeIds);
  const base = a.recipes.baseline;
  a.recipes.exportMissing = splitExportMissing(base, a.recipes.named, gateOpen);
  const baseMissingPack = a.recipes.exportMissing.missing;
  const baseGated = a.recipes.exportMissing.gated.length;
  a.recipes.problems = recipes.problems || [];
  a.recipes.packProblems = a.recipes.problems.filter((p) => /^(faetouched|kubejs):/.test(p.id));
  a.recipes.logErrors = a.log.recipeErrors;
  a.recipes.packLogErrors = a.log.recipeErrors.filter((e) => /^(faetouched|kubejs):/.test(e.id));
  const packRecipeFails = (a.recipes.pack ? 0 : 1) + baseMissingPack.length + a.recipes.namedMissing.length + a.recipes.packProblems.length + a.recipes.packLogErrors.length + a.recipes.missing.filter((m) => m.source.startsWith('pack:')).length;
  check(
    'Every pack recipe resolves',
    packRecipeFails ? 'fail' : 'pass',
    `${a.recipes.pack} faetouched: recipes loaded; ${base ? `of the ${base.pack} in the game's last export, ${baseMissingPack.length} are missing${baseGated ? ` and ${baseGated} are behind a closed gate` : ''}` : 'no export of the game to compare with'}; of the ${a.recipes.named.size} IDs the scripts write out in full, ${a.recipes.namedMissing.length} are missing${a.recipes.namedGated.length ? ` and ${a.recipes.namedGated.length} are behind a gate closed in this run (${[...new Set(a.recipes.namedGated.map((m) => m.gate))].join(', ')})` : ''}; ${a.recipes.packProblems.length} have an ingredient that matches nothing; ${a.recipes.packLogErrors.length} failed to parse`
  );
  const modRecipeIssues = a.recipes.logErrors.length - a.recipes.packLogErrors.length;
  check(
    "Mods' recipes load",
    modRecipeIssues ? 'warn' : 'pass',
    `${a.recipes.total} recipes loaded; ${modRecipeIssues} of other mods failed to parse; ${a.recipes.missing.length} recipe files in the jars are not loaded and have no condition (removed by a script, or failed); ${a.recipes.problems.length - a.recipes.packProblems.length} have an ingredient that matches nothing`
  );

  // 5. IDs.
  const known = { ids: new Set(), tags: new Set() };
  const namespaces = new Set();
  for (const ids of Object.values(registries)) for (const id of ids) known.ids.add(id), namespaces.add(namespaceOf(id));
  for (const ids of Object.values(tags || {})) for (const id of ids) known.tags.add(id);
  for (const id of recipes.ids) known.ids.add(id);
  for (const id of (loot && loot.ids) || []) known.ids.add(id);
  for (const name of Object.keys(registries)) known.ids.add(name);
  const droppedIds = new Set(selection.decisions.filter((d) => !d.kept).flatMap((d) => d.meta.ids));
  for (const d of kept) for (const id of d.meta.ids) namespaces.add(id);
  const ignore = selection.overrides.ignoreIds ? Object.keys(selection.overrides.ignoreIds) : [];
  a.ids = resolveIds(collectPackIds(view), known, namespaces, droppedIds, ignore, opts.testWorld ? [] : [TEST_DIM], selection.overrides.modNames, packParts(view, selection.overrides.modNames));
  a.ids.registries = Object.keys(registries).length;
  a.ids.known = known.ids.size;
  a.ids.tags = known.tags.size;
  // The pieces the pack's template pools name are structure files, looked up in the pack, the kept jars and, only
  // for what those don't hold, vanilla's data jar (B-062).
  const templates = new Set([...packTemplates(view), ...kept.flatMap((d) => (d.meta.structureFiles || []).map(templateIdOf))]);
  let vanilla = null;
  const available = (id) => {
    if (templates.has(id)) return true;
    if (vanilla === null) {
      const f = findVanillaDataJar(server);
      vanilla = new Set(f ? jar.readEntries(fs.readFileSync(f)).map((e) => templateIdOf(e.name)).filter(Boolean) : []);
      a.vanillaDataJar = f;
    }
    return vanilla.has(id);
  };
  a.ids.templates = resolveTemplates(collectTemplateRefs(view), available, droppedIds);
  const t = a.ids.templates;
  const notResolved = a.ids.unresolved.length + t.missing.length;
  const dropped = a.ids.dropped.length + t.dropped.length;
  check(
    'Every ID the pack writes resolves',
    notResolved ? 'fail' : dropped ? 'warn' : 'pass',
    `${a.ids.resolved} resolve, and ${t.resolved} pieces the template pools name are found as structure files; ${a.ids.unresolved.length} IDs do not resolve and ${t.missing.length} pieces have no structure file; ${dropped} belong to mods left out of this run; ${a.ids.ignored.length} are on the ignore list${a.ids.byMod.length ? `; ${a.ids.byMod.length} are names a mod defines for data files, or parts the pack writes for it` : ''}${a.ids.testWorldOnly.length ? `; ${a.ids.testWorldOnly.length} exist only in a --test-world run (${a.ids.testWorldOnly.map((x) => x.id).join(', ')})` : ''}`
  );

  // 6. Loot tables.
  if (!loot) check('Loot tables load', 'fail', 'the probe could not list them');
  else {
    a.loot = compareData('loot_table', sources, new Set(loot.ids), readFile);
    a.loot.logProblems = [...a.log.lootProblems, ...a.log.dataErrors.filter((e) => /loot_table/.test(`${e.file} ${e.message}`)).map((e) => e.message)];
    const bad = a.loot.missing.length + a.loot.logProblems.length;
    const packBad = a.loot.missing.filter((m) => m.source.startsWith('pack:')).length;
    check(
      'Loot tables load',
      packBad ? 'fail' : bad ? 'warn' : 'pass',
      `${a.loot.loaded} loaded; of ${a.loot.expected} files in the jars and the pack, ${a.loot.missing.length} are not loaded (${a.loot.conditional.length} more are switched off by a condition); ${a.loot.logProblems.length} problems in the log`
    );
  }

  // 7. The rest of the log.
  const other = a.log.errors;
  check('The server log', other ? 'warn' : 'pass', `${other} ERROR lines and ${a.log.warnings} WARN lines in its log`);
  return a;
}

// ---------------------------------------------------------------- the report

function listOf(items, max, format) {
  const lines = items.slice(0, max).map(format);
  if (items.length > max) lines.push(`- ... and ${items.length - max} more`);
  return lines.length ? lines.join('\n') : '- none';
}

function countBy(items, key) {
  const counts = {};
  for (const i of items) counts[key(i)] = (counts[key(i)] || 0) + 1;
  return Object.entries(counts).sort((x, y) => y[1] - x[1]);
}

function buildReport(opts, ctx) {
  const { versions, java, selection, prep, run, a, stamp } = ctx;
  const dropped = selection.decisions.filter((d) => !d.kept);
  const mark = { pass: 'pass', fail: '**FAIL**', warn: 'look' };
  const failed = a.checks.filter((c) => c.status === 'fail').length;
  const L = [];
  L.push(`Result: ${failed ? `**${failed} of ${a.checks.length} checks failed**` : `all ${a.checks.length} checks passed`}${a.checks.some((c) => c.status === 'warn') ? ' (some are worth a look)' : ''}.`, '');
  if (a.skipped) L.push(`**${a.skipped}.**`, '');
  L.push('| Check | Result | What was seen |', '|---|---|---|');
  for (const c of a.checks) L.push(`| ${c.name} | ${mark[c.status]} | ${c.summary} |`);
  L.push('', '## The run', '');
  L.push(`- When: ${stamp} (UTC). Minecraft ${versions.minecraft}, NeoForge ${versions.neoforge}, Java ${java.major} (\`${java.exe}\`), ${opts.memory} GB heap${opts.minMemory !== undefined ? ` (starting at ${opts.minMemory} GB, -Xms)` : ''}, ${opts.flat ? 'flat' : 'normal'} world.`);
  L.push(`- Pack content from \`${opts.pack}\` (${prep.copy.files} files of ${prep.copy.folders.join(', ')}); jars from \`${opts.mods}\`.`);
  L.push(`- Server folder: \`${serverDir(opts)}\`, port ${prep.port} on 127.0.0.1 only. The world, logs and copied configs there are made new each run.`);
  L.push(`- Mods: ${selection.decisions.length} jars, ${prep.mods.kept} given to the server, ${dropped.length} left out (drop list: \`${opts.tier}\`).`);
  if (opts.jvmProps && opts.jvmProps.length) L.push(`- Java system properties: ${opts.jvmProps.map((p) => `\`-D${p}\``).join(', ')}.`);
  L.push(`- Time: ${Math.round(run.totalSeconds)} s in all${run.doneAfter ? `, ${Math.round(run.doneAfter)} s until the server was up` : ''}. Stopped because ${run.killed || run.stopReason || `the server exited by itself (code ${run.exit})`}.`);
  const pins = opts.pins || { off: true, list: [], kept: [], added: [] };
  if (pins.off) L.push('- Pinning: off (`--working-tree`): the pack folders were copied as they are on disk, uncommitted changes included.');
  else {
    const name = (p) => `\`${p.rel}\`${p.status === 'D' ? ' (deleted on disk, put back)' : ''}`;
    L.push(`- Pinned to HEAD (uncommitted changes left out): ${pins.list.length ? pins.list.map(name).join(', ') : 'none: no tracked file in the pack folders had uncommitted changes'}.`);
    // a kept deletion stays deleted: the "put back" label is only true of pinned files (it misled on 2026-11-22)
    const keptName = (p) => `\`${p.rel}\`${p.status === 'D' ? ' (deleted on disk, left out)' : ''}`;
    if (pins.kept.length) L.push(`- Taken from the working tree by \`--use-working\` (uncommitted changes included): ${pins.kept.map(keptName).join(', ')}.`);
    if (pins.added.length) L.push(`- New to git since HEAD, copied as they are: ${pins.added.map((r) => `\`${r}\``).join(', ')}. Untracked files are copied as they are too.`);
  }
  if (prep.copy.skipped.length) L.push(`- Not copied (credential files): ${prep.copy.skipped.map((p) => `\`${path.basename(p)}\``).join(', ')}.`);
  if (opts.seed !== undefined) L.push(`- World seed: ${opts.seed}.`);
  const extras = opts.extraMods || (opts.extraMod ? [opts.extraMod] : []);
  if (extras.length) L.push(`- Extra mod${extras.length > 1 ? 's' : ''} ${extras.map((p) => `\`${p}\``).join(', ')} (--extra-mod): copied into the scratch server's mods.`);
  if (prep.machines) L.push(`- Machine files in \`${MACHINE_ROOT}/\` (made new each run, from the pack, pinned files at their HEAD version${prep.overlay ? ', then the overlay' : ''}): ${prep.machines.length ? prep.machines.map((f) => `\`${f}\``).join(', ') : 'none'}.`);
  if (prep.testWorld) L.push(`- Test world (--test-world ${opts.testWorld}): \`${prep.testWorld.dimension}\` added by a datapack in world/datapacks/testlab/. Each test's result is a \`[testworld]\` line in the console log.`);
  if (prep.overlay) L.push(`- Overlay \`${opts.overlay}\`: ${prep.overlay.files} files copied over the scratch server, ${prep.overlay.edits} config edits.`);
  if (run.commands) {
    L.push(`- Console commands (${run.commands.ok ? 'all finished' : `**stopped: ${run.commands.reason}**`}):`);
    for (const c of run.commands.results) L.push(`  - \`${c.cmd}\`: ${c.status} after ${Math.round(c.seconds)} s${c.line ? `: ${c.line.replace(/\|/g, '\\|').slice(0, 160)}` : ''}`);
  }
  if (ctx.collected) L.push(`- Collected into \`${opts.collectDir}\`: ${ctx.collected.length ? ctx.collected.join(', ') : 'nothing'}.`);

  L.push('', '## Mods left out', '');
  for (const [source, title] of [['overrides', 'By `tools/headless-test.json`'], ['metadata', "By the mod's own metadata (client-only)"], ['playbook', "By the test-pack playbook's list"]]) {
    const group = dropped.filter((d) => d.source === source);
    if (!group.length) continue;
    L.push(`${title} (${group.length}):`, '');
    if (source === 'playbook') L.push(group.map((d) => `\`${d.meta.ids[0] || d.meta.file}\``).join(', '), '');
    else L.push(...group.map((d) => `- \`${d.meta.file}\` (${d.meta.ids.join(', ') || 'no mod ID'}): ${d.reason}`), '');
  }
  if (selection.restored.length) L.push(`Put back because a kept mod needs them: ${selection.restored.map((d) => `\`${d.meta.ids[0]}\` (for ${d.restoredFor})`).join(', ')}.`, '');
  if (selection.broken.length) L.push(`Needed but left out by the overrides file: ${selection.broken.map((b) => `${b.needs} (by ${b.mod})`).join(', ')}.`, '');
  if (selection.staleListEntries.length) L.push(`${selection.staleListEntries.length} entries of the playbook's list match no jar now: ${selection.staleListEntries.map((l) => `\`${l.file}\``).join(', ')}.`, '');
  if (!selection.playbookFound) L.push('The test-pack drop lists (knowledge/generated/testpack-drop-lists.md) were not found, so no list was applied.', '');

  if (a.log.modLoading.length) L.push('## Mod loading errors', '', listOf(a.log.modLoading, 20, (m) => `- ${m}`), '');
  const cc = Object.entries(a.log.clientClasses);
  if (cc.length) L.push('## Client classes asked for on the server', '', 'NeoForge refused each one and the server went on; whatever asked may lack a feature, or may crash later on a path this run did not take. The lines around each in the console output name the mod.', '', listOf(cc, 20, ([c, n]) => `- \`${c}\` (${n} times)`), '');
  if (a.crashes.length) L.push('## Crash reports', '', listOf(a.crashes, 10, (c) => `- \`${path.join(serverDir(opts), 'crash-reports', c)}\``), '');

  L.push('## KubeJS', '');
  L.push(`Logs found: ${a.kubeLogsFound.join(', ') || 'none'}. Startup: ${a.kube.startup.errors.length} errors, ${a.kube.startup.warnings.length} warnings. Server: ${a.kube.server.errors.length} errors, ${a.kube.server.warnings.length} warnings.`, '');
  if (a.kubeErrors && a.kubeErrors.length) L.push('Errors:', '', listOf(a.kubeErrors, 30, (e) => `- ${e}`), '');
  const kw = [...a.kube.startup.warnings, ...a.kube.server.warnings];
  if (kw.length) {
    const fallbacks = kw.map((w) => /Failed to parse recipe '([a-z0-9_.-]+):/.exec(w)).filter(Boolean);
    if (fallbacks.length) L.push(`${fallbacks.length} of the warnings are other mods' recipes that KubeJS could not read and handed back to the game ("Falling back to vanilla"): ` + countBy(fallbacks, (m) => m[1]).map(([k, n]) => `${k} ${n}`).join(', ') + '.', '');
    L.push('The first warnings:', '', listOf(kw, 4, (e) => `- ${e.slice(0, 260)}`), '');
  }

  if (a.recipes) {
    const r = a.recipes;
    L.push('## Recipes', '');
    L.push(`${r.total} recipes loaded: ${r.pack} with a \`faetouched:\` ID, ${r.kubejs} with a \`kubejs:\` ID (made by a script without an explicit ID).`, '');
    L.push(...namedRecipeLines(r));
    if (r.baseline) {
      const b = r.baseline;
      const ns = (list) => countBy(list, namespaceOf).slice(0, 25).map(([k, n]) => `${k} ${n}`).join(', ') || 'none';
      L.push(`Against the game's export in \`${b.dir}\`${b.exportedAt ? ` (written ${b.exportedAt})` : ''}, ${b.total} recipes, ${b.pack} of them the pack's: ${b.missing.length} are not on the server (${ns(b.missing)}); ${b.extra.length} are on the server only (${ns(b.extra)}). The export came from the full pack in the game, so mods left out of this run, and mods changed since, show up here.`, '');
      const { missing: packMissing, gated } = r.exportMissing;
      if (packMissing.length) L.push("The pack's recipes missing on the server:", '', listOf(packMissing, 60, (m) => `- \`${m.id}\``), '');
      if (gated.length) L.push(`Of the pack's recipes in the export, ${gated.length} are behind a closed gate and not counted as missing.`, '');
    } else L.push("No export of the game's recipes was found to compare with (`--baseline <dir>`).", '');
    L.push(`Recipes with an ingredient that matches no item (an empty tag or a missing item): ${r.problems.length}, of which the pack's: ${r.packProblems.length}.`, '');
    if (r.packProblems.length) L.push(listOf(r.packProblems, 40, (p) => `- \`${p.id}\`: ${p.problem}`), '');
    if (r.problems.length) L.push('By namespace: ' + countBy(r.problems, (p) => namespaceOf(p.id)).slice(0, 25).map(([k, n]) => `${k} ${n}`).join(', ') + '.', '');
    L.push(`Recipes that failed to parse, from the log: ${r.logErrors.length}${r.logErrors.length ? ` (${countBy(r.logErrors, (e) => namespaceOf(e.id)).map(([k, n]) => `${k} ${n}`).join(', ')})` : ''}.`, '', listOf(r.logErrors, 8, (e) => `- \`${e.id}\`: ${e.message.replace(/^Parsing error loading recipe \S+\s*/, '').slice(0, 220)}`), '');
    L.push(`Recipe files in the kept jars and the pack: ${r.expected}. Not loaded and with no condition in the file: ${r.missing.length} (a script removed them, another mod replaced or removed them, or they failed). Switched off by a condition: ${r.conditional.length}.`, '');
    if (r.missing.length) L.push('Not loaded, by source: ' + countBy(r.missing, (m) => m.source).slice(0, 30).map(([k, n]) => `${k} ${n}`).join(', ') + '.', '');
    if (r.oldFolder) L.push(`${r.oldFolder} recipe files sit in the pre-1.21 folder \`data/<namespace>/recipes/\`, which 1.21.1 never reads: ` + Object.entries(r.oldFolderBySource).sort((x, y) => y[1] - x[1]).slice(0, 20).map(([k, n]) => `${k} ${n}`).join(', ') + '.', '');
  }

  if (a.ids) {
    const i = a.ids;
    L.push('## IDs', '');
    L.push(`Every quoted \`namespace:path\` in the pack's \`kubejs/\` scripts and data and in \`datapacks/\` was looked up in what the server holds: ${i.registries} registries (${i.known} IDs with recipes and loot tables) and ${i.tags} tags.`, '');
    L.push(`Resolved: ${i.resolved}. Not resolved: ${i.unresolved.length}.`, '', listOf(i.unresolved, 60, (u) => `- \`${u.id}\` (${u.files.join(', ')})`), '');
    if (i.dropped.length) L.push(`From mods left out of this run (not checked): ${i.dropped.length}.`, '', listOf(i.dropped, 30, (u) => `- \`${u.id}\` (${u.files.join(', ')})`), '');
    if (i.notIds.length) L.push(`Strings with a namespace the server does not know, taken as not being IDs: ${i.notIds.length}.`, '', listOf(i.notIds, 30, (u) => `- \`${u.id}\` (${u.files.join(', ')})`), '');
    if (i.byMod.length) L.push(`Names a mod defines for data files (\`modNames\` in \`tools/headless-test.d/\`), and parts the pack writes for it: ${i.byMod.map((u) => `\`${u.id}\``).join(', ')}.`, '');
    if (i.ignored.length) L.push(`On the ignore list (\`tools/headless-test.json\`, \`tools/headless-test.d/\`, or "held by nothing" in an \`extra-ids\` file): ${i.ignored.map((u) => `\`${u.id}\``).join(', ')}.`, '');
    if (i.templates) {
      const t = i.templates;
      L.push(`A template pool element's \`location\` names a structure file, not a registry ID: each was looked up as \`data/<namespace>/structure/<path>.nbt\` in the pack's \`kubejs/data/\` and \`datapacks/\` and in the kept jars, then, for any not found there, in vanilla's data (${a.vanillaDataJar === undefined ? 'not needed this run' : a.vanillaDataJar ? `\`${path.basename(a.vanillaDataJar)}\`` : 'its data jar was not found in the server\'s libraries'}). Found: ${t.resolved}. Missing structure file: ${t.missing.length}.`, '', listOf(t.missing, 60, (u) => `- \`${u.id}\`: missing structure file \`${u.file}\` (${u.files.join(', ')})`), '');
      if (t.dropped.length) L.push(`Pieces from mods left out of this run (not checked): ${t.dropped.length}.`, '', listOf(t.dropped, 30, (u) => `- \`${u.id}\` (${u.files.join(', ')})`), '');
    }
  }

  if (a.loot) {
    const t = a.loot;
    L.push('## Loot tables', '');
    L.push(`${t.loaded} loot tables loaded. Files in the kept jars and the pack: ${t.expected}. Not loaded: ${t.missing.length}. Switched off by a condition: ${t.conditional.length}.`, '', listOf(t.missing, 40, (m) => `- \`${m.id}\` (${m.source})`), '');
    L.push(`Loot table problems in the log: ${t.logProblems.length}.`, '', listOf(t.logProblems, 20, (m) => `- ${m.slice(0, 300)}`), '');
    if (t.oldFolder) L.push(`${t.oldFolder} loot table files sit in the pre-1.21 folder \`data/<namespace>/loot_tables/\`, which 1.21.1 never reads: ` + Object.entries(t.oldFolderBySource).sort((x, y) => y[1] - x[1]).slice(0, 20).map(([k, n]) => `${k} ${n}`).join(', ') + '.', '');
  }

  L.push('## The server log', '');
  L.push(`${a.log.errors} ERROR lines, ${a.log.warnings} WARN lines. Other data files that failed to parse: ${a.log.dataErrors.length}. Tags that failed to load: ${a.log.tagErrors.length}.`, '');
  const loggers = Object.entries(a.log.byLogger).sort((x, y) => y[1].count - x[1].count);
  if (loggers.length) {
    L.push('ERROR lines by the logger that wrote them, with the first of each:', '');
    for (const [name, g] of loggers.slice(0, 30)) L.push(`- ${name} (${g.count}): ${g.examples[0].replace(/\|/g, '\\|')}`);
    if (loggers.length > 30) L.push(`- ... and ${loggers.length - 30} more loggers`);
    L.push('');
  }
  if (a.log.tagErrors.length) L.push('Tags with entries that do not exist, by namespace: ' + countBy(a.log.tagErrors, namespaceOf).slice(0, 25).map(([k, n]) => `${k} ${n}`).join(', ') + '. The missing entries follow each "Couldn\'t load tag" line in the console output.', '');
  if (a.log.dataErrors.length) L.push('Data files:', '', listOf(a.log.dataErrors, 20, (e) => `- \`${e.id}\` ${e.file ? `(${e.file})` : ''}`), '');
  return { text: L.join('\n'), failed };
}

// ---------------------------------------------------------------- commands

// B-143: the run's what, for the slot lock and the queue ("run --test-world C1 from <pack>").
function describeRun(opts, command) {
  const parts = [command];
  if (opts.bare) parts.push(`--bare ${opts.extraMods.map((p) => path.basename(p)).join(' ')}`);
  if (opts.testWorld) parts.push(`--test-world ${opts.testWorld}`);
  if (opts.commands) parts.push(`--commands ${path.basename(opts.commands)}`);
  if (opts.tier && command === 'run' && !opts.bare) parts.push(`--tier ${opts.tier}`);
  return `${parts.join(' ')}, ${opts.memory} GB, from ${opts.pack}`;
}

// B-143: takes a slot for the run's whole life (tools/headless-slots.js), waiting its turn unless --no-wait, then
// points the run at the slot's own server folder. afterTake runs once the slot is held (the game check again: a wait
// can be long). The caller releases the slot in a finally.
async function takeSlot(opts, kind, command, afterTake, port, keepFreeGb, ticketAt) {
  const handle = await slots.acquireSlot({ scratch: opts.scratch, wait: opts.wait, noWait: opts.noWait }, { kind, command, heapGb: opts.memory, what: describeRun(opts, command), port, keepFreeGb, ticketAt, began: Boolean(ticketAt), besideGame: command === 'hold' || opts.allowClient });
  try {
    if (afterTake) afterTake();
    const made = slots.prepareSlotFolder(opts.scratch, handle.slot);
    if (made.linked || made.copied) console.log(`slot ${handle.slot}: ${made.linked} library file(s) linked and ${made.copied} copied from the install`);
    opts.serverDir = made.server;
    opts.slot = handle;
    return handle;
  } catch (e) {
    handle.release();
    throw Object.assign(e, { ticketAt: handle.ticketAt });
  }
}

// takeSlot for a run. The queue itself waits for the author's game (headless-slots.js); this looks once more when the
// slot is held, and with the game there the run goes back to its old place in the line, unless
// --no-wait. deps (tests): take, sleep.
async function takeSlotNoClient(opts, kind, ticketAt, deps = {}) {
  for (let at = ticketAt; ;) {
    try {
      return await (deps.take || takeSlot)(opts, kind, 'run', () => checkNoClient(opts), undefined, undefined, at);
    } catch (e) {
      if (!e.clientOpen || opts.noWait) throw e;
      at = e.ticketAt || at;
      await (deps.sleep || ((ms) => new Promise((r) => setTimeout(r, ms))))(slots.POLL_MS);
    }
  }
}

// Runs body() in a slot. When the author's game opened and stopped the server (runServer), the whole run is made again
// from its old place in the line: it had given no verdict yet. deps (tests): takeSlotNoClient's.
async function inSlotAgain(opts, kind, body, deps = {}) {
  for (let at; ;) {
    const handle = await takeSlotNoClient(opts, kind, at, deps);
    try {
      return await body();
    } catch (e) {
      if (!e.gameOpened) throw e;
      at = handle.ticketAt;
      console.log(`${e.message}: this run gave no verdict and starts again once the game is closed`);
    } finally {
      handle.release();
    }
  }
}

async function runCommand(opts) {
  checkScratch(opts);
  const versions = packVersions(opts.pack);
  if (!fs.existsSync(serverArgsFile(opts, versions)) || !fs.existsSync(path.join(opts.scratch, MARKER))) {
    throw new Error(`no NeoForge ${versions.neoforge} server in ${opts.scratch}: run "node tools/headless-test.js setup" first`);
  }
  if (!opts.acceptEula && !/^eula=true/m.test(fs.existsSync(path.join(serverDir(opts), 'eula.txt')) ? fs.readFileSync(path.join(serverDir(opts), 'eula.txt'), 'utf8') : '')) {
    throw new Error('a dedicated server only starts once the Minecraft EULA (https://aka.ms/MinecraftEULA) is accepted: run with --accept-eula if you agree to it');
  }
  const commands = opts.commands ? parseCommands(fs.readFileSync(opts.commands, 'utf8')) : opts.testWorld ? testWorldCommands(opts.testWorld) : null;
  if (opts.overlay) readConfigEdits(opts.overlay); // a bad config-edits.json stops the run before anything is deleted
  const java = findJava(opts);
  loadSelection(opts); // a bad mods folder or --drop-mod stops the run before it queues
  findPins(opts);
  if (commands) {
    const total = commands.reduce((n, c) => n + c.timeoutMin, 0);
    if (total > opts.timeout) console.log(`note: the commands' timeouts add up to ${total} min, more than --timeout ${opts.timeout}: the run limit may end them first`);
  }
  return inSlotAgain(opts, 'pack', () => {
    // Read again now: jars and commits may have changed while the run waited.
    const selection = loadSelection(opts);
    opts.pins = findPins(opts);
    printPins(opts);
    return runInSlot(opts, versions, java, selection, commands);
  });
}

function printPins(opts) {
  if (opts.pins.list.length) console.log(`pinned to HEAD (uncommitted changes left out): ${opts.pins.list.map((p) => p.rel).join(', ')}`);
  if (opts.pins.unusedUseWorking.length) console.log(`note: --use-working matched no changed file: ${opts.pins.unusedUseWorking.join(', ')}`);
}

async function runInSlot(opts, versions, java, selection, commands) {
  const stamp = new Date().toISOString().replace(/\.\d+Z$/, 'Z');
  const runDir = path.join(opts.scratch, 'runs', `${stamp.replace(/:/g, '')}-${opts.slot.slot}`);
  fs.mkdirSync(runDir, { recursive: true });
  console.log(`preparing ${serverDir(opts)}`);
  const prep = await prepare(opts, selection);
  console.log(`${prep.mods.kept} jars (${prep.mods.copied} copied, ${prep.mods.removed} removed), ${prep.copy.files} pack files; starting the server (limit ${opts.timeout} min)`);
  const run = await runServer(opts, versions, java, runDir, commands);
  // Before anything can clean the scratch server for the next run.
  const collected = opts.collectDir ? collectLocal(serverDir(opts), opts.collectDir, run.localBefore || snapshotLocal(serverDir(opts))) : null;
  if (collected) console.log(`collected ${collected.length} file(s) into ${opts.collectDir}`);
  const a = analyse(opts, selection, run);
  const report = buildReport(opts, { versions, java, selection, prep, run, a, stamp, collected });
  const header = `# Headless server run, ${stamp}\n\nWritten by \`tools/headless-test.js\`.\n\n`;
  fs.writeFileSync(path.join(runDir, 'report.md'), header + report.text + '\n');
  if (opts.report) fs.writeFileSync(path.resolve(opts.report), header + report.text + '\n');
  console.log('');
  for (const c of a.checks) console.log(`${c.status.toUpperCase().padEnd(5)} ${c.name}: ${c.summary}`);
  if (a.skipped) console.log(`\n${a.skipped}`);
  console.log(`\nreport: ${path.join(runDir, 'report.md')}${opts.report ? ` and ${path.resolve(opts.report)}` : ''}`);
  console.log(`console output: ${path.join(runDir, 'console.log')}`);
  return report.failed ? 1 : 0;
}

// The whole log of the server's last start. The game begins a new latest.log at midnight and packs the old one as
// <date>-<n>.log.gz, so a run over midnight has written several. FRESH empties the folder before a run, and a second start
// puts the first's aside, so what lies there is one start's. A game that was killed may leave a packed file cut short, or
// the unpacked one beside it.
function readServerLog(server) {
  const dir = path.join(server, 'logs');
  if (!fs.existsSync(dir)) return '';
  const old = new Map(); // by date and number; the unpacked one, where both are there, is whole
  for (const f of fs.readdirSync(dir)) {
    const m = /^(\d{4}-\d\d-\d\d)-(\d+)\.log(\.gz)?$/.exec(f);
    if (m && !(m[3] && old.has(`${m[1]}-${m[2].padStart(3, '0')}`))) old.set(`${m[1]}-${m[2].padStart(3, '0')}`, f);
  }
  const files = [...old.keys()].sort().map((k) => old.get(k));
  if (fs.existsSync(path.join(dir, 'latest.log'))) files.push('latest.log');
  return files.map((f) => {
    const b = fs.readFileSync(path.join(dir, f));
    const text = (f.endsWith('.gz') ? zlib.gunzipSync(b, { finishFlush: zlib.constants.Z_SYNC_FLUSH }) : b).toString('utf8');
    return text && !text.endsWith('\n') ? `${text}\n` : text;
  }).join('');
}

// Renames a folder. Windows refuses while a virus scanner still reads a file in it.
async function putAside(from, to) {
  for (let left = 50; ; left--) {
    try {
      return fs.renameSync(from, to);
    } catch (e) {
      if (!left || !['EPERM', 'EACCES', 'EBUSY'].includes(e.code)) throw e;
      await sleep(200);
    }
  }
}

// The mod IDs in FML's "Mod List:" block of a server log ("\t\tName Version (modid)" lines).
function parseModList(text) {
  const ids = [];
  const lines = text.split(/\r?\n/);
  const start = lines.findIndex((l) => /Mod List:\s*$/.test(l));
  if (start < 0) return null;
  for (const l of lines.slice(start + 1)) {
    if (/^\[/.test(l)) break;
    const m = /\(([a-z0-9_.-]+)\)\s*$/.exec(l);
    if (m) ids.push(m[1]);
  }
  return ids;
}

// A bare server (B-094): NeoForge and the --extra-mod jars only. Its checks: it starts, writes no crash report,
// stops cleanly, logs no mod loading error and no client class, and FML's mod list holds exactly the extra jars'
// mod IDs beside minecraft and neoforge.
async function runBare(opts) {
  checkScratch(opts);
  const versions = packVersions(opts.pack);
  if (!fs.existsSync(serverArgsFile(opts, versions)) || !fs.existsSync(path.join(opts.scratch, MARKER))) {
    throw new Error(`no NeoForge ${versions.neoforge} server in ${opts.scratch}: run "node tools/headless-test.js setup" first`);
  }
  const eula = path.join(serverDir(opts), 'eula.txt');
  if (!opts.acceptEula && !/^eula=true/m.test(fs.existsSync(eula) ? fs.readFileSync(eula, 'utf8') : '')) {
    throw new Error('a dedicated server only starts once the Minecraft EULA (https://aka.ms/MinecraftEULA) is accepted: run with --accept-eula if you agree to it');
  }
  const java = findJava(opts);
  opts.extraMods.forEach((p) => readJarMeta(p)); // an unreadable jar stops the run before it queues
  // Read before a slot is taken, so a bad file stops the run at once (B-169).
  const commands = opts.commands ? parseCommands(fs.readFileSync(opts.commands, 'utf8')) : null;
  const then = opts.then ? parseCommands(fs.readFileSync(opts.then, 'utf8')) : null;
  // The jars are read again each time: one may have been rebuilt meanwhile.
  return inSlotAgain(opts, 'bare', () => bareInSlot(opts, versions, java, opts.extraMods.map((p) => readJarMeta(p)), commands, then));
}

async function bareInSlot(opts, versions, java, metas, commands = null, then = null) {
  const stamp = new Date().toISOString().replace(/\.\d+Z$/, 'Z');
  const runDir = path.join(opts.scratch, 'runs', `${stamp.replace(/:/g, '')}-${opts.slot.slot}`);
  fs.mkdirSync(runDir, { recursive: true });
  const server = serverDir(opts);
  for (const f of FRESH) removeInScratch(opts, path.join(server, f));
  const overlay = opts.overlay ? applyOverlay(opts, server, opts.overlay) : null;
  const mods = syncMods(opts, { decisions: [] });
  const port = await runPort(opts);
  fs.writeFileSync(path.join(server, 'server.properties'), `${serverProperties(opts, port).join('\n')}\n`);
  if (opts.acceptEula) writeEula(opts, server);
  console.log(`bare server: ${mods.kept} jar(s) (${mods.copied} copied, ${mods.removed} removed); starting it (limit ${opts.timeout} min)`);
  const run = await runServer(opts, versions, java, runDir, commands);

  const checks = [];
  const check = (name, status, summary) => checks.push({ name, status, summary });
  // --then: the same world again, after a clean stop whose commands all finished. The first's logs are read and put aside.
  if (then) {
    if (run.exit !== 0 || !run.commands || !run.commands.ok) check('The second start', 'fail', 'not made: the first start did not finish cleanly');
    else {
      const first = scanLog(readServerLog(server));
      await putAside(path.join(server, 'logs'), path.join(server, FIRST_LOGS));
      const againDir = path.join(runDir, 'again');
      fs.mkdirSync(againDir, { recursive: true });
      console.log('starting the server again on the same world');
      const again = await runServer(opts, versions, java, againDir, then);
      const ok = again.exit === 0 && !!again.commands && again.commands.ok && !first.modLoading.length;
      check('The second start', ok ? 'pass' : 'fail', ok ? `${again.commands.results.length} commands finished on the same world`
        : again.commands && !again.commands.ok ? again.commands.reason : first.modLoading.length ? first.modLoading.join(' | ') : again.killed || `exit code ${again.exit}`);
      console.log(`second start's console output: ${path.join(againDir, 'console.log')}`);
    }
  }
  const logText = readServerLog(server);
  const log = scanLog(logText);
  const crashDir = path.join(server, 'crash-reports');
  const crashes = fs.existsSync(crashDir) ? fs.readdirSync(crashDir) : [];
  if (run.doneSeconds === null) check('The server starts', 'fail', run.eula ? 'it stopped at the EULA' : `it never reported "Done" (${run.killed || `exit code ${run.exit}`})`);
  else check('The server starts', 'pass', `"Done" after ${Math.round(run.doneAfter)} s`);
  check('No crash report', crashes.length ? 'fail' : 'pass', crashes.length ? crashes.join(', ') : 'none written');
  if (run.killed) check('The server stops cleanly', 'fail', `it was killed: ${run.killed}`);
  else check('The server stops cleanly', run.exit === 0 ? 'pass' : 'fail', `exit code ${run.exit}`);
  check('Mods load on a bare server', log.modLoading.length ? 'fail' : run.doneSeconds === null ? 'fail' : 'pass', log.modLoading.length ? log.modLoading.join(' | ') : `${metas.length} jar(s) with only NeoForge and Minecraft`);
  const clientClasses = Object.keys(log.clientClasses);
  check('No client code is touched', clientClasses.length ? 'fail' : 'pass', clientClasses.length ? clientClasses.join(', ') : 'no client class was asked for');
  const listed = parseModList(logText);
  const want = [...new Set(['minecraft', 'neoforge', ...metas.flatMap((m) => [...m.ids, ...nestedModIds(fs.readFileSync(m.path))])])].sort();
  if (!listed) check('Only the given mods are loaded', 'fail', 'no "Mod List:" block in the log');
  else {
    const got = [...new Set(listed)].sort();
    const same = got.length === want.length && got.every((id, i) => id === want[i]);
    check('Only the given mods are loaded', same ? 'pass' : 'fail', `mod list: ${got.join(', ')}${same ? '' : ` (expected ${want.join(', ')})`}`);
  }
  // B-169: a bare run's console commands, as a pack run's.
  if (commands) {
    const c = run.commands || { ok: false, started: false, reason: 'the commands never started', results: [] };
    check('The console commands run', c.ok ? 'pass' : 'fail', c.ok ? `${c.results.length} commands finished` : c.reason);
  }
  const failed = checks.filter((c) => c.status === 'fail').length;
  const L = [`# Bare server run, ${stamp}`, '', 'Written by `tools/headless-test.js --bare`.', '',
    `Result: ${failed ? `**${failed} of ${checks.length} checks failed**` : `all ${checks.length} checks passed`}.`, '',
    '| Check | Result | What was seen |', '|---|---|---|', ...checks.map((c) => `| ${c.name} | ${c.status === 'fail' ? '**FAIL**' : c.status} | ${c.summary} |`), '',
    `- Minecraft ${versions.minecraft}, NeoForge ${versions.neoforge}, Java ${java.major} (\`${java.exe}\`), ${opts.memory} GB heap, flat world.`,
    `- Jars: ${opts.extraMods.map((p) => `\`${p}\``).join(', ')}; nothing of the pack (no jars, configs or scripts).`,
    ...(overlay ? [`- Overlay \`${opts.overlay}\`: ${overlay.files} files.`] : []),
    `- Time: ${Math.round(run.totalSeconds)} s. Stopped because ${run.killed || run.stopReason || `the server exited by itself (code ${run.exit})`}.`];
  fs.writeFileSync(path.join(runDir, 'report.md'), L.join('\n') + '\n');
  if (opts.report) fs.writeFileSync(path.resolve(opts.report), L.join('\n') + '\n');
  console.log('');
  for (const c of checks) console.log(`${c.status.toUpperCase().padEnd(5)} ${c.name}: ${c.summary}`);
  // One fixed line for tools/suite-world.js, which reads where the commands stopped (B-169).
  if (commands) console.log(commandsStopLine(run.commands, commands.length));
  console.log(`\nreport: ${path.join(runDir, 'report.md')}${opts.report ? ` and ${path.resolve(opts.report)}` : ''}`);
  console.log(`console output: ${path.join(runDir, 'console.log')}`);
  return failed ? 1 : 0;
}

// Where a run's console commands stopped, as one line (B-169): "all N finished", "stopped at command I of N" (1-based:
// the command whose failOn matched or whose own time ran out), "aborted at command I of N: <why>" (the server went away
// or the run's limit ran out while that command was running), or "never started".
function commandsStopLine(outcome, total) {
  // Never "stopped at command 1": a fault whose row is the first command would read as caught by it.
  if (!outcome || outcome.started === false) return 'console commands: never started';
  if (outcome.ok) return `console commands: all ${total} finished`;
  const r = outcome.results;
  const last = r[r.length - 1];
  // A failed or timed-out command adds its own result; an abort adds none, and is never read as the row's catch (a
  // fault that crashes the server would otherwise "bite" at whatever row was running; a review of 1595716e).
  if (last && last.status !== 'done') return `console commands: stopped at command ${r.length} of ${total}`;
  return `console commands: aborted at command ${r.length + 1} of ${total}: ${String(outcome.reason || 'no reason given').replace(/\s+/g, ' ').slice(0, 160)}`;
}

// ---------------------------------------------------------------- hold: a server a player joins (B-121)

const HOLD_LOCK = 'hold.json';
const HOLD_STOP = 'hold-stop';
const HOLD_PORT = 25565;
const HOLD_TIMEOUT_MIN = 180;
const HOLD_SPARE_GB = 2; // free memory a hold wants beyond its heap
const STOP_HINT = 'node tools/headless-test.js stop';
// A dedicated NeoForge server's command line names its args file (@libraries/net/neoforged/neoforge/<v>/win_args.txt).
const SERVER_ARGS = /libraries[\\/]net[\\/]neoforged[\\/]neoforge[\\/][^\\/\s]+[\\/](win|unix)_args\.txt/i;
// Lines of the game's own latest.log worth showing while a player tries to join.
const CLIENT_LINE = /Connecting to 127\.0\.0\.1|Client disconnected with reason|Couldn't connect to server|negotiation|registries\.sync|data_maps|Disconnected from server/i;

function pidAlive(pid) {
  if (!Number.isInteger(pid) || pid <= 0) return false;
  try {
    process.kill(pid, 0);
    return true;
  } catch (e) {
    return e.code === 'EPERM';
  }
}

function readHoldLock(opts) {
  const f = path.join(opts.scratch, HOLD_LOCK);
  if (!fs.existsSync(f)) return null;
  try {
    return JSON.parse(fs.readFileSync(f, 'utf8'));
  } catch (e) {
    return { unreadable: e.message };
  }
}

// A process's command line, '' if it is gone, null if it can't be read.
function commandLineOf(pid) {
  if (!Number.isInteger(pid) || pid <= 0) return '';
  try {
    if (process.platform === 'win32') {
      const r = spawnSync('powershell', ['-NoProfile', '-NonInteractive', '-Command', `(Get-CimInstance Win32_Process -Filter 'ProcessId=${pid}').CommandLine`], { encoding: 'utf8' });
      return r.status === 0 ? String(r.stdout || '').trim() : null;
    }
    const r = spawnSync('ps', ['-p', String(pid), '-o', 'args='], { encoding: 'utf8' });
    return r.status === 0 ? String(r.stdout || '').trim() : r.status === 1 ? '' : null;
  } catch (e) {
    return null;
  }
}

// Whether a lock's processes still run, checked by command line, not by pid alone, since Windows reuses pids: the
// tool is a node running headless-test.js hold, the server a NeoForge server. A command line that can't be read
// counts as running (the safe side).
function holdAlive(lock, read = commandLineOf) {
  const is = (pid, test) => {
    if (!pidAlive(pid)) return false;
    const cmd = read(pid);
    return cmd === null ? true : test(cmd);
  };
  return {
    tool: is(lock.toolPid, (c) => /headless-test\.js["']?\s+hold\b/.test(c)),
    server: is(lock.serverPid, (c) => SERVER_ARGS.test(c)),
  };
}

// Refuses while a held server is up: a run would delete its world and jars under it, and a second hold would too.
// A lock whose processes are both gone is a leftover, removed with a note.
function checkNoHold(opts, read = commandLineOf) {
  const lock = readHoldLock(opts);
  if (!lock) return;
  if (lock.unreadable) throw new Error(`${path.join(opts.scratch, HOLD_LOCK)} can't be read (${lock.unreadable}): a held server may be up; "${STOP_HINT}" stops it`);
  const alive = holdAlive(lock, read);
  if (alive.tool || alive.server) {
    throw new Error(`a held server is up (since ${lock.started}, port ${lock.port}, tool pid ${lock.toolPid}${lock.serverPid ? `, server pid ${lock.serverPid}` : ''}): stop it first with "${STOP_HINT}"`);
  }
  removeInScratch(opts, path.join(opts.scratch, HOLD_LOCK));
  console.log(`note: removed a leftover ${HOLD_LOCK} (its processes are gone)`);
}

// Java processes ({ pid, name, cmd }) that are dedicated NeoForge servers.
function findServerProcesses(processes) {
  return processes.filter((p) => /java/i.test(p.name || 'java') && SERVER_ARGS.test(String(p.cmd || '')));
}

// server.properties for a held server: the run's, with the player let in.
function holdProperties(opts, port) {
  const set = { 'white-list': 'false', 'view-distance': '6', 'simulation-distance': '4', motd: 'Faetouched held server (tools/headless-test.js hold)' };
  const lines = serverProperties(Object.assign({}, opts, { flat: true }), port).map((l) => {
    const k = l.slice(0, l.indexOf('='));
    return Object.prototype.hasOwnProperty.call(set, k) ? `${k}=${set[k]}` : l;
  });
  return [...lines, 'online-mode=true', 'enforce-whitelist=false', 'spawn-protection=0', 'difficulty=peaceful', 'gamemode=survival'];
}

// What a server console line means for a held server, or null.
function holdLine(line) {
  const msg = (/\]: (.*)$/.exec(line) || [])[1];
  if (msg === undefined) return null;
  let m;
  if ((m = /^Done \(([\d.]+)s\)! For help/.exec(msg))) return { kind: 'done', seconds: Number(m[1]) };
  // Only PlayerList's own line (Java writes an IPv6 address as /[0:0:0:0:0:0:0:1]:port).
  if (/PlayerList/.test(line) && (m = /^([A-Za-z0-9_]{1,16})\[\/(.+?):\d+\] logged in with entity id/.exec(msg))) return { kind: 'login', name: m[1], address: m[2].replace(/^\[|\]$/g, '') };
  if ((m = /^(.+?) lost connection: (.*)$/.exec(msg))) return { kind: 'lost', who: m[1], reason: m[2] };
  if ((m = /^Disconnecting (.+?): (.*)$/.exec(msg))) return { kind: 'lost', who: m[1], reason: m[2] };
  if (/\/(WARN|ERROR)\]/.test(line) && /negotiat|modded payload|registr(y|ies) sync|mismatch/i.test(msg)) return { kind: 'network', text: msg };
  return null;
}

function isLocalAddress(a) {
  return /^(127\.0\.0\.1|0:0:0:0:0:0:0:1|::1)$/.test(String(a));
}

// Replaces player names with "player 1", "player 2", ... for the report.
function makeRedactor() {
  const names = new Map();
  const add = (n) => {
    if (n && /^[A-Za-z0-9_]{1,16}$/.test(n) && !names.has(n)) names.set(n, `player ${names.size + 1}`);
  };
  const redact = (text) => {
    let t = String(text);
    for (const [n, r] of [...names].sort((a, b) => b[0].length - a[0].length)) t = t.split(n).join(r);
    // Account ids (a GameProfile's id=...), with or without dashes.
    return t.replace(/\b[0-9a-fA-F]{8}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{12}\b/g, '(account id)');
  };
  return { add, redact, names };
}

// Who a "lost connection" line names: a plain name, the login phase's "Name (/127.0.0.1:port)" (vanilla
// ServerLoginPacketListenerImpl.getUserName), or the name inside a GameProfile[...] text.
function lostName(who) {
  const m = /name=([A-Za-z0-9_]{1,16})/.exec(who) || /^([A-Za-z0-9_]{1,16}) \(/.exec(who);
  return m ? m[1] : who;
}

// ---- the status ping (the multiplayer screen's server list ping), to show the server answers as a client would see it

function varInt(n) {
  const out = [];
  let v = n >>> 0;
  do {
    let b = v & 0x7f;
    v >>>= 7;
    if (v) b |= 0x80;
    out.push(b);
  } while (v);
  return Buffer.from(out);
}

function readVarInt(buf, pos) {
  let n = 0;
  for (let shift = 0; shift < 35; shift += 7) {
    if (pos >= buf.length) return null;
    const b = buf[pos++];
    n |= (b & 0x7f) << shift;
    if (!(b & 0x80)) return { value: n >>> 0, pos };
  }
  throw new Error('a VarInt longer than 5 bytes');
}

// Handshake (protocol 767, Minecraft 1.21 and 1.21.1; next state: status) and the status request.
function statusRequest(host, port) {
  const h = Buffer.from(host, 'utf8');
  const p = Buffer.alloc(2);
  p.writeUInt16BE(port);
  const body = Buffer.concat([varInt(0), varInt(767), varInt(h.length), h, p, varInt(1)]);
  return Buffer.concat([varInt(body.length), body, varInt(1), varInt(0)]);
}

// The status JSON from a response buffer, or null while it is incomplete.
function parseStatusResponse(buf) {
  const len = readVarInt(buf, 0);
  if (!len || buf.length < len.pos + len.value) return null;
  const id = readVarInt(buf, len.pos);
  if (id.value !== 0) throw new Error(`status response packet id ${id.value}, expected 0`);
  const sl = readVarInt(buf, id.pos);
  return JSON.parse(buf.slice(sl.pos, sl.pos + sl.value).toString('utf8'));
}

function statusPing(host, port, timeoutMs = 15000) {
  return new Promise((resolve) => {
    const started = Date.now();
    let buf = Buffer.alloc(0);
    let settled = false;
    const sock = net.createConnection({ host, port });
    const done = (r) => {
      if (settled) return;
      settled = true;
      clearTimeout(timer);
      sock.destroy();
      resolve(Object.assign({ ms: Date.now() - started }, r));
    };
    const timer = setTimeout(() => done({ ok: false, error: `no answer within ${timeoutMs / 1000} s` }), timeoutMs);
    sock.on('connect', () => sock.write(statusRequest(host, port)));
    sock.on('data', (c) => {
      buf = Buffer.concat([buf, c]);
      try {
        const status = parseStatusResponse(buf);
        if (status) done({ ok: true, status });
      } catch (e) {
        done({ ok: false, error: e.message });
      }
    });
    sock.on('error', (e) => done({ ok: false, error: e.code || e.message }));
    sock.on('close', () => done({ ok: false, error: 'the connection closed before a status came back' }));
  });
}

function describeStatus(s) {
  const d = s.description;
  const motd = typeof d === 'string' ? d : d && (d.text || (d.extra || []).map((x) => x.text || '').join('')) || '';
  const players = s.players ? `${s.players.online}/${s.players.max} players` : 'no player count';
  return `"${motd}", ${s.version ? `${s.version.name} (protocol ${s.version.protocol})` : 'no version'}, ${players}${s.isModded ? ', modded' : ''}`;
}

// Is anything on this port? 'free', or why not.
function portState(port, host = '127.0.0.1') {
  return new Promise((resolve) => {
    const sock = net.createConnection({ host, port });
    const t = setTimeout(() => {
      sock.destroy();
      resolve('a connection to it hangs (something holds it)');
    }, 1500);
    sock.on('connect', () => {
      clearTimeout(t);
      sock.destroy();
      resolve('something already answers on it');
    });
    sock.on('error', () => {
      clearTimeout(t);
      const s = net.createServer();
      s.on('error', (e) => resolve(`it can't be listened on (${e.code || e.message})`));
      s.listen(port, host, () => s.close(() => resolve('free')));
    });
  });
}

// The game's own latest.log, read from where the last poll stopped (from the start if the game started over).
function makeLogTail(file) {
  let offset = fs.existsSync(file) ? fs.statSync(file).size : 0;
  let partial = '';
  return () => {
    if (!fs.existsSync(file)) return [];
    const size = fs.statSync(file).size;
    if (size < offset) {
      offset = 0;
      partial = '';
    }
    if (size === offset) return [];
    const fd = fs.openSync(file, 'r');
    const b = Buffer.alloc(size - offset);
    fs.readSync(fd, b, 0, b.length, offset);
    fs.closeSync(fd);
    offset = size;
    const lines = (partial + b.toString('utf8')).split(/\r?\n/);
    partial = lines.pop();
    return lines.filter((l) => CLIENT_LINE.test(l));
  };
}

function readClientMaxMemMb(opts) {
  const cfg = path.resolve(opts.mods, '..', '..', 'instance.cfg');
  if (!fs.existsSync(cfg)) return null;
  const m = /^MaxMemAlloc=(\d+)/m.exec(fs.readFileSync(cfg, 'utf8'));
  return m ? Number(m[1]) : null;
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function holdCommand(opts) {
  for (const k of ['bare', 'commands', 'testWorld', 'overlay', 'collectDir', 'baseline', 'report']) {
    if (opts[k] !== undefined) throw new Error(`hold doesn't take --${k.replace(/[A-Z]/g, (c) => `-${c.toLowerCase()}`)}: a held server runs no commands or checks, and keeps its report in the scratch folder (it may name players)`);
  }
  if (opts.useWorking.length) throw new Error('hold already copies the pack folders as they are on disk: drop --use-working');
  if (opts.dropMods.length) throw new Error("hold doesn't take --drop-mod: the joining game has every mod, and NeoForge refuses a join when they differ");
  if (opts.tierGiven && opts.tier !== 'full') throw new Error(`hold runs the full tier only: a ${opts.tier} server leaves out mods the joining game has, and NeoForge refuses the join`);
  opts.tier = 'full';
  opts.flat = true;
  opts.workingTree = true;
  if (!opts.timeoutGiven) opts.timeout = HOLD_TIMEOUT_MIN;
  const port = opts.port === undefined ? HOLD_PORT : Number(opts.port);
  if (!Number.isInteger(port) || port < 1024 || port > 65535) throw new Error('--port is a whole number from 1024 to 65535');
  // The server gets the pack folders of the game that joins: the instance the jars are in (from a task folder,
  // --mods <main>/minecraft/mods makes that the main folder), unless --pack says otherwise.
  const gameInstance = path.resolve(opts.mods, '..', '..');
  if (!opts.packGiven) opts.pack = gameInstance;
  else if (path.relative(path.resolve(opts.pack), gameInstance) !== '') console.log(`WARNING: --pack ${opts.pack} is not the instance the jars are in (${gameInstance}): the joining game reads that one's configs and scripts, and a difference can refuse the join`);

  checkScratch(opts);
  checkNoHold(opts);
  const versions = packVersions(opts.pack);
  if (!fs.existsSync(serverArgsFile(opts, versions)) || !fs.existsSync(path.join(opts.scratch, MARKER))) {
    throw new Error(`no NeoForge ${versions.neoforge} server in ${opts.scratch}: run "node tools/headless-test.js setup" first`);
  }
  const eula = path.join(serverDir(opts), 'eula.txt');
  if (!opts.acceptEula && !/^eula=true/m.test(fs.existsSync(eula) ? fs.readFileSync(eula, 'utf8') : '')) {
    throw new Error('a dedicated server only starts once the Minecraft EULA (https://aka.ms/MinecraftEULA) is accepted: run with --accept-eula if you agree to it');
  }
  let procs;
  try {
    procs = listJavaProcesses();
  } catch (e) {
    throw new Error(`could not list Java processes (${e.message}), so can't tell whether another server runs: not starting`);
  }
  // Before B-143 a hold refused while any dedicated server ran (one scratch folder); now it takes a pack slot of its
  // own, behind the slots' memory rule, besides its own check below.
  const instance = path.resolve(opts.mods, '..', '..');
  const clients = findClientProcesses(procs, [...new Set([opts.pack, instance])]);
  const freeGb = os.freemem() / 2 ** 30;
  const clientMaxMb = readClientMaxMemMb(opts);
  if (freeGb < opts.memory + HOLD_SPARE_GB) {
    throw new Error(`only ${freeGb.toFixed(1)} GB of memory is free; a held server wants its ${opts.memory} GB heap plus ${HOLD_SPARE_GB} GB spare: close something, or pass a smaller --memory`);
  }
  const ps = await portState(port);
  if (ps !== 'free') throw new Error(`port ${port} is taken (${ps}): close what holds it, or pass --port <another>`);
  const java = findJava(opts);
  const overrides = readOverrides();
  opts.keepMods = overrides.holdKeep || {};

  // A hold keeps its own memory rule (its heap plus HOLD_SPARE_GB free, checked above, since it runs beside the game):
  // in the slots' "now" rule its spare replaces their 4 GB, so the two checks agree (a review of 3b221393). And the
  // author is at the keyboard, so it fails at once when no slot is free, unless --wait says to wait.
  if (opts.wait === undefined) opts.noWait = true;
  const handle = await takeSlot(opts, 'pack', 'hold', null, port, Math.max(0, HOLD_SPARE_GB - slots.NONHEAP_GB));
  const lockFile = path.join(opts.scratch, HOLD_LOCK);
  const stopFile = path.join(opts.scratch, HOLD_STOP);
  const stamp = new Date().toISOString().replace(/\.\d+Z$/, 'Z');
  const lock = { toolPid: process.pid, serverPid: null, port, started: stamp, heapGb: opts.memory, slot: handle.slot };
  try {
    fs.writeFileSync(lockFile, `${JSON.stringify(lock, null, 2)}\n`, { flag: 'wx' }); // fails if another hold just took it
  } catch (e) {
    handle.release();
    if (e.code === 'EEXIST') throw new Error(`another hold started at the same moment (${lockFile} appeared): "${STOP_HINT}" stops it`);
    throw e;
  }
  if (fs.existsSync(stopFile)) removeInScratch(opts, stopFile);
  try {
    const selection = loadSelection(opts);
    opts.pins = findPins(opts);
    const runDir = path.join(opts.scratch, 'runs', `${stamp.replace(/:/g, '')}-hold`);
    fs.mkdirSync(runDir, { recursive: true });
    lock.runDir = runDir; // stop reads how it ended from the report there
    fs.writeFileSync(lockFile, `${JSON.stringify(lock, null, 2)}\n`);
    console.log(`memory: ${freeGb.toFixed(1)} GB free of ${(os.totalmem() / 2 ** 30).toFixed(1)} GB; the server takes up to ${opts.memory} GB, the game up to ${clientMaxMb ? `${(clientMaxMb / 1024).toFixed(1)} GB (instance.cfg)` : 'its instance.cfg share'}; the game is ${clients.length ? `running (pid ${clients.map((p) => p.pid).join(', ')})` : 'not running yet'}`);
    if (!clients.length && clientMaxMb && freeGb < opts.memory + HOLD_SPARE_GB + clientMaxMb / 1024) console.log(`note: if the game takes its full ${(clientMaxMb / 1024).toFixed(1)} GB too, memory will be tight`);
    console.log(`preparing ${serverDir(opts)} (full tier, the pack as it is on disk, a flat world)`);
    const prep = await prepare(opts, selection);
    const server = serverDir(opts);
    removeInScratch(opts, path.join(server, 'kubejs', 'server_scripts', PROBE_NAME));
    fs.writeFileSync(path.join(server, 'server.properties'), `${holdProperties(opts, port).join('\n')}\n`);
    const kept = selection.decisions.filter((d) => d.kept).length;
    const putBack = selection.decisions.filter((d) => d.kept && d.pinned).map((d) => d.meta.ids[0]);
    console.log(`${prep.mods.kept} jars (${kept} of the pack's ${selection.decisions.length}${putBack.length ? `, ${putBack.join(', ')} put back for its network channels` : ''}); starting the server, port ${port}, heap ${opts.memory} GB, limit ${opts.timeout} min`);
    const run = await holdServer(opts, versions, java, runDir, port, lock, lockFile, stopFile);

    const r = makeRedactor();
    for (const j of run.joins) r.add(j.name);
    for (const x of run.refused) r.add(lostName(x.who));
    const L = [`# Held server, ${stamp}`, '', 'Written by `tools/headless-test.js hold` (B-121). Player names appear as "player 1", ...', '',
      `- Minecraft ${versions.minecraft}, NeoForge ${versions.neoforge}, Java ${java.major}; full tier, ${prep.mods.kept} jars${putBack.length ? ` (put back: ${putBack.join(', ')})` : ''}; the pack as on disk; flat world; heap ${opts.memory} GB.`,
      `- Address: 127.0.0.1:${port} (bound to this computer only), whitelist off.`,
      `- Up: ${run.doneAfter === null ? `**never** (${run.killed || `exit code ${run.exit}`})` : `"Done" after ${Math.round(run.doneAfter)} s`}.`,
      `- Status ping: ${run.ping ? (run.ping.ok ? `answered in ${run.ping.ms} ms: ${r.redact(describeStatus(run.ping.status))}` : `**failed**: ${run.ping.error}`) : 'not tried (never up)'}.`,
      `- Logins: ${run.joins.length ? run.joins.map((j) => `${r.redact(j.name)} at ${j.at}${j.op ? ', made operator' : ''}`).join('; ') : 'none'}.`,
      `- Refused or dropped connections: ${run.refused.length ? '' : 'none.'}`,
      ...run.refused.map((x) => `  - ${x.at}: ${r.redact(x.line)}`),
      `- Network warnings: ${run.network.length ? '' : 'none.'}`,
      ...run.network.map((x) => `  - ${x.at}: ${r.redact(x.text)}`),
      `- From the game's latest.log: ${run.clientLines.length ? '' : 'nothing about joining.'}`,
      ...run.clientLines.map((x) => `  - ${r.redact(x)}`),
      `- Time: ${Math.round(run.totalSeconds / 60)} min. Stopped because ${run.killed || run.stopReason || `the server exited by itself (code ${run.exit})`}; exit code ${run.exit}.`];
    fs.writeFileSync(path.join(runDir, 'report.md'), L.join('\n') + '\n');
    console.log(`\nreport: ${path.join(runDir, 'report.md')}`);
    console.log(`console output: ${path.join(runDir, 'console.log')}`);
    return run.doneAfter !== null && !run.killed && run.exit === 0 ? 0 : 1;
  } finally {
    const now = readHoldLock(opts);
    if (now && now.toolPid === process.pid) removeInScratch(opts, lockFile);
    if (fs.existsSync(stopFile)) removeInScratch(opts, stopFile);
    handle.release();
  }
}

function holdServer(opts, versions, java, runDir, port, lock, lockFile, stopFile) {
  return new Promise((resolve) => {
    const server = serverDir(opts);
    const args = serverJavaArgs(opts, versions, server);
    const consoleLog = fs.createWriteStream(path.join(runDir, 'console.log'));
    const started = Date.now();
    const child = spawn(java.exe, args, { cwd: server, stdio: ['pipe', 'pipe', 'pipe'] });
    if (opts.slot && child.pid) opts.slot.update({ serverPid: child.pid }); // the slot stays held while its server runs
    child.stdin.on('error', () => {});
    lock.serverPid = child.pid;
    fs.writeFileSync(lockFile, `${JSON.stringify(lock, null, 2)}\n`);
    const result = { doneAfter: null, ping: null, joins: [], refused: [], network: [], clientLines: [], stopSent: false, stopReason: '', killed: null, exit: null };
    const online = new Set();
    const clock = () => new Date().toTimeString().slice(0, 8);
    const send = (text) => {
      try {
        child.stdin.write(`${text}\n`);
      } catch (e) {
        /* the server already went away */
      }
    };
    let stopTimer = null;
    const kill = (why) => {
      if (result.exit !== null || result.killed) return;
      result.killed = why;
      if (process.platform === 'win32') spawnSync('taskkill', ['/PID', String(child.pid), '/T', '/F']);
      else child.kill('SIGKILL');
    };
    const stop = (why) => {
      if (result.stopSent) return;
      result.stopSent = true;
      result.stopReason = why;
      console.log(`[hold ${clock()}] stopping: ${why}`);
      send('stop');
      stopTimer = setTimeout(() => kill('did not stop within 3 minutes of the stop command'), 180000);
    };
    const warnTimer = opts.timeout > 15 ? setTimeout(() => {
      console.log(`[hold ${clock()}] the server stops in 10 minutes (its ${opts.timeout} minute limit)`);
      send(`say This held server stops in 10 minutes (its ${opts.timeout} minute limit)`);
    }, (opts.timeout - 10) * 60000) : null;
    const overall = setTimeout(() => stop(`the ${opts.timeout} minute limit ran out`), opts.timeout * 60000);
    let interrupts = 0;
    const onInterrupt = () => {
      interrupts++;
      if (interrupts === 1) stop('Ctrl+C in its terminal');
      else kill('Ctrl+C pressed twice');
    };
    process.on('SIGINT', onInterrupt);
    process.on('SIGTERM', onInterrupt);
    const tail = makeLogTail(path.resolve(opts.mods, '..', 'logs', 'latest.log'));
    const poll = setInterval(() => {
      if (fs.existsSync(stopFile)) {
        try {
          removeInScratch(opts, stopFile);
        } catch (e) {
          /* stop asked for all the same */
        }
        stop(`asked for by "${STOP_HINT}"`);
      }
      for (const l of tail()) {
        result.clientLines.push(l);
        console.log(`[game] ${l}`);
      }
    }, 1000);
    // Lines typed into this terminal go to the server console.
    let typed = '';
    const onTyped = (chunk) => {
      typed += chunk;
      const lines = typed.split(/\r?\n/);
      typed = lines.pop();
      for (const l of lines.map((x) => x.trim()).filter(Boolean)) {
        if (l === 'stop') stop('"stop" typed into its terminal');
        else send(l);
      }
    };
    if (process.stdin && !process.stdin.destroyed) {
      process.stdin.setEncoding('utf8');
      process.stdin.on('data', onTyped);
      process.stdin.on('error', () => {});
    }

    let buffer = '';
    const onData = (chunk) => {
      consoleLog.write(chunk);
      buffer += chunk;
      const lines = buffer.split(/\r?\n/);
      buffer = lines.pop();
      for (const line of lines) {
        const h = holdLine(line);
        if (!h) continue;
        if (h.kind === 'done' && result.doneAfter === null) {
          result.doneAfter = (Date.now() - started) / 1000;
          // The first ping, sent the moment "Done" printed, was closed unanswered on 2026-12-08 (cause unknown) while
          // one a few seconds later answered in 10 ms: try up to five times, 3 s apart.
          (async () => {
            let p;
            for (let i = 0; i < 5; i++) {
              if (i) await sleep(3000);
              if (result.exit !== null) return { ok: false, error: 'the server exited', tries: i };
              p = await statusPing('127.0.0.1', port);
              p.tries = i + 1;
              if (p.ok) break;
            }
            return p;
          })().then((p) => {
            result.ping = p;
            console.log('');
            console.log(`READY  the held server is up after ${Math.round(result.doneAfter)} s${p.ok ? `; it answers a status ping like the game's server list (${p.ms} ms): ${describeStatus(p.status)}` : `, but the status ping FAILED (${p.tries} tries: ${p.error}); a join may fail too`}`);
            console.log(`  In the game: Multiplayer > Direct Connection > 127.0.0.1:${port}`);
            console.log('  Whoever logs in from this computer is made an operator by this tool once in.');
            console.log(`  Stop it: ${STOP_HINT}  (in another terminal), or type stop here, or press Ctrl+C.`);
            console.log(`  It stops by itself after ${opts.timeout} min. Lines typed here go to the server console.`);
            console.log('');
          });
        } else if (h.kind === 'login') {
          const local = isLocalAddress(h.address);
          online.add(h.name);
          result.joins.push({ name: h.name, at: clock(), op: local });
          if (local) send(`op ${h.name}`);
          console.log(`[hold ${clock()}] ${h.name} logged in${local ? '; made an operator' : ` from ${h.address}, not this computer: NOT made an operator`}`);
        } else if (h.kind === 'lost') {
          const name = lostName(h.who);
          if (online.has(name)) {
            online.delete(name);
            console.log(`[hold ${clock()}] ${name} left (${h.reason})`);
          } else {
            result.refused.push({ at: clock(), who: h.who, line: line.trim() });
            console.log(`[hold ${clock()}] REFUSED: a connection ended before the player got in. The server's line:\n  ${line.trim()}\n  The game's screen and its latest.log hold the full reason ([game] lines here).`);
          }
        } else if (h.kind === 'network') {
          result.network.push({ at: clock(), text: h.text });
          console.log(`[hold ${clock()}] network: ${h.text}`);
        }
      }
    };
    child.stdout.setEncoding('utf8').on('data', onData);
    child.stderr.setEncoding('utf8').on('data', onData);
    child.on('error', (e) => {
      result.error = e.message;
    });
    child.on('close', (code) => {
      result.exit = code;
      result.totalSeconds = (Date.now() - started) / 1000;
      for (const t of [overall, stopTimer, warnTimer]) if (t) clearTimeout(t);
      clearInterval(poll);
      for (const l of tail()) result.clientLines.push(l);
      process.removeListener('SIGINT', onInterrupt);
      process.removeListener('SIGTERM', onInterrupt);
      if (process.stdin) {
        process.stdin.removeListener('data', onTyped);
        process.stdin.pause();
      }
      console.log(`[hold ${clock()}] the server ${result.killed ? `was killed: ${result.killed}` : `stopped (exit code ${code})`}`);
      consoleLog.end(() => resolve(result));
    });
  });
}

// Stops a held server: asks the holding tool through the stop file and waits for it to tidy up. If the tool is gone
// but its server is not, ends that server (only after checking its command line is a NeoForge server's).
async function stopCommand(opts) {
  checkScratch(opts);
  const lockFile = path.join(opts.scratch, HOLD_LOCK);
  const lock = readHoldLock(opts);
  if (!lock) {
    console.log(`no held server (no ${HOLD_LOCK} in ${opts.scratch})`);
    return 0;
  }
  if (lock.unreadable) throw new Error(`${lockFile} can't be read (${lock.unreadable}): if no held server runs (its window is closed), delete it`);
  const alive = holdAlive(lock);
  if (alive.tool) {
    fs.writeFileSync(path.join(opts.scratch, HOLD_STOP), `${new Date().toISOString()}\n`);
    console.log(`asked the held server on port ${lock.port} to stop; waiting while it saves the world (up to 4 minutes)`);
    for (let i = 0; i < 240; i++) {
      await sleep(1000);
      if (!fs.existsSync(lockFile)) {
        const report = lock.runDir ? path.join(lock.runDir, 'report.md') : null;
        const hasReport = Boolean(report && fs.existsSync(report));
        const how = hasReport ? (/^- Time: .*$/m.exec(fs.readFileSync(report, 'utf8')) || [''])[0].replace(/^- /, '') : '';
        const clean = /exit code 0\.$/.test(how) && !/killed|did not stop/.test(how);
        console.log(`${clean ? 'stopped cleanly' : 'it has ended, but NOT cleanly'} after ${i + 1} s${how ? `. ${how}` : hasReport ? '' : ' (it wrote no report: it ended before the server started)'}${hasReport ? `\nreport: ${report}` : ''}`);
        return clean ? 0 : 1;
      }
    }
    console.log(`it has not stopped after 4 minutes (tool pid ${lock.toolPid}, server pid ${lock.serverPid}): look at its terminal, or run "${STOP_HINT}" again`);
    return 1;
  }
  if (alive.server) {
    const p = listJavaProcesses().find((x) => x.pid === lock.serverPid);
    if (p && SERVER_ARGS.test(p.cmd)) {
      console.log(`the holding tool is gone but its server (pid ${lock.serverPid}) is not: ending it`);
      if (process.platform === 'win32') spawnSync('taskkill', ['/PID', String(lock.serverPid), '/T', '/F']);
      else process.kill(lock.serverPid, 'SIGKILL');
    } else {
      console.log(`pid ${lock.serverPid} is no longer the held server (not a NeoForge server's command line): left alone`);
    }
  } else if (pidAlive(lock.toolPid) || pidAlive(lock.serverPid)) {
    console.log(`the lock's pids now belong to other programs (Windows reuses them): left alone`);
  }
  removeInScratch(opts, lockFile);
  console.log(`removed ${HOLD_LOCK}`);
  return 0;
}

// ---------------------------------------------------------------- the whole computer

// Ends a command and what it started.
function endTree(child) {
  if (process.platform === 'win32') spawnSync('taskkill', ['/PID', String(child.pid), '/T', '/F']);
  else {
    try {
      process.kill(-child.pid, 'SIGKILL'); // it leads its own group (detached, below)
    } catch (e) {
      child.kill('SIGKILL');
    }
  }
}

// Also a test client's turn (`client`), which another client may share (tools/headless-slots.js, "a client's turn").
async function wholeCommand(opts) {
  const client = opts.command === 'client' ? { gb: opts.gb, folder: opts.folder } : undefined;
  const title = client ? 'CLIENT TURN' : 'WHOLE COMPUTER';
  checkScratch(opts);
  if (!fs.existsSync(path.join(opts.scratch, MARKER))) throw new Error(`no test server was set up in ${opts.scratch}, so there are no slots to take: run "node tools/headless-test.js setup" first`);
  const stopFile = path.join(opts.scratch, 'slots', `${opts.command}-${process.pid}.stop`);
  removeInScratch(opts, stopFile); // an earlier process may have had this pid
  let end = null; // ends the turn, with the reason
  const ended = new Promise((r) => (end = r));
  let child = null;
  for (const signal of ['SIGINT', 'SIGTERM', 'SIGHUP']) {
    process.on(signal, () => {
      if (turn) end({ why: signal === 'SIGINT' ? 'Ctrl+C' : signal, code: 130, cut: true });
      else process.exit(130); // still waiting: the exit handler takes its ticket and slots back
    });
  }
  let turn = null;
  turn = await slots.acquireAll({ scratch: opts.scratch, wait: opts.wait, noWait: opts.noWait }, { what: `${opts.what} (up to ${opts.minutes} min)`, minutes: opts.minutes, pauses: opts.pauses, first: opts.first, client }, { stopped: () => fs.existsSync(stopFile) });
  const from = Date.now();
  const timers = [];
  try {
    console.log(`${title} HELD since ${turn.since}, for up to ${opts.minutes} min: ${opts.what} (to end it early, create ${stopFile})`);
    if (client) {
      const short = slots.memoryGuard(opts.scratch, turn.id);
      timers.push(setInterval(() => {
        try {
          const why = short();
          if (why) end({ why, code: 1, cut: true });
          turn.keep();
        } catch (e) {
          console.error(`note: the slots could not be looked after just now (${e.message}); next try in a second`);
        }
      }, 1000));
    }
    const overAt = () => end({ why: `its ${opts.minutes} min are over`, code: opts.run ? 1 : 0, cut: true });
    let left = opts.minutes * 60000;
    let since = Date.now();
    let limit = setTimeout(overAt, left);
    timers.push({ clear: () => clearTimeout(limit) });
    // The author's game opened. A command that pauses by itself (--pauses) keeps the turn, its clock standing still; any
    // other has two minutes to end, since what must run alone is worth nothing beside the game.
    const endWatch = game.watch({
      look: () => slots.gameLook(opts.scratch, { small: opts.pauses }),
      onOpen: (s) => {
        console.log(`${s.why}. ${opts.pauses ? 'This turn stands still until it has closed' : `This turn has ${game.GRACE_MS / 60000} minutes to end by itself`}`);
        if (!opts.pauses) return;
        clearTimeout(limit);
        left -= Date.now() - since;
        turn.update({ ends: undefined }); // nobody knows until the game has closed
      },
      onClosed: () => {
        if (!opts.pauses) return;
        console.log('the turn goes on');
        since = Date.now();
        limit = setTimeout(overAt, left);
        turn.update({ ends: new Date(since + left).toISOString() });
      },
      onOver: () => opts.pauses || end({ why: 'the author\'s game opened', code: opts.run ? 1 : 0, cut: true }),
    });
    timers.push({ clear: endWatch });
    timers.push(setInterval(() => fs.existsSync(stopFile) && end({ why: 'its stop file appeared', code: opts.run ? 1 : 0, cut: true }), 1000));
    let closed = Promise.resolve();
    if (opts.run) {
      const env = Object.assign({}, process.env, { [slots.WHOLE_ENV]: turn.id, [slots.BUILD_ENV]: 'whole', ...(client ? { [slots.CLIENT_ENV]: String(client.gb) } : {}) });
      const failed = (e) => {
        child = null;
        end({ why: `its command could not start (${e.message}; a .bat or .cmd needs cmd /c before it)`, code: 2 });
      };
      try {
        child = spawn(opts.run[0], opts.run.slice(1), { stdio: 'inherit', env, detached: process.platform !== 'win32' });
      } catch (e) {
        failed(e); // a .bat or .cmd is refused at once (EINVAL)
      }
      if (child) closed = new Promise((r) => {
        child.on('error', (e) => {
          failed(e);
          r();
        });
        child.on('exit', (code, signal) => {
          child = null;
          end({ why: `its command ended (${signal || `exit code ${code}`})`, code: code === null ? 1 : code });
          r();
        });
      });
    }
    const how = await ended;
    if (how.cut && child) {
      endTree(child);
      await Promise.race([closed, new Promise((r) => timers.push(setTimeout(r, 30000)))]);
    }
    turn.release();
    console.log(`${title} LET GO after ${((Date.now() - from) / 60000).toFixed(1)} min: ${how.why}`);
    return how.code;
  } finally {
    for (const t of timers) t.clear ? t.clear() : clearTimeout(t);
    turn.release();
    removeInScratch(opts, stopFile);
  }
}

// ---------------------------------------------------------------- a place for another program

async function placeCommand(opts) {
  checkScratch(opts);
  if (!fs.existsSync(path.join(opts.scratch, MARKER))) throw new Error(`no test server was set up in ${opts.scratch}, so there are no slots to take: run "node tools/headless-test.js setup" first`);
  const stopFile = path.join(opts.scratch, 'slots', `place-${process.pid}.stop`);
  removeInScratch(opts, stopFile); // an earlier process may have had this pid
  let handle = null;
  let end = null; // ends the place, with the reason
  const ended = new Promise((r) => (end = r));
  for (const signal of ['SIGINT', 'SIGTERM', 'SIGHUP']) {
    process.on(signal, () => {
      if (handle) end({ why: signal === 'SIGINT' ? 'Ctrl+C' : signal, code: 130 });
      else process.exit(130); // still waiting: its ticket is dropped with its process
    });
  }
  const timers = [];
  try {
    handle = await slots.acquireSlot({ scratch: opts.scratch, wait: opts.wait, noWait: opts.noWait }, { kind: 'pack', command: 'hold', place: { minutes: opts.minutes }, reserveGb: opts.memory, what: opts.what }, { stopped: () => fs.existsSync(stopFile) });
    const { started, until } = handle.lock;
    console.log(`PLACE HELD since ${started}, until ${until}: ${opts.what} (${handle.slot}, ${opts.memory} GB; to end it early, create ${stopFile})`);
    timers.push(setTimeout(() => end({ why: `its ${opts.minutes} min are over`, code: 0 }), opts.minutes * 60000));
    timers.push(setInterval(() => fs.existsSync(stopFile) && end({ why: 'its stop file appeared', code: 0 }), 1000));
    const how = await ended;
    handle.release();
    console.log(`PLACE LET GO after ${((Date.now() - Date.parse(started)) / 60000).toFixed(1)} min: ${how.why}`);
    return how.code;
  } finally {
    for (const t of timers) clearTimeout(t);
    if (handle) handle.release();
    removeInScratch(opts, stopFile);
  }
}

// ---------------------------------------------------------------- a series of bare runs

async function seriesCommand(opts) {
  checkScratch(opts);
  if (!fs.existsSync(path.join(opts.scratch, MARKER))) throw new Error(`no test server was set up in ${opts.scratch}, so there are no slots to take: run "node tools/headless-test.js setup" first`);
  const stopFile = path.join(opts.scratch, 'slots', `series-${process.pid}.stop`);
  removeInScratch(opts, stopFile); // an earlier process may have had this pid
  let handle = null;
  let end = null; // ends the command, with the reason
  const ended = new Promise((r) => (end = r));
  for (const signal of ['SIGINT', 'SIGTERM', 'SIGHUP']) {
    process.on(signal, () => {
      if (handle) end({ why: signal === 'SIGINT' ? 'Ctrl+C' : signal, code: 130, cut: true });
      else process.exit(130); // still waiting: its ticket is dropped with its process
    });
  }
  let limit = null;
  let stopWatch = null;
  let wayWatch = null;
  let endWatch = () => {};
  let comeBack = () => {}; // removes the word that the series will be back
  let away = null; // the wait for a slot after it gave way
  let over = false;
  const take = (wait, series) => slots.acquireSlot(wait, { kind: 'bare', command: 'series', heapGb: opts.memory, series, what: opts.what, client: opts.client }, { stopped: () => over || fs.existsSync(stopFile) });
  try {
    handle = await take({ scratch: opts.scratch, wait: opts.wait, noWait: opts.noWait }, { minutes: opts.minutes });
    const from = Date.now();
    const letGo = (why) => {
      if (!handle) return;
      handle.release();
      handle = null;
      clearTimeout(limit);
      endWatch();
      console.log(`SERIES LET GO after ${((Date.now() - from) / 60000).toFixed(1)} min: ${why}`);
    };
    const overAt = () => letGo(`its ${opts.minutes} min are over. The run in progress finishes; later ones of this command queue one by one`);
    let left = opts.minutes * 60000;
    let since = null; // null: its time stands still
    const id = handle.lock.series;
    const go = () => {
      since = Date.now();
      limit = setTimeout(overAt, left);
    };
    const stand = () => {
      clearTimeout(limit);
      if (since) left -= Date.now() - since;
      since = null;
    };
    console.log(`SERIES HELD (${handle.slot}) until ${handle.lock.until}: ${opts.what} (to end it early, create ${stopFile})`);
    go();
    // The author's game: each run makes room and starts again by itself (runServer), so only the time stands still.
    const watchGame = () => game.watch({
      look: () => slots.gameLook(opts.scratch, { small: !opts.client }),
      onOpen: (s) => {
        console.log(`${s.why}. The series stands still until it has closed`);
        stand();
        handle.update({ paused: true });
      },
      onClosed: () => {
        console.log('the series goes on');
        go();
        handle.update({ paused: undefined, until: new Date(since + left).toISOString() });
      },
    });
    endWatch = watchGame();
    const stepAside = async () => {
      stand();
      endWatch();
      endWatch = () => {};
      const held = handle;
      handle = null;
      comeBack = slots.giveWay(opts.scratch, held);
      console.log('SERIES GIVES WAY: a whole turn waits for nothing else. It goes on after that turn');
      try {
        handle = await take({ scratch: opts.scratch, wait: opts.wait || undefined }, { minutes: left / 60000, id });
        console.log(`SERIES GOES ON (${handle.slot}) until ${handle.lock.until}`);
        go();
        endWatch = watchGame();
      } catch (e) {
        if (!e.stopped) console.error(`${e.message}\nthe series is over; later runs of its command queue one by one`);
      } finally {
        comeBack();
      }
    };
    wayWatch = setInterval(() => {
      if (handle && slots.asksToGiveWay(handle)) away = stepAside();
    }, 1000);
    stopWatch = setInterval(() => fs.existsSync(stopFile) && end({ why: 'its stop file appeared', code: 1, cut: true }), 1000);
    let child = null;
    const closed = new Promise((r) => {
      const failed = (e) => {
        child = null;
        end({ why: `its command could not start (${e.message}; a .bat or .cmd needs cmd /c before it)`, code: 2 });
        r();
      };
      try {
        child = spawn(opts.run[0], opts.run.slice(1), { stdio: 'inherit', env: { ...process.env, [slots.SERIES_ENV]: handle.lock.series }, detached: process.platform !== 'win32' });
      } catch (e) {
        failed(e); // a .bat or .cmd is refused at once (EINVAL)
        return;
      }
      child.on('error', failed);
      child.on('exit', (code, signal) => {
        child = null;
        end({ why: `its command ended (${signal || `exit code ${code}`})`, code: code === null ? 1 : code });
        r();
      });
    });
    const how = await ended;
    over = true;
    clearInterval(wayWatch);
    if (how.cut && child) {
      endTree(child);
      await Promise.race([closed, sleep(30000)]);
    }
    await away; // stops at its next look
    letGo(how.why);
    return how.code;
  } finally {
    clearTimeout(limit);
    clearInterval(stopWatch);
    clearInterval(wayWatch);
    endWatch();
    comeBack();
    if (handle) handle.release();
    removeInScratch(opts, stopFile);
  }
}

async function main(argv) {
  const opts = parseArgs(argv);
  if (opts.command === 'run' && opts.bare) return runBare(opts);
  if (opts.command === 'setup') return setup(opts);
  if (opts.command === 'mods') {
    printSelection(loadSelection(opts));
    return 0;
  }
  if (opts.command === 'run') return runCommand(opts);
  if (opts.command === 'hold') return holdCommand(opts);
  if (opts.command === 'stop') return stopCommand(opts);
  if (TURNS.includes(opts.command)) return wholeCommand(opts);
  if (opts.command === 'place') return placeCommand(opts);
  if (opts.command === 'series') return seriesCommand(opts);
  if (opts.command === 'slots') {
    checkScratch(opts);
    if (opts.packSlots !== undefined) console.log(`pack slots capped at ${opts.packSlots}: written to ${slots.writeSettings(opts.scratch, { packSlots: opts.packSlots })}`);
    if (opts.otherGames !== undefined) console.log(`another heavy game: ${opts.otherGames}, written to ${slots.writeSettings(opts.scratch, { otherGames: opts.otherGames })}`);
    if (opts.clients !== undefined) console.log(`test clients at once: ${opts.clients}, written to ${slots.writeSettings(opts.scratch, { clients: opts.clients })}`);
    if (opts.clientBuilds !== undefined) console.log(`builds beside test clients: ${opts.clientBuilds ? 'on' : 'off'}, written to ${slots.writeSettings(opts.scratch, { clientBuilds: opts.clientBuilds })}`);
    if (opts.clientServers !== undefined) console.log(`bare servers beside test clients: ${opts.clientServers ? 'on' : 'off'}, written to ${slots.writeSettings(opts.scratch, { clientServers: opts.clientServers })}`);
    if (opts.tightPairs !== undefined) console.log(`2 GB free beside a pair of test clients while nobody uses the computer: ${opts.tightPairs ? 'on' : 'off'}, written to ${slots.writeSettings(opts.scratch, { tightPairs: opts.tightPairs })}`);
    console.log(slots.status(opts.scratch));
    return 0;
  }
  console.error('usage: node tools/headless-test.js setup|mods|run|hold|stop|slots|whole|client|place|series [options]  (see the top of the file)');
  return 2;
}

if (require.main === module) {
  main(process.argv.slice(2)).then(
    (code) => process.exit(code),
    (e) => {
      console.error(`headless-test: ${e.message}`);
      process.exit(e.gaveUp ? e.exit : 2);
    }
  );
}

module.exports = { readOverrides, FRESH, commandsStopLine, withDropMods, namedRecipeLines, runPort, splitNamedMissing, splitExportMissing, serverJavaArgs, serverDir, describeRun, addTestWorld, testWorldCommands, skippedForAPlayer, skippedLine, parseArgs, parseModList, syncMods, isInside, parseModsToml, readDropLists, selectMods, scanLog, scanKubeLog, resolveIds, compareData, PROBE, serverProperties, editTomlLine, readConfigEdits, applyOverlay, parseCommands, createCommandRunner, snapshotLocal, collectLocal, findClientProcesses, listJavaProcesses, normalisePackPath, parseNameStatus, choosePins, findPins, packView, collectPackIds, scriptRecipeIds, poolLocations, collectTemplateRefs, templateIdOf, packTemplates, resolveTemplates, findVanillaDataJar, prepare, holdProperties, holdLine, isLocalAddress, makeRedactor, lostName, varInt, readVarInt, statusRequest, parseStatusResponse, statusPing, portState, findServerProcesses, makeLogTail, checkNoHold, readHoldLock, holdAlive };
// Apart from the list above: that is one long line, and two branches adding to it always conflict.
Object.assign(module.exports, { checkNoClient, takeSlotNoClient, inSlotAgain, runServer });
Object.assign(module.exports, { nestedModIds });
Object.assign(module.exports, { packParts });
Object.assign(module.exports, { readServerLog, bareInSlot });
Object.assign(module.exports, { GATES, TEST_DIM, TEST_FILES }); // for tools/server-names.js
Object.assign(module.exports, { clientFolder });
Object.assign(module.exports, { wholeCommand });
