package maillook;

import dev.acemagex.stint.link.LinkBoardEntity;
import dev.acemagex.stint.link.LinkBoards;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * Sheets of mail as a player meets them: a board put down flat, upright and on the floor, rings laid on it, rows linked by dragging slowly
 * and at a flick, a sheet lifted half done, laid elsewhere, left behind with the world and finished. Then what thirty of them take of a frame.
 * Where the links lie is worked out here, not asked of Stint, so that what is aimed at and what is drawn can't be wrong together.
 */
final class Scene {

    private static final int FLOOR = -60, LINKS = 253, HALF = 126, USE = GLFW.GLFW_MOUSE_BUTTON_RIGHT;
    private static final double RING = 0.8 / 12;
    private static final String RINGS = "faetouched:armour_loose_rings", SHEET = "faetouched:armour_mail_sheet", BOARD = "faetouched:armour_ring_board";
    private static final BlockPos TABLE = new BlockPos(0, FLOOR + 1, 0), WALL = new BlockPos(4, FLOOR + 1, 0), GROUND = new BlockPos(-4, FLOOR, 0);

    private final Driver d;
    private final Minecraft mc = Minecraft.getInstance();

    Scene(final Driver d) {
        this.d = d;
    }

    void script() {
        final String only = System.getProperty("maillook.only", "");
        d.command("fill -9 -61 -8 9 -61 6 minecraft:smooth_quartz");
        if (!only.equals("time")) look();
        if (!only.equals("look")) time();
    }

    // ---- a sheet from empty to done --------------------------------------------------------------------------------------

    private void look() {
        d.command("loot give @s loot faetouched:armour_rings_kit");
        d.ticks(5);
        there("the kit gives two boards, eight sheets' rings and a sheet", () -> count(BOARD) == 2 && count(RINGS) == 8 && count(SHEET) == 1);
        d.command("setblock 0 -60 0 minecraft:stripped_oak_log");
        d.command("fill 4 -60 -1 4 -59 -1 minecraft:stripped_oak_log");

        stand(TABLE, 1.5);
        hand(BOARD);
        aim(new Vec3(0.5, FLOOR + 1, 0.5));
        click();
        there("a board lies on the block, its first row away from the player", () -> state(TABLE).contains("facing=south") && state(TABLE).contains("upright=false"));
        stand(WALL, 1.5);
        hand(BOARD);
        aim(new Vec3(4.5, FLOOR + 1.5, 0));
        click();
        there("another hangs on the side of one", () -> state(WALL).contains("facing=south") && state(WALL).contains("upright=true"));
        stand(GROUND, 1.5);
        hand(BOARD);
        aim(new Vec3(-3.5, FLOOR, 0.5));
        click();
        there("a third lies on the floor", () -> state(GROUND).contains("facing=south"));

        stand(TABLE, 1.2);
        hand(RINGS);
        aim(on(TABLE, false, 6, 6));
        click();
        there("a use lays the rings on it", () -> board(TABLE).held().is(item(RINGS)) && board(TABLE).done() == 0);
        d.ticks(5);
        shoot("1-empty");

        press(TABLE, false, 0, 1);
        along(TABLE, false, 0, 6, 1, 700);
        shoot("2-first-row-half-way");
        along(TABLE, false, 6, 12.4, 1, 500);
        release();
        linked("a slow drag links a row", TABLE, 23);
        row(TABLE, false, 1, 50);
        linked("so does a flick of a twentieth of a second", TABLE, 46);
        press(TABLE, false, 12.4, 2);
        along(TABLE, false, 12.4, -0.4, 2, 300);
        release();
        linked("the same line back links nothing more", TABLE, 46);
        press(TABLE, false, 0, 9);
        along(TABLE, false, -0.4, 12.4, 9, 300);
        release();
        linked("nor does a drag far from the path", TABLE, 46);
        aim(on(TABLE, false, -0.4, 3));
        along(TABLE, false, -0.4, 12.4, 3, 300);
        linked("nor a look with no button held", TABLE, 46);
        press(TABLE, false, -0.4, 3);
        along(TABLE, false, -0.4, 4, 3, 200);
        away(200);
        release();
        there("leaving the path half way keeps what was linked", () -> board(TABLE).done() > 46 && board(TABLE).done() < 60);
        row(TABLE, false, 2, 250);
        linked("and the row is taken up where it was left", TABLE, 69);
        row(TABLE, false, 3, 250);
        row(TABLE, false, 4, 250);
        press(TABLE, false, 12.4, 6);
        along(TABLE, false, 12.4, 6.3, 6, 300);
        release();
        there("the half is linked: " + HALF + " or one beside it", () -> Math.abs(board(TABLE).done() - HALF) <= 1);
        d.ticks(6);
        shoot("3-half");

        final int[] kept = {0};
        d.server(() -> kept[0] = board(TABLE).done());
        d.server(() -> Driver.player().getInventory().clearContent());
        d.client(() -> mc.options.keyShift.setDown(true));
        d.ticks(10);
        aim(on(TABLE, false, 6, 8));   // a sneaking player's eye is lower
        click();
        d.client(() -> mc.options.keyShift.setDown(false));
        d.ticks(6);
        there("sneaking with an empty hand lifts it, its links with it", () -> Driver.player().getMainHandItem().is(item(RINGS)) && LinkBoards.links(Driver.player().getMainHandItem()).done() == kept[0]
                && board(TABLE).held().isEmpty());
        stand(WALL, 1.5);
        aim(on(WALL, true, 6, 6));
        click();
        there("laid on the upright board it is as far as it was", () -> board(WALL).done() == kept[0]);
        d.ticks(6);
        shoot("4-half-upright");
        again();
        there("the world left and opened again, it still is", () -> board(WALL).done() == kept[0]);
        d.client(() -> Driver.check("and is shown so", client(WALL) != null && client(WALL).done() == kept[0]));
        for (int gap = 5; gap < 11; gap++) row(WALL, true, gap, 250);
        there("with its last link it is a sheet of mail", () -> board(WALL).held().is(item(SHEET)));
        d.ticks(6);
        shoot("5-done-upright");

        // the floor, by turning alone, as a wrist does it
        stand(GROUND, 1.3);
        hand(RINGS);
        aim(on(GROUND, false, 6, 6));
        click();
        final long[] begun = {0};
        d.client(() -> begun[0] = System.currentTimeMillis());
        for (int gap = 0; gap < 11; gap++) turned(GROUND, gap, 350);
        there("eleven turns on the spot link a sheet on the floor", () -> board(GROUND).held().is(item(SHEET)));
        d.client(() -> Driver.check("in " + (System.currentTimeMillis() - begun[0]) / 1000 + " s, the driver's own pauses with them", true));
        d.ticks(6);
        shoot("6-done-on-the-floor");

        lay(TABLE, HALF);
        stand(TABLE, 1.2);
        aim(on(TABLE, false, 6, 6));
        d.client(() -> Driver.shaders(true));
        d.ticks(120);
        shoot("7-half-with-shaders");
        d.client(() -> Driver.shaders(false));
        d.ticks(20);
    }

    // ---- what they take of a frame ---------------------------------------------------------------------------------------

    private void time() {
        d.command("fill -9 -60 -8 9 -57 6 minecraft:air");
        for (int i = 0; i < 30; i++) d.command("setblock " + text(field(i)) + " " + BOARD + "[facing=south]");
        d.command("tp @s 0.5 -60 3.2 180 30");
        d.ticks(40);
        many(30);
        shoot("8-thirty");
        final int[] turns = {0, 1, 10, 30, 30, 10, 1, 0};
        measured("warm", 4);
        for (int round = 0; round < 3; round++) for (final int n : turns) {
            many(n);
            measured("standing " + n, 3);
        }
        // one is linked, thirty in sight, against the same turns of the head with no button held
        for (final boolean links : new boolean[] {false, true, true, false}) {
            many(30);
            lay(field(0), 0);
            aim(on(field(0), false, 0, 1));
            d.ticks(5);
            d.client(() -> d.time(links ? "linking one of 30" : "looking alike at 30"));
            for (int gap = 0; gap < 11; gap++) {
                final double from = gap % 2 == 0 ? -0.4 : 12.4, to = 12 - from;
                aim(on(field(0), false, from, gap + 1));
                if (links) d.client(() -> Driver.button(USE, true));
                d.ticks(2);
                along(field(0), false, from, to, gap + 1, 250);
                if (links) d.client(() -> Driver.button(USE, false));
                d.ticks(2);
            }
            d.client(d::timed);
            d.ticks(5);
            there(links ? "it was linked meanwhile" : "nothing was linked meanwhile", () -> board(field(0)).held().is(item(links ? SHEET : RINGS)));
        }
        d.command("tp @s 0.5 -60 3.2 180 30");
        d.client(() -> Driver.shaders(true));
        d.ticks(160);
        measured("warm with shaders", 3);
        for (int round = 0; round < 2; round++) for (final int n : new int[] {0, 30, 30, 0}) {
            many(n);
            measured("shaders " + n, 3);
        }
        d.client(() -> Driver.shaders(false));
    }

    private static BlockPos field(final int i) {
        return new BlockPos(i % 6 == 0 ? 0 : i % 2 == 0 ? i % 6 / 2 : -(i % 6 + 1) / 2, FLOOR, -(i / 6));
    }

    /** So many half done, the nearest first, the rest of the boards bare: seen on the client before anything is timed. */
    private void many(final int n) {
        for (int i = 0; i < 30; i++) lay(field(i), i < n ? HALF : -1);
        d.ticks(15);
        d.client(() -> {
            int seen = 0;
            for (int i = 0; i < 30; i++) if (client(field(i)) != null && client(field(i)).unfinished() && client(field(i)).done() == HALF) seen++;
            if (seen != n) Driver.check(n + " sheets are there to be timed, not " + seen, false);
        });
    }

    private void measured(final String name, final int seconds) {
        d.client(() -> d.time(name));
        d.ticks(20 * seconds);
        d.client(d::timed);
    }

    // ---- hands and eyes -------------------------------------------------------------------------------------------------

    /** One place on a sheet in the world: x and y in rings from its upper left, on the plane of the lit path. */
    private static Vec3 on(final BlockPos at, final boolean upright, final double x, final double y) {
        final double over = 2 / 16.0 + 0.03, along = at.getX() + 0.5 + (x - 6) * RING;
        return upright ? new Vec3(along, at.getY() + 0.5 - (y - 6) * RING, at.getZ() + over) : new Vec3(along, at.getY() + over, at.getZ() + 0.5 + (y - 6) * RING);
    }

    private void row(final BlockPos at, final boolean upright, final int gap, final int millis) {
        final double from = gap % 2 == 0 ? -0.4 : 12.4;
        press(at, upright, from, gap + 1);
        along(at, upright, from, 12 - from, gap + 1, millis);
        release();
    }

    private void press(final BlockPos at, final boolean upright, final double x, final double y) {
        aim(on(at, upright, x, y));
        d.client(() -> Driver.button(USE, true));
        d.ticks(2);
    }

    private void release() {
        d.client(() -> Driver.button(USE, false));
        d.ticks(4);
    }

    /** The look goes along a row in a straight line, moved each frame. */
    private void along(final BlockPos at, final boolean upright, final double from, final double to, final double y, final int millis) {
        d.frames(millis, t -> look(on(at, upright, from + (to - from) * t, y)));
    }

    /** The look goes over a row by turning alone, never up or down: a bow, not a line. */
    private void turned(final BlockPos at, final int gap, final int millis) {
        final double from = gap % 2 == 0 ? -0.6 : 12.6;
        final float[] a = new float[2], b = new float[2], m = new float[2];
        d.client(() -> {
            angles(on(at, false, from, gap + 1), a);
            angles(on(at, false, 12 - from, gap + 1), b);
            angles(on(at, false, 6, gap + 1), m);
            // the short way round, over the south's seam too
            b[0] = a[0] + net.minecraft.util.Mth.wrapDegrees(b[0] - a[0]);
            turn(a[0], (a[1] + m[1]) / 2);
        });
        d.ticks(2);
        d.client(() -> Driver.button(USE, true));
        d.ticks(2);
        d.frames(millis, t -> turn((float) (a[0] + (b[0] - a[0]) * t), (a[1] + m[1]) / 2));
        release();
    }

    private void away(final int millis) {
        final float[] from = {0};
        d.client(() -> from[0] = mc.player.getXRot());
        d.frames(millis, t -> turn(mc.player.getYRot(), (float) (from[0] - 40 * t)));
    }

    private void angles(final Vec3 at, final float[] out) {
        final Vec3 way = at.subtract(mc.player.getEyePosition());
        out[0] = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        out[1] = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
    }

    private void look(final Vec3 at) {
        final float[] a = new float[2];
        angles(at, a);
        turn(a[0], a[1]);
    }

    private void turn(final float yaw, final float pitch) {
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yRotO = yaw;
        mc.player.xRotO = pitch;
    }

    private void aim(final Vec3 at) {
        d.client(() -> look(at));
        d.ticks(2);
    }

    private void click() {
        d.client(() -> Driver.button(USE, true));
        d.ticks(2);
        d.client(() -> Driver.button(USE, false));
        d.ticks(6);
    }

    private void stand(final BlockPos at, final double far) {
        d.command(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f 180 20", at.getX() + 0.5, (double) FLOOR, at.getZ() + 0.5 + far));
        d.ticks(8);
    }

    private void hand(final String item) {
        d.client(() -> mc.player.getInventory().selected = 0);
        d.command("item replace entity @s hotbar.0 with " + item);
        d.ticks(4);
    }

    // ---- what is there --------------------------------------------------------------------------------------------------

    /** The server's board with so many links on it, or bare for -1. */
    private void lay(final BlockPos at, final int links) {
        d.command("data modify block " + text(at) + " held set value " + (links < 0 ? "{}" : "{id:\"" + RINGS + "\",count:1" + (links == 0 ? "" : ",components:{\"stint:links\":{done:" + links + ",total:" + LINKS + "}}") + "}"));
    }

    private static String text(final BlockPos at) {
        return at.getX() + " " + at.getY() + " " + at.getZ();
    }

    private static Item item(final String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static int count(final String id) {
        return Driver.player().getInventory().countItem(item(id));
    }

    private static String state(final BlockPos at) {
        return Driver.player().serverLevel().getBlockState(at).toString();
    }

    private static LinkBoardEntity board(final BlockPos at) {
        return (LinkBoardEntity) Driver.player().serverLevel().getBlockEntity(at);
    }

    private LinkBoardEntity client(final BlockPos at) {
        return mc.level.getBlockEntity(at) instanceof LinkBoardEntity b ? b : null;
    }

    /** On the server, and shown so on this client. */
    private void linked(final String what, final BlockPos at, final int links) {
        final int[] seen = {0};
        d.server(() -> seen[0] = board(at).done());
        d.client(() -> Driver.check(what + ": " + seen[0] + " links, " + client(at).done() + " on the client", seen[0] == links && client(at).done() == links));
    }

    private void there(final String what, final BooleanSupplier holds) {
        d.server(() -> Driver.check(what, holds.getAsBoolean()));
    }

    private void shoot(final String name) {
        d.client(() -> Driver.shot(name));
        d.ticks(2);
    }

    /** The world is left and opened again. */
    private void again() {
        d.client(() -> {
            mc.level.disconnect();
            mc.disconnect();
            mc.setScreen(new TitleScreen());
        });
        d.until(() -> Driver.server() == null);
        d.ticks(20);
        d.client(() -> mc.createWorldOpenFlows().openWorld("mail", () -> Driver.check("the world opens again", false)));
        d.inWorld();
    }

    /** A line of figures: what one phase's frames took, in milliseconds. */
    static String figures(final String name, final long[] nanos, final int n) {
        final double[] ms = new double[n];
        double sum = 0;
        for (int i = 0; i < n; i++) sum += ms[i] = nanos[i] / 1e6;
        Arrays.sort(ms);
        return n == 0 ? "FRAMES " + name + ": none" : String.format(Locale.ROOT, "FRAMES %-22s %5d frames, mean %.3f, middle %.3f, slowest hundredth from %.3f, slowest %.2f ms", name, n, sum / n, ms[n / 2], ms[n * 99 / 100], ms[n - 1]);
    }
}
