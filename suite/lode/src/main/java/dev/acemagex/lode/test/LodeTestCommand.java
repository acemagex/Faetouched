package dev.acemagex.lode.test;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.acemagex.lode.api.LodeApi;
import dev.acemagex.lode.api.VeinRecord;
import dev.acemagex.lode.data.VeinFile;
import dev.acemagex.lode.data.VeinSpec;
import dev.acemagex.lode.gen.Generator;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * {@code /lode test run} and {@code /lode test check <key>}: the server rows of rule 8 (suite/README.md; B-166), only
 * under {@code -Dlode.test=true}. {@code run} builds a fixed rock scene in chunk 64, 64 of the level (stone for z 0 to 7,
 * deepslate for z 8 to 15, from the bottom to y 40, with an air hole wherever x, y and z are all multiples of 3) and
 * runs the generator on it as on a new chunk, with the test ores of {@link TestPack}. {@code check} judges what it placed
 * by rules written here, apart from the generator's code, and prints one line, {@code [lode-test] <key> ok: ...} or
 * {@code [lode-test] <key> FAIL: ...}, which the rows in suite/lode/testing/world.json wait for.
 */
public final class LodeTestCommand {

    static final int SCENE_X = 64, SCENE_Z = 64, TOP = 40;
    static final String NAMESPACE = "lode_test";
    static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private LodeTestCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> node(final Supplier<Generator> generator) {
        return Commands.literal("test")
                .then(Commands.literal("run").executes(c -> run(c, generator.get())))
                .then(Commands.literal("check").then(Commands.argument("key", StringArgumentType.word()).executes(LodeTestCommand::check)))
                .then(Commands.literal("rod").then(Commands.argument("key", StringArgumentType.word()).executes(RodTestCommand::check)));
    }

    /**
     * The block the scene puts at a chunk-local position (y absolute): a pocket of andesite at x 6 to 9, y -48 to -46,
     * z 3 to 6, in a shell of solid stone one block thick (the only host of the test ore {@code scarce}, which few
     * tries rarely land in); elsewhere stone for z 0 to 7 and deepslate for z 8 to 15, with an air hole wherever x, y and
     * z are all multiples of 3.
     */
    static BlockState scene(final int x, final int y, final int z) {
        if (x >= 6 && x <= 9 && y >= -48 && y <= -46 && z >= 3 && z <= 6) {
            return Blocks.ANDESITE.defaultBlockState();
        }
        if (x >= 5 && x <= 10 && y >= -49 && y <= -45 && z >= 2 && z <= 7) {
            return Blocks.STONE.defaultBlockState();
        }
        if (Math.floorMod(x, 3) == 0 && Math.floorMod(y, 3) == 0 && Math.floorMod(z, 3) == 0) {
            return Blocks.AIR.defaultBlockState();
        }
        return z < 8 ? Blocks.STONE.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
    }

    private static void say(final CommandContext<CommandSourceStack> c, final String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
    }

    private static int run(final CommandContext<CommandSourceStack> c, final Generator generator) {
        final ServerLevel level = c.getSource().getServer().overworld();
        final LevelChunk chunk = level.getChunk(SCENE_X, SCENE_Z);
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = chunk.getMinBuildHeight() + 1; y <= TOP; y++) {
                    chunk.setBlockState(pos.set(SCENE_X * 16 + x, y, SCENE_Z * 16 + z), scene(x, y, z), false);
                }
            }
        }
        generator.onChunkLoad(level, chunk, true);
        final List<VeinRecord> records = LodeApi.veinsIn(chunk);
        final Map<String, Integer> byOre = new HashMap<>();
        for (final VeinRecord r : records) {
            byOre.merge(r.ore().toString(), 1, Integer::sum);
        }
        say(c, "[lode-test] placed " + records.size() + " veins in chunk " + SCENE_X + ", " + SCENE_Z + ": " + byOre);
        return records.size();
    }

    /** One test ore as the checks read it. */
    record Ore(ResourceLocation id, VeinFile<HolderSet<Biome>, HolderSet<Block>, Block> file) {
    }

    /** One vein found in the scene: its block, its ore, its members (absolute positions). */
    record Found(Block block, Ore ore, List<BlockPos> members) {
    }

    private static int check(final CommandContext<CommandSourceStack> c) {
        final String key = StringArgumentType.getString(c, "key");
        final ServerLevel level = c.getSource().getServer().overworld();
        final LevelChunk chunk = level.getChunk(SCENE_X, SCENE_Z);
        final Registry<VeinSpec> registry = level.registryAccess().registryOrThrow(VeinSpec.REGISTRY);
        final List<Ore> ores = new ArrayList<>();
        final Map<Block, Ore> oreOf = new HashMap<>();
        for (final Map.Entry<ResourceKey<VeinSpec>, VeinSpec> e : registry.entrySet()) {
            // the rod's scene ores (rod_*) are never placed by the generator: their rows are RodTestCommand's
            if (!e.getKey().location().getNamespace().equals(NAMESPACE) || e.getKey().location().getPath().startsWith("rod_")) {
                continue;
            }
            final Ore o = new Ore(e.getKey().location(), e.getValue().file());
            ores.add(o);
            for (final VeinFile.HostLine<HolderSet<Block>, Block> line : o.file().hosts()) {
                oreOf.put(line.vein(), o);
            }
        }
        if (ores.isEmpty()) {
            say(c, "[lode-test] " + key + " FAIL: no " + NAMESPACE + " ores loaded (is -Dlode.test=true set?)");
            return 0;
        }
        final List<Found> found = scan(chunk, oreOf);
        final List<VeinRecord> records = LodeApi.veinsIn(chunk);
        final String bad = switch (key) {
            case "spacing" -> spacing(found, records);
            case "size" -> size(found);
            case "cover" -> cover(level, found);
            case "hosts" -> hosts(found);
            case "height" -> height(found);
            case "biomes" -> biomes(level, ores, records, found);
            case "chance" -> chance(ores, records, found);
            case "count" -> count(level, ores, records);
            case "shape" -> shape(found);
            case "tries" -> tries(level, ores, records);
            default -> "no such check";
        };
        final String summary = found.size() + " veins found, " + records.size() + " recorded";
        say(c, "[lode-test] " + key + (bad == null ? " ok: " : " FAIL: " + bad + "; ") + summary);
        return bad == null ? 1 : 0;
    }

    /** Every vein block of a test ore in the scene chunk, grouped face to face by block. */
    static List<Found> scan(final LevelChunk chunk, final Map<Block, Ore> oreOf) {
        final Set<BlockPos> seen = new HashSet<>();
        final List<Found> out = new ArrayList<>();
        final int bx = SCENE_X * 16, bz = SCENE_Z * 16;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = chunk.getMinBuildHeight(); y < chunk.getMaxBuildHeight(); y++) {
                    final BlockPos p = new BlockPos(bx + x, y, bz + z);
                    final Block b = chunk.getBlockState(p).getBlock();
                    if (!oreOf.containsKey(b) || seen.contains(p)) {
                        continue;
                    }
                    final List<BlockPos> members = new ArrayList<>();
                    final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
                    queue.add(p);
                    seen.add(p);
                    while (!queue.isEmpty()) {
                        final BlockPos q = queue.poll();
                        members.add(q);
                        for (final int[] f : FACES) {
                            final BlockPos n = q.offset(f[0], f[1], f[2]);
                            if (n.getX() >> 4 == SCENE_X && n.getZ() >> 4 == SCENE_Z && !seen.contains(n)
                                    && chunk.getBlockState(n).getBlock() == b) {
                                seen.add(n);
                                queue.add(n);
                            }
                        }
                    }
                    out.add(new Found(b, oreOf.get(b), members));
                }
            }
        }
        return out;
    }

    /** As many veins as records, and every two veins at least the larger of their ores' spacings apart. */
    static String spacing(final List<Found> found, final List<VeinRecord> records) {
        if (found.size() != records.size()) {
            return found.size() + " veins found against " + records.size() + " recorded (two grew together)";
        }
        for (int i = 0; i < found.size(); i++) {
            for (int j = i + 1; j < found.size(); j++) {
                final int want = Math.max(found.get(i).ore().file().spacing(), found.get(j).ore().file().spacing());
                final int gap = gap(found.get(i), found.get(j));
                if (gap < want) {
                    return "two veins " + gap + " apart, spacing " + want;
                }
            }
        }
        return null;
    }

    static int gap(final Found a, final Found b) {
        int best = Integer.MAX_VALUE;
        for (final BlockPos p : a.members()) {
            for (final BlockPos q : b.members()) {
                best = Math.min(best, Math.max(Math.abs(p.getX() - q.getX()), Math.max(Math.abs(p.getY() - q.getY()), Math.abs(p.getZ() - q.getZ()))));
            }
        }
        return best;
    }

    /** Every vein's size within its ore's least and most. */
    static String size(final List<Found> found) {
        for (final Found f : found) {
            final VeinFile.Size s = f.ore().file().size();
            if (f.members().size() < s.min() || f.members().size() > s.max()) {
                return "a vein of " + f.members().size() + " blocks of " + f.ore().id() + " (" + s.min() + " to " + s.max() + ")";
            }
        }
        return null;
    }

    /** Every face of every vein on the vein or on a full block you cannot see through, with no fluid. */
    static String cover(final ServerLevel level, final List<Found> found) {
        for (final Found f : found) {
            final Set<BlockPos> in = new HashSet<>(f.members());
            for (final BlockPos p : f.members()) {
                for (final int[] d : FACES) {
                    final BlockPos n = p.offset(d[0], d[1], d[2]);
                    if (in.contains(n)) {
                        continue;
                    }
                    final BlockState s = level.getBlockState(n);
                    if (s.isAir() || !s.getFluidState().isEmpty() || !s.isSolidRender(level, n)) {
                        return "a face of a vein of " + f.ore().id() + " open at " + n.toShortString();
                    }
                }
            }
        }
        return null;
    }

    /** Each vein block where the scene had rock its ore's host line names for that block. */
    static String hosts(final List<Found> found) {
        for (final Found f : found) {
            for (final BlockPos p : f.members()) {
                final BlockState was = scene(p.getX() - SCENE_X * 16, p.getY(), p.getZ() - SCENE_Z * 16);
                Block want = null;
                for (final VeinFile.HostLine<HolderSet<Block>, Block> line : f.ore().file().hosts()) {
                    if (was.is(line.host())) {
                        want = line.vein();
                        break;
                    }
                }
                if (want != f.block()) {
                    return "a " + f.block() + " block of " + f.ore().id() + " where the scene had " + was.getBlock() + " at " + p.toShortString();
                }
            }
        }
        return null;
    }

    /** Every vein within its ore's height range, give or take its most size. */
    static String height(final List<Found> found) {
        for (final Found f : found) {
            final VeinFile.Height h = f.ore().file().height();
            final int reach = f.ore().file().size().max();
            for (final BlockPos p : f.members()) {
                if (p.getY() < h.min() - reach || p.getY() > h.max() + reach) {
                    return "a block of a vein of " + f.ore().id() + " at y " + p.getY() + " (" + h.min() + " to " + h.max() + ", give or take " + reach + ")";
                }
            }
        }
        return null;
    }

    /** No vein of an ore whose biomes leave out the scene's biome; at least one such ore, so the check is not empty. */
    static String biomes(final ServerLevel level, final List<Ore> ores, final List<VeinRecord> records, final List<Found> found) {
        final Holder<Biome> here = level.getBiome(new BlockPos(SCENE_X * 16 + 8, 22, SCENE_Z * 16 + 8));
        int barred = 0;
        for (final Ore o : ores) {
            if (o.file().biomes().contains(here)) {
                continue;
            }
            barred++;
            if (records.stream().anyMatch(r -> r.ore().equals(o.id())) || found.stream().anyMatch(f -> f.ore() == o)) {
                return "a vein of " + o.id() + ", whose biomes leave out " + here.unwrapKey().map(k -> k.location().toString()).orElse("this biome");
            }
        }
        return barred == 0 ? "no test ore leaves out this biome, so nothing was checked" : null;
    }

    /** No vein of an ore that rolls one chunk in 500 or rarer; at least one such ore. */
    static String chance(final List<Ore> ores, final List<VeinRecord> records, final List<Found> found) {
        int rare = 0;
        for (final Ore o : ores) {
            if (o.file().chance() < 500) {
                continue;
            }
            rare++;
            if (records.stream().anyMatch(r -> r.ore().equals(o.id())) || found.stream().anyMatch(f -> f.ore() == o)) {
                return "a vein of " + o.id() + ", one chunk in " + o.file().chance();
            }
        }
        return rare == 0 ? "no test ore is rare, so nothing was checked" : null;
    }

    /** An ore that rolls every chunk, may start here and seeks two or more veins placed more than one in the scene. */
    static String count(final ServerLevel level, final List<Ore> ores, final List<VeinRecord> records) {
        final Holder<Biome> here = level.getBiome(new BlockPos(SCENE_X * 16 + 8, 22, SCENE_Z * 16 + 8));
        int checked = 0;
        for (final Ore o : ores) {
            if (o.file().chance() != 1 || o.file().count() < 2 || !o.file().biomes().contains(here)) {
                continue;
            }
            checked++;
            final long n = records.stream().filter(r -> r.ore().equals(o.id())).count();
            if (n < 2 || n > o.file().count()) {
                return n + " veins of " + o.id() + ", which seeks " + o.file().count();
            }
        }
        return checked == 0 ? "no test ore seeks more than one vein here, so nothing was checked" : null;
    }

    /** A vein's longest side: the largest of its extents along x, y and z. */
    static int longestSide(final Found f) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (final BlockPos p : f.members()) {
            x0 = Math.min(x0, p.getX());
            y0 = Math.min(y0, p.getY());
            z0 = Math.min(z0, p.getZ());
            x1 = Math.max(x1, p.getX());
            y1 = Math.max(y1, p.getY());
            z1 = Math.max(z1, p.getZ());
        }
        return Math.max(x1 - x0, Math.max(y1 - y0, z1 - z0)) + 1;
    }

    /**
     * Veins of a stringy ore stretch further than veins of a round ore of the same fixed size: their mean longest side is
     * at least one block more. Only ores of one fixed size, the stringy ores', are compared (the scarce ore's smaller round
     * vein is left out). At least two veins of each, so the check is not empty.
     */
    static String shape(final List<Found> found) {
        int size = -1;
        for (final Found f : found) {
            final VeinFile.Size s = f.ore().file().size();
            if (s.min() == s.max() && "stringy".equals(f.ore().file().shape())) {
                size = s.min();
            }
        }
        double stringy = 0, round = 0;
        int ns = 0, nr = 0;
        for (final Found f : found) {
            final VeinFile.Size s = f.ore().file().size();
            if (s.min() != s.max() || s.min() != size) {
                continue;
            }
            if ("stringy".equals(f.ore().file().shape())) {
                stringy += longestSide(f);
                ns++;
            } else if ("round".equals(f.ore().file().shape())) {
                round += longestSide(f);
                nr++;
            }
        }
        if (ns < 2 || nr < 2) {
            return "too few fixed-size veins to compare (" + ns + " stringy, " + nr + " round)";
        }
        final double ms = stringy / ns, mr = round / nr;
        final String text = String.format(java.util.Locale.ROOT, "mean longest side %.1f stringy against %.1f round", ms, mr);
        return ms >= mr + 1 ? null : text;
    }

    /**
     * An ore that rolls every chunk, may start here, seeks one vein and allows 32 tries or more placed it: the test ore
     * whose only host is a small pocket, which few tries rarely land in. At least one such ore.
     */
    static String tries(final ServerLevel level, final List<Ore> ores, final List<VeinRecord> records) {
        final Holder<Biome> here = level.getBiome(new BlockPos(SCENE_X * 16 + 8, 22, SCENE_Z * 16 + 8));
        int checked = 0;
        for (final Ore o : ores) {
            if (o.file().chance() != 1 || o.file().count() != 1 || o.file().tries() < 32 || !o.file().biomes().contains(here)) {
                continue;
            }
            checked++;
            final long n = records.stream().filter(r -> r.ore().equals(o.id())).count();
            if (n != 1) {
                return n + " veins of " + o.id() + ", which seeks 1 with " + o.file().tries() + " tries";
            }
        }
        return checked == 0 ? "no test ore seeks one vein with many tries, so nothing was checked" : null;
    }
}
