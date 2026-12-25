// Whose code a line of a stack is. A line is "module/package.Class.method:line", as Watch.java writes it.
// The game puts every mod in a module named after its mod ID. A mixin's method sits in the game's own class, but its name says whose it is
// ("handler$zfk000$lithium$name", "redirect$...$modid$..."); a method merged without such a name counts as the game's.
'use strict';
const PLAIN = /^(minecraft|neoforge|-|java\..*|jdk\..*|fml_.*|fml|net\.neoforged\..*|cpw\.mods\..*|com\.mojang\..*|datafixerupper|brigadier|authlib|logging|it\.unimi\..*|org\.lwjgl.*|org\.joml|joml|io\.netty.*|com\.google\..*|org\.apache.*|org\.slf4j|org\.spongepowered.*|mixinextras.*|mixinsquared|com\.ibm\..*|oshi.*|perfprobe|perfrecord|perfdrive)$/;
const INJECTED = /^(?:handler|redirect|wrapOperation|wrapWithCondition|modify\w*|localvar|args|constant|wrapMethod|inject\w*|md\w*|getMethod|shadow)\$[a-z0-9]{3,8}\$([a-z0-9_.-]+)\$/;

function ownerOf(line) {
  const slash = line.indexOf('/');
  const module = line.slice(0, slash), rest = line.slice(slash + 1);
  const method = rest.slice(rest.lastIndexOf('.', rest.lastIndexOf(':')) + 1);
  const m = INJECTED.exec(method);
  if (m) return PLAIN.test(m[1]) ? null : m[1];
  if (!PLAIN.test(module)) return module;
  return null;
}

/** The topmost owned line of a stack (the mod whose code was running, or that called into the game), and every owner in it. */
function owners(stack) {
  let first = null;
  const all = new Set();
  for (const l of stack) {
    const o = ownerOf(l);
    if (!o) continue;
    if (!first) first = o;
    all.add(o);
  }
  return { first: first || 'minecraft', all };
}

module.exports = { ownerOf, owners };
