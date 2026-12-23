package dev.acemagex.qualia.api;

import org.jetbrains.annotations.ApiStatus;

/**
 * The qualia of the gas in one cell, as one object for its owner to keep beside the cell. It cannot be changed and is safe
 * on any thread. Two grades that say the same are the same object, so {@code ==} compares them; plain gas is {@code null}.
 * Only {@link GasGrades} makes and reads them.
 *
 * <p>Since 0.11.0. Documentation: suite/qualia/docs/gases.md.
 */
@ApiStatus.NonExtendable
public interface GasGrade {
}
