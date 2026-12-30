package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A place an activity is about: a session's target. A block position (since 0.7.0); or, since 0.9.0, an entity it
 * follows ({@link #following}: the distance is to the entity wherever it is in the player's level) or an area it covers
 * ({@link #around}: the distance is to the box, 0 inside, so a long vein or a wide plot keeps its session wherever it is
 * worked). The arbiter's distance for {@link ActivityRules#maxDistance} is measured accordingly; an entity not in the
 * player's level is as far as another dimension.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/activities.md); the entity and the area since 0.9.0 (suite/heddle/docs/targets.md).
 */
public record ActivityAnchor(ResourceKey<Level> dimension, BlockPos pos, Optional<UUID> entity, Optional<BoundingBox> area) {

    public ActivityAnchor {
        Objects.requireNonNull(dimension, "dimension");
        pos = Objects.requireNonNull(pos, "pos").immutable();
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(area, "area");
        if (entity.isPresent() && area.isPresent()) throw new IllegalArgumentException("an anchor follows an entity or covers an area, not both");
    }

    /** A block position (as in 0.7.0 and 0.8.0). */
    public ActivityAnchor(final ResourceKey<Level> dimension, final BlockPos pos) {
        this(dimension, pos, Optional.empty(), Optional.empty());
    }

    /** Follows this entity: its level's dimension, its block position now, and its UUID. Since 0.9.0. */
    public static ActivityAnchor following(final Entity entity) {
        Objects.requireNonNull(entity, "entity");
        return new ActivityAnchor(entity.level().dimension(), entity.blockPosition(), Optional.of(entity.getUUID()), Optional.empty());
    }

    /** Covers this area, both corners included; the position is its centre. Since 0.9.0. */
    public static ActivityAnchor around(final ResourceKey<Level> dimension, final BoundingBox area) {
        Objects.requireNonNull(area, "area");
        return new ActivityAnchor(dimension, area.getCenter(), Optional.empty(), Optional.of(area));
    }
}
