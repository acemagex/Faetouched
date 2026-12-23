#!/usr/bin/env node
// Adds an empty, loading mod to the systems suite (suite/README.md, "Adding a mod"): its folder, its line in
// suite/settings.gradle, its entry in SUITE_MODS (tools/suite.js) and its row in suite/README.md.
//
//   node tools/suite-new.js <id> "<Name>" "<one-line description>"
//
// The shell requires Heddle alone, registers nothing, logs "<Name> <version> loaded" and is marked notInstalled, so
// install and the test pack leave it out until the session that gives it content removes that mark. Afterwards run
// node tools/gen-docs-index.js --write, then node tools/suite.js check.
//
// It writes nothing unless every file it changes can be changed. Exit 0: done. 1: refused. 2: bad arguments.
'use strict';
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const VERSION = '0.0.1';
const HEDDLE_RANGE = '[0.20,)';
const HELD = 'an empty shell: it has no content yet';

const className = (name) => name.replace(/[^A-Za-z0-9]+/g, ' ').split(' ').filter(Boolean).map((w) => w[0].toUpperCase() + w.slice(1)).join('');

function files({ id, name, description, today }) {
  const cls = className(name);
  const pkg = `dev.acemagex.${id}`;
  const java = `src/main/java/dev/acemagex/${id}`;
  const dep = (mod, range, ordering) => `[[dependencies.\${mod_id}]]\nmodId="${mod}"\ntype="required"\nversionRange="${range}"\nordering="${ordering}"\nside="BOTH"\n`;
  return {
    'gradle.properties': `mod_id=${id}\nmod_name=${name}\nmod_version=${VERSION}\nmod_description=${description}\n`,
    'build.gradle': `// ${name}: requires Heddle and may name only its api package (tools/suite.js check enforces it on the built classes).
// Shared settings are in suite/build.gradle; this file holds only what is ${name}'s own.

// Plain Java tests (no game): run by every build. They get the mod's own classpath.
configurations {
    testCompileClasspath.extendsFrom compileClasspath
    testRuntimeClasspath.extendsFrom runtimeClasspath
}

dependencies {
    implementation project(':heddle')
    testImplementation 'org.junit.jupiter:junit-jupiter:5.11.3'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}

test {
    useJUnitPlatform()
    testLogging {
        events 'failed'
        exceptionFormat 'full'
    }
}
`,
    'src/main/templates/META-INF/neoforge.mods.toml': `modLoader="javafml"
loaderVersion="\${loader_version_range}"
license="\${mod_license}"

[[mods]]
modId="\${mod_id}"
version="\${mod_version}"
displayName="\${mod_name}"
authors="\${mod_authors}"
description='''\${mod_description}'''

${dep('neoforge', '[21.1.265,)', 'NONE')}
${dep('minecraft', '${minecraft_version_range}', 'NONE')}
${dep('heddle', HEDDLE_RANGE, 'AFTER')}`,
    [`src/main/resources/assets/${id}/lang/en_us.json`]: '{\n}\n',
    [`${java}/${cls}.java`]: `package ${pkg};

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** ${name}'s entry on both sides. An empty shell so far: it registers nothing. */
@Mod(${cls}.MOD_ID)
public final class ${cls} {

    public static final String MOD_ID = "${id}";
    private static final Logger LOG = LogUtils.getLogger();

    public ${cls}(final ModContainer container) {
        LOG.info("${name} {} loaded", container.getModInfo().getVersion());
    }
}
`,
    [`${java}/api/package-info.java`]: `/**
 * ${name}'s public surface: the only package of ${name} another mod may name. Empty so far.
 */
package ${pkg}.api;
`,
    'README.md': `# ${name}

${description} NeoForge 1.21.1 (\`${id}\`, package \`${pkg}\`, version \`${VERSION}\`, MIT).

**Status:** an empty shell. It loads and registers nothing.

## Dependencies

- **Required:** Minecraft \`1.21.1\`, NeoForge \`>= 21.1.265\`, Heddle \`>= 0.20.0\`
- **Optional:** None

## Documentation (\`docs/\`)

Start at the **[${name} Documentation Index](docs/index.md)**.
`,
    'docs/index.md': `---
title: "${name} Documentation"
summary: "Standalone technical documentation for ${name} (${VERSION}): an empty shell that loads and registers nothing yet."
kind: router
status: active
updated: ${today}
covers:
  - suite/${id}/gradle.properties
  - suite/${id}/src/main/java/dev/acemagex/${id}/**
---

# ${name} (\`${VERSION}\`)

${description}

The mod is an empty shell: it requires Heddle \`>= 0.20.0\`, loads on both sides and registers nothing.
`,
  };
}

// One replacement of a text that must occur exactly once (knowledge/lessons/shells-and-git.md).
function replaceOnce(text, from, to, where) {
  if (text.split(from).length !== 2) throw new Error(`${where}: expected exactly one ${JSON.stringify(from)}`);
  return text.split(from).join(to);
}

const TABLE_END = '\n];\n// The suite mods another may require';
function addEntry(text, { id, name }) {
  const q = (s) => `'${s.replace(/'/g, "\\'")}'`;
  const entry = `\n  // ${name}: an empty shell (tools/suite-new.js), held out of the game until it has content.\n`
    + `  { id: '${id}', name: ${q(name)}, requires: ['heddle'], optional: {}, compileAgainst: [], notInstalled: ${q(HELD)} },`;
  const out = replaceOnce(text, TABLE_END, entry + TABLE_END, 'tools/suite.js');
  return out.replace(/^const PLANNED_IDS = \[(.*)\];$/m, (_, ids) => `const PLANNED_IDS = [${ids.split(',').map((s) => s.trim()).filter((s) => s && s !== `'${id}'`).join(', ')}];`);
}

function addRow(text, { id, name, description }) {
  const rows = [...text.matchAll(/^\| \[[^\]]+\]\([a-z]+\/README\.md\) \|.*$/gm)];
  if (!rows.length) throw new Error('suite/README.md: no row of the mods table found');
  const last = rows[rows.length - 1];
  const at = last.index + last[0].length;
  const row = `\n| [${name}](${id}/README.md) | \`${id}\` | \`${VERSION}\` | Heddle | [${id}/docs/](${id}/docs/index.md) | Empty shell. ${description} |`;
  return text.slice(0, at) + row + text.slice(at);
}

function addMod(root, spec) {
  if (!/^[a-z][a-z0-9]{2,30}$/.test(spec.id || '')) throw Object.assign(new Error('the id is 3 to 31 lower-case letters and digits, starting with a letter'), { exit: 2 });
  if (!/^[A-Z][A-Za-z0-9 ]*$/.test(spec.name || '')) throw Object.assign(new Error('the name starts with a capital and holds letters, digits and spaces'), { exit: 2 });
  if (!spec.description || /[\r\n'"\\$|]/.test(spec.description)) throw Object.assign(new Error('the description is one line without quotes, $, | or backslashes'), { exit: 2 });
  const dir = path.join(root, 'suite', spec.id);
  if (fs.existsSync(path.join(dir, 'gradle.properties'))) throw new Error(`suite/${spec.id} already exists`);
  const at = { settings: path.join(root, 'suite', 'settings.gradle'), table: path.join(root, 'tools', 'suite.js'), readme: path.join(root, 'suite', 'README.md') };
  const read = (f) => fs.readFileSync(f, 'utf8');
  const table = read(at.table);
  if (table.includes(`{ id: '${spec.id}',`)) throw new Error(`tools/suite.js already has an entry for ${spec.id}`);
  const changed = [
    [at.settings, `${read(at.settings).replace(/\s*$/, '')}\ninclude '${spec.id}'\n`],
    [at.table, addEntry(table, spec)],
    [at.readme, addRow(read(at.readme), spec)],
  ];
  const made = Object.entries(files({ today: new Date().toLocaleDateString('en-CA'), ...spec }));
  for (const [rel, text] of made) {
    const f = path.join(dir, ...rel.split('/'));
    fs.mkdirSync(path.dirname(f), { recursive: true });
    fs.writeFileSync(f, text, { flag: 'wx' });
  }
  for (const [f, text] of changed) fs.writeFileSync(f, text);
  return made.map(([rel]) => `suite/${spec.id}/${rel}`);
}

if (require.main === module) {
  const [id, name, description, ...rest] = process.argv.slice(2);
  try {
    if (!description || rest.length) throw Object.assign(new Error('usage: node tools/suite-new.js <id> "<Name>" "<one-line description>"'), { exit: 2 });
    for (const f of addMod(ROOT, { id, name, description })) console.log(`suite-new: wrote ${f}`);
    console.log(`suite-new: ${id} is in suite/settings.gradle, tools/suite.js and suite/README.md. Next: node tools/gen-docs-index.js --write, then node tools/suite.js check`);
  } catch (e) {
    console.error(`suite-new: ${e.message}`);
    process.exit(e.exit || 1);
  }
}

module.exports = { addMod, className };
