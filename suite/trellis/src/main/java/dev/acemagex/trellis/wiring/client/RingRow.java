package dev.acemagex.trellis.wiring.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.world.GardeningTool;
import dev.acemagex.trellis.core.world.SeedItem;
import dev.acemagex.trellis.wiring.RingStage;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * The rings of choices in a real client, with the test switch on: a scripted player clicks through the game's own mouse
 * handler, looks at choices and walks past tiles, in a garden of its own high in the air. Each case is judged by what the
 * garden's rules say was planted; the pictures ({@code screenshots/trellis-ring-*.png}) are for somebody to look at.
 * {@code /trellisc ring} starts it in a single player's world. {@code -Dtrellis.client=ring} does all of it, its window
 * hidden: a flat world, the row, and the game closed ({@code :trellis:runRing}). The log says {@code [trellis-test] client-ring ok} or {@code FAIL}, a line for each case before it.
 */
public final class RingRow {

    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ALONE = "ring".equals(System.getProperty("trellis.client"));
    /** Helve's ring as a player sees it: blocks from the eye to its middle, and from there to a choice around it. */
    private static final double REACH = 1.5;
    private static final double RADIUS = 0.45;
    private static final int RIGHT_BUTTON = 1;
    /** Ticks a finger is down for a click. */
    private static final int CLICK = 2;
    /** Ticks between two clicks after which the ring has surely come: a click before it does is one on the ground, wherever that lies by then. */
    private static final int SOONEST = 4;
    /** Ticks the game may take to its title, and as many again until a player stands in the new world. */
    private static final int LOADING = 20 * 180;
    /** The tile every case works, in the board's first row behind its edge. Those beside it are as empty and as tilled, so a click that misses plants there and is seen. */
    private static final Tile MID = new Tile(7, 1);
    private static final List<Tile> ROW = IntStream.rangeClosed(3, 11).mapToObj(x -> new Tile(x, MID.z())).toList();

    /** Whether the garden's row by the crosshair would be drawn now. */
    private static BooleanSupplier barShown;
    private static RingRow running;
    private static boolean made;
    private static int loading;
    private static int settled;
    private static boolean over;

    private record Step(String what, int timeout, BooleanSupplier until, Runnable then) {
    }

    /** How a player goes past: the keys that are down, and where they start from the tile so as to come by it. */
    private record Gait(String name, boolean forward, boolean sneak, boolean sprint, double fromX, double fromZ) {
    }

    private final Minecraft mc = Minecraft.getInstance();
    private final Options keys = mc.options;
    private final boolean pausedOnLostFocus = keys.pauseOnLostFocus;
    private final Deque<Step> steps = new ArrayDeque<>();
    private final List<String> failed = new ArrayList<>();
    private final BlockPos corner;
    private int waited;
    private int cases;
    /** Done every tick, before the game looks where the crosshair lies: the walk, and an eye that follows. */
    private Runnable each = () -> { };
    /** The view as the ring opened. */
    private Vec3 opened = Vec3.ZERO;
    /** Whether the ring had come by the second of two quick clicks: before it does, that click is one on the ground. */
    private boolean came;

    private RingRow() {
        final BlockPos here = mc.player.blockPosition();
        corner = new BlockPos(here.getX(), Math.min(here.getY() + 80, mc.level.getMaxBuildHeight() - 20), here.getZ());
    }

    /** @param bar whether the garden's row by the crosshair would be drawn now */
    public static void register(final BooleanSupplier bar) {
        barShown = bar;
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("trellisc").then(Commands.literal("ring").executes(c -> {
            begin();
            return 1;
        }))));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Pre.class, e -> tickAll());
    }

    private static void begin() {
        final Minecraft mc = Minecraft.getInstance();
        if (running != null || mc.player == null) return;
        if (mc.getSingleplayerServer() == null) {
            LOG.info("[trellis-test] client-ring FAIL: it needs a single player's world");
            return;
        }
        running = new RingRow();
        running.script();
    }

    private static void tickAll() {
        if (running != null) {
            if (running.tick()) running = null;
        } else if (ALONE) {
            alone();
        }
    }

    /** The whole run by itself: a flat world, the row once the player stands in it, then the game closed. */
    private static void alone() {
        final Minecraft mc = Minecraft.getInstance();
        if (over) return;
        if (++loading > LOADING) {
            over = true;
            LOG.info("[trellis-test] client-ring FAIL: {} after {} ticks, the screen is {}", made ? "no player stood in the new world" : "no title", LOADING, mc.screen);
            mc.stop();
        } else if (!made) {
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
            made = true;
            loading = 0;
            mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
            mc.options.pauseOnLostFocus = false;
            mc.tell(RingRow::world);   // not from inside a tick: making a world runs the game's own loop
        } else if (mc.player != null && mc.screen == null && ++settled == 100) {
            begin();
        }
    }

    private static void world() {
        final Minecraft mc = Minecraft.getInstance();
        final String name = "trellis-ring-" + System.currentTimeMillis();
        mc.createWorldOpenFlows().createFreshLevel(name, new LevelSettings(name, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
    }

    // ---- the script -------------------------------------------------------------------------------------------------

    private void script() {
        keys.pauseOnLostFocus = false;
        then(1, () -> server(p -> {
            RingStage.lay(p, corner);
            return null;
        }));
        then(40, () -> {
            final String why = server(p -> RingStage.begin(p, corner));
            if (!why.isEmpty()) throw new IllegalStateException("no garden began: " + why);
        });
        then(10, () -> hold(InteractionHand.MAIN_HAND, Mode.MATTOCK));
        nothing();
        pictures();
        bar();
        seeds();
        for (int k = 0; k < 4; k++) pick(k);
        for (final double away : new double[] {0.9, 1.5, 2.5, 3.4}) {
            again("two quick clicks, " + away + " from the tile", 5, () -> stand(MID, 0, -away), () -> look(tile(MID)));
        }
        for (final Gait g : List.of(new Gait("sneaking", false, true, false, -0.9, -1.8), new Gait("walking", false, false, false, -2.4, -2.0), new Gait("sprinting", true, false, true, -2.6, -4.4))) {
            for (final boolean follows : new boolean[] {false, true}) {
                for (final int apart : new int[] {SOONEST, 5, 7}) past(g, follows, apart);
            }
        }
        modes();
        wheel();
        otherHand();
        then(10, () -> { });
    }

    /** By day, looking at a choice, through a wall and picked there, at night, what mana buys, and what can't be bought. */
    private void pictures() {
        final boolean[] wall = {false};
        ready(50);
        open(() -> stand(MID, 0, -3.4));
        then(8, () -> picture("day"));
        then(1, () -> lookAt(1));
        then(4, () -> picture("day-looked"));
        then(1, () -> server(p -> {
            RingStage.wall(p, corner, MID.x(), wall[0] = true);
            return null;
        }));
        then(8, () -> picture("wall"));
        click();
        then(8, () -> {
            judge("a choice is picked through a wall", server(p -> RingStage.grown(p, corner, ROW)).stream().filter(s -> !s.equals("-")).count() == 1, this::found);
            server(p -> {
                RingStage.wall(p, corner, MID.x(), false);
                RingStage.time(p, 18000);
                return null;
            });
        });
        ready(50);
        open(() -> stand(MID, 0, -3.4));
        then(20, () -> picture("night"));
        click();
        then(10, () -> server(p -> {
            RingStage.time(p, 6000);
            return null;
        }));
        for (final int mana : new int[] {50, 0}) {
            ready(mana);
            then(1, () -> mouse(true));
            when("the ring of what mana buys", () -> ring().equals("purchases"), () -> { });
            then(8, () -> picture(mana == 0 ? "purchases-grey" : "purchases"));
            then(1, () -> mouse(false));
            then(6, () -> judge("letting go in the empty middle closes the purchases", ring().isEmpty() && grew().isEmpty(), this::found));
        }
    }

    /** The garden's row by the crosshair makes way for a ring, and is back after it. */
    private void bar() {
        final boolean[] shown = new boolean[2];
        ready(50);
        then(1, () -> shown[0] = barShown.getAsBoolean());
        open(() -> stand(MID, 0, -2.2));
        then(8, () -> shown[1] = barShown.getAsBoolean());
        click();
        then(8, () -> {
            final boolean after = barShown.getAsBoolean();
            judge("the garden's row is away while a ring is open", shown[0] && !shown[1] && after, () -> "drawn before, during and after the ring: " + shown[0] + ", " + shown[1] + ", " + after);
        });
    }

    /** As the game would draw them: a model of its own for each, and a colour. */
    private void seeds() {
        then(1, () -> {
            final List<ItemStack> seeds = server(p -> RingStage.choices(p, corner)).species().stream().map(s -> SeedItem.of(s, 1)).toList();
            final long shapes = seeds.stream().map(s -> mc.getItemRenderer().getModel(s, mc.level, mc.player, 0)).distinct().count();
            final long colours = seeds.stream().map(s -> mc.getItemColors().getColor(s, 0)).distinct().count();
            judge("the four seeds look different", seeds.size() == 4 && shapes == 4 && colours == 4, () -> seeds.size() + " seeds, " + shapes + " shapes, " + colours + " colours");
        });
    }

    /** A choice looked at and clicked is the one planted, and the click does nothing to the ground behind it. */
    private void pick(final int k) {
        final RingStage.Choices[] offered = new RingStage.Choices[1];
        final int[] tilled = new int[1];
        ready(50);
        then(1, () -> offered[0] = server(p -> RingStage.choices(p, corner)));
        open(() -> stand(MID, 0, -2.2));
        then(12, () -> {
            tilled[0] = server(p -> RingStage.tilled(p, corner));
            lookAt(k, offered[0]);
        });
        then(3, () -> { });
        click();
        then(8, () -> {
            final String wanted = offered[0].species().get(k);
            judge("choice " + k + " picked by a click", grew().equals(List.of(MID + " " + wanted)) && ring().isEmpty() && server(p -> RingStage.tilled(p, corner)) == tilled[0], () -> "wanted " + wanted + "; " + found());
        });
    }

    /** Two clicks that many ticks apart plant the kind planted last, on that tile and nowhere else. */
    private void again(final String name, final int apart, final Runnable before, final Runnable aim) {
        ready(50);
        then(1, before);
        then(2, aim);
        twice(name, apart, 1);
    }

    /** The first seed of all: nothing lies in the middle yet, and the second click is made before the ring can be seen. */
    private void nothing() {
        ready(50);
        click();
        then(SOONEST - CLICK, this::second);
        then(CLICK, () -> mouse(false));
        then(10, () -> judge("two quick clicks with nothing in the middle leave the ring open", came && ring().equals("seeds") && grew().isEmpty(), this::foundAfterTwo));
    }

    private void past(final Gait g, final boolean follows, final int apart) {
        ready(50);
        then(1, () -> {
            stand(MID, g.fromX(), g.fromZ());
            look(tile(MID));
        });
        then(2, () -> each = () -> {
            keys.keyLeft.setDown(true);
            keys.keyUp.setDown(g.forward());
            keys.keyShift.setDown(g.sneak());
            keys.keySprint.setDown(g.sprint());
            look(tile(MID));
        });
        // up to its pace, the eye on the tile until the first click
        then(10, () -> {
            final Runnable walk = each;
            final float yaw = mc.player.getYRot();
            final float pitch = mc.player.getXRot();
            if (!follows) {
                each = () -> {
                    walk.run();
                    turn(yaw, pitch);
                };
            }
        });
        twice(g.name() + (follows ? ", the eye on the tile" : ", the eye still") + ", " + apart + " ticks apart", apart, 0);
    }

    private void twice(final String name, final int apart, final int wait) {
        final String[] last = new String[1];
        then(wait, () -> {
            last[0] = server(RingStage::last);
            mouse(true);
        });
        then(CLICK, () -> mouse(false));
        then(apart - CLICK, this::second);
        then(CLICK, () -> mouse(false));
        then(10, () -> {
            still();
            judge(name, grew().equals(List.of(MID + " " + last[0])) && ring().isEmpty(), () -> "wanted " + last[0] + "; " + foundAfterTwo());
        });
    }

    private void second() {
        came = RingPress.ringOpen();
        mouse(true);
    }

    /** As above: heard each time, the mode would move on by four. */
    private void modes() {
        ready(50);
        then(1, () -> each = () -> {
            keys.keyShift.setDown(true);
            turn(0, -80);
        });
        then(5, () -> mouse(true));
        then(14, () -> mouse(false));
        then(8, () -> {
            still();
            final Mode now = GardeningTool.mode(mc.player.getMainHandItem());
            judge("sneaking in the air, held down, changes the mode once", now == Mode.values()[Mode.MATTOCK.ordinal() + 1], () -> "the mode is " + now);
        });
    }

    /** Sneaking, the wheel changes the mode and not the slot in hand; standing, the slot and not the mode. */
    private void wheel() {
        final Mode[] was = new Mode[1];
        final int[] slot = new int[1];
        ready(50);
        then(1, () -> {
            was[0] = GardeningTool.mode(mc.player.getMainHandItem());
            slot[0] = mc.player.getInventory().selected;
            each = () -> keys.keyShift.setDown(true);
        });
        then(5, () -> scroll(-1));
        then(1, () -> scroll(-1));
        then(1, () -> scroll(1));
        then(8, () -> {
            picture("mode");
            final Mode now = GardeningTool.mode(mc.player.getMainHandItem());
            judge("sneaking, the wheel goes two modes on and one back", now == was[0].turned(1) && mc.player.getInventory().selected == slot[0], () -> "from " + was[0] + " it came to " + now + ", the slot from " + slot[0] + " to " + mc.player.getInventory().selected);
            still();
        });
        then(5, () -> scroll(-1));
        then(2, () -> {
            final int now = mc.player.getInventory().selected;
            judge("standing, the wheel changes the slot", now == (slot[0] + 1) % 9, () -> "from slot " + slot[0] + " it came to " + now);
            scroll(1);
        });
        then(5, () -> { });
    }

    /** Held for 14 ticks the game clicks four times: a scythe that heard them all would cut what the first one planted. */
    private void otherHand() {
        ready(50);
        then(1, () -> hold(InteractionHand.OFF_HAND, Mode.SCYTHE));
        then(5, () -> {
            stand(MID, 0, -2.2);
            look(tile(MID));
        });
        then(2, () -> mouse(true));
        then(14, () -> mouse(false));
        then(8, () -> judge("the tool in the other hand, held down, plants once", grew().size() == 1 && ring().isEmpty(), this::found));
    }

    // ---- its parts --------------------------------------------------------------------------------------------------

    /** So many ticks after the step before. */
    private void then(final int ticks, final Runnable what) {
        final int[] n = {0};
        steps.add(new Step("", ticks + 5, () -> n[0]++ >= ticks, what));
    }

    private void when(final String what, final BooleanSupplier until, final Runnable then) {
        steps.add(new Step(what, 60, until, then));
    }

    /** The row's tiles empty again, a ring of the case before closed. */
    private void ready(final double mana) {
        then(1, () -> {
            still();
            stand(MID, 0, -2.2);
            look(tile(MID));
            server(p -> {
                RingStage.ready(p, corner, ROW, mana);
                return null;
            });
        });
        when("no ring from the case before", () -> ring().isEmpty(), () -> { });
        then(6, () -> { });
    }

    private void open(final Runnable where) {
        then(1, () -> {
            where.run();
            look(tile(MID));
        });
        then(4, () -> opened = mc.player.getViewVector(1));
        click();
        when("the ring of seeds", () -> ring().equals("seeds"), () -> { });
    }

    private void click() {
        then(1, () -> mouse(true));
        then(CLICK, () -> mouse(false));
    }

    private void hold(final InteractionHand hand, final Mode mode) {
        server(p -> {
            RingStage.tool(p, hand, mode);
            return null;
        });
    }

    /** Feet so far from a tile's middle; the server hears of it as of any step. */
    private void stand(final Tile t, final double x, final double z) {
        final Vec3 at = tile(t);
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.moveTo(at.x + x, corner.getY() + 1, at.z + z);
        server(p -> {
            p.teleportTo(at.x + x, corner.getY() + 1, at.z + z);
            return null;
        });
    }

    private void still() {
        each = () -> { };
        keys.keyLeft.setDown(false);
        keys.keyUp.setDown(false);
        keys.keyShift.setDown(false);
        keys.keySprint.setDown(false);
    }

    private Vec3 tile(final Tile t) {
        return new Vec3(corner.getX() + t.x() + 0.5, corner.getY() + 1, corner.getZ() + t.z() + 0.5);
    }

    private void look(final Vec3 at) {
        final Vec3 to = at.subtract(mc.player.getEyePosition());
        turn((float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
    }

    private void turn(final float yaw, final float pitch) {
        final LocalPlayer p = mc.player;
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.yRotO = yaw;
        p.xRotO = pitch;
        p.setYHeadRot(yaw);
    }

    private void lookAt(final int k) {
        lookAt(k, server(p -> RingStage.choices(p, corner)));
    }

    /** At the choice's place on the ring: clockwise from the top, one of them perhaps in the middle. */
    private void lookAt(final int k, final RingStage.Choices c) {
        if (k == c.middle()) return;
        final int around = c.species().size() - (c.middle() < 0 ? 0 : 1);
        final double a = 2 * Math.PI * (c.middle() >= 0 && k > c.middle() ? k - 1 : k) / around;
        final Vec3 right = new Vec3(-opened.z, 0, opened.x).normalize();
        final Vec3 up = right.cross(opened);
        look(mc.player.getEyePosition().add(opened.scale(REACH)).add(right.scale(RADIUS * Math.sin(a))).add(up.scale(RADIUS * Math.cos(a))));
    }

    /** The right button as the window hears it: the key mapping alone would pass by what listens for the mouse. */
    private void mouse(final boolean down) {
        window("onPress", new Class<?>[] {long.class, int.class, int.class, int.class}, mc.getWindow().getWindow(), RIGHT_BUTTON, down ? 1 : 0, 0);
    }

    /** One notch of the wheel; below nought is towards the hand. */
    private void scroll(final int notches) {
        window("onScroll", new Class<?>[] {long.class, double.class, double.class}, mc.getWindow().getWindow(), 0.0, (double) notches);
    }

    private void window(final String heard, final Class<?>[] takes, final Object... said) {
        try {
            final Method m = MouseHandler.class.getDeclaredMethod(heard, takes);
            m.setAccessible(true);
            m.invoke(mc.mouseHandler, said);
        } catch (final NoSuchMethodException | IllegalAccessException | InvocationTargetException ex) {
            throw new IllegalStateException("the mouse can't be worked: " + heard, ex);
        }
    }

    private void picture(final String name) {
        Screenshot.grab(mc.gameDirectory, "trellis-ring-" + name + ".png", mc.getMainRenderTarget(), said -> LOG.info("[trellis-test] client-ring picture {}", name));
    }

    private <T> T server(final Function<ServerPlayer, T> ask) {
        final var server = mc.getSingleplayerServer();
        return server.submit(() -> ask.apply(server.getPlayerList().getPlayer(mc.player.getUUID()))).join();
    }

    private String ring() {
        return server(RingStage::ring);
    }

    /** What stands on the row's tiles, each with its species. */
    private List<String> grew() {
        final List<String> species = server(p -> RingStage.grown(p, corner, ROW));
        final List<String> out = new ArrayList<>();
        for (int i = 0; i < ROW.size(); i++) if (!species.get(i).equals("-")) out.add(ROW.get(i) + " " + species.get(i));
        return out;
    }

    private String found() {
        return "found " + grew() + ", the ring open: \"" + ring() + "\"";
    }

    private String foundAfterTwo() {
        return found() + (came ? "" : ", and the ring had not come by the second click");
    }

    private void judge(final String name, final boolean right, final Supplier<String> why) {
        cases++;
        if (!right) failed.add(name);
        LOG.info("[trellis-test] client-ring case {}: {}", name, right ? "right" : "WRONG, " + why.get());
    }

    // ---- running it -------------------------------------------------------------------------------------------------

    /** True when it is over. */
    private boolean tick() {
        if (mc.player == null || mc.getSingleplayerServer() == null) return end("the world is gone");
        try {
            each.run();
            while (!steps.isEmpty()) {
                final Step s = steps.peek();
                if (!s.until().getAsBoolean()) {
                    if (++waited > s.timeout()) return end("waited " + s.timeout() + " ticks for " + s.what());
                    return false;
                }
                steps.poll();
                waited = 0;
                s.then().run();
            }
            return end("");
        } catch (final RuntimeException ex) {
            LOG.error("Trellis: the client's row threw", ex);
            return end("threw " + ex);
        }
    }

    private boolean end(final String why) {
        still();
        keys.pauseOnLostFocus = pausedOnLostFocus;
        if (why.isEmpty() && failed.isEmpty()) LOG.info("[trellis-test] client-ring ok: {} cases", cases);
        else LOG.info("[trellis-test] client-ring FAIL: {}{} of {} cases wrong: {}", why.isEmpty() ? "" : why + "; ", failed.size(), cases, failed);
        over = true;
        if (ALONE) mc.stop();
        return true;
    }
}
