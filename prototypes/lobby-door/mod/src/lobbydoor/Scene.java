package lobbydoor;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** The trial, played by itself: see README.md for what each part shows. One step at a time, from the client's tick. */
final class Scene {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final int PLAYED = 100; // ticks a player spends in a save before leaving it, on every way in
    private record Step(String name, BooleanSupplier run) {}
    private final List<Step> steps = new ArrayList<>();
    private int at, waited;

    // pictures and their times
    private long lastFrame;
    private String timing;
    private int timingLeft;
    private final List<Long> times = new ArrayList<>();
    private String gapsOf = "";
    private int stillShots;
    private NativeImage first, second;
    private boolean walking, watched;

    /** which: "true" is the small run; "prepare", "cold" and "pack" are three starts of the whole pack. */
    Scene(String which) {
        Out.line("scene", "name", which);
        switch (which) {
            case "true" -> small();
            // opened once more: BCLib marks a world as repaired only then, and this one came from no "create world" screen
            case "prepare" -> { source(); landMade(); leave(); act("open again", () -> MC.createWorldOpenFlows().openWorld("source", () -> { })); inSave(); ticks(60); leave(); }
            case "cold" -> {
                title();
                heap("title");
                act("watch", () -> gapsOf = "cold, alone");
                normal("cold");
            }
            case "pack" -> pack();
            default -> throw new IllegalStateException(which);
        }
        add("quit", () -> { Out.line("end"); MC.stop(); return true; });
    }

    /** As a player would come: the title, the lobby, and through the door into the first save of the session. The normal openings follow. */
    private void pack() {
        title();
        heap("title");
        act("numbers", () -> { try { Out.line("numbers", "names", Numbers.give()); } catch (IOException x) { throw new IllegalStateException(x); } });
        until("the lobby stands", 400, () -> Files.exists(LobbyDoor.shared("port.txt")));
        act("the lobby stands", () -> Out.line("lobbyStands"));
        lobby();
        ticks(100);
        heap("in the lobby");
        beside("still");
        ticks(40);
        heap("both open");
        looks();
        waits();
        faults();
        stillCrossing();
        ticks(100);
        heap("in the save, the lobby closed");
        leaveSave("still");
        lobby();
        beside("walk");
        walk();
        leaveSave("walk");
        normal("normal1");
        normal("normal2");
        act("shaders on", () -> { try { Out.line("shaders", "inUse", OtherMods.shaders(true)); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); } });
        ticks(100);
        lobby();
        beside("shade");
        ticks(100);
        heap("both open, shaders");
        shot("shaders-door-far");
        time("shaders, the door in view, far", 300);
        spot(2.6, 3, 135, 0);
        shot("shaders-door-from-the-right");
        spot(0, 1.4, 180, 0);
        ticks(40);
        shot("shaders-door-near");
        time("shaders, the door in view, near", 300);
        spot(0, 6, 0, 0);
        time("shaders, the door behind the back", 300);
        walk("shaders-");
        leaveSave("shade");
    }

    private void small() {
        source();
        leave();
        act("copies", () -> { for (String n : new String[] {"normal1", "still", "walk", "thaw", "normal2"}) copy(Path.of("saves/source"), Path.of("saves", n)); });
        normal("normal1");
        lobby();
        beside("still");
        looks();
        waits();
        faults();
        stillCrossing();
        leaveSave("still");
        lobby();
        beside("walk");
        walk();
        leaveSave("walk");
        lobby();
        beside("thaw");
        thaw();
        normal("normal2");
    }

    private void add(String name, BooleanSupplier s) { steps.add(new Step(name, s)); }
    private void act(String name, Runnable r) { add(name, () -> { r.run(); return true; }); }
    private void ticks(int n) { add("wait " + n, () -> waited >= n); }
    private void until(String name, int seconds, BooleanSupplier s) {
        add("until " + name, () -> {
            if (s.getAsBoolean()) return true;
            if (MC.screen instanceof DisconnectedScreen d) throw new IllegalStateException("disconnected: " + d.getNarrationMessage().getString());
            if (waited > seconds * 20) throw new IllegalStateException("not after " + seconds + " s: " + name + ", screen " + MC.screen);
            return false;
        });
    }

    void tick(ClientTickEvent.Post e) {
        if (MC.getOverlay() != null || at >= steps.size() || timingLeft > 0) return;
        if (!watched) { watched = true; Late.watch(Thread.currentThread()); }
        Step s = steps.get(at);
        if (waited == 0) Sessions.LOG.info("STEP {} {}", at, s.name);
        try {
            if (s.run.getAsBoolean()) { at++; waited = 0; } else waited++;
        } catch (Throwable t) {
            // the steps build on one another
            Sessions.LOG.error("STEP FAILED {}", s.name, t);
            Out.line("failed", "step", s.name, "why", t);
            Guard.report("at the failure");
            at = steps.size();
            MC.stop();
        }
    }

    // ---------------------------------------------------------------- the save

    private void title() { until("title", 240, () -> MC.screen instanceof TitleScreen); }

    /** What is left after a clean-up is what the game needs; what Windows gave it is measured from outside. */
    private void heap(String at) {
        act("heap " + at, () -> {
            Runtime r = Runtime.getRuntime();
            long before = r.totalMemory() - r.freeMemory();
            System.gc();
            long direct = 0;
            for (var p : java.lang.management.ManagementFactory.getPlatformMXBeans(java.lang.management.BufferPoolMXBean.class)) direct += p.getMemoryUsed();
            Out.line("heap", "at", at, "neededMb", (r.totalMemory() - r.freeMemory()) >> 20, "beforeMb", before >> 20, "takenMb", r.totalMemory() >> 20, "mostMb", r.maxMemory() >> 20,
                    "besideMb", java.lang.management.ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage().getUsed() >> 20, "buffersMb", direct >> 20);
        });
        ticks(20);
    }

    /** A save somebody has lived in has its land; this one gets it before it is copied. */
    private void landMade() {
        int[] seen = {0, 0};
        until("the land is made", 400, () -> {
            int now = MC.level.getChunkSource().getLoadedChunksCount();
            seen[1] = now == seen[0] ? seen[1] + 1 : 0;
            seen[0] = now;
            return seen[1] > 200;
        });
        act("land", () -> Out.line("made", "chunks", seen[0]));
    }

    private void source() {
        title();
        act("make the save", () -> {
            LevelSettings s = new LevelSettings("source", GameType.CREATIVE, false, Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel("source", s, new WorldOptions(4242, true, false), WorldPresets::createNormalWorldDimensions, MC.screen);
        });
        inSave();
        ticks(60);
        for (String c : new String[] {
                "gamerule doMobSpawning false", "gamerule doPatrolSpawning false", "gamerule doTraderSpawning false", "gamerule doWeatherCycle false", "weather clear", "time set 3000",
                "tp @s 0.5 150 0.5", "execute positioned over motion_blocking_no_leaves run tp @s ~ ~1 ~ 37 0"}) command(c);
        ticks(100);
        for (String c : new String[] {
                "fill ~-3 ~-1 ~-3 ~3 ~-1 ~3 polished_andesite", "fill ~-7 ~ ~-3 ~3 ~5 ~9 air", "fill ~-3 ~ ~-3 ~4 ~4 ~-2 magenta_concrete",
                "fill ~-5 ~-6 ~6 ~-5 ~4 ~6 gold_block", "setblock ~-5 ~5 ~6 sea_lantern", "setblock ~-1 ~ ~3 lantern",
                "kill @e[type=!player]", "give @s bread 7", "give @s iron_pickaxe", "give @s oak_log 12", "experience set @s 7 levels", "effect give @s luck 600 0",
                "gamemode survival @s", "damage @s 7 generic"}) command(c);
        ticks(60);
        act("hunger", () -> onServer(MC.getSingleplayerServer(), p -> p.getFoodData().setFoodLevel(11)));
        ticks(20);
    }

    private void command(String c) {
        act("/" + c, () -> onServer(MC.getSingleplayerServer(), p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c)));
        ticks(2);
    }
    private static void onServer(IntegratedServer s, java.util.function.Consumer<ServerPlayer> r) { s.execute(() -> r.accept(s.getPlayerList().getPlayers().get(0))); }

    private static void copy(Path from, Path to) {
        try {
            Files.walkFileTree(from, new SimpleFileVisitor<>() {
                @Override public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) throws IOException { Files.createDirectories(to.resolve(from.relativize(d))); return FileVisitResult.CONTINUE; }
                @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException { if (!f.endsWith("session.lock")) Files.copy(f, to.resolve(from.relativize(f))); return FileVisitResult.CONTINUE; }
            });
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    private static void repairs() {
        Screen s = MC.screen;
        if (s == null || !s.getClass().getName().endsWith("ConfirmFixScreen")) return;
        try {
            java.lang.reflect.Method m = s.getClass().getDeclaredMethod("resolve", boolean.class, boolean.class);
            m.setAccessible(true);
            Out.line("repair", "answered", "no backup, repair");
            m.invoke(s, false, true);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private void inSave() {
        until("in the save", 420, () -> { repairs(); return MC.level != null && MC.player != null && MC.getSingleplayerServer() != null && !MC.getSingleplayerServer().getPlayerList().getPlayers().isEmpty() && MC.screen == null; });
    }
    private void leave() {
        act("leave", () -> { MC.level.disconnect(); MC.disconnect(new TitleScreen()); });
        ticks(20);
    }

    private void normal(String name) {
        long[] t = {0};
        act("open " + name, () -> { t[0] = System.nanoTime(); MC.createWorldOpenFlows().openWorld(name, () -> { }); });
        inSave();
        act("times", () -> Out.line("normalOpening", "save", name, "ms", (System.nanoTime() - t[0]) / 1_000_000));
        ticks(PLAYED);
        act("no gaps", () -> gapsOf = "");
        leaveSave(name);
    }

    private void leaveSave(String name) {
        digest(name);
        time("alone in " + name, 300);
        act("standing", () -> {
            LocalPlayer c = MC.player;
            ServerPlayer s = MC.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            Out.line("standing", "save", name, "apart", c.position().distanceTo(s.position()), "health", c.getHealth(), "serverHealth", s.getHealth(), "food", c.getFoodData().getFoodLevel(), "level", c.experienceLevel,
                    "items", c.getInventory().items.stream().filter(i -> !i.isEmpty()).count(), "sessionsOpen", (Sessions.front == null ? 0 : 1) + (Sessions.back == null ? 0 : 1), "chunks", MC.level.getChunkSource().getLoadedChunksCount(),
                    "tablist", MC.getConnection().getOnlinePlayers().size());
        });
        leave();
        act("record of " + name, () -> Digest.saved(name));
    }

    private void digest(String label) {
        boolean[] done = {false};
        act("digest " + label, () -> {
            IntegratedServer s = Sessions.back != null && Sessions.back.server != null ? Sessions.back.server : MC.getSingleplayerServer();
            s.execute(() -> {
                // a failure here fails the run, but the rest of the scene is still worth seeing
                try { Digest.tables(s, label); } catch (Throwable t) { Sessions.LOG.error("STEP FAILED digest {}", label, t); Out.line("failed", "step", "digest " + label, "why", t); }
                done[0] = true;
            });
        });
        until("digest " + label + " written", 240, () -> done[0]);
    }

    // ---------------------------------------------------------------- the lobby

    private void lobby() {
        act("join the lobby", () -> {
            try {
                Sessions.enterLobby();
                String a = "127.0.0.1:" + Files.readString(LobbyDoor.shared("port.txt")).trim();
                ConnectScreen.startConnecting(new TitleScreen(), MC, ServerAddress.parseString(a), new ServerData("lobby", a, ServerData.Type.OTHER), false, null);
            } catch (Exception x) { throw new IllegalStateException(x); }
        });
        until("in the lobby", 240, () -> MC.level != null && MC.player != null && MC.screen == null && MC.player.getY() > 100);
        spot(0, 6, 180, 0);
        ticks(40);
    }

    private void spot(double x, double z, float yaw, float pitch) {
        act("spot " + x + " " + z, () -> MC.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "lobbyspot %.2f %.2f %.1f %.1f", x, z, yaw, pitch)));
        ticks(12);
    }

    private void beside(String name) {
        time("lobby alone, before " + name, 300);
        act("choose " + name, () -> { gapsOf = "loading " + name; try { SaveOpener.open(name); } catch (Exception x) { throw new IllegalStateException(x); } });
        until(name + " in the door", 240, () -> { sound(); return Door.passable(); });
        act("loaded", () -> { gapsOf = ""; });
    }
    private static void sound() { if (SaveOpener.lost != null) throw new IllegalStateException("the save was lost: " + SaveOpener.lost); }

    private void looks() {
        act("no hud", () -> MC.options.hideGui = true);
        shot("door-far");
        time("the door in view, far", 400);
        spot(2.6, 3, 135, 0);
        shot("door-from-the-right");
        spot(-2.6, 3, 225, 0);
        shot("door-from-the-left");
        spot(0, 1.4, 180, 0);
        shot("door-near");
        time("the door in view, near", 400);
        spot(0.4, 1.0, 205, -20);
        shot("door-slanting");
        act("planted: no near plane", () -> Door.clipped = false);
        spot(0, 6, 180, 0);
        shot("planted-unclipped");
        act("near plane again", () -> Door.clipped = true);
        spot(0, 6, 0, 0);
        time("the door behind the back", 400);
        spot(0, 6, 180, 0);
        act("hud", () -> MC.options.hideGui = false);
        shot("door-with-hud");
    }

    private void waits() {
        long[] m = new long[6];
        float[] health = {0};
        act("a zombie beside the one who waits", () -> onServer(Sessions.back.server, p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "execute at @s run summon zombie ~-2 ~ ~2 {PersistenceRequired:1b,ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}]}")));
        act("begin to wait", () -> {
            m[0] = System.nanoTime();
            m[1] = MC.level.getGameTime();
            m[2] = Sessions.back.server.getTickCount();
            m[3] = Sessions.levelOf(Sessions.back).getGameTime();
            m[4] = Sessions.back.ticks;
            m[5] = luck(Sessions.back.server);
            health[0] = Sessions.back.server.getPlayerList().getPlayers().get(0).getHealth();
            MC.options.keyJump.setDown(true);
            MC.options.keyAttack.setDown(true);
        });
        ticks(200);
        act("waited", () -> {
            MC.options.keyJump.setDown(false);
            MC.options.keyAttack.setDown(false);
            double s = (System.nanoTime() - m[0]) / 1e9;
            Session b = Sessions.back;
            ServerPlayer p = b.server.getPlayerList().getPlayers().get(0);
            LocalPlayer c = Sessions.playerOf(b);
            List<Mob> mobs = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(30));
            Out.line("waiting", "seconds", s, "lobbyTicksPerSecond", (MC.level.getGameTime() - m[1]) / s, "saveTicksPerSecond", (b.server.getTickCount() - m[2]) / s,
                    "saveTimeOnClientPerSecond", (Sessions.levelOf(b).getGameTime() - m[3]) / s, "saveClientTicksPerSecond", (b.ticks - m[4]) / s, "chunks", Sessions.levelOf(b).getChunkSource().getLoadedChunksCount(),
                    "health", p.getHealth(), "healthBefore", health[0], "mobs", mobs.size(), "hunting", mobs.stream().filter(x -> x.getTarget() == p).count(), "luck", luck(b.server), "luckBefore", m[5],
                    "clientApart", c.position().distanceTo(p.position()), "sameLevel", MC.level == Sessions.levelOf(b), "heapMb", (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20);
            Guard.report("waiting");
        });
        act("the zombie goes", () -> onServer(Sessions.back.server, p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "tp @e[type=zombie] ~ -200 ~")));
        ticks(40);
    }

    /** What is left of the effect the save's player had when it was made: a clock of their own life. */
    private static int luck(IntegratedServer s) { return s.getPlayerList().getPlayers().get(0).getActiveEffects().stream().mapToInt(x -> x.getDuration()).findFirst().orElse(-1); }

    private void faults() {
        act("planted: a setting", () -> Digest.plant = true);
        digest("planted-setting");
        act("setting back", () -> Digest.plant = false);
        act("planted: a leak, guard on", () -> Sessions.back.connection.send(new ServerboundSwingPacket(InteractionHand.MAIN_HAND)));
        ticks(10);
        act("counted", () -> Guard.report("planted, guard on"));
        act("planted: a leak, guard off", () -> { Guard.on = false; Sessions.back.connection.send(new ServerboundSwingPacket(InteractionHand.MAIN_HAND)); Guard.on = true; });
        ticks(10);
        act("counted", () -> Guard.report("planted, guard off"));
    }

    // ---------------------------------------------------------------- the crossings

    /** An eye two hundredths of a block before the door, moved to the other side without a step: the two pictures must be the same. */
    private void stillCrossing() {
        spot(0, Door.PLANE + 0.02, 180, 0);
        act("no hud", () -> MC.options.hideGui = true); // gaps are not taken here: writing the pictures makes some
        ticks(20);
        act("pictures", () -> stillShots = 1);
        until("crossed", 60, () -> stillShots == 0);
        act("hud", () -> { MC.options.hideGui = false; });
        ticks(PLAYED);
        shot("after-the-still-crossing");
    }

    private void walk() { walk(""); }
    private void walk(String with) {
        spot(0.35, 5.5, 180, 0);
        act("walk", () -> { gapsOf = with + "crossing walk"; walking = true; times.clear(); MC.options.keyUp.setDown(true); });
        until("crossed", 60, () -> { sound(); return Sessions.front != null && Sessions.front.server != null || Sessions.front == null; });
        act("walked", () -> { });
        ticks(8);
        act("stop", () -> { MC.options.keyUp.setDown(false); walking = false; frames(with + "walking through", times); });
        ticks(PLAYED - 8);
        act("gaps", () -> gapsOf = "");
        shot(with + "after-the-walk");
    }

    private void thaw() {
        int[] before = {0};
        act("planted: the one who waits lives on", () -> { before[0] = luck(Sessions.back.server); Sessions.thawed = true; });
        ticks(200);
        act("close the save, stay in the lobby", () -> { Out.line("thawed", "luckBefore", before[0], "luck", luck(Sessions.back.server)); Sessions.thawed = false; SaveOpener.closeBack(); });
        until("closed", 60, () -> Sessions.back == null);
        time("lobby alone, after a save", 300);
        shot("lobby-after-a-save");
        act("leave the lobby", () -> { MC.level.disconnect(); MC.disconnect(new TitleScreen()); Sessions.leaveLobby(); });
        ticks(20);
        act("record", () -> Digest.saved("thaw"));
    }

    // ---------------------------------------------------------------- pictures

    /** The judge counts the colours in the pictures, so that a run can be judged again. */
    private void shot(String name) { act("picture " + name, () -> { try (NativeImage i = grab()) { save(i, name); } }); }
    private static NativeImage grab() { return Screenshot.takeScreenshot(MC.getMainRenderTarget()); }
    private static void save(NativeImage i, String name) {
        try { Files.createDirectories(Path.of("lobbydoor/shots")); i.writeToFile(Path.of("lobbydoor/shots", name + ".png")); } catch (IOException e) { throw new IllegalStateException(e); }
    }

    private void time(String name, int frames) {
        act("time " + name, () -> { times.clear(); timing = name; timingLeft = frames; Door.drawn = 0; Door.drawNanos = 0; });
        ticks(1);
    }

    private static void frames(String name, List<Long> l) {
        long[] a = l.stream().mapToLong(Long::longValue).sorted().toArray();
        if (a.length == 0) return;
        double mean = Arrays.stream(a).average().orElse(0) / 1e6;
        Out.line("frames", "name", name, "n", a.length, "fps", 1000 / mean, "p50", a[a.length / 2] / 1e6, "p95", a[(int) (a.length * 0.95)] / 1e6, "p99", a[(int) (a.length * 0.99)] / 1e6, "max", a[a.length - 1] / 1e6,
                "doorDrawn", Door.drawn, "doorCpuMs", Door.drawn == 0 ? 0 : Door.drawNanos / 1e6 / Door.drawn);
    }

    void frame(RenderFrameEvent.Post e) {
        long now = System.nanoTime(), gap = now - lastFrame;
        lastFrame = now;
        Late.picture(now, !gapsOf.isEmpty(), gapsOf + ", " + SaveOpener.stage + ", " + SaveOpener.sinceChoice());
        if (!gapsOf.isEmpty() && gap > 50_000_000L) Out.line("gap", "in", gapsOf, "ms", gap / 1_000_000, "stage", SaveOpener.stage, "at", SaveOpener.sinceChoice());
        if (timingLeft > 0 || walking) {
            times.add(gap);
            if (timingLeft > 0 && --timingLeft == 0) frames(timing, times.subList(1, times.size()));
        }
        if (stillShots > 0) still();
    }

    private void still() {
        switch (stillShots++) {
            case 1 -> first = grab();
            case 2 -> { second = grab(); Door.crossNow = true; }
            case 3 -> {
                NativeImage after = grab();
                Out.line("still", "crossed", Door.crossed, "before", different(first, second), "over", different(second, after));
                save(second, "still-last-in-the-lobby");
                save(after, "still-first-in-the-save");
                first.close();
                second.close();
                after.close();
                stillShots = 0;
            }
            default -> { }
        }
    }

    /** The share of the picture whose colour changed by more than 16 of 255, in percent. */
    private static double different(NativeImage a, NativeImage b) {
        long big = 0;
        for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++) {
            int p = a.getPixelRGBA(x, y), q = b.getPixelRGBA(x, y);
            for (int s = 0; s < 24; s += 8) if (Math.abs((p >> s & 255) - (q >> s & 255)) > 16) { big++; break; }
        }
        return Math.round(1e4 * big / (a.getWidth() * (double) a.getHeight())) / 100.0;
    }
}
