package dev.acemagex.heddle.api;

import com.mojang.serialization.DataResult;

/**
 * A kind of target: turns a mod's target file into a {@link TargetSpec}. Implemented by mods: may only gain default
 * methods. Registered in {@link RegisterHeddleEvent#targetKind}; Heddle ships {@code heddle:block}, {@code heddle:block_blob},
 * {@code heddle:zone} and {@code heddle:entity}. {@link #parse} may run on any thread, as a rule type's does.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
@FunctionalInterface
public interface TargetKind {
    /** Reads one target file's settings: the kind's own keys only ({@link Targets#read} leaves out the rest). */
    DataResult<TargetSpec> parse(TargetSettings settings);
}
