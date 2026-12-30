package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.BodyLook;
import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellSnapshot;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickMode;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.ShapeHit;
import dev.acemagex.heddle.api.client.BlockOutline;
import dev.acemagex.heddle.api.client.BodyHandle;
import dev.acemagex.heddle.api.client.ChipOutline;
import dev.acemagex.heddle.api.client.ClientHover;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.OutlineHandle;
import dev.acemagex.heddle.api.client.OutlineWidth;
import dev.acemagex.heddle.api.client.SceneHandle;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import dev.acemagex.stint.data.HandRule;
import dev.acemagex.stint.step.CarveDrag;
import dev.acemagex.stint.step.CarveFrames;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.step.Carving;
import dev.acemagex.stint.work.Workpiece;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * {@code stint:carve}'s client half (docs/api-sketch-0.7.md, 3.7). While a record's carve step is open, every client
 * watching it shows the workpiece: at resolution 16 a Heddle body of the workpiece block's grid with the guide in x-ray,
 * at resolution 1 the guide's blocks outlined through blocks. The holder alone picks: a held attack on the body (or, at
 * resolution 1, on a cells volume over the target's blocks) chips by the drag rule ({@link CarveDrag}) and the cube rule
 * ({@link Carving}), each chip handed to Heddle's picker ({@code Picks.chip}) and predicted. Sneak and scroll while aiming
 * at a workpiece sets the chip's size: 1, 2x2x2, 3x3x3, and at a workpiece (resolution 16) a plane, one whole layer. The server's changes reach the body through the workpiece's
 * update packet ({@link Workpiece#clientChanges}). Client only.
 */
public final class CarveClient implements StepClient<CarveStep.Chips>, SceneListener {

    public static final CarveClient INSTANCE = new CarveClient();
    public static final ResourceLocation SCENE = CarveStep.ID;
    /** The ray counts as moved past this angle (radians, about 0.05 degrees) or this distance (blocks), as Heddle's test handler. */
    private static final double TURN = Math.toRadians(0.05);
    private static final double SHIFT = 1e-4;
    /** A resolution-1 prediction the server has not confirmed comes back after this long. */
    private static final long PREDICT_MILLIS = 1_000;
    private static final int OUTLINE = 0xFFFFE8A0;
    private static final PickInput HOLD_ATTACK = new PickInput(Set.of(PickButton.ATTACK), PickMode.HOLD);

    /** What this client knows of one open carve step. */
    private static final class Open {
        ClientRecord record;
        /** The step's ID: a record's client half is told of every carve step it has. */
        String step;
        int res;
        BlockPos origin;
        List<int[]> boxes = List.of();
        IntList guideMembers = IntList.of();
        long removed;
        BodyLook look = BodyLook.STRIPPED_OAK;
        boolean mine;
        /** What each chip asks of the hand, as the server sent it (0.24.0); empty for nothing. */
        List<String> tool = List.of();
        CellMask guide;

        /** Whether this player holds something else than the tool this carving asks for: then nothing is cut, here or on the server. */
        boolean lacksTool() {
            return ToolInHand.INSTANCE.lacks(tool).isPresent();
        }
        /** A pattern's cells, when the guide is one (B-197). */
        Optional<CellMask> pattern = Optional.empty();
        /** Resolution 1: the client's own predictions, cell to the time predicted. */
        final Map<Integer, Long> predicted = new HashMap<>();
        CellMask lastVolume;
        BlockPos anchor;
        /** The members as they were when the step began (resolution 1), or the record's. */
        List<BlockPos> members = List.of();
        /** The hash of each member's own block ID when the step began (resolution 1). */
        int[] blocks = new int[0];
        final List<OutlineHandle> guideOutlines = new ArrayList<>();
        final List<OutlineHandle> chipOutlines = new ArrayList<>();
    }

    private final Map<String, Open> open = new HashMap<>();
    /** The held stroke's chips: the drag rule, on Heddle's hover, within the server's rate (0.7.2, B-190). */
    private final CarveFrames frames = new CarveFrames();
    private String held;
    private int size = 1;
    /** Hears the chip's new name when the player changes it (0.22.0: it stands beside the work). */
    Consumer<Component> chipped = name -> { };
    private Vec3 lastEye;
    private Vec3 lastLook;

    /** Every workpiece block entity loaded on this client, drawn by {@link #VIEW} unless a carve step shows it. */
    private final Set<BlockPos> loaded = new java.util.HashSet<>();
    /** The scene every loaded workpiece is drawn in when no carve step is open on it (the analyst's check, finding 4). */
    public static final ResourceLocation VIEW = ResourceLocation.fromNamespaceAndPath("stint", "workpiece");

    /** The fourth size: a plane, one whole layer (Heddle 0.14.0's planing, B-183). */
    static final int PLANE = 4;

    /** Whether this client's size is a plane on this piece: planing is for a workpiece's cells only (resolution 16). */
    private boolean planing(final Open o) {
        return size == PLANE && o.res == 16;
    }

    /** A chip's tag at this client's size on a piece: a cube's with its lean, or a plane's; a plane at resolution 1 acts as 3x3x3. */
    private int tag(final Open o, final Direction face, final Vec3 cellPoint) {
        return planing(o) ? Carving.planeTag() : Carving.tag(Math.min(size, 3), face, cellPoint);
    }

    private CarveClient() {
        Workpiece.clientChanges = this::changed;
        Workpiece.clientLife = this::life;
    }

    /** A workpiece's block entity loaded or gone on this client. */
    private void life(final BlockPos pos, final boolean here) {
        final BlockPos p = pos.immutable();
        if (here) {
            loaded.add(p);
            view(p);
        } else {
            loaded.remove(p);
            HeddleClientApi.scenes().remove(VIEW, viewId(p));
        }
    }

    private static dev.acemagex.heddle.api.TargetIdentity viewId(final BlockPos pos) {
        final Minecraft mc = Minecraft.getInstance();
        return dev.acemagex.heddle.api.TargetIdentity.of(VIEW, mc.level == null ? net.minecraft.world.level.Level.OVERWORLD : mc.level.dimension(),
                new dev.acemagex.heddle.api.TargetId.AtBlock(pos));
    }

    private boolean carving(final BlockPos pos) {
        for (final Open o : open.values()) if (o.res == 16 && o.origin.equals(pos)) return true;
        return false;
    }

    /** A loaded workpiece's plain view: its body, no guide, no pick; none while a carve step shows it. */
    private void view(final BlockPos pos) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !loaded.contains(pos) || carving(pos)) {
            HeddleClientApi.scenes().remove(VIEW, viewId(pos));
            return;
        }
        if (!(mc.level.getBlockEntity(pos) instanceof Workpiece.Entity e)) return;
        HeddleClientApi.scenes().put(VIEW, Scene.of(viewId(pos)).withDrawings(List.of(new Drawing.Body(CarveStep.VOLUME, CarveStep.at(pos, CarveStep.tall(e.grid())), CarveStep.pose(CarveStep.tall(e.grid())),
                e.grid().snapshot(), Optional.empty(), BodyLook.STRIPPED_OAK, Optional.empty()))));
    }

    // ---- records ---------------------------------------------------------------------------------------------------

    @Override
    public void shown(final ClientStepQuery q) {
        final String key = q.record().identity().asKey();
        final ClientStep step = q.step();
        if (step.state() != StepState.PENDING || !HandRule.begun(step.shown())) {
            final Open other = open.get(key);
            if (other != null && other.step.equals(step.id())) close(key);
            return;
        }
        final Minecraft mc = Minecraft.getInstance();
        final CompoundTag t = step.shown().get();
        final Open o = open.computeIfAbsent(key, k -> new Open());
        o.record = q.record();
        o.step = step.id();
        o.mine = mc.player != null && q.record().holders().contains(mc.player.getUUID());
        o.tool = HandRule.get(t);
        o.res = t.getInt("res");
        o.removed = t.getLong("removed");
        final long[] packed = t.getLongArray("members");
        final List<BlockPos> members = packed.length > 0 ? java.util.Arrays.stream(packed).mapToObj(BlockPos::of).toList() : q.record().members();
        o.members = members;
        o.blocks = t.getIntArray("member_blocks");
        if (members.isEmpty()) {
            close(key);
            return;
        }
        o.origin = CarveStep.origin(members);
        final int[] flat = t.getIntArray("guide");
        final List<int[]> boxes = new ArrayList<>();
        for (int i = 0; i + 5 < flat.length; i += 6) boxes.add(new int[] {flat[i], flat[i + 1], flat[i + 2], flat[i + 3], flat[i + 4], flat[i + 5]});
        o.boxes = boxes;
        o.pattern = t.contains("guide_mask") ? CellMask.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, t.get("guide_mask")).result() : Optional.empty();
        o.guideMembers = IntList.of(t.getIntArray("guide_members"));
        if (t.contains("look", Tag.TAG_COMPOUND)) {
            final CompoundTag l = t.getCompound("look");
            final ResourceLocation side = ResourceLocation.tryParse(l.getString("side"));
            final ResourceLocation end = ResourceLocation.tryParse(l.getString("end"));
            if (side != null && end != null) o.look = new BodyLook(side, end, l.getInt("guide_colour"));
        }
        o.guide = null;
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
        clearOutlines(o.guideOutlines);
        clearOutlines(o.chipOutlines);
        if (key.equals(held)) held = null;
        if (o.res == 16 && o.origin != null) view(o.origin);
    }

    private static void clearOutlines(final List<OutlineHandle> list) {
        for (final OutlineHandle h : list) h.remove();
        list.clear();
    }

    public void clear() {
        for (final String k : List.copyOf(open.keySet())) close(k);
    }

    // ---- the grid as this client sees it ---------------------------------------------------------------------------

    /** The confirmed grid: the workpiece block entity's copy (16), or the target's blocks as this client's world shows them (1). */
    private static Optional<CellGrid> grid(final Open o) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return Optional.empty();
        if (o.res == 16) {
            return mc.level.getBlockEntity(o.origin) instanceof Workpiece.Entity e ? Optional.of(e.grid()) : Optional.empty();
        }
        return Optional.of(CarveStep.blocksGrid(o.record.identity().asKey(), o.members, o.removed, CarveStep.standingByHash(o.members, o.blocks, mc.level::getBlockState)));
    }

    private static CellMask guide(final Open o, final CellGrid g) {
        if (o.guide != null && o.guide.fits(g)) return o.guide;
        if (o.pattern.isPresent() && o.pattern.get().fits(g)) {
            o.guide = o.pattern.get();
            return o.guide;
        }
        final IntArrayList extra = new IntArrayList();
        final List<BlockPos> members = o.members;
        for (int i = 0; i < o.guideMembers.size(); i++) {
            final int m = o.guideMembers.getInt(i);
            if (m < 0 || m >= members.size()) continue;
            final BlockPos p = members.get(m);
            extra.add(g.index(p.getX() - o.origin.getX(), p.getY() - o.origin.getY(), p.getZ() - o.origin.getZ()));
        }
        o.guide = Carving.guide(g.resolution(), g.nx(), g.ny(), g.nz(), o.boxes, extra);
        return o.guide;
    }

    /** What the player sees: the confirmed grid less this client's predictions. */
    private static CellGrid drawn(final Open o, final CellGrid g) {
        if (o.res == 16) {
            final Optional<BodyHandle> b = body(o);
            if (b.isPresent()) {
                final CellSnapshot c = b.get().confirmed();
                return CellGrid.of(new CellSnapshot(c.id(), c.version(), b.get().drawn()));
            }
            return g.copy();
        }
        final CellGrid d = g.copy();
        final long now = System.currentTimeMillis();
        o.predicted.values().removeIf(t -> now - t > PREDICT_MILLIS);
        final IntArrayList gone = new IntArrayList();
        for (final int c : o.predicted.keySet()) gone.add(c);
        if (!gone.isEmpty()) d.remove(gone);
        return d;
    }

    /** Whether chips of this client's are still waiting for the server on this workpiece. */
    private static boolean predicting(final Open o) {
        if (o.res == 1) return !o.predicted.isEmpty();
        final Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getBlockEntity(o.origin) instanceof Workpiece.Entity e && e.predicting();
    }

    private static Optional<BodyHandle> body(final Open o) {
        return HeddleClientApi.scenes().get(SCENE, o.record.identity()).flatMap(h -> h.body(CarveStep.VOLUME));
    }

    // ---- the scene -------------------------------------------------------------------------------------------------

    private void put(final Open o) {
        final Optional<CellGrid> g = grid(o);
        if (g.isEmpty()) return;
        final CellMask guide = guide(o, g.get());
        if (o.res == 16) {
            final Drawing.Body body = new Drawing.Body(CarveStep.VOLUME, CarveStep.at(o.origin, CarveStep.tall(g.get())), CarveStep.pose(CarveStep.tall(g.get())), g.get().snapshot(), Optional.of(guide), o.look,
                    o.mine ? Optional.of(HOLD_ATTACK) : Optional.empty());
            HeddleClientApi.scenes().put(SCENE, Scene.of(o.record.identity()).withDrawings(List.of(body)));
            HeddleClientApi.scenes().remove(VIEW, viewId(o.origin));
        } else {
            putVolume(o, g.get());
            outlineGuide(o, g.get(), guide);
        }
    }

    /** Resolution 1: the holder's cells volume over the target's blocks less the predictions; put again only when it changes. */
    private void putVolume(final Open o, final CellGrid g) {
        if (!o.mine) {
            HeddleClientApi.scenes().put(SCENE, Scene.of(o.record.identity()));
            return;
        }
        final CellGrid d = drawn(o, g);
        final CellMask m = d.mask();
        // anchored on the member nearest the player, the grid kept in place by the pose's offset: Heddle checks a sample's
        // reach at the anchor's face, so one anchor far across a wide blob would drop its far samples (the analyst's 7c)
        final Minecraft mc = Minecraft.getInstance();
        BlockPos near = o.origin;
        if (mc.player != null) {
            final Vec3 eye = mc.player.getEyePosition();
            double best = Double.MAX_VALUE;
            for (final BlockPos p : o.members) {
                final double dd = Vec3.atCenterOf(p).distanceToSqr(eye);
                if (dd < best) {
                    best = dd;
                    near = p;
                }
            }
        }
        if (m.equals(o.lastVolume) && near.equals(o.anchor) && HeddleClientApi.scenes().get(SCENE, o.record.identity()).isPresent()) return;
        o.lastVolume = m;
        o.anchor = near;
        final dev.acemagex.heddle.api.PropPose pose = CarveStep.POSE.withOffset(Vec3.atLowerCornerOf(o.origin.subtract(near)));
        HeddleClientApi.scenes().put(SCENE, Scene.of(o.record.identity()).withPicks(List.of(
                new PickVolume(CarveStep.VOLUME, CarveStep.at(near), pose, new PickShape.Cells(d.snapshot()), HOLD_ATTACK))));
    }

    /** Resolution 1: each guide block still standing, outlined through blocks in the guide's colour. */
    private static void outlineGuide(final Open o, final CellGrid g, final CellMask guide) {
        clearOutlines(o.guideOutlines);
        for (int i = 0; i < guide.size() && o.guideOutlines.size() < 64; i++) {
            if (!guide.has(i) || !g.solid(i)) continue;
            o.guideOutlines.add(HeddleClientApi.outlines().show(new BlockOutline(o.origin.offset(g.x(i), g.y(i), g.z(i)), BodyLook.TRIAL_GOLD, OutlineWidth.MEDIUM, true)));
        }
    }

    /** The workpiece's update packet changed a grid on this client (null: taken whole). */
    private void changed(final BlockPos pos, final CellChanges c) {
        boolean shown = false;
        for (final Open o : open.values()) {
            if (o.res != 16 || !o.origin.equals(pos)) continue;
            shown = true;
            final Optional<BodyHandle> b = body(o);
            if (c == null || b.isEmpty() || !b.get().apply(c)) put(o);
        }
        if (!shown && loaded.contains(pos.immutable())) {
            final Optional<BodyHandle> v = HeddleClientApi.scenes().get(VIEW, viewId(pos.immutable())).flatMap(h -> h.body(CarveStep.VOLUME));
            if (c == null || v.isEmpty() || !v.get().apply(c)) view(pos.immutable());
        }
    }

    /** Each client tick: resolution 1's volume and outlines follow the world (a block broken, a prediction confirmed or expired). */
    public void tick() {
        final Minecraft mc = Minecraft.getInstance();
        for (final Open o : open.values()) {
            if (o.res == 16) {
                // a prediction the server never confirmed comes back into the outline after a second, as the body's does
                if (mc.level != null && mc.level.getBlockEntity(o.origin) instanceof Workpiece.Entity e) e.prune(PREDICT_MILLIS);
                continue;
            }
            final Optional<CellGrid> g = grid(o);
            if (g.isEmpty()) continue;
            o.predicted.keySet().removeIf(cell -> !g.get().solid(cell));
            putVolume(o, g.get());
            if (Minecraft.getInstance().level != null && Minecraft.getInstance().level.getGameTime() % 10 == 0) outlineGuide(o, g.get(), guide(o, g.get()));
        }
    }

    // ---- picking ---------------------------------------------------------------------------------------------------

    @Override
    public void picked(final ClientPick p) {
        if (!p.volume().equals(CarveStep.VOLUME)) return;
        final String key = p.target().asKey();
        final Open o = open.get(key);
        if (o == null || !o.mine) return;
        if (p.phase() == PickPhase.PRESS) {
            // 0.24.0: a stroke is made with the tool in hand from its press on; pressed without, it cuts nothing until the next press
            held = null;
            if (o.lacksTool()) return;
            held = key;
            // the press comes from the picker's own pick at the input, so its hover is the aim (0.7.2, B-190): a ray of this
            // client's at another partial tick could land a hair off it and take nothing
            final Optional<Aim> a = hoverAim(o).or(() -> aim(o, 1F));
            if (frames.press(a.map(Aim::pair).orElse(null), hover(o), limits(o), grid(o).map(g -> drawn(o, g)).orElse(null), System.currentTimeMillis()) && chip(o, a.get())) {
                // the picker picks a press at the end of the tick it comes in, before the player moves on: so does this
                frames.chipped(aim(o, 1F).map(Aim::pair).orElse(null));
            }
        } else if (p.phase() == PickPhase.RELEASE || p.phase() == PickPhase.CANCEL) {
            if (key.equals(held)) held = null;
        }
    }

    /** Where the crosshair meets a workpiece's drawn cells, in the grid's terms, within the player's reach. */
    private record Aim(int cell, Direction face, Vec3 cellPoint) {
        CarveDrag.Pair pair() {
            return new CarveDrag.Pair(cell, face);
        }
    }

    private Optional<Aim> aim(final Open o, final float partial) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return Optional.empty();
        final Optional<CellGrid> g = grid(o);
        if (g.isEmpty()) return Optional.empty();
        final CellGrid d = drawn(o, g.get());
        final Vec3 eye = mc.player.getEyePosition(partial);
        final Vec3 to = eye.add(mc.player.getViewVector(partial).scale(mc.player.blockInteractionRange()));
        final Vec3 corner = Vec3.atLowerCornerOf(o.origin);
        final Optional<ShapeHit> h = new PickShape.Cells(d.snapshot()).clip(eye.subtract(corner), to.subtract(corner));
        if (h.isEmpty() || h.get().face() == null) return Optional.empty();
        return Optional.of(new Aim(h.get().part(), h.get().face(), h.get().point().scale(d.resolution())));
    }

    /**
     * The cell and face Heddle's picker holds on this piece now: the hit it reports with the next chip handed to it
     * ({@code Picks.chip}), which the server measures the chip against (0.7.2, B-190); null when it holds another volume.
     */
    private static CarveDrag.Pair hover(final Open o) {
        return HeddleClientApi.picks().hovered()
                .filter(h -> h.scene().equals(SCENE) && h.target().equals(o.record.identity()) && h.volume().equals(CarveStep.VOLUME))
                .flatMap(ClientHover::sample)
                .filter(s -> s.at().isPresent())
                .map(s -> new CarveDrag.Pair(s.part(), s.face()))
                .orElse(null);
    }

    /** Heddle's hover on this piece as an aim: its cell and face, and its point in the grid's cell units (the cell's centre without one). */
    private static Optional<Aim> hoverAim(final Open o) {
        final Optional<ClientHover> h = HeddleClientApi.picks().hovered()
                .filter(x -> x.scene().equals(SCENE) && x.target().equals(o.record.identity()) && x.volume().equals(CarveStep.VOLUME));
        if (h.isEmpty() || h.get().sample().isEmpty() || h.get().sample().get().at().isEmpty()) return Optional.empty();
        final dev.acemagex.heddle.api.PickSample s = h.get().sample().get();
        final Optional<CellGrid> g = grid(o);
        if (g.isEmpty() || !g.get().inside(s.part())) return Optional.empty();
        final CellGrid grid = g.get();
        final Vec3 centre = new Vec3(grid.x(s.part()) + 0.5, grid.y(s.part()) + 0.5, grid.z(s.part()) + 0.5);
        return Optional.of(new Aim(s.part(), s.face(), h.get().local().map(l -> l.scale(grid.resolution())).orElse(centre)));
    }

    /** The server's replay bounds for this piece. */
    private static dev.acemagex.heddle.api.CellReplay.ReplayLimits limits(final Open o) {
        return o.res == 16 ? CarveStep.LIMITS : CarveStep.BLOCK_LIMITS;
    }

    /** Takes a chip: told to Heddle, and its cells gone from what this client draws. False when none went out. */
    private boolean chip(final Open o, final Aim a) {
        final CellChip chip = new CellChip(a.cell(), a.face(), tag(o, a.face(), a.cellPoint()));
        ToolInHand.INSTANCE.tell();
        if (!HeddleClientApi.picks().chip(chip)) return false;
        final Optional<CellGrid> g = grid(o);
        if (g.isEmpty()) return false;
        final IntList cells = Carving.cells(drawn(o, g.get()), chip);
        if (o.res == 16) {
            body(o).ifPresent(b -> b.predict(cells));
            // the block's outline drops them too, so the picker's hover follows the crosshair into the chip just taken
            if (Minecraft.getInstance().level.getBlockEntity(o.origin) instanceof Workpiece.Entity e) e.predict(cells);
        } else {
            final long now = System.currentTimeMillis();
            for (int i = 0; i < cells.size(); i++) o.predicted.put(cells.getInt(i), now);
            putVolume(o, g.get());
        }
        return true;
    }

    /**
     * Each frame, after Heddle's picker has picked (StintClient hooks it after the picker, at the same stage and partial
     * tick; 0.7.2, B-190): the held stroke's drag, and the chip's outline on every workpiece this client holds.
     */
    public void frame(final float partial) {
        final Minecraft mc = Minecraft.getInstance();
        // 0.13.2: another dimension drawn through a portal has no workpiece here, and the stroke would forget the face it is on
        if (!OwnView.drawn()) return;
        final Vec3 eye = mc.player.getEyePosition(partial);
        final Vec3 look = mc.player.getViewVector(partial);
        final boolean moved = lastEye != null && (eye.distanceTo(lastEye) > SHIFT || Math.acos(Math.max(-1, Math.min(1, look.dot(lastLook)))) > TURN);
        lastEye = eye;
        lastLook = look;
        if (held != null) {
            final Open o = open.get(held);
            // 0.24.0: the tool put away ends the stroke
            if (o != null && o.lacksTool()) {
                held = null;
            } else if (o != null) {
                // a plane is taken on the press only: holding takes no more layers (B-183's choice, told to the author as a default)
                if (!planing(o)) frames.drag(() -> aim(o, partial), Aim::pair, hover(o), moved, predicting(o), System.currentTimeMillis(), a -> chip(o, a));
            }
        }
        for (final Open o : open.values()) {
            if (!o.mine) continue;
            // no chip is outlined that no press would cut
            final Optional<Aim> a = o.lacksTool() ? Optional.empty() : aim(o, partial);
            final Optional<CellGrid> g = grid(o);
            if (g.isEmpty()) continue;
            final CellGrid d = drawn(o, g.get());
            final Optional<ChipOutline> outline = a.map(x -> {
                final CellChip chip = new CellChip(x.cell(), x.face(), tag(o, x.face(), x.cellPoint()));
                final IntList cells = Carving.cells(d, chip);
                final AABB box = Carving.box(d, chip);
                // a plane, or a chip past the outline's cap, is drawn as its box alone (Heddle 0.14.0: no cells, the box)
                return new ChipOutline(planing(o) || cells.size() > ChipOutline.MAX_CELLS ? IntList.of() : cells, box);
            });
            if (o.res == 16) {
                body(o).ifPresent(b -> b.outline(outline));
            } else {
                clearOutlines(o.chipOutlines);
                outline.ifPresent(c -> {
                    for (int i = 0; i < c.cells().size(); i++) {
                        final int cell = c.cells().getInt(i);
                        o.chipOutlines.add(HeddleClientApi.outlines().show(new BlockOutline(o.origin.offset(d.x(cell), d.y(cell), d.z(cell)), OUTLINE, OutlineWidth.MEDIUM, true)));
                    }
                });
            }
        }
    }

    /** Sneak and scroll while aiming at a workpiece this client holds, its tool in hand: the chip's size, before the hotbar moves. */
    public void scroll(final InputEvent.MouseScrollingEvent e) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isShiftKeyDown() || mc.screen != null) return;
        boolean aimed = false;
        boolean blocks = false;
        for (final Open o : open.values()) {
            if (o.mine && !o.lacksTool() && aim(o, 1F).isPresent()) {
                aimed = true;
                blocks |= o.res == 1;
            }
        }
        if (!aimed) return;
        e.setCanceled(true);
        // at a piece of real blocks the sizes are 1 to 3: no plane there
        final int sizes = blocks ? 3 : PLANE;
        size = Math.floorMod(Math.min(size, sizes) - 1 + (e.getScrollDeltaY() > 0 ? 1 : -1), sizes) + 1;
        chipped.accept(size == PLANE ? Component.translatable("stint.carve.plane") : Component.translatable("stint.carve.size", size, size, size));
    }

    /** Test and diagnosis: what this client holds of a record's carve step ("none" when nothing). */
    public String describe(final String key) {
        final Open o = open.get(key);
        if (o == null) return "none";
        final Optional<SceneHandle> s = HeddleClientApi.scenes().get(SCENE, o.record.identity());
        return "res=" + o.res + " mine=" + o.mine + " scene=" + s.isPresent() + " size=" + size;
    }
}
