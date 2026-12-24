package dev.acemagex.stint.client.pattern;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.BodyLook;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellSnapshot;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.stint.client.OwnView;
import dev.acemagex.stint.pattern.CellEdit;
import dev.acemagex.stint.pattern.Depth;
import dev.acemagex.stint.pattern.EditHistory;
import dev.acemagex.stint.pattern.Floating;
import dev.acemagex.stint.pattern.PatternAim;
import dev.acemagex.stint.pattern.PatternEditor;
import dev.acemagex.stint.pattern.PatternFaces;
import dev.acemagex.stint.pattern.PatternPayloads;
import dev.acemagex.stint.pattern.PatternServer;
import dev.acemagex.stint.pattern.PatternShapes;
import dev.acemagex.stint.pattern.PatternShapes.Shape;
import dev.acemagex.stint.pattern.Size;
import dev.acemagex.stint.pattern.ViewTurn;
import dev.acemagex.stint.step.CarveDrag;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;

/**
 * The pattern editor's client half (docs/api-sketch-patterns.md, section 4): what the author holds in mind while shaping a
 * pattern (the tool, the selection, the clipboard, a floating piece, the turned view) and what each press makes of it.
 * Every change of the pattern is worked out here by the pure half, shown at once on this client's own copy and sent as
 * cells taken off and put on. What reads the keys and the mouse is {@link EditorInput}; what draws the lines and the
 * status is {@link EditorDraw}. Client thread only.
 */
public final class EditorClient {

    public static final EditorClient INSTANCE = new EditorClient();
    public static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath("stint", "pattern_editor");

    /** How far the author's ray goes: a log is looked at from a step back. */
    static final double REACH = 8;
    /** Going farther than this from the editor ends the editing (the server's own limit is 16). */
    private static final double LEAVE = 12;
    private static final long ANSWER_MILLIS = 2_000;
    private static final long OPEN_MILLIS = 5_000;
    /** The log turns about its centre: one block over the middle of the floor it stands on. */
    private static final PropPose POSE = new PropPose(new Vec3(0, 1, 0), new org.joml.Vector3f(), 1F, new Vec3(0.5, 1, 0.5));
    private static final BodyLook PIECE = new BodyLook(ResourceLocation.withDefaultNamespace("block/light_blue_concrete"),
            ResourceLocation.withDefaultNamespace("block/light_blue_concrete"), 0xFF50B4FF);
    private static final double SHIFT = 1e-4;
    /** The turn of the look that is one layer when the layers are seen end on, with no zoom. */
    private static final double LAYER_TURN = Math.toRadians(1.5);
    /** The patch under the crosshair, before a press says which way it goes. */
    private static final int PATCH = 0xFFFFD040;

    /** What a press does: the button, or the button with Select on. */
    enum Act {
        TAKE(0xFFFF7060), ADD(0xFF70E070), UNSELECT(0xFFFF7060), SELECT(0xFF50B4FF);

        final int argb;

        Act(final int argb) {
            this.argb = argb;
        }
    }

    /** The first point of a line, plane or box, and the side of the cell it was pressed on. */
    record First(Act act, int cell, Direction face) { }

    /**
     * A flat set of cells being given layers: a box whose base is set, until the next press, or a face being pushed or
     * pulled, until its button comes up. Nothing of it reaches the pattern before then.
     */
    private static final class Deep {
        final Act act;
        final boolean push;
        final IntList base;
        /** The side of the base's cells toward the player. */
        final Direction face;
        /** The mouse button that began it: a face is let go by that one alone. */
        final int button;
        Depth depth;
        /** The log has turned since the depth was last looked for. */
        boolean turned;

        Deep(final Act act, final boolean push, final IntList base, final Direction face, final int button, final boolean turned, final Depth depth) {
            this.button = button;
            this.act = act;
            this.push = push;
            this.base = base;
            this.face = face;
            this.depth = depth;
            this.turned = turned;
        }

        boolean adding() {
            return act == Act.ADD;
        }

        /** The cells it covers in a pattern as it stands. */
        IntList cells(final CellMask in) {
            return push ? PatternFaces.layers(in, base, face, adding(), depth.layers()) : PatternShapes.box(Size.LOG, base, adding() ? face : face.getOpposite(), depth.layers());
        }
    }

    /** A patch of a face to light, and its colour. */
    record Lit(IntList cells, Direction face, int argb) { }

    /** A held sweep: the log as it stood at the press, which an adding one goes on aiming at. */
    private record Held(Act act, CellMask atPress, int stroke, CarveDrag drag) { }

    /** A box to draw, in cells of the log, and its colour. */
    record Box(AABB box, int argb) { }

    private final Set<BlockPos> loaded = new HashSet<>();
    private BlockPos opening;
    private long openingSince;

    private BlockPos pos;
    private CellMask cells = Size.LOG.mask(IntList.of());
    private Shape shape = Shape.CELL;
    private boolean selecting;
    private IntList selection = IntList.of();
    private IntList copied = IntList.of();
    private Floating floating;
    private Optional<PatternAim.Layer> layer = Optional.empty();
    private First first;
    private Deep deep;
    private Held held;
    private ViewTurn view = new ViewTurn();

    private int seq;
    private long sentAt;
    /** For {@link #describe}: the editor the last message was for, and whether its answer ever came, late or not. */
    private BlockPos sentTo;
    private boolean heard;
    /** Never starts again while the game runs, so strokes of two sittings are never one undo. */
    private int strokes;
    /** What this tick has changed and not sent yet. */
    private CellEdit pending = CellEdit.NONE;
    private int pendingStroke;

    private int drawn;
    private CellMask lastLog;
    private boolean stale = true;
    private Vec3 lastEye = Vec3.ZERO;
    private Vec3 lastLook = Vec3.ZERO;

    private EditorClient() {
        PatternEditor.clientState = this::state;
        PatternEditor.clientOpen = this::open;
    }

    static double now() {
        return System.nanoTime() / 1e9;
    }

    private static Level level() {
        return Minecraft.getInstance().level;
    }

    static void say(final Component what) {
        final LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) p.displayClientMessage(what, true);
    }

    // ---- beginning and ending --------------------------------------------------------------------------------------

    boolean editing() {
        return pos != null;
    }

    BlockPos pos() {
        return pos;
    }

    Optional<PatternEditor.Entity> entity() {
        return pos == null || level() == null ? Optional.empty() : PatternEditor.at(level(), pos);
    }

    /** The server's word, or a right-click: the editor there is opened, at once or when its block has come. */
    private void open(final BlockPos at) {
        opening = at.immutable();
        openingSince = System.currentTimeMillis();
        tryOpen();
    }

    private void tryOpen() {
        if (opening == null || level() == null) return;
        if (PatternEditor.at(level(), opening).isEmpty()) {
            if (System.currentTimeMillis() - openingSince > OPEN_MILLIS) opening = null;
            return;
        }
        final BlockPos at = opening;
        opening = null;
        if (at.equals(pos)) return;
        leave();
        // nothing meant for another editor is sent to this one
        pending = CellEdit.NONE;
        pos = at;
        // an editor taken away while it was edited ends without leave()
        first = null;
        deep = null;
        held = null;
        view = new ViewTurn();
        selection = IntList.of();
        floating = null;
        layer = Optional.empty();
        entity().ifPresent(e -> cells = e.cells());
        stale = true;
    }

    /** Ends the editing: the block shows what the server holds. */
    void leave() {
        if (pos == null) return;
        flush();
        final BlockPos was = pos;
        pos = null;
        first = null;
        deep = null;
        held = null;
        floating = null;
        EditorInput.INSTANCE.zoomOff();
        show(was);
    }

    /** Leaving the world. */
    public void clear() {
        pos = null;
        opening = null;
        first = null;
        deep = null;
        held = null;
        floating = null;
        pending = CellEdit.NONE;
        loaded.clear();
        HeddleClientApi.scenes().removeAll(SCENE);
    }

    // ---- what the server says --------------------------------------------------------------------------------------

    private void state(final PatternEditor.Entity e, final boolean here) {
        final BlockPos at = e.getBlockPos().immutable();
        if (!here) {
            loaded.remove(at);
            if (at.equals(pos)) {
                pos = null;
                first = null;
                deep = null;
                held = null;
                pending = CellEdit.NONE;
            }
            HeddleClientApi.scenes().remove(SCENE, identity(at));
            return;
        }
        loaded.add(at);
        // kept once it has come: a world opened again, or another player's message, names this one no more
        if (at.equals(sentTo) && names(e)) heard = true;
        if (at.equals(pos)) answered(e, false);
        else show(at);
        tryOpen();
    }

    /** Whether the last message sent has been answered, or is waited for no more. */
    private boolean current(final PatternEditor.Entity e) {
        return sentAt == 0 || names(e);
    }

    /** Whether the last message the server took for this editor is this player's last one. */
    private boolean names(final PatternEditor.Entity e) {
        final LocalPlayer p = Minecraft.getInstance().player;
        return p != null && e.by().equals(Optional.of(p.getUUID())) && e.seq() == seq;
    }

    /** The editor's state as the server has it, taken once it answers this client's last message ({@code anyway}: waited long enough). */
    private void answered(final PatternEditor.Entity e, final boolean anyway) {
        if (!anyway && !current(e)) return;
        sentAt = 0;
        // edits of this tick, not sent yet, stay on top
        final CellMask now = pending.applied(e.cells());
        if (now.equals(cells)) return;
        cells = now;
        trim();
        stale = true;
    }

    /** The selection loses cells that are gone; a piece lifted from cells that are gone is dropped. */
    private void trim() {
        selection = Size.held(cells, selection);
        if (floating != null && Size.held(cells, floating.lifted()).size() != floating.lifted().size()) {
            floating = null;
            say(Component.translatable("stint.pattern.piece.gone"));
        }
    }

    // ---- changing the pattern --------------------------------------------------------------------------------------

    private void edit(final int stroke, final IntList off, final IntList on) {
        final CellEdit edit = new CellEdit(off, on);
        final CellMask next = edit.applied(cells);
        if (next.equals(cells)) return;
        if (stroke != pendingStroke) flush();
        pendingStroke = stroke;
        pending = pending.then(edit);
        cells = next;
        selection = Size.held(cells, selection);
        stale = true;
    }

    /** Sends what waits, as one message. */
    private void flush() {
        if (pending.isEmpty()) return;
        if (pos != null) {
            PacketDistributor.sendToServer(new PatternPayloads.Edit(pos, ++seq, pendingStroke, pending.off(), pending.on()));
            sentAt = System.currentTimeMillis();
            sentTo = pos;
            heard = false;
        }
        pending = CellEdit.NONE;
    }

    void step(final boolean redo) {
        if (pos == null) return;
        first = null;
        dropDeep();
        held = null;
        flush();
        PacketDistributor.sendToServer(new PatternPayloads.Step(pos, ++seq, redo));
        sentAt = System.currentTimeMillis();
        sentTo = pos;
        heard = false;
    }

    /** Whether there is anything to undo or redo, as far as this client knows. */
    boolean can(final boolean redo) {
        return !redo && !pending.isEmpty() || entity().map(e -> redo ? e.redos() > 0 : e.undos() > 0).orElse(false);
    }

    // ---- the tool --------------------------------------------------------------------------------------------------

    Shape shape() {
        return shape;
    }

    void shape(final Shape s) {
        shape = s;
        first = null;
        dropDeep();
        say(Component.translatable("stint.pattern.shape." + s.name().toLowerCase(java.util.Locale.ROOT)));
    }

    boolean selecting() {
        return selecting;
    }

    void selecting(final boolean on) {
        selecting = on;
        first = null;
        dropDeep();
        say(Component.translatable(on ? "stint.pattern.mode.select" : "stint.pattern.mode.edit"));
    }

    Optional<PatternAim.Layer> layer() {
        return layer;
    }

    /** The backstop at the layer across the view through the log's middle, or back at the log's walls. */
    void toggleLayer() {
        if (layer.isPresent()) {
            layer = Optional.empty();
            return;
        }
        final Direction.Axis a = view.inLog(ahead()).getAxis();
        layer = Optional.of(new PatternAim.Layer(a, Size.LOG.along(a.ordinal()) / 2));
    }

    /** The layer moved away from the player, or with a negative number toward them. */
    void moveLayer(final int by) {
        if (layer.isEmpty()) return;
        // along the layer's own axis, whichever way of it leads away
        final Vec3 look = inLogWay(Minecraft.getInstance().player.getViewVector(1F));
        final double along = layer.get().axis().choose(look.x, look.y, look.z);
        layer = layer.map(l -> l.moved(Size.LOG, along >= 0 ? by : -by));
    }

    private Vec3 inLogWay(final Vec3 world) {
        final org.joml.Vector3f v = view.rest().conjugate().transform(world.toVector3f());
        return new Vec3(v.x, v.y, v.z);
    }

    ViewTurn view() {
        return view;
    }

    IntList selection() {
        return selection;
    }

    boolean hasCopy() {
        return !copied.isEmpty();
    }

    Optional<Floating> floating() {
        return Optional.ofNullable(floating);
    }

    Optional<First> first() {
        return Optional.ofNullable(first);
    }

    CellMask cells() {
        return cells;
    }

    // ---- which way is which ----------------------------------------------------------------------------------------

    /** The world's direction the player looks along most. */
    static Direction ahead() {
        return ViewTurn.nearest(Minecraft.getInstance().player.getViewVector(1F));
    }

    /** To the player's right, level. */
    static Direction right() {
        return Minecraft.getInstance().player.getDirection().getClockWise();
    }

    /** Up on the player's screen: the world's up, or where they look steeply down or up, level and away or toward them. */
    static Direction up() {
        final Direction a = ahead();
        final Direction level = Minecraft.getInstance().player.getDirection();
        return a == Direction.DOWN ? level : a == Direction.UP ? level.getOpposite() : Direction.UP;
    }

    // ---- the selection and the floating piece ----------------------------------------------------------------------

    void selectAll() {
        selection = Size.cells(cells);
        stale = true;
    }

    void selectNone() {
        selection = IntList.of();
        stale = true;
    }

    void delete() {
        final IntList gone = selection;
        edit(++strokes, gone, IntList.of());
    }

    void copy() {
        if (selection.isEmpty()) return;
        copied = selection;
        say(Component.translatable("stint.pattern.copied", copied.size()));
    }

    void paste() {
        if (copied.isEmpty()) return;
        floating = Floating.paste(Size.LOG, copied);
        first = null;
        deep = null;
        stale = true;
    }

    /** Lifts the selection off to be moved; a piece already floating stays. */
    boolean lift() {
        if (floating != null) return true;
        if (selection.isEmpty()) return false;
        floating = Floating.lift(Size.LOG, selection);
        first = null;
        deep = null;
        stale = true;
        return true;
    }

    /** Turns the piece a quarter about a direction of the world, as the log rests now. */
    void rotate(final Direction about, final int quarters) {
        if (!lift()) return;
        final Direction d = view.inLog(about);
        floating = floating.rotate(d.getAxis(), quarters * d.getAxisDirection().getStep());
        stale = true;
    }

    /** Mirrors the piece along a direction of the world. */
    void mirror(final Direction along) {
        if (!lift()) return;
        floating = floating.mirror(view.inLog(along).getAxis());
        stale = true;
    }

    void nudge(final Direction world, final int by) {
        if (floating == null) return;
        floating = floating.move(new Vec3i(0, 0, 0).relative(view.inLog(world), by));
        stale = true;
    }

    private void place() {
        if (floating.outside() > 0) {
            say(Component.translatable("stint.pattern.piece.outside", floating.outside()));
            return;
        }
        final IntList on = floating.placed();
        final IntList off = floating.lifted();
        floating = null;
        edit(++strokes, off, on);
        selection = new IntArrayList(on);
        stale = true;
    }

    private void drop() {
        floating = null;
        stale = true;
    }

    // ---- aiming ----------------------------------------------------------------------------------------------------

    private static Anchor anchor(final BlockPos at) {
        return new Anchor.Face(at.below(), Direction.UP, 0.5F, 0.5F);
    }

    /** The log's pose this moment, in the world. */
    AnchorFrame.Frame frame(final double now) {
        return AnchorFrames.posed(AnchorFrames.of((Anchor.Face) anchor(pos)), POSE.offset(), view.at(now));
    }

    static Vec3 pivot() {
        return POSE.pivot();
    }

    private Vec3 inCells(final AnchorFrame.Frame f, final Vec3 world) {
        return AnchorFrames.worldToModel(f, 1F, POSE.pivot(), world).scale(Size.RESOLUTION);
    }

    /** The ray in the log's cells: from, to; empty when it misses the log's box, or something nearer stands before it. */
    Optional<Vec3[]> ray(final float partial) {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer p = mc.player;
        if (pos == null || p == null || mc.level == null || p.isSpectator()) return Optional.empty();
        final Vec3 eye = p.getEyePosition(partial);
        final Vec3 end = eye.add(p.getViewVector(partial).scale(REACH));
        final AnchorFrame.Frame f = frame(now());
        final Vec3[] r = {inCells(f, eye), inCells(f, end)};
        final Optional<Double> enters = PatternAim.enters(Size.LOG, r[0], r[1]);
        if (enters.isEmpty()) return Optional.empty();
        final double at = enters.get() * REACH - 1e-3;
        final BlockHitResult b = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (b.getType() != HitResult.Type.MISS && !b.getBlockPos().equals(pos) && b.getLocation().distanceTo(eye) < at) return Optional.empty();
        if (mc.hitResult instanceof EntityHitResult e && e.getLocation().distanceTo(eye) < at) return Optional.empty();
        return Optional.of(r);
    }

    /** Where the player looks from and which way, in the log's cells, whether on the log or not. */
    private Vec3[] line(final float partial) {
        final LocalPlayer p = Minecraft.getInstance().player;
        final AnchorFrame.Frame f = frame(now());
        final Vec3 eye = p.getEyePosition(partial);
        final Vec3 from = inCells(f, eye);
        return new Vec3[] {from, inCells(f, eye.add(p.getViewVector(partial))).subtract(from).normalize(), inCells(f, eye.add(p.getUpVector(partial))).subtract(from).normalize()};
    }

    private static CarveDrag.Pair pair(final Optional<PatternAim> a) {
        return a.map(x -> new CarveDrag.Pair(x.cell(), x.face())).orElse(null);
    }

    /** The cells of a cube shape at an aim: into the wood, or for an adding one out from it. */
    private IntList cube(final PatternAim a, final boolean adding) {
        if (adding) return PatternShapes.cube(Size.LOG, a.addAt(Size.LOG), a.face(), shape.side(), a.point());
        return a.backstop() ? IntList.of() : PatternShapes.cube(Size.LOG, Size.LOG.at(a.cell()), a.face().getOpposite(), shape.side(), a.point());
    }

    /** The cell a point of a line or plane is at, for what the press does; none where adding would begin off the log. */
    private static OptionalInt point(final PatternAim a, final Act act) {
        final int c = act == Act.ADD ? Size.LOG.index(a.addAt(Size.LOG)) : a.cell();
        return c < 0 ? OptionalInt.empty() : OptionalInt.of(c);
    }

    /** The line, or the rectangle of a plane or a box's base, from the first point to where the ray is. */
    private IntList between(final Vec3[] ray) {
        if (shape != Shape.LINE) {
            final OptionalInt to = corner(ray);
            return to.isEmpty() ? IntList.of() : PatternShapes.plane(Size.LOG, first.cell(), to.getAsInt(), first.face().getAxis());
        }
        final Optional<PatternAim> a = PatternAim.cast(cells, ray[0], ray[1], layer);
        final OptionalInt to = a.isEmpty() ? OptionalInt.empty() : point(a.get(), first.act());
        return to.isEmpty() ? IntList.of() : PatternShapes.line(Size.LOG, first.cell(), to.getAsInt());
    }

    /** The cell of the first point's own layer the ray crosses. */
    private OptionalInt corner(final Vec3[] ray) {
        final Vec3i c = Size.LOG.at(first.cell());
        final Direction.Axis across = first.face().getAxis();
        return PatternAim.onLayer(Size.LOG, ray[0], ray[1], new PatternAim.Layer(across, across.choose(c.getX(), c.getY(), c.getZ())));
    }

    // ---- presses ---------------------------------------------------------------------------------------------------

    /** A press of left or right, by one mouse button, with its ray on the log, or anywhere while a box or a face is under way. */
    void press(final boolean left, final int button) {
        if (floating != null) {
            if (left) drop();
            else place();
            return;
        }
        final Act act = selecting ? left ? Act.UNSELECT : Act.SELECT : left ? Act.TAKE : Act.ADD;
        if (deep != null) {
            // a face being pushed ends when its own button comes up, so a press here is the other one's
            if (deep.push || deep.act != act) dropDeep();
            else finishDeep();
            return;
        }
        final Optional<Vec3[]> ray = ray(1F);
        if (ray.isEmpty()) return;
        if (shape == Shape.PUSH) {
            push(act, ray.get(), button);
            return;
        }
        if (shape.twoPoints()) {
            twoPoints(act, ray.get(), button);
            return;
        }
        final Optional<PatternAim> a = PatternAim.cast(cells, ray.get()[0], ray.get()[1], layer);
        held = new Held(act, cells, ++strokes, new CarveDrag());
        if (held.drag().press(pair(a))) sweep(a.get(), 1F);
    }

    private void twoPoints(final Act act, final Vec3[] ray, final int button) {
        if (first != null && first.act() != act) {
            first = null;
            return;
        }
        if (first != null) {
            final IntList all = between(ray);
            if (all.isEmpty()) return;
            final First was = first;
            final OptionalInt end = shape == Shape.BOX ? corner(ray) : OptionalInt.empty();
            first = null;
            if (end.isEmpty()) {
                apply(act, all, ++strokes);
                return;
            }
            final Direction going = act == Act.ADD ? was.face() : was.face().getOpposite();
            deep = new Deep(act, false, all, was.face(), button, view.turning(now()), depth(Vec3.atCenterOf(Size.LOG.at(end.getAsInt())), going, PatternShapes.toEdge(Size.LOG, was.cell(), going)));
            return;
        }
        final Optional<PatternAim> a = PatternAim.cast(cells, ray[0], ray[1], layer);
        if (a.isEmpty()) return;
        final OptionalInt c = point(a.get(), act);
        if (c.isPresent()) first = new First(act, c.getAsInt(), a.get().face());
    }

    /** The open patch under the crosshair, whatever layer is set: only wood has a face to move. */
    private Optional<PatternAim> onWood(final Vec3[] ray) {
        return PatternAim.cast(cells, ray[0], ray[1], Optional.empty()).filter(a -> !a.backstop());
    }

    private void push(final Act act, final Vec3[] ray, final int button) {
        final Optional<PatternAim> a = onWood(ray);
        if (a.isEmpty()) return;
        final Direction face = a.get().face();
        final IntList patch = PatternFaces.patch(cells, a.get().cell(), face);
        if (patch.isEmpty()) return;
        final int most = PatternFaces.most(cells, patch, face, act == Act.ADD);
        if (most == 0) {
            say(Component.translatable("stint.pattern.push.edge"));
            return;
        }
        deep = new Deep(act, true, patch, face, button, view.turning(now()), depth(a.get().point(), act == Act.ADD ? face : face.getOpposite(), most));
        stale = true;
    }

    /** A depth of one layer, set from here on by looking along {@code going} through a point, or by the wheel. */
    private Depth depth(final Vec3 through, final Direction going, final int most) {
        final Vec3[] at = line(1F);
        return new Depth(at[0], at[1], at[2], through, going, 1, most, LAYER_TURN / EditorInput.INSTANCE.magnified());
    }

    /** Whether a box's depth or a face being moved is under way: every press and the wheel are its own, on the log or off it. */
    boolean deepening() {
        return deep != null;
    }

    /** The wheel: a layer more, or fewer. */
    void deeper(final int by) {
        if (deep != null && deep.depth.scroll(by)) stale = true;
    }

    private void dropDeep() {
        if (deep == null) return;
        deep = null;
        stale = true;
    }

    private void finishDeep() {
        final Deep d = deep;
        dropDeep();
        apply(d.act, d.cells(cells), ++strokes);
    }

    private void apply(final Act act, final IntList all, final int stroke) {
        switch (act) {
            case TAKE -> edit(stroke, Size.held(cells, all), IntList.of());
            case ADD -> edit(stroke, IntList.of(), all);
            case SELECT, UNSELECT -> {
                final IntOpenHashSet s = new IntOpenHashSet(selection);
                if (act == Act.SELECT) s.addAll(Size.held(cells, all));
                else s.removeAll(all);
                final IntArrayList sorted = new IntArrayList(s);
                sorted.sort(null);
                if (!sorted.equals(selection)) {
                    selection = sorted;
                    stale = true;
                }
            }
        }
    }

    /** One cube of a held sweep. What is under the crosshair after it is read at the same moment it was aimed: a walking player's eye is elsewhere at another. */
    private void sweep(final PatternAim a, final float partial) {
        apply(held.act(), cube(a, held.act() == Act.ADD), held.stroke());
        held.drag().chipped(pair(heldAim(partial)));
    }

    /** Where a held sweep aims: an adding one at the log as it stood at the press, so it lays one layer and never climbs. */
    private Optional<PatternAim> heldAim(final float partial) {
        return ray(partial).flatMap(r -> PatternAim.cast(held.act() == Act.ADD ? held.atPress() : cells, r[0], r[1], layer));
    }

    /** A button the editor took came up. */
    void release(final int button) {
        held = null;
        if (deep != null && deep.push && deep.button == button) finishDeep();
    }

    // ---- each frame and tick ---------------------------------------------------------------------------------------

    void frame(final float partial) {
        final LocalPlayer p = Minecraft.getInstance().player;
        // 0.13.2: in another dimension drawn through a portal the sweep would forget its face, and the log be shown there
        if (pos == null || !OwnView.drawn()) return;
        final Vec3 eye = p.getEyePosition(partial);
        final Vec3 look = p.getViewVector(partial);
        final boolean moved = eye.distanceTo(lastEye) > SHIFT || look.distanceTo(lastLook) > SHIFT;
        lastEye = eye;
        lastLook = look;
        // a screen opened over a held button (the chat, the palette) ends the sweep: the crosshair is no longer aimed with
        if (Minecraft.getInstance().screen != null) held = null;
        if (held != null && floating == null) {
            final Optional<PatternAim> a = heldAim(partial);
            if (held.drag().frame(pair(a), moved)) sweep(a.get(), partial);
        }
        final boolean turning = view.turning(now());
        if (deep != null) deepen(partial, turning);
        if (stale || turning || wasTurning) show(pos);
        wasTurning = turning;
        stale = false;
    }

    private boolean wasTurning;

    /** The depth follows the look; while the log turns it rests, and goes on from how the log then stands. */
    private void deepen(final float partial, final boolean turning) {
        if (turning) deep.turned = true;
        if (Minecraft.getInstance().screen != null) {
            // the screen hears the button come up, so a face being moved is let go as it was; a box waits for its press
            if (deep.push) dropDeep();
            return;
        }
        if (turning) return;
        final Vec3[] at = line(partial);
        if (deep.turned) {
            deep.turned = false;
            deep.depth = deep.depth.again(at[0], at[1], at[2]);
        } else if (deep.depth.look(at[0], at[1])) {
            stale = true;
        }
    }

    void tick() {
        tryOpen();
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        // Heddle clears its scenes when the player respawns: an editor whose block stayed is shown again
        for (final BlockPos p : loaded) if (HeddleClientApi.scenes().get(SCENE, identity(p)).isEmpty()) show(p);
        if (pos == null || mc.player == null) return;
        final Optional<PatternEditor.Entity> e = entity();
        if (e.isEmpty() || mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > LEAVE || !PatternServer.may(mc.player)) {
            leave();
            return;
        }
        flush();
        if (sentAt != 0 && System.currentTimeMillis() - sentAt > ANSWER_MILLIS) answered(e.get(), true);
    }

    // ---- what Heddle draws -----------------------------------------------------------------------------------------

    private static TargetIdentity identity(final BlockPos at) {
        final Level l = level();
        return TargetIdentity.of(SCENE, l == null ? Level.OVERWORLD : l.dimension(), new TargetId.AtBlock(at));
    }

    /** Puts an editor's scene: the log and any floating piece while it is edited here, else the pattern as the server has it. */
    private void show(final BlockPos at) {
        final Optional<PatternEditor.Entity> e = level() == null ? Optional.empty() : PatternEditor.at(level(), at);
        if (e.isEmpty()) return;
        final List<Drawing> out = new ArrayList<>();
        if (!at.equals(pos)) {
            out.add(new Drawing.Body("log", anchor(at), POSE, new CellSnapshot(at.asLong(), ++drawn, e.get().cells()), Optional.empty(), BodyLook.STRIPPED_OAK, Optional.empty()));
        } else {
            final Quaternionf q = view.at(now());
            final PropPose turned = POSE.withTurn(ViewTurn.angles(q));
            CellMask log = cells;
            if (floating != null) {
                // less what the piece was lifted from and what it covers, so no face is drawn twice in one place
                final IntArrayList less = new IntArrayList(floating.lifted());
                less.addAll(floating.placed());
                log = EditHistory.changed(cells, less, IntList.of());
                out.add(piece(at, turned));
            }
            // a face being moved shows as it will be; a selection changes no wood
            if (deep != null && deep.push && deep.act == Act.ADD) log = EditHistory.changed(cells, IntList.of(), deep.cells(cells));
            if (deep != null && deep.push && deep.act == Act.TAKE) log = EditHistory.changed(cells, deep.cells(cells), IntList.of());
            // Heddle tells a body changed by its snapshot's version alone, so this client counts its own
            if (!log.equals(lastLog)) drawn++;
            lastLog = log;
            final Optional<CellMask> guide = floating != null || selection.isEmpty() ? Optional.empty() : Optional.of(Size.LOG.mask(selection));
            out.add(new Drawing.Body("log", anchor(at), turned, new CellSnapshot(at.asLong(), drawn, log), guide, BodyLook.STRIPPED_OAK, Optional.empty()));
        }
        HeddleClientApi.scenes().put(SCENE, Scene.of(identity(at)).withDrawings(out));
    }

    /** The floating piece as a body of its own size, so what of it is off the log shows too; its own guide, so it shows through wood. */
    private Drawing.Body piece(final BlockPos at, final PropPose turned) {
        final List<Vec3i> all = floating.places();
        int x = Integer.MAX_VALUE;
        int y = Integer.MAX_VALUE;
        int z = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE;
        int y1 = Integer.MIN_VALUE;
        int z1 = Integer.MIN_VALUE;
        for (final Vec3i c : all) {
            x = Math.min(x, c.getX());
            y = Math.min(y, c.getY());
            z = Math.min(z, c.getZ());
            x1 = Math.max(x1, c.getX());
            y1 = Math.max(y1, c.getY());
            z1 = Math.max(z1, c.getZ());
        }
        final CellGrid g = CellGrid.empty(Size.RESOLUTION, x1 - x + 1, y1 - y + 1, z1 - z + 1);
        final IntArrayList on = new IntArrayList(all.size());
        for (final Vec3i c : all) on.add(g.index(c.getX() - x, c.getY() - y, c.getZ() - z));
        g.add(on);
        final double r = 1.0 / Size.RESOLUTION;
        final PropPose own = new PropPose(turned.offset(), turned.turn(), 1F, POSE.pivot().subtract(x * r, y * r, z * r));
        return new Drawing.Body("piece", anchor(at), own, g.snapshot(), Optional.of(g.mask()), PIECE, Optional.empty());
    }

    /** What this client holds of the editor, for {@code /stint client}: nothing where none is loaded. */
    public List<String> describe() {
        final List<String> out = new ArrayList<>();
        if (loaded.isEmpty()) return out;
        out.add("pattern editors loaded " + loaded.size() + ", editing " + (pos == null ? "none" : pos.toShortString()) + (opening == null ? "" : ", opening " + opening.toShortString()));
        if (pos == null) return out;
        out.add("  " + shape + (selecting ? " select" : " edit") + ", " + cells.count() + " cells (server " + entity().map(e -> String.valueOf(e.cells().count())).orElse("?") + "), selected "
                + selection.size() + ", copied " + copied.size() + ", piece " + (floating == null ? "none" : floating.cells().size() + " (" + floating.outside() + " outside)"));
        if (deep != null) {
            out.add("  " + (deep.push ? "moving a face" : "a box") + ", " + deep.act + ", base " + deep.base.size() + " cells facing " + deep.face + ", layers " + deep.depth.layers() + " of "
                    + deep.depth.most() + (deep.depth.byWheel() ? " by the wheel" : " by the look"));
        }
        final String answer = sentTo == null ? "nothing sent yet" : "last sent " + seq + (sentTo.equals(pos) ? "" : " to the editor at " + sentTo.toShortString())
                + (heard ? ", answered" : sentAt != 0 ? ", waiting" : ", never answered (too far, no permission, or another player's came over it)");
        out.add("  " + answer + entity().map(e -> "; here the server took " + e.seq() + ", undo " + e.undos() + ", redo " + e.redos()).orElse(""));
        final Optional<Vec3[]> ray = ray(1F);
        out.add("  aim " + ray.map(r -> PatternAim.cast(cells, r[0], r[1], layer).map(a -> Size.LOG.at(a.cell()).toShortString() + " " + a.face() + (a.backstop() ? " (backstop)" : ""))
                .orElse("on the log's box, at nothing")).orElse("not on the log, or something stands before it") + layer.map(l -> ", layer " + l.axis() + " " + l.at()).orElse(""));
        return out;
    }

    // ---- what the lines show ---------------------------------------------------------------------------------------

    /** The boxes that show what a press would do, in the log's cells. */
    List<Box> preview(final float partial) {
        final List<Box> out = new ArrayList<>();
        if (pos == null || floating != null) return out;
        if (deep != null) {
            // a face taken or added shows on the log itself
            if (!deep.push || selecting) add(out, deep.cells(cells), deep.act.argb);
            return out;
        }
        if (shape == Shape.PUSH) return out;
        final Optional<Vec3[]> ray = ray(partial);
        if (first != null) {
            final IntList all = ray.map(this::between).orElse(IntList.of());
            if (shape == Shape.LINE) for (int i = 0; i < all.size(); i++) out.add(new Box(round(IntList.of(all.getInt(i))), first.act().argb));
            else if (!all.isEmpty()) out.add(new Box(round(all), first.act().argb));
            out.add(new Box(round(IntList.of(first.cell())).inflate(0.12), first.act().argb));
            return out;
        }
        if (ray.isEmpty()) return out;
        final Optional<PatternAim> aim = held != null ? heldAim(partial) : PatternAim.cast(cells, ray.get()[0], ray.get()[1], layer);
        if (aim.isEmpty()) return out;
        final PatternAim a = aim.get();
        if (shape.twoPoints()) {
            if (!a.backstop()) out.add(new Box(round(IntList.of(a.cell())), selecting ? Act.SELECT.argb : Act.TAKE.argb));
            if (!selecting) point(a, Act.ADD).ifPresent(c -> out.add(new Box(round(IntList.of(c)), Act.ADD.argb)));
            return out;
        }
        // while a button is held only what it does; else both, in their colours
        if (selecting || held == null || held.act() == Act.TAKE) add(out, cube(a, false), selecting ? Act.SELECT.argb : Act.TAKE.argb);
        if (!selecting && (held == null || held.act() == Act.ADD)) add(out, cube(a, true), Act.ADD.argb);
        return out;
    }

    /** The patch of a face to light: the one under the crosshair, or the one being moved, where it now stands. */
    Optional<Lit> lit(final float partial) {
        if (pos == null || floating != null || shape != Shape.PUSH) return Optional.empty();
        if (deep != null) {
            final IntList at = selecting ? deep.base : PatternFaces.moved(cells, deep.base, deep.face, deep.adding(), deep.depth.layers());
            return Optional.of(new Lit(at, deep.face, deep.act.argb));
        }
        return ray(partial).flatMap(this::onWood).map(a -> new Lit(PatternFaces.patch(cells, a.cell(), a.face()), a.face(), selecting ? Act.SELECT.argb : PATCH));
    }

    private static void add(final List<Box> out, final IntList all, final int argb) {
        if (!all.isEmpty()) out.add(new Box(round(all), argb));
    }

    /** The box round some cells. */
    private static AABB round(final IntList all) {
        AABB b = null;
        for (int i = 0; i < all.size(); i++) {
            final Vec3i c = Size.LOG.at(all.getInt(i));
            final AABB one = new AABB(c.getX(), c.getY(), c.getZ(), c.getX() + 1, c.getY() + 1, c.getZ() + 1);
            b = b == null ? one : b.minmax(one);
        }
        return b;
    }

    /** The layers and cells of a box or a face being moved, for the status. */
    Optional<int[]> layered() {
        return deep == null ? Optional.empty() : Optional.of(new int[] {deep.depth.layers(), deep.cells(cells).size()});
    }

    /** How many cells the line or plane being drawn has, for the status. */
    int spanned() {
        return first == null ? 0 : ray(1F).map(this::between).orElse(IntList.of()).size();
    }

    /** A turn of the log's view, kept while a piece floats too. */
    void turnView(final Direction about, final int quarters) {
        view.turn(about, quarters, now());
        stale = true;
    }

    /** The level way the player faces. */
    static Direction facing() {
        return Minecraft.getInstance().player.getDirection();
    }
}
