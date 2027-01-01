package tablelook;

import dev.acemagex.stint.Stint;
import dev.acemagex.stint.table.Finished;
import dev.acemagex.stint.table.TracingTableEntity;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * A staff at the tracing table as a player meets it: set on, its four sides traced with the button held, rolled over by a click on an arrow
 * and by keys, looked at closer from above, taken back. Where lines and arrows lie is worked out here from the staff's own measures, not
 * asked of Stint, so that what is aimed at and what is drawn can't be wrong together.
 */
final class Scene {

    private static final int FLOOR = -60, USE = GLFW.GLFW_MOUSE_BUTTON_RIGHT;
    private static final String STAFF = "faetouched:cantrip_staff";
    private static final BlockPos TABLE = new BlockPos(0, FLOOR, 0);
    /** The staff's middle: ten sixteenths of table, a hair of air, half of the head's thickness. It lies from west to east before a player in the south. */
    private static final Vec3 MIDDLE = new Vec3(0.5, FLOOR + 0.625 + 1 / 64.0 + 0.125, 0.5);
    /** Half of the shaft's thickness, and of the head's. */
    private static final double SHAFT = 0.0625, HEAD = 0.125;
    /** The line of data/faetouched/stint/sequence/staff/table_glyph.json. */
    private static final double[][] LINE = {{-0.04, -0.2}, {0.04, 0}, {-0.04, 0.2}};

    private final Driver d;
    private final Minecraft mc = Minecraft.getInstance();

    Scene(final Driver d) {
        this.d = d;
    }

    void script() {
        d.command("fill -9 -61 -8 9 -61 8 minecraft:smooth_quartz");
        d.command("fill -5 -60 -5 5 -57 -5 minecraft:spruce_planks");
        d.command("setblock 0 -60 0 stint:tracing_table");
        stand(1.25);
        aim(new Vec3(0.5, FLOOR + 0.625, 0.75));
        d.ticks(10);
        shoot("0-empty-table");
        hand(STAFF + "[cantrip:staff={frame:\"faetouched:f1\"}]");
        click();
        there("the staff used on the table lies there, its first side lit", () -> id(table().held()).equals(STAFF) && Driver.player().getMainHandItem().isEmpty() && table().side() == 1 && lit());
        aim(MIDDLE);
        d.ticks(10);
        shoot("1-set-on");
        d.command("tp @s 2.60 -60 3.40 148 20");
        d.ticks(10);
        aim(MIDDLE);
        d.ticks(10);
        shoot("1-from-afar");
        stand(1.25);
        aim(MIDDLE);
        d.ticks(6);

        press();
        along(0, 0.55, 900);
        shoot("2-half-way");
        release();
        there("half the line gives no glyph yet", () -> glyphs(table().held()) == 0 && lit());
        press(0.5);
        along(0.5, 1, 800);
        release();
        done(1, 1);
        d.ticks(4);
        shoot("3-first-side-done");

        aim(MIDDLE.add(0, 0, -HEAD - 0.17));
        d.ticks(3);
        shoot("4-arrow-aimed-at");
        d.client(() -> Driver.button(USE, true));
        d.ticks(3);
        shoot("5-turning");
        d.client(() -> Driver.button(USE, false));
        d.ticks(12);
        there("a click on the arrow brings its second side, which lights up by itself", () -> table().side() == 2 && lit());
        side(2);

        aim(MIDDLE);
        d.key(GLFW.GLFW_KEY_UP);
        d.ticks(12);
        there("an arrow key held for a moment is one turn", () -> table().side() == 3 && lit());
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(15);
        shoot("6-closer");
        above("the closer look is from straight above", true);
        press();
        along(0, 0.5, 900);
        shoot("7-closer-half-way");
        along(0.5, 1, 900);
        release();
        done(3, 3);
        aim(new Vec3(3, FLOOR + 2, -4));
        d.ticks(15);
        above("looking away ends it", false);
        aim(MIDDLE);
        d.ticks(6);
        above("and it does not come back by itself", false);
        d.key(GLFW.GLFW_KEY_UP);
        d.ticks(12);
        side(4);

        aim(MIDDLE);
        d.key(GLFW.GLFW_KEY_LEFT);
        d.ticks(14);
        shoot("8-all-done");
        there("it is not tipped onto its end, where nothing is traced", () -> table().side() == 4);
        d.client(() -> mc.options.keyShift.setDown(true));
        d.ticks(10);
        aim(MIDDLE);
        d.ticks(2);
        shoot("9-sneaking");
        click();
        d.client(() -> mc.options.keyShift.setDown(false));
        d.ticks(8);
        there("sneaking with an empty hand takes it back, a glyph on each face", () -> table().held().isEmpty() && id(Driver.player().getMainHandItem()).equals(STAFF) && glyphs(Driver.player().getMainHandItem()) == 4);

        hand(STAFF + "[cantrip:staff={frame:\"faetouched:f1\"}]");
        aim(new Vec3(0.5, FLOOR + 0.625, 0.75));
        click();
        press();
        along(0, 0.6, 900);
        release();
        d.client(() -> Driver.shaders(true));
        d.ticks(120);
        aim(MIDDLE);
        shoot("10-with-shaders");
        d.client(() -> Driver.shaders(false));
        d.ticks(20);
    }

    private void side(final int n) {
        press();
        along(0, 1, 1600);
        release();
        done(n, n);
    }

    private void done(final int side, final int glyphs) {
        there("side " + side + " followed with the button held is done: " + glyphs + " of its faces have a glyph, and the staff stays there",
                () -> id(table().held()).equals(STAFF) && glyphs(table().held()) == glyphs && sides().contains(side) && !lit());
    }

    // ---- hands and eyes -------------------------------------------------------------------------------------------------

    /** A place on the line, by its share of the whole. The staff's head is in the east, so the line's up is east and its right is south. */
    private static Vec3 on(final double share) {
        final double at = share * (LINE.length - 1);
        final int i = Math.min(LINE.length - 2, (int) at);
        final double t = at - i;
        return MIDDLE.add(LINE[i][1] + (LINE[i + 1][1] - LINE[i][1]) * t, SHAFT, LINE[i][0] + (LINE[i + 1][0] - LINE[i][0]) * t);
    }

    private void press() {
        press(0);
    }

    private void press(final double share) {
        aim(on(share));
        d.ticks(2);
        d.client(() -> Driver.button(USE, true));
        d.ticks(3);
    }

    private void release() {
        d.client(() -> Driver.button(USE, false));
        d.ticks(6);
    }

    private void along(final double from, final double to, final int millis) {
        d.frames(millis, t -> look(on(from + (to - from) * t)));
    }

    private void look(final Vec3 at) {
        final Vec3 way = at.subtract(mc.player.getEyePosition());
        final float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        final float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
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
        d.ticks(8);
    }

    private void stand(final double far) {
        d.command(String.format(Locale.ROOT, "tp @s 0.50 %.2f %.2f 180 20", (double) FLOOR, 0.5 + far));
        d.ticks(8);
    }

    private void hand(final String item) {
        d.client(() -> mc.player.getInventory().selected = 0);
        d.command("item replace entity @s hotbar.0 with " + item);
        d.ticks(4);
    }

    // ---- what is there, on the server ------------------------------------------------------------------------------------

    private static TracingTableEntity table() {
        return (TracingTableEntity) Driver.player().serverLevel().getBlockEntity(TABLE);
    }

    private static boolean lit() {
        return Stint.engine().at(Driver.player().serverLevel().dimension(), TABLE).isPresent();
    }

    private static List<Integer> sides() {
        return table().finished().stream().map(Finished::side).toList();
    }

    private static String id(final ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static int glyphs(final ItemStack stack) {
        return stack.getComponentsPatch().toString().split("faetouched:l1", -1).length - 1;
    }

    private void there(final String what, final BooleanSupplier holds) {
        d.server(() -> {
            final boolean ok = holds.getAsBoolean();
            Driver.check(ok ? what : what + " [side " + table().side() + ", lit " + lit() + ", done " + sides() + ", on it " + table().held() + " " + table().held().getComponentsPatch()
                    + ", in the hand " + Driver.player().getMainHandItem() + "]", ok);
        });
    }

    /** Where this picture's camera is, and whether its middle shows what the player's own eye looks at. */
    private void above(final String what, final boolean yes) {
        d.client(() -> {
            final var camera = mc.gameRenderer.getMainCamera();
            final Vec3 eye = mc.player.getEyePosition(), look = mc.player.getViewVector(1), met = eye.add(look.scale((MIDDLE.y + SHAFT - eye.y) / look.y));
            final Vec3 off = camera.getPosition().subtract(met);
            final boolean there = camera.getXRot() > 89 && off.horizontalDistance() < 0.02 && off.y > 0.5;
            Driver.check(what + ": " + String.format(Locale.ROOT, "pitch %.1f, %.3f from the eye, %.3f beside what is looked at and %.2f over it", camera.getXRot(),
                    camera.getPosition().distanceTo(eye), off.horizontalDistance(), off.y), yes ? there : camera.getPosition().distanceTo(eye) < 0.02);
        });
    }

    private void shoot(final String name) {
        d.client(() -> Driver.shot(name));
        d.ticks(2);
    }
}
