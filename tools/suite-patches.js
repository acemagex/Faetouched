// The one exception to the suite's mixin rules (rules 4 and 5 of tools/suite.js check): a mod whose entry has
// `patches: { mod: 'create' }` may patch that mod, which it requires, on both sides. Its mixins then sit in
// dev/acemagex/<mod>/patch/ and nowhere else in common code, and this holds them to what
// knowledge/gameplay/suite-roadmap/cotter.md ("Rules for patching Create") says:
//   - one mixin config lists every one of them under "mixins", each must apply ("required": true, "defaultRequire" 1 or
//     more, no plugin that could leave one out), and mods.toml asks for exactly the version the mod was built with;
//   - each aims at classes of that mod alone, by class and not by a string, and the entry class names each of these, so
//     that a patch that does not fit stops the start and not a machine hours later;
//   - each selects exactly one method for each selector, and that method's own code makes the call that is wrapped. Rule 5
//     of old asks only whether both exist;
//   - it is a @WrapOperation or a @ModifyReturnValue, which leave room for other mods' patches of the same place; a wrap
//     goes on to the call it wraps, which may be another mod's; and it does nothing by itself but hand on to a class of its
//     own mod outside patch/;
//   - it has nothing else in it: Mixin puts a method, field or interface without a mark of its own into the patched class
//     too, and a method that is there already it replaces, in silence;
//   - nothing else in the jar names a class in patch/: Mixin refuses to load one.
// Proved by the mutants of tools/suite.js (Cotter's) and by tools/test-suite.js.
'use strict';
const fs = require('fs');
const path = require('path');
const jar = require('./jar.js');
const { parseClass, gameClasses, hasMember, splitMethod, splitTarget } = require('./mixin-targets.js');

const MIXIN = 'Lorg/spongepowered/asm/mixin/Mixin;';
const AT = 'Lorg/spongepowered/asm/mixin/injection/At;';
const MIXIN_ANNOTATIONS = ['Lorg/spongepowered/asm/mixin/', 'Lcom/llamalad7/mixinextras/'];
const KINDS = ['Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;', 'Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;'];
const OPERATION = 'com/llamalad7/mixinextras/injector/wrapoperation/Operation';
const BOXES = ['java/lang/Boolean', 'java/lang/Integer', 'java/lang/Long', 'java/lang/Float', 'java/lang/Double'];
const asList = (v) => (v === undefined || v === null ? [] : Array.isArray(v) ? v : [v]);
const short = (type) => type.replace(/^L|;$/g, '').split('/').pop();

/** The package that holds a mod's patches of another mod, as a path; null for a mod whose entry has no such mark. */
function patchPackage(rootPackage, mod) {
  return mod.patches ? `${rootPackage}/${mod.id}/patch/` : null;
}

/** The jar of the patched mod as the build found it: suite/<mod>/build/patched/<other>.jar (the mod's build.gradle). */
function patchedJar(suiteDir, mod) {
  return path.join(suiteDir, mod.id, 'build', 'patched', `${mod.patches.mod}.jar`);
}

/** The version a jar's own mods.toml gives for a mod; null if it gives none. */
function versionIn(file, id) {
  const buf = fs.readFileSync(file);
  const e = jar.readEntries(buf).find((x) => x.name === 'META-INF/neoforge.mods.toml');
  if (!e) return null;
  for (const block of jar.readEntry(buf, e).toString('utf8').split(/^\s*\[\[/m)) {
    if (!/^mods\s*\]\]/.test(block) || !new RegExp(`^\\s*modId\\s*=\\s*"${id}"`, 'm').test(block)) continue;
    const m = /^\s*version\s*=\s*"([^"]*)"/m.exec(block);
    return m ? m[1] : null;
  }
  return null;
}

/** The mixin config that lists the patches: exactly one, and it lets none of them go missing. */
function configProblems(configs, pkg, patches) {
  const dotted = pkg.slice(0, -1).replace(/\//g, '.');
  const mine = [];
  for (const [name, text] of configs) {
    let cfg = null;
    try { cfg = JSON.parse(text); } catch { continue; } // rule 4 says that it is no JSON
    if (cfg && typeof cfg === 'object' && cfg.package === dotted) mine.push([name, cfg]);
  }
  if (mine.length !== 1) return [`${mine.length ? mine.map(([n]) => n).join(', ') : 'no mixin config'}: ${mine.length} mixin configs with the package ${dotted}, and one lists every patch`];
  const [name, cfg] = mine[0];
  const out = [];
  const listed = asList(cfg.mixins);
  if (cfg.required !== true) out.push(`${name}: "required" is not true (a patch that does not fit would be left out in silence)`);
  if (!(cfg.injectors && cfg.injectors.defaultRequire >= 1)) out.push(`${name}: "injectors.defaultRequire" is not 1 or more (a patch that finds nothing would be left out in silence)`);
  if (cfg.plugin !== undefined) out.push(`${name}: names a plugin, which could leave a patch out`);
  for (const key of ['client', 'server']) for (const c of asList(cfg[key])) out.push(`${name}: lists ${c} under "${key}": a patch goes under "mixins"`);
  for (const p of patches) if (!listed.includes(p)) out.push(`${name}: does not list the patch ${p}`);
  for (const c of listed) if (!patches.includes(c)) out.push(`${name}: lists ${c}, which is no patch in ${pkg}`);
  return out;
}

/** One class in patch/ against the classes of the patched mod (other), and of that and the game together (all). */
function patchClassProblems(name, c, { own, pkg, prefix, other, all }) {
  const out = [];
  const say = (what) => out.push(`${name}: ${what}`);
  const mixin = c.annotations.find((a) => a.type === MIXIN);
  if (!mixin) return [`${name}: a class in ${pkg} that is no patch (Mixin loads nothing else from there)`];
  const targets = asList(mixin.values.value).map((v) => v.classDescriptor.replace(/^L|;$/g, ''));
  for (const t of asList(mixin.values.targets)) say(`names ${t} as a string: a patch names a class, which the entry can load at the start`);
  for (const t of targets) {
    if (!t.startsWith(prefix)) say(`a patch of ${t}, outside ${prefix}`);
    else if (!other(t)) say(`a patch of ${t}, which is not in the jar the mod was built with`);
  }
  for (const f of c.fields) say(`${f.name}: a patch has no field, neither one of the class it patches nor one of its own`);
  if (c.superName !== 'java/lang/Object' || c.interfaces.length) say(`is a ${[c.superName, ...c.interfaces].filter((n) => n !== 'java/lang/Object').join(', ')}: a patch extends nothing`);
  let injectors = 0;
  for (const m of c.methods) {
    if (m.name !== '<init>' && !m.annotations.some((a) => MIXIN_ANNOTATIONS.some((p) => a.type.startsWith(p)))) say(`${m.name} has no mark of a patch: Mixin would put it into the patched class, in place of one that is there`);
    if (m.annotations.some((a) => a.type === KINDS[0]) && !m.calls().some((x) => x && x.owner === OPERATION && x.name === 'call')) say(`${m.name} never goes on to what it wraps, which another mod may have wrapped too`);
    for (const a of m.annotations) {
      if (!MIXIN_ANNOTATIONS.some((p) => a.type.startsWith(p))) continue;
      if (!KINDS.includes(a.type)) {
        say(`${m.name} is a @${short(a.type)}: a patch is a @WrapOperation or a @ModifyReturnValue, which leave room for others`);
        continue;
      }
      injectors++;
      if (a.values.require !== undefined && a.values.require < 1) say(`${m.name} may find nothing ("require" is ${a.values.require})`);
      const ats = asList(a.values.at).filter((at) => at && at.type === AT);
      for (const sel of asList(a.values.method)) {
        const want = splitMethod(sel);
        const found = targets.flatMap((t) => (other(t) ? other(t).methods : [])).filter((x) => x.name === want.name && (!want.descriptor || x.descriptor === want.descriptor));
        if (found.length !== 1) {
          say(`${m.name} selects "${sel}", and ${targets.join(', ')} declares ${found.length} such methods`);
          continue;
        }
        for (const at of ats) {
          if (at.values.value === 'RETURN' && at.values.target === undefined) continue;
          const t = at.values.value === 'INVOKE' && typeof at.values.target === 'string' ? splitTarget(at.values.target) : null;
          if (!t || t.kind !== 'method' || !t.descriptor) {
            say(`${m.name} aims at ${at.values.value}${at.values.target ? ` ${at.values.target}` : ''}: this check knows a call with its descriptor (INVOKE), and RETURN`);
            continue;
          }
          if (!all(t.owner) || !hasMember(all, t.owner, t.name, t.descriptor, 'method', true)) say(`${m.name} wraps ${at.values.target}, which does not exist`);
          else if (!found[0].calls().some((x) => x.owner === t.owner && x.name === t.name && x.descriptor === t.descriptor)) say(`${m.name} wraps ${at.values.target}, which ${want.name} does not call`);
        }
      }
    }
  }
  if (!injectors) say('a patch that patches nothing');
  // it hands on and does nothing by itself
  if (c.dynamic) say('makes a lambda or joins strings: a patch only hands on');
  for (const r of c.refs) {
    const mine = r.owner.startsWith(own) && !r.owner.startsWith(pkg);
    const plain = r.kind === 'method' && (r.owner === OPERATION && r.name === 'call' || r.owner === 'java/lang/Object' && r.name === '<init>' || BOXES.includes(r.owner) && /^(valueOf|\w+Value)$/.test(r.name));
    if (!mine && !plain) say(`names ${r.owner}.${r.name}: a patch only hands on to a class of its own mod outside ${pkg}`);
  }
  return out;
}

/**
 * The problems of a mod that patches another. entries: its jar's, [{ name, read() }]; entryClass: the internal name of its
 * @Mod class; deps: the dependencies its mods.toml declares; configs: its mixin configs, [name, text]; game: a lookup of the
 * game's classes, or null; suiteDir: where it was built.
 */
function patchProblems(entries, mod, { rootPackage, deps, configs, game, suiteDir }) {
  const own = `${rootPackage}/${mod.id}/`;
  const pkg = patchPackage(rootPackage, mod);
  const id = mod.patches.mod;
  const file = patchedJar(suiteDir, mod);
  if (!fs.existsSync(file)) return [`no ${path.relative(suiteDir, file).split(path.sep).join('/')}: its patches of ${id} can't be checked`];
  if (!game) return [`its patches of ${id} can't be checked without the game's classes`];
  const out = [];
  const version = versionIn(file, id);
  const range = (deps.find((d) => d.modId === id) || {}).versionRange;
  if (range !== `[${version}]`) out.push(`mods.toml asks for ${id} ${range}, and its patches were checked against ${version} alone: [${version}]`);
  const other = gameClasses(file);
  const all = (n) => other(n) || game(n);
  const read = new Map(entries.filter((e) => e.name.endsWith('.class') && e.name.startsWith(own)).map((e) => [e.name.slice(0, -6), parseClass(e.read())]));
  const patches = [...read].filter(([n]) => n.startsWith(pkg) && n !== `${pkg}package-info`);
  if (!patches.length) out.push(`its entry says that it patches ${id}, and ${pkg} holds no patch`);
  out.push(...configProblems(configs, pkg, patches.map(([n]) => n.slice(pkg.length).replace(/\//g, '.'))));
  const prefix = mod.requiresOutside[id].prefixes[0];
  for (const [n, c] of patches) out.push(...patchClassProblems(`${n}.class`, c, { own, pkg, prefix, other, all }));
  // each patched class is named by the entry, which loads it at the start
  const entry = [...read.values()].filter((c) => c.annotations.some((a) => a.type === 'Lnet/neoforged/fml/common/Mod;'));
  const loads = new Set(entry.flatMap((c) => c.classes));
  for (const [n, c] of patches) {
    for (const v of asList((c.annotations.find((a) => a.type === MIXIN) || { values: {} }).values.value)) {
      const t = v.classDescriptor.replace(/^L|;$/g, '');
      if (!loads.has(t)) out.push(`${n}.class: patches ${t}, which the entry class does not name (a patch that does not fit would stop the game only when a machine runs)`);
    }
  }
  for (const [n, c] of read) if (!n.startsWith(pkg)) for (const r of c.classes) if (r.startsWith(pkg)) out.push(`${n}.class: names ${r}, a patch (Mixin refuses to load one)`);
  return out;
}

module.exports = { configProblems, patchPackage, patchedJar, patchProblems, versionIn };
