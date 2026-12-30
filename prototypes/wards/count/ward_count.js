// priority: 100
// Only for prototypes/wards/look.txt, never in the pack: counts what the night brings, before the ward's own script can say
// no. The ward stands at 100 -60 0; the circle round -100 -60 0 is as wide and has none. Every second each creature asked for
// is looked up again, let in or not, and taken away, so that the world never fills up and new ones keep coming.
var WC_R = Number(JSON.parse(String(JsonIO.readString('kubejs/data/faetouched/wards.json'))).radius)
var wcNew = [], wcEvents = 0, wcSum = {}

function wcCircle(x, z) {
  var dz = z - 0.5
  if ((x - 100.5) * (x - 100.5) + dz * dz <= WC_R * WC_R) return 'ward'
  if ((x + 99.5) * (x + 99.5) + dz * dz <= WC_R * WC_R) return 'none'
  return null
}

EntityEvents.checkSpawn(function (e) {
  if (String(e.getType()) != 'NATURAL') return
  wcEvents++
  wcNew.push({ mob: e.entity, at: wcCircle(e.x, e.z), kind: wardKinds('undead', wardTime(e.level))[String(e.entity.type)] === true ? 'undead' : 'others' })
})

ServerEvents.tick(function (e) {
  var now = Number(e.server.getTickCount())
  if (now % 20 == 0) {
    wcNew.forEach(function (one) {
      var is = one.mob.isAddedToLevel()
      if (one.at != null) {
        var key = one.at + ' ' + one.kind
        if (wcSum[key] == null) wcSum[key] = { came: 0, stayed: 0 }
        wcSum[key].came++
        if (is) wcSum[key].stayed++
      }
      if (is) one.mob.discard()
    })
    wcNew = []
  }
  if (now % 200 == 0) {
    console.info('[wardcount] ' + wcEvents + ' natural spawns asked for in 10 s; since the start ' + JSON.stringify(wcSum))
    wcEvents = 0
  }
})
