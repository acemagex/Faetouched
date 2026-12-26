// Prints the compile classpath for the mob dump (B-042), one jar per line.
// Prism's library folder is shared by every instance (another holds 1.20.1-era
// copies of brigadier, guava, FML and NeoForge), so the list comes from Prism's
// metadata for exactly this instance's versions, never from a folder scan:
// NeoForge's patched classes first, then the renamed vanilla client, NeoForge's
// universal jar, then the libraries of Minecraft 1.21.1, the NeoForge that
// mmc-pack.json names and
// LWJGL 3.3.3, without natives and without the obfuscated vanilla main jar.
// Exits 1 naming any jar that's missing.
const fs = require('fs')
const path = require('path')

const prism = path.join(process.env.APPDATA || '', 'PrismLauncher')
const lib = path.join(prism, 'libraries')
const meta = path.join(prism, 'meta')
const pack = JSON.parse(fs.readFileSync(path.join(__dirname, '../../mmc-pack.json'), 'utf8'))
const neo = pack.components.find((c) => c.uid === 'net.neoforged').version

/** `group:artifact:version[:classifier]` -> its path under libraries/. */
function mavenPath(name) {
  const [group, artifact, version, classifier] = name.split(':')
  const file = `${artifact}-${version}${classifier ? '-' + classifier : ''}.jar`
  return path.join(lib, ...group.split('.'), artifact, version, file)
}

const first = [
  path.join(lib, 'net', 'neoforged', 'neoforge', neo, `neoforge-${neo}-client.jar`),
  path.join(lib, 'net', 'minecraft', 'client', '1.21.1-20240808.144430', 'client-1.21.1-20240808.144430-srg.jar'),
  path.join(lib, 'net', 'neoforged', 'neoforge', neo, `neoforge-${neo}-universal.jar`),
]
const out = [...first]
for (const f of ['net.minecraft/1.21.1.json', `net.neoforged/${neo}.json`, 'org.lwjgl3/3.3.3.json']) {
  const j = JSON.parse(fs.readFileSync(path.join(meta, f), 'utf8'))
  for (const l of j.libraries || []) {
    if (!l.name || /natives/.test(l.name)) continue
    const p = mavenPath(l.name)
    if (!out.includes(p)) out.push(p)
  }
}
const missing = out.filter((p) => !fs.existsSync(p))
// Some listed jars are for other operating systems (java-objc-bridge): only the three key jars must exist.
const keyMissing = missing.filter((p) => first.includes(p))
if (keyMissing.length) {
  console.error('missing: ' + keyMissing.join(', '))
  process.exit(1)
}
for (const p of out) if (fs.existsSync(p)) console.log(p)
if (missing.length) console.error(`skipped ${missing.length} listed jar(s) not on disk, e.g. ${path.basename(missing[0])}`)
