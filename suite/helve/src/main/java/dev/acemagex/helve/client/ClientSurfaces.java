package dev.acemagex.helve.client;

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
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The surfaces this client was told of, and the Heddle scenes that show them. */
final class ClientSurfaces {

    private static final float GHOST = 0.5F;

    private final Map<SurfaceId, SurfaceMessages.Show> known = new LinkedHashMap<>();
    private final Set<TargetIdentity> placed = new HashSet<>();
    private ClientLevel level;

    void show(final SurfaceMessages.Show s) {
        sameLevel();
        known.put(s.id(), s);
    }

    void gone(final SurfaceMessages.Gone g) {
        known.remove(g.id());
    }

    void unloaded(final ChunkPos chunk) {
        known.keySet().removeIf(id -> new ChunkPos(id.pos()).equals(chunk));
    }

    /** Surfaces belong to one level: in another, all are forgotten. Heddle drops their scenes itself. */
    private void sameLevel() {
        final ClientLevel now = Minecraft.getInstance().level;
        if (now == level) return;
        level = now;
        known.clear();
        placed.clear();
    }

    Optional<SurfaceMessages.Seen> part(final SurfaceId id, final String part) {
        final SurfaceMessages.Show s = known.get(id);
        return s == null ? Optional.empty() : s.parts().stream().filter(x -> x.part().key().equals(part)).findFirst();
    }

    OptionalInt revision(final SurfaceId id, final String part) {
        return part(id, part).map(s -> OptionalInt.of(s.revision())).orElse(OptionalInt.empty());
    }

    /** The part's box in the world. */
    Optional<AABB> box(final SurfaceId id, final String part) {
        return part(id, part).map(s -> s.part().box().move(known.get(id).origin()));
    }

    /** Hands Heddle every scene that is new or different, and takes back those that are gone. */
    void place(final Looking looking) {
        sameLevel();
        if (level == null) return;
        final Set<TargetIdentity> now = new HashSet<>();
        for (final SurfaceMessages.Show s : known.values()) {
            final Scene scene = scene(s, looking);
            now.add(scene.target());
            if (HeddleClientApi.scenes().get(Helve.SCENE, scene.target()).map(h -> !h.scene().equals(scene)).orElse(true)) HeddleClientApi.scenes().put(Helve.SCENE, scene);
        }
        placed.removeAll(now);
        placed.forEach(t -> HeddleClientApi.scenes().remove(Helve.SCENE, t));
        placed.clear();
        placed.addAll(now);
    }

    private Scene scene(final SurfaceMessages.Show s, final Looking looking) {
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
        return Scene.of(TargetIdentity.of(s.id().kind(), level.dimension(), new TargetId.AtBlock(s.id().pos()))).withProps(props).withPicks(picks);
    }
}
