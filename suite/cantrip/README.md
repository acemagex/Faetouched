# Cantrip

Data-driven real-time carved-staff magic and enemy-break mod for NeoForge 1.21.1 (`cantrip`, package `dev.acemagex.cantrip`, version `0.27.0`, network v6, MIT).

Players wield a four-faced carved staff combining swappable spell gems, permanent glyphs, a frame, an elemental wood, a break-effect enchantment, and worn curios against enemies with Kind/Type/Species resistances and universal break meters.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`, Heddle `>= 0.31.0`, Helve `>= 0.7.0`, LDLib2 `>= 2.2.49`, Photon `>= 2.2.13` (on the server too)
- **Optional:** Jade, which then shows what a creature resists; EMI, which then has pages of every cut, staff part and glyph (worn curios come through Heddle's own Curios hook); Instinct `>= 0.2`, whose trees then answer a blow in place of `blink_away`

## What Cantrip Provides

- **Pure rules engine:** 8 elements with damage-type tags, unified tags, 19 stats across 3 scopes, 9-step damage function, per-spell charges & hybrid recharge, bounded event triggers, statuses, and CC clarity.
- **Enemy break system:** Kind/Type/Species taxonomy, 5-step resistance order with a 99% Physical ceiling, universal break meters, enchantment break effects, and weapon-hit integration.
- **Playable core (`0.4.0`–`0.5.0`):** Staff/gem/spellbook items, client-predicted casting and input buffering, held spells (`windup` / `stream`), 17 effect pieces, summons, the spellbook's LDLib2 screen, worn curios, and HUD.
- **Staff workshop (`0.19.0`–`0.25.0`):** a staff stand, a cutting block, an attuning stone and a reading stand, each worked by hand in the world with no screen.
- **Making magic things (`0.7.0`):** Heddle outcomes that make a staff, carve a glyph, enchant, cut a gem and teach a cut, for a pack's own stints, loot and recipes; a broken staff item.
- **Seeing a creature (`0.8.0`):** a pack's resistance displays, and with Jade a creature's Kind, resistances and break meter.
- **Looks and sounds (`0.9.0`):** each spell or element may name its own sound and effect for the cast, the way, the hit, a zone, a pool and a break; since `0.14.0` also for the wind-up, one effect file for them all, and a colour for each wood. A spell's effects can be made in Photon, required since `0.17.0`; Heddle plays them.
- **Pages in EMI (`0.12.0`):** what each cut, frame, wood, enchantment and glyph gives, with no cut named that its reader has not learned.
- **Pack tooling:** 21 embedded JSON Schemas (`META-INF/cantrip/schemas/`), `-Dcantrip.test=true` vertical slice, and `node tools/suite.js staves` random-loadout balance audit.

## Documentation (`docs/`)

Start at the **[Cantrip Documentation Index](docs/index.md)**:
- [Architecture & Invariants](docs/architecture.md) · [Rules Engine](docs/rules-engine.md) · [Enemies & Break](docs/enemies-and-break.md) · [Playable Core](docs/playable-core.md) · [Staff Workshop](docs/workshop.md) · [Test Slice & Roadmap](docs/slice-and-roadmap.md)
- [Data Formats: Spells](docs/data-formats-spells.md) · [Staff & Curios](docs/data-formats-staff-and-curios.md) · [Enemies](docs/data-formats-enemies.md) · [Making](docs/data-formats-making.md)
- [Pages in EMI](docs/recipe-viewer.md) · [Testing](docs/testing.md)
