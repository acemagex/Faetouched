package dev.acemagex.heddle.scene;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.BodyLook;
import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellReplay;
import dev.acemagex.heddle.api.CellWorld;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickMode;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetIdentity;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * The carving test round's server half (0.13.0, api-sketch-0.13.md, section 10; suite/heddle/docs/testing.md, the
 * carving section), only under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on}): {@code /heddle test carve} places a workpiece (a body of cells
 * with the trial's placeholder staff as its guide) at a block, riding an entity, or as the walkable test block; each
 * workpiece's grid is held here and sent to every player watching it, whole once and then by changes
 * ({@code heddle:test_carve}); the pick handler replays each held sample's chips with {@link CellReplay} and the cube rule
 * ({@link CarveCube}), Heddle's stand-in for Stint's step: no staff cell is refused, and the first chip that takes one
 * says once in chat that the staff is ruined (the author's answer 94 "A", any staff cell lost; carving goes on). A log of
 * what was sent and counts of what was kept and refused serve {@code status} and the test world's rows (H25). Server
 * thread only. Internal.
 */
public final class TestCarve implements PickHandler {

    /** The carve test's scene ID, on both sides; also its pick handler's. */
    public static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath("heddle", "test_carve");
    /** The body's key in every carve test scene. */
    public static final String KEY = "workpiece";
    /** The test handler's bounds (api-sketch-0.13.md, 7.3): a chip within 4 cells of its sample's hit, at most 200 chips a second. */
    public static final CellReplay.ReplayLimits LIMITS = new CellReplay.ReplayLimits(4, 200);
    private static final PickInput HOLD_ATTACK = new PickInput(Set.of(PickButton.ATTACK), PickMode.HOLD);

    private static TestCarve instance;

    /** The one instance, made when the test switch registers it; null otherwise (the rows read it). */
    public static TestCarve instance() {
        return instance;
    }

    /** One workpiece: where it is, its grid (the block entity's own for the test block), its guide, and who sees it. */
    public static final class Workpiece {
        final TargetIdentity target;
        final ServerLevel level;
        final Anchor at;
        final PropPose pose;
        final BlockPos block;
        final UUID entity;
        CellGrid grid;
        final CellMask guide;
        final Set<UUID> watchers = new LinkedHashSet<>();
        final Map<String, CellReplay.StrokeTally> tallies = new LinkedHashMap<>();
        final Map<CellReplay.Reason, Integer> refused = new EnumMap<>(CellReplay.Reason.class);
        int chipsKept;
        int guideLost;
        boolean ruined;
        /** Started roughed down near the staff ({@code rough}, 0.14.0): reset makes it so again. */
        boolean rough;

        Workpiece(final TargetIdentity target, final ServerLevel level, final Anchor at, final PropPose pose, final BlockPos block, final UUID entity,
                  final CellGrid grid, final CellMask guide) {
            this.target = target;
            this.level = level;
            this.at = at;
            this.pose = pose;
            this.block = block;
            this.entity = entity;
            this.grid = grid;
            this.guide = guide;
        }

        public CellGrid grid() {
            sync();
            return grid;
        }

        /**
         * The test block's grid, read live from its block entity: after its chunk reloads, the block entity holds a new
         * grid object read from its save, so a workpiece must never keep the old one (a review of 76ecc86f, finding 3 c).
         */
        void sync() {
            if (block != null && level.isLoaded(block) && level.getBlockEntity(block) instanceof TestWorkpiece.Entity be) grid = be.grid();
        }

        public TargetIdentity target() {
            return target;
        }

        public CellMask guide() {
            return guide;
        }

        /** Where its grid is in the world now (the server's own reading, as the pick handler takes it). */
        public Optional<CellWorld> where() {
            return HeddleApi.targets().cellWorld(level.getServer(), target, at, pose, grid.resolution());
        }

        public int refused(final CellReplay.Reason r) {
            return refused.getOrDefault(r, 0);
        }

        public int chipsKept() {
            return chipsKept;
        }

        public int guideLost() {
            return guideLost;
        }

        public boolean ruined() {
            return ruined;
        }

        Scene scene() {
            return Scene.of(target).withDrawings(List.of(new Drawing.Body(KEY, at, pose, grid.snapshot(), Optional.of(guide), BodyLook.STRIPPED_OAK,
                    Optional.of(HOLD_ATTACK))));
        }
    }

    private final Map<TargetIdentity, Workpiece> live = new LinkedHashMap<>();
    /** What was sent, newest last: "whole <player> v<version>", "change <player> v<from>-<to>", "gone <player>" (the rows read it). */
    private final List<String> log = new ArrayList<>();

    public TestCarve() {
        instance = this;
    }

    public List<String> log() {
        return List.copyOf(log);
    }

    public Optional<Workpiece> workpiece(final TargetIdentity t) {
        return Optional.ofNullable(live.get(t));
    }

    public List<Workpiece> workpieces() {
        return List.copyOf(live.values());
    }

    // ---------------------------------------------------------------- commands

    public void register(final CommandDispatcher<CommandSourceStack> d) {
        dev.acemagex.heddle.command.CommandPaths.underTest(d, 2, "heddlecarve", Commands.literal("carve").requires(s -> s.hasPermission(2))
                .then(Commands.literal("here").executes(c -> here(c, false, false))
                        .then(Commands.literal("block").executes(c -> here(c, false, false))
                                .then(Commands.literal("rough").executes(c -> here(c, false, true))))
                        .then(Commands.literal("log").executes(c -> here(c, true, false))
                                .then(Commands.literal("rough").executes(c -> here(c, true, true)))))
                .then(Commands.literal("ride").executes(c -> ride(c, false, false))
                        .then(Commands.literal("block").executes(c -> ride(c, false, false))
                                .then(Commands.literal("rough").executes(c -> ride(c, false, true))))
                        .then(Commands.literal("log").executes(c -> ride(c, true, false))
                                .then(Commands.literal("rough").executes(c -> ride(c, true, true)))))
                .then(Commands.literal("block").executes(this::block))
                .then(Commands.literal("reset").executes(this::reset))
                .then(Commands.literal("clear").executes(this::clear))
                .then(Commands.literal("status").executes(this::status)));
    }

    private int here(final CommandContext<CommandSourceStack> c, final boolean log2, final boolean rough) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final HitResult hit = player.pick(player.blockInteractionRange(), 1F, false);
        if (!(hit instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) return fail(c, "Look at a block face first.");
        final BlockPos air = b.getBlockPos().relative(b.getDirection());
        final ServerLevel level = player.serverLevel();
        if (!level.isEmptyBlock(air) || (log2 && !level.isEmptyBlock(air.above()))) return fail(c, "The body needs " + (log2 ? "two air blocks" : "an air block") + " there.");
        final Workpiece w = place(level, air, null, log2, facing(player, air), rough);
        return ok(c, "A " + (log2 ? "log" : "block") + (rough ? " roughed down near the staff" : "") + " to carve at " + air.toShortString() + " (grid " + Long.toHexString(w.grid.id()) + ").");
    }

    private int ride(final CommandContext<CommandSourceStack> c, final boolean log2, final boolean rough) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final Vec3 eye = player.getEyePosition();
        final Vec3 look = player.getLookAngle();
        final Optional<Entity> found = player.serverLevel().getEntities(player, new AABB(eye, eye).inflate(8), e -> !e.isSpectator()).stream()
                .filter(e -> e.getBoundingBox().inflate(0.3).clip(eye, eye.add(look.scale(8))).isPresent())
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(eye)));
        if (found.isEmpty()) return fail(c, "Look at an entity within 8 blocks first.");
        final Entity e = found.get();
        final Workpiece w = ride(player.serverLevel(), e, log2, rough);
        return ok(c, "A " + (log2 ? "log" : "block") + (rough ? " roughed down near the staff" : "") + " to carve riding " + e.getName().getString() + " (grid " + Long.toHexString(w.grid.id()) + ").");
    }

    private int block(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final HitResult hit = player.pick(player.blockInteractionRange(), 1F, false);
        if (!(hit instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) return fail(c, "Look at a block face first.");
        final BlockPos air = b.getBlockPos().relative(b.getDirection());
        if (!player.serverLevel().isEmptyBlock(air)) return fail(c, "The test block needs an air block there.");
        placeBlock(player.serverLevel(), air);
        return ok(c, "The walkable carved test block at " + air.toShortString() + ": carve it, then walk into its hollows and stand on its cells.");
    }

    private int reset(final CommandContext<CommandSourceStack> c) {
        for (final Workpiece w : List.copyOf(live.values())) {
            final CellGrid fresh = w.rough ? roughGrid(w.grid.ny()) : CellGrid.full(w.grid.resolution(), w.grid.nx(), w.grid.ny(), w.grid.nz());
            if (w.block != null && w.level.getBlockEntity(w.block) instanceof TestWorkpiece.Entity be) be.setGrid(fresh);
            w.grid = fresh;
            w.ruined = false;
            w.guideLost = 0;
            w.chipsKept = 0;
            w.refused.clear();
            for (final ServerPlayer p : watchers(w)) sendWhole(w, p);
        }
        return ok(c, "Every workpiece whole again (a new grid each).");
    }

    private int clear(final CommandContext<CommandSourceStack> c) {
        clearAll();
        return ok(c, "Every carve test workpiece removed.");
    }

    /**
     * Every workpiece removed (its watchers told, its test block taken away), the stand-ins and the log forgotten: H25's
     * cleanup, and the server's stop, so nothing of a closed world's levels carries into the next one in single player
     * (a review of 76ecc86f, findings 2 and 3 a).
     */
    public void clearAll() {
        for (final Workpiece w : List.copyOf(live.values())) remove(w);
        forget();
    }

    /** The server stopped: everything forgotten, the world untouched (its levels are closing). */
    public void forget() {
        live.clear();
        standIns.clear();
        log.clear();
    }

    private int status(final CommandContext<CommandSourceStack> c) {
        if (live.isEmpty()) return ok(c, "No workpiece. /heddle test carve here, ride or block.");
        for (final Workpiece w : live.values()) {
            w.sync();
            c.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                    "[heddlecarve] %s: %d of %d cells left, grid %s v%d, %d chips kept, refused %s, staff cells lost %d%s, %d watching",
                    w.block != null ? "block " + w.block.toShortString() : w.entity != null ? "riding " + w.entity : "at " + w.target.asKey(),
                    w.grid.solidCount(), w.grid.size(), Long.toHexString(w.grid.id()), w.grid.version(), w.chipsKept, w.refused, w.guideLost,
                    w.ruined ? " (ruined)" : "", w.watchers.size())), false);
        }
        return 1;
    }

    // ---------------------------------------------------------------- placing (public for the rows)

    /** A workpiece standing in an air block (or two, a log), anchored on the top face of the block under it, its front turned by {@code yaw}. */
    public Workpiece place(final ServerLevel level, final BlockPos air, final BlockPos testBlock, final boolean log2, final float yaw) {
        return place(level, air, testBlock, log2, yaw, false);
    }

    /**
     * The same, {@code rough}: its grid starts as only the column round the staff (its bounds and one cell more, its full
     * height; 0.14.0, B-183), so carving starts near the staff. The test block is never rough.
     */
    public Workpiece place(final ServerLevel level, final BlockPos air, final BlockPos testBlock, final boolean log2, final float yaw, final boolean rough) {
        final TargetIdentity target = TestScenes.atBlock(level.dimension(), air);
        final Anchor at = new Anchor.Face(air.below(), Direction.UP, 0.5F, 0.5F);
        final PropPose pose = PropPose.DEFAULT.withTurn(new Vector3f(0, yaw, 0));
        final int ny = log2 ? 32 : 16;
        final boolean r = rough && testBlock == null;
        final CellGrid grid = testBlock != null && level.getBlockEntity(testBlock) instanceof TestWorkpiece.Entity be ? be.grid()
                : r ? roughGrid(ny) : CellGrid.full(16, 16, ny, 16);
        final Workpiece w = new Workpiece(target, level, at, pose, testBlock, null, grid, CarveCube.staff(16, 16, ny, 16).mask());
        w.rough = r;
        return start(w);
    }

    /** A workpiece riding an entity, on top of it. */
    public Workpiece ride(final ServerLevel level, final Entity e, final boolean log2) {
        return ride(level, e, log2, false);
    }

    /** The same, roughed down near the staff when {@code rough} (0.14.0). */
    public Workpiece ride(final ServerLevel level, final Entity e, final boolean log2, final boolean rough) {
        final TargetIdentity target = TestScenes.onEntity(e.getUUID());
        final Anchor at = new Anchor.EntityPoint(e.getUUID(), -1, new Vec3(0, e.getBbHeight(), 0), new Vec3(0, 1, 0));
        final int ny = log2 ? 32 : 16;
        final Workpiece w = new Workpiece(target, level, at, PropPose.DEFAULT, null, e.getUUID(), rough ? roughGrid(ny) : CellGrid.full(16, 16, ny, 16),
                CarveCube.staff(16, 16, ny, 16).mask());
        w.rough = rough;
        return start(w);
    }

    /** A rough start: the staff's column and one cell round it. */
    private static CellGrid roughGrid(final int ny) {
        return CarveCube.rough(CarveCube.staff(16, 16, ny, 16), 1);
    }

    /** The walkable test block at an air block, and a workpiece drawing it. */
    public Workpiece placeBlock(final ServerLevel level, final BlockPos air) {
        level.setBlockAndUpdate(air, TestWorkpiece.block().defaultBlockState());
        return place(level, air, air, false, 0F);
    }

    private Workpiece start(final Workpiece w) {
        final Workpiece old = live.put(w.target, w);
        if (old != null) sendGone(old);
        for (final ServerPlayer p : w.level.getChunkSource().chunkMap.getPlayers(new ChunkPos(BlockPos.containing(position(w))), false)) watch(w, p);
        return w;
    }

    private static Vec3 position(final Workpiece w) {
        if (w.entity != null) {
            final Entity e = w.level.getEntity(w.entity);
            if (e != null) return e.position();
        }
        return HeddleApi.targets().position(w.level.getServer(), w.target, w.at).orElse(Vec3.ZERO);
    }

    private void remove(final Workpiece w) {
        live.remove(w.target);
        sendGone(w);
        if (w.block != null && w.level.getBlockEntity(w.block) instanceof TestWorkpiece.Entity) w.level.removeBlock(w.block, false);
    }

    // ---------------------------------------------------------------- watchers

    /** A player starts watching a workpiece (placed near them, or a chunk or entity they start tracking): it is sent whole. */
    public void watch(final Workpiece w, final ServerPlayer p) {
        w.watchers.add(p.getUUID());
        if (p instanceof net.neoforged.neoforge.common.util.FakePlayer) standIns.put(p.getUUID(), p);
        sendWhole(w, p);
    }

    /** A chunk a player starts watching: every workpiece standing in it. */
    public void onChunkWatch(final ServerPlayer p, final ServerLevel level, final ChunkPos chunk) {
        for (final Workpiece w : live.values()) {
            if (w.level == level && w.entity == null && new ChunkPos(BlockPos.containing(position(w))).equals(chunk)) watch(w, p);
        }
    }

    /** An entity a player starts tracking: the workpiece riding it. */
    public void onStartTracking(final ServerPlayer p, final Entity e) {
        for (final Workpiece w : live.values()) if (e.getUUID().equals(w.entity)) watch(w, p);
    }

    /** A client's change did not apply: it gets the whole workpiece again. */
    public void onAsk(final ServerPlayer p, final TargetIdentity t) {
        final Workpiece w = live.get(t);
        if (w != null) sendWhole(w, p);
    }

    /** Test stand-ins watching (not in the player list): kept by object, so the rows can watch the sending. */
    private final Map<UUID, ServerPlayer> standIns = new LinkedHashMap<>();

    private List<ServerPlayer> watchers(final Workpiece w) {
        final List<ServerPlayer> out = new ArrayList<>();
        for (final UUID u : w.watchers) {
            ServerPlayer p = w.level.getServer().getPlayerList().getPlayer(u);
            if (p == null) p = standIns.get(u);
            if (p != null) out.add(p);
        }
        return out;
    }

    private void sendWhole(final Workpiece w, final ServerPlayer p) {
        w.sync();
        log.add("whole " + p.getScoreboardName() + " v" + w.grid.version());
        send(p, new ScenePayloads.TestCarve(w.target, Optional.of(w.scene()), Optional.empty()));
    }

    private void sendChange(final Workpiece w, final CellChanges c) {
        for (final ServerPlayer p : watchers(w)) {
            log.add("change " + p.getScoreboardName() + " v" + c.from() + "-" + c.to());
            send(p, new ScenePayloads.TestCarve(w.target, Optional.empty(), Optional.of(c)));
        }
    }

    private void sendGone(final Workpiece w) {
        for (final ServerPlayer p : watchers(w)) {
            log.add("gone " + p.getScoreboardName());
            send(p, new ScenePayloads.TestCarve(w.target, Optional.empty(), Optional.empty()));
        }
    }

    private static void send(final ServerPlayer p, final ScenePayloads.TestCarve payload) {
        // a test stand-in has no real connection: it is logged, never sent to (the rows read the log)
        if (p instanceof net.neoforged.neoforge.common.util.FakePlayer) return;
        if (p.connection != null && p.connection.hasChannel(ScenePayloads.TestCarve.TYPE)) PacketDistributor.sendToPlayer(p, payload);
    }

    // ---------------------------------------------------------------- the pick handler

    @Override
    public void picked(final PickEvent event) {
        final PickReport r = event.report();
        final Workpiece w = live.get(r.target());
        if (w == null || !r.volume().equals(KEY)) return;
        final String stroke = event.player().getUUID() + "#" + r.stroke();
        if (r.phase() == PickPhase.RELEASE || r.phase() == PickPhase.CANCEL) {
            w.tallies.remove(stroke);
            return;
        }
        if (r.phase() != PickPhase.SAMPLES) return;
        final Optional<CellWorld> where = HeddleApi.targets().cellWorld(w.level.getServer(), w.target, w.at, w.pose, w.grid.resolution());
        if (where.isEmpty()) return;
        final CellReplay.StrokeTally tally = w.tallies.computeIfAbsent(stroke, k -> new CellReplay.StrokeTally());
        final double reach = reach(new dev.acemagex.heddle.api.ReachQuery(event.player(), r.scene(), r.target()));
        for (final PickSample s : r.samples()) {
            if (s.chips().isEmpty()) continue;
            replay(w, event.player(), s, where.get(), event.player().getEyePosition(), reach, tally);
        }
    }

    /** Replays one sample's chips on a workpiece and tells the watchers (public for the rows, which hand it forged samples). */
    public CellReplay.Replayed replay(final Workpiece w, final ServerPlayer player, final PickSample s, final CellWorld where, final Vec3 eye, final double reach,
                                     final CellReplay.StrokeTally tally) {
        w.sync();
        final CellReplay.Replayed done = CellReplay.replay(w.grid, s, where, eye, reach, LIMITS, tally, chip -> CarveCube.cells(w.grid, chip));
        for (final CellReplay.Refusal f : done.refused()) w.refused.merge(f.reason(), 1, Integer::sum);
        w.chipsKept += s.chips().size() - done.refused().size();
        if (done.changes().isEmpty()) return done;
        if (w.block != null && w.level.getBlockEntity(w.block) instanceof TestWorkpiece.Entity be) be.refresh();
        int staff = 0;
        for (int i = 0; i < done.changes().removed().size(); i++) if (w.guide.has(done.changes().removed().getInt(i))) staff++;
        w.guideLost += staff;
        if (staff > 0 && !w.ruined) {
            w.ruined = true;
            final Component line = Component.literal("[heddlecarve] The staff is ruined: " + w.guideLost + " of its cells were chipped away. (Heddle's stand-in for Stint's rule; carving goes on, /heddle test carve reset makes it whole.)");
            if (player != null) player.sendSystemMessage(line);
        }
        sendChange(w, done.changes());
        return done;
    }

    /**
     * A held sample carrying chips, its hit the given cell, for the rows (built here: KubeJS's Rhino takes a script's
     * {@code new Anchor.Face(pos, face, 0.5, 0.5)} for a wrapped Vec3 overload and throws past the script's catch).
     */
    public static PickSample sample(final int hitCell, final List<dev.acemagex.heddle.api.CellChip> chips) {
        return new PickSample(Optional.of(new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F)), Direction.UP, hitCell, 100, chips);
    }

    /** A chip of a size at a cell's index and face, centred (for the rows; one signature, so Rhino cannot pick a Vec3 overload). */
    public static dev.acemagex.heddle.api.CellChip chipAt(final int cell, final Direction face, final int size) {
        return new dev.acemagex.heddle.api.CellChip(cell, face, CarveCube.tag(size, 0.5, 0.5));
    }

    /** A plane at a cell's index and face (for the rows, 0.14.0): the whole layer through it. */
    public static dev.acemagex.heddle.api.CellChip planeAt(final int cell, final Direction face) {
        return new dev.acemagex.heddle.api.CellChip(cell, face, CarveCube.PLANE);
    }

    /** The test cut used by the rows: a column of cells removed straight through a workpiece (as many chips would). */
    public CellChanges carveColumn(final Workpiece w, final int x, final int z, final int width) {
        w.sync();
        final IntArrayList cells = new IntArrayList();
        for (int y = 0; y < w.grid.ny(); y++) for (int dz = 0; dz < width; dz++) for (int dx = 0; dx < width; dx++) {
            final int i = w.grid.index(x + dx, y, z + dz);
            if (i >= 0) cells.add(i);
        }
        final CellChanges c = w.grid.remove(cells);
        if (w.block != null && w.level.getBlockEntity(w.block) instanceof TestWorkpiece.Entity be) be.refresh();
        if (!c.isEmpty()) sendChange(w, c);
        return c;
    }

    /** The yaw that turns a workpiece's front (+z of its frame) toward the player, snapped to a quarter turn. */
    private static float facing(final ServerPlayer p, final BlockPos air) {
        final Vec3 d = p.position().subtract(Vec3.atBottomCenterOf(air));
        final Vec3 u = dev.acemagex.heddle.api.AnchorFrames.uAxis(Direction.UP);
        final Vec3 v = dev.acemagex.heddle.api.AnchorFrames.vAxis(Direction.UP);
        final double yaw = Math.toDegrees(Math.atan2(d.dot(u), d.dot(v)));
        return (float) (Math.round(yaw / 90.0) * 90.0);
    }

    private static int ok(final CommandContext<CommandSourceStack> c, final String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int fail(final CommandContext<CommandSourceStack> c, final String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }
}
