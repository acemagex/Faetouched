package dev.acemagex.heddle.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Anchors placed in the client's world at a frame's partial tick (suite/heddle/docs/scenes-props-and-drawings.md): a face point at once, a
 * zone point from the scene's zone, an entity point from the entity the client has loaded, its place and turn
 * interpolated as the server's {@code TargetsImpl} reads them (a living entity's body yaw, a part's place), so a drawing
 * rides a moving entity. Client thread only. Internal.
 */
final class ClientFrames {

    /** 0.11.0: the pairs of dimensions a free point was read across on this client, each logged once. */
    private static final java.util.Set<String> WRONG_DIMENSION = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final ClientLevel level;
    private final ClientEntities entities;
    private final float partial;

    ClientFrames(final ClientLevel level, final ClientEntities entities, final float partial) {
        this.level = level;
        this.entities = entities;
        this.partial = partial;
    }

    ClientLevel level() {
        return level;
    }

    float partial() {
        return partial;
    }

    /** The game time at this frame, with its partial tick. */
    double now() {
        return time(level.getGameTime(), partial);
    }

    /**
     * A game time with a frame's partial tick. The cast matters: a {@code long} plus a {@code float} is a {@code float},
     * which keeps no fraction of a tick from 2^23 ticks on, about 5 days of play (0.23.1).
     */
    static double time(final long gameTime, final float partial) {
        return gameTime + (double) partial;
    }

    /** An anchor's frame now, or empty when its entity is not loaded or a zone point's target is not a zone. */
    Optional<AnchorFrame.Frame> frame(final TargetIdentity target, final Anchor anchor) {
        return switch (anchor) {
            case Anchor.Face f -> Optional.of(AnchorFrames.of(f));
            case Anchor.ZonePoint z -> zoneCorner(target).map(c -> AnchorFrames.of(z, c));
            case Anchor.EntityPoint p -> entityFrame(p.uuid(), p.part()).map(e -> AnchorFrames.of(p, e));
            // 0.11.0: a free point in this level's dimension only
            case Anchor.Point p -> {
                if (level() != null && level().dimension().equals(p.dimension())) yield Optional.of(AnchorFrames.of(p));
                if (level() != null && WRONG_DIMENSION.add(level().dimension().location() + ">" + p.dimension().location())) {
                    org.slf4j.LoggerFactory.getLogger(ClientFrames.class).warn("Heddle: a free point in {} read in {}; it is not drawn here",
                            p.dimension().location(), level().dimension().location());
                }
                yield Optional.empty();
            }
        };
    }

    /** The frame an entity point's local positions are in: the entity's own, or its (part's) place with its turn. */
    Optional<AnchorFrame.Frame> entityFrame(final UUID uuid, final int part) {
        final Entity e = entity(uuid);
        if (e == null) return Optional.empty();
        if (e instanceof AnchorFrame framed) return Optional.of(framed.anchorFrame(new AnchorFrame.FrameQuery(partial)));
        Entity at = e;
        if (part >= 0) {
            final net.neoforged.neoforge.entity.PartEntity<?>[] parts = e.getParts();
            if (parts == null || part >= parts.length) return Optional.empty();
            at = parts[part];
        }
        final float yaw = e instanceof LivingEntity l ? Mth.rotLerp(partial, l.yBodyRotO, l.yBodyRot) : Mth.rotLerp(partial, e.yRotO, e.getYRot());
        final float pitch = Mth.lerp(partial, e.xRotO, e.getXRot());
        return Optional.of(AnchorFrames.vanillaFrame(at.getPosition(partial), yaw, pitch));
    }

    Entity entity(final UUID uuid) {
        return entities.get(uuid);
    }

    static Optional<BlockPos> zoneCorner(final TargetIdentity target) {
        return target.id() instanceof TargetId.Zone z ? Optional.of(z.corner()) : Optional.empty();
    }

    /** Whether a scene's target belongs in this level: a block or zone target of this dimension; an entity target loaded here. */
    boolean inLevel(final TargetIdentity target) {
        if (target.id() instanceof TargetId.OfEntity e) return entity(e.uuid()) != null;
        return target.dimension().map(d -> d.equals(level.dimension())).orElse(false);
    }
}
