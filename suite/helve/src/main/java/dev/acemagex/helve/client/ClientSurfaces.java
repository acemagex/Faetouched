package dev.acemagex.helve.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.slf4j.Logger;

/** The surfaces this client was told of, and the Heddle scenes that show them. */
final class ClientSurfaces {

    private static final Logger LOG = LogUtils.getLogger();
    private static final float GHOST = 0.5F;

    /** A surface, and the scene last made of it. */
    private static final class Shown {
        private final SurfaceMessages.Show show;
        private final TargetIdentity target;
        private Scene scene;
        /** Something about it depended on the player, so the next tick must look again. */
        private boolean busy = true;
        private boolean broken;

        Shown(final SurfaceMessages.Show show, final ClientLevel level) {
            this.show = show;
            this.target = TargetIdentity.of(show.id().kind(), level.dimension(), new TargetId.AtBlock(show.id().pos()));
        }
    }

    /** What is known of one level. */
    private static final class Known {
        private final Map<SurfaceId, Shown> surfaces = new LinkedHashMap<>();
        private final Set<TargetIdentity> placed = new HashSet<>();
    }

    /** By the level itself: another dimension, or another world, is another level. A mod that shows two dimensions keeps two. */
    private final Map<ClientLevel, Known> levels = new WeakHashMap<>();
    /** Kinds whose surfaces couldn't be drawn, each logged once. */
    private final Set<ResourceLocation> failed = new HashSet<>();

    /** The level a message is about is the client's own while the message is handled. */
    private Known known() {
        final ClientLevel level = Minecraft.getInstance().level;
        return level == null ? new Known() : levels.computeIfAbsent(level, l -> new Known());
    }

    void show(final SurfaceMessages.Show s) {
        final ClientLevel level = Minecraft.getInstance().level;
        if (level != null) known().surfaces.put(s.id(), new Shown(s, level));
    }

    void gone(final SurfaceMessages.Gone g) {
        known().surfaces.remove(g.id());
    }

    void unloaded(final ClientLevel level, final ChunkPos chunk) {
        final Known k = levels.get(level);
        if (k != null) k.surfaces.keySet().removeIf(id -> new ChunkPos(id.pos()).equals(chunk));
    }

    Optional<SurfaceMessages.Seen> part(final SurfaceId id, final String part) {
        final Shown s = known().surfaces.get(id);
        return s == null ? Optional.empty() : s.show.parts().stream().filter(x -> x.part().key().equals(part)).findFirst();
    }

    OptionalInt revision(final SurfaceId id, final String part) {
        return part(id, part).map(s -> OptionalInt.of(s.revision())).orElse(OptionalInt.empty());
    }

    /** The part's box in the world. */
    Optional<AABB> box(final SurfaceId id, final String part) {
        return part(id, part).map(s -> s.part().box().move(known().surfaces.get(id).show.origin()));
    }

    /** Hands Heddle every scene that is new or different, and takes back those that are gone. */
    void place(final Looking looking) {
        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        final Known k = known();
        // A long way travelled at once drops chunks without an unload event, and what is removed there meanwhile is never told.
        k.surfaces.keySet().removeIf(id -> level.getChunkSource().getChunk(id.pos().getX() >> 4, id.pos().getZ() >> 4, ChunkStatus.FULL, false) == null);
        final Set<TargetIdentity> now = new HashSet<>();
        for (final Shown s : k.surfaces.values()) if (place(level, k, s, looking)) now.add(s.target);
        k.placed.removeAll(now);
        k.placed.forEach(t -> HeddleClientApi.scenes().remove(Helve.SCENE, t));
        k.placed.clear();
        k.placed.addAll(now);
    }

    /** Whether the surface is shown. A scene is made anew only when something about it may have changed. */
    private boolean place(final ClientLevel level, final Known k, final Shown s, final Looking looking) {
        if (s.broken) return false;
        final boolean there = HeddleClientApi.scenes().get(Helve.SCENE, s.target).isPresent();
        final boolean busy = busy(k, s.show.id(), looking);
        if (there && s.scene != null && !busy && !s.busy) return true;
        s.busy = busy;
        try {
            final Scene scene = scene(level, k, s, looking);
            if (!there || !scene.equals(s.scene)) HeddleClientApi.scenes().put(Helve.SCENE, scene);
            s.scene = scene;
            return true;
        } catch (final RuntimeException e) {
            s.broken = true;
            if (failed.add(s.show.id().kind())) LOG.error("Helve: the surface {} at {} can't be shown. Said once for each kind", s.show.id().kind(), s.show.id().pos().toShortString(), e);
            return false;
        }
    }

    private static boolean busy(final Known k, final SurfaceId id, final Looking looking) {
        return id.equals(looking.surface());
    }

    private Scene scene(final ClientLevel level, final Known k, final Shown shown, final Looking looking) {
        final SurfaceMessages.Show s = shown.show;
        final Anchor on = new Anchor.Point(level.dimension(), s.origin());
        // Heddle picks no free point. A face is only a place to it, so no block has to be there; a top face has the world's axes.
        final Anchor.Face face = new Anchor.Face(s.id().pos(), Direction.UP, 0.5F, 0.5F);
        final PropPose picked = new PropPose(s.origin().subtract(face.world()), new Vector3f(), 1, Vec3.ZERO);
        final List<PropLine> props = new ArrayList<>();
        final List<PickVolume> picks = new ArrayList<>();
        for (final SurfaceMessages.Seen seen : s.parts()) {
            final Part p = seen.part();
            // Use only: an owner's block may want the left button for a blow.
            picks.add(new PickVolume(p.key(), face, picked, new PickShape.Box(p.box()), PickInput.click(PickButton.USE)));
            final ItemStack ghost = looking.at(s.id(), p.key()) ? looking.ghost() : ItemStack.EMPTY;
            if (!ghost.isEmpty()) props.add(PropLine.of(p.key(), new PropModel.Item(ghost), on, p.pose(), "").withAlpha(GHOST));
            else p.model().ifPresent(m -> props.add(PropLine.of(p.key(), m, on, p.pose(), "").withAlpha(p.alpha())));
        }
        return Scene.of(shown.target).withProps(props).withPicks(picks);
    }
}
