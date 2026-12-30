/**
 * Cantrip's public surface: the only package of Cantrip other mods may name. Everything outside it is internal and may
 * change in any release.
 *
 * <p>A Java mod may add effect pieces: it implements {@code EffectPiece} and registers it in {@code RegisterCantripEvent}. A
 * pack registers its staff and its cut gems of the classes in {@code api.item} (0.4.0), under IDs of its own. A pack declares everything else as data: elements, tags, gem types, spells,
 * glyphs, pairs, frames, woods, enchantments, curios, statuses, creatures and the rest (the data-formats pages in suite/cantrip/docs). Rules:
 * suite/README.md.
 *
 * <p><b>Who implements what.</b> A mod implements {@code EffectPiece} (it may only gain {@code default} methods).
 * Only Cantrip implements {@code PieceRun}, {@code PieceReadEnv} and {@code ItemHooks} and posts {@code RegisterCantripEvent}; those
 * may gain methods in any minor release.
 */
package dev.acemagex.cantrip.api;
