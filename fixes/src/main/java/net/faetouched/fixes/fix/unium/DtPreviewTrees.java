package net.faetouched.fixes.fix.unium;

import com.dtteam.dynamictrees.api.voxmap.SimpleVoxmap;
import com.dtteam.dynamictrees.api.worldgen.BiomePropertySelectors;
import com.dtteam.dynamictrees.block.leaves.LeavesProperties;
import com.dtteam.dynamictrees.block.leaves.PalmLeavesProperties;
import com.dtteam.dynamictrees.deserialization.math.MathContext;
import com.dtteam.dynamictrees.systems.poissondisc.PoissonDisc;
import com.dtteam.dynamictrees.tree.species.Species;
import com.dtteam.dynamictrees.utility.CoordUtils;
import com.dtteam.dynamictrees.worldgen.BiomeDatabase;
import com.dtteam.dynamictrees.worldgen.BiomeDatabases;
import com.dtteam.dynamictrees.worldgen.JoCode;
import com.dtteam.dynamictrees.worldgen.JoCodeRegistry;
import com.dtteam.dynamictrees.worldgen.feature.DynamicTreeFeature;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import net.faetouched.fixes.core.FixSwitches;
import net.faetouched.fixes.core.FixesMixinPlugin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

/**
 * Unium's distant preview with Dynamic Trees' own trees (B-230): in place of Unium's three stock crowns on a hash
 * grid, each preview chunk gets the trees Dynamic Trees will grow there.
 *
 * <ul>
 *   <li><b>Where:</b> Dynamic Trees' own Poisson disc layout for the chunk and its eight neighbours
 *   ({@link DiscSource}): read where Dynamic Trees ({@link DynamicTreeFeature#DISC_PROVIDER}) already holds one; for a
 *   new chunk, laid out by that shared provider, which keeps it, so the real chunk later grows its trees on the very
 *   discs the preview showed; otherwise a private copy of the provider (right kind and spacing, not the real spots).
 *   With {@code -Dfaetouched.fixes.unium_dt_preview.share=false} nothing is laid out in the shared provider.</li>
 *   <li><b>What:</b> the biome's species selector, chance, a stored tree code for that disc radius and a facing, all
 *   drawn from a random source seeded by the world seed and the disc's place. Dynamic Trees draws these from one
 *   shared random stream whose state depends on everything generated before, so the preview's species (in mixed
 *   biomes) and shape are of the right kind and size, never the same tree.</li>
 *   <li><b>How:</b> the code traced into branches and leaves ({@link TreeShape}), drawn with the family's plain log and
 *   the species' plain leaves.</li>
 * </ul>
 *
 * <p>A chunk with no Dynamic Trees biome at its four sample points, a dimension Dynamic Trees leaves alone, or any
 * failure here returns {@link #UNIUM} and Unium paints as it always did; with Unium's own trees switched off
 * ({@code -Dunium.previewTrees=false}) nothing is painted. Real chunks are untouched apart from the disc layouts of new
 * chunks made early (see "Where").
 */
public final class DtPreviewTrees {

    public static final String FIX_ID = "unium_dt_preview";
    /** Returned to let Unium paint its own crowns. */
    public static final int UNIUM = Integer.MIN_VALUE;

    /** {@code -Dfaetouched.fixes.unium_dt_preview.paint=unium}: the hook stays but Unium paints (the baseline). */
    static final boolean UNIUM_PAINTS = "unium".equals(System.getProperty(FixSwitches.PREFIX + FIX_ID + ".paint"));
    /** {@code -Dfaetouched.fixes.unium_dt_preview.share=false}: a private disc provider. */
    static final boolean SHARE = !"false".equals(System.getProperty(FixSwitches.PREFIX + FIX_ID + ".share"));
    /**
     * {@code -Dfaetouched.fixes.unium_dt_preview.whole=false}: the 1.15.0 behaviour, which cut crowns at chunk borders
     * (neighbours' layouts only read, each chunk guessing a neighbour tree's ground, whole chunks handed to Unium); kept
     * for the parity test's before-and-after.
     */
    static final boolean WHOLE = !"false".equals(System.getProperty(FixSwitches.PREFIX + FIX_ID + ".whole"));

    public static final LongAdder calls = new LongAdder();
    public static final LongAdder chunks = new LongAdder();
    public static final LongAdder nanos = new LongAdder();
    public static final LongAdder trees = new LongAdder();
    public static final LongAdder noCode = new LongAdder();
    public static final LongAdder noLook = new LongAdder();
    public static final LongAdder treeErrors = new LongAdder();
    public static final LongAdder leftOut = new LongAdder();
    private static final java.util.Set<String> SEEN_ERRORS = ConcurrentHashMap.newKeySet();
    public static final LongAdder handedBack = new LongAdder();

    private static final int MEMO_CAP = 1 << 16;
    private static final int SHAPE_CAP = 1 << 13;
    private static final Map<ResourceLocation, Map<Long, Tree>> MEMO = new ConcurrentHashMap<>();
    private static final Map<ShapeKey, TreeShape> SHAPES = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Field> LEVEL_FIELD = new ConcurrentHashMap<>();
    private static volatile boolean broken;
    private static volatile Boolean uniumTrees;

    private DtPreviewTrees() {
    }

    /** One tree as decided: where its soil is and what is drawn; {@code shape == null} means no tree. */
    record Tree(int x, int y, int z, TreeShape shape, BlockState log, BlockState leaf, boolean owned, String species, String biome) {
    }

    private record ShapeKey(JoCode code, int facing, int radius, LeavesProperties leaves) {
    }

    /**
     * Paints the chunk's trees into Unium's preview arrays (the arguments of {@code BiomePreview.paintCanopy}).
     *
     * @return the new highest painted y, or {@link #UNIUM} to let Unium paint
     */
    public static int paint(Object shape, int cx, int cz, long seed, PalettedContainer<BlockState>[] states, int[] groundY,
                            int[] topY, boolean[] dryCol, int highest) {
        if (UNIUM_PAINTS || broken) {
            return UNIUM;
        }
        final long t0 = System.nanoTime();
        calls.increment();
        try {
            if (!uniumTrees()) {
                return highest; // Unium's trees are switched off: paint none, as Unium would
            }
            final ServerLevel level = level(shape);
            final ResourceLocation dim = level.dimension().location();
            if (BiomeDatabases.isBlacklisted(dim)) {
                handedBack.increment();
                return UNIUM;
            }
            final BiomeDatabase db = BiomeDatabases.getDimensionalOrDefault(dim);
            final int bx0 = cx << 4;
            final int bz0 = cz << 4;
            if (WHOLE) {
                return paintWhole(level, dim, db, seed, cx, cz, states, groundY, topY, dryCol, highest);
            }
            if (!anyDtBiome(level, db, bx0, bz0, groundY, dryCol)) {
                handedBack.increment();
                return UNIUM;
            }
            final List<PoissonDisc> discs = new ArrayList<>();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    final List<PoissonDisc> got = DiscSource.discs(level, dim, seed, cx + dx, cz + dz, dx == 0 && dz == 0);
                    if (got != null) {
                        discs.addAll(got);
                    }
                }
            }
            final int minSection = level.getMinSection();
            final int maxY = level.getMaxBuildHeight() - 1;
            for (PoissonDisc disc : discs) {
                final int lx = disc.x - bx0;
                final int lz = disc.z - bz0;
                final int pad = disc.radius + 5;
                if (lx < -pad || lx > 15 + pad || lz < -pad || lz > 15 + pad) {
                    continue;
                }
                final Tree tree;
                try {
                    tree = decide(level, dim, db, seed, disc, lx, lz, states, minSection, groundY, dryCol);
                } catch (RuntimeException e) {
                    // One tree that fails is skipped, not the painter: logged once for each kind of failure.
                    treeErrors.increment();
                    if (SEEN_ERRORS.size() < 10 && SEEN_ERRORS.add(String.valueOf(e))) {
                        final String biome = level.getUncachedNoiseBiome(disc.x >> 2, groundY[Math.max(0, Math.min(15, lz)) * 16
                                + Math.max(0, Math.min(15, lx))] >> 2, disc.z >> 2).unwrapKey().map(k -> k.location().toString())
                                .orElse("?");
                        FixesMixinPlugin.LOG.warn("Fix {}: a tree at {} {} in {} is skipped in the distant preview", FIX_ID, disc.x,
                                disc.z, biome, e);
                    }
                    continue;
                }
                if (tree == null || tree.shape() == null) {
                    continue;
                }
                if (tree.owned()) {
                    trees.increment();
                    ParityProbe.drawn(tree.x(), tree.z(), tree.species(), tree.biome(), tree.y(), tree.shape());
                }
                highest = draw(tree, bx0, bz0, states, minSection, maxY, groundY, topY, dryCol, highest);
            }
            chunks.increment();
            return highest;
        } catch (Throwable t) {
            broken = true;
            FixesMixinPlugin.LOG.error("Fix {}: distant previews go back to Unium's own crowns until the world is left "
                    + "or /reload", FIX_ID, t);
            return UNIUM;
        } finally {
            nanos.add(System.nanoTime() - t0);
        }
    }

    /**
     * The third round's painting (B-230): every tree is drawn whole or not at all, whatever order the previews of
     * neighbouring chunks are built in. All nine chunks get a layout ({@link DiscSource#layout}); each tree is decided
     * once, ground included, by whichever preview meets it first ({@link #decideOnce}); a tree that would reach real land
     * is left out; and a chunk is left to Unium only when no tree touches it.
     */
    private static int paintWhole(ServerLevel level, ResourceLocation dim, BiomeDatabase db, long seed, int cx, int cz,
                                  PalettedContainer<BlockState>[] states, int[] groundY, int[] topY, boolean[] dryCol,
                                  int highest) throws ReflectiveOperationException {
        final int bx0 = cx << 4;
        final int bz0 = cz << 4;
        final List<Tree> touching = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                final DiscSource.Layout layout = DiscSource.layout(level, dim, seed, cx + dx, cz + dz);
                if (layout.discs() == null || layout.real()) {
                    continue; // real land's trees are real; a preview does not guess them
                }
                for (PoissonDisc disc : layout.discs()) {
                    final Tree tree;
                    try {
                        tree = decideOnce(level, dim, db, seed, disc, bx0, bz0, states, groundY, dryCol);
                    } catch (RuntimeException e) {
                        treeErrors.increment();
                        if (SEEN_ERRORS.size() < 10 && SEEN_ERRORS.add(String.valueOf(e))) {
                            FixesMixinPlugin.LOG.warn("Fix {}: a tree at {} {} is skipped in the distant preview", FIX_ID, disc.x,
                                    disc.z, e);
                        }
                        continue;
                    }
                    if (tree != null && tree.shape() != null && touches(tree, bx0, bz0)) {
                        touching.add(tree);
                    }
                }
            }
        }
        if (touching.isEmpty() && !anyDtBiome(level, db, bx0, bz0, groundY, dryCol)) {
            handedBack.increment();
            return UNIUM;
        }
        final int minSection = level.getMinSection();
        final int maxY = level.getMaxBuildHeight() - 1;
        for (Tree tree : touching) {
            final boolean owned = (tree.x() >> 4) == cx && (tree.z() >> 4) == cz;
            if (owned) {
                trees.increment();
                ParityProbe.drawn(tree.x(), tree.z(), tree.species(), tree.biome(), tree.y(), tree.shape());
            }
            highest = draw(tree, bx0, bz0, states, minSection, maxY, groundY, topY, dryCol, highest);
        }
        chunks.increment();
        return highest;
    }

    private static boolean touches(Tree tree, int bx0, int bz0) {
        final int r = tree.shape().reach;
        return tree.x() + r >= bx0 && tree.x() - r <= bx0 + 15 && tree.z() + r >= bz0 && tree.z() - r <= bz0 + 15;
    }

    /**
     * Trees decided for one dimension, in two generations so the cap never forgets every tree at once; all under one
     * lock, so two previews never record two decisions for one tree. A tree found in the older generation moves to the
     * newer, so one in use stays decided.
     */
    private static final class Decided {
        private Map<Long, Tree> young = new java.util.HashMap<>();
        private Map<Long, Tree> old = new java.util.HashMap<>();

        synchronized Tree get(long key) {
            Tree t = young.get(key);
            if (t == null) {
                t = old.remove(key);
                if (t != null) {
                    put(key, t);
                }
            }
            return t;
        }

        /** Records {@code tree} unless one is already decided; returns the decision that holds. */
        synchronized Tree putIfAbsent(long key, Tree tree) {
            final Tree known = get(key);
            if (known != null) {
                return known;
            }
            put(key, tree);
            return tree;
        }

        private void put(long key, Tree tree) {
            if (young.size() >= MEMO_CAP) {
                old = young;
                young = new java.util.HashMap<>();
            }
            young.put(key, tree);
        }
    }

    private static final Map<ResourceLocation, Decided> DECIDED = new ConcurrentHashMap<>();

    /**
     * A tree decided once for every preview that meets it: its owner chunk decides from its own ground; a neighbour that
     * meets it first takes the ground from the generator's ocean-floor height for that column (the floor under any water,
     * which Unium's exact previews follow), and calls it wet below sea level. A tree that would reach real land ({@link DiscSource#real}) is left out (a {@code shape} of
     * {@code null}), since a preview cannot paint into it and a slice is worse than no tree.
     */
    private static Tree decideOnce(ServerLevel level, ResourceLocation dim, BiomeDatabase db, long seed, PoissonDisc disc,
                                   int bx0, int bz0, PalettedContainer<BlockState>[] states, int[] groundY, boolean[] dryCol)
            throws ReflectiveOperationException {
        final Decided decided = DECIDED.computeIfAbsent(dim, k -> new Decided());
        final long key = ChunkPos.asLong(disc.x, disc.z);
        final Tree known = decided.get(key);
        if (known != null) {
            return known;
        }
        final int lx = disc.x - bx0;
        final int lz = disc.z - bz0;
        final boolean here = lx >= 0 && lx < 16 && lz >= 0 && lz < 16;
        final int gy;
        final boolean dry;
        BlockState dirt = null;
        if (here) {
            gy = groundY[lz * 16 + lx];
            dry = dryCol[lz * 16 + lx] && gy >= level.getMinBuildHeight();
            dirt = stateAt(states, level.getMinSection(), lx, gy, lz);
        } else {
            // The floor under any water (OCEAN_FLOOR_WG), and wet below sea level, as Unium's own ground is.
            gy = level.getChunkSource().getGenerator().getBaseHeight(disc.x, disc.z, Heightmap.Types.OCEAN_FLOOR_WG, level,
                    level.getChunkSource().randomState()) - 1;
            dry = gy >= level.getSeaLevel() - 1;
        }
        Tree tree = dry ? choose(level, db, seed, disc, gy, dirt, true) : null;
        if (tree != null && tree.shape() != null && reachesReal(level, tree)) {
            leftOut.increment();
            tree = null;
        }
        if (tree == null) {
            tree = new Tree(disc.x, gy, disc.z, null, null, null, true, null, null);
        }
        return decided.putIfAbsent(key, tree);
    }

    private static boolean reachesReal(ServerLevel level, Tree tree) {
        final int r = tree.shape().reach;
        for (int x = (tree.x() - r) >> 4; x <= (tree.x() + r) >> 4; x++) {
            for (int z = (tree.z() - r) >> 4; z <= (tree.z() + r) >> 4; z++) {
                if (DiscSource.real(level, x, z)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean anyDtBiome(ServerLevel level, BiomeDatabase db, int bx0, int bz0, int[] groundY, boolean[] dryCol) {
        for (int qx = 2; qx < 16; qx += 4) {
            for (int qz = 2; qz < 16; qz += 4) {
                final int c = qz * 16 + qx;
                if (!dryCol[c]) {
                    continue;
                }
                final Holder<Biome> b = level.getUncachedNoiseBiome((bx0 + qx) >> 2, groundY[c] >> 2, (bz0 + qz) >> 2);
                final BiomeDatabase.EntryReader e = db.getEntry(b);
                if (e != null && !e.isBlacklisted()) {
                    final BiomePropertySelectors.SpeciesSelection s = e.getSpeciesSelector()
                            .getSpecies(new BlockPos(bx0 + qx, groundY[c], bz0 + qz), Blocks.GRASS_BLOCK.defaultBlockState(),
                                    RandomSource.create(0L));
                    if (s != null && s.isHandled()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static Tree decide(ServerLevel level, ResourceLocation dim, BiomeDatabase db, long seed, PoissonDisc disc, int lx,
                               int lz, PalettedContainer<BlockState>[] states, int minSection, int[] groundY, boolean[] dryCol) {
        final Map<Long, Tree> memo = MEMO.computeIfAbsent(dim, k -> new ConcurrentHashMap<>());
        final long key = ChunkPos.asLong(disc.x, disc.z);
        final boolean owned = lx >= 0 && lx < 16 && lz >= 0 && lz < 16;
        if (!owned) {
            final Tree known = memo.get(key);
            if (known != null) {
                return new Tree(known.x(), known.y(), known.z(), known.shape(), known.log(), known.leaf(), false, known.species(), known.biome());
            }
        }
        final int clx = Math.max(0, Math.min(15, lx));
        final int clz = Math.max(0, Math.min(15, lz));
        final int c = clz * 16 + clx;
        if (!dryCol[c] || groundY[c] < level.getMinBuildHeight()) {
            return remember(memo, key, new Tree(disc.x, groundY[c], disc.z, null, null, null, owned, null, null), owned);
        }
        final int gy = groundY[c];
        final Tree chosen = choose(level, db, seed, disc, gy, owned ? stateAt(states, minSection, clx, gy, clz) : null, owned);
        return remember(memo, key, chosen == null ? new Tree(disc.x, gy, disc.z, null, null, null, owned, null, null)
                : new Tree(chosen.x(), chosen.y(), chosen.z(), chosen.shape(), chosen.log(), chosen.leaf(), owned, chosen.species(),
                chosen.biome()), owned);
    }

    /** The species, chance and shape for a disc on ground {@code gy}: a tree, a tree with no shape, or {@code null}. */
    private static Tree choose(ServerLevel level, BiomeDatabase db, long seed, PoissonDisc disc, int gy, BlockState dirtSeen,
                               boolean owned) {
        BlockState dirt = dirtSeen;
        final BlockPos ground = new BlockPos(disc.x, gy, disc.z);
        if (dirt == null || dirt.isAir()) {
            dirt = Blocks.GRASS_BLOCK.defaultBlockState();
        }
        final RandomSource rnd = new LegacyRandomSource(mix(seed ^ disc.x * 0x9E3779B97F4A7C15L ^ disc.z * 0xC2B2AE3D27D4EB4FL));
        final Holder<Biome> biome = level.getUncachedNoiseBiome(disc.x >> 2, gy >> 2, disc.z >> 2);
        final BiomeDatabase.EntryReader entry = db.getEntry(biome);
        final Tree none = null;
        if (entry == null || entry.isBlacklisted()) {
            return none;
        }
        final BiomePropertySelectors.SpeciesSelection sel = entry.getSpeciesSelector().getSpecies(ground, dirt, rnd);
        if (sel == null || !sel.isHandled()) {
            return none;
        }
        final Species species = sel.getSpecies();
        if (species == null || !species.isValid() || !species.isAcceptableSoilForWorldgen(dirt)) {
            return none;
        }
        if (entry.getChanceSelector().getChance(new MathContext(ground, rnd, species, disc.radius))
                != BiomePropertySelectors.Chance.OK) {
            return none;
        }
        final Direction facing = CoordUtils.getRandomDir(rnd);
        final ResourceLocation name = species.getRegistryName();
        final JoCode code = JoCodeRegistry.getCodes(name, false).isEmpty() ? null
                : JoCodeRegistry.getRandomCode(name, disc.radius, rnd);
        if (code == null) {
            if (owned) {
                noCode.increment();
            }
            return none;
        }
        final TreeShape shape = shape(species, code, facing.ordinal(), disc.radius);
        if (shape.branches.length == 0) {
            // Rotted away whole: Dynamic Trees' handleRot reports it and generate stops, its leaves aged off.
            return none;
        }
        final BlockState log = log(species);
        final BlockState leaf = leaf(species);
        if (log == null && leaf == null) {
            // Neither a plain log nor any leaves to draw with: no tree, counted so /fttrees shows it.
            if (owned) {
                noLook.increment();
            }
            return none;
        }
        return new Tree(disc.x, gy, disc.z, shape, log, leaf, owned, name.toString(),
                biome.unwrapKey().map(k -> k.location().toString()).orElse("?"));
    }

    private static Tree remember(Map<Long, Tree> memo, long key, Tree tree, boolean owned) {
        if (owned) {
            if (memo.size() >= MEMO_CAP) {
                memo.clear();
            }
            memo.put(key, tree);
        }
        return tree;
    }

    static TreeShape shape(Species species, JoCode code, int facing, int radius) {
        final LeavesProperties leaves = species.getLeavesProperties();
        final ShapeKey k = new ShapeKey(code, facing, radius, leaves);
        TreeShape s = SHAPES.get(k);
        if (s == null) {
            final SimpleVoxmap cluster = leaves.getCellKit() == null ? null : leaves.getCellKit().getLeafCluster();
            if (cluster == null) {
                // No leaf cluster (Dynamic Trees' null cell kit, seen in the second round on a species the pack hosts;
                // a cactus-like species, which Dynamic Trees Plus grows with no leaves and no rot): branches only.
                s = TreeShape.branchesOnly(code.instructions, facing);
                if (SHAPES.size() >= SHAPE_CAP) {
                    SHAPES.clear();
                }
                SHAPES.put(k, s);
                return s;
            }
            final List<Integer> offs = new ArrayList<>();
            for (SimpleVoxmap.VoxmapCell cell : cluster.getAllNonZeroCells()) {
                if (cell.getValue() > 0) {
                    final BlockPos p = cell.getPos();
                    offs.add(p.getX());
                    offs.add(p.getY());
                    offs.add(p.getZ());
                }
            }
            final int[] o = new int[offs.size()];
            for (int i = 0; i < o.length; i++) {
                o[i] = offs.get(i);
            }
            s = TreeShape.of(code.instructions, facing, radius, o, cluster.getLenX(), cluster.getLenZ(),
                    species.getWorldGenLeafMapHeight(), leaves instanceof PalmLeavesProperties);
            if (SHAPES.size() >= SHAPE_CAP) {
                SHAPES.clear();
            }
            SHAPES.put(k, s);
        }
        return s;
    }

    private static BlockState log(Species species) {
        final Block b = species.getFamily().getPrimitiveLog().orElse(null);
        if (b == null || b == Blocks.AIR) {
            return null;
        }
        BlockState s = b.defaultBlockState();
        if (s.hasProperty(RotatedPillarBlock.AXIS)) {
            s = s.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        }
        return s;
    }

    private static BlockState leaf(Species species) {
        final LeavesProperties lp = species.getLeavesProperties();
        BlockState s = lp.getPrimitiveLeaves();
        if (s == null || s.isAir()) {
            s = lp.getDynamicLeavesState();
        }
        if (s == null || s.isAir()) {
            return null;
        }
        if (s.hasProperty(BlockStateProperties.PERSISTENT)) {
            s = s.setValue(BlockStateProperties.PERSISTENT, Boolean.TRUE);
        }
        if (s.hasProperty(LeavesBlock.DISTANCE)) {
            s = s.setValue(LeavesBlock.DISTANCE, 1);
        }
        return s;
    }

    private static int draw(Tree tree, int bx0, int bz0, PalettedContainer<BlockState>[] states, int minSection, int maxY,
                            int[] groundY, int[] topY, boolean[] dryCol, int highest) {
        final TreeShape s = tree.shape();
        if (tree.leaf() != null) {
            highest = cells(s.leaves, tree, bx0, bz0, tree.leaf(), true, states, minSection, maxY, groundY, topY, dryCol, highest);
        }
        if (tree.log() != null) {
            highest = cells(s.branches, tree, bx0, bz0, tree.log(), false, states, minSection, maxY, groundY, topY, dryCol, highest);
        }
        return highest;
    }

    private static int cells(int[] cells, Tree tree, int bx0, int bz0, BlockState state, boolean onlyAir,
                             PalettedContainer<BlockState>[] states, int minSection, int maxY, int[] groundY, int[] topY,
                             boolean[] dryCol, int highest) {
        for (int i = 0; i < cells.length; i += 3) {
            final int lx = tree.x() + cells[i] - bx0;
            final int lz = tree.z() + cells[i + 2] - bz0;
            if (lx < 0 || lx > 15 || lz < 0 || lz > 15) {
                continue;
            }
            final int col = lz * 16 + lx;
            final int y = tree.y() + cells[i + 1];
            if (!dryCol[col] || y <= groundY[col] || y > maxY) {
                continue;
            }
            if (onlyAir) {
                final BlockState there = stateAt(states, minSection, lx, y, lz);
                if (there != null && !there.isAir()) {
                    continue;
                }
            }
            set(states, minSection, lx, y, lz, state);
            if (y + 1 > topY[col]) {
                topY[col] = y + 1;
                if (y > highest) {
                    highest = y;
                }
            }
        }
        return highest;
    }

    static BlockState stateAt(PalettedContainer<BlockState>[] states, int minSection, int x, int y, int z) {
        final int i = (y >> 4) - minSection;
        if (i < 0 || i >= states.length || states[i] == null) {
            return null;
        }
        return states[i].get(x, y & 15, z);
    }

    // Unium's own PreviewTerrain.set does the same; ours, so no call goes into its package-private class.
    private static void set(PalettedContainer<BlockState>[] states, int minSection, int x, int y, int z, BlockState state) {
        final int i = (y >> 4) - minSection;
        if (i < 0 || i >= states.length) {
            return;
        }
        PalettedContainer<BlockState> c = states[i];
        if (c == null) {
            c = new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY, Blocks.AIR.defaultBlockState(),
                    PalettedContainer.Strategy.SECTION_STATES);
            states[i] = c;
        }
        c.getAndSetUnchecked(x, y & 15, z, state);
    }

    /** The {@code level} field of Unium's {@code PreviewTerrain.Shape} (the same in 2.0.1 and 2.1). */
    static ServerLevel level(Object shape) throws ReflectiveOperationException {
        Field f = LEVEL_FIELD.get(shape.getClass());
        if (f == null) {
            f = shape.getClass().getDeclaredField("level");
            f.setAccessible(true);
            LEVEL_FIELD.put(shape.getClass(), f);
        }
        return (ServerLevel) f.get(shape);
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 33)) * 0xFF51AFD7ED558CCDL;
        z = (z ^ (z >>> 33)) * 0xC4CEB9FE1A85EC53L;
        return z ^ (z >>> 33);
    }

    // Unium's own switch for preview trees (BiomePreview.TREES, -Dunium.previewTrees), read once.
    private static boolean uniumTrees() throws ReflectiveOperationException {
        Boolean on = uniumTrees;
        if (on == null) {
            final Field f = Class.forName("space.yuna.boost.BiomePreview").getDeclaredField("TREES");
            f.setAccessible(true);
            on = f.getBoolean(null);
            uniumTrees = on;
        }
        return on;
    }

    /** Forgets what one world taught it (a stopped server), a failure included. */
    public static void clear() {
        forgetTrees();
        DiscSource.clear();
    }

    /**
     * Forgets the decided trees and their shapes, and paints again after a failure. A {@code /reload} empties and refills
     * Dynamic Trees' species tables and tree codes: what was decided before is of the old ones, and a preview built while
     * they are being filled can fail. The disc layouts are kept: the trees stand where they stood.
     */
    static void forgetTrees() {
        MEMO.clear();
        DECIDED.clear();
        SHAPES.clear();
        broken = false;
    }

    /** One line for the log. */
    public static String summary() {
        final long n = calls.sum();
        return String.format(java.util.Locale.ROOT, "Fix %s: %d preview chunks seen (%.3f ms each, all included), %d painted, "
                        + "%d trees, %d with no tree code, %d with nothing to draw with, %d skipped on an error, %d left out at real land, %d chunks left to Unium; %s", FIX_ID, n,
                n == 0 ? 0.0 : nanos.sum() / 1e6 / n, chunks.sum(), trees.sum(), noCode.sum(), noLook.sum(), treeErrors.sum(), leftOut.sum(), handedBack.sum(),
                DiscSource.summary());
    }
}
