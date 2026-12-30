/**
 * Lode's public surface: the only package of Lode other mods may name. Everything outside it is internal and may change
 * in any release.
 *
 * <p>In 0.1.0 Lode places ore veins from a pack's {@code lode:vein} data files (suite/lode/docs/data-formats.md) and keeps,
 * with each chunk it placed veins in, a record of them. {@link dev.acemagex.lode.api.LodeApi} reads that record and the
 * generator's numbers: it is where a prospecting system attaches (suite/lode/README.md, "Where later work attaches").
 * The design record: knowledge/archive/suite-api-sketches/lode/api-sketch-0.1.md.
 *
 * <p><b>Who implements what.</b> Only Lode implements {@code LodeApi.Backend}; it may gain methods in any minor release.
 */
package dev.acemagex.lode.api;
