// Factories (issue 2; knowledge/gameplay/factories.md), the startup half: the first factory's recipe type and the two goods
// that exist only inside it. The machines are mbd2/machines/bone_works*.json; what they do is in
// server_scripts/faetouched_factories.js.
//
// Not in normal play yet: nothing here registers unless minecraft/local/first-factory.json exists (git-ignored), the same
// gate as the machine files'. A missing file reads as the text "null".

var FACTORIES_AT_START = (function () {
  try {
    var text = String(JsonIO.readString('local/first-factory.json'))
    return text != 'null' && text.length > 0
  } catch (err) { return false }
})()

if (FACTORIES_AT_START) {
  if (typeof MBDRegistryEvents === 'undefined') {
    console.error('Factories: MBDRegistryEvents is missing (is Multiblocked2 loaded?), so the factory has no recipes')
  } else {
    MBDRegistryEvents.recipeType(function (e) { e.createRecipeType('faetouched:bone_works_run') })
  }
  StartupEvents.registry('item', function (e) {
    e.create('faetouched:bone_charge').displayName('Bone Charge').texture('minecraft:item/bone')
    e.create('faetouched:ground_bone_charge').displayName('Ground Bone Charge').texture('minecraft:item/bone_meal')
  })

  // The building mode (client_scripts/faetouched_factory_ghosts.js). Its ghosts are two Heddle scenes of 64 blocks, whose IDs must be
  // registered on the client while the game starts. They take the place of Multiblocked2's own preview, which it shows on a
  // sneaking click that nobody else answered, for a set time.
  if (Platform.isClientEnvironment()) {
    NativeEvents.onEvent('dev.acemagex.heddle.api.client.RegisterHeddleClientEvent', function (e) {
      e.scene('kubejs:factory_ghosts', {})
      e.scene('kubejs:factory_ghosts_more', {})
    })
  }
  NativeEvents.onEvent('com.lowdragmc.mbd2.common.machine.definition.config.event.MachineUseWithoutItemEvent', function (e) {
    if (String(e.machine.getDefinition().id()) != 'faetouched:bone_works') return
    if (e.player.isShiftKeyDown() && !e.machine.isFormed()) e.setInteractionResult('success')
  })
}
