package wicketlook;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.doorway.Bloom;
import dev.acemagex.wicket.doorway.Feel;
import dev.acemagex.wicket.doorway.Stand;
import dev.acemagex.wicket.doorway.Wheel;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;

/**
 * The orb and the wheel beside the door, among all the pack's mods: one world is chosen with the player's own mouse buttons in place of
 * a call. What is measured finely, with faults planted, is the other trial's matter (prototypes/wicket-doorway).
 * Nothing here ends the opening it stands in: what fails is a failed fact, and the world is then chosen by the call.
 */
final class WheelRow {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final int ROUND = 48;

    private final Scene s;
    private final DoorPart part;
    private final Beyond door;
    private float yaw, pitch;
    private int fov, loads = -1;

    WheelRow(Scene s, DoorPart part, Beyond door) {
        this.s = s;
        this.part = part;
        this.door = door;
        // the way there is not to be held up by a step of the trial
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            if (loads < 0 || ++loads < 40) return;
            loads = -1;
            Scene.line("wheel", "loads", door.state().toString());
            Scene.shot("wheel-4-loading");
        });
    }

    static boolean there() { return DoorPart.there("dev.acemagex.wicket.client.doorway.Orbs"); }

    /** From where the player comes in: the orb, its wheel, turned with an arrow and by hand, and a click on that world. */
    void choose(String save) {
        double[] was = new double[2];
        part.tried("wheel: stand before it", () -> {
            yaw = MC.player.getYRot();
            pitch = MC.player.getXRot();
            fov = MC.options.fov().get();
            Scene.fact("wheel: Wicket has its orbs", OrbsKnown.orbs != null, OrbsKnown.orbs);
        });
        look(() -> stand().middle());
        s.ticks(10);
        part.tried("wheel: the orb", () -> { Scene.fact("wheel: the orb that is looked at turns green", hover(Stand.Kind.ORB) > 0.95, hover(Stand.Kind.ORB)); Scene.shot("wheel-1-orb"); });
        takeTheMouse();
        part.tried("wheel: press", () -> press(MC.options.keyUse, true));
        s.ticks(2);
        part.tried("wheel: let go", () -> { Scene.fact("wheel: the arm swings at it", MC.player.swinging, ""); press(MC.options.keyUse, false); });
        soon("wheel: open", 5, () -> bloom().isOpen() && bloom().wheel() == 1 && wheel().settled());
        part.tried("wheel: look at it", () -> {
            int saves = MC.getLevelSource().loadLevelSummaries(MC.getLevelSource().findLevelCandidates()).join().size();
            Scene.fact("wheel: a right click on the orb opens it, with every world of the game's own list", bloom().isOpen() && wheel().things() == saves, saves + " worlds, " + OrbsKnown.orbs);
            double off = aside(), out = fromTheWall();
            Scene.fact("wheel: it faces the player, as far as the wall allows", Math.abs(off) < 1.5 || Math.abs(Math.abs(out) - Feel.FACES) < 0.5, off + " degrees off, " + out + " from the wall");
        });
        look(() -> tile(0));
        part.tried("wheel: a picture", () -> Scene.shot("wheel-2-open"));

        look(() -> stand().point(0, -Feel.ARROW_UP, Feel.ARROW_OUT));
        part.tried("wheel: remember", () -> was[0] = wheel().at());
        click(MC.options.keyAttack);
        stands();
        part.tried("wheel: turned", () -> Scene.fact("wheel: a click on the lower arrow turns it by one", wheel().at() == was[0] + 1, was[0] + " to " + wheel().at()));

        look(() -> tile(0));
        takeTheMouse();
        part.tried("wheel: take hold", () -> { was[0] = wheel().at(); was[1] = MC.player.getXRot(); press(MC.options.keyUse, true); });
        s.ticks(3);
        for (int i = 0; i < 6; i++) { part.tried("wheel: pull", () -> nod(-1.5)); s.ticks(1); }
        part.tried("wheel: held", () -> {
            double view = MC.player.getXRot() - was[1], by = wheel().at() - was[0];
            Scene.fact("wheel: held with the right button it goes with the view", wheel().held() && view < -7 && by > 0.8, String.format(Locale.ROOT, "%.1f degrees, %.2f worlds", view, by));
            press(MC.options.keyUse, false);
        });
        stands();
        part.tried("wheel: at rest", () -> Scene.fact("wheel: let go it settles with one world dead in the centre", !wheel().held() && wheel().at() == Math.rint(wheel().at()), wheel().at()));

        part.tried("wheel: turn to " + save, () -> {
            List<?> l = (List<?>) get(worlds(), "things");
            Wheel w = wheel();
            for (int i = 0; i < l.size(); i++) if (call(l.get(i), "choice").equals(new Beyond.Save(save))) { w.turnTo(i + (long) w.places() * Math.round((w.at() - i) / w.places())); return; }
            throw new IllegalStateException("not on the wheel: " + save);
        });
        stands();
        look(() -> tile(0));
        part.tried("wheel: nearer", this::nearer);
        s.ticks(20);
        part.tried("wheel: the gold", () -> {
            Scene.shot("wheel-3-gold");
            Ring in = ring(0), beside = ring(1).lower();
            Scene.fact("wheel: the world in the centre has an even gold outline", in.even(), in);
            Scene.fact("control: the one beside it has none", beside.gold() < 30, beside);
            MC.options.fov().set(fov);
            Scene.fact("wheel: until then nothing was chosen", door.state().stage() == Beyond.Stage.NOTHING, door.state());
        });
        takeTheMouse();
        part.tried("wheel: press", () -> { press(MC.options.keyAttack, true); loads = 0; });
        s.ticks(2);
        part.tried("wheel: let go", () -> {
            press(MC.options.keyAttack, false);
            Scene.fact("wheel: a left click on the world in the centre chooses it", new Beyond.Save(save).equals(door.state().choice()) && bloom().isOpen(), door.state());
        });
    }

    /** The way through the door is open: the gold about its world, and the wheel closes at a punch beside it. */
    void ready(String save) {
        double[] light = new double[12];
        Ring[] last = new Ring[1];
        boolean[] even = {true};
        part.tried("wheel: nearer", () -> { loads = -1; aim(tile(0)); nearer(); });
        s.ticks(100);
        for (int i = 0; i < light.length; i++) {
            int n = i;
            part.tried("wheel: the gold when ready", () -> { last[0] = ring(0); light[n] = last[0].mean(); even[0] &= last[0].even(); if (n == 0) Scene.shot("wheel-5-ready"); });
            s.ticks(6);
        }
        part.tried("wheel: whole", () -> {
            var l = Arrays.stream(light).summaryStatistics();
            Scene.fact("wheel: with the way open the whole outline shines, and swells and sinks", even[0] && l.getMax() > l.getMin() + 20, String.format(Locale.ROOT, "%.0f to %.0f, at last %s", l.getMin(), l.getMax(), last[0]));
            MC.options.fov().set(fov);
            // beside the wheel, on the far side from the door
            aim(stand().point(stand().away() * 1.6, 0, 0));
        });
        s.ticks(4);
        part.tried("control", () -> Scene.fact("control: until the punch it is open", bloom().isOpen() && get(OrbsKnown.orbs, "target") == null, OrbsKnown.orbs));
        click(MC.options.keyAttack);
        soon("wheel: shut", 5, () -> !bloom().isOpen() && bloom().orb() == 1);
        part.tried("wheel: shut", () -> {
            Scene.fact("wheel: a punch beside it makes it an orb again, and " + save + " stays chosen", !bloom().isOpen() && door.state().stage() == Beyond.Stage.READY, OrbsKnown.orbs + ", " + door.state());
            Scene.shot("wheel-6-shut");
            // a hand that hangs, and the look the rest of the trial begins with
            press(MC.options.keyAttack, false);
            press(MC.options.keyUse, false);
            MC.options.fov().set(fov);
            MC.player.setYRot(yaw);
            MC.player.setXRot(pitch);
        });
        s.ticks(10);
    }

    // ---------------------------------------------------------------- hands and eyes

    private void look(Supplier<Vec3> p) {
        part.tried("wheel: look", () -> aim(p.get()));
        s.ticks(4);
    }
    private static void aim(Vec3 p) {
        Vec3 d = p.subtract(MC.player.getEyePosition());
        MC.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        MC.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
        MC.player.yRotO = MC.player.getYRot();
        MC.player.xRotO = MC.player.getXRot();
    }
    /** So narrow a view that the outline is wide enough to be measured, and as wide as the words over the wheel need to stay there. */
    private void nearer() {
        double far = stand().middle().subtract(MC.player.getEyePosition()).horizontalDistance();
        int to = (int) Math.ceil(2 * Math.toDegrees(Math.atan((Feel.WORDS_UP + Feel.WORDS_HIGH + 0.3) / (far - Feel.ARROW_OUT))));
        MC.options.fov().set(Mth.clamp(to, 30, 110));
    }
    /** The game takes the mouse only in a window that is in front, and ignores a click until a tick after that. */
    private void takeTheMouse() {
        part.tried("wheel: take the mouse", () -> {
            MC.setWindowActive(true);
            if (MC.screen == null) MC.mouseHandler.grabMouse();
            // the first move after that only says where the mouse is
            move(0);
        });
        s.ticks(3);
    }
    private void click(KeyMapping key) {
        takeTheMouse();
        part.tried("wheel: press", () -> press(key, true));
        s.ticks(2);
        part.tried("wheel: let go", () -> press(key, false));
        s.ticks(2);
    }
    /** The way a real button goes, whichever the player has given to it. */
    private static void press(KeyMapping key, boolean down) {
        if (key.getKey().getType() != InputConstants.Type.MOUSE) throw new IllegalStateException(key.getName() + " lies on no mouse button");
        mouse("onPress", new Class<?>[] {long.class, int.class, int.class, int.class}, MC.getWindow().getWindow(), key.getKey().getValue(), down ? 1 : 0, 0);
    }
    private static void move(double y) { mouse("onMove", new Class<?>[] {long.class, double.class, double.class}, MC.getWindow().getWindow(), MC.mouseHandler.xpos(), MC.mouseHandler.ypos() + y); }
    /** Turns the look down by so many degrees, however quick the player has set the mouse. */
    private static void nod(double down) {
        double hand = MC.options.sensitivity().get() * 0.6 + 0.2;
        move((MC.options.invertYMouse().get() ? -1 : 1) * down / (hand * hand * hand * 8 * 0.15));
    }
    private static void mouse(String name, Class<?>[] types, Object... with) {
        try {
            Method m = MouseHandler.class.getDeclaredMethod(name, types);
            m.setAccessible(true);
            m.invoke(MC.mouseHandler, with);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    /** Waits, and goes on all the same: the fact after it says whether it came. */
    private void soon(String name, int seconds, BooleanSupplier there) {
        long[] since = {0};
        s.until(name, seconds + 60, () -> {
            if (since[0] == 0) since[0] = System.nanoTime();
            try { if (there.getAsBoolean()) return true; } catch (RuntimeException x) { return true; }
            return System.nanoTime() - since[0] > seconds * 1_000_000_000L;
        });
    }
    private void stands() { soon("wheel: stands", 12, () -> wheel().settled() && wheel().speed() == 0); }

    // ---------------------------------------------------------------- the wheel

    private static Object worlds() { return get(OrbsKnown.orbs, "worlds"); }
    private static Wheel wheel() { return (Wheel) get(worlds(), "wheel"); }
    private static Bloom bloom() { return (Bloom) get(worlds(), "bloom"); }
    private static Stand stand() { return (Stand) get(worlds(), "stand"); }
    private static double hover(Stand.Kind k) { return ((Bloom.Hover) ((Map<?, ?>) get(worlds(), "hovers")).get(k)).now(); }
    /** The middle of the thumbnail so many places from the centre, where it is now. */
    private static Vec3 tile(int from) {
        double a = Stand.angle(wheel(), wheel().place() + from);
        return stand().point(0, Stand.up(a), Stand.out(a));
    }
    /** So many degrees it is turned away from whoever stands there, and so many from the wall's own way. */
    private static double aside() {
        Vec3 to = MC.player.getEyePosition().subtract(stand().middle());
        return Mth.wrapDegrees(fromTheWall() - Math.toDegrees(Math.atan2(to.x, to.z)));
    }
    private static double fromTheWall() {
        Vec3 out = stand().point(0, 0, 1).subtract(stand().middle());
        return Math.toDegrees(Math.atan2(out.x, out.z));
    }

    /** An outline once round, from the middle of its lower edge to the right, up and on: how light it is, and how much more red than blue. */
    private record Ring(double[] light, double[] warm) {
        double mean() { return Arrays.stream(light).average().orElse(0); }
        double gold() { return Arrays.stream(warm).average().orElse(0); }
        boolean even() {
            var l = Arrays.stream(light).summaryStatistics();
            return l.getMax() - l.getMin() < 30 && Arrays.stream(warm).min().orElse(0) > 45;
        }
        /** What isn't hidden behind the one in the centre. */
        Ring lower() {
            int[] k = IntStream.range(0, ROUND).filter(i -> i <= ROUND / 4 || i >= 3 * ROUND / 4).toArray();
            return new Ring(Arrays.stream(k).mapToDouble(i -> light[i]).toArray(), Arrays.stream(k).mapToDouble(i -> warm[i]).toArray());
        }
        @Override public String toString() {
            var l = Arrays.stream(light).summaryStatistics();
            var w = Arrays.stream(warm).summaryStatistics();
            return String.format(Locale.ROOT, "light %.0f to %.0f, red over blue %.0f to %.0f", l.getMin(), l.getMax(), w.getMin(), w.getMax());
        }
    }
    private static Ring ring(int from) {
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            double a = Stand.angle(wheel(), wheel().place() + from), lean = Math.toRadians(a), half = (Feel.SIDE / 2 + Feel.GOLD / 2) * Stand.size(a);
            Ring r = new Ring(new double[ROUND], new double[ROUND]);
            for (int k = 0; k < ROUND; k++) {
                double e = 8.0 * k / ROUND, x = e < 1 ? e : e < 3 ? 1 : e < 5 ? 4 - e : e < 7 ? -1 : e - 8, y = e < 1 ? -1 : e < 3 ? e - 2 : e < 5 ? 1 : e < 7 ? 6 - e : -1;
                int[] c = colour(i, stand().point(x * half, Stand.up(a) + y * half * Math.cos(lean), Stand.out(a) + y * half * Math.sin(lean)));
                r.light[k] = (c[0] + c[1] + c[2]) / 3.0;
                r.warm[k] = c[0] - c[2];
            }
            return r;
        }
    }
    /** The colour of the picture at a place in the room. */
    private static int[] colour(NativeImage i, Vec3 at) {
        Camera c = MC.gameRenderer.getMainCamera();
        Vector3f d = at.subtract(c.getPosition()).toVector3f();
        double scale = i.getHeight() / 2.0 / Math.tan(Math.toRadians(MC.options.fov().get() / 2.0)) / d.dot(c.getLookVector());
        int p = i.getPixelRGBA((int) Math.floor(i.getWidth() / 2.0 - d.dot(c.getLeftVector()) * scale), (int) Math.floor(i.getHeight() / 2.0 - d.dot(c.getUpVector()) * scale));
        return new int[] {p & 255, p >> 8 & 255, p >> 16 & 255};
    }

    // ---------------------------------------------------------------- what Wicket keeps to itself

    private static Object get(Object o, String name) {
        if (o == null) throw new IllegalStateException("no " + name + ": Wicket's orbs were never made");
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException x) { /* one of its parents has it */
            } catch (IllegalAccessException x) { throw new IllegalStateException(x); }
        }
        throw new IllegalStateException("no " + name + " in " + o.getClass());
    }
    private static Object call(Object o, String name) {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try {
                Method m = k.getDeclaredMethod(name);
                m.setAccessible(true);
                return m.invoke(o);
            } catch (NoSuchMethodException x) { /* one of its parents has it */
            } catch (InvocationTargetException | IllegalAccessException x) { throw new IllegalStateException(x); }
        }
        throw new IllegalStateException("no " + name + "() in " + o.getClass());
    }
}
