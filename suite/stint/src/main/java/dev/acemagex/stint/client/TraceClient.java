package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickMode;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.Scene;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.BlockFace;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.FaceOutline;
import dev.acemagex.heddle.api.client.FaceOutlineHandle;
import dev.acemagex.heddle.api.client.OutlineWidth;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.TraceSurface;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.step.SurfaceGrid;
import dev.acemagex.stint.step.TracePicks;
import dev.acemagex.stint.step.TraceStep;
import dev.acemagex.stint.step.TraceStroke;
import dev.acemagex.stint.step.Tracing;
import dev.acemagex.stint.step.WebDrawing;
import dev.acemagex.stint.work.HalfWorked;
import dev.acemagex.stint.work.Workpiece;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * {@code stint:trace}'s client half (docs/carving-and-tracing.md). While a record's trace step is open, every client
 * watching it draws the paths as ribbons in the guide's colour, the stretches traced so far marked in the stroke's colour;
 * the holder alone picks, with the use button held: on a carved workpiece a cells volume over its grid, elsewhere one
 * volume of every block face a path lies on (since 0.8.0 Heddle's face set, up to 512; a face under rock is in it and
 * cannot be picked until it is dug open), and the stroke drawn as a ribbon that grows with each sample until the button is let go. Where it is seen from is
 * {@link TraceView}: the world, in 0.7.0; the station's turned and zoomed view joins there (5.5, the seam). Client only.
 *
 * <p>0.7.3 (B-194): the stroke is only ever stamped onto the scene, never put with it ({@link TraceStroke}), so a record
 * update arriving mid-stroke no longer makes the next stamp refused; Heddle stops a scene's ID for the session when its
 * listener throws, so this half catches its own faults, logs them and puts its scene again. On a wall the holder also
 * sees an outline round the block faces the paths lie on, in the guide's colour, depth tested (the author's request).
 */
public final class TraceClient implements StepClient<TraceStep.Act>, SceneListener {

    public static final TraceClient INSTANCE = new TraceClient();
    public static final ResourceLocation SCENE = TraceStep.ID;
    private static final PickInput HOLD_USE = new PickInput(Set.of(PickButton.USE), PickMode.HOLD);
    private static final Logger LOG = LogUtils.getLogger();
    /** The volume holding every block face the paths lie on (0.8.0). */
    private static final String FACES = "faces";

    /**
     * Where a trace is seen from and how input reaches its paths (the seam for the station's view, docs/carving-and-tracing.md).
     * 0.7.0 has one: the player's own eye and crosshair, in the world. A station's view (quarter turns, a zoom) is a
     * second value here once the third trial's verdict is in, named by the step's data; nothing else in tracing changes.
     */
    public enum TraceView { WORLD }

    private static final class Open {
        ClientRecord record;
        /** 0.11.0: the step drawn: another trace step of the sequence, not open, leaves it alone. */
        String step;
        List<List<Vec3>> paths = List.of();
        List<byte[]> faces = List.of();
        long[] covered = new long[0];
        double tolerance;
        int guide;
        int stroke;
        float width;
        boolean mine;
        /** 0.16.0: whether its first stroke is the only one. */
        boolean one;
        Vec3 builtAt;
        /** 0.14.0: whether the player's click would have lifted a piece when this was put, so its picks were left out. */
        boolean lifting;
        /** The held stroke and its ribbon (0.7.3: stamped, never put with the scene). */
        final TraceStroke drawn = new TraceStroke();
        TraceView view = TraceView.WORLD;
        List<PickVolume> volumes = List.of();
        /** 0.8.0: whether the faces to trace are outlined (not on a vein, which its own outline shows). */
        boolean outlined = true;
        /** 0.23.0: the source's own surface, in place of the faces. */
        Optional<TraceSurface> surface = Optional.empty();
        /** 0.7.3: the outline round the faces the paths lie on (a wall; none on a workpiece), shown to the holder. */
        FaceOutlineHandle area;
    }

    private final Map<String, Open> open = new HashMap<>();

    private TraceClient() {
    }

    @Override
    public void shown(final ClientStepQuery q) {
        final String key = q.record().identity().asKey();
        final ClientStep step = q.step();
        if (step.state() != StepState.PENDING || step.shown().isEmpty() || !step.shown().get().contains("paths", Tag.TAG_LIST)) {
            final Open held = open.get(key);
            if (held != null && held.step.equals(step.id())) close(key);
            return;
        }
        final Minecraft mc = Minecraft.getInstance();
        final CompoundTag t = step.shown().get();
        final Open o = open.computeIfAbsent(key, k -> new Open());
        o.record = q.record();
        o.step = step.id();
        o.mine = mc.player != null && q.record().holders().contains(mc.player.getUUID());
        final Vec3 origin = new Vec3(t.getDouble("ox"), t.getDouble("oy"), t.getDouble("oz"));
        final List<List<Vec3>> paths = new ArrayList<>();
        final List<byte[]> faces = new ArrayList<>();
        for (final Tag pt : t.getList("paths", Tag.TAG_COMPOUND)) {
            final CompoundTag c = (CompoundTag) pt;
            paths.add(TraceStep.unpack(c.getByteArray("q"), origin));
            faces.add(c.getByteArray("f"));
        }
        o.paths = paths;
        o.faces = faces;
        o.covered = t.getLongArray("covered");
        o.tolerance = t.getDouble("tolerance");
        o.one = t.getBoolean("one");
        final CompoundTag look = t.getCompound("look");
        o.guide = look.getInt("guide");
        o.stroke = look.getInt("stroke");
        o.width = look.contains("width") ? look.getFloat("width") : 0.04F;
        o.surface = t.contains("surface") ? TraceSurface.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, t.get("surface")).result() : Optional.empty();
        o.outlined = o.surface.isEmpty() && (!look.contains("area") || look.getBoolean("area"));
        o.builtAt = null;
        put(o);
    }

    @Override
    public void forgotten(final ClientStepQuery q) {
        close(q.record().identity().asKey());
    }

    private void close(final String key) {
        final Open o = open.remove(key);
        if (o == null) return;
        HeddleClientApi.scenes().remove(SCENE, o.record.identity());
        if (o.area != null) o.area.remove();
    }

    public void clear() {
        for (final String k : List.copyOf(open.keySet())) close(k);
    }

    /** Each client tick: the holder's face volumes chosen again once the player has moved a block. */
    public void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        for (final Open o : open.values()) {
            if (o.mine && !o.drawn.holding() && (o.builtAt == null || o.lifting != HalfWorked.lifting(mc.player) || o.builtAt.distanceToSqr(mc.player.getEyePosition()) >= 1)) put(o);
        }
    }

    private void put(final Open o) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        final List<Drawing> drawings = new ArrayList<>();
        final Tracing.Layout layout = Tracing.layout(o.paths, o.tolerance);
        final BitSet covered = BitSet.valueOf(o.covered);
        for (int p = 0; p < o.paths.size(); p++) {
            final List<RibbonPoint> pts = points(o.paths.get(p), o.faces.get(p));
            drawings.add(new Drawing.Ribbon("path." + p, pts, o.width, o.guide, marks(layout, covered, p, o.stroke), Layer.RIBBON));
        }
        if (o.mine && (!o.drawn.holding() || o.volumes.isEmpty())) {
            o.lifting = HalfWorked.lifting(mc.player);
            o.volumes = (o.one || onTable(o)) && o.lifting ? List.of() : o.surface.isPresent() ? List.of(SurfaceGrid.volume(o.surface.get(), HOLD_USE)) : volumes(o.record, o.paths, HOLD_USE);
        }
        o.drawn.put(canvas(o), drawings, o.width * 0.75F, o.stroke);
        o.builtAt = mc.player.getEyePosition();
        outline(o);
    }

    /** 0.31.0: whether what is traced lies on a tracing table: the click that lifts it begins no stroke. */
    private static boolean onTable(final Open o) {
        final List<BlockPos> members = o.record.members();
        return members.size() == 1 && Minecraft.getInstance().level.getBlockEntity(members.get(0)) instanceof dev.acemagex.stint.table.TracingTableEntity;
    }

    /** Whether this player is drawing a stroke now, anywhere. */
    boolean stroking() {
        return open.values().stream().anyMatch(o -> o.mine && o.drawn.holding());
    }

    /** The scene {@code stint:trace} on this record, as the stroke's canvas: the holder's volumes go with each put. */
    private static TraceStroke.Canvas canvas(final Open o) {
        return new TraceStroke.Canvas() {
            @Override
            public void put(final List<Drawing> drawings) {
                Scene scene = Scene.of(o.record.identity()).withDrawings(drawings);
                if (o.mine) scene = scene.withPicks(o.volumes);
                HeddleClientApi.scenes().put(SCENE, scene);
            }

            @Override
            public void stamp(final Drawing drawing) {
                HeddleClientApi.scenes().get(SCENE, o.record.identity()).ifPresent(h -> h.putDrawing(drawing));
            }

            @Override
            public void remove(final String key) {
                HeddleClientApi.scenes().get(SCENE, o.record.identity()).ifPresent(h -> h.removeDrawing(key));
            }
        };
    }

    /**
     * The holder's outline round the area to trace (0.7.3, the author's request): on a wall, the border of the block faces
     * the paths lie on, in the guide's colour, depth tested; none on a carved workpiece, where the only block face is the
     * workpiece's side, mostly carved away, and the path's ribbon lies on the staff itself.
     */
    private static void outline(final Open o) {
        final Minecraft mc = Minecraft.getInstance();
        if (!o.mine || !o.outlined || workpiece(o)) {
            if (o.area != null) o.area.remove();
            o.area = null;
            return;
        }
        final Set<BlockFace> faces = new LinkedHashSet<>();
        for (final Face f : pathFaces(o.record, o.paths)) {
            if (faces.size() >= FaceOutline.MAX_FACES) break;
            faces.add(new BlockFace(f.pos(), f.face()));
        }
        if (o.area != null && o.area.shown()) {
            if (!o.area.outline().faces().equals(faces)) o.area.faces(faces);
            return;
        }
        if (faces.isEmpty() || mc.level == null) return;
        // the guide's colour made opaque: the ribbon's own is see-through (0x90 alpha), and thin lines want all of it
        o.area = HeddleClientApi.outlines().showFaces(new FaceOutline(faces, o.guide | 0xFF000000, OutlineWidth.MEDIUM, false, false));
    }

    /** Whether the record's target is a placed workpiece (its trace picks its cells). */
    private static boolean workpiece(final Open o) {
        final Minecraft mc = Minecraft.getInstance();
        final List<BlockPos> members = o.record.members();
        return mc.level != null && members.size() == 1 && mc.level.getBlockEntity(members.get(0)) instanceof Workpiece.Entity;
    }

    /** A path's ribbon points: free points with their faces' normals (up where the server could not tell). */
    private static List<RibbonPoint> points(final List<Vec3> path, final byte[] faces) {
        return WebDrawing.points(Minecraft.getInstance().level.dimension(), path, faces);
    }

    /**
     * The covered stretches of one path, as marks on its ribbon. A ribbon holds 64 (Heddle's limit); since 0.11.0 a path
     * traced in more separate stretches than that has those nearest each other drawn as one, so nothing traced is undrawn.
     */
    static List<Drawing.Mark> marks(final Tracing.Layout layout, final BitSet covered, final int path, final int argb) {
        final List<Drawing.Mark> out = new ArrayList<>();
        for (final int[] r : Tracing.stretches(layout, covered, path, Drawing.Ribbon.MAX_MARKS)) {
            final double at = r[0] * layout.spacing();
            final double len = Math.min(layout.lengths()[path], r[1] * layout.spacing()) - at;
            out.add(new Drawing.Mark((float) at, (float) Math.max(0, len), argb));
        }
        return out;
    }

    /** The holder's volumes: the workpiece's cells, or the faces the paths lie on, nearest first (shared with the chisel since 0.11.0). */
    static List<PickVolume> volumes(final ClientRecord record, final List<List<Vec3>> paths, final PickInput input) {
        final Minecraft mc = Minecraft.getInstance();
        final List<BlockPos> members = record.members();
        if (members.size() == 1 && mc.level.getBlockEntity(members.get(0)) instanceof Workpiece.Entity e) {
            // 0.14.0: a sneaking player's click with an empty hand lifts the piece, so nothing here takes it
            if (e.liftable() && HalfWorked.lifting(mc.player)) return List.of();
            return List.of(new PickVolume(TracePicks.CELLS, CarveStep.at(members.get(0)), CarveStep.POSE, new PickShape.Cells(e.grid().snapshot()), input));
        }
        final Vec3 eye = mc.player.getEyePosition();
        final List<Face> sorted = new ArrayList<>(pathFaces(record, paths));
        if (sorted.isEmpty()) return List.of();
        // the nearest first, so what is past the shape's limit is what is farthest
        sorted.sort(Comparator.comparingDouble(f -> new Anchor.Face(f.pos(), f.face(), 0.5F, 0.5F).world().distanceToSqr(eye)));
        final List<BlockFace> faces = new ArrayList<>();
        for (final Face f : sorted) if (faces.size() < PickShape.Faces.MAX) faces.add(new BlockFace(f.pos(), f.face()));
        final Face first = sorted.get(0);
        return List.of(new PickVolume(FACES, new Anchor.Face(first.pos(), first.face(), 0.5F, 0.5F), PropPose.DEFAULT, new PickShape.Faces(faces), input));
    }

    /** The block faces the paths lie on, on blocks that are solid now, in path order (each point, and each segment every half block). */
    static List<Face> pathFaces(final ClientRecord record, final List<List<Vec3>> paths) {
        final Minecraft mc = Minecraft.getInstance();
        final Set<Face> faces = new LinkedHashSet<>();
        for (final List<Vec3> p : paths) for (final Vec3 v : p) faces.addAll(facesAt(v));
        // the segments between points cross faces too: sample each segment every half block
        for (final List<Vec3> p : paths) {
            for (int i = 1; i < p.size(); i++) {
                final double len = p.get(i).distanceTo(p.get(i - 1));
                final int n = (int) Math.ceil(len / 0.5);
                for (int k = 1; k < n; k++) faces.addAll(facesAt(p.get(i - 1).lerp(p.get(i), k / (double) n)));
            }
        }
        final List<Face> out = new ArrayList<>(onTarget(faces, new java.util.HashSet<>(record.members())));
        out.removeIf(f -> mc.level.getBlockState(f.pos()).getCollisionShape(mc.level, f.pos()).isEmpty());
        return out;
    }

    record Face(BlockPos pos, Direction face) { }

    /**
     * 0.8.0: of the two faces a point lies between, the target's own when one of them is: never the rock's face turned to
     * a vein's buried one, nor a face between two members. Faces with no member on either side stay (a path in data may
     * run over any blocks).
     */
    static List<Face> onTarget(final java.util.Collection<Face> faces, final Set<BlockPos> members) {
        final List<Face> out = new ArrayList<>();
        for (final Face f : faces) {
            final boolean own = members.contains(f.pos());
            final boolean behind = members.contains(f.pos().relative(f.face()));
            if (own != behind ? own : !own) out.add(f);
        }
        return out;
    }

    /** The block faces a point lies on: each axis on which it sits on a block boundary gives the blocks either side. */
    private static List<Face> facesAt(final Vec3 v) {
        final List<Face> out = new ArrayList<>();
        final double[] c = {v.x, v.y, v.z};
        for (int axis = 0; axis < 3; axis++) {
            final double r = Math.rint(c[axis]);
            if (Math.abs(c[axis] - r) > 0.01) continue;
            final double[] lo = c.clone();
            final double[] hi = c.clone();
            lo[axis] = r - 0.5;
            hi[axis] = r + 0.5;
            final Direction plus = Direction.fromAxisAndDirection(Direction.Axis.values()[axis], Direction.AxisDirection.POSITIVE);
            out.add(new Face(BlockPos.containing(lo[0], lo[1], lo[2]), plus));
            out.add(new Face(BlockPos.containing(hi[0], hi[1], hi[2]), plus.getOpposite()));
        }
        return out;
    }

    // ---- the stroke ------------------------------------------------------------------------------------------------

    @Override
    public void picked(final ClientPick p) {
        final Open o = open.get(p.target().asKey());
        if (o == null || !o.mine) return;
        // Heddle stops the scene ID for the session if this throws (every trace, the rest of the session): never let it
        try {
            stroke(o, p);
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the trace stroke on {} failed; its scene is put again", o.record.identity().asKey(), ex);
            o.drawn.end();
            try {
                put(o);
            } catch (final RuntimeException again) {
                LOG.error("Stint: the trace scene on {} could not be put again", o.record.identity().asKey(), again);
            }
        }
    }

    private void stroke(final Open o, final ClientPick p) {
        if (p.phase() == PickPhase.PRESS) o.drawn.press();
        if (p.phase() == PickPhase.PRESS || p.phase() == PickPhase.SAMPLES) {
            final var dim = Minecraft.getInstance().level.dimension();
            for (int i = 0; i < p.samples().size(); i++) {
                final PickSample s = p.samples().get(i);
                Vec3 at = null;
                if (p.volume().equals(SurfaceGrid.KEY)) {
                    if (s.on() && o.surface.isPresent()) at = SurfaceGrid.world(o.surface.get(), p.locals().get(i));
                } else if (p.volume().equals(TracePicks.CELLS) && o.record.members().size() == 1) {
                    at = Vec3.atLowerCornerOf(o.record.members().get(0)).add(p.locals().get(i));
                } else if (s.at().isPresent() && s.at().get() instanceof Anchor.Face f) {
                    at = f.world();
                }
                if (at == null) continue;
                final Direction d = s.face();
                o.drawn.add(new RibbonPoint(new Anchor.Point(dim, at, Optional.of(new Vec3(d.getStepX(), d.getStepY(), d.getStepZ())))));
            }
            // only the stroke's ribbon changes: the scene's volumes stay as the stroke found them
            o.drawn.stamp(canvas(o), o.width * 0.75F, o.stroke);
        } else if (p.phase() == PickPhase.RELEASE || p.phase() == PickPhase.CANCEL) {
            o.drawn.end();
            put(o);
        }
    }

    /** Test and diagnosis: what this client holds of a record's trace step ("none" when nothing). */
    public String describe(final String key) {
        final Open o = open.get(key);
        return o == null ? "none" : "paths=" + o.paths.size() + " mine=" + o.mine + " view=" + o.view;
    }
}
