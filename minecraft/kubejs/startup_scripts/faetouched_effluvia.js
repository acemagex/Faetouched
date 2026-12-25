// Effluvia's clouds beside the live gas engine, behind a gate that is off (EFF-0; suite/effluvia/docs/testing.md).
//
// Two placeholder clouds are registered from the Java mod's block class, only when Effluvia is loaded and the gate file
// minecraft/local/effluvia.json exists (git-ignored; never commit it). They hold no gas: nothing moves them. They are here
// to be looked at beside the live clouds and for test E1. The live gases, faetouched_gases.js, know nothing of them,
// but while the gate is open Effluvia answers for Heddle's medium in their place, and refuses every emission.
// A missing file reads as the text "null", and an unreadable one keeps the gate shut.

var EFFLUVIA_CLOUDS_ON = Platform.isLoaded('effluvia') && (function () {
  try {
    var text = String(JsonIO.readString('local/effluvia.json'))
    return text != 'null' && text.length > 0
  } catch (err) { return false }
})()

if (EFFLUVIA_CLOUDS_ON) {
  var EffluviaApi = Java.loadClass('dev.acemagex.effluvia.api.EffluviaApi')
  console.info('[effluvia] gate open (minecraft/local/effluvia.json): registering two placeholder clouds')
  StartupEvents.registry('block', e => {
    // rising, tint, light (0 to 15): the colours of steam and bog miasma
    e.createCustom('faetouched:effluvia_rising_cloud', () => EffluviaApi.cloud(true, 0xE8EEF2, 0))
    e.createCustom('faetouched:effluvia_sinking_cloud', () => EffluviaApi.cloud(false, 0x6B8F3A, 0))
  })
}
