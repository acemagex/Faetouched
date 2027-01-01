package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.CellSnapshot;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.Sheet;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneHandle;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.StintClientApi;
import dev.acemagex.stint.pattern.ViewTurn;
import dev.acemagex.stint.table.Finished;
import dev.acemagex.stint.table.Lie;
import dev.acemagex.stint.table.PieceShape;
import dev.acemagex.stint.table.Resting;
import dev.acemagex.stint.table.TablePicks;
import dev.acemagex.stint.table.TracingTableEntity;
import dev.acemagex.stint.work.HalfWorked;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What lies on tracing tables, as this client shows it (0.31.0, docs/tracing-table.md): the piece as a body of cells that eases from one
 * quarter turn to the next, the lines of its sides that are done, and, for a player who looks at it, an arrow for each way it can be
 * turned. The line to trace is {@link TraceClient}'s. Client thread only.
 */
final class TableClient implements SceneListener {

    static final TableClient INSTANCE = new TableClient();
    static final ResourceLocation SCENE = TablePicks.SCENE;

    private static final PickInput CLICK = PickInput.click(PickButton.USE);
    /** Blocks from the eye to the piece's middle within which it can be worked. */
    private static final double NEAR = 5;
    /** How far beside the piece a look still counts as at it: its arrows are there. */
    private static final double BESIDE = 0.55;
    /** An arrow's half size, how far from the piece it lies, and how much larger it is when it is looked at. */
    private static final double ARROW = 0.06;
    private static final double GAP = 0.17;
    private static final double GROWS = 0.3;
    /** What of an arrow is clicked: a low tent over it, as a sheet, since Heddle draws a box round a box that is aimed at. */
    private static final PickShape TENT = new PickShape.Surface(Sheet.of(2, 2, 0, (u, v) -> new Vec3((u - 0.5) * ARROW * 3.2, u == 0.5 && v == 0.5 ? ARROW : 0, (v - 0.5) * ARROW * 3.2)));
    /** A side seen flatter than this (the sine of the angle) doesn't show its finished lines: they lie a hair over it and would stick out past its edge. */
    private static final double FLAT = 0.1;
    /** Seconds, the time constant with which an arrow comes, goes, grows and brightens. */
    private static final double SOFT = 0.07;
    /** Half see-through glass, and bright green when it is looked at: as the arrows of the castle's wheel. */
    private static final int GLASS = 0x99E4EEFF;
    private static final int GREEN = 0xF07CF58A;

    private record Place(ResourceKey<Level> dimension, BlockPos pos) { }

    /** One arrow: how much of it is there, how much it is looked at, both 0 to 1, and how far from the piece's middle it is. */
    private static final class Arrow {
        double there;
        double looked;
        double far;

        /** Whether it still moves. */
        boolean step(final boolean here, final boolean aimed, final double to, final double share) {
            final double was = there + looked + far;
            there = near(there, here ? 1 : 0, share);
            looked = near(looked, here && aimed ? 1 : 0, share);
            far = there == 0 || far == 0 ? to : near(far, to, share);
            return there + looked + far != was;
        }

        private static double near(final double now, final double to, final double share) {
            final double next = now + (to - now) * share;
            return Math.abs(to - next) < 0.004 ? to : next;
        }
    }

    /** One table that is loaded here with something on it. */
    private static final class Shown {
        final ClientLevel level;
        final BlockPos pos;
        PieceShape shape;
        Lie lie;
        List<Finished> finished;
        Vec3 middle;
        /** Where its middle was as the turn began: a piece tipped up lies higher. */
        Vec3 before;
        int side;
        /** Heddle tells a body changed by its snapshot's version alone. */
        int version;
        final Quaternionf from = new Quaternionf();
        double started = Double.NEGATIVE_INFINITY;
        /** What the scene was last put with: whether the piece can be clicked, which arrows can, and which of them is aimed at. */
        boolean clicks;
        List<Direction> ways = List.of();
        Direction aimed;
        /** The sides done that are seen, a bit each, as the scene was last put. */
        int seen;
        final Map<Direction, Arrow> arrows = new EnumMap<>(Direction.class);
        SceneHandle scene;

        Shown(final ClientLevel level, final BlockPos pos) {
            this.level = level;
            this.pos = pos;
        }

        boolean turning(final double now) {
            return now - started < ViewTurn.EASE;
        }

        Quaternionf at(final double now) {
            return new Quaternionf(from).slerp(lie.rotation(), (float) through(now));
        }

        Vec3 middleAt(final double now) {
            return before == null ? middle : before.lerp(middle, through(now));
        }

        /** How much of the turn is through, eased, 0 to 1. */
        private double through(final double now) {
            final double t = Math.clamp((now - started) / ViewTurn.EASE, 0.0, 1.0);
            return t * t * (3 - 2 * t);
        }

        AABB box() {
            return shape.box(lie, middle);
        }

        Place place() {
            return new Place(level.dimension(), pos);
        }
    }

    /** Of every level this client holds: with a portals mod that is more than the player's own. */
    private final Map<Place, Shown> tables = new HashMap<>();
    /** Of the tables whose piece this player looks at, the one they work at, else the nearest; null for none. */
    private Shown subject;
    private double lastFrame;

    private TableClient() {
        TracingTableEntity.clientLife = this::life;
    }

    private static double now() {
        return System.nanoTime() / 1e9;
    }

    private void life(final TracingTableEntity table, final boolean here) {
        // a contraption or a schematic keeps its blocks in a level of its own that also says it is a client's
        if (!(table.getLevel() instanceof ClientLevel level)) return;
        final Place place = new Place(level.dimension(), table.getBlockPos());
        final PieceShape shape = here ? table.shape().orElse(null) : null;
        final Shown old = tables.get(place);
        if (shape == null || table.held().isEmpty()) {
            if (old != null) remove(old);
            return;
        }
        final Shown s = old != null ? old : new Shown(level, table.getBlockPos());
        if (old != null && old.shape.equals(shape) && !old.lie.equals(table.lie())) {
            s.from.set(s.at(now()));
            s.before = s.middleAt(now());
            s.started = now();
        }
        if (!shape.equals(s.shape)) s.version++;
        s.shape = shape;
        s.lie = table.lie();
        s.finished = table.finished();
        s.side = table.side();
        s.middle = table.middle(shape, s.lie);
        tables.put(place, s);
        if (level == Minecraft.getInstance().level) put(s);   // any other once the player is there: tick()
    }

    private static TargetIdentity id(final Shown s) {
        return TargetIdentity.of(SCENE, s.level.dimension(), new TargetId.AtBlock(s.pos));
    }

    private void remove(final Shown s) {
        tables.remove(s.place());
        if (subject == s) subject = null;
        HeddleClientApi.scenes().remove(SCENE, id(s));
    }

    void clear() {
        for (final Shown s : List.copyOf(tables.values())) remove(s);
    }

    /** A level is gone, and says nothing of its blocks. */
    void unloaded(final LevelAccessor gone) {
        for (final Shown s : List.copyOf(tables.values())) if (s.level == gone) remove(s);
    }

    // ---- what the player is at -------------------------------------------------------------------------------------

    private static Optional<ClientRecord> record(final Shown s) {
        return StintClientApi.records().at(s.pos).filter(r -> !r.released());
    }

    private static boolean mine(final Shown s, final UUID player) {
        return record(s).filter(r -> r.holders().contains(player)).isPresent();
    }

    /** Whether a piece lies on the table there. */
    boolean on(final GlobalPos at) {
        return tables.values().stream().anyMatch(s -> s.pos.equals(at.pos()) && s.level.dimension().equals(at.dimension()));
    }

    /** The place of the table whose piece the keys turn. */
    Optional<BlockPos> subject() {
        return Optional.ofNullable(subject).map(s -> s.pos);
    }

    private Shown find(final LocalPlayer player) {
        final Vec3 eye = player.getEyePosition();
        final Vec3 end = eye.add(player.getViewVector(1F).scale(NEAR + 1));
        Shown best = null;
        double least = Double.MAX_VALUE;
        for (final Shown s : tables.values()) {
            if (s.level != player.level() || s.middle.distanceTo(eye) > NEAR) continue;
            final AABB near = s.box().inflate(BESIDE, 0.1, BESIDE);
            final double d = near.contains(eye) ? 0 : near.clip(eye, end).map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
            if (d == Double.MAX_VALUE) continue;
            if (mine(s, player.getUUID())) return s;
            if (d < least) {
                best = s;
                least = d;
            }
        }
        return best;
    }

    /** Where a look from an eye meets the height of the side that is up, near the piece looked at; null for nowhere. */
    Vec3 meets(final Vec3 eye, final Vec3 look) {
        final Shown s = subject;
        if (s == null || look.y > -0.05) return null;
        final double over = s.shape.side(s.side).map(f -> f.centre().dot(Vec3.atLowerCornerOf(f.normal().getNormal()))).orElse(s.shape.reach(s.lie, Direction.UP));
        final Vec3 at = eye.add(look.scale((s.middle.y + over - eye.y) / look.y));
        final AABB near = s.box().inflate(BESIDE, 0, BESIDE);
        return new Vec3(Mth.clamp(at.x, near.minX, near.maxX), at.y, Mth.clamp(at.z, near.minZ, near.maxZ));
    }

    void tick() {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer player = mc.player;
        if (player == null || mc.level == null || tables.isEmpty()) {
            subject = null;
            return;
        }
        subject = player.isSpectator() ? null : find(player);
        for (final Shown s : tables.values()) {
            if (s.level != mc.level) continue;
            final boolean lifting = HalfWorked.lifting(player);
            final boolean tracing = mine(s, player.getUUID()) && !lifting;
            final boolean clicks = !player.isSpectator() && s.middle.distanceTo(player.getEyePosition()) <= NEAR && !tracing;
            final boolean others = record(s).filter(r -> !r.holders().isEmpty() && !r.holders().contains(player.getUUID())).isPresent();
            final List<Direction> ways = s == subject && !others && !lifting && !TraceClient.INSTANCE.stroking() ? Resting.ways(s.shape, s.lie) : List.of();
            final Direction aimed = aimed(s, ways, player);
            // Heddle takes every scene away as a player respawns or comes to another level
            if (s.scene != null && s.scene.shown() && clicks == s.clicks && ways.equals(s.ways) && aimed == s.aimed) continue;
            s.clicks = clicks;
            s.ways = ways;
            s.aimed = aimed;
            put(s);
        }
    }

    /** Each frame: what is turning, and the arrows that come, go and grow. */
    void frame() {
        final double at = now();
        final double share = 1 - Math.exp(-Math.min(0.1, at - lastFrame) / SOFT);
        lastFrame = at;
        if (tables.isEmpty() || !OwnView.drawn()) return;
        for (final Shown s : tables.values()) {
            if (s.level != Minecraft.getInstance().level) continue;
            boolean moved = s.started != Double.NEGATIVE_INFINITY;
            // once more when it has come to rest
            if (moved && !s.turning(at)) s.started = Double.NEGATIVE_INFINITY;
            for (final Direction d : s.ways) s.arrows.computeIfAbsent(d, x -> new Arrow());
            for (final Map.Entry<Direction, Arrow> a : s.arrows.entrySet()) {
                moved |= a.getValue().step(s.ways.contains(a.getKey()), a.getKey() == s.aimed, s.shape.reach(s.lie, a.getKey()) + GAP, share);
            }
            if (moved || seen(s) != s.seen) put(s);
        }
    }

    private static int seen(final Shown s) {
        if (s.finished.isEmpty()) return 0;
        final Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        final Vec3 middle = s.middleAt(now());
        final Quaternionf q = s.at(now());
        int seen = 0;
        for (final Finished f : s.finished) {
            final PieceShape.Side side = s.shape.side(f.side()).orElse(null);
            if (side == null) continue;
            final Vec3 to = eye.subtract(middle.add(turned(q, side.centre())));
            if (to.normalize().dot(turned(q, Vec3.atLowerCornerOf(side.normal().getNormal()))) > FLAT) seen |= 1 << f.side();
        }
        return seen;
    }

    // ---- drawing ---------------------------------------------------------------------------------------------------

    private void put(final Shown s) {
        final Anchor.Face top = new Anchor.Face(s.pos, Direction.UP, 0.5F, 0.5F);
        final Vec3 middle = s.middleAt(now());
        final Vec3 offset = middle.subtract(top.world());
        final Quaternionf q = s.at(now());
        final List<Drawing> drawings = new ArrayList<>();
        drawings.add(new Drawing.Body(TablePicks.PIECE, top, new PropPose(offset, ViewTurn.angles(q), 1F, s.shape.middle()),
                new CellSnapshot(s.pos.asLong(), s.version, s.shape.cells()), Optional.empty(), s.shape.look(), s.clicks ? Optional.of(CLICK) : Optional.empty()));
        s.seen = seen(s);
        for (final Finished f : s.finished) if ((s.seen & 1 << f.side()) != 0) done(s, f, middle, q, drawings);
        final List<PickVolume> picks = new ArrayList<>();
        for (final Map.Entry<Direction, Arrow> e : s.arrows.entrySet()) {
            final Direction d = e.getKey();
            final Arrow a = e.getValue();
            final Vec3 at = middle.add(way(d, a.far));
            if (a.there > 0.03) drawings.add(chevron(s, d, a, at));
            if (s.ways.contains(d)) picks.add(new PickVolume(d.getSerializedName(), top, new PropPose(AnchorFrames.toLocal(AnchorFrames.of(top), at), new Vector3f(), 1F, Vec3.ZERO),
                    TENT, CLICK));
        }
        s.scene = HeddleClientApi.scenes().put(SCENE, Scene.of(id(s)).withDrawings(drawings).withPicks(picks));
    }

    /** The lines of a side that is done, turning with it. */
    private static void done(final Shown s, final Finished f, final Vec3 middle, final Quaternionf q, final List<Drawing> out) {
        final PieceShape.Side side = s.shape.side(f.side()).orElse(null);
        if (side == null) return;
        final Vec3 normal = turned(q, new Vec3(side.normal().getStepX(), side.normal().getStepY(), side.normal().getStepZ()));
        for (int n = 0; n < f.lines().size(); n++) {
            final List<Double> line = f.lines().get(n);
            final List<RibbonPoint> points = new ArrayList<>();
            for (int i = 0; i + 1 < line.size(); i += 2) {
                points.add(new RibbonPoint(new Anchor.Point(s.level.dimension(), middle.add(turned(q, side.at(line.get(i), line.get(i + 1)))), Optional.of(normal))));
            }
            out.add(new Drawing.Ribbon("done." + f.side() + "." + n, points, f.width(), f.colour(), List.of(), Layer.RIBBON));
        }
    }

    private static Vec3 turned(final Quaternionf q, final Vec3 v) {
        return new Vec3(q.transform(new Vector3f((float) v.x, (float) v.y, (float) v.z)));
    }

    // ---- the arrows ------------------------------------------------------------------------------------------------

    private static Vec3 way(final Direction d, final double by) {
        return new Vec3(d.getStepX() * by, d.getStepY() * by, d.getStepZ() * by);
    }

    /** An arrow of one bent stroke, lying level, its tip where the upper side goes. */
    private static Drawing.Ribbon chevron(final Shown s, final Direction to, final Arrow a, final Vec3 at) {
        final double half = ARROW * a.there * (1 + GROWS * a.looked);
        final Vec3 tip = way(to, half);
        final Vec3 across = way(to.getClockWise(), half);
        final List<RibbonPoint> points = new ArrayList<>();
        for (final Vec3 p : List.of(across.subtract(tip.scale(0.5)), tip.scale(0.5), across.scale(-1).subtract(tip.scale(0.5)))) {
            points.add(new RibbonPoint(new Anchor.Point(s.level.dimension(), at.add(p), Optional.of(way(Direction.UP, 1)))));
        }
        final int colour = FastColor.ARGB32.lerp((float) a.looked, GLASS, GREEN);
        return new Drawing.Ribbon("arrow." + to.getSerializedName(), points, (float) (half * 0.45), FastColor.ARGB32.color((int) (FastColor.ARGB32.alpha(colour) * a.there), colour), List.of(), Layer.RIBBON);
    }

    private static Direction aimed(final Shown s, final List<Direction> ways, final LocalPlayer player) {
        final Vec3 eye = player.getEyePosition();
        final Vec3 end = eye.add(player.getViewVector(1F).scale(NEAR + 1));
        for (final Direction d : ways) {
            final Vec3 at = s.middle.add(way(d, s.shape.reach(s.lie, d) + GAP));
            if (TENT.clip(eye.subtract(at), end.subtract(at)).isPresent()) return d;
        }
        return null;
    }

    // ---- words -----------------------------------------------------------------------------------------------------

    /** Whether this player is at work on the piece they look at, or looks closer at it: they need no click to read its words. */
    boolean atWork(final LocalPlayer player) {
        return subject != null && (mine(subject, player.getUUID()) || TableInput.INSTANCE.closer());
    }

    /** What is said beside a piece, and where the piece is. */
    record Words(AABB box, Component text) { }

    /** The words beside the piece looked at; empty for none. {@code use}: what the use button is called. Whether they may show, {@link BesideWork} says. */
    Optional<Words> words(final LocalPlayer player, final Component use) {
        final Shown s = subject;
        if (s == null || s.turning(now())) return Optional.empty();
        final boolean mine = mine(s, player.getUUID());
        if (!mine && record(s).filter(r -> !r.holders().isEmpty()).isPresent()) return Optional.empty();
        final Component text;
        if (HalfWorked.lifting(player)) text = Component.translatable("stint.words.table.lift", use);
        else if (mine) text = WordsConfig.CLOSER_KNOWN.get() ? null : Component.translatable("stint.words.table.closer", TableInput.INSTANCE.closerKey());
        else if (done(s)) text = Component.translatable("stint.words.table.all", use);
        else if (s.finished.stream().anyMatch(f -> f.side() == s.side)) text = Component.translatable("stint.words.table.done");
        else if (s.shape.side(s.side).isEmpty()) text = null;
        else text = Component.translatable("stint.words.table.trace", use);
        return Optional.ofNullable(text).map(t -> new Words(s.box(), t));
    }

    /** Whether every side on which something can be traced is done. */
    private static boolean done(final Shown s) {
        for (int n = 1; n <= Lie.COUNT; n++) {
            final int side = n;
            if (s.shape.side(side).isPresent() && s.finished.stream().noneMatch(f -> f.side() == side)) return false;
        }
        return true;
    }

    /** For {@code /stint client}: each table, its side and what can be clicked. */
    List<String> describe() {
        return tables.values().stream().map(s -> "piece on the table at " + s.pos.toShortString() + ": side " + s.side + " up, done " + s.finished.size()
                + (s.ways.isEmpty() ? "" : ", arrows " + s.ways) + (s.clicks ? ", clickable" : "") + (s == subject ? ", before this player" : "")).toList();
    }
}
