package net.faetouched.fixes.fix.unium;

import com.dtteam.dynamictrees.block.branch.TrunkShellBlock;
import com.dtteam.dynamictrees.block.leaves.DynamicLeavesBlock;
import com.dtteam.dynamictrees.block.soil.SoilBlock;
import com.dtteam.dynamictrees.tree.species.Species;
import net.minecraft.core.registries.BuiltInRegistries;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.faetouched.fixes.core.FixSwitches;
import net.faetouched.fixes.core.FixesMixinPlugin;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The commands of {@link DtPreviewTrees} (B-230): {@code /fttrees}, the fix's figures so far, registered whenever the
 * fix is armed; and the parity test, {@code /fttrees parity}, registered only with
 * {@code -Dfaetouched.fixes.unium_dt_preview.probe=true}, which builds Unium's preview of a patch of land, then lets the
 * real chunks generate and compares their trees.
 *
 * <p>{@code /fttrees parity <label> <biome> <x> <z> [inner]}: finds the biome nearest to (x, z); generates a 7x7-chunk
 * patch of the same biome 3,000 blocks east first and shows it to Unium's learning (as a player flying through it
 * would, so Unium's own crowns get their chance); builds the previews of {@code inner} x {@code inner} chunks (default
 * 6) through Unium's own builders, as its worker would; then force-loads those chunks and a two-chunk ring and
 * measures. It prints {@code [ft-parity] ...} lines and writes {@code local/unium-parity/<label>-<biome>.json}.
 *
 * <p>What it leaves untested: Unium's choice of which chunks to preview and when (its player-driven planning), the
 * client drawing the preview, and a preview built after a chunk was saved half-made and loaded again. Its guard covers
 * the rejoin case: previews of chunks that are loaded, then of the same chunks saved and unloaded, must leave Dynamic
 * Trees' disc data for them unchanged.
 */
public final class ParityProbe {

    static final boolean ON = Boolean.parseBoolean(System.getProperty(FixSwitches.PREFIX + DtPreviewTrees.FIX_ID + ".probe"));

    private static final ThreadLocal<Captured> SLOT = new ThreadLocal<>();
    private static final ThreadLocal<List<Object[]>> DRAWN = new ThreadLocal<>();
    private static final String TAG = "[ft-parity] ";
    private static final int RING = 2;
    private static final int WARM = 3;
    private static final int WARM_OFFSET = 3000;
    private static final int MATCH = 2;
    private static final int SHIFT_X = 7;
    private static final int SHIFT_Z = 5;

    private static Run running;

    private ParityProbe() {
    }

    /** What the preview painter left in one chunk. */
    record Captured(int cx, int cz, PalettedContainer<BlockState>[] states, int[] groundY, int[] topY, boolean[] dryCol) {
    }

    /** Called by the painter for each tree it draws in its own chunk: kept only while the probe builds a preview. */
    static void drawn(int x, int z, String species, String biome, int y, TreeShape shape) {
        if (!ON) {
            return;
        }
        final List<Object[]> list = DRAWN.get();
        if (list != null) {
            list.add(new Object[]{x, z, species, biome, y, shape});
        }
    }

    /** Called by the mixin after a preview chunk's trees are painted; copies them only while the probe asks. */
    public static void painted(int cx, int cz, PalettedContainer<BlockState>[] states, int[] groundY, int[] topY,
                               boolean[] dryCol) {
        if (!ON || SLOT.get() == null) {
            return;
        }
        @SuppressWarnings("unchecked")
        final PalettedContainer<BlockState>[] copy = new PalettedContainer[states.length];
        for (int i = 0; i < states.length; i++) {
            copy[i] = states[i] == null ? null : states[i].copy();
        }
        SLOT.set(new Captured(cx, cz, copy, groundY.clone(), topY.clone(), dryCol.clone()));
    }

    /**
     * Called by the mod's entry point when the fix is armed: logs the fix's figures when a server stops (and forgets its
     * memo), forgets the decided trees after a {@code /reload}, registers {@code /fttrees} (the figures so far, for an
     * operator), and with the probe switch on its {@code parity} branch.
     */
    public static void setup() {
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> {
            FixesMixinPlugin.LOG.info(DtPreviewTrees.summary());
            DtPreviewTrees.clear();
        });
        // Posted with no player when a /reload is through, after Dynamic Trees has taken its new trees.
        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class, event -> {
            if (event.getPlayer() == null) {
                DtPreviewTrees.forgetTrees();
            }
        });
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> {
            final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("fttrees").requires(s -> s.hasPermission(2))
                    .executes(c -> {
                        final String line = DtPreviewTrees.summary();
                        c.getSource().sendSuccess(() -> Component.literal(line), false);
                        return 1;
                    });
            if (ON) {
                root.then(parity());
            }
            e.getDispatcher().register(root);
        });
        if (!ON) {
            return;
        }
        FixesMixinPlugin.LOG.warn("Fix {}: the parity probe's /fttrees parity command is registered (-D{}{}.probe=true)",
                DtPreviewTrees.FIX_ID, FixSwitches.PREFIX, DtPreviewTrees.FIX_ID);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> parity() {
        return Commands.literal("parity")
                        .then(Commands.argument("label", StringArgumentType.word())
                                .then(Commands.argument("biome", StringArgumentType.string())
                                        .then(Commands.argument("x", IntegerArgumentType.integer())
                                                .then(Commands.argument("z", IntegerArgumentType.integer())
                                                        .executes(c -> start(c.getSource().getServer(),
                                                                StringArgumentType.getString(c, "label"),
                                                                StringArgumentType.getString(c, "biome"),
                                                                IntegerArgumentType.getInteger(c, "x"),
                                                                IntegerArgumentType.getInteger(c, "z"), 6))
                                                        .then(Commands.argument("inner", IntegerArgumentType.integer(1, 12))
                                                                .executes(c -> start(c.getSource().getServer(),
                                                                        StringArgumentType.getString(c, "label"),
                                                                        StringArgumentType.getString(c, "biome"),
                                                                        IntegerArgumentType.getInteger(c, "x"),
                                                                        IntegerArgumentType.getInteger(c, "z"),
                                                                        IntegerArgumentType.getInteger(c, "inner"))))))));
    }

    private static int start(MinecraftServer server, String label, String biome, int x, int z, int inner) {
        if (running != null) {
            FixesMixinPlugin.LOG.info(TAG + "busy: {} is still running", running.label);
            return 0;
        }
        try {
            running = new Run(server.overworld(), label, biome, x, z, inner);
        } catch (Exception ex) {
            FixesMixinPlugin.LOG.info(TAG + "{} {} SKIP {}", label, biome, ex.toString());
            FixesMixinPlugin.LOG.info(TAG + "done {} {}", label, biome);
        }
        return 1;
    }

    private static void tick(MinecraftServer server) {
        final Run r = running;
        if (r == null) {
            return;
        }
        try {
            if (r.step()) {
                running = null;
            }
        } catch (Exception ex) {
            running = null;
            r.release();
            FixesMixinPlugin.LOG.error(TAG + "{} {} FAILED", r.label, r.biomeId, ex);
            FixesMixinPlugin.LOG.info(TAG + "done {} {}", r.label, r.biomeId);
        }
    }

    // ------------------------------------------------------------------ one run

    private static final class Run {
        final ServerLevel level;
        final String label;
        final String biomeId;
        final ResourceKey<Biome> key;
        final int inner;
        final int c0x;
        final int c0z;
        final int w0x;
        final int w0z;
        int phase;
        final List<long[]> forced = new ArrayList<>();
        final List<Captured> previews = new ArrayList<>();
        final List<Object[]> drawnTrees = new ArrayList<>();
        long previewNanos;
        final long t0 = System.nanoTime();
        int waited;
        String guardLoaded = "null";
        String guardSaved = "null";
        String guardControl = "null";
        String guardEdge = "null";
        String discsJson = "null";

        Run(ServerLevel level, String label, String biomeId, int x, int z, int inner) {
            this.level = level;
            this.label = label;
            this.biomeId = biomeId;
            this.inner = inner;
            this.key = ResourceKey.create(Registries.BIOME, ResourceLocation.parse(biomeId));
            if (level.registryAccess().registryOrThrow(Registries.BIOME).getHolder(key).isEmpty()) {
                throw new IllegalArgumentException("no biome " + biomeId);
            }
            final BlockPos at = find(level, key, x, z);
            final BlockPos warm = find(level, key, x + WARM_OFFSET, z);
            // The inner area is centred on the found spot.
            this.c0x = (at.getX() >> 4) - inner / 2;
            this.c0z = (at.getZ() >> 4) - inner / 2;
            this.w0x = warm.getX() >> 4;
            this.w0z = warm.getZ() >> 4;
            FixesMixinPlugin.LOG.info(TAG + "{} {} test at chunk {} {} ({}x{}), warm-up at chunk {} {}", label, biomeId, c0x, c0z,
                    inner, inner, w0x, w0z);
        }

        private static BlockPos find(ServerLevel level, ResourceKey<Biome> key, int x, int z) {
            final var found = level.findClosestBiome3d(h -> h.is(key), new BlockPos(x, 64, z), 6400, 32, 64);
            if (found == null) {
                throw new IllegalStateException("biome not found within 6400 blocks of " + x + " " + z);
            }
            // findClosestBiome3d answers the first point it meets, usually an edge: move twice to the middle of the
            // matching points of a 13 x 13 grid (16 blocks apart) around it.
            int cx = found.getFirst().getX();
            int cz = found.getFirst().getZ();
            for (int round = 0; round < 2; round++) {
                long sx = 0;
                long sz = 0;
                int n = 0;
                for (int i = -6; i <= 6; i++) {
                    for (int j = -6; j <= 6; j++) {
                        final int x2 = cx + i * 16;
                        final int z2 = cz + j * 16;
                        final int y2 = level.getChunkSource().getGenerator().getBaseHeight(x2, z2, Heightmap.Types.WORLD_SURFACE_WG,
                                level, level.getChunkSource().randomState());
                        if (level.getUncachedNoiseBiome(x2 >> 2, y2 >> 2, z2 >> 2).is(key)) {
                            sx += x2;
                            sz += z2;
                            n++;
                        }
                    }
                }
                if (n > 0) {
                    cx = (int) (sx / n);
                    cz = (int) (sz / n);
                }
            }
            return new BlockPos(cx, 64, cz);
        }

        /** One tick's work; true when finished. */
        boolean step() throws ReflectiveOperationException, IOException {
            switch (phase) {
                case 0 -> {
                    force(w0x - WARM, w0z - WARM, 2 * WARM + 1);
                    phase = 1;
                }
                case 1 -> {
                    if (loaded()) {
                        final Method observe = Unium.method("BiomePreview", "observe", 1);
                        for (long[] p : forced) {
                            final LevelChunk ch = level.getChunkSource().getChunkNow((int) p[0], (int) p[1]);
                            // Unium looks at every second chunk it is shown: show each twice.
                            observe.invoke(null, ch);
                            observe.invoke(null, ch);
                        }
                        guardLoaded = guard(); // the warm-up chunks are loaded: previews of them must change nothing
                        release();
                        waited = 0;
                        phase = 10;
                    }
                }
                case 10 -> {
                    // Wait for the warm-up chunks to be saved and unloaded, as after leaving and rejoining.
                    if (unloadedWarm() || ++waited > 1200) {
                        guardSaved = guard();
                        guardControl = control();
                        guardEdge = edge();
                        phase = 2;
                    }
                }
                case 2 -> {
                    final long[] d0 = discCounts();
                    buildPreviews();
                    final long[] d1 = discCounts();
                    discsJson = "{\"read\":" + (d1[0] - d0[0]) + ",\"laidOut\":" + (d1[1] - d0[1]) + ",\"private\":"
                            + (d1[2] - d0[2]) + ",\"refused\":" + (d1[3] - d0[3]) + "}";
                    phase = 3;
                }
                case 3 -> {
                    force(c0x - RING, c0z - RING, inner + 2 * RING);
                    phase = 4;
                }
                case 4 -> {
                    if (loaded()) {
                        measure();
                        release();
                        return true;
                    }
                }
                default -> {
                    return true;
                }
            }
            return false;
        }

        void force(int x0, int z0, int n) {
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    level.setChunkForced(x0 + i, z0 + j, true);
                    forced.add(new long[]{x0 + i, z0 + j});
                }
            }
        }

        boolean loaded() {
            for (long[] p : forced) {
                if (level.getChunkSource().getChunkNow((int) p[0], (int) p[1]) == null) {
                    return false;
                }
            }
            return true;
        }

        void release() {
            for (long[] p : forced) {
                level.setChunkForced((int) p[0], (int) p[1], false);
            }
            forced.clear();
        }

        // The warm-up's middle 5 x 5 chunks: their disc data as Dynamic Trees holds it, then previews of them, then again.
        // Returns {"chunks":25,"loaded":n,"changed":n,"laidOut":n}; changed and laidOut must be 0.
        String guard() throws ReflectiveOperationException {
            final Object shape = Unium.method("Previews", "shape", 1).invoke(null, level);
            final List<byte[]> before = new ArrayList<>();
            int loadedNow = 0;
            for (int i = -2; i <= 2; i++) {
                for (int j = -2; j <= 2; j++) {
                    before.add(DiscSource.heldData(level, w0x + i, w0z + j));
                    if (level.getChunkSource().getChunkNow(w0x + i, w0z + j) != null) {
                        loadedNow++;
                    }
                }
            }
            final long laid0 = DiscSource.laidOut.sum();
            for (int i = -2; i <= 2; i++) {
                for (int j = -2; j <= 2; j++) {
                    SLOT.set(new Captured(w0x + i, w0z + j, null, null, null, null));
                    Unium.build(shape, w0x + i, w0z + j);
                    SLOT.remove();
                }
            }
            int changed = 0;
            int k = 0;
            for (int i = -2; i <= 2; i++) {
                for (int j = -2; j <= 2; j++) {
                    if (!java.util.Arrays.equals(before.get(k++), DiscSource.heldData(level, w0x + i, w0z + j))) {
                        changed++;
                    }
                }
            }
            final String g = "{\"chunks\":25,\"loaded\":" + loadedNow + ",\"changed\":" + changed + ",\"laidOut\":"
                    + (DiscSource.laidOut.sum() - laid0) + "}";
            FixesMixinPlugin.LOG.info(TAG + "{} {} guard: {}", label, biomeId, g);
            return g;
        }

        // The guard's control, which must show a change: Dynamic Trees' own call, made on one saved chunk, as the
        // first version of the fix did for every neighbour.
        String control() throws ReflectiveOperationException {
            final byte[] before = DiscSource.heldData(level, w0x, w0z);
            com.dtteam.dynamictrees.worldgen.feature.DynamicTreeFeature.DISC_PROVIDER.getPoissonDiscs(
                    com.dtteam.dynamictrees.api.worldgen.LevelContext.create(level), new net.minecraft.world.level.ChunkPos(w0x, w0z));
            final boolean changed = !java.util.Arrays.equals(before, DiscSource.heldData(level, w0x, w0z));
            final String g = "{\"heldBefore\":" + (before != null) + ",\"changed\":" + changed + "}";
            FixesMixinPlugin.LOG.info(TAG + "{} {} guard control (Dynamic Trees asked directly): {}", label, biomeId, g);
            return g;
        }

        // A new chunk beside saved, unloaded land (the first such chunk east of the warm-up's middle) must not be laid out
        // in Dynamic Trees' provider: its saved neighbour's discs are not in the map. Its control, a new chunk in fresh
        // land two chunks west of the test area's ring, must be.
        String edge() throws ReflectiveOperationException {
            final Object shape = Unium.method("Previews", "shape", 1).invoke(null, level);
            int ex = Integer.MIN_VALUE;
            for (int x = w0x + 1; x < w0x + 64; x++) {
                if (DiscSource.status(level, x, w0z) == null && DiscSource.notOnDisk(level, x, w0z)) {
                    ex = x;
                    break;
                }
            }
            String next = "null";
            if (ex != Integer.MIN_VALUE) {
                final boolean westSaved = DiscSource.status(level, ex - 1, w0z) == null && !DiscSource.notOnDisk(level, ex - 1, w0z);
                next = previewOne(shape, ex, w0z) + ",\"westSaved\":" + westSaved + "}";
            }
            final int ox = c0x - RING - 2;
            final String open = previewOne(shape, ox, c0z) + "}";
            final String g = "{\"beside\":" + next + ",\"open\":" + open + "}";
            FixesMixinPlugin.LOG.info(TAG + "{} {} guard edge: {}", label, biomeId, g);
            return g;
        }

        // Previews one chunk and says whether the painter drew it and whether it laid the chunk out (an open JSON object).
        String previewOne(Object shape, int cx, int cz) throws ReflectiveOperationException {
            final long laid0 = DiscSource.laidOut.sum();
            final long painted0 = DtPreviewTrees.chunks.sum();
            SLOT.set(new Captured(cx, cz, null, null, null, null));
            Unium.build(shape, cx, cz);
            SLOT.remove();
            return "{\"chunk\":[" + cx + "," + cz + "],\"painted\":" + (DtPreviewTrees.chunks.sum() - painted0) + ",\"laidOut\":"
                    + (DiscSource.laidOut.sum() - laid0);
        }

        // Species, looks and heights of the inner area's trees (B-230's second round): real trees by species and by the
        // leaves they show, the far view's trunks by the leaves near their top, and the painter's own trees by species.
        String populations(int side, int margin, int rSide, int[] pGround, int[] pTop, List<int[]> pTrunks, int[] rTop,
                           List<int[]> rTrees, List<Species> rSpecies) {
            final Population realSpecies = new Population();
            final Population realLooks = new Population();
            final Population realByBiome = new Population();
            for (int i = 0; i < rTrees.size(); i++) {
                final int[] t = rTrees.get(i);
                if (t[0] < 0 || t[0] >= side || t[1] < 0 || t[1] >= side) {
                    continue;
                }
                final int top = heightNear(rTop, rSide, t[0] + margin, t[1] + margin);
                final int h = top == Integer.MIN_VALUE ? 0 : top - t[2];
                if (h <= 0) {
                    continue;
                }
                final Species sp = rSpecies.get(i);
                realSpecies.add(sp == null || !sp.isValid() ? "none" : sp.getRegistryName().toString(), h);
                realLooks.add(sp == null || !sp.isValid() ? "none" : look(sp), h);
                final int wx = (c0x << 4) + t[0];
                final int wz = (c0z << 4) + t[1];
                final String bio = level.getUncachedNoiseBiome(wx >> 2, t[2] >> 2, wz >> 2).unwrapKey()
                        .map(k -> k.location().toString()).orElse("?");
                realByBiome.add(bio + " " + (sp == null || !sp.isValid() ? "none" : sp.getRegistryName().toString()), h);
            }
            final Population viewLooks = new Population();
            for (int[] t : pTrunks) {
                final int top = heightNear(pTop, side, t[0], t[1]);
                final int g = pGround[t[1] * side + t[0]];
                viewLooks.add(leavesNear(t[0], t[1], side), top == Integer.MIN_VALUE ? 0 : Math.max(top - g, 0));
            }
            final Population drawn = new Population();
            final Population drawnByBiome = new Population();
            final int bx0 = c0x << 4;
            final int bz0 = c0z << 4;
            for (Object[] d : drawnTrees) {
                final int x = (Integer) d[0] - bx0;
                final int z = (Integer) d[1] - bz0;
                if (x < 0 || x >= side || z < 0 || z >= side) {
                    continue;
                }
                final int top = heightNear(pTop, side, x, z);
                final int g = pGround[z * side + x];
                final int dh = top == Integer.MIN_VALUE || g == Integer.MIN_VALUE ? 0 : Math.max(top - g, 0);
                drawn.add((String) d[2], dh);
                drawnByBiome.add(d[3] + " " + d[2], dh);
            }
            FixesMixinPlugin.LOG.info(TAG + "{} {} looks gap {}, species gap {}, heights: real {} far view {} (quantiles {} apart, shifted {})",
                    label, biomeId, f(Population.gap(realLooks, viewLooks)), f(Population.gap(realSpecies, drawn)),
                    java.util.Arrays.toString(realLooks.quantiles()), java.util.Arrays.toString(viewLooks.quantiles()),
                    f(Population.quantileGap(realLooks, viewLooks)), f(Population.quantileShift(realLooks, viewLooks)));
            return "{\"realSpecies\":" + realSpecies.json() + ",\"realLooks\":" + realLooks.json() + ",\"viewLooks\":"
                    + viewLooks.json() + ",\"drawn\":" + drawn.json() + ",\"looksGap\":" + f(Population.gap(realLooks, viewLooks))
                    + ",\"speciesGap\":" + f(Population.gap(realSpecies, drawn)) + ",\"heightGap\":"
                    + f(Population.quantileGap(realLooks, viewLooks)) + ",\"heightShift\":"
                    + f(Population.quantileShift(realLooks, viewLooks)) + ",\"perSpecies\":" + Population.perKey(realSpecies, drawn, 3) + ",\"perBiomeSpecies\":"
                    + Population.perKey(realByBiome, drawnByBiome, 3) + "}";
        }

        // Cut crowns (B-230's third round): for each tree a preview drew in its own chunk, every cell of its shape that
        // falls in another chunk of the area must be painted there too (unless that column is wet, or the cell is at or
        // under that chunk's ground, where the painter never draws). A tree with one such cell missing is cut.
        String cuts(int minSection) {
            int crossing = 0;
            int cut = 0;
            int missing = 0;
            final java.util.Map<Long, Captured> byChunk = new java.util.HashMap<>();
            for (Captured cap : previews) {
                byChunk.put(net.minecraft.world.level.ChunkPos.asLong(cap.cx(), cap.cz()), cap);
            }
            final int maxY = level.getMaxBuildHeight() - 1;
            for (Object[] d : drawnTrees) {
                final int tx = (Integer) d[0];
                final int tz = (Integer) d[1];
                final int ty = (Integer) d[4];
                final TreeShape shape = (TreeShape) d[5];
                boolean crosses = false;
                int miss = 0;
                for (int[] cells : new int[][]{shape.branches, shape.leaves}) {
                    for (int i = 0; i < cells.length; i += 3) {
                        final int wx = tx + cells[i];
                        final int wz = tz + cells[i + 2];
                        if ((wx >> 4) == (tx >> 4) && (wz >> 4) == (tz >> 4)) {
                            continue;
                        }
                        final Captured cap = byChunk.get(net.minecraft.world.level.ChunkPos.asLong(wx >> 4, wz >> 4));
                        if (cap == null) {
                            continue; // outside the area
                        }
                        crosses = true;
                        final int c = (wz & 15) * 16 + (wx & 15);
                        final int y = ty + cells[i + 1];
                        if (!cap.dryCol()[c] || y <= cap.groundY()[c] || y > maxY) {
                            continue;
                        }
                        final BlockState st = DtPreviewTrees.stateAt(cap.states(), minSection, wx & 15, y, wz & 15);
                        if (st == null || st.isAir()) {
                            miss++;
                        }
                    }
                }
                if (crosses) {
                    crossing++;
                    if (miss > 0) {
                        cut++;
                        missing += miss;
                    }
                }
            }
            FixesMixinPlugin.LOG.info(TAG + "{} {} cut crowns: {} of {} trees crossing a border, {} cells missing", label, biomeId,
                    cut, crossing, missing);
            return "{\"crossing\":" + crossing + ",\"cut\":" + cut + ",\"missingCells\":" + missing + "}";
        }

        // The leaves the far view shows over a trunk: the highest leaves block within one column of it, as its plain leaves.
        String leavesNear(int x, int z, int side) {
            final int minSection = level.getMinSection();
            BlockState best = null;
            int bestY = Integer.MIN_VALUE;
            for (Captured cap : previews) {
                final int ox = (cap.cx() - c0x) * 16;
                final int oz = (cap.cz() - c0z) * 16;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        final int lx = x + dx - ox;
                        final int lz = z + dz - oz;
                        if (lx < 0 || lx > 15 || lz < 0 || lz > 15) {
                            continue;
                        }
                        for (int y = cap.topY()[lz * 16 + lx] - 1; y > cap.groundY()[lz * 16 + lx] && y > bestY; y--) {
                            final BlockState s = DtPreviewTrees.stateAt(cap.states(), minSection, lx, y, lz);
                            if (s != null && s.is(BlockTags.LEAVES)) {
                                best = s;
                                bestY = y;
                                break;
                            }
                        }
                    }
                }
            }
            return best == null ? "none" : look(best);
        }

        boolean unloadedWarm() throws ReflectiveOperationException {
            for (int i = -2; i <= 2; i++) {
                for (int j = -2; j <= 2; j++) {
                    if (DiscSource.status(level, w0x + i, w0z + j) != null || DiscSource.heldData(level, w0x + i, w0z + j) != null) {
                        return false;
                    }
                }
            }
            return true;
        }

        static long[] discCounts() {
            return new long[]{DiscSource.read.sum(), DiscSource.laidOut.sum(), DiscSource.privately.sum(), DiscSource.refused.sum()};
        }

        void buildPreviews() throws ReflectiveOperationException {
            final Object shape = Unium.method("Previews", "shape", 1).invoke(null, level);
            if (shape == null) {
                throw new IllegalStateException("Unium makes no previews in " + level.dimension().location());
            }
            // A shuffled order, fixed by the label's biome, so neighbours' previews come in any order, as in a flight.
            final List<int[]> order = new ArrayList<>();
            for (int i = 0; i < inner; i++) {
                for (int j = 0; j < inner; j++) {
                    order.add(new int[]{c0x + i, c0z + j});
                }
            }
            java.util.Collections.shuffle(order, new java.util.Random(biomeId.hashCode()));
            for (int[] at : order) {
                {
                    final int cx = at[0];
                    final int cz = at[1];
                    SLOT.set(new Captured(cx, cz, null, null, null, null));
                    DRAWN.set(drawnTrees);
                    final long t = System.nanoTime();
                    Unium.build(shape, cx, cz);
                    previewNanos += System.nanoTime() - t;
                    final Captured got = SLOT.get();
                    SLOT.remove();
                    DRAWN.remove();
                    if (got == null || got.states() == null) {
                        throw new IllegalStateException("Unium painted no canopy for chunk " + cx + " " + cz);
                    }
                    previews.add(got);
                }
            }
        }

        // ------------------------------------------------------------ measuring

        void measure() throws IOException {
            final int side = inner * 16;
            final int bx0 = c0x << 4;
            final int bz0 = c0z << 4;
            // Preview grid over the inner area.
            final int[] pGround = new int[side * side];
            final int[] pTop = new int[side * side];
            final boolean[] pLeaf = new boolean[side * side];
            final List<int[]> pTrees = new ArrayList<>();
            final int minSection = level.getMinSection();
            for (Captured cap : previews) {
                final int ox = (cap.cx() - c0x) * 16;
                final int oz = (cap.cz() - c0z) * 16;
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        final int c = z * 16 + x;
                        final int g = (oz + z) * side + ox + x;
                        pGround[g] = cap.dryCol()[c] ? cap.groundY()[c] : Integer.MIN_VALUE;
                        pTop[g] = Integer.MIN_VALUE;
                        if (!cap.dryCol()[c]) {
                            continue;
                        }
                        final int gy = cap.groundY()[c];
                        for (int y = cap.topY()[c] - 1; y > gy; y--) {
                            final BlockState s = DtPreviewTrees.stateAt(cap.states(), minSection, x, y, z);
                            if (s != null && !s.isAir()) {
                                if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)) {
                                    pTop[g] = y;
                                    pLeaf[g] = true;
                                }
                                break;
                            }
                        }
                        // A tree: the lowest log within 10 of the ground with no log beside it at that height (a branch
                        // has one, so branches drawn as logs are not trees). One log is enough: an undergrowth bush is a
                        // single log in its leaves, and the first version, which wanted a second log above, missed every
                        // bush in the far view while counting them among the real trees (B-230's second round).
                        for (int y = gy + 1; y <= gy + 10; y++) {
                            final BlockState s = DtPreviewTrees.stateAt(cap.states(), minSection, x, y, z);
                            if (s != null && s.is(BlockTags.LOGS)) {
                                if (!logBeside(cap, minSection, x, y, z)) {
                                    pTrees.add(new int[]{ox + x, oz + z, y});
                                }
                                break;
                            }
                        }
                    }
                }
            }
            final List<int[]> pTreesKept = suppress(pTrees);
            // Real grid over the inner area plus the shift used by the control.
            final int margin = RING * 16;
            final int rSide = side + 2 * margin;
            final int[] rGround = new int[rSide * rSide];
            final int[] rTop = new int[rSide * rSide];
            final boolean[] rLeaf = new boolean[rSide * rSide];
            final List<int[]> rTrees = new ArrayList<>();
            final List<Species> rSpecies = new ArrayList<>();
            int pure = 0;
            final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int x = 0; x < rSide; x++) {
                for (int z = 0; z < rSide; z++) {
                    final int wx = bx0 - margin + x;
                    final int wz = bz0 - margin + z;
                    final LevelChunk ch = level.getChunkSource().getChunkNow(wx >> 4, wz >> 4);
                    final int g = z * rSide + x;
                    rGround[g] = Integer.MIN_VALUE;
                    rTop[g] = Integer.MIN_VALUE;
                    final int top = ch.getHeight(Heightmap.Types.WORLD_SURFACE, wx & 15, wz & 15);
                    int canopy = Integer.MIN_VALUE;
                    for (int y = top; y > level.getMinBuildHeight(); y--) {
                        final BlockState s = ch.getBlockState(at.set(wx, y, wz));
                        if (s.isAir()) {
                            continue;
                        }
                        if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.getBlock() instanceof TrunkShellBlock) {
                            if (canopy == Integer.MIN_VALUE) {
                                canopy = y;
                            }
                            continue;
                        }
                        if (!s.getFluidState().isEmpty()) {
                            break; // wet: neither side paints trees there
                        }
                        if (!s.blocksMotion() || s.canBeReplaced()) {
                            continue;
                        }
                        rGround[g] = y;
                        if (canopy != Integer.MIN_VALUE) {
                            rTop[g] = canopy;
                            rLeaf[g] = true;
                        }
                        if (s.getBlock() instanceof SoilBlock soil) {
                            rTrees.add(new int[]{x - margin, z - margin, y});
                            rSpecies.add(soil.getSpecies(s, level, new BlockPos(wx, y, wz)));
                        }
                        break;
                    }
                    if (x >= margin && x < margin + side && z >= margin && z < margin + side) {
                        final Holder<Biome> b = level.getUncachedNoiseBiome(wx >> 2, Math.max(rGround[g], 0) >> 2, wz >> 2);
                        if (b.is(key)) {
                            pure++;
                        }
                    }
                }
            }
            final Metrics aligned = compare(side, margin, rSide, pGround, pTop, pLeaf, pTreesKept, rGround, rTop, rLeaf, rTrees, 0, 0);
            final Metrics control = compare(side, margin, rSide, pGround, pTop, pLeaf, pTreesKept, rGround, rTop, rLeaf, rTrees,
                    SHIFT_X, SHIFT_Z);
            final String pop = populations(side, margin, rSide, pGround, pTop, pTreesKept, rTop, rTrees, rSpecies);
            final String cuts = cuts(minSection);
            final double previewMs = previewNanos / 1e6 / previews.size();
            final double purity = pure / (double) (side * side);
            final String mode = DtPreviewTrees.UNIUM_PAINTS ? "unium" : (DtPreviewTrees.SHARE ? "trees" : "trees-private")
                    + (DtPreviewTrees.WHOLE ? "" : "-cut");
            FixesMixinPlugin.LOG.info(TAG + "{} {} mode={} purity={} previewMs={} aligned: {}", label, biomeId, mode, f(purity),
                    f(previewMs), aligned);
            FixesMixinPlugin.LOG.info(TAG + "{} {} control (shifted {} {}): {}", label, biomeId, SHIFT_X, SHIFT_Z, control);
            FixesMixinPlugin.LOG.info(TAG + "{}", DtPreviewTrees.summary());
            final String json = "{\"label\":\"" + label + "\",\"biome\":\"" + biomeId + "\",\"mode\":\"" + mode
                    + "\",\"chunk\":[" + c0x + "," + c0z + "],\"inner\":" + inner + ",\"purity\":" + f(purity)
                    + ",\"previewMsPerChunk\":" + f(previewMs) + ",\"cuts\":" + cuts + ",\"pop\":" + pop + ",\"aligned\":" + aligned.json() + ",\"control\":"
                    + control.json() + ",\"discs\":" + discsJson + ",\"guard\":{\"loaded\":" + guardLoaded + ",\"saved\":" + guardSaved
                    + ",\"control\":" + guardControl + ",\"edge\":" + guardEdge + "}" + ",\"seconds\":" + f((System.nanoTime() - t0) / 1e9) + "}";
            final Path dir = FMLPaths.GAMEDIR.get().resolve("local").resolve("unium-parity");
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(label + "-" + biomeId.replace(':', '_') + ".json"), json, StandardCharsets.UTF_8);
            FixesMixinPlugin.LOG.info(TAG + "done {} {}", label, biomeId);
        }
    }

    /** The plain leaves a leaves block shows: a Dynamic Trees leaves block maps to its primitive leaves. */
    static String look(BlockState s) {
        if (s.getBlock() instanceof DynamicLeavesBlock d) {
            final BlockState p = d.getLeavesProperties().getPrimitiveLeaves();
            if (p != null && !p.isAir()) {
                return BuiltInRegistries.BLOCK.getKey(p.getBlock()).toString();
            }
        }
        return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
    }

    /** The plain leaves a species shows. */
    static String look(Species species) {
        final BlockState p = species.getLeavesProperties().getPrimitiveLeaves();
        if (p != null && !p.isAir()) {
            return BuiltInRegistries.BLOCK.getKey(p.getBlock()).toString();
        }
        return look(species.getLeavesProperties().getDynamicLeavesState());
    }

    // Whether a log sits beside (x, y, z) in the same preview chunk.
    static boolean logBeside(Captured cap, int minSection, int x, int y, int z) {
        final int[][] side = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : side) {
            final int xx = x + d[0];
            final int zz = z + d[1];
            if (xx >= 0 && xx < 16 && zz >= 0 && zz < 16) {
                final BlockState s = DtPreviewTrees.stateAt(cap.states(), minSection, xx, y, zz);
                if (s != null && s.is(BlockTags.LOGS)) {
                    return true;
                }
            }
        }
        return false;
    }

    // Keeps one trunk per cluster: a later trunk within MATCH of a kept one is dropped (branches drawn as logs).
    static List<int[]> suppress(List<int[]> trunks) {
        final List<int[]> kept = new ArrayList<>();
        outer:
        for (int[] t : trunks) {
            for (int[] k : kept) {
                if (Math.abs(k[0] - t[0]) <= MATCH && Math.abs(k[1] - t[1]) <= MATCH) {
                    if (t[2] < k[2]) {
                        k[0] = t[0];
                        k[1] = t[1];
                        k[2] = t[2];
                    }
                    continue outer;
                }
            }
            kept.add(t.clone());
        }
        return kept;
    }

    /** The comparison's figures. */
    record Metrics(int realTrees, int previewTrees, int matched, double recall, double precision, double meanAbsHeightError,
                   double meanHeightBias, double meanRealHeight, double meanPreviewHeight, int realCover, int previewCover,
                   double coverShown, double coverFalse) {

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "real trees %d, preview trees %d, matched %d (recall %s, precision %s), height "
                            + "error %s (bias %s; real %s, preview %s), leaf cover shown %s, false cover %s", realTrees,
                    previewTrees, matched, f(recall), f(precision), f(meanAbsHeightError), f(meanHeightBias), f(meanRealHeight),
                    f(meanPreviewHeight), f(coverShown), f(coverFalse));
        }

        String json() {
            return String.format(Locale.ROOT, "{\"realTrees\":%d,\"previewTrees\":%d,\"matched\":%d,\"recall\":%s,"
                            + "\"precision\":%s,\"meanAbsHeightError\":%s,\"meanHeightBias\":%s,\"meanRealHeight\":%s,"
                            + "\"meanPreviewHeight\":%s,\"realCover\":%d,\"previewCover\":%d,\"coverShown\":%s,\"coverFalse\":%s}",
                    realTrees, previewTrees, matched, f(recall), f(precision), f(meanAbsHeightError), f(meanHeightBias),
                    f(meanRealHeight), f(meanPreviewHeight), realCover, previewCover, f(coverShown), f(coverFalse));
        }
    }

    /**
     * Compares the preview (inner area, side x side) with the real land read at an offset (sx, sz): (0, 0) is the
     * comparison, anything else the control, which must come out worse.
     */
    static Metrics compare(int side, int margin, int rSide, int[] pGround, int[] pTop, boolean[] pLeaf, List<int[]> pTrees,
                           int[] rGround, int[] rTop, boolean[] rLeaf, List<int[]> rTrees, int sx, int sz) {
        // Real trees whose soil lies in the (shifted) inner area, in preview coordinates.
        final List<int[]> real = new ArrayList<>();
        for (int[] t : rTrees) {
            final int px = t[0] - sx;
            final int pz = t[1] - sz;
            if (px >= 0 && px < side && pz >= 0 && pz < side) {
                final int top = heightNear(rTop, rSide, t[0] + margin, t[1] + margin);
                final int h = top == Integer.MIN_VALUE ? 0 : top - t[2];
                if (h > 0) {
                    real.add(new int[]{px, pz, h});
                }
            }
        }
        final List<int[]> prev = new ArrayList<>();
        for (int[] t : pTrees) {
            final int g = pGround[t[1] * side + t[0]];
            final int top = heightNear(pTop, side, t[0], t[1]);
            prev.add(new int[]{t[0], t[1], top == Integer.MIN_VALUE ? 0 : Math.max(top - g, 0)});
        }
        final boolean[] used = new boolean[prev.size()];
        int matched = 0;
        double absErr = 0;
        double bias = 0;
        double realH = 0;
        double prevH = 0;
        for (int[] r : real) {
            realH += r[2];
            int best = -1;
            int bestD = Integer.MAX_VALUE;
            for (int i = 0; i < prev.size(); i++) {
                if (used[i]) {
                    continue;
                }
                final int dx = Math.abs(prev.get(i)[0] - r[0]);
                final int dz = Math.abs(prev.get(i)[1] - r[1]);
                if (dx <= MATCH && dz <= MATCH && dx * dx + dz * dz < bestD) {
                    bestD = dx * dx + dz * dz;
                    best = i;
                }
            }
            if (best >= 0) {
                used[best] = true;
                matched++;
                final int d = prev.get(best)[2] - r[2];
                absErr += Math.abs(d);
                bias += d;
            }
        }
        for (int[] p : prev) {
            prevH += p[2];
        }
        int realCover = 0;
        int previewCover = 0;
        int both = 0;
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                final boolean p = pLeaf[z * side + x];
                final int rx = x + sx + margin;
                final int rz = z + sz + margin;
                final boolean r = rx >= 0 && rx < rSide && rz >= 0 && rz < rSide && rLeaf[rz * rSide + rx];
                if (p) {
                    previewCover++;
                }
                if (r) {
                    realCover++;
                }
                if (p && r) {
                    both++;
                }
            }
        }
        return new Metrics(real.size(), prev.size(), matched, ratio(matched, real.size()), ratio(matched, prev.size()),
                matched == 0 ? Double.NaN : absErr / matched, matched == 0 ? Double.NaN : bias / matched,
                real.isEmpty() ? Double.NaN : realH / real.size(), prev.isEmpty() ? Double.NaN : prevH / prev.size(), realCover,
                previewCover, ratio(both, realCover), ratio(previewCover - both, previewCover));
    }

    // The highest canopy block within one block of (x, z).
    private static int heightNear(int[] top, int side, int x, int z) {
        int best = Integer.MIN_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                final int xx = x + dx;
                final int zz = z + dz;
                if (xx >= 0 && xx < side && zz >= 0 && zz < side) {
                    best = Math.max(best, top[zz * side + xx]);
                }
            }
        }
        return best;
    }

    private static double ratio(int a, int b) {
        return b == 0 ? Double.NaN : a / (double) b;
    }

    static String f(double v) {
        return Double.isNaN(v) ? "null" : String.format(Locale.ROOT, "%.3f", v);
    }

    // ------------------------------------------------------------------ Unium, by reflection

    /** Unium's package-private classes, reached by reflection for the probe only. */
    static final class Unium {
        private static final String PKG = "space.yuna.boost.";

        static Method method(String cls, String name, int params) throws ReflectiveOperationException {
            final Class<?> c = Class.forName(PKG + cls);
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == params) {
                    m.setAccessible(true);
                    return m;
                }
            }
            throw new NoSuchMethodException(cls + "." + name + "/" + params);
        }

        static boolean flag(String cls, String name) throws ReflectiveOperationException {
            final Field f = Class.forName(PKG + cls).getDeclaredField(name);
            f.setAccessible(true);
            return f.getBoolean(null);
        }

        /** The builder Unium's worker would use (Previews.submit): its raw terrain if on, else sharp, else coarse. */
        static void build(Object shape, int cx, int cz) throws ReflectiveOperationException {
            Object b = null;
            if (flag("RawTerrain", "enabled") && !flag("RawTerrain", "failed")) {
                b = method("RawTerrain", "build", 3).invoke(null, shape, cx, cz);
            }
            if (b == null && !flag("SharpTerrain", "failed")) {
                b = method("SharpTerrain", "build", 3).invoke(null, shape, cx, cz);
            }
            if (b == null) {
                for (Method m : Class.forName(PKG + "PreviewTerrain").getDeclaredMethods()) {
                    if (m.getName().equals("build") && m.getParameterCount() == 3) {
                        m.setAccessible(true);
                        m.invoke(null, shape, cx, cz);
                        return;
                    }
                }
            }
        }
    }
}
