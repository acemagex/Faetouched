package dev.acemagex.stint.test;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellReplay;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.step.Carving;
import dev.acemagex.stint.step.TracePicks;
import dev.acemagex.stint.step.TraceStep;
import dev.acemagex.stint.work.Sync;
import dev.acemagex.stint.work.Workpiece;
import dev.acemagex.stint.work.WorkpiecesImpl;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.slf4j.Logger;

/**
 * Stint 0.7.0's server rows (docs/testing.md), under {@code -Dstint.test=true}: {@code /stint test row
 * <name>}. Each builds its own place on a stone floor at y 110 near the world's spawn (spawn chunks tick, so entities
 * fall), works it with a stand-in through the paths a player's picks take ({@code CarvePicks}, {@code TracePicks}, the
 * engine's touch and act), and logs {@code [stint-test] <name> ok} or {@code [stint-test] <name> FAIL <why>}; the
 * console rows in {@code suite/stint/testing/world.json} wait for those lines. A stand-in is never ticked, so it is moved
 * with {@code Entity.move}; mobs and items are real entities, ticked by the level. Internal: test only.
 */
public final class CarveRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final UUID STAND_IN = UUID.fromString("5717a7e5-0000-4000-8000-00000000c4e7");
    static final int Y = 110;
    private static final List<Pending> PENDING = new ArrayList<>();
    /** What one row leaves for the next (carve-free's workpiece for trace-body). */
    private static final Map<String, BlockPos> LEFT = new HashMap<>();
    /** The test files' staff guide (suite/stint/src/main/resources/data/stint/stint/sequence/test/carve.json). */
    static final List<int[]> STAFF = List.of(new int[] {7, 1, 7, 9, 13, 9}, new int[] {6, 13, 6, 10, 15, 10}, new int[] {6, 5, 6, 11, 6, 11});

    /** A row finishing on a later tick: its check gives null when it passes, else why not. */
    private record Pending(String row, long at, Supplier<String> check) { }

    private CarveRows() {
    }

    /** What a check answers when it has set a later one: the row is not over. */
    static final String GOING_ON = "going on";

    /** Has the row checked again {@code ticks} from now. */
    static void later(final String row, final int ticks, final Supplier<String> check) {
        PENDING.add(new Pending(row, Stint.engine().server().overworld().getGameTime() + ticks, check));
    }

    /** The most server ticks {@link #once} waits for the world to have moved. */
    private static final int PATIENCE = 400;

    /**
     * Has the row checked once the world has done what the row waits for, or after {@link #PATIENCE} server ticks all the
     * same, when the check says what is missing. For all that the game moves itself (entities, water, pistons), never a
     * fixed number of ticks: in the pack C2ME counts a chunk as loaded first and tells the game that it ticks in a task of
     * its own, which a server catching up puts off (B-197). What Stint's own engine ticks needs no such wait. The live
     * rows wait the same way with their script's {@code when}.
     */
    static void once(final String row, final BooleanSupplier done, final Supplier<String> check) {
        once(row, done, PATIENCE, check);
    }

    static void once(final String row, final BooleanSupplier done, final int left, final Supplier<String> check) {
        later(row, 1, () -> {
            if (left <= 0 || done.getAsBoolean()) return check.get();
            once(row, done, left - 1, check);
            return GOING_ON;
        });
    }

    static void ok(final String row) {
        LOG.info("[stint-test] {} ok", row);
    }

    static void fail(final String row, final String why) {
        LOG.info("[stint-test] {} FAIL {}", row, why);
    }

    /**
     * {@code place-loaded}: a place laid as a row's is still loaded two seconds later with no player near, as every later check of a
     * row needs. Laid 2,000 blocks from the spawn, where no server keeps a chunk of its own accord, so that it tests the forcing
     * alone, on a bare server too; let go once seen.
     */
    private static void placeLoaded(final ServerLevel level, final String row) {
        final BlockPos spawn = level.getSharedSpawnPos();
        final BlockPos at = lay(level, new BlockPos(spawn.getX() + 2000, Y, spawn.getZ() + 8));
        later(row, 40, () -> {
            final boolean kept = level.getChunkSource().hasChunk(at.getX() >> 4, at.getZ() >> 4);
            for (int x = (at.getX() - 3) >> 4; x <= (at.getX() + 4) >> 4; x++) for (int z = (at.getZ() - 3) >> 4; z <= (at.getZ() + 4) >> 4; z++) level.setChunkForced(x, z, false);
            return kept ? null : "the place at " + at.toShortString() + " was unloaded with nobody near: a row whose stint finishes later would never see it end";
        });
    }

    /** Runs a row by name; false when there is none. */
    public static boolean run(final ServerLevel level, final String row) {
        try {
            switch (row) {
                case "place-loaded" -> placeLoaded(level, row);
                case "carve-replay" -> replay(level, row);
                case "carve-forged" -> forged(level, row);
                case "carve-collide" -> collide(level, row);
                case "carve-ruin" -> ruin(level, row, false);
                case "remains" -> ruin(level, row, true);
                case "carve-free" -> free(level, row);
                case "carve-blocks" -> blocks(level, row);
                case "carve-blocks-ruin" -> blocksRuin(level, row);
                case "carve-wet" -> wet(level, row);
                case "carve-plane" -> plane(level, row);
                case "carve-drag" -> drag(level, row);
                case "trace-wall" -> wall(level, row);
                case "trace-body" -> body(level, row);
                // 0.8.0: the veins' new order; 0.10.0: patterns and the tall workpiece; 0.14.0: a workpiece from an item; 0.16.0: one stroke; 0.20.0: a stint repeated; 0.24.0: a tool at every chip
                default -> {
                    return VeinRows.run(level, row) || PatternRows.run(level, row) || PieceRows.run(level, row) || CraftRows.run(level, row) || StrokeRows.run(level, row)
                            || ReplayRows.run(level, row) || BeginRows.run(level, row) || FailRows.run(level, row) || ToolRows.run(level, row) || TagRows.run(level, row) || LinkRows.run(level, row) || TableRows.run(level, row);
                }
            }
        } catch (final RuntimeException ex) {
            LOG.error("Stint: row {} threw", row, ex);
            fail(row, "threw " + ex);
        }
        return true;
    }

    /** Each server tick: rows waiting on ticks are checked when their time comes. */
    public static void tick(final ServerLevel overworld) {
        if (PENDING.isEmpty()) return;
        final long now = overworld.getGameTime();
        for (final Pending p : List.copyOf(PENDING)) {
            if (now < p.at()) continue;
            PENDING.remove(p);
            final String why = p.check().get();
            if (GOING_ON.equals(why)) continue;
            if (why == null) ok(p.row());
            else fail(p.row(), why);
        }
    }

    // ---- places and the stand-in -----------------------------------------------------------------------------------

    /**
     * A row's place: an 8 by 8 stone floor at y 109 and clear air over it, in a grid of 12-block cells round the spawn. Its
     * chunks are kept loaded: a stint finishes only on a loaded target, the stand-in loads nothing, and the spawn's own chunks
     * are not kept where a mod drops them (Ksyxis, in the pack since 2026-12-17: the veins of vein-order and vein-chisel never
     * popped there). A row that unloads its own chunk forces it again itself.
     */
    static BlockPos place(final ServerLevel level, final int slot) {
        final BlockPos spawn = level.getSharedSpawnPos();
        final BlockPos at = new BlockPos(spawn.getX() - 24 + (slot % 4) * 12, Y, spawn.getZ() - 24 + (slot / 4) * 12);
        return lay(level, at);
    }

    /** The place's chunks kept loaded, then its floor and air. */
    static BlockPos lay(final ServerLevel level, final BlockPos at) {
        for (int x = (at.getX() - 3) >> 4; x <= (at.getX() + 4) >> 4; x++) for (int z = (at.getZ() - 3) >> 4; z <= (at.getZ() + 4) >> 4; z++) level.setChunkForced(x, z, true);
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-3, 0, -3), at.offset(4, 6, 4))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(4, -1, 4))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
        return at.immutable();
    }

    static FakePlayer standIn(final ServerLevel level, final Vec3 at) {
        final FakePlayer p = FakePlayerFactory.get(level, new GameProfile(STAND_IN, "stint_carver"));
        p.moveTo(at.x, at.y, at.z, 180F, 0F);
        p.getInventory().clearContent();
        return p;
    }

    /** A touch, as a right-click on the block: begins the stint, or takes it up again. */
    static Optional<RecordView> mark(final Engine e, final FakePlayer p, final BlockPos pos, final Direction face) {
        final dev.acemagex.stint.api.StintStart s = e.touch(p, new Touched.Block(pos, face, Vec3.atCenterOf(pos)));
        lastStart = switch (s) {
            case dev.acemagex.stint.api.StintStart.Refused r -> "refused: " + r.reason().getString();
            default -> s.getClass().getSimpleName();
        } + " at " + level(p).getBlockState(pos);
        return e.at(p.level().dimension(), pos);
    }

    private static ServerLevel level(final FakePlayer p) {
        return p.serverLevel();
    }

    /** The last touch's answer, for a row's failure message. */
    static String lastStart = "";

    static Optional<StepView> step(final RecordView r, final String id) {
        return r.steps().stream().filter(s -> s.id().equals(id)).findFirst();
    }

    private static boolean open(final Engine e, final ServerLevel level, final BlockPos pos, final String step) {
        return e.at(level.dimension(), pos).flatMap(r -> step(r, step)).map(StepView::state).orElse(null) == StepState.PENDING;
    }

    /** A held sample of chips at a block's face, its hit the first chip's cell. */
    static PickSample sample(final BlockPos pos, final Direction face, final List<CellChip> chips, final int millis) {
        return new PickSample(Optional.of(new Anchor.Face(pos, face, 0.5F, 0.5F)), face, chips.isEmpty() ? 0 : chips.get(0).cell(), millis, chips);
    }

    private static Workpiece.Entity entity(final ServerLevel level, final BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Workpiece.Entity e ? e : null;
    }

    /** A workpiece, marked by the stand-in two blocks to its south; empty with a failure logged when its carve step is not open. */
    private static Optional<RecordView> workpiece(final ServerLevel level, final String row, final BlockPos pos, final FakePlayer[] who) {
        WorkpiecesImpl.INSTANCE.place(level, pos);
        final FakePlayer p = standIn(level, Vec3.atBottomCenterOf(pos).add(0, 0, 2.2));
        who[0] = p;
        final Optional<RecordView> r = mark(Stint.engine(), p, pos, Direction.SOUTH);
        if (r.isEmpty() || step(r.get(), "carve").map(StepView::state).orElse(null) != StepState.PENDING) {
            fail(row, "the workpiece's stint did not reach its carve step: " + r.map(x -> x.steps().toString()).orElse("no record (" + lastStart + ")"));
            return Optional.empty();
        }
        return r;
    }

    // ---- carve-replay: chips replayed by the server, and a watcher's packet ----------------------------------------

    private static void replay(final ServerLevel level, final String row) {
        final BlockPos pos = place(level, 0);
        final FakePlayer[] who = new FakePlayer[1];
        final Optional<RecordView> r = workpiece(level, row, pos, who);
        if (r.isEmpty()) return;
        final FakePlayer p = who[0];
        final Workpiece.Entity be = entity(level, pos);
        be.packetTag();   // as a broadcast would: the changes so far are sent, the next packet holds only newer ones
        final CellGrid before = be.grid().copy();
        // a 2x2x2 chip and a 3x3x3 chip on the south face (z = 15 cells), away from the guide (x 5 to 10)
        final CellChip a = new CellChip(before.index(2, 8, 15), Direction.SOUTH, Carving.tag(2, 0.8, 0.8));
        final CellChip b = new CellChip(before.index(3, 3, 15), Direction.SOUTH, Carving.tag(3, 0.5, 0.5));
        final CellGrid expect = before.copy();
        final IntList ca = Carving.cells(expect, a);
        expect.remove(ca);
        final IntList cb = Carving.cells(expect, b);
        expect.remove(cb);
        Stint.CARVE_PICKS.replayForTest(p, r.get(), sample(pos, Direction.SOUTH, List.of(a), 100), 1);
        Stint.CARVE_PICKS.replayForTest(p, r.get(), sample(pos, Direction.SOUTH, List.of(b), 150), 1);
        final CellGrid after = be.grid();
        if (ca.size() != 8 || cb.size() != 27) {
            fail(row, "the cube rule gave " + ca.size() + " and " + cb.size() + " cells, expected 8 and 27");
            return;
        }
        if (!after.mask().equals(expect.mask()) || after.version() != before.version() + 2) {
            fail(row, "the server's grid is not the cube rule's: " + after.solidCount() + " cells at v" + after.version() + ", expected " + expect.solidCount() + " at v" + (before.version() + 2));
            return;
        }
        // a watcher holding the grid as it was brings it to the server's from the update packet's changes
        final CompoundTag pkt = be.packetTag();
        final List<CellChanges> ring = new ArrayList<>();
        for (final Tag t : pkt.getList("changes", Tag.TAG_COMPOUND)) CellChanges.CODEC.parse(NbtOps.INSTANCE, t).result().ifPresent(ring::add);
        final CellGrid watcher = before.copy();
        final List<CellChanges> applied = Sync.apply(watcher, ring, after.id(), after.version());
        if (applied == null || applied.size() != 2 || !watcher.mask().equals(after.mask())) {
            fail(row, "the update packet did not bring a watcher's grid to the server's (" + (applied == null ? "none applied" : applied.size() + " applied") + ")");
            return;
        }
        if (Sync.apply(CellGrid.full(16, 16, 16, 16), ring, after.id(), after.version()) != null) {
            fail(row, "a watcher holding another grid applied the changes");
            return;
        }
        // the block's shape follows the cells: a ray into the 3x3x3 hole meets its floor, not the block's face
        if (be.shape().equals(net.minecraft.world.phys.shapes.Shapes.block())) {
            fail(row, "the workpiece's shape is still a whole block");
            return;
        }
        ok(row);
    }

    // ---- carve-plane: one click takes the whole layer through the aimed cell (Heddle 0.14.0's planing) --------------

    private static void plane(final ServerLevel level, final String row) {
        final BlockPos pos = place(level, 9);
        final FakePlayer[] who = new FakePlayer[1];
        final Optional<RecordView> r = workpiece(level, row, pos, who);
        if (r.isEmpty()) return;
        final Workpiece.Entity be = entity(level, pos);
        final CellGrid before = be.grid().copy();
        // the south face's layer (z = 15): 256 cells, all wood (the guide runs z 6 to 10)
        final CellChip c = new CellChip(before.index(2, 8, 15), Direction.SOUTH, Carving.planeTag());
        Stint.CARVE_PICKS.replayForTest(who[0], r.get(), sample(pos, Direction.SOUTH, List.of(c), 100), 6);
        final CellGrid after = be.grid();
        final CellGrid expect = before.copy();
        expect.remove(before.layer(Direction.Axis.Z, 15));
        if (!after.mask().equals(expect.mask()) || after.version() != before.version() + 1 || before.solidCount() - after.solidCount() != 256) {
            fail(row, "a plane took " + (before.solidCount() - after.solidCount()) + " cells in " + (after.version() - before.version()) + " change(s), expected the 256 of layer z 15 in one");
            return;
        }
        ok(row);
    }

    // ---- carve-drag: a held drag at a real pace keeps every chip it shows (0.7.2, B-190) ------------------------------

    /**
     * The author's report on 0.7.1: drag-carved cells came back about half a second later, some of them. A drag down the
     * south face (cell column x 2 to 3, clear of the guide at x 6 and up), 144 frames a second for one second, 2x2x2
     * chips decided as the client decides them ({@link CarveSweep} through {@code CarveFrames}), each reported with the
     * frame before's hover (0.7.1's order, the worst a client sends), replayed through the pick path at the pace's own
     * times. Every chip the client showed is kept: none refused, the cells drawn the server's, the workpiece not ruined.
     * Then back up the face, on fresh wood, as a flick ({@link CarveSweep#FLICK}), where a chip sent with the hover of the frame before is
     * one the server refuses: since 0.12.2 no chip is taken inside the drag's own hole, which is how the slow one lost them.
     */
    private static void drag(final ServerLevel level, final String row) {
        final BlockPos pos = place(level, 11);
        final FakePlayer[] who = new FakePlayer[1];
        final Optional<RecordView> r = workpiece(level, row, pos, who);
        if (r.isEmpty()) return;
        final FakePlayer p = who[0];
        final Workpiece.Entity be = entity(level, pos);
        final Vec3 eye = p.getEyePosition().subtract(Vec3.atLowerCornerOf(pos));
        final CarveSweep.Result res = sweep(p, r.get(), be, pos, eye, new Vec3(0.135, 0.9, 1.0), new Vec3(0.19, 0.1, 1.0), 144, 1.0, 11);
        if (res.refused() > 0) {
            fail(row, res.refused() + " of " + res.chips() + " chips the client showed were refused by the server");
            return;
        }
        if (!res.agrees()) {
            fail(row, "the cells drawn part from the server's after " + res.chips() + " chips");
            return;
        }
        if (res.chips() < 8 || be.grid().solidCount() >= 16 * 16 * 16) {
            fail(row, "the drag carved too little: " + res.chips() + " chips, " + be.grid().solidCount() + " cells left");
            return;
        }
        final CarveSweep.Result flick = sweep(p, r.get(), be, pos, eye, new Vec3(0.3, 0.1, 1.0), new Vec3(0.3, 0.9, 1.0), 60, CarveSweep.FLICK, 12);
        if (flick.refused() > 0 || !flick.agrees()) {
            fail(row, flick.refused() + " of " + flick.chips() + " chips of a flick were refused by the server");
            return;
        }
        if (!open(Stint.engine(), level, pos, "carve")) {
            fail(row, "the carve step is no longer open (a guide cell taken?)");
            return;
        }
        ok(row);
    }

    private static CarveSweep.Result sweep(final FakePlayer p, final RecordView r, final Workpiece.Entity be, final BlockPos pos, final Vec3 eye, final Vec3 from, final Vec3 to,
                                           final int fps, final double seconds, final int stroke) {
        return CarveSweep.run(be.grid().copy(), eye, from, to, fps, seconds, 2, CarveSweep.Order.HOVER_BEFORE, true, CarveStep.LIMITS, pos,
                s -> {
                    final int was = Stint.CARVE_PICKS.refusedForTest(p, stroke);
                    Stint.CARVE_PICKS.replayForTest(p, r, s, stroke);
                    return Stint.CARVE_PICKS.refusedForTest(p, stroke) - was;
                },
                be::grid);
    }

    // ---- carve-forged: chips a client could forge are refused, the grid unchanged ----------------------------------

    private static void forged(final ServerLevel level, final String row) {
        final BlockPos pos = place(level, 1);
        final FakePlayer[] who = new FakePlayer[1];
        final Optional<RecordView> r = workpiece(level, row, pos, who);
        if (r.isEmpty()) return;
        final FakePlayer p = who[0];
        final Workpiece.Entity be = entity(level, pos);
        final int v = be.grid().version();
        CarveStep.TEST_REFUSED.remove(r.get().identity().asKey());
        final CellGrid g = be.grid();
        Stint.CARVE_PICKS.replayForTest(p, r.get(), sample(pos, Direction.SOUTH, List.of(new CellChip(g.index(8, 8, 8), Direction.SOUTH, 1)), 100), 2);
        Stint.CARVE_PICKS.replayForTest(p, r.get(), sample(pos, Direction.SOUTH, List.of(new CellChip(5_000, Direction.SOUTH, 1)), 120), 2);
        p.moveTo(p.getX(), p.getY(), p.getZ() + 6);
        Stint.CARVE_PICKS.replayForTest(p, r.get(), sample(pos, Direction.SOUTH, List.of(new CellChip(g.index(1, 1, 15), Direction.SOUTH, 1)), 140), 2);
        final Map<CellReplay.Reason, Integer> m = CarveStep.TEST_REFUSED.getOrDefault(r.get().identity().asKey(), Map.of());
        if (be.grid().version() != v) {
            fail(row, "a forged chip changed the grid");
            return;
        }
        if (m.getOrDefault(CellReplay.Reason.FACE_COVERED, 0) != 1 || m.getOrDefault(CellReplay.Reason.OUTSIDE, 0) != 1 || m.getOrDefault(CellReplay.Reason.OUT_OF_REACH, 0) != 1) {
            fail(row, "refusals " + m + ", expected one each of FACE_COVERED, OUTSIDE, OUT_OF_REACH");
            return;
        }
        ok(row);
    }

    // ---- carve-collide: exact to the cell, for a player, a mob and an item -----------------------------------------

    private static void collide(final ServerLevel level, final String row) {
        final BlockPos pos = place(level, 2);
        // forced, so its entities tick on a server with no player near (forced chunks tick entities); let go after the check
        final net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(pos);
        final boolean wasForced = level.getForcedChunks().contains(chunk.toLong());
        level.setChunkForced(chunk.x, chunk.z, true);
        WorkpiecesImpl.INSTANCE.place(level, pos);
        final Workpiece.Entity be = entity(level, pos);
        // the west half carved away, every row of it (x 0 to 7): a pit to the floor beside a half-block wall of cells
        final IntArrayList west = new IntArrayList();
        final CellGrid g = be.grid();
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 8; x++) west.add(g.index(x, y, z));
        be.carve(west);
        // a player walking east into it stops at the cells, half a block in, not at the block's west face
        final FakePlayer p = standIn(level, new Vec3(pos.getX() - 1.0, pos.getY(), pos.getZ() + 0.5));
        p.move(MoverType.SELF, new Vec3(1.5, 0, 0));
        final double px = p.getX() - pos.getX();
        final double want = 0.5 - p.getBbWidth() / 2;
        if (Math.abs(px - want) > 0.01) {
            fail(row, "a player walking into the carved half stopped at x " + px + " of the block, not " + want);
            return;
        }
        // a player dropped onto the cells stands on them
        final FakePlayer q = standIn(level, new Vec3(pos.getX() + 0.75, pos.getY() + 1.5, pos.getZ() + 0.5));
        q.move(MoverType.SELF, new Vec3(0, -1, 0));
        if (Math.abs(q.getY() - (pos.getY() + 1.0)) > 0.01) {
            fail(row, "a player dropped over the cells came to y " + (q.getY() - pos.getY()) + ", not 1 (the block's top)");
            return;
        }
        // an item and a mob over the pit fall to the floor; over the cells they stay on top
        final ItemEntity overPit = new ItemEntity(level, pos.getX() + 0.25, pos.getY() + 1.6, pos.getZ() + 0.5, new ItemStack(Items.STICK));
        final ItemEntity overCells = new ItemEntity(level, pos.getX() + 0.75, pos.getY() + 1.6, pos.getZ() + 0.5, new ItemStack(Items.FEATHER));
        overPit.setDeltaMovement(Vec3.ZERO);
        overCells.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(overPit);
        level.addFreshEntity(overCells);
        final Silverfish onCells = EntityType.SILVERFISH.create(level);
        onCells.goalSelector.removeAllGoals(goal -> true);
        onCells.targetSelector.removeAllGoals(goal -> true);
        onCells.moveTo(pos.getX() + 0.75, pos.getY() + 1.4, pos.getZ() + 0.5, 0, 0);
        level.addFreshEntity(onCells);
        final Silverfish inPit = EntityType.SILVERFISH.create(level);
        inPit.goalSelector.removeAllGoals(goal -> true);
        inPit.targetSelector.removeAllGoals(goal -> true);
        inPit.moveTo(pos.getX() + 0.25, pos.getY() + 1.4, pos.getZ() + 0.5, 0, 0);
        level.addFreshEntity(inPit);
        final double floor = pos.getY();
        final double top = pos.getY() + 1.0;
        final List<Entity> dropped = List.of(overPit, overCells, onCells, inPit);
        once(row, () -> dropped.stream().allMatch(e -> e.tickCount >= 40), () -> {
            final String why = String.format(java.util.Locale.ROOT, "after " + overPit.tickCount + " ticks of the first item's (heights above the floor): item over the pit %.3f (want 0), item over the cells %.3f (want 1), mob over the cells %.3f (want 1), mob over the pit %.3f (want 0)",
                    overPit.getY() - floor, overCells.getY() - floor, onCells.getY() - floor, inPit.getY() - floor);
            final boolean ok = Math.abs(overPit.getY() - floor) < 0.05 && Math.abs(overCells.getY() - top) < 0.05
                    && Math.abs(onCells.getY() - top) < 0.05 && Math.abs(inPit.getY() - floor) < 0.05;
            overPit.discard();
            overCells.discard();
            onCells.discard();
            inPit.discard();
            if (!wasForced) level.setChunkForced(chunk.x, chunk.z, false);
            return ok ? null : why;
        });
    }

    // ---- carve-ruin and remains: a guide cell chipped away -------------------------------------------------------

    private static void ruin(final ServerLevel level, final String row, final boolean remains) {
        final Engine e = Stint.engine();
        final BlockPos pos = place(level, remains ? 4 : 3);
        final FakePlayer[] who = new FakePlayer[1];
        final Optional<RecordView> r = workpiece(level, row, pos, who);
        if (r.isEmpty()) return;
        final FakePlayer p = who[0];
        Stint.takeRefusalForTest(p.getScoreboardName());
        final CellGrid g = entity(level, pos).grid();
        final java.util.concurrent.atomic.AtomicReference<dev.acemagex.stint.work.Workpiece.Next> told = new java.util.concurrent.atomic.AtomicReference<>();
        FailRows.listen(() -> told.set(PieceRows.told(level, pos)));
        // a 3x3x3 tunnel straight in from the south at the ring's height (y 5): z 15 to 13, then 12 to 10, which takes the ring (z 6 to 10)
        Stint.CARVE_PICKS.replayForTest(p, r.get(), sample(pos, Direction.SOUTH, List.of(new CellChip(g.index(8, 5, 15), Direction.SOUTH, Carving.tag(3, 0.5, 0.5))), 100), 3);
        if (e.at(level.dimension(), pos).isEmpty()) {
            fail(row, "the first chip, all wood, ended the stint");
            return;
        }
        Stint.CARVE_PICKS.replayForTest(p, r.get(), sample(pos, Direction.SOUTH, List.of(new CellChip(g.index(8, 5, 12), Direction.SOUTH, Carving.tag(3, 0.5, 0.5))), 200), 3);
        if (e.at(level.dimension(), pos).isPresent()) {
            fail(row, "a chip taking guide cells did not end the stint");
            return;
        }
        if (told.get() != dev.acemagex.stint.work.Workpiece.Next.NOTHING) {
            fail(row, "clients are told " + told.get() + " of a ruined piece");
            return;
        }
        final String said = FailRows.said(r.get().identity().asKey()).orElse("nothing");
        if (!said.equals("stint.failed.carve")) {
            fail(row, "the player reads " + said + " of a guide cut into");
            return;
        }
        final String refusal = Stint.takeRefusalForTest(p.getScoreboardName());
        if (!"none".equals(refusal)) {
            fail(row, "the stand-in was told something before the ruin: " + refusal);
            return;
        }
        if (!remains) {
            ok(row);
            return;
        }
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("stint", TestRemains.NAME);
        int held = 0;
        for (final ItemStack st : p.getInventory().items) if (!st.isEmpty() && BuiltInRegistries.ITEM.getKey(st.getItem()).equals(id)) held += st.getCount();
        // one stack of one, doubled by the test file's remains.run (stint:test_double) before it is given
        if (held != 2) {
            fail(row, "the stand-in holds " + held + " " + id + ", expected 2 (one, doubled by remains.run)");
            return;
        }
        if (Workpiece.is(level.getBlockState(pos))) {
            fail(row, "the ruined workpiece was not consumed");
            return;
        }
        ok(row);
    }

    // ---- carve-free: every cell outside the guide chipped away, the step passes -----------------------------------

    private static void free(final ServerLevel level, final String row) {
        final Engine e = Stint.engine();
        final BlockPos pos = place(level, 5);
        final FakePlayer[] who = new FakePlayer[1];
        final Optional<RecordView> r = workpiece(level, row, pos, who);
        if (r.isEmpty()) return;
        final FakePlayer p = who[0];
        final Workpiece.Entity be = entity(level, pos);
        final CellMask guide = Carving.guide(16, 16, 16, 16, STAFF, IntList.of());
        int millis = 0;
        int rounds = 0;
        while (rounds++ < 64 && open(e, level, pos, "carve")) {
            final CellGrid g = be.grid();
            final List<CellChip> chips = new ArrayList<>();
            for (int i = 0; i < g.size(); i++) {
                if (!g.solid(i) || guide.has(i)) continue;
                for (final Direction d : Direction.values()) {
                    if (g.open(i, d)) {
                        chips.add(new CellChip(i, d, Carving.tag(1, 0.5, 0.5)));
                        break;
                    }
                }
            }
            if (chips.isEmpty()) break;
            for (final CellChip c : chips) {
                if (!open(e, level, pos, "carve")) break;
                millis += 10;
                Stint.CARVE_PICKS.replayForTest(p, e.at(level.dimension(), pos).get(), sample(pos, c.face(), List.of(c), millis), 4);
            }
        }
        final Optional<StepView> carve = e.at(level.dimension(), pos).flatMap(x -> step(x, "carve"));
        if (carve.isEmpty() || carve.get().state() != StepState.PASSED || carve.get().score().orElse(-1) != 1.0) {
            fail(row, "the carve step did not pass with 1: " + carve.map(StepView::toString).orElse("no record") + " after " + rounds + " rounds");
            return;
        }
        if (Carving.guideLeft(be.grid(), guide) != guide.count() || !Carving.free(be.grid(), guide)) {
            fail(row, "the staff is not whole and free");
            return;
        }
        if (!open(e, level, pos, "inscribe")) {
            fail(row, "the trace step after the carve did not open");
            return;
        }
        LEFT.put("carve-free", pos);
        ok(row);
    }

    // ---- carve-blocks: resolution 1, real blocks ------------------------------------------------------------------

    /** A 3 by 2 by 3 blob of cut sandstone with a raw gold block at its top middle (the guide), a stand-in on top. */
    private static Optional<RecordView> blob(final ServerLevel level, final String row, final BlockPos pos, final FakePlayer[] who) {
        return blob(level, row, pos, who, Blocks.CUT_SANDSTONE.defaultBlockState());
    }

    /** The blob with its corner over {@code pos} another block, which is the one that is touched. */
    private static Optional<RecordView> blob(final ServerLevel level, final String row, final BlockPos pos, final FakePlayer[] who, final BlockState corner) {
        for (final BlockPos b : BlockPos.betweenClosed(pos, pos.offset(2, 1, 2))) level.setBlock(b, Blocks.CUT_SANDSTONE.defaultBlockState(), 3);
        level.setBlock(pos.offset(1, 1, 1), Blocks.RAW_GOLD_BLOCK.defaultBlockState(), 3);
        level.setBlock(pos.offset(0, 1, 0), corner, 3);
        final FakePlayer p = standIn(level, Vec3.atBottomCenterOf(pos).add(1, 2, 1));
        who[0] = p;
        final Optional<RecordView> r = mark(Stint.engine(), p, pos.offset(0, 1, 0), Direction.UP);
        if (r.isEmpty() || step(r.get(), "carve").map(StepView::state).orElse(null) != StepState.PENDING) {
            fail(row, "the blob's stint did not reach its carve step: " + r.map(x -> x.steps().toString()).orElse("no record (" + lastStart + ")"));
            return Optional.empty();
        }
        return r;
    }

    private static void chipBlock(final FakePlayer p, final ServerLevel level, final dev.acemagex.heddle.api.TargetIdentity id, final BlockPos origin,
                                  final int x, final int y, final int z, final Direction face, final int millis) {
        final CellGrid layout = CellGrid.empty(1, 3, 2, 3);
        final int cell = layout.index(x, y, z);
        // the record by its identity: a carved-away place is no longer one of its members
        final Optional<RecordView> now = Stint.engine().get(id);
        if (now.isEmpty()) return;
        Stint.CARVE_PICKS.replayForTest(p, now.get(), new PickSample(Optional.of(new Anchor.Face(origin.offset(x, y, z), face, 0.5F, 0.5F)), face, cell, millis,
                List.of(new CellChip(cell, face, 1))), 5);
    }

    private static void blocks(final ServerLevel level, final String row) {
        final Engine e = Stint.engine();
        final BlockPos pos = place(level, 6);
        final FakePlayer[] who = new FakePlayer[1];
        final Optional<RecordView> r = blob(level, row, pos, who);
        if (r.isEmpty()) return;
        final dev.acemagex.heddle.api.TargetIdentity id = r.get().identity();
        final FakePlayer p = who[0];
        // one block chipped from above: it alone goes, and its place is no longer the record's
        chipBlock(p, level, id, pos, 0, 1, 0, Direction.UP, 100);
        int left = 0;
        for (final BlockPos b : BlockPos.betweenClosed(pos, pos.offset(2, 1, 2))) if (!level.getBlockState(b).isAir()) left++;
        if (!level.getBlockState(pos.offset(0, 1, 0)).isAir() || left != 17) {
            fail(row, "one chip should take the one block: " + left + " of 18 left");
            return;
        }
        if (e.at(level.dimension(), pos.offset(0, 1, 0)).isPresent()) {
            fail(row, "the carved-away place still finds the record");
            return;
        }
        // touched again: the record is still there (its still-there check passes) and its carve step still open
        final Optional<RecordView> again = mark(e, p, pos, Direction.UP);
        if (again.isEmpty() || e.get(id).flatMap(x -> step(x, "carve")).map(StepView::state).orElse(null) != StepState.PENDING) {
            fail(row, "touched again after a chip, the stint is gone or its carve step closed: " + again.map(x -> x.steps().toString()).orElse("no record (" + lastStart + ")"));
            return;
        }
        // every sandstone block chipped away (the identity block, the lowest, among them), each by a face open in the
        // blocks' own grid: the gold is free, the stint completes and its harvest gives the gold to the stand-in
        int millis = 100;
        final List<BlockPos> members = new ArrayList<>();
        for (final BlockPos b : BlockPos.betweenClosed(pos, pos.offset(2, 1, 2))) members.add(b.immutable());
        for (int round = 0; round < 8 && e.get(id).isPresent(); round++) {
            final CellGrid g = CarveStep.blocksGrid("x", members, 0, b -> !level.getBlockState(b).isAir());
            for (int i = 0; i < g.size(); i++) {
                if (!g.solid(i) || (g.x(i) == 1 && g.y(i) == 1 && g.z(i) == 1)) continue;
                for (final Direction d : Direction.values()) {
                    if (!g.open(i, d)) continue;
                    millis += 100;
                    chipBlock(p, level, id, pos, g.x(i), g.y(i), g.z(i), d, millis);
                    // the identity block (the lowest member) carved away: its place finds the record no more
                    if (g.x(i) == 0 && g.y(i) == 0 && g.z(i) == 0 && e.get(id).isPresent() && level.getBlockState(pos).isAir()) {
                        if (e.at(level.dimension(), pos).isPresent()) {
                            fail(row, "the carved-away identity place still finds the record");
                            return;
                        }
                        // and Stint's input claim leaves it out at once (it was the only member that chip took)
                        final Optional<dev.acemagex.heddle.api.ClaimedInput> claim = dev.acemagex.heddle.api.HeddleApi.inputClaims()
                                .at(level, pos, dev.acemagex.heddle.api.PickButton.ATTACK);
                        if (claim.isPresent() && claim.get().owner().equals(dev.acemagex.stint.run.Places.OWNER)) {
                            fail(row, "Stint's input claim still covers the carved-away identity place");
                            return;
                        }
                    }
                    break;
                }
                if (e.get(id).isEmpty()) break;
            }
        }
        if (e.get(id).isPresent()) {
            fail(row, "every sandstone block chipped and the stint did not complete: " + e.get(id).get().steps());
            return;
        }
        int sandstone = 0;
        for (final BlockPos b : members) if (level.getBlockState(b).is(Blocks.CUT_SANDSTONE)) sandstone++;
        // completed: the harvest took the gold (a no-tool break: raw gold needs a pickaxe to drop, so it drops nothing);
        // a failed or gone stint would have left it standing (this sequence leaves no remains)
        final boolean goldTaken = level.getBlockState(pos.offset(1, 1, 1)).isAir();
        if (sandstone != 0 || !goldTaken) {
            fail(row, "after the stint: " + sandstone + " sandstone block(s) left, the gold " + (goldTaken ? "harvested" : "still standing") + " (want 0 and harvested: completed)");
            return;
        }
        ok(row);
    }

    private static void blocksRuin(final ServerLevel level, final String row) {
        final Engine e = Stint.engine();
        final BlockPos pos = place(level, 8);
        final FakePlayer[] who = new FakePlayer[1];
        final Optional<RecordView> r = blob(level, row, pos, who);
        if (r.isEmpty()) return;
        // a plane is for a workpiece's cells only: on real blocks it takes nothing
        final CellGrid layout = CellGrid.empty(1, 3, 2, 3);
        final int top = layout.index(0, 1, 0);
        Stint.CARVE_PICKS.replayForTest(who[0], r.get(), new PickSample(Optional.of(new Anchor.Face(pos.offset(0, 1, 0), Direction.UP, 0.5F, 0.5F)), Direction.UP, top, 50,
                List.of(new CellChip(top, Direction.UP, Carving.planeTag()))), 7);
        int standing = 0;
        for (final BlockPos b : BlockPos.betweenClosed(pos, pos.offset(2, 1, 2))) if (!level.getBlockState(b).isAir()) standing++;
        if (standing != 18) {
            fail(row, "a plane on real blocks took " + (18 - standing) + " block(s), expected none");
            return;
        }
        chipBlock(who[0], level, r.get().identity(), pos, 1, 1, 1, Direction.UP, 100);
        if (e.get(r.get().identity()).isPresent()) {
            fail(row, "chipping the guide's block did not end the stint");
            return;
        }
        ok(row);
    }

    /**
     * {@code carve-wet} (0.16.2): a waterlogged block of the target chipped away leaves its water, and no longer belongs to
     * the target: the stint goes on, touched again at once and still two ticks later, once the broken block was looked at.
     * The water goes before it can run (it moves after five ticks).
     */
    private static void wet(final ServerLevel level, final String row) {
        final Engine e = Stint.engine();
        final BlockPos pos = place(level, 10);
        final BlockPos wet = pos.offset(0, 1, 0);
        final FakePlayer[] who = new FakePlayer[1];
        final Optional<RecordView> r = blob(level, row, pos, who,
                Blocks.WAXED_COPPER_GRATE.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        if (r.isEmpty()) {
            level.setBlock(wet, Blocks.AIR.defaultBlockState(), 3);
            return;
        }
        final dev.acemagex.heddle.api.TargetIdentity id = r.get().identity();
        chipBlock(who[0], level, id, pos, 0, 1, 0, Direction.UP, 100);
        final String left = level.getBlockState(wet).toString();
        final boolean water = level.getBlockState(wet).is(Blocks.WATER);
        final boolean found = e.at(level.dimension(), wet).isPresent();
        mark(e, who[0], pos, Direction.UP);
        final String touched = carving(e, id);
        later(row, 2, () -> {
            final String after = carving(e, id);
            level.setBlock(wet, Blocks.AIR.defaultBlockState(), 3);
            // the guide's block chipped ends the stint, so that this row leaves no record behind
            chipBlock(who[0], level, id, pos, 1, 1, 1, Direction.UP, 200);
            if (!water) return "the control: a waterlogged block chipped away should leave its water, not " + left;
            if (found) return "the carved-away place, now water, still finds the record";
            if (touched != null) return "touched again after the wet block was chipped, " + touched + " (" + lastStart + ")";
            if (after != null) return "two ticks after the wet block was chipped, " + after;
            return e.get(id).isPresent() ? "chipping the guide's block did not end the stint" : null;
        });
    }

    /** Null while a stint's carve step is open, else what is the matter with it. */
    private static String carving(final Engine e, final dev.acemagex.heddle.api.TargetIdentity id) {
        final Optional<RecordView> now = e.get(id);
        if (now.isEmpty()) return "the stint is gone";
        final StepState state = step(now.get(), "carve").map(StepView::state).orElse(null);
        return state == StepState.PENDING ? null : "its carve step is " + state;
    }

    // ---- trace-wall and trace-body ---------------------------------------------------------------------------------

    private static void wall(final ServerLevel level, final String row) {
        final Engine e = Stint.engine();
        final BlockPos pos = place(level, 7);
        // a wall 3 wide and 2 high, its north face at z = pos.z
        for (final BlockPos b : BlockPos.betweenClosed(pos, pos.offset(2, 1, 0))) level.setBlock(b, Blocks.POLISHED_ANDESITE.defaultBlockState(), 3);
        final FakePlayer p = standIn(level, Vec3.atBottomCenterOf(pos).add(1, 0, -2));
        final Optional<RecordView> r = mark(e, p, pos, Direction.NORTH);
        if (r.isEmpty() || step(r.get(), "trace").map(StepView::state).orElse(null) != StepState.PENDING) {
            fail(row, "the wall's stint did not reach its trace step: " + r.map(x -> x.steps().toString()).orElse("no record (" + lastStart + ")"));
            return;
        }
        final String key = r.get().identity().asKey();
        TraceStep.TEST_SCORES.remove(key);
        // one sample 0.2 off the path, then along it every 0.1 from x 0.2 (the path runs x 0.2 to 2.8 at y 0.5 on the north face)
        sampleWall(p, r.get(), pos, 0.2, 0.7);
        for (int k = 0; k <= 26; k++) {
            if (e.at(level.dimension(), pos).isEmpty()) break;
            sampleWall(p, r.get(), pos, 0.2 + 0.1 * k, 0.5);
        }
        // stations every 0.06 over 2.6 blocks: 44; it passes at 42 covered (x 2.7, the 26th on-sample): 42/44 x 26/27
        final double expect = (42.0 / 44.0) * (26.0 / 27.0);
        final Double score = TraceStep.TEST_SCORES.get(key);
        if (e.at(level.dimension(), pos).isPresent()) {
            fail(row, "the trace did not pass (the stint did not complete)");
            return;
        }
        if (score == null || Math.abs(score - expect) > 0.005) {
            fail(row, "score " + score + ", expected " + expect);
            return;
        }
        ok(row);
    }

    private static void sampleWall(final FakePlayer p, final RecordView r, final BlockPos origin, final double x, final double y) {
        final int bx = (int) Math.floor(x);
        final int by = (int) Math.floor(y);
        final BlockPos b = origin.offset(bx, by, 0);
        // the north face's u runs from +x to -x, v from top to bottom (AnchorFrames.faceAnchor)
        final Anchor.Face a = new Anchor.Face(b, Direction.NORTH, (float) (1 - (x - bx)), (float) (1 - (y - by)));
        final PickSample s = new PickSample(Optional.of(a), Direction.NORTH, 0, 100, List.of());
        TracePicks.point(p, r, "f.0", s).ifPresent(at -> Stint.engine().act(p, r.identity(), "trace", new TraceStep.Sample(7, at)));
    }

    private static void body(final ServerLevel level, final String row) {
        final Engine e = Stint.engine();
        final BlockPos pos = LEFT.get("carve-free");
        if (pos == null) {
            fail(row, "run carve-free first");
            return;
        }
        final FakePlayer p = standIn(level, Vec3.atBottomCenterOf(pos).add(0, 0, 2.2));
        // taken up again (the stand-in held other stints since)
        final Optional<RecordView> r = mark(e, p, pos, Direction.SOUTH);
        if (r.isEmpty() || !open(e, level, pos, "inscribe")) {
            fail(row, "the carved workpiece's trace step is not open: " + r.map(x -> x.steps().toString()).orElse("no record (" + lastStart + ")"));
            return;
        }
        final String key = r.get().identity().asKey();
        TraceStep.TEST_SCORES.remove(key);
        final CellGrid layout = CellGrid.empty(16, 16, 16, 16);
        // the shaft's south face, cell column x 7, from y 2 to 11 (the ring covers y 5)
        for (int y = 2; y <= 11; y++) {
            if (y == 5) continue;
            final Optional<RecordView> now = e.at(level.dimension(), pos);
            if (now.isEmpty()) break;
            final PickSample s = new PickSample(Optional.of(new Anchor.Face(pos.below(), Direction.UP, 0.5F, 0.5F)), Direction.SOUTH, layout.index(7, y, 8), 100, List.of());
            TracePicks.point(p, now.get(), TracePicks.CELLS, s).ifPresent(at -> e.act(p, now.get().identity(), "inscribe", new TraceStep.Sample(9, at)));
        }
        if (e.at(level.dimension(), pos).isPresent()) {
            fail(row, "tracing the carved shaft did not complete the stint");
            return;
        }
        final Double score = TraceStep.TEST_SCORES.get(key);
        if (score == null || score < 0.95) {
            fail(row, "score " + score + ", expected at least 0.95 (every sample on the path)");
            return;
        }
        // a completed stint leaves no remains: the sequence names some, for a failed end only
        int remains = 0;
        for (final ItemStack st : p.getInventory().items) {
            if (!st.isEmpty() && BuiltInRegistries.ITEM.getKey(st.getItem()).equals(ResourceLocation.fromNamespaceAndPath("stint", TestRemains.NAME))) remains += st.getCount();
        }
        if (remains != 0) {
            fail(row, "the completed stint gave " + remains + " test remains (only a failed one leaves them)");
            return;
        }
        ok(row);
    }
}
