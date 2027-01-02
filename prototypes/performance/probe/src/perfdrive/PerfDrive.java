package perfdrive;

import com.mojang.blaze3d.platform.NativeImage;
import jdk.jfr.Configuration;
import jdk.jfr.Recording;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11C;
import org.slf4j.Logger;
import perfprobe.Rec;
import perfprobe.Recorder;
import perfprobe.Watch;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The driver: runs the lines of probe.txt from the client tick, one after another. The recorder beside it (perfrecord.jar) is the same
 * file that records ordinary play, so every scripted run tests that one too.
 */
@Mod(value = "perfdrive", dist = Dist.CLIENT)
public class PerfDrive {
    static final Logger LOG = Recorder.LOG;
    private final List<String> lines;
    private int pc, wait, tries;
    private long waitUntil;
    private boolean first = true, keepFlying;
    private float spin;
    private long spinLast;
    private Recording jfr;
    private double glide, glideHeight;
    private long aheadLast;
    private boolean measuring;
    /** Degrees from the picture's lower to its upper edge, 0: the player's own. */
    private double fov;

    public PerfDrive() throws Exception {
        Path f = Path.of("probe.txt");
        lines = loops(Files.exists(f) ? Files.readAllLines(f) : List.of());
        LOG.info("driver loaded, {} lines", lines.size());
        endWithLauncher();
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (RenderFrameEvent.Pre e) -> turn());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ViewportEvent.ComputeFov e) -> {
            if (fov > 0 && e.usedConfiguredFov()) e.setFOV(fov);
        });
    }

    /** A launcher that was ended from outside cannot close its game: on 2026-12-23 one stayed behind with 7.7 GB. */
    private static void endWithLauncher() {
        Long parent = Long.getLong("faetouched.perf.parent");
        if (parent == null) return;
        Thread t = new Thread(() -> {
            while (ProcessHandle.of(parent).map(ProcessHandle::isAlive).orElse(false)) {
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException e) {
                    return;
                }
            }
            LOG.error("the launcher is gone, so this game ends");
            Runtime.getRuntime().halt(7);
        }, "perfdrive launcher watch");
        t.setDaemon(true);
        t.start();
    }

    /** repeat <n> ... end: the lines between, n times over. Not nested. */
    private static List<String> loops(List<String> in) {
        List<String> out = new java.util.ArrayList<>();
        for (int i = 0; i < in.size(); i++) {
            String l = in.get(i).trim();
            if (!l.startsWith("repeat ")) {
                out.add(in.get(i));
                continue;
            }
            int end = i + 1;
            while (!in.get(end).trim().equals("end")) end++;
            for (int n = Integer.parseInt(l.substring(7).trim()); n > 0; n--) out.addAll(in.subList(i + 1, end));
            i = end;
        }
        return out;
    }

    /** What the calls the recorder makes in every frame cost by themselves, on this thread: many of each, timed. */
    private static void cost() {
        int n = 200_000;
        long x = 0, t = System.nanoTime();
        for (int i = 0; i < n; i++) x += System.nanoTime();
        long clock = System.nanoTime() - t;
        var threads = java.lang.management.ManagementFactory.getThreadMXBean();
        t = System.nanoTime();
        for (int i = 0; i < n; i++) x += threads.getCurrentThreadCpuTime();
        long cpu = System.nanoTime() - t;
        LOG.info("COST one look at the clock {} ns, one look at this thread's processor time {} ns ({})", clock / n, cpu / n, x & 1);
    }

    /** Turns the player at an even speed, so that the view changes as it does when somebody looks around. */
    private void turn() {
        long t = System.nanoTime();
        var p = Minecraft.getInstance().player;
        if (spin != 0 && p != null) {
            float by = spin * Math.min((t - spinLast) / 1e9f, 0.25f);
            p.setYRot(p.getYRot() + by);
            p.yRotO += by;
        }
        spinLast = t;
    }

    private void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (first) {
            first = false;
            LOG.info("GL {} | {}", GL11C.glGetString(GL11C.GL_RENDERER), GL11C.glGetString(GL11C.GL_VERSION));
            if (!lines.isEmpty() && !lines.contains("window keep")) GLFW.glfwHideWindow(mc.getWindow().getWindow());
        }
        if (lines.isEmpty()) return;
        // a teleport puts the player on the ground, which ends flying
        if (keepFlying && mc.player != null && !mc.player.getAbilities().flying) {
            mc.player.getAbilities().flying = true;
            mc.player.onUpdateAbilities();
        }
        if (glide > 0 && mc.player != null) {
            glide(mc.player);
            if (System.nanoTime() - aheadLast >= 1_000_000_000L) {
                aheadLast = System.nanoTime();
                ahead(mc);
            }
        }
        if (mc.getOverlay() != null) return;
        if (wait > 0) {
            wait--;
            return;
        }
        if (System.nanoTime() < waitUntil || busy) return;
        if (measuring) {
            measuring = false;
            Rec.phase("-");
        }
        if (pc >= lines.size()) return;
        String line = lines.get(pc).trim();
        if (line.isEmpty() || line.startsWith("#")) {
            pc++;
            return;
        }
        try {
            if (tries++ == 0) LOG.info("STEP {}", line);
            if (step(mc, line)) {
                pc++;
                tries = 0;
            }
        } catch (Throwable t) {
            LOG.error("STEP FAILED {}", line, t);
            pc++;
            tries = 0;
        }
    }

    /**
     * Real gliding on an Elytra in survival, at an even speed and height, the way the player looks. Creative flying is no stand-in for it:
     * Unium and others treat the two differently. The speed is set after each of the player's ticks, the game's own gliding goes on top.
     */
    private void glide(LocalPlayer p) {
        if (!p.isFallFlying()) {
            // the server puts the Elytra on; until then, and on the ground, this is refused
            if (!p.getAbilities().mayfly && p.tryToStartFallFlying()) {
                p.connection.send(new ServerboundPlayerCommandPacket(p, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
                LOG.info("GLIDING from {}", p.position());
            }
            if (!p.isFallFlying()) return;
        }
        double yaw = Math.toRadians(p.getYRot()), v = glide / 20, up = Math.max(-0.5, Math.min(0.5, (glideHeight - p.getY()) * 0.2)) + 0.02;
        p.setDeltaMovement(-Math.sin(yaw) * v, up, Math.cos(yaw) * v);
    }

    /**
     * How far the game's own land reaches along the line of sight, in blocks: "there" is land the client has, "drawn" is land whose surface
     * is built for the picture, both without a gap from the player on; "last" is the farthest drawn piece behind any gap.
     */
    private static void ahead(Minecraft mc) {
        LocalPlayer p = mc.player;
        double yaw = Math.toRadians(p.getYRot()), dx = -Math.sin(yaw) * 16, dz = Math.cos(yaw) * 16;
        int there = 0, drawn = 0, last = 0;
        boolean gapThere = false, gapDrawn = false;
        for (int i = 0; i <= mc.options.getEffectiveRenderDistance(); i++) {
            BlockPos at = BlockPos.containing(p.getX() + dx * i, 0, p.getZ() + dz * i);
            var chunk = mc.level.getChunkSource().getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.FULL, false);
            boolean seen = chunk != null && mc.levelRenderer.isSectionCompiled(at.atY(chunk.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX() & 15, at.getZ() & 15)));
            if (chunk == null) gapThere = true;
            else if (!gapThere) there = (i + 1) * 16;
            if (!seen) gapDrawn = true;
            else {
                last = (i + 1) * 16;
                if (!gapDrawn) drawn = last;
            }
        }
        LOG.info("AHEAD there={} drawn={} last={} x={}", there, drawn, last, (int) p.getX());
    }

    /**
     * How far Distant Horizons holds land along the line of sight, looked up every 32 blocks to 8192: without a gap, and the farthest piece.
     * It reads the mod's database, so it belongs between measured stretches, never inside one.
     */
    private void far(LocalPlayer p, String name) {
        double x = p.getX(), z = p.getZ(), yaw = Math.toRadians(p.getYRot()), dx = -Math.sin(yaw), dz = Math.cos(yaw);
        busy = true;
        new Thread(() -> {
            try {
                long t = System.nanoTime();
                Class<?> api = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed");
                Field worlds = api.getField("worldProxy"), repos = api.getField("terrainRepo");
                Object level = worlds.getType().getMethod("getSinglePlayerLevel").invoke(worlds.get(null)), repo = repos.get(null);
                Object cache = repos.getType().getMethod("createSoftCache").invoke(repo);
                var ask = java.util.Arrays.stream(repos.getType().getMethods()).filter(m -> m.getName().equals("getColumnDataAtBlockPos")).findFirst().orElseThrow();
                int whole = 0, last = 0, pieces = 0, refused = 0;
                boolean gap = false;
                for (int d = 0; d < 8192; d += 32) {
                    Object r = ask.invoke(repo, level, (int) Math.floor(x + dx * d), (int) Math.floor(z + dz * d), cache);
                    Object column = r.getClass().getField("payload").get(r);
                    if (!r.getClass().getField("success").getBoolean(r)) refused++;
                    if (column == null || java.lang.reflect.Array.getLength(column) == 0) gap = true;
                    else {
                        pieces++;
                        last = d + 32;
                        if (!gap) whole = last;
                    }
                }
                LOG.info("FAR {} whole={} last={} pieces={} of 256, refused={}, in {} ms", name, whole, last, pieces, refused, (System.nanoTime() - t) / 1_000_000);
            } catch (ClassNotFoundException none) {
                LOG.info("FAR {} no Distant Horizons", name);
            } catch (Throwable t) {
                LOG.error("STEP FAILED far {}", name, t);
            } finally {
                busy = false;
            }
        }, "perfdrive-far").start();
    }

    /** One of Distant Horizons' settings through its own programming interface: it applies at once, and the file is left alone. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void distantHorizons(String name, String value) throws Exception {
        String[] path = switch (name) {
            case "distance" -> new String[]{"graphics", "chunkRenderDistance"};
            case "quality" -> new String[]{"graphics", "horizontalQuality"};
            case "vertical" -> new String[]{"graphics", "verticalQuality"};
            case "rendering" -> new String[]{"graphics", "renderingEnabled"};
            case "plan" -> new String[]{"worldGenerator", "GeneratorPlan"};
            case "threads" -> new String[]{"multiThreading", "threadCount"};
            default -> throw new IllegalArgumentException("no such setting: " + name);
        };
        Field f = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed").getField("configs");
        Object at = f.get(null);
        Class<?> type = f.getType();
        for (String part : path) {
            var m = type.getMethod(part);
            at = m.invoke(at);
            type = m.getReturnType();
        }
        Object old = type.getMethod("getValue").invoke(at);
        Object now = old instanceof Enum<?> e ? Enum.valueOf((Class) e.getDeclaringClass(), value) : old instanceof Boolean ? (Object) value.equals("on") : (Object) Integer.valueOf(value);
        Object done = type.getMethod("setValue", Object.class).invoke(at, now);
        LOG.info("DH {} {} -> {} (accepted {}, now {})", name, old, value, done, type.getMethod("getValue").invoke(at));
    }

    /** Above the edge of the nearest such biome, looking to where most of it lies. */
    private static void overlook(IntegratedServer server, String biome, int above) {
        ServerPlayer p = me(server);
        ServerLevel level = p.serverLevel();
        ResourceLocation id = ResourceLocation.parse(biome);
        var hit = level.findClosestBiome3d(h -> h.is(id), p.blockPosition(), 6400, 32, 64);
        if (hit == null) {
            LOG.error("STEP FAILED overlook {}: none within 6400", biome);
            return;
        }
        BlockPos at = hit.getFirst();
        int best = -1, yaw = 0;
        for (int turn = 0; turn < 360; turn += 30) {
            int n = 0;
            for (int far = 64; far <= 512; far += 32) {
                double r = Math.toRadians(turn);
                if (level.getUncachedNoiseBiome((int) (at.getX() - Math.sin(r) * far) >> 2, at.getY() >> 2, (int) (at.getZ() + Math.cos(r) * far) >> 2).is(id)) n++;
            }
            if (n > best) {
                best = n;
                yaw = turn;
            }
        }
        level.getChunk(at);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) + above;
        command(server, "tp @s " + at.getX() + " " + y + " " + at.getZ() + " " + yaw + " 15");
        LOG.info("PLACE {} {} {} {} looking {}, {} of 15 points ahead lie in it", biome, at.getX(), y, at.getZ(), yaw, best);
    }

    private static ServerPlayer me(IntegratedServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    private static void command(IntegratedServer server, String text) {
        CommandSourceStack src = me(server).createCommandSourceStack().withPermission(4).withSuppressedOutput();
        server.getCommands().performPrefixedCommand(src, text);
    }

    private static int[] numbers(String text) {
        return java.util.Arrays.stream(text.trim().split(" ")).mapToInt(Integer::parseInt).toArray();
    }

    /** belt x1 y1 z1 x2 y2 z2, in a file of commands: a Create belt between two shafts. */
    private static void belt(IntegratedServer server, int[] v) {
        try {
            Class.forName("com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem").getMethod("createBelts", Level.class, BlockPos.class, BlockPos.class)
                    .invoke(null, me(server).serverLevel(), new BlockPos(v[0], v[1], v[2]), new BlockPos(v[3], v[4], v[5]));
        } catch (Exception x) {
            LOG.error("STEP FAILED belt", x);
        }
    }

    /** assemble x y z, in a file of commands: what a click on a Create bearing does. */
    private static void assemble(IntegratedServer server, int[] v) {
        try {
            Field f = Class.forName("com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity").getDeclaredField("assembleNextTick");
            f.setAccessible(true);
            f.setBoolean(me(server).serverLevel().getBlockEntity(new BlockPos(v[0], v[1], v[2])), true);
        } catch (Exception x) {
            LOG.error("STEP FAILED assemble", x);
        }
    }

    private boolean step(Minecraft mc, String line) throws Exception {
        String[] a = line.split(" ", 2);
        String rest = a.length > 1 ? a[1] : "";
        String[] w = rest.split(" ");
        IntegratedServer server = mc.getSingleplayerServer();
        long window = mc.getWindow().getWindow();
        switch (a[0]) {
            case "wait" -> wait = Integer.parseInt(rest); // client ticks
            case "sleep" -> waitUntil = System.nanoTime() + (long) (Double.parseDouble(rest) * 1e9);
            case "phase" -> Rec.phase(rest);
            case "measure" -> { // measure <name> <seconds>
                Rec.phase(w[0]);
                waitUntil = System.nanoTime() + (long) (Double.parseDouble(w[1]) * 1e9);
                measuring = true;
            }
            case "world" -> { // world <folder> <seed>
                LevelSettings s = new LevelSettings(w[0], GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(w[0], s, new WorldOptions(Long.parseLong(w[1]), true, false), WorldPresets::createNormalWorldDimensions, mc.screen);
            }
            case "flat" -> { // flat <folder>: a flat world
                LevelSettings s = new LevelSettings(rest, GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(rest, s, new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            }
            case "void" -> { // void <folder>: an empty world about the land that lies in this folder already (--world), in which nothing happens by itself
                GameRules r = new GameRules();
                for (var k : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_DOFIRETICK, GameRules.RULE_MOBGRIEFING)) r.getRule(k).set(false, null);
                r.getRule(GameRules.RULE_RANDOMTICKING).set(0, null);
                LevelSettings s = new LevelSettings(rest, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, r, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(rest, s, new WorldOptions(0, false, false), PerfDrive::nothing, mc.screen);
            }
            case "open" -> mc.createWorldOpenFlows().openWorld(rest, () -> LOG.error("STEP FAILED open cancelled"));
            case "waitworld" -> {
                boolean in = mc.level != null && mc.player != null && server != null && !server.getPlayerList().getPlayers().isEmpty() && (mc.screen == null || tries > 1200);
                if (!in) {
                    Screen s = mc.screen;
                    if (s != null && s.getClass().getName().endsWith("ConfirmFixScreen")) {
                        var m = s.getClass().getDeclaredMethod("resolve", boolean.class, boolean.class);
                        m.setAccessible(true);
                        LOG.info("answering BCLib's screen: no backup, apply its fixes");
                        m.invoke(s, false, true);
                    }
                    // a world made with one more mod than now, in a run that leaves a mod out
                    if (s instanceof net.minecraft.client.gui.screens.BackupConfirmScreen || s instanceof net.minecraft.client.gui.screens.ConfirmScreen) {
                        boolean backup = s instanceof net.minecraft.client.gui.screens.BackupConfirmScreen;
                        var f = (backup ? net.minecraft.client.gui.screens.BackupConfirmScreen.class : net.minecraft.client.gui.screens.ConfirmScreen.class).getDeclaredField(backup ? "onProceed" : "callback");
                        f.setAccessible(true);
                        LOG.info("answering yes, without a backup: {}", s.getTitle().getString());
                        if (backup) ((net.minecraft.client.gui.screens.BackupConfirmScreen.Listener) f.get(s)).proceed(false, false);
                        else ((it.unimi.dsi.fastutil.booleans.BooleanConsumer) f.get(s)).accept(true);
                    }
                    if (tries % 200 == 0) LOG.info("waiting for world, screen {}", s == null ? null : s.getClass().getName());
                    if (tries > 20 * 420) {
                        LOG.error("STEP FAILED no world after 7 min");
                        mc.stop();
                    }
                    return false;
                }
                mc.setScreen(null);
                LOG.info("IN WORLD {}", mc.player.position());
            }
            case "cmd" -> server.execute(() -> command(server, rest));
            case "client" -> mc.player.connection.sendCommand(rest); // as typed in the chat: a mod's client command is run here, not sent
            case "run" -> { // run <file of commands>
                List<String> all = Files.readAllLines(Path.of(rest));
                onServer(server, () -> {
                    int n = 0;
                    for (String l : all) if (!l.isBlank() && !l.startsWith("#")) {
                        if (l.startsWith("belt ")) belt(server, numbers(l.substring(5)));
                        else if (l.startsWith("assemble ")) assemble(server, numbers(l.substring(9)));
                        else command(server, l);
                        n++;
                    }
                    LOG.info("RAN {} commands of {}", n, rest);
                });
            }
            case "goto" -> onServer(server, () -> { // goto <biome>: onto the ground of the nearest one, its place in the log
                ServerPlayer p = me(server);
                var hit = p.serverLevel().findClosestBiome3d(h -> h.is(ResourceLocation.parse(w[0])), p.blockPosition(), 6400, 32, 64);
                if (hit == null) {
                    LOG.error("STEP FAILED goto {}: none within 6400", w[0]);
                    return;
                }
                BlockPos at = hit.getFirst();
                p.serverLevel().getChunk(at);
                int y = p.serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
                command(server, "tp @s " + at.getX() + " " + (y + 1) + " " + at.getZ());
                LOG.info("PLACE {} {} {} {}", w[0], at.getX(), y + 1, at.getZ());
            });
            case "look" -> {
                var p = mc.player;
                p.setYRot(Float.parseFloat(w[0]));
                p.setXRot(Float.parseFloat(w[1]));
                p.yRotO = p.getYRot();
                p.xRotO = p.getXRot();
                p.setYHeadRot(p.getYRot());
            }
            case "spin" -> spin = Float.parseFloat(rest); // degrees a second, 0 stops
            case "fly" -> {
                keepFlying = rest.equals("on");
                mc.player.getAbilities().flying = keepFlying;
                mc.player.onUpdateAbilities();
            }
            case "glide" -> { // glide <blocks a second>|off: on an Elytra in survival, at the height it begins at; off is creative flying again
                if (rest.equals("off")) {
                    glide = 0;
                    server.execute(() -> command(server, "gamemode creative @s"));
                    keepFlying = true;
                } else {
                    if (glide == 0) {
                        glideHeight = mc.player.getY();
                        keepFlying = false;
                        server.execute(() -> {
                            command(server, "item replace entity @s armor.chest with minecraft:elytra[minecraft:unbreakable={}]");
                            command(server, "effect give @s minecraft:resistance infinite 255 true");
                            command(server, "gamemode survival @s");
                        });
                    }
                    glide = Double.parseDouble(rest);
                }
            }
            case "dh" -> distantHorizons(w[0], w[1]); // dh distance|quality|vertical|rendering|plan|threads <value>
            case "far" -> far(mc.player, rest); // far <name>: how far Distant Horizons holds land in the line of sight
            case "overlook" -> onServer(server, () -> overlook(server, w[0], Integer.parseInt(w[1]))); // overlook <biome> <blocks above ground>
            case "forward" -> mc.options.keyUp.setDown(rest.equals("on"));
            case "autojump" -> mc.options.autoJump().set(rest.equals("on"));
            case "sprint" -> {
                mc.options.keySprint.setDown(rest.equals("on"));
                mc.player.setSprinting(rest.equals("on"));
            }
            case "opt" -> option(mc, w[0], w[1]);
            case "settle" -> { // settle <most seconds> [<sections>]: until no chunk was made or drawn anew for three seconds, six seconds at the least
                // with a number of sections also until exactly so many are loaded: a slow computer pauses for three seconds in the middle of it too
                long c = Rec.CHUNKS.sum();
                String s = mc.levelRenderer.getSectionStatistics() + c;
                if (s.equals(settleText)) settled++;
                else settled = 0;
                settleText = s;
                // right after a teleport nothing changes for a moment either, as the server has yet to begin
                boolean all = w.length < 2 || s.contains("/" + w[1] + " "), over = tries > 20 * Integer.parseInt(w[0]);
                if (settled > 60 && tries > 120 && all || over) {
                    LOG.info("SETTLED after {} s, {}", tries / 20, s);
                    whole = loaded(s);
                    if (over && w.length > 1) LOG.error("STEP FAILED settle: the land was not there after {} s, {}", w[0], s);
                    settled = 0;
                    settleText = "";
                } else return false;
            }
            case "ready" -> { // ready <most seconds>: for a place near the last one. As much land is there as after the last settle, and none was drawn anew for a second
                String s = mc.levelRenderer.getSectionStatistics() + Rec.CHUNKS.sum();
                settled = s.equals(settleText) ? settled + 1 : 0;
                settleText = s;
                boolean all = loaded(s) >= whole;
                if ((settled < 20 || tries < 40 || !all) && tries < 20 * Integer.parseInt(w[0])) return false;
                LOG.info("READY after {} ticks, {} land, {}", tries, all ? "all" : "NOT ALL", s);
                settled = 0;
                settleText = "";
            }
            case "fov" -> fov = Double.parseDouble(rest); // fov <degrees>|0: whatever the player's setting is; 0 is that one again
            case "skyover" -> Class.forName("dev.acemagex.wicket.client.flight.Air").getMethod("tryOver", boolean.class).invoke(null, rest.equals("on")); // skyover on|off: a castle's own sky over a shader pack's
            case "sky" -> { // sky none|<height of its clouds> <colour> <least light> <colour of its mist>: the game's own, or another one, over a castle of Wicket's that this world was made of
                Class<?> k = Class.forName("dev.acemagex.wicket.flight.Plan$Sky");
                Class.forName("dev.acemagex.wicket.client.flight.Air").getMethod("tryOut", k).invoke(null, rest.equals("none") ? null
                        : k.getConstructor(double.class, int.class, double.class, int.class).newInstance(Double.parseDouble(w[0]), Integer.parseInt(w[1], 16), Double.parseDouble(w[2]), Integer.parseInt(w[3], 16)));
            }
            case "screen" -> {
                switch (rest) {
                    case "inventory" -> mc.setScreen(new InventoryScreen(mc.player));
                    case "chat" -> mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""));
                    case "close" -> mc.setScreen(null);
                    default -> LOG.error("STEP FAILED unknown screen {}", rest);
                }
                LOG.info("SCREEN {}", mc.screen == null ? null : mc.screen.getClass().getName());
            }
            case "key" -> { // key <GLFW number>: pressed and let go through the game's own handler, as a hand does it
                mc.keyboardHandler.keyPress(window, Integer.parseInt(rest), 0, GLFW.GLFW_PRESS, 0);
                mc.keyboardHandler.keyPress(window, Integer.parseInt(rest), 0, GLFW.GLFW_RELEASE, 0);
            }
            case "press" -> mc.keyboardHandler.keyPress(window, Integer.parseInt(rest), 0, GLFW.GLFW_PRESS, 0); // press <GLFW number>: held down until release
            case "release" -> mc.keyboardHandler.keyPress(window, Integer.parseInt(rest), 0, GLFW.GLFW_RELEASE, 0);
            case "mouse" -> mouse(mc, Double.parseDouble(w[0]), Double.parseDouble(w[1]), w.length > 2 ? w[2] : ""); // mouse <x> <y> [press|release]: to a place of the interface, in its own pixels
            case "type" -> { // type <text>: into the screen that is open
                if (mc.screen == null) LOG.error("STEP FAILED no screen to type into");
                else for (char c : rest.toCharArray()) mc.screen.charTyped(c, 0);
            }
            case "f3" -> { // f3 on|off: the debug screen, for a picture of what mods write there
                if (mc.getDebugOverlay().showDebugScreen() != rest.equals("on")) mc.getDebugOverlay().toggleOverlay();
            }
            case "window" -> {
                switch (w[0]) {
                    case "hide" -> GLFW.glfwHideWindow(window);
                    case "show" -> { // without taking the focus
                        GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
                        GLFW.glfwShowWindow(window);
                    }
                    case "focus" -> GLFW.glfwFocusWindow(window);
                    case "active" -> mc.setWindowActive(true); // hidden as it is, the game takes itself for the one in front
                    case "iconify" -> GLFW.glfwIconifyWindow(window);
                    case "restore" -> GLFW.glfwRestoreWindow(window);
                    case "size" -> GLFW.glfwSetWindowSize(window, Integer.parseInt(w[1]), Integer.parseInt(w[2]));
                    case "keep" -> {
                    }
                    default -> LOG.error("STEP FAILED unknown window step {}", rest);
                }
                LOG.info("WINDOW mouse grabbed={} visible={} focused={} active={} {}x{}", mc.mouseHandler.isMouseGrabbed(), GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_VISIBLE), GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED),
                        mc.isWindowActive(), mc.getWindow().getWidth(), mc.getWindow().getHeight());
            }
            case "shaders" -> {
                Class<?> k = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object api = k.getMethod("getInstance").invoke(null);
                Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(k.getMethod("getConfig").invoke(api), rest.equals("on"));
                LOG.info("SHADERS in use: {}", k.getMethod("isShaderPackInUse").invoke(api));
            }
            case "shot" -> {
                Path d = Rec.DIR.resolve("shots");
                Files.createDirectories(d);
                try (NativeImage img = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                    img.writeToFile(d.resolve(rest + ".png"));
                }
            }
            case "sampler" -> Watch.always = rest.equals("on");
            case "light" -> Rec.light(rest.equals("on"));
            case "cost" -> cost();
            case "plant" -> Plant.hitch(server, w[0], Integer.parseInt(w[1])); // plant <kind> <ms>: a hitch of known cause
            case "marker" -> { // marker on|off: the file perf.marker in the game's folder, for a program outside that waits for it
                Path m = Path.of("perf.marker");
                if (rest.equals("on")) Files.write(m, new byte[0]);
                else Files.deleteIfExists(m);
            }
            case "priority" -> { // priority <1-10> <start of the threads' names>: to prove what a thread's rank costs
                String name = rest.substring(rest.indexOf(' ') + 1);
                for (Thread t : Thread.getAllStackTraces().keySet()) if (t.getName().startsWith(name)) {
                    LOG.info("PRIORITY {} {} -> {}", t.getName(), t.getPriority(), w[0]);
                    t.setPriority(Integer.parseInt(w[0]));
                }
            }
            case "jfr" -> jfr(w);
            case "state" -> state(mc, server, rest);
            case "gc" -> {
                System.gc();
                Runtime r = Runtime.getRuntime();
                LOG.info("HEAP {} {} MB in use after a collection", rest, (r.totalMemory() - r.freeMemory()) >> 20);
            }
            case "leave" -> {
                mc.level.disconnect();
                mc.disconnect();
            }
            case "savequit" -> { // as the button "Save and Quit to Title" does it
                var pause = new net.minecraft.client.gui.screens.PauseScreen(true);
                mc.setScreen(pause);
                var m = net.minecraft.client.gui.screens.PauseScreen.class.getDeclaredMethod("onDisconnect");
                m.setAccessible(true);
                m.invoke(pause);
            }
            case "kept" -> kept(rest); // kept <name>: which worlds the game still holds, after a full collection; the largest classes go to kept-<name>.txt
            case "dump" -> { // dump <file>: everything that is reachable, for HeapHolders.java. Several GB, with the player's name and chat in it
                long t = System.nanoTime();
                java.lang.management.ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class).dumpHeap(rest, true);
                LOG.info("DUMPED {} MB in {} s", Files.size(Path.of(rest)) >> 20, (System.nanoTime() - t) / 1_000_000_000L);
            }
            case "quit" -> {
                if (jfr != null) jfr(new String[]{"stop"});
                mc.stop();
            }
            default -> LOG.error("STEP FAILED unknown step {}", line);
        }
        return true;
    }

    /** The histogram begins with a full collection, so whatever it counts is held by somebody. */
    private static void kept(String name) throws Exception {
        String all = (String) java.lang.management.ManagementFactory.getPlatformMBeanServer().invoke(new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"),
                "gcClassHistogram", new Object[]{new String[0]}, new String[]{String[].class.getName()});
        List<String[]> rows = all.lines().map(l -> l.strip().split("\\s+")).filter(r -> r.length > 3).toList();
        StringBuilder o = new StringBuilder();
        for (String c : List.of("client.server.IntegratedServer", "server.level.ServerLevel", "client.multiplayer.ClientLevel", "client.player.LocalPlayer", "server.level.ServerPlayer", "world.level.chunk.LevelChunk"))
            o.append(c.substring(c.lastIndexOf('.') + 1)).append(' ').append(rows.stream().filter(r -> r[3].equals("net.minecraft." + c)).map(r -> r[1]).findFirst().orElse("0")).append(", ");
        Files.write(Rec.DIR.resolve("kept-" + name + ".txt"), all.lines().limit(400).toList());
        String[] total = all.strip().lines().reduce((x, y) -> y).orElse("").split("\\s+");
        LOG.info("KEPT {}: {}in all {} MB", name, o, Long.parseLong(total[2]) >> 20);
    }

    private static WorldDimensions nothing(RegistryAccess r) {
        var none = r.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.THE_VOID);
        var flat = new FlatLevelGeneratorSettings(Optional.of(HolderSet.direct()), none, List.of()).withBiomeAndLayers(List.of(new FlatLayerInfo(1, Blocks.AIR)), Optional.of(HolderSet.direct()), none);
        return WorldPresets.createNormalWorldDimensions(r).replaceOverworldGenerator(r, new FlatLevelSource(flat));
    }

    /** How many pieces of land the client holds, out of the game's own line "C: 812/12696 ...". */
    private static int loaded(String statistics) {
        var m = java.util.regex.Pattern.compile("C: \\d+/(\\d+)").matcher(statistics);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private String settleText = "";
    private int settled, whole;
    /** The server is still at a step that the next one needs done (goto, run). */
    private volatile boolean busy;

    private void onServer(IntegratedServer server, Runnable work) {
        busy = true;
        server.execute(() -> {
            try {
                work.run();
            } finally {
                busy = false;
            }
        });
    }

    /** Through the game's own handler, so that a screen sees what a hand would do; the left button. */
    private static void mouse(Minecraft mc, double x, double y, String button) throws ReflectiveOperationException {
        long window = mc.getWindow().getWindow();
        var move = net.minecraft.client.MouseHandler.class.getDeclaredMethod("onMove", long.class, double.class, double.class);
        move.setAccessible(true);
        move.invoke(mc.mouseHandler, window, x * mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth(), y * mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        if (button.isEmpty()) return;
        var press = net.minecraft.client.MouseHandler.class.getDeclaredMethod("onPress", long.class, int.class, int.class, int.class);
        press.setAccessible(true);
        press.invoke(mc.mouseHandler, window, 0, button.equals("press") ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0);
    }

    private static void option(Minecraft mc, String key, String v) {
        var o = mc.options;
        switch (key) {
            case "renderDistance" -> o.renderDistance().set(Integer.parseInt(v));
            case "simulationDistance" -> o.simulationDistance().set(Integer.parseInt(v));
            case "biomeBlend" -> {
                o.biomeBlendRadius().set(Integer.parseInt(v));
                mc.levelRenderer.allChanged();
            }
            case "maxFps" -> o.framerateLimit().set(Integer.parseInt(v)); // 260 is no limit
            case "vsync" -> {
                o.enableVsync().set(v.equals("on"));
                mc.getWindow().updateVsync(v.equals("on"));
            }
            case "hideGui" -> o.hideGui = v.equals("on");
            default -> LOG.error("STEP FAILED unknown option {}", key);
        }
        o.broadcastOptions();
    }

    private void jfr(String[] w) throws Exception {
        if (w[0].equals("stop")) {
            jfr.stop();
            jfr.dump(Rec.DIR.resolve(jfr.getName() + ".jfr"));
            jfr.close();
            LOG.info("JFR {} written", jfr.getName());
            jfr = null;
            return;
        }
        jfr = new Recording(Configuration.getConfiguration("profile"));
        jfr.setName(w[1]);
        jfr.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(10));
        jfr.enable("jdk.NativeMethodSample").withPeriod(Duration.ofMillis(10));
        jfr.enable("jdk.ObjectAllocationSample").with("throttle", "400/s");
        jfr.enable("jdk.JavaMonitorEnter").withThreshold(Duration.ofMillis(2));
        jfr.enable("jdk.ThreadPark").withThreshold(Duration.ofMillis(10));
        jfr.start();
    }

    private static void state(Minecraft mc, IntegratedServer server, String name) {
        LOG.info("STATE {} client pos={} dim={} {} fps={}", name, mc.player.position(), mc.level.dimension().location(), mc.levelRenderer.getSectionStatistics(), mc.getFps());
        Map<String, Integer> ranks = new TreeMap<>(); // threads that make land: how many of each name, and their Java priority
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            String who = t.getName().replaceAll("[-_ #]*\\[?\\d+\\]?$", "");
            if (who.startsWith("DH-") || who.startsWith("cme") || who.toLowerCase().startsWith("c2me")) ranks.merge(who + " at " + t.getPriority(), 1, Integer::sum);
        }
        LOG.info("RANKS {} {}", name, ranks);
        server.execute(() -> {
            ServerPlayer p = me(server);
            ServerLevel l = p.serverLevel();
            int near = 0, all = 0;
            Map<String, Integer> kinds = new HashMap<>(), blocks = new TreeMap<>();
            for (Entity e : l.getAllEntities()) {
                all++;
                if (e.distanceToSqr(p) < 64 * 64) near++;
                kinds.merge(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(), 1, Integer::sum);
            }
            int be = 0;
            ChunkPos c = p.chunkPosition();
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
                var chunk = l.getChunkSource().getChunkNow(c.x + x, c.z + z);
                if (chunk == null) continue;
                be += chunk.getBlockEntities().size();
                for (var b : chunk.getBlockEntities().values()) blocks.merge(String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(b.getType())), 1, Integer::sum);
            }
            var biome = l.getBiome(p.blockPosition()).unwrapKey().map(k -> k.location().toString()).orElse("?");
            LOG.info("STATE {} server biome={} entities={} within64={} {} blockEntities={} {} chunks={} tickMs={}", name, biome, all, near, top(kinds), be, top(blocks),
                    l.getChunkSource().getLoadedChunksCount(), server.getAverageTickTimeNanos() / 1e6);
        });
    }

    private static String top(Map<String, Integer> m) {
        return m.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(8).map(x -> x.getKey() + "=" + x.getValue()).toList().toString();
    }
}
