package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.client.ClientHover;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.HoverPhase;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientProps;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import dev.acemagex.stint.step.SetProps;
import dev.acemagex.stint.step.SetPropsPicks;
import dev.acemagex.stint.step.VeinFaces;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * {@code set_props}' client half (docs/api-sketch-0.2.md, section 5.1): while this client's player holds a record
 * whose {@code set_props} step is open, a Heddle scene under {@code stint:set_props} with a click volume (the use
 * button) on each exposed face of the members nearest the player, at most a scene's 64, chosen again when the player
 * has moved a block; and a ghost of the next prop at the cell aimed at, dimmer where the server would refuse it for
 * spacing. The click goes to the server as Heddle's pick report ({@link SetPropsPicks}); the server's word is final.
 * Client only.
 */
public final class SetPropsClient implements StepClient<SetProps.Place>, SceneListener {

    public static final SetPropsClient INSTANCE = new SetPropsClient();
    static final float GHOST = 0.45F;
    static final float GHOST_REFUSED = 0.15F;

    /** What the client knows of an open set_props step on a record its player holds. */
    private static final class Open {
        ClientRecord record;
        ClientStep step;
        Vec3 builtAt;
        Optional<Anchor.Face> ghost = Optional.empty();
        List<PickVolume> volumes = List.of();
        boolean mine;
    }

    private final Map<String, Open> open = new HashMap<>();

    private SetPropsClient() {
    }

    @Override
    public void shown(final ClientStepQuery q) {
        final String key = q.record().identity().asKey();
        if (q.step().state() != StepState.PENDING || q.step().shown().isEmpty()) {
            forgotten(q);
            return;
        }
        // 0.3.0: every client draws what is asked (the ideal places), the holder alone gets the picks and the ghost
        final Minecraft mc = Minecraft.getInstance();
        final boolean mine = mc.player != null && q.record().holders().contains(mc.player.getUUID());
        final Open o = open.computeIfAbsent(key, k -> new Open());
        o.record = q.record();
        o.step = q.step();
        o.mine = mine;
        o.builtAt = null;
        put(o);
    }

    @Override
    public void forgotten(final ClientStepQuery q) {
        // 0.18.0: told of every step of the record: one that is not the step drawn here ends nothing
        final Open o = open.get(q.record().identity().asKey());
        if (o == null || !o.step.id().equals(q.step().id())) return;
        open.remove(q.record().identity().asKey());
        HeddleClientApi.scenes().remove(SetPropsPicks.SCENE, q.record().identity());
    }

    /** Each client tick: the volumes chosen again once the player has moved a block. */
    public void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        for (final Open o : open.values()) {
            if (o.mine && (o.builtAt == null || o.builtAt.distanceToSqr(mc.player.getEyePosition()) >= 1)) put(o);
        }
    }

    public void clear() {
        for (final Open o : open.values()) HeddleClientApi.scenes().remove(SetPropsPicks.SCENE, o.record.identity());
        open.clear();
    }

    private void put(final Open o) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        final Vec3 eye = mc.player.getEyePosition();
        // 0.15.0: with sounding, the attack button taps the rock
        final PickInput input = o.step.shown().map(t -> t.getBoolean("sounding")).orElse(false) ? PickInput.click(PickButton.ATTACK, PickButton.USE) : PickInput.click(PickButton.USE);
        final List<PickVolume> volumes = o.mine ? volumes(o.record.members(), mc.level, eye, input) : List.of();
        o.volumes = volumes;
        o.builtAt = eye;
        Scene scene = Scene.of(o.record.identity()).withPicks(volumes).withDrawings(ideals(o));
        final Optional<PropLine> ghost = o.mine ? o.ghost.flatMap(at -> ghost(o, at)) : Optional.empty();
        if (ghost.isPresent()) scene = scene.withProps(List.of(ghost.get()));
        HeddleClientApi.scenes().put(SetPropsPicks.SCENE, scene);
    }

    /** A volume on each open face of the members, nearest the eye first, at most a scene's count. */
    static List<PickVolume> volumes(final List<BlockPos> members, final net.minecraft.world.level.Level level, final Vec3 eye, final PickInput input) {
        final List<VeinFaces.FaceRef> faces = new ArrayList<>(VeinFaces.exposed(members, VeinFaces.full(level)));
        faces.sort(Comparator.comparingDouble(f -> new Anchor.Face(f.pos(), f.face(), 0.5F, 0.5F).world().distanceToSqr(eye)));
        final List<PickVolume> out = new ArrayList<>();
        for (final VeinFaces.FaceRef f : faces) {
            if (out.size() >= Scene.MAX_PICKS) break;
            out.add(new PickVolume(SetPropsPicks.key(f.member(), f.face()), new Anchor.Face(f.pos(), f.face(), 0.5F, 0.5F), PropPose.DEFAULT,
                    new PickShape.Box(new AABB(0, 0, 0, 1, 1 / 64.0, 1)), input));
        }
        return out;
    }

    /** The ideal places not yet taken (0.3.0, with accuracy scoring), a faint mark each, the same on every client. */
    static List<dev.acemagex.heddle.api.Drawing> ideals(final Open o) {
        final List<dev.acemagex.heddle.api.Drawing> out = new ArrayList<>();
        final CompoundTag shown = o.step.shown().orElse(new CompoundTag());
        if (!shown.contains("ideals", Tag.TAG_LIST)) return out;
        int i = 0;
        for (final Tag t : shown.getList("ideals", Tag.TAG_COMPOUND)) {
            final Optional<Anchor> a = Anchor.CODEC.parse(NbtOps.INSTANCE, t).result();
            if (a.isPresent() && out.size() < Scene.MAX_DRAWINGS) {
                out.add(new dev.acemagex.heddle.api.Drawing.Decal("ideal." + i, a.get(), IDEAL_TEXTURE, 0.3F, 45, IDEAL, dev.acemagex.heddle.api.Layer.MARK));
            }
            i++;
        }
        return out;
    }

    static final net.minecraft.resources.ResourceLocation IDEAL_TEXTURE = net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");
    static final int IDEAL = 0x6040C0FF;

    /** The ghost of the next prop at a cell, dimmer when it would be too close to one already set. */
    private static Optional<PropLine> ghost(final Open o, final Anchor.Face at) {
        final CompoundTag shown = o.step.shown().orElse(new CompoundTag());
        if (shown.getInt("set") >= shown.getInt("count")) return Optional.empty();
        final var level = Minecraft.getInstance().level;
        final RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, level.registryAccess());
        final Optional<PropModel> model = PropModel.CODEC.parse(ops, shown.get("prop")).result();
        if (model.isEmpty()) return Optional.empty();
        final PropPose pose = PropPose.CODEC.parse(ops, shown.get("pose")).result().orElse(PropPose.DEFAULT);
        final double spacing = shown.getDouble("min_spacing");
        boolean tooClose = false;
        for (final PropLine l : ClientProps.of(o.step)) {
            if (l.at() instanceof Anchor.Face f && f.world().distanceTo(at.world()) < spacing - 1e-6) tooClose = true;
        }
        return Optional.of(PropLine.of("ghost", model.get(), at, pose, "ghost").withAlpha(tooClose ? GHOST_REFUSED : GHOST));
    }

    // ---- hovering: the ghost follows the cell aimed at -------------------------------------------------------------

    @Override
    public void hover(final ClientHover hover) {
        final Open o = open.get(hover.target().asKey());
        if (o == null) return;
        Optional<Anchor.Face> cell = Optional.empty();
        if (hover.phase() != HoverPhase.LEAVE && hover.sample().isPresent() && hover.sample().get().at().isPresent()
                && hover.sample().get().at().get() instanceof Anchor.Face f) {
            final int grid = Math.max(1, o.step.shown().map(t -> t.getInt("grid")).orElse(2));
            final int[] c = VeinFaces.cellOf(f.u(), f.v(), grid);
            cell = Optional.of(VeinFaces.cell(f.pos(), f.face(), grid, c[0], c[1]));
        }
        if (cell.equals(o.ghost)) return;
        o.ghost = cell;
        put(o);
    }

}
