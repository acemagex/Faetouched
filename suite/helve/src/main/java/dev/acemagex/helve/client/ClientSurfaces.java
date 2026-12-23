package dev.acemagex.helve.client;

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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The surfaces this client was told of, and the Heddle scenes that show them. */
final class ClientSurfaces {

    private static final float GHOST = 0.5F;
    private static final int FLIGHT = 10;          // ticks a sent thing is seen flying
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);

    private final Map<SurfaceId, SurfaceMessages.Show> known = new LinkedHashMap<>();
    private final Set<TargetIdentity> placed = new HashSet<>();
    /** What is flying in now. */
    private final List<SurfaceMessages.Flew> flights = new ArrayList<>();
    private ClientLevel level;

    void show(final SurfaceMessages.Show s) {
        sameLevel();
        known.put(s.id(), s);
    }

    void gone(final SurfaceMessages.Gone g) {
        known.remove(g.id());
    }

    void flew(final SurfaceMessages.Flew f) {
        flights.add(f);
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
        flights.clear();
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
        flights.removeIf(f -> level.getGameTime() > f.tick() + FLIGHT || level.getGameTime() < f.tick() - FLIGHT);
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

    /** Lies flat, away from its surface's middle until it is known where it points; pale when it points nowhere. The picture is a placeholder. */
    private PropLine arrow(final SurfaceMessages.Show s, final Part p, final Anchor on, final Looking looking) {
        final boolean looked = looking.at(s.id(), p.key());
        final Vec3 middle = p.box().getCenter();
        final Vec3 to = looked ? looking.aim().flatMap(a -> box(a.to(), a.part())).map(b -> b.getCenter().subtract(s.origin().add(middle))).orElse(middle) : middle;
        final float turn = (float) Math.toDegrees(Math.atan2(to.x, to.z));
        // The picture points at its upper right corner: rolled upright, laid flat, then turned.
        final PropPose pose = new PropPose(middle, new Vector3f(90, turn, 45), (float) Math.max(p.box().getXsize(), p.box().getZsize()) * 1.3F, MIDDLE);
        return PropLine.of(p.key(), new PropModel.Item(new ItemStack(Items.ARROW)), on, pose, "").withAlpha(looked && looking.aimed() && looking.aim().isEmpty() ? 0.35F : p.alpha());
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
            // Use only, but for an arrow: an owner's block may want the left button for a blow.
            picks.add(new PickVolume(p.key(), face, picked, new PickShape.Box(p.box()), p.arrow() ? PickInput.click(PickButton.USE, PickButton.ATTACK) : PickInput.click(PickButton.USE)));
            final ItemStack ghost = looking.aim().filter(a -> a.to().equals(s.id()) && a.part().equals(p.key())).map(SurfaceMessages.Aim::thing)
                    .orElse(looking.at(s.id(), p.key()) ? looking.ghost() : ItemStack.EMPTY);
            if (p.arrow() && p.model().isEmpty()) {
                props.add(arrow(s, p, on, looking));
                continue;
            }
            if (!ghost.isEmpty()) props.add(PropLine.of(p.key(), new PropModel.Item(ghost), on, p.pose(), "").withAlpha(GHOST));
            else p.model().ifPresent(m -> {
                final PropLine line = PropLine.of(p.key(), m, on, p.pose(), "").withAlpha(p.alpha());
                props.add(flights.stream().filter(f -> f.to().equals(s.id()) && f.part().equals(p.key())).findFirst()
                        .map(f -> line.withMove(new PropMove(new PropPose(f.from().subtract(s.origin()), p.pose().turn(), p.pose().scale(), p.pose().pivot()), f.tick(), FLIGHT, Ease.IN_OUT_CUBIC))).orElse(line));
            });
        }
        return Scene.of(TargetIdentity.of(s.id().kind(), level.dimension(), new TargetId.AtBlock(s.id().pos()))).withProps(props).withPicks(picks);
    }
}
