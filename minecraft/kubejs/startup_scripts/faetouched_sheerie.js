// The Sheerie: a small light over the bog by night, that now and then leads a traveller (knowledge/world/creatures/sheerie.md). Its
// model, clips, colours and sounds are placeholders, and the author's to make. Here is its body; what it does is its tree's
// (data/faetouched/instinct/sheerie.tree.json, played by Instinct 0.34.0 or later). Where it comes by
// itself: server_scripts/faetouched_sheerie_appears.js.
//
// What one sees of it is an effect of Photon's that Heddle plays on it: assets/faetouched/heddle_effects/sheerie.spellfx, made for
// changing in Gobo, the spell editor. The effect's gem is the orb's colour and its wood the core's. How brightly it shines is its state's
// (Instinct's glow): at 0 there is no orb. The model under assets/faetouched/ is empty, and its clips only keep the time.

var SHEERIE_COLOURS = { gold: 0xFFC45A, green: 0x86F28C, blue: 0x6DBEFF, violet: 0xB98CFF }
var SHEERIE_NAMES = Object.keys(SHEERIE_COLOURS)
var SHEERIE_ORB = 'faetouched:sheerie/linger'
var SHEERIE_SEEN = 64 // blocks from the player within which it has its orb
var SHEERIE_SOUNDS = { bob: 'minecraft:block.amethyst_block.chime', wink: 'minecraft:block.candle.extinguish' } // by the clip
var SheerieFile = JSON.parse(String(JsonIO.readString('kubejs/data/faetouched/sheerie.json')))
var sheerieHeard = {} // on the player's computer, by UUID: the number of the clip whose sound was played last
var sheerieOrbs = {} // on the player's computer, by UUID: the effect that plays on it, and how brightly it was begun
var SheerieFx = null // the client's classes, loaded with the first orb: a server does not have them

// Its colour hangs on its ID, so every player sees the same one and nothing is saved.
global.sheerieColour = mob => {
  let id = String(mob.getStringUuid()), sum = 0
  for (let i = 0; i < id.length; i++) sum = (sum * 31 + id.charCodeAt(i)) % 9973
  return SHEERIE_NAMES[sum % SHEERIE_NAMES.length]
}

// How brightly it shines, 0 to 15. Without Instinct, or with one from before 0.34.0, it just shines.
global.sheerieGlow = mob => {
  let mind = global.leshyMind()
  if (mind == null) return 7
  try { return Number(mind.glow(mob)) } catch (err) { return 7 }
}

// A colour moved towards white, and darkened: light that is added to the picture is dimmer the darker its colour.
global.sheerieShade = (colour, white, by) => {
  let out = 0xFF, part = 0
  for (let shift = 16; shift >= 0; shift -= 8) {
    part = (colour >> shift) & 0xFF
    out = (out << 8) | Math.round((part + (255 - part) * white) * by)
  }
  return out
}

// Begins its orb, ends it, or begins it anew where its brightness has changed: the old sprites fade while the new ones come.
global.sheerieOrb = entity => {
  let id = String(entity.getStringUuid()), had = sheerieOrbs[id], glow = global.sheerieGlow(entity)
  if (SheerieFx == null) {
    SheerieFx = {
      client: Java.loadClass('dev.acemagex.heddle.api.client.HeddleClientApi'),
      call: Java.loadClass('dev.acemagex.heddle.api.EffectCall'),
      target: Java.loadClass('dev.acemagex.heddle.api.TargetIdentity'),
      run: Java.loadClass('dev.acemagex.heddle.api.EffectRun'),
      point: Java.loadClass('dev.acemagex.heddle.api.Anchor$EntityPoint'),
      vec: Java.loadClass('net.minecraft.world.phys.Vec3'),
      game: Java.loadClass('net.minecraft.client.Minecraft'),
      orb: ID.mc(SHEERIE_ORB)
    }
  }
  let me = SheerieFx.game.getInstance().player
  if (me == null || Number(me.distanceToEntity(entity)) > SHEERIE_SEEN) glow = 0
  if (had != null && had.glow == glow && had.plays.live()) return
  if (had != null) {
    had.plays.stop()
    delete sheerieOrbs[id]
  }
  if (glow <= 0) return
  // those that left without a last tick here
  Object.keys(sheerieOrbs).forEach(k => { if (!sheerieOrbs[k].plays.live()) delete sheerieOrbs[k] })
  let colour = SHEERIE_COLOURS[global.sheerieColour(entity)], by = Math.pow(glow / 15, 0.8)
  let at = new SheerieFx.point(entity.getUuid(), -1, new SheerieFx.vec(0, 0.25, 0), new SheerieFx.vec(0, 1, 0))
  // made whole: EffectCall.at has two forms, and a script can't choose between them
  let target = SheerieFx.target.ofEntity(SheerieFx.call.ENTITY_KIND, entity.getUuid())
  let call = new SheerieFx.call(SheerieFx.orb, target, at, global.sheerieShade(colour, 0, by), 0.9 + 0.3 * glow / 15, global.sheerieShade(colour, 0.7, by))
  sheerieOrbs[id] = { glow: glow, plays: SheerieFx.client.effects().start(SheerieFx.run.timed(call, SheerieFx.run.MAX_TICKS)) }
}

// On the server: the sound of one that leads, and the leaving of one that only drifted by. One with a name stays.
global.sheerieServerTick = entity => {
  let tick = Number(entity.tickCount), leads = SheerieFile.leads, drifting = SheerieFile.drifting, mind = global.leshyMind()
  if (mind != null && tick % leads.every == 0 && String(mind.state(entity)).indexOf('lead') == 0) entity.playSound(leads.sound, leads.volume, leads.pitch)
  if (tick % 100 != 0 || entity.hasCustomName() || !entity.persistentData.contains('sheerie_drifts')) return
  if (entity.level.isDay() || entity.level.getNearestPlayer(entity, drifting.leave_at) == null) entity.discard()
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

  // On the server see above; the rest is on the player's computer. A light on the ground goes by what kind of creature it is and by flags that every creature has, so
  // while it shines it carries the one for sprinting, which means nothing for a light that floats:
  // assets/faetouched/dynamiclights/entity/sheerie.json, read by LambDynamicLights.
  sheerie.tick(entity => {
    if (!entity.level.isClientSide()) {
      global.sheerieServerTick(entity)
      return
    }
    let shines = global.sheerieGlow(entity) > 0
    if (entity.isSprinting() != shines) entity.setSprinting(shines)
    // while it is dark it counts as invisible, so that JourneyMap does not mark it
    if (entity.isInvisible() == shines) entity.setInvisible(!shines)
    global.sheerieOrb(entity)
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
  // the model has nothing to paint, but a picture is asked for all the same
  sheerie.textureResource(entity => 'faetouched:textures/particle/sheerie_glow.png')
})
