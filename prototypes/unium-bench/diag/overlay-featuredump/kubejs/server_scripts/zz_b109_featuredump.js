// B-109 diagnosis overlay (scratch server only, through headless-test.js --overlay; never in the pack): the command
// /b109dump writes the overworld generator's decoration order to local/b109/featuredump-<time>.json: the biome
// source's possibleBiomes order, each generation step's placed-feature list as the generator uses it (the index of
// each feature seeds its random source in ChunkGenerator.applyBiomeDecoration), and every biome's own feature lists.
// Two launches' dumps, compared, say whether the feature order (and so every ore's position) changes per launch.
// featuresPerStep is read through WorldWeaver's accessor (wover_getFeaturesPerStep, worldweaver-21.0.32).
var B109Commands = Java.loadClass('net.minecraft.commands.Commands')
var B109Registries = Java.loadClass('net.minecraft.core.registries.Registries')
var B109JsonParser = Java.loadClass('com.google.gson.JsonParser')

function b109Key(h) {
  var k = h.unwrapKey()
  return k.isPresent() ? String(k.get().location()) : '?'
}

function b109Dump(server) {
  var out = { at: new Date().toISOString(), biomes: [], steps: [], stepIndex: [], perBiome: {} }
  var level = server.overworld()
  var gen = level.getChunkSource().getGenerator()
  var reg = server.registryAccess().registryOrThrow(B109Registries.PLACED_FEATURE)
  var it = gen.getBiomeSource().possibleBiomes().iterator()
  while (it.hasNext()) {
    var h = it.next()
    var name = b109Key(h)
    out.biomes.push(name)
    var steps = h.value().getGenerationSettings().features()
    var per = []
    for (var s = 0; s < steps.size(); s++) {
      var names = []
      var hs = steps.get(s).iterator()
      while (hs.hasNext()) names.push(b109Key(hs.next()))
      per.push(names)
    }
    out.perBiome[name] = per
  }
  var list = gen.wover_getFeaturesPerStep().get()
  for (var i = 0; i < list.size(); i++) {
    var data = list.get(i)
    var feats = data.features()
    var keys = []
    var index = {}
    for (var j = 0; j < feats.size(); j++) {
      var pf = feats.get(j)
      var rl = reg.getKey(pf)
      var key = rl == null ? 'inline' : String(rl)
      keys.push(key)
      if (index[key] === undefined) index[key] = data.indexMapping().applyAsInt(pf)
    }
    out.steps.push(keys)
    out.stepIndex.push(index)
  }
  var file = 'local/b109/featuredump-' + out.at.replace(/[:.]/g, '-') + '.json'
  JsonIO.write(file, B109JsonParser.parseString(JSON.stringify(out)))
  return file + ' (' + out.biomes.length + ' biomes, ' + out.steps.length + ' steps)'
}

ServerEvents.commandRegistry(function (event) {
  event.register(B109Commands.literal('b109dump')
    .requires(function (src) { return src.hasPermission(2) })
    .executes(function (ctx) {
      try {
        console.info('[b109dump] done ' + b109Dump(ctx.getSource().getServer()))
      } catch (err) {
        console.info('[b109dump] failed: ' + err)
      }
      return 1
    }))
})