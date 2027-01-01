package fleecelook;

import dev.acemagex.qualia.client.ClientLook;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Sheep;

/** Sheep of each grade side by side, in four colours, near and far, plain and with shaders; then what fifty of them cost. */
final class Scene {

    private static final ResourceLocation WOOL = ResourceLocation.withDefaultNamespace("textures/entity/sheep/sheep_fur.png");
    private static final String[] GRADES = {"poor", "plain", "fine"};
    private static final Object[][] DYES = {{"white", 0}, {"grey", 7}, {"brown", 12}, {"black", 15}};

    private final Driver d;
    private int[] before, empty;

    Scene(final Driver d) {
        this.d = d;
    }

    void script() {
        final String only = System.getProperty("fleecelook.only", "");
        d.client(() -> Minecraft.getInstance().options.hideGui = true);
        d.command("gamemode creative");
        // a sheep taken away leaves nothing lying in the next picture
        d.command("gamerule doMobLoot false");
        if (!only.equals("fifty")) look();
        if (!only.equals("pictures")) fifty();
    }

    private void look() {
        near();
        d.ticks(40);
        d.client(() -> empty = Driver.pixels());
        // from the left: poor, plain, and fine, whose entry asks for thicker wool
        for (int i = 0; i < 3; i++) sheep("f" + i, i * 2 - 2, 0, "", GRADES[i]);
        d.ticks(40);
        theGradeShows("white");
        atOnce();
        outline();
        pictures("");
        howMuch("");
        other();
        d.client(() -> Driver.shaders(true));
        d.ticks(200);
        d.command("kill @e[type=minecraft:sheep]");
        for (int i = 0; i < 3; i++) sheep("f" + i, i * 2 - 2, 0, "", GRADES[i]);
        d.ticks(40);
        pictures("-shaders");
        howMuch("-shaders");
        d.client(() -> Driver.shaders(false));
        d.ticks(60);
    }

    // ---- what is set up ---------------------------------------------------------------------------------------------

    private void sheep(final String tag, final int x, final int z, final String more, final String grade) {
        d.command("summon minecraft:sheep " + x + ".0 -60 " + z + ".0 {NoAI:1b,Silent:1b,Color:0b,Rotation:[65f,0f],Tags:[\"" + tag + "\"]" + more + "}");
        grade(tag, grade);
    }

    private void grade(final String tag, final String grade) {
        d.command("qualia set entity @e[type=minecraft:sheep,tag=" + tag + ",limit=1] fleecelook:grade " + grade);
    }

    private void near() {
        d.command("tp @s 0.0 -60 5.5 180 12");
    }

    private void far() {
        d.command("tp @s 0.0 -60 10.0 180 7");
    }

    /** The sheep this client knows, from the left. */
    private static List<Sheep> seen() {
        final List<Sheep> out = new ArrayList<>();
        for (final Entity e : Minecraft.getInstance().level.entitiesForRendering()) if (e instanceof Sheep s && s.isAlive()) out.add(s);
        out.sort(Comparator.comparingDouble(Entity::getX));
        return out;
    }

    private static String fleece(final Sheep s) {
        final ResourceLocation t = ClientLook.fleeceFor(s, WOOL);
        return t.equals(WOOL) ? "plain" : t.getPath().replaceAll(".*fleece_|[.]png", "");
    }

    // ---- the checks and the pictures --------------------------------------------------------------------------------

    private void theGradeShows(final String when) {
        theGradeShows(when, GRADES);
    }

    private void theGradeShows(final String when, final String... wanted) {
        d.client(() -> {
            final List<String> is = seen().stream().map(Scene::fleece).toList();
            Driver.check("each sheep has the fleece of its grade, " + when + ": " + is, is.equals(List.of(wanted)));
        });
    }

    private void atOnce() {
        d.client(() -> before = Driver.pixels());
        final int[] ticks = {0};
        grade("f1", "fine");
        d.until(() -> fleece(seen().get(1)).equals("fine") || ++ticks[0] > 40);
        d.client(() -> Driver.check("a new grade is known to the client within 3 ticks: " + ticks[0], ticks[0] <= 3));
        d.ticks(3);
        d.client(() -> {
            final double changed = Driver.differs(before, Driver.pixels());
            Driver.check(String.format(Locale.ROOT, "and seen: %.2f%% of the picture is another", changed), changed > 0.3);
        });
        grade("f1", "plain");
        d.ticks(6);
        d.client(() -> {
            final double left = Driver.differs(before, Driver.pixels());
            Driver.check(String.format(Locale.ROOT, "plain again is the game's own wool: %.3f%% of the picture differs from before", left), left < 0.02);
        });
    }

    /** One and the same sheep against the empty place: with other wool it covers as much as before, with thicker wool more. */
    private void outline() {
        final double[] covers = new double[3];
        final String[] by = {"game", "none", "one"};
        for (int i = 0; i < 3; i++) {
            final int at = i;
            thickness("f1", by[i]);
            d.ticks(6);
            d.client(() -> covers[at] = Driver.differs(empty, Driver.pixels()));
        }
        d.client(() -> {
            Driver.check(String.format(Locale.ROOT, "another texture alone covers what the game's wool does: %.2f%% and %.2f%% of the picture", covers[0], covers[1]), Math.abs(covers[1] - covers[0]) < 0.02);
            Driver.check(String.format(Locale.ROOT, "wool thicker by a pixel covers more: %.2f%%", covers[2]), covers[2] - covers[1] > 0.1);
        });
        thickness("f1", "game");
        d.ticks(6);
    }

    private void thickness(final String tag, final String to) {
        d.command("qualia set entity @e[type=minecraft:sheep,tag=" + tag + ",limit=1] fleecelook:thickness " + to);
    }

    /** The fine texture four times: as thick as the game's wool, then half a pixel, one and two more. White and black. */
    private void howMuch(final String how) {
        final String[] by = {"none", "half", "one", "two"};
        d.command("kill @e[type=minecraft:sheep]");
        d.ticks(30);
        for (int i = 0; i < 4; i++) {
            sheep("t" + i, i * 2 - 3, 0, "", "plain");
            thickness("t" + i, by[i]);
        }
        for (final Object[] dye : new Object[][] {DYES[0], DYES[3]}) {
            d.command("execute as @e[type=minecraft:sheep] run data merge entity @s {Color:" + dye[1] + "b}");
            near();
            d.ticks(how.isEmpty() ? 20 : 60);
            d.client(() -> Driver.shot("thickness-near-" + dye[0] + how));
            far();
            d.ticks(how.isEmpty() ? 20 : 60);
            d.client(() -> Driver.shot("thickness-far-" + dye[0] + how));
        }
        near();
    }

    private void pictures(final String how) {
        for (final Object[] dye : DYES) {
            // as /data does it, the whole animal is read anew, its grade too
            d.command("execute as @e[type=minecraft:sheep] run data merge entity @s {Color:" + dye[1] + "b}");
            near();
            d.ticks(how.isEmpty() ? 20 : 60);
            theGradeShows(dye[0] + how);
            d.client(() -> Driver.shot("near-" + dye[0] + how));
            if (how.isEmpty()) apart("5 blocks, " + dye[0]);
            far();
            d.ticks(how.isEmpty() ? 20 : 60);
            d.client(() -> Driver.shot("far-" + dye[0] + how));
            if (how.isEmpty()) apart("10 blocks, " + dye[0]);
        }
        near();
    }

    /** How much one and the same sheep changes when its plain wool becomes poor, and when it becomes fine. */
    private void apart(final String where) {
        d.client(() -> before = Driver.pixels());
        for (final String g : new String[] {"poor", "fine"}) {
            grade("f1", g);
            d.ticks(6);
            d.client(() -> Driver.note("plain against " + g + ", " + where, Driver.apart(before, Driver.pixels())));
        }
        grade("f1", "plain");
        d.ticks(6);
    }

    /** Lambs and a shorn sheep, then three that only glow. */
    private void other() {
        d.command("kill @e[type=minecraft:sheep]");
        d.ticks(30);
        for (int i = 0; i < 3; i++) sheep("f" + i, i * 2 - 3, 0, ",Age:-24000", GRADES[i]);
        sheep("f3", 3, 0, ",Sheared:1b", "fine");
        d.ticks(40);
        theGradeShows("three lambs and a shorn one", "poor", "plain", "fine", "fine");
        d.client(() -> Driver.shot("lambs-and-shorn"));
        d.command("kill @e[type=minecraft:sheep]");
        d.ticks(30);
        for (int i = 0; i < 3; i++) sheep("f" + i, i * 2 - 2, 0, ",Glowing:1b,active_effects:[{id:\"minecraft:invisibility\",duration:-1,show_particles:0b}]", GRADES[i]);
        d.ticks(40);
        d.client(() -> {
            final List<Sheep> three = seen();
            Driver.check("three invisible sheep glow: " + three.size(), three.size() == 3 && three.stream().allMatch(s -> s.isInvisible() && Minecraft.getInstance().shouldEntityAppearGlowing(s)));
            Driver.check("with the fleece of their grade", three.stream().map(Scene::fleece).toList().equals(List.of(GRADES)));
            Driver.shot("invisible-and-glowing");
        });
    }

    // ---- fifty sheep ------------------------------------------------------------------------------------------------

    private void fifty() {
        d.command("kill @e[type=minecraft:sheep]");
        d.command("gamemode spectator");
        d.command("tp @s 0.0 -57 7.0 180 28");
        d.ticks(30);
        for (int i = 0; i < 50; i++) sheep("m" + i, i % 10 * 2 - 9, -2 * (i / 10), "", "plain");
        d.ticks(40);
        d.client(() -> {
            Driver.check("fifty sheep are there: " + seen().size(), seen().size() == 50);
            lookup("nobody has a grade");
        });
        final Map<String, List<Double>> took = new TreeMap<>();
        // W: a first look at a third each, for warming up
        for (final String mode : "WABCCBAABCCBA".split("")) {
            if (!mode.equals("C")) for (int i = 0; i < 50; i++) grade("m" + i, mode.equals("A") ? "plain" : GRADES[i % 3]);
            d.client(() -> looks(!mode.equals("C")));
            d.ticks(20);
            d.client(() -> {
                final List<String> is = seen().stream().map(Scene::fleece).sorted().toList();
                final String counted = Collections.frequency(is, "poor") + " poor, " + Collections.frequency(is, "plain") + " plain, " + Collections.frequency(is, "fine") + " fine";
                final String wanted = mode.equals("B") || mode.equals("W") ? "17 poor, 17 plain, 16 fine" : "0 poor, 50 plain, 0 fine";
                if (!counted.equals(wanted)) throw new IllegalStateException("window " + mode + " wants " + wanted + ", has " + counted);
                d.watchFrames();
            });
            d.ticks(80);
            d.client(() -> took.computeIfAbsent(mode, m -> new ArrayList<>()).add(d.medianFrame()));
        }
        d.client(() -> {
            took.remove("W");
            double spread = 0;
            for (final Map.Entry<String, List<Double>> e : took.entrySet()) {
                spread = Math.max(spread, Collections.max(e.getValue()) - Collections.min(e.getValue()));
                Driver.note("frame " + (e.getKey().equals("A") ? "no grades" : e.getKey().equals("B") ? "a third each" : "looks off"),
                        String.format(Locale.ROOT, "%.3f ms, of %s", mean(e.getValue()), e.getValue().stream().map(x -> String.format(Locale.ROOT, "%.3f", x)).toList()));
            }
            Driver.note("fifty sheep cost", String.format(Locale.ROOT, "all of Qualia's looks together %.3f ms, a third each %.3f ms more; equal windows lie up to %.3f ms apart, so less than that is not measurable",
                    mean(took.get("A")) - mean(took.get("C")), mean(took.get("B")) - mean(took.get("A")), spread));
        });
        d.client(() -> looks(true));
        for (int i = 0; i < 50; i++) grade("m" + i, GRADES[i % 3]);
        d.ticks(20);
        d.client(() -> {
            lookup("a third each");
            Driver.shot("fifty");
        });
    }

    private static double mean(final List<Double> of) {
        return of.stream().mapToDouble(x -> x).average().orElseThrow();
    }

    /** What one lookup takes, asked of each of the fifty. */
    private static void lookup(final String who) {
        final List<Sheep> all = seen();
        double best = Double.MAX_VALUE;
        for (int round = 0; round < 40; round++) {
            final long from = System.nanoTime();
            for (int i = 0; i < 500; i++) for (final Sheep s : all) ClientLook.fleeceFor(s, WOOL);
            best = Math.min(best, (System.nanoTime() - from) / (500.0 * all.size()));
        }
        Driver.note("lookup", String.format(Locale.ROOT, "%s: %.0f ns for one sheep", who, best));
    }

    /** Qualia's own switch for all looks, as its settings file sets it. */
    private static void looks(final boolean on) {
        try {
            final Field f = Class.forName("dev.acemagex.qualia.client.ClientConfig").getDeclaredField("look");
            f.setAccessible(true);
            f.setBoolean(null, on);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
