// Lays what an opening through the door left behind beside what a normal opening leaves: the running world's ids, tags, recipes
// and settings, the save on the disk, and the chat. README.md, "The door".
//   node saves.js <folder with the .txt files of Digest>
//   node saves.js --self-test      each kind of fault planted in good results must be found, alone
'use strict';
const fs = require('fs');
const path = require('path');

const NORMAL = ['normal1', 'normal2', 'normal3'];
const PLAYED = ['door', 'again', 'short', 'late'];
// chosen and given up: the world before they were copied is the measure. The first had its player waiting in it when the page for a
// new world closed it, so the game counts them as having left once more, as after any opening. It is chosen once before that and given up
// at once: if its player has just come in by then, that counts too. So it does for the second, which is given up for another as early
const UNTOUCHED = ['givenup', 'switched'];
// What two openings of the same save differ in by themselves: clocks, the land made meanwhile, where the player ended up.
const CLOCKS = [
  /^level\/Data\/(LastPlayed|Time|DayTime|DataPacks|WanderingTrader|ServerBrands|rainTime|thunderTime|clearWeatherTime)/,
  /^(level\/Data\/Player|player)\/(Pos|Motion|Rotation|foodExhaustionLevel|foodSaturationLevel|foodTickTimer|OnGround|FallDistance|HurtTime|HurtByTimestamp|Fire|SleepTimer|TimeSinceRest|XpSeed|LastDeathLocation|active_effects\/\d+\/duration|NeoForgeData\/PlayerPersisted\/BalmData\/LastGroundedPos)/,
  /^file (.*\/)?(region|entities|poi)\//,
  /^stats\/.*\/minecraft:custom\/minecraft:(play_time|total_world_time|time_since_death|time_since_rest|walk_one_cm|fall_one_cm|walk_on_water_one_cm|walk_under_water_one_cm|swim_one_cm|sneak_time)/,
  /^([^/]+\/)*data\/raids(_end)?\.dat\/data\/Tick = /,
];
const clock = (l) => CLOCKS.some((r) => r.test(l));
// The player's own clock. It goes with the time they played, which the game counts too: a world that ran longer after the door may be further on, but only by that. At 12,000 it begins again with 0.
const ROUND = 12001;
const OWN_CLOCK = /^((?:level\/Data\/Player|player)\/warden_spawn_tracker\/ticks_since_last_warning) = (\d+)$/;
const played = (lines) => lines.reduce((sum, l) => sum + Number((/^stats\/.*\/minecraft:custom\/minecraft:play_time = (\d+)$/.exec(l) || [])[1] || 0), 0);
/** Each own clock as it would stand if this one had been played as long as the other. One that stands as before belongs to a player who wasn't there. */
const asLong = (lines, other, before) => { const by = played(lines) - played(other), stood = new Set(before); return lines.map((l) => { const m = OWN_CLOCK.exec(l); return m && !stood.has(l) ? `${m[1]} = ${((m[2] - by) % ROUND + ROUND) % ROUND}` : l; }); };
const closeTo = (l, others) => { const m = OWN_CLOCK.exec(l); return !!m && others.some((o) => { const n = OWN_CLOCK.exec(o); const apart = n && Math.abs(n[2] - m[2]); return n && n[1] === m[1] && Math.min(apart, ROUND - apart) <= 20; }); };
// How far the game's dice for loot are: they go on with every fruit that falls and every creature that dies, so with the time a world runs. None may be lost, and nothing else in that file changes: a chest's dice, say, are thrown by a player.
const DICE = /^(data\/random_sequences\.dat\/data\/sequences\/[^:/]+:(?:blocks|entities|trees)\/.+\/source) = /;
function dice(lines, before) {
  const known = new Set(before.map((l) => (DICE.exec(l) || [])[1]).filter(Boolean));
  return lines.flatMap((l) => { const m = DICE.exec(l); return !m ? [l] : known.has(m[1]) ? [m[1] + ' = thrown'] : []; });
}
// A recipe that comes out with another sum at each ordinary opening has a text that isn't steady (Supplementaries Squared's heavy key, which makes up an ID): of it only that it is there, and its kind, can be compared.
// The same goes for an advancement, a loot table or an entry of a registry.
const RECIPE = /^(recipe \S+ \S+|advancement \S+|holds \S+ \S+|order \S+) ([0-9a-f]+)$/;
function steady(lists) {
  const sums = new Map(), unsteady = new Set();
  for (const l of lists.flat()) { const m = RECIPE.exec(l); if (!m) continue; if (!sums.has(m[1])) sums.set(m[1], m[2]); else if (sums.get(m[1]) !== m[2]) unsteady.add(m[1]); }
  return (lines) => lines.map((l) => { const m = RECIPE.exec(l); return m && unsteady.has(m[1]) ? m[1] : l; });
}
// The game keeps a player's attributes without an order, and may turn it round each time it reads and stores them: here each goes by its name.
const PLACE = /^((?:level\/Data\/Player|player)\/attributes\/)(\d+)(\/.*)$/;
function byName(lines) {
  const names = new Map();
  for (const l of lines) { const m = PLACE.exec(l), id = m && /^\/id = (.*)$/.exec(m[3]); if (id) names.set(m[1] + m[2], id[1]); }
  return lines.map((l) => { const m = PLACE.exec(l); return m && names.has(m[1] + m[2]) ? m[1] + names.get(m[1] + m[2]) + m[3] : l; });
}
// Opened beside the castle, closed for want of memory, and opened again in the ordinary way: that one may have been left once more, and the game counts it. No other world, no other player, and no more than one.
const LEFT = /^(stats\/.*\/minecraft:custom\/minecraft:leave_game) = (\d+)$/;
function leftTwice(lines, normal, most = 1) {
  const usual = new Map(normal.map((l) => LEFT.exec(l)).filter(Boolean).map((m) => [m[1], Number(m[2])]));
  let once = false;
  return lines.map((l) => { const m = LEFT.exec(l); const more = m ? Number(m[2]) - usual.get(m[1]) : 0; if (!m || once || !(more >= 1 && more <= most)) return l; once = true; return `${m[1]} = ${usual.get(m[1])}`; });
}
// Who goes through walks on, as far beside their last place as they came through beside the middle of the door. The game counts the first bit, before the feet are down, as flown.
const FLOWN = /^stats\/.*\/minecraft:custom\/minecraft:fly_one_cm = (\d+)$/;
const stepped = (lines) => lines.filter((l) => { const m = FLOWN.exec(l); return !m || m[1] > 100; });
// The pack's day goes at half speed, so after an odd number of ticks half a tick of the day is left over, and NeoForge keeps it. Every other opening has it, by chance. It may differ if the day has gone on by just as much as the world's own clock says.
const STILL = 'level/Data/GameRules/doDaylightCycle = false';
const HALF = /^level\/Data\/neoDayTimeFraction = /;
const level = (lines, key) => Number((lines.map((l) => /^level\/Data\/(\w+) = (-?[\d.]+)[Lf]?$/.exec(l)).find((m) => m && m[1] === key) || [])[2]);
function dayGoesOn(lines, before) {
  const by = (key) => level(lines, key) - level(before, key), told = level(lines, 'neoDayTimePerTick'), speed = told < 0 ? 1 : told; // -1: a tick of the day for each of the world's, as the game has it
  const stands = lines.includes(STILL);
  const fits = Math.abs(by('DayTime') + by('neoDayTimeFraction') - by('Time') * (stands ? 0 : speed)) < 0.01;
  return lines.map((l) => (HALF.test(l) && fits ? 'level/Data/neoDayTimeFraction = as long as the world ran' : l));
}
// A datapack's function that sets itself anew every second: when it runs next goes with the world's own clock, so a world that ran longer has a later one. One that is set for later than that stands where it stood.
const NEXT_RUN = /^(level\/Data\/ScheduledEvents\/\d+\/TriggerTime) = (\d+)L$/;
function timers(lines) {
  const time = level(lines, 'Time');
  return lines.map((l) => { const m = NEXT_RUN.exec(l), d = m && m[2] - time; return m && d > 0 && d <= 20 ? m[1] + ' = within a second' : l; });
}
/** What a line is about, without its value and without the moment an advancement was reached. */
const about = (l) => l.slice(2).split(' = ')[0];
const plain = (l) => (/^advancements\/.*\/criteria\//.test(l) ? l.split(' = ')[0] : l);

function differences(a, b, ignore = () => false) {
  const x = a.map(plain), y = b.map(plain), A = new Set(x), B = new Set(y);
  return [...x.filter((l) => !B.has(l) && !ignore(l) && !closeTo(l, y)).map((l) => '- ' + l), ...y.filter((l) => !A.has(l) && !ignore(l) && !closeTo(l, x)).map((l) => '+ ' + l)];
}

// Said by Immersive Portals when the heap runs full, in ordinary openings too. The trial's heap is small and holds many worlds in one sitting.
const SMALL_HEAP = 'chat [Immersive Portals] Memory seems not enough.';
// Said by Immersive Portals each time the shaders go on: at the first world of a start, and in "again", where the trial switches them off and on. Once there, and nowhere else.
const SHADERS_ON = 'chat [Immersive Portals] The current shaderpack is incompatible';
// Load My F***ing Tags said it in every world from World Preview's first map on: the server that draws it knows no commands, so functions fail
// there, and the mod remembered that until the game ended. Faetouched Fixes 1.40.2 (world_preview_cooked_tags) ends that. The worlds here have whole tags.
const COOKED = 'chat [Load My F***ing Tags]: It seems that some tags are a bit cooked.';
const withoutOne = (lines, start) => { const i = lines.findIndex((l) => l.startsWith(start)); return lines.filter((_, k) => k !== i); };

/** texts: { name: [line] }. pack: mods have clocks of their own, and what normal openings differ in is not held against the door. */
function judge(texts, pack) {
  const out = [], say = (ok, name, more) => out.push({ ok: !!ok, name, more: typeof more === 'string' ? more : JSON.stringify(more) });
  const even = steady(NORMAL.map((n) => texts['tables-' + n] || [])), T = (n) => even(texts['tables-' + n] || []), C = (n) => {
    const l = texts['chat-' + n] && texts['chat-' + n].filter((x) => !x.startsWith(SMALL_HEAP));
    const m = l && l.filter((x) => !x.startsWith(COOKED)); // that has a fact of its own
    return m && n === 'again' ? withoutOne(m, SHADERS_ON) : m;
  };
  const raw = (n) => texts['saved-' + n] || [], S = (n) => {
    const l = dayGoesOn(timers(dice(byName(asLong(raw(n), raw(UNTOUCHED.includes(n) ? 'source' : 'normal1'), raw('source'))), raw('source'))), raw('source'));
    return n === 'late' ? leftTwice(l, raw('normal1')) : n === 'door' || n === 'again' ? stepped(l) : l;
  };
  const cooked = [...NORMAL, ...PLAYED].filter((n) => (texts['chat-' + n] || []).some((x) => x.startsWith(COOKED)));
  say(!cooked.length, 'no world is told of cooked tags, after a map was drawn neither', cooked);
  const planted = differences(T('normal1'), T('planted-setting'));
  say(T('normal1').length > 1000 && planted.length === 2, 'control: one setting changed on purpose is found', planted.slice(0, 8));
  const own = new Set();
  for (const n of NORMAL.slice(1)) for (const l of [...differences(T('normal1'), T(n)), ...differences(S('normal1'), S(n), clock)]) own.add(about(l));
  say(T('normal2').length > 1000 && T('normal3').length > 1000 && S('normal2').length > 100 && S('normal3').length > 100 && own.size < (pack ? 80 : 1), 'the normal openings are nearly alike', NORMAL.filter((n) => !T(n).length || !S(n).length).map((n) => `${n} was not written; `).join('') + `${own.size}: ${[...own].slice(0, 80).join('; ')}`);
  const strange = (l) => !own.has(about(l));
  for (const n of PLAYED) {
    const a = differences(T('normal1'), T(n)).filter(strange), b = differences(S('normal1'), S(n), clock).filter(strange);
    say(T(n).length > 1000 && !a.length, `${n}: ids, tags, recipes and settings as in a normal opening`, a.slice(0, 8));
    say(S(n).length > 100 && !b.length, `${n}: the save on the disk as after a normal opening`, b.slice(0, 60));
    const said = C(n) && C('normal1') ? differences(C('normal1'), C(n)) : ['not written'];
    say(!said.length, `${n}: the chat reads as after a normal opening`, said.slice(0, 6));
    // late was opened a second time, and may stay open as long as it likes
    const older = played(raw(n)) - Math.max(...NORMAL.map((k) => played(raw(k))));
    const waited = n === 'door' || n === 'again';
    if (n !== 'late') say(played(raw(n)) > 0 && (waited ? older > 40 : older <= 40), waited ? `${n}: the player lived on while they waited` : `${n}: the player is as old as after a normal opening`, `${older} ticks more than after a normal opening`);
  }
  for (const n of UNTOUCHED) {
    const b = differences(S('source'), leftTwice(S(n), raw('source'), n === 'givenup' ? 2 : 1), clock).filter(strange);
    say(S(n).length > 100 && !b.length, `${n}: a world that was given up is as it was before`, b.slice(0, 12));
  }
  return { rows: out, own: [...own] };
}

// ---------------------------------------------------------------- a world read on a thread of Wicket's own

const READ = { read1: "on Wicket's thread", read2: "in the game's own way", read3: "in the game's own way", read4: "on Wicket's thread", next: 'after another was given up while it was read', escape: 'with Escape pressed meanwhile', broken: 'after a mod had failed in it' };
const KINDS = ['id', 'tag', 'key', 'reloadable', 'recipe', 'order', 'advancement', 'holds', 'function', 'config'];

/** In the whole pack the worlds of a start are these. */
const OF_A_START = { all: () => true, read: (n) => /^read/.test(n), 'read-cut': (n) => !/^read/.test(n) };

/** texts: the tables of ReadPart. Three ordinary openings say what differs by itself. */
function judgeRead(texts, played = 'all') {
  const out = [], say = (ok, name, more) => out.push({ ok: !!ok, name, more: typeof more === 'string' ? more : JSON.stringify(more) });
  const raw = (n) => texts['tables-' + n] || [], even = steady(NORMAL.map(raw)), T = (n) => even(raw(n)), first = T('normal1');
  const sums = raw('normal1').filter((l) => RECIPE.test(l)).length, left = first.filter((l) => RECIPE.test(l)).length, untold = first.filter((l) => l.startsWith('untold ')).length;
  const count = Object.fromEntries(KINDS.map((k) => [k, first.filter((l) => l.startsWith(k + ' ')).length]));
  say(['tag', 'recipe', 'advancement', 'holds'].every((k) => count[k] > 0) && left > sums * 0.99 && untold < sums * 0.01, 'nearly all that is read can be compared', `${JSON.stringify(count)}; ${sums - left} of ${sums} entries have another text at each ordinary opening, and ${untold} can't be told`);
  const own = new Set(NORMAL.slice(1).flatMap((n) => differences(first, T(n))).map(about)), strange = (l) => !own.has(about(l));
  say(NORMAL.every((n) => raw(n).length > 1000) && own.size < 20, 'the ordinary openings are nearly alike', `${own.size}: ${[...own].slice(0, 20).join('; ')}`);
  const lost = differences(first, T('planted')).filter(strange);
  if (played !== 'read-cut') say(lost.length <= 4 && lost.some((l) => l.startsWith('- recipe ')) && lost.some((l) => l.startsWith('- advancement ')), 'control: a recipe and an advancement that a mod lost while it was read are found', lost.slice(0, 8));
  for (const [n, how] of Object.entries(READ).filter(([n]) => OF_A_START[played](n))) {
    const d = differences(first, T(n)).filter(strange);
    say(raw(n).length > 1000 && !d.length, `${n}, read ${how}: it holds the same as after an ordinary opening, entry by entry`, raw(n).length ? `${d.length}: ${d.slice(0, 10).join('; ')}` : 'not written');
  }
  return out;
}

function goodRead() {
  const all = Array.from({ length: 1200 }, (_, i) => `id block a:${i} ${i}`).concat('tag item a:b 3 77aa', 'key biome a:b', 'config x y = true', 'function a:f', 'order a:craft 12ab');
  for (let i = 0; i < 300; i++) all.push(`recipe a:r${i} x.Shaped ${(i + 9).toString(16)}`, `advancement a:a${i} ${(i + 7).toString(16)}`, `holds a:loot_table a:l${i} ${(i + 5).toString(16)}`);
  const t = {};
  [...NORMAL, 'planted', ...Object.keys(READ)].forEach((n, i) => { t['tables-' + n] = [...all, `recipe b:key x.Shapeless ${(0x1234567 * (i + 1)).toString(16)}`].filter((l) => n !== 'planted' || !/ a:[ra]4 /.test(l)); });
  return t;
}

const READ_FAULTS = {
  'a recipe lost': (t) => { t['tables-read1'] = t['tables-read1'].filter((l) => !l.includes(' a:r7 ')); },
  'an unsteady recipe lost': (t) => { t['tables-read1'] = t['tables-read1'].filter((l) => !l.includes('b:key')); },
  'a recipe that changed': (t) => { t['tables-read4'] = t['tables-read4'].map((l) => l.replace(/^(recipe a:r7 .*) .*$/, '$1 ffff')); },
  'recipes in another order': (t) => { t['tables-read4'] = t['tables-read4'].map((l) => l.replace('12ab', '12ac')); },
  'an advancement that changed': (t) => { t['tables-read1'] = t['tables-read1'].map((l) => l.replace(/^(advancement a:a7) .*$/, '$1 ffff')); },
  'a loot table that changed': (t) => { t['tables-next'] = t['tables-next'].map((l) => l.replace(/^(holds a:loot_table a:l7) .*$/, '$1 ffff')); },
  'a tag with another thing in it': (t) => { t['tables-read1'] = t['tables-read1'].map((l) => l.replace('77aa', '77ab')); },
  'an entry of a registry more': (t) => { t['tables-escape'].push('key biome a:c'); },
  'a function lost': (t) => { t['tables-broken'] = t['tables-broken'].filter((l) => l !== 'function a:f'); },
  'a world that was not written': (t) => { delete t['tables-read3']; },
  'the planted loss is not there': (t) => { t['tables-planted'] = t['tables-normal1']; },
  'nothing that can be compared': (t) => { NORMAL.forEach((n, k) => { t['tables-' + n] = t['tables-' + n].map((l) => l.replace(/^(advancement a:a[1-6]\d?) .*$/, '$1 ' + (k + 1))); }); },
};

function reportRead(dir, played) {
  const rows = judgeRead(read(dir), played);
  for (const x of rows) console.log(`${x.ok ? 'ok  ' : 'FAIL'} ${x.name}: ${x.more}`);
  return rows.filter((x) => !x.ok).length;
}

// ---------------------------------------------------------------- the log

const COMPLAINT = /moved wrongly|moved too quickly|\/FATAL\]|Wicket: .*(could not|failed|is lost|spoke to the world|found no place)/;
// the trial makes the player swing in the castle, to see that it is stopped
const PLANTED = /Wicket: something in the castle spoke to the world beside it and was stopped: ServerboundSwingPacket/;
// Copycats+ puts its 45 blocks into EMI's list whenever its settings arrive or are read, and fails while EMI holds the list closed. In ordinary openings too, by chance: FATAL is that same failure in a task of the game's.
// AStages asks EMI for its list while EMI still fills it on a thread of its own. EMI makes that list anew once it is done.
const KNOWN = /UnsupportedOperationException[\s\S]*CopycatsEMI\.refreshItemList|ConcurrentModificationException[\s\S]*EmiStackList\.bakeFiltered[\s\S]*astages\.AInternalPlugin/;

// AStages' one stopwatch, left running by an error: from then on nobody gets into a world. The trial leaves it so on purpose, and Faetouched Fixes 1.38.0 makes it harmless.
const STOPWATCH = /This stopwatch is already running/;

// Two servers and one game: a mod that cleans up when one of them stops may break the other, and it says so in its own words. The pack
// writes some 2,000 errors in a good run too, so what counts is a kind of error that no ordinary opening of the same run shows.
// These belong to the door and do no harm:
const ONLY_HERE = [
  /\[FTB Teams\/[^\]]*\]: Local player id .* was not found in the known players list/, // the castle knows its player by another ID, and has no teams
  /\[iPortal\/[^\]]*\]: Reset the client stable timer/, // the world's clock isn't the castle's
  /Called in a non-server-main[\s\S]*world_preview/, // World Preview closes the stand-in it draws with on a thread of its own; Immersive Portals says so without Wicket too
  /^\[[^\]]*\] \[pool-\d+-thread-\d+\/ERROR\] \[net\.minecraft\.server\.ServerFunctionLibrary/, // World Preview's stand-in knows no commands. A world reads its functions on other threads
  /\[EMI\/\]: (Comparison threw an exception[\s\S]*JemiPlugin\.runtime|Critical error occured during reload[\s\S]*client\.level)" is null|\[EMI\/\]: \[EMI\] World is null/, // the world was left while EMI still filled its list, and JEI had stopped already. Any world left within its first seconds can show it
  /(Exception caught in connection|for debugging only)[\s\S]*(ClosedChannelException|ClientboundLoginDisconnectPacket)/, // the world was given up while its player was still on the way in
];
// EMI fills its book on a thread of its own, and between a world that the player leaves and the castle the game has no land to ask. What it lacks then
// it reads once more after a step back in, and "EMI holds as much" below is strict about that.
const LEAVES = /Wicket: the player leaves the world through the door/, ARRIVED = /Wicket: the (castle has the player back|player is back in the hall|player went through the door)/, NO_LAND = /\/ERROR\] \[EMI\/\]: (Exception (loading plugin|thrown adding)|Critical error occured during reload)/,
  NO_LAND_FOR_A_THING = /^\[[^\n]*\/ERROR\] \[EMI\/\]: (Stack threw error while baking|Exception loading late recipes)[^\n]*\r?\njava\.lang\.NullPointerException/;
// and what other mods say of it in their own words, when EMI asks them for their pages just then
const NO_LAND_IN_THEIR_WORDS = /^\[[^\n]*\/ERROR\] \[[^\n]*\r?\njava\.lang\.NullPointerException[^\n]*level" is null[\s\S]*dev\.emi\.emi\.runtime\.EmiReloadManager/;
const HEAD = /^\[[^\]]*\] \[[^\]]*\/(\w+)\] \[([^\]]*)\]: ?(.*)$/;
const ids = (s) => s.replace(/[0-9a-f]{8}-[0-9a-f-]{27}/g, '#').replace(/-?\d+(\.\d+)?/g, '#');
/** What an entry complains of, without its numbers: who said it, the words, the error and the first place in a mod's code. Null for one that is no error. */
function errorKind(entry) {
  const lines = entry.split(/\r?\n/), m = HEAD.exec(lines[0]), places = lines.filter((l) => /^\s+at /.test(l));
  if (!m || (!/ERROR|FATAL/.test(m[1]) && !places.length)) return null;
  const error = lines.slice(1).find((l) => /^(Caused by: )?[\w.$]+(Exception|Error)\b/.test(l)) || '';
  const place = places.find((l) => !/^\s+at (java|jdk|sun|net\.minecraft|net\.neoforged|TRANSFORMER\/(minecraft|neoforge))/.test(l)) || '';
  return [m[1], m[2], ids(m[3]).slice(0, 150), ids(error).slice(0, 110), ids(place.trim()).slice(0, 120)].filter(Boolean).join(' | ');
}

const entriesOf = (text) => text.split(/\r?\n(?=\[\d\d\w{3}\d{4} )/);
/**
 * What EMI held in each world of a start, in their order, when it was left. Nothing for one that was left before EMI was done.
 * In the part "back" they are in most worlds for two seconds (`brief`). Just Enough Structures has no rows yet then, and has EMI read again once they are there.
 */
function emiHeld(text) {
  const held = [];
  let kind = '', recipes = '', items = '', brief = false;
  for (const e of entriesOf(text)) {
    const head = e.split(/\r?\n/)[0], step = (/STEP \d+ (.*)$/.exec(head) || [])[1] || '';
    if (/^leave /.test(step) && kind) { held.push({ world: step.slice(6), crossed: kind === 'crossed', brief, holds: recipes && items ? `${recipes} recipes and ${items} things` : '' }); kind = ''; }
    else if (/^open |^go through$|^through the door: /.test(step)) { kind = step.startsWith('open ') ? 'ordinary' : 'crossed'; brief = step.startsWith('through the door: '); recipes = items = ''; }
    else if (/\[EMI\] Starting EMI reload/.test(head)) recipes = items = '';
    recipes = (/\[EMI\] Baked (\d+) recipes in/.exec(head) || [])[1] || recipes;
    items = (/, (\d+) total stacks$/.exec(head) || [])[1] || items;
  }
  return held;
}

/** What the log says against the two worlds. And EMI must hold as much in every world as in the game's first: until Faetouched Fixes 1.40.2 (copycats_idle_refresh) Copycats+'s 45 blocks were missing from the second one on. */
function judgeLog(text) {
  const entries = entriesOf(text), said = [], held = emiHeld(text), first = held.find((h) => !h.crossed && h.holds);
  let beside = false, compared = false, between = false;
  const usual = new Set(), here = new Map();
  for (const e of entries) {
    const head = e.split(/\r?\n/)[0], step = /STEP \d+ (.*)$/.exec(head);
    if (step && /^(until in the room|choose |go through)/.test(step[1])) beside = true;
    else if (step && /^(open .* as always|without the castle)$/.test(step[1])) { beside = false; compared = true; }
    if (LEAVES.test(head)) between = true;
    else if (ARRIVED.test(head)) between = false;
    if ((COMPLAINT.test(head) && !PLANTED.test(head) && !KNOWN.test(e)) || STOPWATCH.test(e)) said.push(head);
    else {
      const error = errorKind(e);
      if (error && !beside) usual.add(error);
      else if (error && !(between && (NO_LAND.test(head) || NO_LAND_FOR_A_THING.test(e) || NO_LAND_IN_THEIR_WORDS.test(e))) && !PLANTED.test(head) && !KNOWN.test(e) && !ONLY_HERE.some((r) => r.test(e))) here.set(error, (here.get(error) || 0) + 1);
    }
  }
  const strange = [...here].filter(([k]) => !usual.has(k));
  return [
    { ok: !!text && !said.length, name: 'the log holds no complaint about the two worlds', more: said.slice(0, 6).map((l) => l.slice(0, 220)).join(' | ') },
    // a start that opens no world as always has nothing to lay it against
    ...(compared ? [{ ok: !strange.length, name: 'beside the castle and after it no kind of error that ordinary openings lack', more: strange.slice(0, 8).map(([k, n]) => `${n} times ${k}`).join(' || ') }] : []),
    ...(first ? [{ ok: held.some((h) => h.crossed) && held.every((h) => h.holds === first.holds || (!h.holds && (!h.crossed || h.brief))), name: "EMI holds as much in every world as in the game's first", more: held.map((h) => `${h.world}: ${h.holds || 'nothing'}`).join('; ') }] : []),
  ];
}

function goodLog() {
  const l = (s) => `[31Dec2026 04:00:00.000] [Render thread/INFO] [x/]: ${s}`, emi = (n) => [l(`[EMI] Baked 100 recipes in 5ms`), l(`Baked 0 groups with 0 selectors, ${n} total stacks`)];
  const copycats = (head) => [head, 'java.lang.UnsupportedOperationException: null', '\tat com.copycatsplus.copycats.compat.recipe_viewers.CopycatsEMI.refreshItemList(CopycatsEMI.java:40)'];
  const said = (who, text) => `[31Dec2026 04:00:00.000] [Render thread/ERROR] [${who}/]: ${text}`;
  const astages = ['java.util.ConcurrentModificationException: null', '\tat dev.emi.emi.registry.EmiStackList.bakeFiltered(Mixins:272)', '\tat com.alessandro.astages.AInternalPlugin.onClientReload(AInternalPlugin.java:72)'];
  const leftEarly = [said('EMI', 'Comparison threw an exception, disabling'), 'java.lang.NullPointerException: Cannot invoke "x.getIngredientManager()" because "dev.emi.emi.jemi.JemiPlugin.runtime" is null',
    said('EMI', 'Critical error occured during reload:'), 'java.lang.NullPointerException: Cannot invoke "ClientLevel.registryAccess()" because "client.level" is null', said('EMI', '[EMI] World is null')];
  const preview = ['[31Dec2026 04:00:00.000] [pool-7-thread-1/ERROR] [net.minecraft.server.ServerFunctionLibrary/]: Failed to load function a:b', 'java.lang.IllegalArgumentException: Unknown or incomplete command'];
  // one that ordinary openings show too, with another number, and those that belong to the door
  const door = [said('a.loot', 'no table 77'), said('FTB Teams', 'Local player id 1 was not found in the known players list [2]!'), said('net.minecraft.network.Connection', 'Exception caught in connection'), 'java.nio.channels.ClosedChannelException: null', '\tat io.netty.channel.local.LocalChannel.doWrite(LocalChannel.java:1)'];
  return [l('STEP 1 open normal1 as always'), said('a.loot', 'no table 5'), ...emi(90), l('STEP 2 leave normal1'), l('STEP 3 open normal2 as always'), ...copycats('[31Dec2026 04:00:00.000] [Render thread/ERROR] [x/FATAL]: Error executing task on Client'), ...emi(90), l('STEP 4 leave normal2'),
    l('STEP 5 until in the room, before the door'), ...door, ...preview, ...leftEarly, l('Wicket: the player leaves the world through the door; its last picture took 5 ms'), said('EMI', 'Exception loading plugin provided by a_mod'), 'java.lang.NullPointerException: level must not be null.', said('EMI', 'Stack threw error while baking'), 'java.lang.NullPointerException: null', said('EMI', 'Exception loading late recipes for plugins: '), 'java.lang.NullPointerException: Cannot invoke "ClientLevel.registryAccess()" because "level" is null', said('EMI', 'Critical error occured during reload:'), 'java.lang.NullPointerException: Cannot invoke "RecipeHolder.id()" because "recipeHolder" is null', l('Wicket: the castle has the player back, 1900 ms after they left the world'), l('Wicket: something in the castle spoke to the world beside it and was stopped: ServerboundSwingPacket'), ...emi(7), l('STEP 5 go through'), l('Wicket: a mod failed on what had waited for the player'), ...astages, ...copycats(l('Wicket: a mod failed on what had waited for the player')), ...emi(90), l('STEP 6 leave door')];
}

function read(dir) {
  const texts = {};
  for (const n of fs.existsSync(dir) ? fs.readdirSync(dir) : []) if (n.endsWith('.txt')) texts[n.slice(0, -4)] = fs.readFileSync(path.join(dir, n), 'utf8').split(/\r?\n/).filter(Boolean);
  return texts;
}

/** Who waits behind the door lives on there, so these are older, also the one whose world was given up. */
const lived = (n, i) => (n === 'late' ? 174 : n === 'door' || n === 'again' ? 200 + i : n === 'givenup' ? 60 + i : i);

function good(pack) {
  const table = Array.from({ length: 1200 }, (_, i) => `id block a:${i} ${i}`).concat('config x y = true', 'recipe a:cake x.Shaped 11aa22bb');
  const saved = Array.from({ length: 120 }, (_, i) => `player/Inventory/${i} = ${i}`).concat('level/Data/Time = 5', 'advancements/u.json/minecraft:story/root/criteria/x = "2026-01-01"', 'stats/u.json/stats/minecraft:custom/minecraft:jump = 0', 'data/raids.dat/data/NextAvailableID = 1');
  const t = { 'tables-planted-setting': [...table.map((l) => l.replace('y = true', 'y = false')), 'recipe b:key x.Shapeless abc'] };
  [...NORMAL, ...PLAYED, ...UNTOUCHED, 'source'].forEach((n, i) => {
    t['tables-' + n] = [...table, `recipe b:key x.Shapeless ${(0x1234567 * (i + 1)).toString(16)}`];
    t['saved-' + n] = [...saved.map((l) => l.replace('Time = 5', 'Time = ' + i).replace('2026-01-01', '2026-01-0' + (i % 9 + 1)))];
    // the order of the two is turned round in every other world
    const [a, b] = i % 2 ? [1, 0] : [0, 1];
    t['saved-' + n].push(...['a:trees/oak', 'a:entities/squid'].slice(n === 'source' ? 1 : 0).map((x) => `data/random_sequences.dat/data/sequences/${x}/source = [L;${i}L]`), 'data/random_sequences.dat/data/salt = 5',
      'stats/v.json/stats/minecraft:custom/minecraft:leave_game = 3', 'stats/v.json/stats/minecraft:custom/minecraft:play_time = 9000', `stats/u.json/stats/minecraft:custom/minecraft:play_time = ${500 + lived(n, i)}`,
      'player/warden_spawn_tracker/ticks_since_last_warning = 4346', `player/warden_spawn_tracker/ticks_since_last_warning = ${463 + lived(n, i)}`, `player/attributes/${a}/base = 3.0d`, `player/attributes/${a}/id = a:near`, `player/attributes/${b}/base = 4.5d`, `player/attributes/${b}/id = a:far`,
      `stats/u.json/stats/minecraft:custom/minecraft:leave_game = ${n === 'givenup' && pack ? 5 : n === 'late' || n === 'givenup' || n === 'switched' && pack ? 4 : 3}`, `level/Data/ScheduledEvents/0/TriggerTime = ${i + 1 + i * 7 % 20}L`, 'level/Data/ScheduledEvents/1/TriggerTime = 90000L', `DIM1/data/raids_end.dat/data/Tick = ${700 + i}`);
    t['chat-' + n] = ['chat Welcome', ...(n === 'late' ? [SMALL_HEAP + ' If you experience GC lag'] : n === 'again' ? [SHADERS_ON + ' with it'] : [])];
    t['saved-' + n].push(...(pack ? [`level/Data/DayTime = ${Math.floor(i / 2)}L`, `level/Data/neoDayTimeFraction = ${i % 2 / 2}f`, 'level/Data/neoDayTimePerTick = 0.5f'] : [`level/Data/DayTime = ${i}L`, 'level/Data/neoDayTimeFraction = 0.0f', 'level/Data/neoDayTimePerTick = -1.0f']));
    if (n === 'door') t['saved-' + n].push('stats/u.json/stats/minecraft:custom/minecraft:fly_one_cm = 27');
    if (pack) t['saved-' + n].push('player/somemod/clock = ' + i);
  });
  return t;
}

/** The rule that stops the day, in every world. */
function dayStands(t) {
  for (const k of Object.keys(t)) if (k.startsWith('saved-')) t[k] = [...t[k].map((l) => l.replace(/\/DayTime = .*/, '/DayTime = 3000L').replace(/Fraction = .*/, 'Fraction = 0.5f')), STILL];
}

/** The own clocks as if they stood right before their end: those of the worlds that ran longer have begun again. */
function clockBeganAgain(t) {
  for (const k of Object.keys(t)) if (k.startsWith('saved-')) t[k] = t[k].map((l) => { const m = OWN_CLOCK.exec(l); return m ? `${m[1]} = ${(Number(m[2]) + 11400) % ROUND}` : l; });
}

/** A mod that says in its own words that EMI asked it for its pages when there was no land. */
const INTO_THE_GAP = ['[31Dec2026 04:00:00.000] [Thread-9/ERROR] [a.mod.ItsEmiPlugin/]: Its pages could not be made', 'java.lang.NullPointerException: Cannot invoke "ClientLevel.registryAccess()" because "client.level" is null', '\tat a.mod.ItsEmiPlugin.register(ItsEmiPlugin.java:5)', '\tat dev.emi.emi.runtime.EmiReloadManager$ReloadWorker.run(Mixins:195)'];
const gap = (l) => l.findIndex((x) => x.includes('the castle has the player back'));

function selfTest() {
  const faults = {
    'a changed id': (t) => { t['tables-door'][3] = 'id block a:3 77'; },
    'a changed setting': (t) => { t['tables-again'][1200] = 'config x y = false'; },
    'a lost item': (t) => { t['saved-again'].splice(4, 1); },
    'an item from the castle': (t) => { t['saved-door'].push('player/Inventory/200 = 1'); },
    'no time passed while they waited': (t) => { t['saved-door'] = t['saved-door'].map((l) => l.replace(/(play_time|last_warning) = (7\d\d|6\d\d)$/, (_, k, v) => `${k} = ${v - 200}`)); },
    'aged without having waited': (t) => { t['saved-short'] = t['saved-short'].map((l) => l.replace(/(play_time|last_warning) = (5\d\d|4\d\d)$/, (_, k, v) => `${k} = ${Number(v) + 400}`)); },
    'a clock of its own that ran': (t) => { t['saved-late'] = t['saved-late'].map((l) => l.replace(/last_warning = \d+/, 'last_warning = 900')); },
    'a clock that ran on in a world given up': (t) => { t['saved-givenup'] = t['saved-givenup'].map((l) => l.replace(/last_warning = 5\d\d/, 'last_warning = 900')); },
    'a day that went on without the world': (t) => { t['saved-givenup'] = t['saved-givenup'].map((l) => l.replace(/DayTime = .*/, 'DayTime = 900L')); },
    'a day of another speed': (t) => { t['saved-again'] = t['saved-again'].map((l) => l.replace(/PerTick = .*/, 'PerTick = 1.5f')); },
    'a die that was lost': (t) => { t['saved-door'] = t['saved-door'].filter((l) => !l.includes('a:entities/squid')); },
    'dice with another salt': (t) => { t['saved-again'] = t['saved-again'].map((l) => l.replace('salt = 5', 'salt = 6')); },
    'an unsteady recipe that is gone': (t) => { t['tables-door'] = t['tables-door'].filter((l) => !l.includes('b:key')); },
    'a steady recipe that changed': (t) => { t['tables-door'] = t['tables-door'].map((l) => l.replace('11aa22bb', '11aa22bc')); },
    'the other player left once more': (t) => { t['saved-door'] = t['saved-door'].map((l) => l.replace('v.json/stats/minecraft:custom/minecraft:leave_game = 3', 'v.json/stats/minecraft:custom/minecraft:leave_game = 4')); },
    'an advancement from the castle': (t) => { t['saved-door'].push('advancements/u.json/a:b/criteria/c = "2026-01-01"'); },
    'a jump that was made in the castle': (t) => { t['saved-door'] = t['saved-door'].map((l) => l.replace('jump = 0', 'jump = 9')); },
    'an attribute that changed': (t) => { t['saved-late'] = t['saved-late'].map((l) => l.replace('= 4.5d', '= 6.0d')); },
    'an attribute lost': (t) => { t['saved-door'] = t['saved-door'].filter((l) => !/attributes\/0\//.test(l)); },
    'left once more through the door': (t) => { t['saved-door'] = t['saved-door'].map((l) => l.replace('u.json/stats/minecraft:custom/minecraft:leave_game = 3', 'u.json/stats/minecraft:custom/minecraft:leave_game = 4')); },
    'left twice more': (t) => { t['saved-late'] = t['saved-late'].map((l) => l.replace('leave_game = 4', 'leave_game = 5')); },
    'a raid from the castle': (t) => { t['saved-door'] = t['saved-door'].map((l) => l.replace('NextAvailableID = 1', 'NextAvailableID = 2')); },
    'a line of chat from the castle': (t) => { t['chat-door'].push('chat hello'); },
    'another word of Immersive Portals': (t) => { t['chat-door'].push('chat [Immersive Portals] Something else'); },
    'the shaders went on in another opening': (t) => { t['chat-door'].push(SHADERS_ON + ' with it'); },
    'cooked tags in every world after the map': (t) => { for (const n of ['again', 'late', 'normal3']) t['chat-' + n].push(COOKED + ' Look'); },
    'cooked tags before any map was drawn': (t) => { t['chat-door'].push(COOKED + ' Look'); },
    'the shaders went on twice': (t) => { t['chat-again'].push(SHADERS_ON + ' with it'); },
    'a welcome that never came': (t) => { t['chat-late'] = []; },
    'a file more': (t) => { t['saved-short'].push('file data/castle.dat'); },
    'a world given up that changed': (t) => { t['saved-givenup'].splice(7, 1); },
    'given up, and left three times more': (t) => { t['saved-givenup'] = t['saved-givenup'].map((l) => l.replace(/leave_game = [45]$/, 'leave_game = 6')); },
    'a day that stands still, and went on': (t) => { dayStands(t); t['saved-givenup'] = t['saved-givenup'].map((l) => l.replace('DayTime = 3000L', 'DayTime = 3010L')); },
    'changed for another, and left twice more': (t) => { t['saved-switched'] = t['saved-switched'].map((l) => l.replace(/(u\.json\/.*leave_game) = [34]$/, '$1 = 5')); },
    'a timer that was lost': (t) => { t['saved-door'] = t['saved-door'].filter((l) => !l.includes('ScheduledEvents/0')); },
    'a timer that ran out and was not set anew': (t) => { t['saved-again'] = t['saved-again'].map((l) => l.replace(/(Events\/0\/TriggerTime) = .*/, '$1 = 0L')); },
    'a timer set for later that moved': (t) => { t['saved-givenup'] = t['saved-givenup'].map((l) => l.replace('= 90000L', '= 90060L')); },
    'a record that was not written': (t) => { delete t['saved-switched']; },
    'a chest that was opened': (t) => { t['saved-door'].push('data/random_sequences.dat/data/sequences/minecraft:chests/simple_dungeon/source = [L;7L]'); },
    'a flight': (t) => { t['saved-door'].push('stats/u.json/stats/minecraft:custom/minecraft:fly_one_cm = 900'); },
    'the planted setting is not found': (t) => { t['tables-planted-setting'] = t['tables-normal1']; },
  };
  let failed = 0;
  for (const pack of [false, true]) {
    const bad = judge(good(pack), pack).rows.filter((x) => !x.ok);
    if (bad.length) { failed++; console.log('FAILED: good results are refused\n' + bad.map((x) => `  ${x.name}: ${x.more}`).join('\n')); }
    const still = good(pack);
    dayStands(still);
    const refused = judge(still, pack).rows.filter((x) => !x.ok);
    if (refused.length) { failed++; console.log('FAILED: good results with a day that stands still are refused: ' + refused.map((x) => x.name).join('; ')); }
    const round = good(pack);
    clockBeganAgain(round);
    const late = judge(round, pack).rows.filter((x) => !x.ok);
    if (late.length) { failed++; console.log('FAILED: good results whose own clock began again are refused: ' + late.map((x) => x.name + ': ' + x.more).join('; ')); }
    for (const [name, plant] of Object.entries(faults)) {
      const t = good(pack);
      plant(t);
      const found = judge(t, pack).rows.filter((x) => !x.ok);
      if (found.length !== 1) { failed++; console.log(`FAILED: "${name}" was found ${found.length} times: ${found.map((x) => x.name).join('; ')}`); }
    }
  }
  const fine = judgeRead(goodRead()).filter((x) => !x.ok);
  if (fine.length) { failed++; console.log('FAILED: good readings are refused\n' + fine.map((x) => `  ${x.name}: ${x.more}`).join('\n')); }
  for (const [name, plant] of Object.entries(READ_FAULTS)) {
    const t = goodRead();
    plant(t);
    const found = judgeRead(t).filter((x) => !x.ok);
    if (found.length !== 1) { failed++; console.log(`FAILED: "${name}" was found ${found.length} times: ${found.map((x) => x.name).join('; ')}`); }
  }
  const inTheLog = {
    'another mod that failed': (l) => { l.splice(-3, 0, '[31Dec2026 04:00:00.000] [Render thread/ERROR] [x/]: Wicket: a mod failed on what had waited for the player', 'java.lang.UnsupportedOperationException: null', '\tat a.quest.Book.open(Book.java:1)'); },
    'EMI compares wrongly for another reason': (l) => { l.splice(-1, 0, '[31Dec2026 04:00:00.000] [Thread-9/ERROR] [EMI/]: Comparison threw an exception, disabling', 'java.lang.IllegalStateException: no data'); },
    'EMI breaks off for another reason': (l) => { l.splice(-1, 0, '[31Dec2026 04:00:00.000] [Thread-9/ERROR] [EMI/]: Critical error occured during reload:', 'java.lang.IllegalStateException: no data'); },
    'EMI leaves out a mod though there is a world': (l) => { l.splice(-1, 0, '[31Dec2026 04:00:00.000] [Thread-9/ERROR] [EMI/]: Exception loading plugin provided by a_mod', 'java.lang.NullPointerException: level must not be null.'); },
    'a mod without its pages though there is a world': (l) => { l.splice(-1, 0, ...INTO_THE_GAP); },
    'a mod that fails in the gap for another reason': (l) => { l.splice(gap(l), 0, INTO_THE_GAP[0], 'java.lang.IllegalStateException: no data', ...INTO_THE_GAP.slice(2)); },
    'EMI loses a thing though there is a world': (l) => { l.splice(-1, 0, '[31Dec2026 04:00:00.000] [Thread-9/ERROR] [EMI/]: Stack threw error while baking', 'java.lang.NullPointerException: null'); },
    'EMI loses a thing in the gap for another reason': (l) => { l.splice(l.findIndex((x) => x.includes('the castle has the player back')), 0, '[31Dec2026 04:00:00.000] [Thread-9/ERROR] [EMI/]: Stack threw error while baking', 'java.lang.IllegalStateException: no data'); },
    'EMI loses its late recipes though there is a world': (l) => { l.splice(-1, 0, '[31Dec2026 04:00:00.000] [Thread-9/ERROR] [EMI/]: Exception loading late recipes for plugins: ', 'java.lang.NullPointerException: null'); },
    'AStages fails elsewhere': (l) => { l[l.findIndex((x) => x.includes('bakeFiltered'))] = '\tat a.quest.Book.open(Book.java:1)'; },
    'a function that failed in the world itself': (l) => { l.splice(-1, 0, '[31Dec2026 04:00:00.000] [Worker-ResourceReload-3/ERROR] [net.minecraft.server.ServerFunctionLibrary/]: Failed to load function a:b', 'java.lang.IllegalArgumentException: Unknown or incomplete command'); },
    'the known one at another place': (l) => { l[l.findIndex((x) => x.includes('CopycatsEMI')) + (l.slice(l.findIndex((x) => x.includes('CopycatsEMI')) + 1).findIndex((x) => x.includes('CopycatsEMI')) + 1)] = '\tat com.copycatsplus.copycats.Blocks.place(Blocks.java:4)'; },
    'a stopwatch that still counts': (l) => { l.push('[31Dec2026 04:00:00.000] [Thread-1/ERROR] [EMI/]: Exception loading plugin provided by astages', 'java.lang.IllegalStateException: This stopwatch is already running.'); },
    'a world that was lost': (l) => { l.push('[31Dec2026 04:00:00.000] [Render thread/ERROR] [x/]: Wicket: the world beside the castle is lost: no'); },
    'things missing in EMI from the second world on': (l) => { let first = true; l.forEach((x, i) => { if (!x.includes('90 total')) return; if (!first) l[i] = x.replace('90 total', '45 total'); first = false; }); },
    'things missing in EMI': (l) => { l[l.length - 2] = l[l.length - 2].replace('90 total', '88 total'); },
    'EMI never ready after the door': (l) => { l.splice(-3, 2); },
    'a script that broke when the other server stopped': (l) => { l.splice(-1, 0, '[31Dec2026 04:00:00.000] [Server thread/ERROR] [KubeJS Server/]: wards.js#12: Error in \'ServerEvents.tick\': null'); },
    'a connection that failed on something else': (l) => { l.splice(-1, 0, '[31Dec2026 04:00:00.000] [Netty Client IO #1/ERROR] [net.minecraft.network.Connection/]: Exception caught in connection', 'java.util.ConcurrentModificationException: null', '\tat java.base/java.util.HashMap.forEach(HashMap.java:1)'); },
    'a warning with a failure in it': (l) => { l.splice(-1, 0, '[31Dec2026 04:00:00.000] [Render thread/WARN] [a.mod/]: skipped', 'java.lang.NullPointerException: no world', '\tat a.mod.Sounds.tick(Sounds.java:5)'); },
  };
  const usual = goodLog();
  usual.splice(gap(usual), 0, ...INTO_THE_GAP);
  const wrong = judgeLog(usual.join('\n')).filter((x) => !x.ok);
  if (wrong.length) { failed++; console.log('FAILED: a good log is refused: ' + JSON.stringify(wrong)); }
  for (const [name, plant] of Object.entries(inTheLog)) {
    const l = goodLog();
    plant(l);
    const found = judgeLog(l.join('\n')).filter((x) => !x.ok);
    if (found.length !== 1) { failed++; console.log(`FAILED: "${name}" was found ${found.length} times`); }
  }
  console.log(failed ? `${failed} failed` : `ok: good results pass, and each of ${Object.keys(faults).length + Object.keys(inTheLog).length} planted faults is found, alone`);
  return failed ? 1 : 0;
}

function report(dir, pack) {
  const { rows, own } = judge(read(dir), pack), log = path.join(dir, '../latest.log');
  rows.push(...judgeLog(fs.existsSync(log) ? fs.readFileSync(log, 'utf8') : ''));
  for (const x of rows) console.log(`${x.ok ? 'ok  ' : 'FAIL'} ${x.name}${x.ok ? '' : ': ' + x.more}`);
  if (own.length) console.log('Normal openings differ among themselves in: ' + own.join('; '));
  return rows.filter((x) => !x.ok).length;
}

module.exports = { report, reportRead, judgeLog, emiHeld };
if (require.main === module) {
  if (process.argv[2] === '--self-test') process.exitCode = selfTest();
  else if (!process.argv[2]) { console.error('node saves.js <folder> [pack] | --self-test'); process.exitCode = 2; } else process.exitCode = report(path.resolve(process.argv[2]), process.argv[3] === 'pack') ? 1 : 0;
}
