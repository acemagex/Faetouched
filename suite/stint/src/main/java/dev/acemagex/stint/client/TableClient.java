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
import dev.acemagex.stint.table.TablePicks;
import dev.acemagex.stint.table.TracingTableEntity;
import dev.acemagex.stint.table.Way;
import dev.acemagex.stint.work.HalfWorked;
import java.util.ArrayList;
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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What lies on tracing tables, as this client shows it (0.31.0, docs/tracing-table.md): the piece as a body of cells that eases from one
 * quarter turn to the next, the lines of its sides that are done, and, for a player who stands before it and looks at it, the four
 * arrows that turn it. The line to trace is {@link TraceClient}'s. Client thread only.
 */
final class TableClient implements SceneListener {

    static final TableClient INSTANCE = new TableClient();
    static final ResourceLocation SCENE = TablePicks.SCENE;

    private static final PickInput CLICK = PickInput.click(PickButton.USE);
    /** Blocks from the eye to the piece's middle within which it can be worked. */
    private static final double NEAR = 5;
    /** How far beside the piece a look still counts as at it: its arrows stand there. */
    private static final double BESIDE = 0.55;
    /** An arrow's half size, and how far from the piece it stands. */
    private static final double ARROW = 0.07;
    private static final double GAP = 0.2;
    private static final int ARROW_COLOUR = 0xC0E6D7B0;
    private static final int ARROW_AIMED = 0xFFFFC832;

    private record Place(ResourceKey<Level> dimension, BlockPos pos) { }

    /** One table that is loaded here with something on it. */
    private static final class Shown {
        final ClientLevel level;
        final BlockPos pos;
        PieceShape shape;
        Lie lie;
        Direction toward;
        List<Finished> finished;
        Vec3 middle;
        int side;
        /** Heddle tells a body changed by its snapshot's version alone. */
        int version;
        final Quaternionf from = new Quaternionf();
        double started = Double.NEGATIVE_INFINITY;
        /** What the scene was last put with: whether the piece and its arrows can be clicked, and which arrow is aimed at. */
        boolean clicks;
        boolean arrows;
        Way aimed;
        SceneHandle scene;

        Shown(final ClientLevel level, final BlockPos pos) {
            this.level = level;
            this.pos = pos;
        }

        boolean turning(final double now) {
            return now - started < ViewTurn.EASE;
        }

        Quaternionf at(final double now) {
            final Quaternionf to = lie.rotation();
            if (!turning(now)) return to;
            final double t = Math.max(0, (now - started) / ViewTurn.EASE);
            return new Quaternionf(from).slerp(to, (float) (t * t * (3 - 2 * t)));
        }

        /** How far the piece reaches from its middle along a way of the world, at rest. */
        double reach(final Direction d) {
            final Direction own = lie.inPiece(d);
            final Vec3 half = shape.middle();
            return own.getAxis() == Direction.Axis.X ? half.x : own.getAxis() == Direction.Axis.Y ? half.y : half.z;
        }

        AABB box() {
            final Vec3 half = new Vec3(reach(Direction.EAST), reach(Direction.UP), reach(Direction.SOUTH));
            return new AABB(middle.subtract(half), middle.add(half));
        }

        Place place() {
            return new Place(level.dimension(), pos);
        }
    }

    /** Of every level this client holds: with a portals mod that is more than the player's own. */
    private final Map<Place, Shown> tables = new HashMap<>();
    /** The table this player works at, else the one they look at; null for none. */
    private Shown subject;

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
            s.started = now();
        }
        if (!shape.equals(s.shape)) s.version++;
        s.shape = shape;
        s.lie = table.lie();
        s.toward = table.toward();
        s.finished = table.finished();
        s.side = table.side();
        s.middle = table.middle(shape);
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
            if (mine(s, player.getUUID())) return s;
            final AABB near = s.box().inflate(BESIDE, 0.1, BESIDE);
            final double d = near.contains(eye) ? 0 : near.clip(eye, end).map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
            if (d < least) {
                best = s;
                least = d;
            }
        }
        return best;
    }

    /** Whether the player stands before the side that is turned to the worker. */
    private static boolean before(final Shown s, final LocalPlayer player) {
        final Vec3 to = player.position().subtract(Vec3.atBottomCenterOf(s.pos));
        return Direction.getNearest(to.x, 0, to.z) == s.toward;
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
            final boolean tracing = mine(s, player.getUUID()) && before(s, player) && !lifting;
            final boolean clicks = !player.isSpectator() && s.middle.distanceTo(player.getEyePosition()) <= NEAR && !tracing;
            final boolean others = record(s).filter(r -> !r.holders().isEmpty() && !r.holders().contains(player.getUUID())).isPresent();
            final boolean arrows = s == subject && before(s, player) && !others && !lifting && !TraceClient.INSTANCE.stroking() && !s.turning(now());
            final Way aimed = arrows ? aimed(s, player) : null;
            // Heddle takes every scene away as a player respawns or comes to another level
            if (s.scene != null && s.scene.shown() && clicks == s.clicks && arrows == s.arrows && aimed == s.aimed) continue;
            s.clicks = clicks;
            s.arrows = arrows;
            s.aimed = aimed;
            put(s);
        }
    }

    /** Each frame: what is turning. */
    void frame() {
        if (tables.isEmpty() || !OwnView.drawn()) return;
        for (final Shown s : tables.values()) {
            if (s.level != Minecraft.getInstance().level || s.started == Double.NEGATIVE_INFINITY) continue;
            // once more when it has come to rest
            if (!s.turning(now())) s.started = Double.NEGATIVE_INFINITY;
            put(s);
        }
    }

    // ---- drawing ---------------------------------------------------------------------------------------------------

    private void put(final Shown s) {
        final Anchor.Face top = new Anchor.Face(s.pos, Direction.UP, 0.5F, 0.5F);
        final Vec3 offset = s.middle.subtract(top.world());
        final Quaternionf q = s.at(now());
        final List<Drawing> drawings = new ArrayList<>();
        drawings.add(new Drawing.Body(TablePicks.PIECE, top, new PropPose(offset, ViewTurn.angles(q), 1F, s.shape.middle()),
                new CellSnapshot(s.pos.asLong(), s.version, s.shape.cells()), Optional.empty(), s.shape.look(), s.clicks ? Optional.of(CLICK) : Optional.empty()));
        for (final Finished f : s.finished) done(s, f, q, drawings);
        final List<PickVolume> picks = new ArrayList<>();
        if (s.arrows) {
            for (final Way w : Way.values()) {
                final Vec3 at = arrow(s, w);
                drawings.add(chevron(s, w, at, w == s.aimed ? ARROW_AIMED : ARROW_COLOUR));
                picks.add(new PickVolume(w.key(), top, new PropPose(AnchorFrames.toLocal(AnchorFrames.of(top), at), new Vector3f(), 1F, Vec3.ZERO),
                        new PickShape.Box(new AABB(-ARROW * 1.3, -ARROW * 1.3, -ARROW * 1.3, ARROW * 1.3, ARROW * 1.3, ARROW * 1.3)), CLICK));
            }
        }
        s.scene = HeddleClientApi.scenes().put(SCENE, Scene.of(id(s)).withDrawings(drawings).withPicks(picks));
    }

    /** The lines of a side that is done, turning with it. */
    private static void done(final Shown s, final Finished f, final Quaternionf q, final List<Drawing> out) {
        final PieceShape.Side side = s.shape.side(f.side()).orElse(null);
        if (side == null) return;
        final Vec3 normal = turned(q, new Vec3(side.normal().getStepX(), side.normal().getStepY(), side.normal().getStepZ()));
        for (int n = 0; n < f.lines().size(); n++) {
            final List<Double> line = f.lines().get(n);
            final List<RibbonPoint> points = new ArrayList<>();
            for (int i = 0; i + 1 < line.size(); i += 2) {
                points.add(new RibbonPoint(new Anchor.Point(s.level.dimension(), s.middle.add(turned(q, side.at(line.get(i), line.get(i + 1)))), Optional.of(normal))));
            }
            out.add(new Drawing.Ribbon("done." + f.side() + "." + n, points, f.width(), f.colour(), List.of(), Layer.RIBBON));
        }
    }

    private static Vec3 turned(final Quaternionf q, final Vec3 v) {
        return new Vec3(q.transform(new Vector3f((float) v.x, (float) v.y, (float) v.z)));
    }

    // ---- the arrows ------------------------------------------------------------------------------------------------

    /**
     * Where an arrow stands, in the plane of the front side: left and right of an upright piece, the two that tip it at its right;
     * all four over one that lies across.
     */
    private static Vec3 arrow(final Shown s, final Way w) {
        final Direction right = Way.right(s.toward);
        final double wide = s.reach(right);
        final double high = s.reach(Direction.UP);
        final double x;
        final double y;
        if (wide > high) {
            x = w == Way.LEFT ? -0.25 : w == Way.RIGHT ? 0.25 : 0;
            y = high + GAP + (w == Way.UP ? 0.24 : w == Way.DOWN ? 0 : 0.12);
        } else {
            x = w == Way.LEFT ? -wide - GAP : wide + GAP;
            y = w == Way.UP ? 0.24 : w == Way.DOWN ? -0.24 : 0;
        }
        return s.middle.add(way(right, x)).add(way(Direction.UP, y)).add(way(s.toward, s.reach(s.toward)));
    }

    private static Vec3 way(final Direction d, final double by) {
        return new Vec3(d.getStepX() * by, d.getStepY() * by, d.getStepZ() * by);
    }

    /** An arrow of one bent stroke, its tip where the near side goes. */
    private static Drawing.Ribbon chevron(final Shown s, final Way w, final Vec3 at, final int colour) {
        final Direction right = Way.right(s.toward);
        final Vec3 tip = switch (w) {
            case LEFT -> way(right, -ARROW);
            case RIGHT -> way(right, ARROW);
            case UP -> way(Direction.UP, ARROW);
            case DOWN -> way(Direction.UP, -ARROW);
        };
        final Vec3 across = w == Way.LEFT || w == Way.RIGHT ? way(Direction.UP, ARROW) : way(right, ARROW);
        final List<RibbonPoint> points = new ArrayList<>();
        for (final Vec3 p : List.of(across.subtract(tip.scale(0.5)), tip.scale(0.5), across.scale(-1).subtract(tip.scale(0.5)))) {
            points.add(new RibbonPoint(new Anchor.Point(s.level.dimension(), at.add(p), Optional.of(way(s.toward, 1)))));
        }
        return new Drawing.Ribbon("arrow." + w.key(), points, 0.03F, colour, List.of(), Layer.RIBBON);
    }

    private static Way aimed(final Shown s, final LocalPlayer player) {
        final Vec3 eye = player.getEyePosition();
        final Vec3 end = eye.add(player.getViewVector(1F).scale(NEAR + 1));
        for (final Way w : Way.values()) {
            final Vec3 at = arrow(s, w);
            if (AABB.ofSize(at, ARROW * 2.6, ARROW * 2.6, ARROW * 2.6).clip(eye, end).isPresent()) return w;
        }
        return null;
    }

    // ---- words -----------------------------------------------------------------------------------------------------

    /** What is said beside a piece, and where the piece is. */
    record Words(AABB box, Component text) { }

    /** The words beside the piece looked at; empty for none. {@code use}: what the use button is called. */
    Optional<Words> words(final LocalPlayer player, final Component use) {
        final Shown s = subject;
        if (s == null || s.turning(now())) return Optional.empty();
        final boolean mine = mine(s, player.getUUID());
        if (!mine && record(s).filter(r -> !r.holders().isEmpty()).isPresent()) return Optional.empty();
        final Component text;
        if (HalfWorked.lifting(player)) text = Component.translatable("stint.words.table.lift", use);
        else if (mine && before(s, player)) text = WordsConfig.CLOSER_KNOWN.get() ? null : Component.translatable("stint.words.table.closer", TableInput.INSTANCE.closerKey());
        else if (before(s, player) && s.finished.stream().anyMatch(f -> f.side() == s.side)) text = Component.translatable("stint.words.table.done");
        else if (before(s, player) && s.shape.side(s.side).isEmpty()) text = null;
        else text = Component.translatable("stint.words.table.trace", use);
        return Optional.ofNullable(text).map(t -> new Words(s.box(), t));
    }

    /** For {@code /stint client}: each table, its side and what can be clicked. */
    List<String> describe() {
        return tables.values().stream().map(s -> "piece on the table at " + s.pos.toShortString() + ": side " + s.side + " to the " + s.toward + ", done " + s.finished.size()
                + (s.arrows ? ", arrows" : "") + (s.clicks ? ", clickable" : "") + (s == subject ? ", before this player" : "")).toList();
    }
}
