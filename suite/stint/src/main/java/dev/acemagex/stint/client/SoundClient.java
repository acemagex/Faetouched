package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.client.ClientHover;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.HoverPhase;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import dev.acemagex.stint.step.SetProps;
import dev.acemagex.stint.step.SoundPicks;
import dev.acemagex.stint.step.VeinFaces;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * {@code stint:sound}'s client half (0.17.0): for the holder alone, a volume to click on each open face near them, and a
 * faint square on the cell aimed at, where a tap is judged and a blow would fall. It knows nothing of the flaw. Client only.
 */
public final class SoundClient implements StepClient<SetProps.Place>, SceneListener {

    public static final SoundClient INSTANCE = new SoundClient();
    private static final int AIM = 0x50FFFFFF;

    private static final class Open {
        ClientRecord record;
        ClientStep step;
        Vec3 builtAt;
        Optional<Anchor.Face> aim = Optional.empty();
    }

    private final Map<String, Open> open = new HashMap<>();

    private SoundClient() {
    }

    @Override
    public void shown(final ClientStepQuery q) {
        if (q.step().state() != StepState.PENDING || q.step().shown().isEmpty()) {
            forgotten(q);
            return;
        }
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !q.record().holders().contains(mc.player.getUUID())) {
            forgotten(q);
            return;
        }
        final Open o = open.computeIfAbsent(q.record().identity().asKey(), k -> new Open());
        o.record = q.record();
        o.step = q.step();
        put(o);
    }

    @Override
    public void forgotten(final ClientStepQuery q) {
        // told of every step of the record: one that is not the step drawn here ends nothing
        final Open o = open.get(q.record().identity().asKey());
        if (o == null || !o.step.id().equals(q.step().id())) return;
        open.remove(q.record().identity().asKey());
        HeddleClientApi.scenes().remove(SoundPicks.SCENE, q.record().identity());
    }

    /** Each client tick: the volumes chosen again once the player has moved a block. */
    public void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        for (final Open o : open.values()) if (o.builtAt == null || o.builtAt.distanceToSqr(mc.player.getEyePosition()) >= 1) put(o);
    }

    public void clear() {
        for (final Open o : open.values()) HeddleClientApi.scenes().remove(SoundPicks.SCENE, o.record.identity());
        open.clear();
    }

    private static int grid(final Open o) {
        return Math.max(1, o.step.shown().map(t -> t.getInt("grid")).orElse(1));
    }

    private static void put(final Open o) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        o.builtAt = mc.player.getEyePosition();
        final List<Drawing> aim = o.aim.<List<Drawing>>map(at -> List.of(new Drawing.Decal("aim", at, SetPropsClient.IDEAL_TEXTURE, 0.9F / grid(o), 0, AIM, Layer.MARK))).orElse(List.of());
        HeddleClientApi.scenes().put(SoundPicks.SCENE, Scene.of(o.record.identity())
                .withPicks(SetPropsClient.volumes(o.record.members(), mc.level, o.builtAt, PickInput.click(PickButton.ATTACK, PickButton.USE))).withDrawings(aim));
    }

    @Override
    public void hover(final ClientHover hover) {
        final Open o = open.get(hover.target().asKey());
        if (o == null) return;
        Optional<Anchor.Face> cell = Optional.empty();
        if (hover.phase() != HoverPhase.LEAVE && hover.sample().isPresent() && hover.sample().get().at().isPresent()
                && hover.sample().get().at().get() instanceof Anchor.Face f) {
            final int[] c = VeinFaces.cellOf(f.u(), f.v(), grid(o));
            cell = Optional.of(VeinFaces.cell(f.pos(), f.face(), grid(o), c[0], c[1]));
        }
        if (cell.equals(o.aim)) return;
        o.aim = cell;
        put(o);
    }
}
