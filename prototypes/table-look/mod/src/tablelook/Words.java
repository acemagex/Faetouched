package tablelook;

import dev.acemagex.heddle.api.client.ClientHover;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.surface.SurfaceMessages;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.nock.stick.Word;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * When a station speaks (suite/heddle/docs/station-words.md), at a staff stand and at a stave: nothing to who looks past, the words from a
 * click or a closer look until three seconds after looking away, and that a right-click starts the stave only to who holds the right tool.
 * Then that the one who works at Nock's stick and arrows still reads their words. What stands is asked of the two mods by their own
 * private methods, and the pictures show that it is drawn.
 */
final class Words {

    private static final int FLOOR = -60, USE = GLFW.GLFW_MOUSE_BUTTON_RIGHT, ATTACK = GLFW.GLFW_MOUSE_BUTTON_LEFT;
    private static final BlockPos STAND = new BlockPos(-3, FLOOR, 0), STAVE = new BlockPos(3, FLOOR, 0);
    private static final String NOTHING = "nothing";

    private final Driver d;
    private final Minecraft mc = Minecraft.getInstance();
    private Vec3 found;

    Words(final Driver d) {
        this.d = d;
    }

    void script() {
        d.command("fill -14 -61 -8 14 -61 8 minecraft:smooth_quartz");
        d.command("fill -14 -60 -6 14 -56 -6 minecraft:spruce_planks");
        stand();
        stave();
        bow();
        arrow();
    }

    // ---- a staff stand, whose words are Helve's ------------------------------------------------------------------------------

    private void stand() {
        d.command("setblock -3 -60 0 faetouched:cantrip_staff_stand");
        before(STAND, 2.4);
        hand("faetouched:cantrip_staff[cantrip:staff={frame:\"faetouched:f1\"}]");
        final Supplier<Vec3> foot = () -> Vec3.atBottomCenterOf(STAND).add(0, 0.12, 0.3);
        aim(foot);
        click(USE);
        hand("minecraft:air");
        away(STAND);
        d.ticks(80);

        aim(part("head"));
        d.ticks(20);
        d.client(() -> Driver.check("the head is looked at, and the server has told its words: " + hovered() + ", " + answered(), hovered().equals("head") && !answered().isEmpty()));
        stands("a stand that is only looked at says nothing", Words::helve, String::isEmpty);
        shoot("w1-stand-at-a-glance");

        aim(foot);
        click(USE);
        aim(part("head"));
        d.ticks(12);
        stands("once its block was clicked the head has its words", Words::helve, s -> !s.isEmpty());
        shoot("w2-after-a-click");
        final String[] head = {""};
        d.client(() -> head[0] = helve());
        away(STAND);
        d.ticks(30);
        stands("they stand on for a while after looking away", Words::helve, s -> s.equals(head[0]));
        shoot("w3-looked-away-to-its-right");
        other(STAND);
        d.ticks(4);
        shoot("w4-looked-away-to-its-left");
        d.ticks(40);
        stands("and are gone after three seconds", Words::helve, String::isEmpty);
        shoot("w5-three-seconds-later");
        aim(part("shaft"));
        d.ticks(20);
        stands("looking back then is only a look", Words::helve, String::isEmpty);

        d.key(GLFW.GLFW_KEY_M);
        d.ticks(20);
        stands("looking closer brings up the words without a click", Words::helve, s -> !s.isEmpty());
        shoot("w6-closer");
        d.key(GLFW.GLFW_KEY_M);
        d.ticks(4);
        away(STAND);
        d.ticks(75);
        stands("and they go as after a click", Words::helve, String::isEmpty);
    }

    // ---- a stave, whose words are Stint's ----------------------------------------------------------------------------------------

    private void stave() {
        d.command("setblock 3 -60 0 minecraft:stripped_oak_log");
        before(STAVE, 2.4);
        hand("faetouched:cantrip_carving_tool");
        final Supplier<Vec3> middle = () -> Vec3.atBottomCenterOf(STAVE).add(0, 1.3, 0);
        aim(() -> Vec3.atBottomCenterOf(STAVE).add(0, 0.7, 0));
        click(USE);
        hand("minecraft:air");
        away(STAVE);
        d.ticks(80);

        // the click that made the stave has begun it too, so it is this player's own work
        aim(middle);
        d.ticks(10);
        stands("one's own stave, looked at with an empty hand, says nothing", Words::stint, NOTHING::equals);
        shoot("w7-stave-empty-hand");
        hand("faetouched:cantrip_carving_tool");
        stands("nor with the carving tool, since it is begun", Words::stint, NOTHING::equals);

        d.command("stint reset 3 -60 0");
        d.ticks(10);
        stands("nobody's work now, and with the carving tool it says how to start", Words::stint, "Right-click to start"::equals);
        shoot("w8-stave-right-tool");
        away(STAVE);
        d.ticks(4);
        stands("which was no click: it goes as one looks away", Words::stint, NOTHING::equals);
        aim(middle);
        hand("minecraft:stick");
        stands("with a stick in the hand it says nothing", Words::stint, NOTHING::equals);
        hand("minecraft:air");
        stands("nor with an empty hand", Words::stint, NOTHING::equals);

        aim(middle);
        hand("minecraft:stick");
        click(USE);
        stands("clicked with a stick it says what it wants", Words::stint, s -> s.contains("carving tool"));
        shoot("w9-stave-clicked-with-a-stick");
        away(STAVE);
        d.ticks(30);
        stands("that stands on for a while after looking away", Words::stint, s -> s.contains("carving tool"));
        shoot("w10-stave-looked-away");
        d.ticks(45);
        stands("and is gone after three seconds", Words::stint, NOTHING::equals);

        aim(middle);
        hand("faetouched:cantrip_carving_tool");
        click(USE);
        d.ticks(10);
        stands("begun, it tells its carver of the chip", Words::stint, s -> s.contains("scroll"));
        shoot("w11-stave-begun");
    }

    // ---- Nock's words, to the one who works --------------------------------------------------------------------------------------

    private void bow() {
        d.command("tp @s -9.50 -60 2.50 180 0");
        d.server(() -> Driver.player().getInventory().clearContent());
        d.ticks(8);
        d.command("nock setup");
        d.client(() -> mc.player.getInventory().selected = 8);
        d.ticks(20);
        // the limbs' box lies over their parts and is what the crosshair names; a part lies a little under its upper edge, the string below
        final double[] span = {Double.NaN, Double.NaN};
        final int[] n = {0};
        d.until(() -> {
            if (n[0] > 0 && hovered().equals("limbs")) {
                if (Double.isNaN(span[0])) span[0] = found.y;
                span[1] = found.y;
            }
            if (n[0] > 90) return true;
            found = new Vec3(-9.15, FLOOR + 2.2 - 0.02 * n[0]++, 0.5);
            look(found);
            return false;
        });
        d.client(() -> Driver.check("the bow's limbs are under the crosshair from " + span[0] + " down to " + span[1], !Double.isNaN(span[0])));
        aim(() -> new Vec3(-9.15, span[0] - 0.2, 0.5));
        shoot("w12-bow-stick-before");
        click(ATTACK);
        d.client(() -> {
            final Optional<Word> said = mc.level.getBlockEntity(new BlockPos(-10, FLOOR, 0)) instanceof final StickEntity s ? s.word() : Optional.empty();
            Driver.check("who scrapes with an empty hand is told that it takes a knife: " + said, said.equals(Optional.of(Word.KNIFE)));
        });
        shoot("w12-bow-stick");
    }

    private void arrow() {
        d.command("tp @s 9.50 -60 2.50 180 0");
        d.server(() -> Driver.player().getInventory().clearContent());
        d.ticks(8);
        d.command("nock setup arrows");
        d.ticks(10);
        d.client(() -> {
            for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(Items.FEATHER)) mc.player.getInventory().selected = i;
        });
        aim(() -> new Vec3(9.5, FLOOR + 0.9, 0.9));
        click(USE);
        d.ticks(10);
        seek("a part of the arrow", new Vec3(9.5, FLOOR + 1.3, 0.5), v -> List.of("head", "wood", "feathers").contains(v));
        aim(() -> found);
        d.client(() -> Driver.button(ATTACK, true));
        d.ticks(6);
        shoot("w13-arrow-tapped");
        d.client(() -> Driver.button(ATTACK, false));
    }

    /** Looks about a place, a little further each tick, until something of this name is under the crosshair. */
    private void seek(final String what, final Vec3 round, final Predicate<String> name) {
        final int[] n = {0};
        d.client(() -> found = null);
        d.until(() -> {
            if (found != null && name.test(hovered())) return true;
            if (n[0] >= 31 * 23) throw new IllegalStateException("nothing under the crosshair is " + what);
            found = round.add((n[0] % 31 - 15) * 0.06, (n[0] / 31 - 11) * 0.08, 0);
            look(found);
            n[0]++;
            return false;
        });
    }

    // ---- what stands ----------------------------------------------------------------------------------------------------------------

    /** The one object that a method reference of the mod's own holds on to. */
    private static Object held(final Object reference) throws ReflectiveOperationException {
        final Field f = reference.getClass().getDeclaredFields()[0];
        f.setAccessible(true);
        return f.get(reference);
    }

    private static Object ask(final Object of, final String method) throws ReflectiveOperationException {
        final Method m = of.getClass().getDeclaredMethod(method);
        m.setAccessible(true);
        return m.invoke(of);
    }

    @SuppressWarnings("unchecked")
    private static String helve() {
        try {
            final Optional<Object> said = (Optional<Object>) ask(held(SurfaceMessages.onLooks), "said");
            return said.isEmpty() ? "" : text((List<Component>) ask(said.get(), "words"));
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** What the server has told of the part that is looked at, shown or not. */
    private static String answered() {
        try {
            final Object looking = held(SurfaceMessages.onLooks);
            final Field look = looking.getClass().getDeclaredField("look");
            look.setAccessible(true);
            return text(((Look) look.get(looking)).words());
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String text(final List<Component> lines) {
        return lines.stream().map(Component::getString).collect(Collectors.joining(" / "));
    }

    private static String stint() {
        try {
            final Class<?> carve = Class.forName("dev.acemagex.stint.client.CarveClient");
            final Field one = carve.getDeclaredField("INSTANCE"), chipped = carve.getDeclaredField("chipped");
            one.setAccessible(true);
            chipped.setAccessible(true);
            return (String) ask(held(chipped.get(one.get(null))), "describe");
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void stands(final String what, final Supplier<String> words, final Predicate<String> as) {
        d.client(() -> {
            final String now = words.get();
            Driver.check(what + ": \"" + now + "\"", as.test(now));
        });
    }

    private static String hovered() {
        return HeddleClientApi.picks().hovered().map(ClientHover::volume).orElse(NOTHING);
    }

    // ---- hands and eyes ----------------------------------------------------------------------------------------------------------------

    /** The middle of a part of the stand, asked of the server's own block. */
    private static Supplier<Vec3> part(final String key) {
        return () -> Driver.server().submit(() -> {
            final BlockEntity be = Driver.player().serverLevel().getBlockEntity(STAND);
            try {
                for (final Object o : (List<?>) ask(be, "parts")) if (o instanceof final Part p && p.key().equals(key)) return p.box().getCenter().add(Vec3.atBottomCenterOf(STAND));
            } catch (final ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            throw new IllegalStateException("the stand has no " + key);
        }).join();
    }

    private void look(final Vec3 at) {
        final Vec3 way = at.subtract(mc.player.getEyePosition());
        mc.player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        mc.player.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
        mc.player.yRotO = mc.player.getYRot();
        mc.player.xRotO = mc.player.getXRot();
    }

    private void aim(final Supplier<Vec3> at) {
        d.client(() -> look(at.get()));
        d.ticks(3);
    }

    /** Past a station on its right, far enough that nothing is in reach, near enough that it is still on the screen. */
    private void away(final BlockPos from) {
        aim(() -> Vec3.atBottomCenterOf(from).add(1.2, 1.7, 0));
    }

    private void other(final BlockPos from) {
        aim(() -> Vec3.atBottomCenterOf(from).add(-1.2, 1.7, 0));
    }

    private void before(final BlockPos at, final double far) {
        d.command(String.format(Locale.ROOT, "tp @s %.2f %d %.2f 180 10", at.getX() + 0.5, FLOOR, at.getZ() + 0.5 + far));
        d.ticks(8);
    }

    private void hand(final String item) {
        d.client(() -> mc.player.getInventory().selected = 0);
        d.command("item replace entity @s hotbar.0 with " + item);
        d.ticks(8);
    }

    private void click(final int button) {
        d.client(() -> Driver.button(button, true));
        d.ticks(2);
        d.client(() -> Driver.button(button, false));
        d.ticks(8);
    }

    private void shoot(final String name) {
        d.client(() -> Driver.shot(name));
        d.ticks(2);
    }
}
