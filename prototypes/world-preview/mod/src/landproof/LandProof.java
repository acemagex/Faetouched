package landproof;

import com.caeruleusTait.world.preview.WorldPreview;
import com.caeruleusTait.world.preview.backend.WorkManager;
import com.caeruleusTait.world.preview.backend.storage.PreviewStorage;
import com.caeruleusTait.world.preview.backend.storage.PreviewStorageCacheManager;
import com.caeruleusTait.world.preview.backend.worker.SampleUtils;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.net.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.faetouched.fixes.core.FixesMixinPlugin;
import net.faetouched.fixes.fix.worldpreview.OneReading;
import net.faetouched.fixes.fix.worldpreview.RunningWorld;
import net.minecraft.Util;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.validation.DirectoryValidator;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.resource.ResourcePackLoader;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

/**
 * Holds World Preview's map of a seed against the world that the seed makes. Maps are drawn twice: before any world is there,
 * as on the title screen, and beside the running world, on a thread of their own while the world goes on. The world's own
 * places are read out of chunks it has really made: some before, some during and some after the maps. What a map must not
 * touch is noted before the first and looked at after each. README.md says what the runs ask.
 */
@Mod("landproof")
public final class LandProof {

    private static final Logger LOG = LogUtils.getLogger();
    private static final long[] SEEDS = {20261231L, -7340915526687421L, 4711L};
    private static final int PLACES = 200, BEFORE = 100, DURING = 150, HIGH = 60, STRUCTURES = 20;
    /** Above the ground, in the air, about at sea level, and in caves. */
    private static final int[] HEIGHTS = {319, 200, 128, 63, 0, -40};

    private static final List<int[]> WHERE = new ArrayList<>();

    static {
        final Random random = new Random(4711);
        for (int i = 0; i < PLACES; i++) {
            final int far = i % 4 == 3 ? 200_000 : 8000;
            WHERE.add(new int[] {random.nextInt(2 * far) - far, random.nextInt(2 * far) - far});
        }
    }

    private record Data(LayeredRegistryAccess<RegistryLayer> layers, WorldDimensions.Complete dimensions, ReloadableServerResources resources) {
    }

    private final JsonArray maps = new JsonArray(), changed = new JsonArray();
    private final AtomicInteger foreign = new AtomicInteger();
    /** Readings of recipes, commands and the like. */
    private final AtomicInteger readings = new AtomicInteger();
    private MinecraftServer world;
    /** From the command to its last word. */
    private volatile boolean underWay;

    public LandProof(final IEventBus mods) {
        mods.addListener(FMLLoadCompleteEvent.class, e -> e.enqueueWork(this::beforeAnyWorld));
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, e -> told("start", e.getServer()));
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> readings.incrementAndGet());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> told("stop", e.getServer()));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("landproof").requires(s -> s.hasPermission(2)).executes(c -> {
            final MinecraftServer server = c.getSource().getServer();
            underWay = true;
            final Thread work = new Thread(() -> {
                try {
                    beside(server);
                    LOG.info("[landproof] done");
                } catch (final Throwable t) {
                    LOG.error("[landproof] FAILED", t);
                } finally {
                    underWay = false;
                    // or its threads keep a stopped server alive
                    WorldPreview.get().workManager().cancel();
                }
            }, "landproof");
            // it waits for answers of a server that may have died
            work.setDaemon(true);
            work.start();
            return 1;
        })));
    }

    private void told(final String what, final MinecraftServer server) {
        // whoever waits for the last word would else wait out its whole time
        if (what.equals("stop") && server.isDedicatedServer() && underWay) LOG.error("[landproof] FAILED, the server ended before the proof");
        if (server.isDedicatedServer()) world = server;
        else {
            foreign.incrementAndGet();
            LOG.info("[landproof] the {} of a stand-in was announced", what);
        }
    }

    /** landproof.order: which seeds in which order, such as 123. Empty: no map is drawn in this game. */
    private static List<Long> order() {
        final List<Long> seeds = new ArrayList<>();
        for (final char c : System.getProperty("landproof.order", "123").toCharArray()) if (c >= '1' && c <= '3') seeds.add(SEEDS[c - '1']);
        return seeds;
    }

    // --- the maps

    private void beforeAnyWorld() {
        final List<Long> seeds = order();
        final Map<String, Object> before = new LinkedHashMap<>(), after = new LinkedHashMap<>();
        try {
            lastRead(before);
            for (final long seed : seeds) maps.add(draw("title", seed, LevelStem.OVERWORLD));
            lastRead(after);
        } catch (final Exception e) {
            LOG.error("[landproof] what was read last can't be seen", e);
        }
        if (after.isEmpty()) changed.add("KubeJS's registries can't be seen before any world");
        for (final String what : differ(before, after)) changed.add(what + " after the maps before any world");
        if (!seeds.isEmpty()) {
            final long own = SEEDS[Integer.getInteger("landproof.world", 1) - 1];
            maps.add(draw("title", own, LevelStem.NETHER));
            maps.add(draw("title", own, LevelStem.END));
            WorldPreview.get().workManager().cancel();
        }
        LOG.info("[landproof] {} maps drawn before any world", maps.size());
    }

    private JsonObject draw(final String when, final long seed, final ResourceKey<LevelStem> dimension) {
        final JsonObject out = new JsonObject();
        out.addProperty("when", when);
        out.addProperty("seed", Long.toString(seed));
        out.addProperty("dimension", dimension.location().getPath());
        try (final ExecutorService own = Executors.newSingleThreadExecutor()) {
            long t = System.nanoTime();
            final int before = readings.get();
            final Data data = CompletableFuture.supplyAsync(() -> load(own), Util.backgroundExecutor()).get();
            out.addProperty("msRead", ms(t));
            t = System.nanoTime();
            final WorkManager works = WorldPreview.get().workManager();
            CompletableFuture.runAsync(() -> works.changeWorldGenState(data.dimensions.dimensions().get(dimension), data.layers, null,
                new WorldOptions(seed, true, false), WorldDataConfiguration.DEFAULT, new NoCache(), Proxy.NO_PROXY, null, null), WorldPreview.get().serverThreadPoolExecutor()).get();
            out.addProperty("msMake", ms(t));
            out.addProperty("readings", readings.get() - before);
            final SampleUtils map = works.sampleUtils();
            t = System.nanoTime();
            out.add("places", places(map));
            out.addProperty("msSample", ms(t));
            if (dimension == LevelStem.OVERWORLD) {
                final JsonArray high = new JsonArray();
                for (final int[] p : WHERE.subList(0, HIGH)) high.add(map.doHeightSlow(new BlockPos(p[0], 0, p[1])));
                out.add("high", high);
                final JsonObject structures = new JsonObject();
                for (int x = -STRUCTURES; x < STRUCTURES; x++) for (int z = -STRUCTURES; z < STRUCTURES; z++) {
                    final Map<String, String> here = new TreeMap<>();
                    for (final var s : map.doStructures(new ChunkPos(x, z))) here.put(s.getFirst().toString(), s.getSecond().getBoundingBox().toString());
                    if (!here.isEmpty()) structures.addProperty(x + "," + z, here.toString());
                }
                out.add("structures", structures);
            }
        } catch (final Throwable t) {
            final StringWriter text = new StringWriter();
            t.printStackTrace(new PrintWriter(text));
            out.addProperty("error", text.toString());
            LOG.error("[landproof] no map of {} ({}, {})", seed, dimension.location(), when, t);
        }
        LOG.info("[landproof] map: {} {} {} read {} ms, made {} ms", when, seed, dimension.location(), out.get("msRead"), out.get("msMake"));
        return out;
    }

    private static JsonArray places(final SampleUtils map) {
        final JsonArray all = new JsonArray();
        for (final int[] p : WHERE) {
            final JsonArray column = new JsonArray();
            for (final int y : HEIGHTS) column.add(map.doSample(new BlockPos(p[0], y, p[1])).biome().location().toString());
            all.add(column);
        }
        return all;
    }

    /** As World Preview reads it for each seed: everything, with the packs the screen for a new world would have. */
    private static Data load(final Executor own) {
        final PackRepository packs = new PackRepository(new ServerPacksSource(new DirectoryValidator(p -> true)));
        ResourcePackLoader.populatePackRepository(packs, PackType.SERVER_DATA, false);
        final var config = new WorldLoader.InitConfig(new WorldLoader.PackConfig(packs, WorldDataConfiguration.DEFAULT, false, true), Commands.CommandSelection.INTEGRATED, 2);
        final WorldLoader.ResultFactory<WorldDimensions, Data> result = (files, resources, layers, dimensions) -> {
            files.close();
            final var complete = dimensions.bake(layers.getLayer(RegistryLayer.DIMENSIONS).registryOrThrow(Registries.LEVEL_STEM));
            return new Data(layers.replaceFrom(RegistryLayer.DIMENSIONS, complete.dimensionsRegistryAccess()), complete, resources);
        };
        // in a client the fixes do these two on World Preview's page, which a server doesn't have
        final Runnable putBack = atWork("world_preview_running_world") ? RunningWorld.aroundAReading() : () -> {
        };
        try {
            return WorldLoader.load(config, c -> new WorldLoader.DataLoadOutput<>(WorldPresets.createNormalWorldDimensions(c.datapackWorldgen()), c.datapackDimensions()),
                atWork("world_preview_one_reading") ? OneReading.keeping(result) : result, own, own).join();
        } finally {
            putBack.run();
        }
    }

    private static final class NoCache implements PreviewStorageCacheManager {
        @Override
        public PreviewStorage loadPreviewStorage(final long seed, final int yMin, final int yMax) {
            return new PreviewStorage(yMin, yMax);
        }

        @Override
        public void storePreviewStorage(final long seed, final PreviewStorage storage) {
        }

        @Override
        public Path cacheDir() {
            return Path.of("local");
        }
    }

    // --- the world

    /** Which of Fixes' four for World Preview are at work here: one whose mods are missing sleeps, and a run without it proves less. */
    private static JsonArray fixes() {
        final JsonArray out = new JsonArray();
        for (final var d : FixesMixinPlugin.decisions()) if (d.fix().id().startsWith("world_preview_")) out.add(d.fix().id() + (d.active() ? " armed" : " off"));
        return out;
    }

    private static boolean atWork(final String fix) {
        return FixesMixinPlugin.decisions().stream().anyMatch(d -> d.active() && d.fix().id().equals(fix));
    }

    private void beside(final MinecraftServer server) throws Exception {
        // a mixin that finds nothing shows with the first map already, and the rest of the run would tell no more. Later ones may fail by a planted fault: an announced end takes other mods' data away
        if (!maps.isEmpty() && maps.get(0) instanceof JsonObject map && map.has("error")) throw new IllegalStateException("no map before any world: " + map.get("error").getAsString().lines().findFirst().orElse(""));
        final ServerLevel level = server.overworld();
        final JsonObject out = new JsonObject();
        final int ticks = server.getTickCount();
        out.addProperty("seed", Long.toString(level.getSeed()));
        final JsonArray made = new JsonArray();
        land(server, level, 0, BEFORE, made);

        final Map<String, Object> before = keepers(server);
        final List<Long> seeds = order().reversed();
        boolean drawn = !seeds.isEmpty();
        for (final long seed : seeds) {
            final JsonObject map = draw("beside", seed, LevelStem.OVERWORLD);
            maps.add(map);
            for (final String what : differ(before, keepers(server))) changed.add(what + " after the map of " + seed);
            if (map.has("error")) {
                drawn = false;
                break;
            }
        }
        if (!drawn) land(server, level, BEFORE, DURING, made);
        else {
            // the map is drawn on and on while the world makes land
            final SampleUtils map = WorldPreview.get().workManager().sampleUtils();
            final JsonArray alone = places(map);
            final AtomicBoolean over = new AtomicBoolean();
            final var drawing = CompletableFuture.supplyAsync(() -> {
                int rounds = 0, wrong = 0;
                while (!over.get()) {
                    rounds++;
                    if (!places(map).equals(alone)) wrong++;
                }
                return new int[] {rounds, wrong};
            }, r -> new Thread(r, "landproof map").start());
            land(server, level, BEFORE, DURING, made);
            over.set(true);
            final int[] rounds = drawing.get();
            out.addProperty("roundsBeside", rounds[0]);
            out.addProperty("roundsWrong", rounds[1]);
            WorldPreview.get().workManager().cancel();
            for (final String what : differ(before, keepers(server))) changed.add(what + " after the maps were closed");
        }
        land(server, level, DURING, PLACES, made);
        out.add("made", made);

        final JsonArray high = new JsonArray();
        final var generator = level.getChunkSource().getGenerator();
        for (final int[] p : WHERE.subList(0, HIGH)) high.add(on(server, () -> generator.getBaseHeight(p[0], p[1], Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState())));
        out.add("high", high);
        final var names = server.registryAccess().registryOrThrow(Registries.STRUCTURE);
        final JsonObject structures = new JsonObject();
        for (int x = -STRUCTURES; x < STRUCTURES; x++) for (int z = -STRUCTURES; z < STRUCTURES; z++) {
            final int cx = x, cz = z;
            final Map<String, String> here = new TreeMap<>();
            final Map<Structure, StructureStart> starts = on(server, () -> level.getChunk(cx, cz, ChunkStatus.STRUCTURE_STARTS, true).getAllStarts());
            starts.forEach((structure, start) -> {
                if (start.isValid()) here.put(String.valueOf(names.getKey(structure)), start.getBoundingBox().toString());
            });
            if (!here.isEmpty()) structures.addProperty(x + "," + z, here.toString());
        }
        out.add("structures", structures);
        for (final ResourceKey<Level> other : List.of(Level.NETHER, Level.END)) {
            final JsonArray there = new JsonArray();
            land(server, server.getLevel(other), 0, PLACES, there);
            out.add(other.location().getPath(), there);
        }

        out.add("changed", changed);
        out.addProperty("announced", foreign.get());
        out.add("fixes", fixes());
        out.addProperty("ticks", server.getTickCount() - ticks);
        out.addProperty("notes", before.size());
        out.add("woverSaves", woverSaves(server));
        out.add("maps", maps);
        final int many = Integer.getInteger("landproof.many", 0);
        if (many > 0) out.add("memory", memory(many));

        final Path dir = server.getServerDirectory().resolve("local/landproof");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("land.json"), new GsonBuilder().create().toJson(out));
    }

    private static void land(final MinecraftServer server, final ServerLevel level, final int from, final int to, final JsonArray made) {
        for (final int[] p : WHERE.subList(from, to)) made.add(on(server, () -> {
            final ChunkAccess chunk = level.getChunk(p[0] >> 4, p[1] >> 4, ChunkStatus.BIOMES, true);
            final JsonArray column = new JsonArray();
            for (final int y : HEIGHTS) column.add(chunk.getNoiseBiome(QuartPos.fromBlock(p[0]), QuartPos.fromBlock(y), QuartPos.fromBlock(p[1])).unwrapKey().orElseThrow().location().toString());
            return column;
        }));
    }

    private static <T> T on(final MinecraftServer server, final Supplier<T> what) {
        return server.submit(what).join();
    }

    // --- what a map must leave as it was

    private static Map<String, Object> keepers(final MinecraftServer server) throws Exception {
        final Map<String, Object> notes = new LinkedHashMap<>();
        notes.put("NeoForge's current server", ServerLifecycleHooks.getCurrentServer());
        for (final ModConfig c : ModConfigs.getConfigSet(ModConfig.Type.SERVER)) notes.put("the settings " + c.getFileName(), c.getLoadedConfig());
        notes.put("Lithostitched's seed", field("dev.worldgen.lithostitched.impl.LithostitchedInternalHooks", null, "WORLD_SEED"));
        for (final String f : List.of("currentRegistryAccess", "currentAllStageRegistryAccess", "currentStorageAccess")) notes.put("Wover's " + f, field("org.betterx.wover.state.impl.WorldStateImpl", "INSTANCE", f));
        notes.put("Wover's folder", field("org.betterx.wover.state.impl.WorldConfigImpl", null, "dataDir"));
        ((Map<?, ?>) field("org.betterx.wover.state.impl.WorldConfigImpl", null, "TAGS")).forEach((mod, tag) -> notes.put("Wover's settings of " + mod, tag));
        for (final String f : List.of("CAVE_BIOMES", "caveBiomeMap", "lastSeed")) notes.put("BetterEnd's " + f, field("org.betterx.betterend.registry.EndBiomes", null, f));
        notes.put("LDLib2's registries", field("com.lowdragmc.lowdraglib2.Platform", null, "SERVER_REGISTRY_ACCESS"));
        notes.put("Structurify's registries", field("com.faboslav.structurify.common.registry.StructurifyRegistryManagerProvider", null, "registryManager"));
        lastRead(notes);
        notes.put("Immersive Portals' server", ((java.lang.ref.WeakReference<?>) field("qouteall.q_misc_util.MiscGlobals", null, "refMinecraftServer")).get());
        return notes;
    }

    /** What is written whenever all data is read, and by nothing else: a world plays on with it. */
    private static void lastRead(final Map<String, Object> notes) throws Exception {
        notes.put("KubeJS's registries", field("dev.latvian.mods.kubejs.util.RegistryAccessContainer", null, "current"));
        notes.put("Attribute Setter's registries", field("com.httpedro.attributesetter.Attributesetter", null, "ra"));
        for (final String f : List.of("recipeManager", "registries")) notes.put("Attribute Setter's " + f, field("com.httpedro.attributesetter.api.RemovalRegistry", null, f));
        notes.put("Kiwi's recipes", field("snownee.kiwi.util.KUtil", null, "recipeManager"));
    }

    private static List<String> differ(final Map<String, Object> before, final Map<String, Object> now) {
        final List<String> out = new ArrayList<>();
        final Map<String, Object> all = new HashMap<>(before);
        now.forEach(all::putIfAbsent);
        for (final String key : new TreeMap<>(all).keySet()) {
            final Object a = before.get(key), b = now.get(key);
            if (a instanceof Long ? !Objects.equals(a, b) : a != b) out.add(key);
        }
        return out;
    }

    private static Object field(final String owner, final String holder, final String name) throws Exception {
        final Class<?> c = Class.forName(owner);
        Object of = null;
        if (holder != null) {
            final Field h = c.getDeclaredField(holder);
            h.setAccessible(true);
            of = h.get(null);
        }
        final Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(of);
    }

    /** Has Wover write its settings now, and names the files in the world's own folder that are new or newer. */
    private static JsonArray woverSaves(final MinecraftServer server) throws Exception {
        final Path data = server.getWorldPath(LevelResource.ROOT).resolve("data");
        final Class<?> c = Class.forName("org.betterx.wover.state.impl.WorldConfigImpl");
        final Map<String, Long> before = times(data);
        Thread.sleep(1500);
        for (final Object mod : new ArrayList<>(((Map<?, ?>) field(c.getName(), null, "TAGS")).keySet())) c.getMethod("saveFile", Class.forName("org.betterx.wover.core.api.ModCore")).invoke(null, mod);
        final JsonArray written = new JsonArray();
        times(data).forEach((name, time) -> {
            if (!time.equals(before.get(name))) written.add(name);
        });
        return written;
    }

    private static Map<String, Long> times(final Path folder) throws Exception {
        final Map<String, Long> out = new TreeMap<>();
        if (!Files.isDirectory(folder)) return out;
        try (final var files = Files.list(folder)) {
            for (final Path p : files.filter(f -> f.toString().endsWith(".nbt")).toList()) out.put(p.getFileName().toString(), Files.getLastModifiedTime(p).toMillis());
        }
        return out;
    }

    /** What each further map leaves behind: MB in use after a full collection, and threads. */
    private JsonArray memory(final int many) throws Exception {
        final JsonArray out = new JsonArray();
        for (int i = 0; i <= many; i++) {
            if (i > 0) {
                draw("again", SEEDS[i % 3] + i, LevelStem.OVERWORLD);
                WorldPreview.get().workManager().cancel();
            }
            for (int k = 0; k < 3; k++) {
                System.gc();
                Thread.sleep(300);
            }
            final Runtime r = Runtime.getRuntime();
            final JsonArray row = new JsonArray();
            row.add((r.totalMemory() - r.freeMemory()) >> 20);
            row.add(Thread.getAllStackTraces().size());
            out.add(row);
            LOG.info("[landproof] after {} more maps: {} MB, {} threads", i, row.get(0), row.get(1));
        }
        return out;
    }

    private static double ms(final long since) {
        return Math.round((System.nanoTime() - since) / 1e5) / 10.0;
    }
}
