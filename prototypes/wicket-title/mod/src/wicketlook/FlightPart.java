package wicketlook;

import com.mojang.blaze3d.platform.NativeImage;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.flight.View;
import dev.acemagex.wicket.flight.Plan;
import dev.acemagex.wicket.flight.Way;
import dev.acemagex.wicket.room.Building;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

/**
 * The way from the waking picture into the hall, played: untouched for the times, sampled at every picture for darkness and jumps,
 * and once more for pictures to look at. Then a key in the middle of it, the short way, and the castle built on and saved.
 */
class FlightPart {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final String WICKET = "dev.acemagex.wicket.client.", OWN_WORLD = "wickets_castle";
    /** In the middle of the gate, where its left leaf stands once it is open, and under the player's feet when they come. */
    private static final BlockPos GATE = new BlockPos(0, 104, 21), LEAF = new BlockPos(-8, 104, 18), FEET = new BlockPos(0, 100, 4);
    /** A place in the hall where nothing stands. */
    private static final BlockPos MARK = new BlockPos(0, 101, 8);
    /** Below this, of 255, a picture counts as black. A step to the next is a cut if it is so large, and so many times what the steps around it are. */
    static final double BLACK = 3, CUT = 5, TIMES = 3;
    /** Seconds of the long way at which a picture is taken. Below 0 the painting is still there: whole, half, almost gone. */
    static final double[] LONG = {-1.8, -0.7, 0, 2.5, 4.8, 6.2, 7.2, 9};
    static final double[] SHORT = {0, 1, 1.9};

    enum Watch { TIMES, SAMPLES, PICTURES, NOTHING }

    private final Scene s;
    private final boolean builds;
    private Watch watch = Watch.TIMES;
    private double[] moments = LONG;
    private String kind = "long";

    // what the pictures of one flight told
    final List<String> stages = new ArrayList<>();
    private final List<Double> between = new ArrayList<>();
    double furthest;
    int missing, taken, after;
    /** How many chunks were missing as this way was first seen, after its first step. */
    private int absent;
    private long last;
    /** When the picture began to go, when it was gone, and when the player had control. */
    private long melts, whole, theirs;
    private double[] sample, first;
    /** The last picture of the flight and the first ones after it. Written once all are there: writing halts the game, and what flashes would be over. */
    private final List<NativeImage> end = new ArrayList<>();
    double darkest;
    /** From each picture to the next: how far apart they are, and at what second. */
    final List<double[]> steps = new ArrayList<>();
    /** How bright it was before the boat, and in it. */
    double light, dark;
    private int looks, gone;
    private boolean met;
    /** Pieces of land in sight that aren't built yet or still fade in: when the picture began to go, when it was gone, and a second later. */
    final List<String> unfinished = new ArrayList<>();
    /** What the same count said while the land was still coming: if it never found any, it would prove nothing. */
    private String control;
    private static final double[] COUNTED = {-99, 0, 1};

    FlightPart(Scene s, boolean builds) {
        this.s = s;
        this.builds = builds;
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RenderFrameEvent.Pre.class, e -> before());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RenderFrameEvent.Post.class, e -> drawn());
    }

    void play() {
        s.first();
        s.act("begin", this::clear);
        s.lend();
        s.until("the way in begins", 420, FlightPart::flies);
        ends("the way in", 60);
        s.act("look", () -> {
            Scene.fact("the way in: all of it, in its order", inOrder() && furthest > 9.7, stages + ", " + absent + " chunks missing at its first step, up to second " + furthest);
            Scene.fact("the way in: the picture goes only once all of the land is there", missing == 0, missing + " chunks are missing");
            whole("the way in");
            times("the way in");
        });
        hands();

        out();

        s.section++;
        again("sampled", Watch.SAMPLES, "long", LONG);
        s.act("look", () -> {
            Scene.fact("every picture: none is black", darkest > BLACK, "the darkest has " + round(darkest) + " of 255");
            Scene.fact("every picture: no cut, the first of the player's own eyes neither", cut(steps) == null, steps.size() + " steps, the largest " + largest() + (cut(steps) == null ? "" : ", a cut " + told(cut(steps))));
            List<double[]> planted = new ArrayList<>(steps);
            planted.add(planted.size() / 2, new double[] {apart(first, sample), 99});
            Scene.fact("control: a cut from the painting to the hall is found", cut(planted) != null && cut(planted)[1] == 99, round(apart(first, sample)));
            planted = new ArrayList<>(steps);
            for (int i = 0; i < 2; i++) planted.add(planted.size() / 3, new double[] {mean(sample), 99});
            Scene.fact("control: one black picture is found", cut(planted) != null && cut(planted)[1] == 99, round(mean(sample)));
        });

        s.section++;
        again("for its pictures", Watch.PICTURES, "long", LONG);
        s.act("the hall", () -> {
            Scene.fact("pictures of the long way", taken == LONG.length, taken);
            Scene.fact("the hall: they stand where the castle's file says", MC.player.position().distanceTo(castle().arrives()) < 0.01, MC.player.position());
            Scene.shot("hall");
            MC.getWindow().setWindowed(1720, 720);
        });
        s.ticks(20);
        s.act("the hall in a wide window", () -> {
            Scene.fact("the window is wide", MC.getWindow().getWidth() > 2.3 * MC.getWindow().getHeight(), MC.getWindow().getWidth() + " by " + MC.getWindow().getHeight());
            Scene.shot("hall-wide");
            MC.getWindow().setWindowed(1280, 720);
            MC.player.setYRot(0);
        });
        s.ticks(10);
        s.act("the hall, looking back", () -> { Scene.shot("hall-back"); MC.player.setYRot(180); });
        s.ticks(5);

        s.section++;
        s.act("fly once more", () -> { clear(); watch = Watch.NOTHING; begin(false); });
        s.until("over the water", 60, () -> flies() && "FLIGHT".equals(stage()) && second() > 1);
        s.act("press a key", () -> Scene.key(32));
        ends("a key", 1);
        s.act("look", () -> Scene.fact("a key in the middle of it: in the hall within a second", isTheirs() && stages.contains("SKIPPED"), stages + " at second " + furthest));

        s.section++;
        again("the short way", Watch.TIMES, "short", SHORT);
        s.act("look", () -> { Scene.fact("the short way: all of it", furthest > 2 && furthest < 2.8 && missing == 0, "up to second " + furthest); times("the short way"); });
        again("the short way, for its pictures", Watch.PICTURES, "short", SHORT);

        s.section++;
        world();
        if (builds) {
            s.section++;
            build();
        } else {
            leave();
        }
    }

    // ---------------------------------------------------------------- the parts

    /** The player can walk and look from where the flight has ended. */
    private void hands() {
        final double[] z = new double[1];
        s.act("look", () -> {
            Scene.fact("at its end: the player looks out of their own eyes, and no screen is open", isTheirs(), eyes());
            Scene.fact("at its end: they stand on the floor of the hall", MC.player.onGround() && MC.level.getBlockState(FEET).is(Blocks.PURPLE_WOOL), MC.player.position());
            Scene.fact("at its end: the gate stands open, with its leaves against the wall and their light out", isOpen(), MC.level.getBlockState(GATE) + ", " + MC.level.getBlockState(LEAF));
            Scene.fact("at its end: the mouse is the game's, as in any world", MC.mouseHandler.isMouseGrabbed() == MC.isWindowActive(), MC.isWindowActive() ? "the window is active" : "the window isn't active");
            Scene.fact("at its end: the words on Escape can be read", words().contains("Escape"), words());
            z[0] = MC.player.getZ();
            hold(87, true);
        });
        s.ticks(10);
        s.act("look", () -> { hold(87, false); Scene.fact("at its end: the key for forwards moves them forwards", z[0] - MC.player.getZ() > 0.8, round(z[0] - MC.player.getZ()) + " blocks"); hold(83, true); });
        s.ticks(10);
        s.act("and back", () -> hold(83, false));
        s.ticks(10);
        s.act("close the options", () -> { looks = gone = 0; MC.options.broadcastOptions(); });
        s.until("their word is with the castle", 10, () -> { gone = Math.max(gone, missing(13)); return ++looks >= 40; });
        s.act("look", () -> Scene.fact("the options said once more: no land goes", gone == 0, gone + " chunks went, the player's own distance is " + MC.options.renderDistance().get()));
        s.act("planted: the camera stays outside", () -> View.set(new Way.Eye(0.5, 104, 42, 180, 0), 70, 1));
        s.ticks(5);
        s.act("look", () -> { Scene.fact("control: a camera that stays outside is seen", !isTheirs(), eyes()); View.free(); });
        s.ticks(5);
        s.act("look", () -> Scene.fact("control: and it is the player's again", isTheirs(), eyes()));
    }

    /** On foot through the open gate, by the castle's own word too, to the boat. */
    private void out() {
        s.act("turn round and walk", () -> { MC.player.setYRot(0); hold(87, true); });
        s.until("out of the gate", 15, () -> MC.player.getZ() > 25);
        s.ticks(20);
        s.act("look", () -> {
            hold(87, false);
            Scene.fact("the gate can be walked through", MC.player.getZ() > 27 && MC.player.getY() > 90, MC.player.position());
            Scene.shot("outside");
            Scene.fact("a boat lies at the foot of the steps", boats().size() == 1 && Math.abs(boats().getFirst().getZ() - 41.6) < 2, boats());
        });
        board();
        s.ticks(70);
        s.act("look", () -> {
            dark = mean(grid());
            Scene.fact("the boat: it drifts out and it gets dark", dark < light * 0.6 && MC.player.getZ() > 42.5, round(light) + " before, now " + round(dark) + ", at " + MC.player.position());
            Scene.shot("boat");
            hold(340, true);
        });
        s.until("out of the boat", 2, () -> MC.player.getVehicle() == null);
        s.act("let go", () -> hold(340, false));
        s.ticks(60);
        // they swim now, and under a shader pack the lake itself is dark by night
        s.act("look", () -> {
            Scene.fact("the boat: whoever steps out stays, and the dark lifts", mean(grid()) > dark * 1.3, round(dark) + " in the boat, now " + round(mean(grid())));
            Scene.shot("after-the-boat");
        });
        s.until("the boat comes back", 20, () -> boats().size() == 1 && Math.hypot(boats().getFirst().getX() - 5.5, boats().getFirst().getZ() - 41.6) < 0.5);
        s.act("look", () -> Scene.fact("the boat: an empty one comes back to the shore", true, boats()));
        s.act("swim", () -> hold(32, true));
        walk("to the steps", 0.5, 38, 1.5);
        s.act("stand", () -> hold(32, false));
        mist();
        s.act("look north", () -> MC.player.setYRot(180));
        s.ticks(20);
    }

    /** Far out onto the lake, in steps that the castle's server still takes for somebody who moves fast. */
    private void mist() {
        s.act("out", () -> hold(32, true));
        s.until("far out", 10, () -> {
            // the far edge of what is allowed
            if (castle().away(MC.player.getX(), MC.player.getZ()) > castle().roam() - 2) return true;
            MC.player.setPos(MC.player.getX(), MC.player.getY(), MC.player.getZ() + Math.min(4, 93 - MC.player.getZ()));
            return false;
        });
        s.ticks(6);
        s.act("look", () -> { Scene.fact("the lake: far out one sees mist and nothing else", MC.player.getZ() > 90 && flat(grid()) < 3, "at " + MC.player.position() + ", spots differ by " + round(flat(grid()))); Scene.shot("mist"); });
        s.ticks(5);
        s.act("and farther", () -> { hold(32, false); MC.player.setPos(MC.player.getX(), MC.player.getY(), MC.player.getZ() + 4); });
        s.until("led back", 5, () -> MC.player.getZ() < 10);
        s.ticks(40);
        s.act("look", () -> Scene.fact("the lake: whoever goes on stands in the hall again, and sees it", MC.player.onGround() && castle().away(MC.player.getX(), MC.player.getZ()) < 1 && flat(grid()) > 6, "at " + MC.player.position() + ", spots differ by " + round(flat(grid()))));
    }

    /** What the castle's file says of itself. */
    Plan castle() {
        try { return Building.plan(s.castleDir); } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** A new world beside the castle, through the door, and back again: what the castle costs meanwhile, and how soon it is in view. */
    void world() {
        final long[] left = {0};
        s.act("a new world, beside the castle", () -> {
            Scene.keep("ALWAYS");
            memory("the castle alone");
            clear();
            watch = Watch.NOTHING;
            LevelSettings l = new LevelSettings("look", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel("look", l, new WorldOptions(7, false, false), WorldPresets::createNormalWorldDimensions, null);
        });
        s.ticks(60);
        s.act("look", () -> Scene.shot("door-on-its-way"));
        s.until("the door is open", 300, () -> { s.repairs(); return door().state().stage() == Beyond.Stage.READY; });
        s.ticks(100);
        s.act("look", () -> { memory("a world beside it"); Scene.shot("door"); MC.player.setYRot(180); hold(87, true); });
        s.until("through the door", 30, () -> !door().inCastle());
        s.act("turn round", () -> { hold(87, false); MC.player.setYRot(MC.player.getYRot() + 180); });
        s.ticks(8);
        s.act("the castle from the world", () -> Scene.shot("door-from-the-world"));
        s.inTheWorld();
        // the castle falls asleep after two seconds
        s.ticks(300);
        s.act("look", () -> {
            memory("in the world, the castle rests");
            Scene.fact("in a world: the player's own distance holds, and nobody's eye is led", MC.options.getEffectiveRenderDistance() == MC.options.renderDistance().get() && isTheirs(), MC.options.getEffectiveRenderDistance() + " chunks, " + eyes());
        });
        s.act("leave it", () -> {
            clear();
            s.clear();
            watch = Watch.TIMES;
            kind = "short";
            left[0] = System.nanoTime();
            MC.level.disconnect();
            MC.disconnect();
            Scene.title();
        });
        s.until("the castle is in view", 420, () -> flies() && "FLIGHT".equals(stage()) && second() >= 0);
        s.act("time", () -> {
            double t = (System.nanoTime() - left[0]) / 1e9;
            Scene.fact("back from a world: the castle that rested is in view within 5 s", t < 5 && !s.ended(), round(t) + " s");
        });
        s.act("keep", () -> LandTrace.write("land-back.csv"));
        ends("back from a world", 60);
        s.act("look", () -> {
            Scene.fact("back from a world: the short way, all of it, over land that was there", furthest > 2 && furthest < 2.8 && missing == 0 && isTheirs(), stages + ", up to second " + furthest + ", " + missing + " chunks are missing");
            times("back from a world");
        });
        s.until("the rest of the land", 30, () -> missing(13) == 0);
        s.act("look", () -> { Scene.fact("back from a world: the land beyond follows", true, ""); memory("in the castle again"); });
        s.ticks(20);
    }

    static Beyond door() {
        try {
            Field f = Class.forName(WICKET + "door.Choosing").getDeclaredField("IT");
            f.setAccessible(true);
            return (Beyond) f.get(null);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    /** What is in use after a cleaning, and what the land that is drawn takes on the graphics card, where Sodium says it. */
    static void memory(String when) {
        System.gc();
        Runtime r = Runtime.getRuntime();
        String drawn = "";
        try {
            Class<?> c = Class.forName("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer");
            Object it = c.getMethod("instanceNullable").invoke(null);
            if (it != null) drawn = String.valueOf(c.getMethod("getDebugStrings").invoke(it));
        } catch (ReflectiveOperationException x) { drawn = "no Sodium"; }
        Scene.line("memory", "when", when, "heapMb", (r.totalMemory() - r.freeMemory()) >> 20, "ofMb", r.totalMemory() >> 20, "chunks", MC.level.getChunkSource().getLoadedChunksCount(), "drawn", drawn);
    }

    /** The last thing in a run: nothing can be played after it. */
    private void leave() {
        s.section++;
        s.act("look south", () -> NeoForge.EVENT_BUS.addListener(GameShuttingDownEvent.class, e -> {
            Scene.fact("the boat: the game ends with it, by itself", MC.player != null && MC.player.getVehicle() instanceof Boat, "");
            Scene.line("end");
        }));
        walk("out of the gate", 0.5, 26, 1);
        board();
        s.until("the game ends", 10, () -> false);
    }

    void board() {
        walk("to the boat", 5.5, 41.6, 2);
        s.act("look at it", () -> { light = mean(grid()); MC.player.lookAt(EntityAnchorArgument.Anchor.EYES, boats().getFirst().getBoundingBox().getCenter()); });
        s.ticks(5);
        s.act("click it", () -> {
            Scene.fact("the boat: it is under the crosshair", MC.hitResult instanceof EntityHitResult h && h.getEntity() instanceof Boat, MC.hitResult);
            MC.gameMode.interact(MC.player, boats().getFirst(), InteractionHand.MAIN_HAND);
        });
        s.until("in the boat", 3, () -> MC.player.getVehicle() instanceof Boat);
    }

    void walk(String name, double x, double z, double near) {
        s.act("walk, " + name, () -> hold(87, true));
        s.until(name, 20, () -> {
            double dx = x - MC.player.getX(), dz = z - MC.player.getZ();
            MC.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
            return Math.hypot(dx, dz) < near;
        });
        s.act("stand", () -> hold(87, false));
    }

    private static List<Boat> boats() { return MC.level.getEntitiesOfClass(Boat.class, new AABB(-12, 90, 30, 13, 100, 60)); }

    private static boolean isOpen() { return MC.level.getBlockState(GATE).isAir() && MC.level.getBlockState(LEAF).is(Blocks.YELLOW_STAINED_GLASS); }

    void again(String name, Watch how, String way, double[] at) {
        s.act("fly again, " + name, () -> { clear(); watch = how; kind = way; moments = at; begin(way.equals("short")); });
        s.until("it flies, " + name, 5, FlightPart::flies);
        ends(name, 90);
        s.act("look", () -> Scene.fact(name + ": it ends in the player's own eyes", isTheirs(), eyes()));
    }

    void ends(String name, int seconds) {
        s.until("the end: " + name, seconds, () -> MC.screen == null);
        s.ticks(20);
    }

    /** /wicket castle edit and save, the way a player uses them, and a second castle out of the file that was saved. */
    private void build() {
        s.act("/wicket castle edit, in the castle itself", () -> MC.player.connection.sendCommand("wicket castle edit"));
        inTheOwnWorld();
        s.act("look", () -> {
            Scene.fact("/wicket castle edit: the castle stands in a creative world, with the player in its hall", stands() && MC.gameMode.getPlayerMode() == GameType.CREATIVE && MC.player.position().distanceTo(FEET.above().getBottomCenter()) < 2, MC.player.position());
            Scene.shot("edit");
            IntegratedServer server = MC.getSingleplayerServer();
            server.submit(() -> server.overworld().setBlockAndUpdate(MARK, Blocks.GOLD_BLOCK.defaultBlockState())).join();
        });
        s.ticks(20);
        s.act("/wicket castle save", () -> { Scene.fact("the castle's file isn't there before", !Files.exists(saved()), ""); MC.player.connection.sendCommand("wicket castle save"); });
        s.until("it is saved", 60, () -> Files.exists(saved()));
        s.ticks(20);
        s.act("a second one, out of that file", () -> {
            try {
                Scene.fact("/wicket castle save: a file about as large as the castle that came", Files.size(saved()) > 400_000 && Files.size(saved()) < 3_000_000, Files.size(saved()) / 1024 + " KB");
                MC.level.disconnect();
                MC.disconnect();
                delete(Path.of("saves", OWN_WORLD));
            } catch (IOException x) { throw new IllegalStateException(x); }
            call("Works", "edit", new Class<?>[0]);
        });
        inTheOwnWorld();
        s.act("look", () -> Scene.fact("the saved castle is the next one: with the block that was put into it", stands() && MC.level.getBlockState(MARK).is(Blocks.GOLD_BLOCK), MC.level.getBlockState(MARK)));
    }

    private void inTheOwnWorld() {
        s.until("in the castle's own world", 120, () -> {
            s.repairs();
            return MC.level != null && MC.player != null && MC.screen == null && MC.getSingleplayerServer() != null && Files.exists(Path.of("saves", OWN_WORLD, Building.PLAN)) && stands();
        });
        s.ticks(40);
    }

    private static Path saved() { return Path.of(Building.OWN); }
    private static boolean stands() { return MC.level.getBlockState(FEET).is(Blocks.PURPLE_WOOL) && !MC.level.getBlockState(GATE).isAir(); }

    // ---------------------------------------------------------------- picture by picture

    /** All parts of a long way. It waits for the land only if some is missing: what is all there at the first step is never waited for. */
    final boolean inOrder() {
        return stages.equals(List.of("LAND", "LOOKS", "REST", "FLIGHT")) || absent == 0 && stages.equals(List.of("LOOKS", "REST", "FLIGHT"));
    }

    void clear() {
        absent = -1;
        stages.clear();
        between.clear();
        furthest = -99;
        missing = -1;
        unfinished.clear();
        control = null;
        LandTrace.clear();
        taken = after = 0;
        last = melts = whole = theirs = 0;
        sample = first = null;
        darkest = 255;
        steps.clear();
    }

    /** What the flight has settled for the picture that is about to be drawn. */
    private void before() {
        s.stands();
        if (!flies()) return;
        String stage = stage();
        if (stages.isEmpty()) absent = missing(13);
        if (stages.isEmpty() || !stages.getLast().equals(stage)) stages.add(stage);
        LandTrace.note(stage, (Integer) get(MC.screen, "look"), second());
        if (stage.equals("LOOKS") && control == null) {
            String now = unfinished();
            if (!now.startsWith("0 ")) control = now;
        }
        if (!stage.equals("FLIGHT")) return;
        if (missing < 0) missing = missing(kind.equals("long") ? 13 : 4);
        furthest = Math.max(furthest, second());
        if (melts == 0) melts = System.nanoTime();
        if (whole == 0 && second() >= 0) whole = System.nanoTime();
        if (watch == Watch.TIMES) {
            long now = System.nanoTime();
            if (last != 0) between.add((now - last) / 1e6);
            last = now;
        }
        if (unfinished.size() < COUNTED.length && second() >= COUNTED[unfinished.size()]) {
            unfinished.add(unfinished());
            last = System.nanoTime(); // the counting is no picture's time
        }
    }

    private void drawn() {
        if (whole != 0 && theirs == 0 && isTheirs()) theirs = System.nanoTime();
        boolean on = flies() && "FLIGHT".equals(stage());
        // what the player sees first, as it is before all land has been there once. The halt for it is no halt of the flight
        if (watch == Watch.TIMES && on && !met && second() >= 0) {
            met = true;
            Scene.shot("first-at-0.0");
            last = 0;
        }
        if (watch == Watch.PICTURES && on && taken < moments.length && second() >= moments[taken]) {
            Scene.shot(kind + "-" + taken + "-at-" + moments[taken]);
            taken++;
        }
        // half a second longer than the flight, for the step into the player's own eyes
        if (watch != Watch.SAMPLES || !on && (first == null || MC.screen != null || after++ > 30)) return;
        NativeImage shown = Screenshot.takeScreenshot(MC.getMainRenderTarget());
        double[] now = grid(shown);
        keep(shown, on);
        if (first == null) first = now;
        darkest = Math.min(darkest, mean(now));
        if (sample != null) steps.add(new double[] {apart(sample, now), on ? second() : 10 + after / 60.0});
        sample = now;
    }

    private void keep(NativeImage i, boolean flying) {
        if (flying) {
            end.forEach(NativeImage::close);
            end.clear();
        }
        if (flying || after <= 4 || after == 30) end.add(i);
        else i.close();
        if (flying || after != 30) return;
        for (int k = 0; k < end.size(); k++) try (NativeImage one = end.get(k)) { one.writeToFile(Path.of("wicketlook/shots", "end-" + k + ".png")); } catch (IOException x) { throw new IllegalStateException(x); }
        end.clear();
    }

    /** The step that stands out from the four before it and the four after it. A quick turn of the eye makes many large ones, a cut one, a black picture two. */
    static double[] cut(List<double[]> all) {
        for (int i = 0; i < all.size(); i++) {
            double[] near = new double[8];
            int n = 0;
            for (int k = Math.max(0, i - 4); k <= Math.min(all.size() - 1, i + 4); k++) if (k != i) near[n++] = all.get(k)[0];
            java.util.Arrays.sort(near, 0, n);
            if (n > 0 && all.get(i)[0] > CUT && all.get(i)[0] > TIMES * near[n / 2]) return all.get(i);
        }
        return null;
    }
    private String largest() { return largest(steps); }
    static String largest(List<double[]> steps) { return steps.stream().sorted((a, b) -> Double.compare(b[0], a[0])).limit(3).map(FlightPart::told).toList().toString(); }
    static String told(double[] step) { return round(step[0]) + " at " + String.format(java.util.Locale.ROOT, "%.2f", step[1]); }

    /** The picture as 64 by 36 spots, each the mean of 25 places in it: a grain of the stones that moves is no change. */
    static double[] grid() {
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) { return grid(i); }
    }
    static double[] grid(NativeImage i) {
        double[] d = new double[64 * 36 * 3];
        for (int y = 0; y < 180; y++) for (int x = 0; x < 320; x++) {
            int c = i.getPixelRGBA((2 * x + 1) * i.getWidth() / 640, (2 * y + 1) * i.getHeight() / 360), k = (y / 5 * 64 + x / 5) * 3;
            d[k] += (c & 255) / 25.0;
            d[k + 1] += (c >> 8 & 255) / 25.0;
            d[k + 2] += (c >> 16 & 255) / 25.0;
        }
        return d;
    }

    static double mean(double[] a) {
        double sum = 0;
        for (double v : a) sum += v;
        return sum / a.length;
    }

    /** How far the spots of a picture lie from their mean, colour by colour. */
    static double flat(double[] a) {
        double[] middle = new double[3];
        for (int i = 0; i < a.length; i++) middle[i % 3] += a[i] * 3 / a.length;
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += Math.abs(a[i] - middle[i % 3]);
        return sum / a.length;
    }

    static double apart(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += Math.abs(a[i] - b[i]);
        return sum / a.length;
    }

    /** How far apart two pictures lie as a whole, and in the area where it is most. */
    static double[] pair(double[] a, double[] b) { return new double[] {apart(a, b), worst(a, b)}; }
    static String both(double[] pair) { return round(pair[0]) + " (at most " + round(pair[1]) + ")"; }

    /** The same in the one of 32 areas in which they lie farthest apart: a cloud that vanishes is little of the whole picture. */
    static double worst(double[] a, double[] b) {
        double[] sum = new double[32];
        for (int i = 0; i < a.length; i++) sum[i / 3 / 64 / 9 * 8 + i / 3 % 64 / 8] += Math.abs(a[i] - b[i]) / (a.length / 32.0);
        return java.util.Arrays.stream(sum).max().orElse(0);
    }

    void times(String what) {
        List<Double> t = between.stream().sorted().toList();
        Scene.line("control", "way", what, "fromTheMeltingMs", (theirs - melts) / 1_000_000, "fromThePicturesEndMs", (theirs - whole) / 1_000_000);
        if (t.isEmpty()) { Scene.fact(what + ": its times", false, "no picture was timed"); return; }
        Scene.fact(what + ": no picture takes over 100 ms", t.getLast() <= 100, t.size() + " pictures, half of them within " + round(t.get(t.size() / 2)) + " ms, 99 of 100 within " + round(t.get(t.size() * 99 / 100)) + ", the longest " + round(t.getLast()));
    }

    // ---------------------------------------------------------------- looking

    static boolean flies() { return Scene.is("Arrival"); }
    static String stage() { return String.valueOf(get(MC.screen, "stage")); }
    private static double second() { return (Double) get(MC.screen, "second"); }

    /** No screen, and the camera is where the player's eyes are and looks where they look. */
    static boolean isTheirs() {
        Camera c = MC.gameRenderer.getMainCamera();
        return MC.screen == null && c.getPosition().distanceTo(MC.player.getEyePosition()) < 0.3 && Math.abs(net.minecraft.util.Mth.wrapDegrees(c.getYRot() - MC.player.getYRot())) < 1;
    }
    static String eyes() { return "camera at " + MC.gameRenderer.getMainCamera().getPosition() + ", eyes at " + MC.player.getEyePosition() + ", screen " + MC.screen; }

    /** Whether all of the land in sight stood there when the picture was gone. */
    void whole(String way) {
        LandTrace.write("land-" + way.replace(' ', '-') + ".csv");
        Scene.fact(way + ": nothing fades in any more once the picture is gone", unfinished.size() == COUNTED.length && control != null && (unfinished.get(1).startsWith("0 ") || unfinished.get(1).equals(NO_SODIUM)), unfinished + "; while it came: " + control);
    }

    private static final String NO_SODIUM = "no Sodium";

    /**
     * By Sodium's own lists, and by the clock that Chunks Fade In keeps for each piece (`getFadeCoeff`, just under 1 at the end), if it is there.
     * Sodium also marks the neighbours of what it sees, before it asks whether they are in the picture: those it never builds.
     */
    private static String unfinished() {
        if (!net.neoforged.fml.ModList.get().isLoaded("sodium")) return NO_SODIUM;
        try {
            Object all = Class.forName("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer").getMethod("instance").invoke(null);
            Object manager = field(all, "renderSectionManager");
            int frame = (int) field(manager, "frame"), seen = 0, unbuilt = 0, fading = 0, lowest = 999, highest = -999;
            Method fade = null, visible = null, built = null, flags = null, x = null, y = null, z = null;
            net.minecraft.client.renderer.culling.Frustum picture = MC.levelRenderer.getFrustum();
            for (Object o : ((java.util.Map<?, ?>) field(manager, "sectionByPosition")).values()) {
                if (visible == null) {
                    visible = o.getClass().getMethod("getLastVisibleFrame");
                    built = o.getClass().getMethod("isBuilt");
                    flags = o.getClass().getMethod("getFlags");
                    x = o.getClass().getMethod("getOriginX");
                    y = o.getClass().getMethod("getOriginY");
                    z = o.getClass().getMethod("getOriginZ");
                    for (Method m : o.getClass().getMethods()) if (m.getName().equals("getFadeCoeff")) fade = m;
                }
                if ((int) visible.invoke(o) < frame - 1) continue;
                int a = (int) x.invoke(o), b = (int) y.invoke(o), c = (int) z.invoke(o);
                if (!picture.isVisible(new net.minecraft.world.phys.AABB(a, b, c, a + 16, b + 16, c + 16))) continue;
                seen++;
                boolean raw = !(boolean) built.invoke(o), fades = !raw && ((int) flags.invoke(o) & 1) != 0 && fade != null && (float) fade.invoke(o) < 0.99F;
                if (raw) unbuilt++;
                if (fades) fading++;
                if (!raw && !fades) continue;
                LandTrace.late(o, raw, fades ? (float) fade.invoke(o) : 0);
                lowest = Math.min(lowest, b);
                highest = Math.max(highest, b);
            }
            return unbuilt + fading + " of " + seen + " in sight (" + unbuilt + " not built, " + fading + (fade == null ? " without that mod" : " fading") + (unbuilt + fading == 0 ? ")" : ", y " + lowest + " to " + highest + ")");
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private static Object field(Object of, String name) throws ReflectiveOperationException {
        Field f = of.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(of);
    }

    private static int missing(int n) {
        int x = MC.player.chunkPosition().x, z = MC.player.chunkPosition().z, m = 0;
        for (int i = -n; i < n; i++) for (int k = -n; k < n; k++) if (!MC.level.getChunkSource().hasChunk(x + i, z + k)) m++;
        return m;
    }

    /** What stands over the place of the hotbar. */
    static String words() {
        try {
            Field f = net.minecraft.client.gui.Gui.class.getDeclaredField("overlayMessageString");
            f.setAccessible(true);
            return f.get(MC.gui) instanceof net.minecraft.network.chat.Component c ? c.getString() : "";
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    static void hold(int key, boolean down) { MC.keyboardHandler.keyPress(MC.getWindow().getWindow(), key, 0, down ? 1 : 0, 0); }
    static String round(double d) { return String.format(java.util.Locale.ROOT, "%.1f", d); }

    /** The same moment once more: the player stands in the hall, and the picture that they saw last lies over it. */
    private void begin(boolean brief) {
        try {
            Field shown = Class.forName(WICKET + "Arrival").getDeclaredField("shown");
            shown.setAccessible(true);
            shown.set(null, brief);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
        try {
            Class<?> waking = Class.forName(WICKET + "WakingScreen");
            call("Arrival", "begin", new Class<?>[] {waking}, s.picture());
        } catch (ClassNotFoundException x) { throw new IllegalStateException(x); }
    }

    static Object get(Screen o, String name) {
        try {
            Field f = o.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    static void call(String c, String name, Class<?>[] kinds, Object... with) {
        try {
            Method m = Class.forName(WICKET + c).getDeclaredMethod(name, kinds);
            m.setAccessible(true);
            m.invoke(null, with);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    /** In the test's own game folder. */
    static void delete(Path folder) throws IOException {
        try (var all = Files.walk(folder)) {
            for (Path p : all.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
