// The Sheerie: a small light over the bog by night, that now and then leads a traveller (knowledge/world/creatures/sheerie.md). Its
// model, clips, colours and sounds are placeholders, and the author's to make. Here is its body; what it does is its tree's
// (data/faetouched/instinct/sheerie.tree.json, played by Instinct 0.34.0 or later). It never spawns by itself: /sheerie or /summon.
//
// EntityJS finds the model and the clips at its default paths under assets/faetouched/: geo/entity/sheerie.geo.json and
// animations/entity/sheerie.animation.json. How brightly it shines is its state's (Instinct's glow): at 0 it is not to be seen.

var SHEERIE_COLOURS = ['gold', 'green', 'blue', 'violet']
var SHEERIE_TEXTURES = {
  gold: 'faetouched:textures/entity/sheerie_gold.png',
  green: 'faetouched:textures/entity/sheerie_green.png',
  blue: 'faetouched:textures/entity/sheerie_blue.png',
  violet: 'faetouched:textures/entity/sheerie_violet.png'
}
var SHEERIE_SOUNDS = { bob: 'minecraft:block.amethyst_block.chime', wink: 'minecraft:block.candle.extinguish' } // by the clip
var sheerieHeard = {} // on the player's computer, by UUID: the number of the clip whose sound was played last
var SheerieRenderType = null // the client's class, loaded on the first frame: a server does not have it

// Its colour hangs on its ID, so every player sees the same one and nothing is saved.
global.sheerieColour = mob => {
  let id = String(mob.getStringUuid()), sum = 0
  for (let i = 0; i < id.length; i++) sum = (sum * 31 + id.charCodeAt(i)) % 9973
  return SHEERIE_COLOURS[sum % SHEERIE_COLOURS.length]
}

// How brightly it shines, 0 to 15. Without Instinct, or with one from before 0.34.0, it just shines.
global.sheerieGlow = mob => {
  let mind = global.leshyMind()
  if (mind == null) return 7
  try { return Number(mind.glow(mob)) } catch (err) { return 7 }
}

StartupEvents.registry('entity_type', event => {
  let sheerie = event.create('faetouched:sheerie', 'entityjs:mob')
  sheerie.mobCategory('ambient')
  sheerie.sized(0.5, 0.5)
  sheerie.noEggItem()
  sheerie.isPersistenceRequired(true)
  sheerie.isPushable(false)
  sheerie.clientTrackingRange(8)
  sheerie.setHurtSound(context => 'minecraft:block.amethyst_block.hit')
  sheerie.setDeathSound('minecraft:block.candle.extinguish')
  sheerie.attributes(a => {
    a.add('minecraft:generic.movement_speed', 0.3) // its tree sets each pace
    a.add('minecraft:generic.follow_range', 32.0)
    a.add('minecraft:generic.max_health', 6.0)
  })

  // On the player's computer only. A light on the ground goes by what kind of creature it is and by flags that every creature has, so
  // while it shines it carries the one for sprinting, which means nothing for a light that floats:
  // assets/faetouched/dynamiclights/entity/sheerie.json, read by LambDynamicLights.
  sheerie.tick(entity => {
    if (!entity.level.isClientSide()) return
    let shines = global.sheerieGlow(entity) > 0
    if (entity.isSprinting() != shines) entity.setSprinting(shines)
    let mind = global.leshyMind(), told = mind == null ? '' : String(mind.clip(entity))
    if (told == '') return
    let words = told.split(' '), id = String(entity.getStringUuid())
    if (sheerieHeard[id] == words[0]) return
    if (Object.keys(sheerieHeard).length > 200) sheerieHeard = {}
    sheerieHeard[id] = words[0]
    // one that comes into sight in the middle of a clip does not begin it anew
    if (Number(words[1]) < 5 && SHEERIE_SOUNDS[words[2]] != null) entity.level.playLocalSound(entity.getX(), entity.getY(), entity.getZ(), SHEERIE_SOUNDS[words[2]], 'neutral', 0.6, 1.0, false)
  })

  // the clip its state plays; else it hovers, or is folded away to nothing while it is dark
  sheerie.addAnimationController('main', 2, e => {
    let mind = global.leshyMind(), told = mind == null ? '' : String(mind.clip(e.entity))
    if (told != '') e.thenPlayAndHold('animation.sheerie.' + told.split(' ')[2])
    else e.thenLoop('animation.sheerie.' + (global.sheerieGlow(e.entity) > 0 ? 'idle' : 'dark'))
    return true
  })
  sheerie.textureResource(entity => SHEERIE_TEXTURES[global.sheerieColour(entity)])

  if (Platform.isClientEnvironment()) {
    // drawn as light: full-bright, blended by its own alpha
    sheerie.renderType(entity => {
      if (SheerieRenderType == null) SheerieRenderType = Java.loadClass('net.minecraft.client.renderer.RenderType')
      return SheerieRenderType.entityTranslucentEmissive(SHEERIE_TEXTURES[global.sheerieColour(entity)])
    })
    // brighter is bigger, up to a third
    sheerie.scaleModelForRender(context => {
      let by = 0.9 + 0.3 * global.sheerieGlow(context.entity) / 15
      context.poseStack.scale(by, by, by)
    })
  }
})
