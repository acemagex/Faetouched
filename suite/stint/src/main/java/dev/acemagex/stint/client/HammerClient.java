package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientProps;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.step.HammerPicks;
import dev.acemagex.stint.step.HammerStep;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;

/**
 * {@code stint:hammer}'s client half (0.8.0, docs/api-sketch-0.8.md, section 4): for the holder, a volume to strike (the
 * attack button) on each prop not yet home, while the hammer step is open or while the open step is one that a later
 * step's act ends ({@link #ENDED_BY} in its shown data, written by the engine). It draws only the cracks of a strained wedge (0.15.0): the
 * props are {@link PropScene}'s. Worked out from each record as it arrives, since the hammer step shows nothing before it begins.
 * Client only.
 */
public final class HammerClient implements SceneListener {

    /** The key the engine writes into an open step's shown data: the later step whose act ends it. */
    public static final String ENDED_BY = dev.acemagex.stint.run.Engine.ENDED_BY;
    /**
     * The volume round a prop, in its face's frame (a face is 0 to 1 across, its normal up): close round the spike and no
     * wider, since it lies before the web it stands on, and a stroke pressed on it would begin nothing (Heddle's picker
     * takes the nearest volume, whichever button it is for).
     */
    private static final AABB BOX = new AABB(0.4, 0, 0.4, 0.6, 0.42, 0.6);

    private HammerClient() {
    }

    public static final HammerClient INSTANCE = new HammerClient();

    /** A record arrived, or its holders changed: its volumes as they should be now. */
    void update(final ClientRecord r) {
        final Minecraft mc = Minecraft.getInstance();
        final boolean mine = mc.player != null && r.holders().contains(mc.player.getUUID());
        final List<PickVolume> volumes = mine ? volumes(r) : List.of();
        final List<Drawing> strains = strains(r);
        if (volumes.isEmpty() && strains.isEmpty()) {
            remove(r.identity());
            return;
        }
        HeddleClientApi.scenes().put(HammerPicks.SCENE, Scene.of(r.identity()).withPicks(volumes).withDrawings(strains));
    }

    void remove(final TargetIdentity identity) {
        HeddleClientApi.scenes().remove(HammerPicks.SCENE, identity);
    }

    /** 0.15.0: a short crack under each wedge the rock strained at, the same on every client. */
    static List<Drawing> strains(final ClientRecord r) {
        final List<Drawing> out = new ArrayList<>();
        for (final ClientStep h : r.steps()) {
            if (!h.type().equals(HammerStep.ID) || h.shown().isEmpty()) continue;
            final net.minecraft.nbt.ListTag strained = h.shown().get().getList("strained", net.minecraft.nbt.Tag.TAG_STRING);
            final String props = h.shown().get().getString("props");
            for (final ClientStep s : r.steps()) {
                if (!s.id().equals(props)) continue;
                for (final PropLine l : ClientProps.of(s)) {
                    if (out.size() < Scene.MAX_DRAWINGS && strained.contains(net.minecraft.nbt.StringTag.valueOf(l.key()))) {
                        out.add(new Drawing.Decal("strain." + l.key(), l.at(), STRAIN_TEXTURE, 0.7F, 0, 0xFFFFFFFF, Layer.MARK, Blend.DARKEN));
                    }
                }
            }
        }
        return out;
    }

    static final net.minecraft.resources.ResourceLocation STRAIN_TEXTURE = net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/block/destroy_stage_4.png");

    /** A volume for each prop a blow may strike now. */
    static List<PickVolume> volumes(final ClientRecord r) {
        final Optional<ClientStep> hammer = r.steps().stream().filter(s -> s.type().equals(HammerStep.ID) && s.state() == StepState.PENDING).findFirst();
        if (hammer.isEmpty()) return List.of();
        final Optional<String> props = hammer.get().shown().map(t -> t.getString("props"));
        if (props.isEmpty() && !endedBy(r, hammer.get().id())) return List.of();
        final List<PickVolume> out = new ArrayList<>();
        // 0.15.0: a wedge may be tapped too, home ones included, for how they ring
        final boolean wedge = hammer.get().shown().map(t -> t.getBoolean("wedge")).orElse(false);
        final PickInput input = wedge ? PickInput.click(PickButton.ATTACK, PickButton.USE) : PickInput.click(PickButton.ATTACK);
        for (final ClientStep s : r.steps()) {
            // before the hammer step begins it names no props' step yet: every prop offers itself, and the server's step says no to others
            if (props.isPresent() && !s.id().equals(props.get())) continue;
            for (final PropLine l : ClientProps.of(s)) {
                if (l.state().equals(HammerStep.HOME) && !wedge || out.size() >= Scene.MAX_PICKS) continue;
                if (out.stream().anyMatch(v -> v.key().equals(l.key()))) continue;
                struck(l, input).ifPresent(out::add);
            }
        }
        return out;
    }

    /**
     * Where a blow takes a prop: close round where it stands on its face; 0.23.0: one with a shape of its own on that, posed as
     * the prop is, as Heddle has a prop's shape (a wedge in a trunk's bark, off its block's face). None for a prop of another
     * mod's at a free point, which Heddle picks nothing on.
     */
    static Optional<PickVolume> struck(final PropLine l, final PickInput input) {
        if (l.at() instanceof Anchor.Point) return Optional.empty();
        return Optional.of(l.pick().map(own -> new PickVolume(l.key(), l.at(), l.pose(), own.shape(), input))
                .orElseGet(() -> new PickVolume(l.key(), l.at(), PropPose.DEFAULT, new PickShape.Box(BOX), input)));
    }

    /** Whether an open, begun step of the record is one an act on {@code step} ends. */
    static boolean endedBy(final ClientRecord r, final String step) {
        return r.steps().stream().anyMatch(s -> s.state() == StepState.PENDING && s.shown().map(t -> t.getString(ENDED_BY).equals(step)).orElse(false));
    }
}
