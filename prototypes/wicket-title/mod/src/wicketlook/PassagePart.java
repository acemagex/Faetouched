package wicketlook;

import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.flight.Passage;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.flight.Pull;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The eye's two ways at the door, with a real world behind it: drawn back out into the hall, and pulled in from the gate, from the
 * side with the menu open, and out of the boat. Each is asked for as the lobby asks for it. Nothing changes places at the call, so
 * the doorway's own step has to do it.
 */
final class PassagePart {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final String SAVE = "pull";
    /** The parts of a pull at which a picture is taken; one more is the first of the world. And those of the way back. */
    private static final double[] PULL = {0, 0.25, 0.45, 0.65, 0.82, 0.95}, BACK = {0, 0.2, 0.4, 0.6, 0.8, 0.95};
    private static final Vec3 DOOR = new Vec3(0.5, 102.62, -0.5);

    private enum Watch { NOTHING, FILM, SAMPLES }

    private final Scene s;
    private final FlightPart f;
    private Watch watch = Watch.NOTHING;
    private String name = "";
    private int taken, called, seen, done;
    /** When it was asked for, and when the first picture of the world was there. */
    private long asked, there;
    private boolean went;
    private Vec3 waits, first;
    private double[] last, begin;
    private double crossing, darkest;
    private final List<Double> steps = new ArrayList<>(), blocks = new ArrayList<>();
    private Vec3 eye;

    PassagePart(Scene s) {
        this.s = s;
        f = new FlightPart(s, false);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RenderFrameEvent.Post.class, e -> drawn());
    }

    void play() {
        s.first();
        s.lend();
        s.until("the way in begins", 420, () -> Scene.is("Arrival"));
        s.until("the player is in the hall", 90, () -> MC.screen == null);
        s.ticks(20);

        s.section++;
        s.act("a new world, beside the castle", () -> {
            s.clear();
            LevelSettings l = new LevelSettings(SAVE, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel(SAVE, l, new WorldOptions(7, false, false), WorldPresets::createNormalWorldDimensions, null);
        });
        opens();

        s.section++;
        back("back", new Doorway.Place(0, 1.62, 0), 0, 10, DOOR, Watch.FILM, false);
        back("from behind the player", new Doorway.Place(0.8, 2.6, -3.5), 10, 15, Doorway.CASTLE.point(0.8, 2.6, -3.5), Watch.NOTHING, false);
        back("from before their face", new Doorway.Place(0, 1.6, 3), 180, 5, DOOR, Watch.NOTHING, true);

        s.section++;
        goes(0.5, 17, 180);
        pull("gate", Watch.FILM, "");

        s.section++;
        home();
        goes(0.5, 17, 180);
        pull("gate, every picture", Watch.SAMPLES, "");
        s.act("look", () -> {
            double largest = steps.stream().mapToDouble(d -> d).max().orElse(0), way = blocks.stream().mapToDouble(d -> d).sum();
            Scene.line("pull", "pictures", steps.size(), "apart", steps.stream().map(FlightPart::round).toList(), "blocks", blocks.stream().map(FlightPart::round).toList(), "crossing", FlightPart.round(crossing), "ms", (there - asked) / 1_000_000);
            Scene.fact("the pull: many pictures, and none goes a fifth of the way", steps.size() >= 8 && blocks.stream().allMatch(d -> d < way / 5), steps.size() + " pictures over " + FlightPart.round(way) + " blocks");
            Scene.fact("the pull: in the world within 0.7 s after it was asked for", (there - asked) / 1_000_000 < 700, (there - asked) / 1_000_000 + " ms, with the change of places");
            Scene.fact("the pull: from the castle into the world there is no larger step than on the way", crossing <= largest * 1.2, FlightPart.round(crossing) + ", the largest before it " + FlightPart.round(largest));
            Scene.fact("control: the castle at its beginning and the world are far apart", FlightPart.apart(begin, last) > largest * 1.2, FlightPart.round(FlightPart.apart(begin, last)));
            Scene.fact("the pull: no picture is black", darkest > 3, FlightPart.round(darkest));
        });

        s.section++;
        home();
        goes(6, 6, 30);
        pull("aside", Watch.FILM, "menu");

        s.section++;
        home();
        f.walk("out of the gate", 0.5, 26, 1);
        f.board();
        s.ticks(70);
        pull("boat", Watch.FILM, "");
    }

    // ---------------------------------------------------------------- the two ways

    private void pull(String what, Watch how, String open) {
        s.act("the menu", () -> { if (open.equals("menu")) Scene.key(256); });
        s.ticks(6);
        s.act("pull: " + what, () -> {
            if (open.equals("menu")) Scene.fact(what + ": the menu is open", Scene.onMenu(), MC.screen);
            begin(what, how);
            waits = FlightPart.door().view().player().position();
            Passage.in(() -> {
                called++;
                Scene.fact(what + ": at the call they stand in the door, with no page open", Doorway.CASTLE.within(MC.player.getEyePosition()) && MC.screen == null, MC.player.position() + ", " + MC.screen);
            });
        });
        s.until("in the world: " + what, 20, () -> !FlightPart.door().inCastle());
        s.ticks(10);
        s.act("look", () -> {
            watch = Watch.NOTHING;
            Scene.fact(what + ": it is told once, and the step is taken", called == 1, called);
            Scene.fact(what + ": they stand where they had waited, and look out of their own eyes", MC.player.position().distanceTo(waits) < 0.3 && FlightPart.isTheirs() && !(MC.player.getVehicle() instanceof Boat), MC.player.position() + " and " + waits + "; " + FlightPart.eyes());
            if (how == Watch.FILM) Scene.fact(what + ": its pictures", taken == PULL.length + 1, taken);
        });
    }

    private void back(String what, Doorway.Place from, float yaw, float pitch, Vec3 begins, Watch how, boolean key) {
        s.act("draw back: " + what, () -> {
            begin(what, how);
            Passage.out(new Passage.From(from, yaw, pitch), () -> { seen++; asked = System.nanoTime(); }, () -> { done++; there = System.nanoTime(); });
        });
        s.until("it is seen: " + what, 20, () -> seen > 0);
        if (key) s.act("press a key", () -> Scene.key(32));
        s.until("in the hall: " + what, 20, () -> done > 0);
        s.ticks(5);
        s.act("look", () -> {
            watch = Watch.NOTHING;
            double took = (there - asked) / 1e9;
            Scene.fact("back, " + what + ": it begins where it should", first != null && first.distanceTo(begins) < 0.1, first + " and " + begins);
            Scene.fact("back, " + what + ": each is told once, and the player has control", seen == 1 && done == 1 && MC.screen == null && FlightPart.isTheirs() && FlightPart.door().inCastle(), seen + " and " + done + "; " + FlightPart.eyes());
            if (how == Watch.NOTHING) Scene.fact("back, " + what + ": its time", key ? took < 0.6 : took > 1.1 && took < 1.5, took);
        });
    }

    private void begin(String what, Watch how) {
        name = what;
        watch = how;
        taken = called = seen = done = 0;
        asked = System.nanoTime();
        there = 0;
        went = false;
        first = eye = null;
        last = begin = null;
        crossing = 0;
        darkest = 255;
        steps.clear();
        blocks.clear();
    }

    // ---------------------------------------------------------------- between them

    private void opens() {
        s.until("the door is open", 300, () -> { s.repairs(); return FlightPart.door().state().stage() == Beyond.Stage.READY; });
        // it can be passed a second later
        s.ticks(60);
    }

    /** Back to the castle as always, and the same world behind the door again. */
    private void home() {
        s.act("leave the world", () -> {
            s.clear();
            MC.level.disconnect();
            MC.disconnect();
            Scene.title();
        });
        s.until("the castle is in view", 120, () -> Scene.is("Arrival"));
        s.until("the player is in the hall", 60, () -> MC.screen == null && FlightPart.door().inCastle());
        s.ticks(20);
        s.act("the same world again", () -> FlightPart.door().choose(new Beyond.Save(SAVE)));
        opens();
    }

    /** In steps that the castle's server takes for somebody who moves fast. */
    private void goes(double x, double z, float yaw) {
        s.until("at " + x + ", " + z, 10, () -> {
            double dx = x - MC.player.getX(), dz = z - MC.player.getZ(), far = Math.hypot(dx, dz), part = Math.min(1, 3 / Math.max(far, 1e-6));
            MC.player.setPos(MC.player.getX() + dx * part, MC.player.getY(), MC.player.getZ() + dz * part);
            MC.player.setYRot(yaw);
            return far < 0.01;
        });
        s.ticks(20);
        s.act("look", () -> Scene.fact("the player stands at " + x + ", " + z, Math.hypot(x - MC.player.getX(), z - MC.player.getZ()) < 0.5 && MC.player.onGround(), MC.player.position()));
    }

    // ---------------------------------------------------------------- picture by picture

    private void drawn() {
        Object now = now();
        String stage = now == null ? "" : String.valueOf(get(now, "stage"));
        boolean pulls = stage.equals("PULLED"), back = stage.equals("BACK");
        Vec3 at = MC.gameRenderer.getMainCamera().getPosition();
        if (back && first == null) first = at;
        boolean arrives = now == null && went;
        if (watch == Watch.FILM) {
            double[] when = back ? BACK : PULL;
            if ((pulls || back) && taken < when.length && (Double) get(now, "second") >= when[taken] * (back ? 1.2 : ((Pull) get(now, "pull")).seconds())) {
                Scene.shot(name.replace(' ', '-') + "-" + taken++);
                goesOn(now);
            } else if (arrives) {
                Scene.shot(name.replace(' ', '-') + "-" + taken++);
            }
        }
        if (watch == Watch.SAMPLES && (pulls || arrives)) {
            double[] g = FlightPart.grid();
            darkest = Math.min(darkest, FlightPart.mean(g));
            if (last == null) begin = g;
            else if (pulls) {
                steps.add(FlightPart.apart(last, g));
                blocks.add(eye.distanceTo(at));
            } else {
                crossing = FlightPart.apart(last, g);
                there = System.nanoTime();
            }
            last = g;
            eye = at;
            if (pulls) goesOn(now);
        }
        went = pulls || back;
    }

    /** What taking a picture costs is no time of the way. */
    private static void goesOn(Object now) {
        try {
            Field b = Passage.class.getDeclaredField("before");
            b.setAccessible(true);
            b.set(now, Util.getNanos());
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private static Object now() { return get(null, "now"); }
    private static Object get(Object o, String field) {
        try {
            Field x = Passage.class.getDeclaredField(field);
            x.setAccessible(true);
            return x.get(o);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
}
