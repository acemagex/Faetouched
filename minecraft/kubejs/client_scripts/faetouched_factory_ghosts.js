// Factories (issue 2): draws the building mode's ghosts, two Heddle scenes in full light: the missing blocks, see-through,
// and over each a pale block that tints it. What is missing comes from server_scripts/faetouched_factory_ghosts.js, the looks
// from the "ghosts" part of data/faetouched/factories.json; the scenes' IDs are registered in
// startup_scripts/faetouched_factories.js. All ghosts brighten and dim together, by the world's clock. A ghost goes when its
// block is built. When the mode ends, those left shrink and fade over fade_ticks, from where the pulse stands.

var FACTORY_SCENES = ['kubejs:factory_ghosts', 'kubejs:factory_ghost_tint']
var FACTORY_LOOKS = ['alpha', 'tint_alpha', 'pulse', 'pulse_ticks', 'fade_ticks']
var FACTORY_SHOWN = {} // the controller's place -> { scenes, looks, gaps, home, dimension, left, from, start }

// layer 0: the blocks; 1: the tint over them
function factoryGhostScene(shown, layer) {
  var props = [], tint = NBT.toTag({ Name: shown.looks.tint })
  for (var i = 0; i < Math.min(64, shown.gaps.size()); i++) { // a scene holds 64; the lowest come first
    var gap = shown.gaps.getCompound(i), at = String(gap.getString('at')).split(' ').map(Number)
    var full = (gap.getBoolean('taken') ? 1.03 : 0.97) + layer * 0.02 // round a wrong block, or just inside an empty place
    var line = {
      key: 'g' + i, model: { block: layer ? tint : gap.getCompound('state') },
      at: { type: 'point', dimension: shown.dimension, pos: at.map(function (n) { return n + 0.5 }) },
      pose: { scale: shown.left == null ? full : 0.05, pivot: [0.5, 0.5, 0.5] }
    }
    if (shown.left != null) line.move = { from: { scale: full, pivot: [0.5, 0.5, 0.5] }, start: shown.start, length: shown.looks.fade_ticks }
    props.push(line)
  }
  var Scene = Java.loadClass('dev.acemagex.heddle.api.Scene'), NbtOps = Java.loadClass('net.minecraft.nbt.NbtOps')
  // one block as a zone: a block's own ID is stored as a packed long, more than a script's number holds exactly
  var target = { kind: FACTORY_SCENES[0], dimension: shown.dimension, id: { type: 'zone', corner: shown.home.split(' ').map(Number), size: [1, 1, 1] } }
  return Scene.CODEC.parse(NbtOps.INSTANCE, NBT.toTag({ format: 1, target: target, props: props })).getOrThrow()
}

function factoryGhostsBuild(shown) { shown.scenes = [factoryGhostScene(shown, 0), factoryGhostScene(shown, 1)] }

// How strong the ghosts are at this moment, 0 to 1.
function factoryGhostsLevel(shown, time) {
  if (shown.left != null) return shown.from * shown.left / shown.looks.fade_ticks
  return 1 - shown.looks.pulse * (0.5 + 0.5 * Math.cos(2 * Math.PI * (time % shown.looks.pulse_ticks) / shown.looks.pulse_ticks))
}

function factoryGhostsDraw(shown, level) {
  var Scene = Java.loadClass('dev.acemagex.heddle.api.Scene'), Look = Java.loadClass('dev.acemagex.heddle.api.client.SceneLook')
  var service = Java.loadClass('dev.acemagex.heddle.api.client.HeddleClientApi').scenes()
  shown.scenes.forEach(function (scene, layer) {
    var alpha = Math.min(0.99, Math.max(0.01, level * (layer ? shown.looks.tint_alpha : shown.looks.alpha))), lines = Utils.newList()
    scene.props().forEach(function (line) { lines.add(line.withAlpha(alpha)) })
    service.put(FACTORY_SCENES[layer], new Scene(scene.target(), lines, scene.drawings(), scene.picks(), scene.reach()), new Look(false, true))
  })
}

function factoryGhostsEnd(shown) {
  var service = Java.loadClass('dev.acemagex.heddle.api.client.HeddleClientApi').scenes()
  shown.scenes.forEach(function (scene, layer) { service.remove(FACTORY_SCENES[layer], scene.target()) })
  delete FACTORY_SHOWN[shown.home]
}

NetworkEvents.dataReceived('faetouched_factory_ghosts', function (e) {
  var home = String(e.data.getString('home')), shown = FACTORY_SHOWN[home], level = e.player.getLevel()
  var time = Number(level.getLevelData().getGameTime())
  if (e.data.getBoolean('on')) {
    var from = e.data.getCompound('looks'), looks = { tint: String(from.getString('tint')) }, gaps = e.data.getList('gaps', 10)
    if (!gaps.size()) { // whole
      if (shown) factoryGhostsEnd(shown)
      return
    }
    FACTORY_LOOKS.forEach(function (name) { looks[name] = Number(from.getDouble(name)) })
    shown = FACTORY_SHOWN[home] = { home: home, gaps: gaps, looks: looks, left: null, dimension: String(level.getDimension()) }
    factoryGhostsBuild(shown)
    factoryGhostsDraw(shown, factoryGhostsLevel(shown, time))
  } else if (shown && shown.left == null) {
    shown.from = factoryGhostsLevel(shown, time)
    shown.left = shown.looks.fade_ticks
    shown.start = time
    factoryGhostsBuild(shown)
  }
})

ClientEvents.tick(function (e) {
  Object.keys(FACTORY_SHOWN).forEach(function (home) {
    var shown = FACTORY_SHOWN[home]
    if (shown.left != null && --shown.left <= 0) factoryGhostsEnd(shown)
    else factoryGhostsDraw(shown, factoryGhostsLevel(shown, Number(e.player.getLevel().getLevelData().getGameTime())))
  })
})
ClientEvents.loggedOut(function () { FACTORY_SHOWN = {} })
