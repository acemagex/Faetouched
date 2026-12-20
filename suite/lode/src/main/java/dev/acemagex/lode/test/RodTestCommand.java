package dev.acemagex.lode.test;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.acemagex.lode.Lode;
import dev.acemagex.lode.api.VeinRecord;
import dev.acemagex.lode.data.RodSpec;
import dev.acemagex.lode.gen.ChunkVeins;
import dev.acemagex.lode.rod.Dowsing;
import dev.acemagex.lode.rod.DowsingServer;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /lode test rod <key>} (B-173, rule 8): the dowsing rod's rows. Each run lays a fixed scene in chunk 80, 64 of
 * the overworld (stone from y 10 to 30, with two veins written into the chunk's record: {@code lode_test:rod_target} of
 * raw copper at A = (8, 20, 8) in the chunk, which the test rod {@code lode_test:test} lists, and
 * {@code lode_test:rod_other} of raw iron at B = (8, 20, 4), which it does not), asks the server's own rule
 * ({@link DowsingServer#decide}) what the rod chooses for set positions, and judges the answers by rules written here.
 * It prints {@code [lode-test] rod <key> ok: ...} or {@code [lode-test] rod <key> FAIL: ...}.
 */
public final class RodTestCommand {

    static final int SCENE_X = 80, SCENE_Z = 64;
    static final ResourceLocation ROD = ResourceLocation.fromNamespaceAndPath("lode_test", "test");
    static final ResourceLocation TARGET = ResourceLocation.fromNamespaceAndPath("lode_test", "rod_target");
    static final ResourceLocation OTHER = ResourceLocation.fromNamespaceAndPath("lode_test", "rod_other");

    private RodTestCommand() {
    }

    private static BlockPos at(final int x, final int y, final int z) {
        return new BlockPos(SCENE_X * 16 + x, y, SCENE_Z * 16 + z);
    }

    static final BlockPos A = at(8, 20, 8), B = at(8, 20, 4);

    static int check(final CommandContext<CommandSourceStack> c) {
        final String key = StringArgumentType.getString(c, "key");
        final ServerLevel level = c.getSource().getServer().overworld();
        final RodSpec spec = DowsingServer.rodSpec(level, ROD);
        String bad;
        final String[] note = {""};
        if (spec == null) {
            bad = "no rod file " + ROD + " (is -Dlode.test=true set?)";
        } else {
            scene(level);
            bad = switch (key) {
                case "veins" -> veins(level, spec);
                case "range" -> range(level, spec);
                case "over" -> over(level, spec);
                case "worked" -> worked(level, spec);
                case "cost" -> cost(level, note);
                case "flow" -> RodFlowTest.flow(level);
                case "close" -> RodFlowTest.close(level);
                case "blend" -> RodFlowTest.blend(level);
                case "pack" -> RodFlowTest.pack(level, note);
                default -> "no such check";
            };
        }
        final String line = "[lode-test] rod " + key + (bad == null ? " ok" + note[0] : " FAIL: " + bad);
        c.getSource().sendSuccess(() -> Component.literal(line), false);
        return bad == null ? 1 : 0;
    }

    /** Stone, the two veins' blocks (A's centre and two neighbours, B's centre) and the chunk's record of both. */
    static void scene(final ServerLevel level) {
        final LevelChunk chunk = level.getChunk(SCENE_X, SCENE_Z);
        final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 10; y <= 30; y++) {
                    chunk.setBlockState(p.set(SCENE_X * 16 + x, y, SCENE_Z * 16 + z), Blocks.STONE.defaultBlockState(), false);
                }
            }
        }
        final BlockState copper = Blocks.RAW_COPPER_BLOCK.defaultBlockState();
        chunk.setBlockState(A, copper, false);
        chunk.setBlockState(A.east(), copper, false);
        chunk.setBlockState(A.above(), copper, false);
        chunk.setBlockState(B, Blocks.RAW_IRON_BLOCK.defaultBlockState(), false);
        chunk.setData(Lode.VEINS.get(), new ChunkVeins(ChunkVeins.FORMAT, false, 0,
                List.of(new VeinRecord(TARGET, A, 3), new VeinRecord(OTHER, B, 1))));
        chunk.setUnsaved(true);
    }

    /** The choice for a player standing with feet at {@code feet} (eyes 1.62 above its block's middle), a fresh cache. */
    static Dowsing.Choice ask(final ServerLevel level, final RodSpec spec, final double x, final double y, final double z) {
        final Vec3 eye = new Vec3(x, y + 1.62, z);
        return DowsingServer.decide(level, eye, BlockPos.containing(x, y, z), spec, null, new DowsingServer.WorkedCache());
    }

    private static String expect(final List<String> bad, final String what, final Dowsing.Choice got, final BlockPos target, final boolean over) {
        if (!Objects.equals(got.target(), target) || got.over() != over) {
            bad.add(what + ": wanted " + (target == null ? "none" : target.toShortString()) + (over ? " over" : "")
                    + ", got " + (got.target() == null ? "none" : got.target().toShortString()) + (got.over() ? " over" : ""));
        }
        return null;
    }

    private static String result(final List<String> bad) {
        return bad.isEmpty() ? null : String.join("; ", bad);
    }

    /** Beside B (2 blocks) and 6 from A: the rod lists only A's file, so A. */
    static String veins(final ServerLevel level, final RodSpec spec) {
        final List<String> bad = new ArrayList<>();
        expect(bad, "beside the unlisted vein", ask(level, spec, B.getX() + 0.5, B.getY() + 0.0 - 0.62, B.getZ() - 1.5), A, false);
        return result(bad);
    }

    /**
     * The test rod's range is 20, measured across: 19.5 across from A's column draws, 20.5 does not, and 19.5 across
     * with the eyes 60 blocks above A still draws (depth is not counted).
     */
    static String range(final ServerLevel level, final RodSpec spec) {
        final List<String> bad = new ArrayList<>();
        final double ex = A.getX() + 0.5, ey = A.getY() + 0.5, ez = A.getZ() + 0.5;
        expect(bad, "19.5 across", ask(level, spec, ex, ey - 1.62, ez - 19.5), A, false);
        expect(bad, "20.5 across", ask(level, spec, ex, ey - 1.62, ez - 20.5), null, false);
        expect(bad, "19.5 across, 60 above", ask(level, spec, ex, ey + 60 - 1.62, ez - 19.5), A, false);
        return result(bad);
    }

    /**
     * The cost of one check at the cap ({@code lode_test:wide}, range 128: 17 by 17 chunk lookups), into {@code note}: the
     * mean of 200 checks with a fresh worked cache each (every vein in range scanned) and of 200 with one cache kept,
     * after loading all 289 chunks (generating those not yet made, with the test ores' veins in them), so every lookup
     * finds a chunk and reads its record. A missing rod file is a FAIL.
     */
    static String cost(final ServerLevel level, final String[] note) {
        final RodSpec wide = DowsingServer.rodSpec(level, ResourceLocation.fromNamespaceAndPath("lode_test", "wide"));
        if (wide == null) {
            return "no rod file lode_test:wide (is -Dlode.test=true set?)";
        }
        final Vec3 eye = new Vec3(A.getX() + 0.5, 70, A.getZ() - 10.5);
        final BlockPos feet = BlockPos.containing(eye.x, 68, eye.z);
        for (int x = (feet.getX() >> 4) - 8; x <= (feet.getX() >> 4) + 8; x++) {
            for (int z = (feet.getZ() >> 4) - 8; z <= (feet.getZ() >> 4) + 8; z++) {
                level.getChunk(x, z);
            }
        }
        final int n = 200;
        long t0 = System.nanoTime();
        for (int i = 0; i < n; i++) {
            DowsingServer.decide(level, eye, feet, wide, null, new DowsingServer.WorkedCache());
        }
        final double cold = (System.nanoTime() - t0) / 1000.0 / n;
        final DowsingServer.WorkedCache cache = new DowsingServer.WorkedCache();
        t0 = System.nanoTime();
        for (int i = 0; i < n; i++) {
            DowsingServer.decide(level, eye, feet, wide, null, cache);
        }
        final double warm = (System.nanoTime() - t0) / 1000.0 / n;
        int loaded = 0, records = 0;
        for (int x = (feet.getX() >> 4) - 8; x <= (feet.getX() >> 4) + 8; x++) {
            for (int z = (feet.getZ() >> 4) - 8; z <= (feet.getZ() >> 4) + 8; z++) {
                final LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    loaded++;
                    records += dev.acemagex.lode.api.LodeApi.veinsIn(chunk).size();
                }
            }
        }
        note[0] = String.format(java.util.Locale.ROOT,
                ": %.1f us a check with a fresh cache, %.1f us with a kept one; %d of 289 chunks loaded, %d vein records read a check",
                cold, warm, loaded, records);
        return loaded == 289 ? null : "only " + loaded + " of the 289 chunks were loaded for the timing";
    }

    /** The test rod's over is 1: one column off on both axes, above A, is over; two columns off is not; below A is not. */
    static String over(final ServerLevel level, final RodSpec spec) {
        final List<String> bad = new ArrayList<>();
        expect(bad, "one column off, above", ask(level, spec, A.getX() + 1.5, 30, A.getZ() + 1.5), A, true);
        expect(bad, "two columns off, above", ask(level, spec, A.getX() + 2.5, 30, A.getZ() + 0.5), A, false);
        expect(bad, "in the column, below", ask(level, spec, A.getX() + 0.5, 12, A.getZ() + 0.5), A, false);
        return result(bad);
    }

    /** The test rod's worked is 3: with A's blocks gone it no longer draws; one block put back 2 from its centre, it does. */
    static String worked(final ServerLevel level, final RodSpec spec) {
        final List<String> bad = new ArrayList<>();
        final double x = A.getX() + 0.5, y = A.getY() + 0.5, z = A.getZ() - 5.5;
        expect(bad, "untouched", ask(level, spec, x, y, z), A, false);
        final BlockState stone = Blocks.STONE.defaultBlockState();
        level.setBlock(A, stone, 2);
        level.setBlock(A.east(), stone, 2);
        level.setBlock(A.above(), stone, 2);
        expect(bad, "mined out", ask(level, spec, x, y, z), null, false);
        level.setBlock(A.west(2), Blocks.RAW_COPPER_BLOCK.defaultBlockState(), 2);
        expect(bad, "one block put back", ask(level, spec, x, y, z), A, false);
        return result(bad);
    }
}
