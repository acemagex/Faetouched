package dev.acemagex.stint.api;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import java.util.List;

/**
 * Where a {@code stint:trace} step's paths come from, and since 0.11.0 a {@code stint:chisel} step's line
 * (since 0.7.0, docs/carving-and-tracing.md), registered under an ID
 * in {@link RegisterStintEvent#tracePath} and named in a step's settings ({@code "path": { "type": <ID>, ... }}). Stint's
 * own is {@code stint:points} (points in the target's frame); a system mod may add others (a vein's web over its faces).
 * A system mod implements it; it only ever gains {@code default} methods.
 */
public interface TracePathSource {

    /** Reads the source's settings: the {@code "path"} object less its {@code "type"}. Refuse keys you do not know. Any thread, at load. */
    DataResult<Object> settings(JsonObject json);

    /**
     * The paths for this record now, in world coordinates, worked out when the step begins and kept (server thread; but see {@link #againUntilTraced}): 1 to 16
     * paths of 2 to 64 points, at most 256 points in all, every point within 63 blocks of the target's origin on each
     * axis (a shown point is a short in 1/512 of a block); anything
     * else refuses the step's beginning with a reason. Empty refuses it too (but see {@link #passesWithoutPaths}).
     */
    List<List<TracePoint>> paths(StepContext<?, ?> ctx, Object settings);

    /**
     * Whether a trace or a chisel this source gives no usable paths passes without a score instead of refusing to begin (since
     * 0.8.0). For a source whose paths come from the world: a player must never be stuck on a target nothing can be
     * traced on. False by default.
     */
    default boolean passesWithoutPaths(final Object settings) {
        return false;
    }

    /**
     * Whether a trace's paths are worked out afresh each time a player takes the stint up before anything of them is traced
     * (since 0.23.0): for a source that goes by where the player stands. False by default: the paths a step began with stay.
     */
    default boolean againUntilTraced(final Object settings) {
        return false;
    }

    /**
     * What a trace's paths are drawn on when it is no whole block face, worked out right after {@link #paths} and kept with
     * them (since 0.23.0). Empty by default: the block faces the paths lie on. A {@code stint:chisel} step never asks.
     */
    default java.util.Optional<TraceSurface> surface(final StepContext<?, ?> ctx, final Object settings) {
        return java.util.Optional.empty();
    }

    /**
     * What of the paths is traced already, worked out right after {@link #paths} (since 0.30.0): for a mod that keeps a half-done
     * line itself, on an item or in its own block. The trace begins there, its accuracy with it, and passes at once where
     * that is enough. A stretch of a path that there is none of is left out. Nothing by default. A {@code stint:chisel} step never asks.
     */
    default Traced traced(final StepContext<?, ?> ctx, final Object settings) {
        return Traced.NONE;
    }
}
