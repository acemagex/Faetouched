package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One watched position that changed: where, what was expected, what was found, the cause where Heddle knows it, who did
 * it where known (a player, the entity behind an explosion, a grazing mob), and, for a cause a mod noted
 * ({@link DisturbanceCause#OTHER}), the mod's key (since 0.11.0).
 *
 * <p>0.11.0 added {@code key}, the one component added to a 0.10.0 record (api-sketch-0.11.md, section 6.3): the
 * six-argument constructor of 0.9.0 is kept, so every call compiled against it links and runs; only a record pattern
 * written in source with six components needs the seventh. {@code equals}, {@code hashCode} and {@code toString} include
 * the key.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 7, "A held zone's watch"). Documentation: suite/heddle/docs/actions.md.
 */
public record ZoneDisturbance(ZoneWatch watch, BlockPos pos, BlockState expected, BlockState found, DisturbanceCause cause, Optional<Entity> by,
        Optional<ResourceLocation> key) {
    public ZoneDisturbance {
        Objects.requireNonNull(watch, "watch");
        pos = Objects.requireNonNull(pos, "pos").immutable();
        Objects.requireNonNull(expected, "expected");
        Objects.requireNonNull(found, "found");
        Objects.requireNonNull(cause, "cause");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(key, "key");
        if (key.isPresent() != (cause == DisturbanceCause.OTHER)) {
            throw new IllegalArgumentException("a disturbance carries a key exactly when its cause is OTHER, not " + cause + " with " + key);
        }
    }

    /** 0.9.0's form, with no key (any cause but {@link DisturbanceCause#OTHER}). */
    public ZoneDisturbance(final ZoneWatch watch, final BlockPos pos, final BlockState expected, final BlockState found, final DisturbanceCause cause,
            final Optional<Entity> by) {
        this(watch, pos, expected, found, cause, by, Optional.empty());
    }
}
