// The numbers that live pages repeat and code can count, for tools/stale-pages.js (rule "fact").
//
// To watch another number, add an entry:
//   id      a short name, shown in the finding
//   owner   the file a reader should trust for it
//   read    (ctx) => the value(s) that are right today: one, or a list when a page may mean any of them.
//           Return null when it can't be read; the entry is then skipped and the run says so.
//   says    patterns; the group named "v" holds the page's number (a digit or a word such as "eight").
//           Keep each narrow enough that only this number can stand there.
//   same    optional (page's value, right value) => true when they agree; default: equal as text
//   near    optional: pages often round ("~266 mods"); a "~" or "about" before the number then allows this share off
//   means   optional: the right values in words, when there is more than one
//   sure    false when a hit needs a reader (default true)
'use strict';

const count = (text, re) => (text.match(re) || []).length;
const first = (text, re) => { const m = re.exec(text); return m ? m[1] : null; };
const under = (dir) => new RegExp(`^${dir}/`);

module.exports = [
  {
    id: 'suite mods',
    means: ([all, here]) => `${all} in suite/, ${here} of them installed`,
    owner: 'tools/suite.js (SUITE_MODS)',
    read: (ctx) => (ctx.suite.size ? [ctx.suite.size, [...ctx.suite.values()].filter((m) => m.installed).length] : null),
    says: [
      /\b(?<v>\w+)[ -](?:custom |standalone |active |built |already-built |built NeoForge |NeoForge |separate )*(?:`?suite\/?`?)[ -]?(?:mods?|jars)\b/gi,
      /\bsuite\/?`?[^.|\n]{0,40}\b(?<v>\w+) (?:built|standalone|custom|NeoForge)(?: NeoForge)?(?: 1\.21\.1)? mods\b/gi,
      /\b(?<v>\w+)(?:-mod| built) suite\b/gi,
      /\bthe (?<v>\w+) built mods\b/gi,
      /\bDeferred work on the (?<v>\w+) built mods\b/gi,
      /^\| `suite\/` \| (?<v>\w+) standalone/gi,
    ],
  },
  {
    id: 'checks in verify.js',
    owner: 'tools/verify.js',
    read: (ctx) => {
      const n = count(ctx.read('tools/verify.js') || '', /^\s+script: 'tools\//gm);
      return n || null;
    },
    says: [/\bverify\.js\b.{0,60}?\b(?<v>\d+)-check\b/g, /\bFull (?<v>\d+)-check verification/g, /`(?<v>\d+)\/\d+`? checks/g],
  },
  {
    id: 'build rules in suite.js check',
    owner: 'tools/suite.js (its header)',
    read: (ctx) => {
      const nums = [...(ctx.read('tools/suite.js') || '').matchAll(/^\/\/ {2,5}(\d)\. [A-Z]/gm)].map((m) => Number(m[1]));
      return nums.length ? Math.max(...nums) : null;
    },
    says: [/\ball (?<v>\w+) (?:bytecode|architecture|automated build)[^.\n]{0,40}rules\b/gi, /\bThe (?<v>\w+) Automated Build Rules\b/gi],
  },
  {
    id: 'JSON Schemas in the suite',
    owner: 'suite/*/schemas/',
    read: (ctx) => ctx.files.filter((f) => /^suite\/[^/]+\/schemas\/.*\.schema\.json$/.test(f)).length || null,
    says: [/\ball (?<v>\d+) JSON Schemas\b/gi, /\b(?<v>\d+) JSON Schemas\b/gi],
  },
  {
    id: 'enabled mods',
    owner: 'reference/modlist.csv',
    read: (ctx) => ctx.mods.filter((m) => m.enabled).length || null,
    near: 0.1,
    says: [/\b(?<v>2\d\d)(?:\+)? enabled (?:mods|jars)\b/g, /\ball (?<v>2\d\d) mods\b/g, /\b(?<v>2\d\d) installed mods\b/g],
  },
  {
    id: 'enabled third-party jars',
    owner: 'reference/modlist.csv, less the pack\'s own mods',
    read: (ctx) => ctx.mods.filter((m) => m.enabled && !m.own).length || null,
    near: 0.1,
    says: [/\b(?<v>2\d\d) third-party (?:mods|jars)\b/g],
  },
  {
    id: 'curated mod notes',
    owner: 'knowledge/technical/mods/',
    read: (ctx) => ctx.files.filter((f) => /^knowledge\/technical\/mods\/.+\.md$/.test(f) && !/\/(index|client-resources)\.md$/.test(f)).length || null,
    says: [/\b(?<v>\d+) curated (?:third-party )?(?:mods?|notes)\b/gi, /\bdiagnostics \(\*\*(?<v>\d+) mods\*\*/g],
  },
  {
    id: 'longest summary (characters)',
    owner: 'tools/check-knowledge-v2.js (MAX_SUMMARY_CHARS)',
    read: (ctx) => first(ctx.read('tools/check-knowledge-v2.js') || '', /MAX_SUMMARY_CHARS = (\d+)/),
    sure: false, // the pages may ask for less than the check allows
    says: [/`?summary`?[^.;|\n]{0,40}?(?:≤|<=) ?`?(?<v>\d{2,3})`? ?(?:chars|characters)/gi],
  },
  {
    id: 'cap on a leaf page (KB)',
    owner: 'tools/check-knowledge-v2.js (BUDGETS_KB.spec.fail)',
    read: (ctx) => first(ctx.read('tools/check-knowledge-v2.js') || '', /spec: \{[^}]*fail: ([\d.]+)/),
    says: [/\bleaves\b[^.;|\n]{0,40}?\bcap (?<v>[\d.]+) KB/gi, /\bleaves (?:≤|<=) (?<v>1[3-9]|2\d) KB/gi],
  },
  {
    id: 'cap on a decision (KB)',
    owner: 'tools/check-knowledge-v2.js (BUDGETS_KB.decision.fail)',
    read: (ctx) => first(ctx.read('tools/check-knowledge-v2.js') || '', /decision: \{[^}]*fail: ([\d.]+)/),
    says: [/\b(?:ADRs?|decisions?`?)\b (?:≤|<=) (?<v>[\d.]+\d) KB/gi],
  },
  {
    id: 'cap on a router (KB)',
    owner: 'tools/check-knowledge-v2.js (BUDGETS_KB.router.fail)',
    read: (ctx) => first(ctx.read('tools/check-knowledge-v2.js') || '', /router: \{[^}]*fail: ([\d.]+)/),
    says: [/\brouters?`? (?:≤|<=) (?<v>[\d.]*\d) KB/gi],
  },
  {
    id: 'longest now.md (lines)',
    owner: 'tools/check-docs.js (nowFailLines)',
    read: (ctx) => first(ctx.read('tools/check-docs.js') || '', /nowFailLines: (\d+)/),
    sure: false,
    says: [/\bnow\.md`?[^.;|\n]{0,60}?(?:≤|<=|under|at most) ?`?(?<v>\d+)`?[ -]?lines?/gi],
  },
  {
    id: 'NeoForge version',
    owner: 'suite/gradle.properties (neo_version)',
    read: (ctx) => first(ctx.read('suite/gradle.properties') || '', /^neo_version=(.+)$/m),
    says: [/\bNeoForge\b[ (`]{1,3}(?<v>21\.1\.\d+)/g],
  },
  {
    id: 'Gradle version',
    owner: 'suite/gradle/wrapper/gradle-wrapper.properties',
    read: (ctx) => first(ctx.read('suite/gradle/wrapper/gradle-wrapper.properties') || '', /gradle-([\d.]+)-bin/),
    says: [/\bGradle\b[ (`]{1,3}(?<v>\d+\.\d+(?:\.\d+)?)/g],
  },
  {
    id: 'Node version',
    owner: '.github/workflows/checks.yml (node-version)',
    read: (ctx) => first(ctx.read('.github/workflows/checks.yml') || '', /node-version: "?(\d+)/),
    says: [/\bNode(?:\.js)?\b[ *`]{1,4}(?<v>\d\d)\+/g],
  },
  {
    id: 'biome injectors',
    owner: 'minecraft/kubejs/data/faetouched/lithostitched/biome_injector/',
    read: (ctx) => ctx.files.filter((f) => /^minecraft\/kubejs\/data\/[^/]+\/lithostitched\/biome_injector\/.+\.json$/.test(f)).length || null,
    near: 0.05,
    says: [/\b(?<v>\d{3}) (?:Lithostitched |biome )?injectors\b/gi],
  },
  {
    id: 'gases',
    owner: 'minecraft/kubejs/data/faetouched/effluvia/ (made from the pack\'s gas table)',
    read: (ctx) => ctx.files.filter((f) => under('minecraft/kubejs/data/faetouched/effluvia/gas').test(f) && f.endsWith('.json')).length || null,
    says: [/\b(?:[Aa]ll|the|The) `?(?<v>\d+)`? gases\b/g, /\b(?<v>\d+) gases\b(?= (?:live|defined|in the pack))/g],
  },
];
