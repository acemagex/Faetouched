/**
 * Qualia's public surface: the only package of Qualia that other mods may name. Everything outside it is internal and
 * may change in any release.
 *
 * <p>A quale is declared by a pack in a data file; {@link dev.acemagex.qualia.api.Quale} is one accepted definition,
 * {@link dev.acemagex.qualia.api.Shape} what its values are, {@link dev.acemagex.qualia.api.QualiaApi} reads and
 * writes values, and {@link dev.acemagex.qualia.api.RegisterShapesEvent} adds a shape type. A suite mod that must not
 * name Qualia uses Qualia's Heddle rule types and merger instead. Docs: suite/qualia/docs/; rules: suite/README.md.
 *
 * <p><b>Who implements what</b> (B-114). A mod implements {@link dev.acemagex.qualia.api.Shape} and
 * {@link dev.acemagex.qualia.api.ShapeType} (they may only gain {@code default} methods), and may build the records
 * they take ({@link dev.acemagex.qualia.api.Portion} and the like). These only Qualia makes or implements: a mod never constructs a {@link dev.acemagex.qualia.api.Quale}, posts a
 * {@link dev.acemagex.qualia.api.QualeChangedEvent} or {@link dev.acemagex.qualia.api.RegisterShapesEvent},
 * implements {@link dev.acemagex.qualia.api.QualiaApi.Services} or calls {@code QualiaApi.install}; those may change in
 * any release.
 */
package dev.acemagex.qualia.api;
