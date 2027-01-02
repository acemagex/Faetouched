package dev.acemagex.helve.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Ease;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropMove;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.helve.Helve;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.surface.SurfaceMessages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.slf4j.Logger;

/** The surfaces this client was told of, and the Heddle scenes that show them. */
final class ClientSurfaces {

    private static final Logger LOG = LogUtils.getLogger();
    private static final float GHOST = 0.5F;
    private static final int FLIGHT = 10;          // ticks a sent thing is seen flying
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);

    /** A surface, and the scene last made of it. */
    private static final class Shown {
        private final SurfaceMessages.Show show;
        private final TargetIdentity target;
        private Scene scene;
        /** Something about it depended on the player, so the next tick must look again. */
        private boolean busy = true;
        private boolean broken;

        Shown(final SurfaceMessages.Show show) {
            this.show = show;
            this.target = TargetIdentity.of(show.id().kind(), show.level(), new TargetId.AtBlock(show.id().pos()));
        }
    }

    /** What is known of one dimension. */
    private static final class Known {
        private final Map<SurfaceId, Shown> surfaces = new LinkedHashMap<>();
        /** The level itself, once this client has been in it while a message came; null before. */
        private ClientLevel level;
        /** What is flying in now. */
        private final List<SurfaceMessages.Flew> flights = new ArrayList<>();
    }

    /** More than one only with a mod that shows two dimensions at once. */
    private final Map<ResourceKey<Level>, Known> levels = new HashMap<>();
    private final Set<TargetIdentity> placed = new HashSet<>();
    /** Kinds whose surfaces couldn't be drawn, each logged once. */
    private final Set<ResourceLocation> failed = new HashSet<>();

    private Known known(final ResourceKey<Level> dimension) {
        final Known k = levels.computeIfAbsent(dimension, d -> new Known());
        final ClientLevel now = Minecraft.getInstance().level;
        if (now != null && now.dimension().equals(dimension)) k.level = now;
        return k;
    }

    /** What is known of the level the player is in. */
    private Known known() {
        final ClientLevel level = Minecraft.getInstance().level;
        return level == null ? new Known() : known(level.dimension());
    }

    void show(final SurfaceMessages.Show s) {
        known(s.level()).surfaces.put(s.id(), new Shown(s));
    }

    void gone(final SurfaceMessages.Gone g) {
        known(g.level()).surfaces.remove(g.id());
    }

    void flew(final SurfaceMessages.Flew f) {
        known(f.level()).flights.add(f);
    }

    void unloaded(final ClientLevel level, final ChunkPos chunk) {
        final Known k = levels.get(level.dimension());
        if (k != null) k.surfaces.keySet().removeIf(id -> new ChunkPos(id.pos()).equals(chunk));
    }

    void closed(final ClientLevel level) {
        levels.remove(level.dimension());
    }

    void clear() {
        levels.clear();
    }

    Optional<SurfaceMessages.Seen> part(final SurfaceId id, final String part) {
        final Shown s = known().surfaces.get(id);
        return s == null ? Optional.empty() : s.show.parts().stream().filter(x -> x.part().key().equals(part)).findFirst();
    }

    OptionalInt revision(final SurfaceId id, final String part) {
        return part(id, part).map(s -> OptionalInt.of(s.revision())).orElse(OptionalInt.empty());
    }

    /** Whether its words show at a look alone. */
    boolean speaks(final SurfaceId id) {
        final Shown s = known().surfaces.get(id);
        return s != null && s.show.speaks();
    }

    /** Whether a surface stands in this block's place. */
    boolean stands(final BlockPos at) {
        return known().surfaces.keySet().stream().anyMatch(id -> id.pos().equals(at));
    }

    /** The part's box in the world. */
    Optional<AABB> box(final SurfaceId id, final String part) {
        return part(id, part).map(s -> s.part().box().move(known().surfaces.get(id).show.origin()));
    }

    /** Hands Heddle every scene that is new or different, and takes back those that are gone. */
    void place(final Looking looking) {
        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        final Known here = known();
        final Set<TargetIdentity> now = new HashSet<>();
        for (final Known k : levels.values()) {
            // A long way travelled at once drops chunks without an unload event, and what is removed there meanwhile is never told.
            if (k.level != null) k.surfaces.keySet().removeIf(id -> k.level.getChunkSource().getChunk(id.pos().getX() >> 4, id.pos().getZ() >> 4, ChunkStatus.FULL, false) == null);
            k.flights.removeIf(f -> level.getGameTime() > f.tick() + FLIGHT || level.getGameTime() < f.tick() - FLIGHT);
            for (final Shown s : k.surfaces.values()) if (place(k, s, looking, k == here)) now.add(s.target);
        }
        placed.removeAll(now);
        placed.forEach(t -> HeddleClientApi.scenes().remove(Helve.SCENE, t));
        placed.clear();
        placed.addAll(now);
    }

    /** Whether the surface is shown. A scene is made anew only when something about it may have changed. */
    private boolean place(final Known k, final Shown s, final Looking looking, final boolean here) {
        if (s.broken) return false;
        final boolean there = HeddleClientApi.scenes().get(Helve.SCENE, s.target).isPresent();
        final boolean busy = busy(k, s.show.id(), looking, here);
        if (there && s.scene != null && !busy && !s.busy) return true;
        s.busy = busy;
        try {
            final Scene scene = scene(k, s, looking, here);
            if (!there || !scene.equals(s.scene)) HeddleClientApi.scenes().put(Helve.SCENE, scene);
            s.scene = scene;
            return true;
        } catch (final RuntimeException e) {
            s.broken = true;
            if (failed.add(s.show.id().kind())) LOG.error("Helve: the surface {} at {} can't be shown. Said once for each kind", s.show.id().kind(), s.show.id().pos().toShortString(), e);
            return false;
        }
    }

    /** @param here whether it is in the player's own level: one elsewhere may have the same ID, and nobody looks at it */
    private static boolean busy(final Known k, final SurfaceId id, final Looking looking, final boolean here) {
        return here && (id.equals(looking.surface()) || looking.aim().filter(a -> a.to().equals(id)).isPresent()) || k.flights.stream().anyMatch(f -> f.to().equals(id));
    }

    /** Lies flat, away from its surface's middle until it is known where it points; pale when it points nowhere. The picture is a placeholder. */
    private PropLine arrow(final SurfaceMessages.Show s, final Part p, final Anchor on, final Looking looking, final boolean here) {
        final boolean looked = here && looking.at(s.id(), p.key());
        final Vec3 middle = p.box().getCenter();
        final Vec3 to = looked ? looking.aim().flatMap(a -> box(a.to(), a.part())).map(b -> b.getCenter().subtract(s.origin().add(middle))).orElse(middle) : middle;
        final float turn = (float) Math.toDegrees(Math.atan2(to.x, to.z));
        // The picture points at its upper right corner: rolled upright, laid flat, then turned.
        final PropPose pose = new PropPose(middle, new Vector3f(90, turn, 45), (float) Math.max(p.box().getXsize(), p.box().getZsize()) * 1.3F, MIDDLE);
        return PropLine.of(p.key(), new PropModel.Item(new ItemStack(Items.ARROW)), on, pose, "").withAlpha(looked && looking.aimed() && looking.aim().isEmpty() ? 0.35F : p.alpha());
    }

    private Scene scene(final Known k, final Shown shown, final Looking looking, final boolean here) {
        final SurfaceMessages.Show s = shown.show;
        final Anchor on = new Anchor.Point(s.level(), s.origin());
        // Heddle picks no free point. A face is only a place to it, so no block has to be there; a top face has the world's axes.
        final Anchor.Face face = new Anchor.Face(s.id().pos(), Direction.UP, 0.5F, 0.5F);
        final PropPose picked = new PropPose(s.origin().subtract(face.world()), new Vector3f(), 1, Vec3.ZERO);
        final List<PropLine> props = new ArrayList<>();
        final List<PickVolume> picks = new ArrayList<>();
        for (final SurfaceMessages.Seen seen : s.parts()) {
            final Part p = seen.part();
            // Use only, but for an arrow: an owner's block may want the left button for a blow.
            picks.add(new PickVolume(p.key(), face, picked, new PickShape.Box(p.box()), p.arrow() ? PickInput.click(PickButton.USE, PickButton.ATTACK) : PickInput.click(PickButton.USE)));
            final ItemStack ghost = !here ? ItemStack.EMPTY : looking.aim().filter(a -> a.to().equals(s.id()) && a.part().equals(p.key())).map(SurfaceMessages.Aim::thing)
                    .orElse(looking.at(s.id(), p.key()) ? looking.ghost() : ItemStack.EMPTY);
            if (p.arrow() && p.model().isEmpty()) {
                props.add(arrow(s, p, on, looking, here));
                continue;
            }
            if (!ghost.isEmpty()) props.add(PropLine.of(p.key(), new PropModel.Item(ghost), on, p.pose(), "").withAlpha(GHOST));
            else p.model().ifPresent(m -> {
                final PropLine line = PropLine.of(p.key(), m, on, p.pose(), "").withAlpha(p.alpha());
                props.add(k.flights.stream().filter(f -> f.to().equals(s.id()) && f.part().equals(p.key())).findFirst()
                        .map(f -> line.withMove(new PropMove(new PropPose(f.from().subtract(s.origin()), p.pose().turn(), p.pose().scale(), p.pose().pivot()), f.tick(), FLIGHT, Ease.IN_OUT_CUBIC))).orElse(line));
            });
        }
        return Scene.of(shown.target).withProps(props).withPicks(picks);
    }
}
