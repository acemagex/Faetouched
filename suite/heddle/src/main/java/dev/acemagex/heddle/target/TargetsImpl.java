package dev.acemagex.heddle.target;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TargetKind;
import dev.acemagex.heddle.api.TargetSettings;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.heddle.api.Targets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * Heddle's {@link Targets} (suite/heddle/docs/targets.md): the registry of kinds, reading a target file, finding an
 * entity across levels, and placing an anchor in the world. Internal.
 */
public final class TargetsImpl implements Targets {

    private static final Logger LOG = LogUtils.getLogger();
    /** 0.11.0: the pairs of dimensions a free point was read across, each logged once. */
    private static final java.util.Set<String> WRONG_DIMENSION = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Map<ResourceLocation, TargetKind> kinds = new LinkedHashMap<>();
    private volatile Map<ResourceLocation, TargetKind> fixed;

    /** RegisterHeddleEvent.targetKind and Heddle's own kinds. A second kind under one ID throws. */
    public synchronized void register(final ResourceLocation id, final TargetKind kind) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        if (fixed != null) throw new IllegalStateException("Heddle: kinds of target are fixed after RegisterHeddleEvent (" + id + ")");
        if (kinds.putIfAbsent(id, kind) != null) throw new IllegalStateException("Heddle: a second kind of target " + id);
    }

    /** After RegisterHeddleEvent: the kinds are fixed. */
    public synchronized void fix() {
        fixed = Map.copyOf(kinds);
    }

    private Map<ResourceLocation, TargetKind> all() {
        final Map<ResourceLocation, TargetKind> f = fixed;
        if (f != null) return f;
        synchronized (this) {
            return Map.copyOf(kinds);
        }
    }

    @Override
    public Set<ResourceLocation> kinds() {
        return all().keySet();
    }

    @Override
    public Optional<TargetKind> kind(final ResourceLocation id) {
        return Optional.ofNullable(all().get(id));
    }

    @Override
    public DataResult<TargetSpec> read(final JsonObject json, final Set<String> callerKeys, final RuleReader reader) {
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(callerKeys, "callerKeys");
        Objects.requireNonNull(reader, "reader");
        final JsonElement k = json.get("kind");
        if (k == null || !k.isJsonPrimitive() || !k.getAsJsonPrimitive().isString()) return DataResult.error(() -> "kind: expected a kind of target's ID, not " + k);
        final String text = k.getAsString();
        final ResourceLocation id = ResourceLocation.tryParse(text.contains(":") ? text : "heddle:" + text);
        if (id == null) return DataResult.error(() -> "kind: not an ID: " + text);
        final TargetKind kind = all().get(id);
        if (kind == null) return DataResult.error(() -> "kind: no kind of target " + id + " is registered (known: " + kinds() + ")");
        final JsonObject own = new JsonObject();
        for (final Map.Entry<String, JsonElement> e : json.entrySet()) {
            if (e.getKey().equals("kind") || callerKeys.contains(e.getKey())) continue;
            own.add(e.getKey(), e.getValue().deepCopy());
        }
        try {
            final DataResult<TargetSpec> r = kind.parse(new TargetSettings(id, own, reader));
            if (r == null) return DataResult.error(() -> "the kind of target " + id + " answered nothing");
            return r;
        } catch (final RuntimeException e) {
            LOG.error("Heddle: the kind of target {} failed to read its settings", id, e);
            return DataResult.error(() -> "the kind of target " + id + " failed: " + e);
        }
    }

    @Override
    public Optional<Entity> entity(final MinecraftServer server, final UUID uuid) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(uuid, "uuid");
        for (final ServerLevel level : server.getAllLevels()) {
            final Entity e = level.getEntity(uuid);
            if (e != null && !e.isRemoved()) return Optional.of(e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<Vec3> position(final MinecraftServer server, final TargetIdentity target, final Anchor anchor) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(anchor, "anchor");
        return switch (anchor) {
            case Anchor.Face f -> Optional.of(f.world());
            case Anchor.ZonePoint z -> target.id() instanceof TargetId.Zone zone
                    ? Optional.of(Vec3.atLowerCornerOf(zone.corner()).add(z.offset())) : Optional.empty();
            case Anchor.EntityPoint p -> entity(server, p.uuid()).flatMap(e -> entityPoint(e, p));
            // 0.11.0: a free point is where it is, read without its target; refused against another dimension's target
            case Anchor.Point p -> {
                if (target.dimension().isPresent() && !target.dimension().get().equals(p.dimension())) {
                    if (WRONG_DIMENSION.add(target.dimension().get().location() + ">" + p.dimension().location())) {
                        LOG.warn("Heddle: a free point in {} read against a target in {}; it has no position there", p.dimension().location(),
                                target.dimension().get().location());
                    }
                    yield Optional.empty();
                }
                yield Optional.of(p.pos());
            }
        };
    }

    /**
     * An entity point in the world: in the entity's AnchorFrame when it has one (its part ignored), else in its vanilla
     * frame at its part's place. Since 0.10.0 through {@link dev.acemagex.heddle.api.AnchorFrames}, which the client
     * uses too, so both sides place a point alike.
     */
    static Optional<Vec3> entityPoint(final Entity entity, final Anchor.EntityPoint p) {
        return entityFrame(entity, p.part()).map(f -> dev.acemagex.heddle.api.AnchorFrames.of(p, f).origin());
    }

    /** 0.13.0: where a grid at an anchor and pose sits now, as a body is placed on a client (suite/heddle/docs/scenes-picking-and-effects.md). */
    @Override
    public Optional<dev.acemagex.heddle.api.CellWorld> cellWorld(final MinecraftServer server, final TargetIdentity target, final Anchor at,
                                                                 final dev.acemagex.heddle.api.PropPose pose, final int resolution) {
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(pose, "pose");
        if (resolution < 1) throw new IllegalArgumentException("a resolution is 1 or more, not " + resolution);
        final Optional<AnchorFrame.Frame> frame;
        double slack = 0;
        switch (at) {
            case Anchor.Face f -> frame = Optional.of(dev.acemagex.heddle.api.AnchorFrames.of(f));
            case Anchor.ZonePoint z -> frame = target.id() instanceof TargetId.Zone zone
                    ? Optional.of(dev.acemagex.heddle.api.AnchorFrames.of(z, zone.corner())) : Optional.empty();
            case Anchor.EntityPoint p -> {
                final Optional<Entity> e = entity(server, p.uuid());
                frame = e.flatMap(x -> entityFrame(x, p.part())).map(f -> dev.acemagex.heddle.api.AnchorFrames.of(p, f));
                if (e.isPresent()) slack = e.get().position().distanceTo(new Vec3(e.get().xOld, e.get().yOld, e.get().zOld));
            }
            case Anchor.Point p -> frame = position(server, target, p).map(v -> dev.acemagex.heddle.api.AnchorFrames.of(p));
        }
        if (frame.isEmpty()) return Optional.empty();
        final dev.acemagex.heddle.api.PropPose.Between b = dev.acemagex.heddle.api.PropPose.Between.of(pose);
        final AnchorFrame.Frame posed = dev.acemagex.heddle.api.AnchorFrames.posed(frame.get(), b.offset(), b.rotation());
        return Optional.of(new GridPlace(posed, b.scale(), b.pivot(), resolution, slack));
    }

    /** A grid's place on the server: its posed frame, the pose's scale and pivot, and cells a model unit. */
    private record GridPlace(AnchorFrame.Frame posed, float scale, Vec3 pivot, int resolution, double slack) implements dev.acemagex.heddle.api.CellWorld {
        @Override
        public Vec3 toWorld(final Vec3 cellPoint) {
            return dev.acemagex.heddle.api.AnchorFrames.modelToWorld(posed, scale, pivot, cellPoint.scale(1.0 / resolution));
        }
    }

    /** The frame an entity point's local positions are in, on the server (partial tick 1). */
    static Optional<AnchorFrame.Frame> entityFrame(final Entity entity, final int part) {
        if (entity instanceof AnchorFrame framed) return Optional.of(framed.anchorFrame(new AnchorFrame.FrameQuery(1.0F)));
        Entity at = entity;
        if (part >= 0) {
            final net.neoforged.neoforge.entity.PartEntity<?>[] parts = entity.getParts();
            if (parts == null || part >= parts.length) return Optional.empty();
            at = parts[part];
        }
        final float yaw = entity instanceof LivingEntity living ? living.yBodyRot : entity.getYRot();
        return Optional.of(dev.acemagex.heddle.api.AnchorFrames.vanillaFrame(at.position(), yaw, entity.getXRot()));
    }

    /**
     * Vanilla's frame for an entity: yaw (degrees, 0 facing +z, growing clockwise seen from above, as vanilla's) about y,
     * then pitch (degrees, positive looking down) about the turned x. Local +z is the entity's forward: at yaw 90 it is
     * -x, at pitch 90 it is -y (as {@code Entity.calculateViewVector}). Package-private for tests.
     */
    static Quaternionf vanillaFrame(final float yawDegrees, final float pitchDegrees) {
        return dev.acemagex.heddle.api.AnchorFrames.vanillaFrame(Vec3.ZERO, yawDegrees, pitchDegrees).rotation();
    }

    static Vec3 rotate(final Quaternionf q, final Vec3 v) {
        final Vector3f r = q.transform(new Vector3f((float) v.x, (float) v.y, (float) v.z));
        return new Vec3(r.x, r.y, r.z);
    }
}
