// Factories (issue 2): draws the building mode's ghosts, a Heddle scene of see-through blocks. What is missing comes from
// server_scripts/faetouched_factory_ghosts.js; the scene's ID is registered in startup_scripts/faetouched_factories.js.
// A ghost goes when its block is built. When the mode ends, those left shrink and fade over fade_ticks.

var FACTORY_SCENE = 'kubejs:factory_ghosts'
var FACTORY_SHOWN = {} // the controller's place -> { gaps, alpha, fade, left, start, dimension }

function factoryGhostScene(home, shown) {
  var gone = shown.left == null ? 1 : shown.left / shown.fade, props = []
  for (var i = 0; i < Math.min(64, shown.gaps.size()); i++) { // a scene holds 64; the lowest come first
    var gap = shown.gaps.getCompound(i), at = String(gap.getString('at')).split(' ').map(Number)
    var full = gap.getBoolean('taken') ? 1.03 : 0.98 // round a wrong block, or just inside an empty place
    var line = {
      key: 'g' + i, model: { block: gap.getCompound('state') }, alpha: Math.max(0.02, shown.alpha * gone),
      at: { type: 'point', dimension: shown.dimension, pos: at.map(function (n) { return n + 0.5 }) },
      pose: { scale: shown.left == null ? full : 0.05, pivot: [0.5, 0.5, 0.5] }
    }
    if (shown.left != null) line.move = { from: { scale: full, pivot: [0.5, 0.5, 0.5] }, start: shown.start, length: shown.fade }
    props.push(line)
  }
  var Scene = Java.loadClass('dev.acemagex.heddle.api.Scene'), NbtOps = Java.loadClass('net.minecraft.nbt.NbtOps')
  // one block as a zone: a block's own ID is stored as a packed long, more than a script's number holds exactly
  var target = { kind: FACTORY_SCENE, dimension: shown.dimension, id: { type: 'zone', corner: home.split(' ').map(Number), size: [1, 1, 1] } }
  return Scene.CODEC.parse(NbtOps.INSTANCE, NBT.toTag({ format: 1, target: target, props: props })).getOrThrow()
}

function factoryGhostsDraw(home, shown) {
  var scenes = Java.loadClass('dev.acemagex.heddle.api.client.HeddleClientApi').scenes()
  var scene = factoryGhostScene(home, shown)
  if (shown.left === 0 || !shown.gaps.size()) {
    scenes.remove(FACTORY_SCENE, scene.target())
    delete FACTORY_SHOWN[home]
  } else scenes.put(FACTORY_SCENE, scene)
}

NetworkEvents.dataReceived('faetouched_factory_ghosts', function (e) {
  var home = String(e.data.getString('home')), shown = FACTORY_SHOWN[home]
  if (e.data.getBoolean('on')) {
    FACTORY_SHOWN[home] = {
      gaps: e.data.getList('gaps', 10), alpha: Number(e.data.getDouble('alpha')), fade: Number(e.data.getInt('fade_ticks')), left: null,
      dimension: String(e.player.getLevel().getDimension())
    }
    factoryGhostsDraw(home, FACTORY_SHOWN[home])
  } else if (shown) {
    shown.left = shown.fade
    shown.start = Number(e.player.getLevel().getLevelData().getGameTime())
  }
})

ClientEvents.tick(function () {
  Object.keys(FACTORY_SHOWN).forEach(function (home) {
    var shown = FACTORY_SHOWN[home]
    if (shown.left == null) return
    shown.left--
    factoryGhostsDraw(home, shown)
  })
})
ClientEvents.loggedOut(function () { FACTORY_SHOWN = {} })
