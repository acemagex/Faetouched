package wicketlook;

import com.mojang.blaze3d.platform.NativeImage;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.flight.Passage;
import dev.acemagex.wicket.client.flight.View;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.flight.Pull;
import dev.acemagex.wicket.flight.Way;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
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
    /** So many pictures of the player's own eyes are looked at after the way back. */
    private static final int AFTER = 30;
    private static final Vec3 DOOR = new Vec3(0.5, 102.62, -0.5);

    private enum Watch { NOTHING, FILM, SAMPLES }

    private final Scene s;
    private final FlightPart f;
    private Watch watch = Watch.NOTHING;
    private String name = "";
    private int taken, called, seen, done;
    /** When it was asked for, when they stood in the door, and when the first picture of the world was there. */
    private long asked, door, there;
    private boolean went;
    private Vec3 waits, first;
    private double[] last, begin;
    /** From the last picture of the castle to the first of the world, and from that one to the next. */
    private double crossing, settles, darkest;
    private final List<Double> steps = new ArrayList<>(), blocks = new ArrayList<>();
    /** The way back, picture by picture: how far apart, and when. Those after 10 are the player's own eyes. */
    private final List<double[]> way = new ArrayList<>();
    private int after;
    private final Map<String, NativeImage> kept = new HashMap<>();
    private double largest;
    private NativeImage before;
    /** The world as its player saw it last, how still it stands there, and how the way back begins with the hall's field of view. */
    private double[] world, still, wrong;
    private Passage.From from;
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
            // or the castle ends as the player goes into the world, and the lent one can't be started again
            Scene.keep("ALWAYS");
            s.clear();
            // the sun stands still: pictures of this world are compared that lie minutes apart
            GameRules r = new GameRules();
            r.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            r.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            LevelSettings l = new LevelSettings(SAVE, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, r, WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel(SAVE, l, new WorldOptions(7, false, false), WorldPresets::createNormalWorldDimensions, null);
        });
        opens();

        s.section++;
        stands();
        back("back", new Doorway.Place(0, 1.62, 0), 0, 10, DOOR, Watch.FILM, false);
        back("from behind the player", new Doorway.Place(0.8, 2.6, -3.5), 10, 15, Doorway.CASTLE.point(0.8, 2.6, -3.5), Watch.NOTHING, false);
        back("from before their face", new Doorway.Place(0, 1.6, 3), 180, 5, DOOR, Watch.NOTHING, true);

        s.section++;
        goes(0.5, 17, 180);
        pull("gate", Watch.FILM, "");
        lastSight();

        s.section++;
        home();
        asTheyLeft();
        // after a halt the game shows a flying player's wider view all at once, and the world's first two pictures are compared
        s.act("they land", () -> {
            LocalPlayer p = FlightPart.door().view().player();
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            // nobody falls while they wait
            p.setPos(p.getX(), Math.floor(p.getY()), p.getZ());
        });
        goes(0.5, 17, 180);
        pull("gate, every picture", Watch.SAMPLES, "");
        s.act("look", () -> {
            double largest = steps.stream().mapToDouble(d -> d).max().orElse(0), way = blocks.stream().mapToDouble(d -> d).sum();
            Scene.line("pull", "pictures", steps.size(), "apart", steps.stream().map(FlightPart::round).toList(), "blocks", blocks.stream().map(FlightPart::round).toList(), "crossing", FlightPart.round(crossing), "ms", (there - asked) / 1_000_000);
            Scene.fact("the pull: many pictures, and none goes a fifth of the way", steps.size() >= 8 && blocks.stream().allMatch(d -> d < way / 5), steps.size() + " pictures over " + FlightPart.round(way) + " blocks");
            Scene.fact("the pull: the world's first picture is whole, as the next one shows", settles >= 0 && settles < 3, FlightPart.round(settles));
            Scene.fact("the pull: from the castle into the world there is no larger step than on the way", crossing <= largest * 1.2, FlightPart.round(crossing) + ", the largest before it " + FlightPart.round(largest));
            Scene.fact("control: the castle at its beginning and the world are far apart", FlightPart.apart(begin, last) > largest * 1.2, FlightPart.round(FlightPart.apart(begin, last)));
            Scene.fact("the pull: no picture is black", darkest > 3, FlightPart.round(darkest));
        });

        s.section++;
        home();
        goes(0.5, 17, 180);
        pull("gate, unwatched", Watch.NOTHING, "");
        s.act("look", () -> {
            Scene.fact("the pull: at the door within half a second after it was asked for", door > asked && (door - asked) / 1_000_000 < 500, (door - asked) / 1_000_000 + " ms");
            // the step into the world is not the pull's, and in the whole pack it takes its time
            Scene.line("known", "from the door to the world's first picture", true, "ms", (there - door) / 1_000_000);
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
                door = System.nanoTime();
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
        back(what, () -> new Passage.From(from, yaw, pitch, 0), begins, how, key);
    }

    private void back(String what, Supplier<Passage.From> from, Vec3 begins, Watch how, boolean key) {
        s.act("draw back: " + what, () -> {
            begin(what, how);
            Passage.out(from.get(), () -> { seen++; asked = System.nanoTime(); }, () -> { done++; there = System.nanoTime(); });
        });
        s.until("it is seen: " + what, 20, () -> seen > 0);
        if (key) s.act("press a key", () -> Scene.key(32));
        s.until("in the hall: " + what, 20, () -> done > 0);
        s.ticks(5);
        s.until("the pictures after it", 20, () -> how != Watch.SAMPLES || after > AFTER);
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
        door = there = 0;
        went = false;
        first = eye = null;
        last = begin = null;
        crossing = 0;
        settles = -1;
        darkest = 255;
        steps.clear();
        blocks.clear();
        way.clear();
        after = 0;
        largest = 0;
    }

    // ---------------------------------------------------------------- the world and its picture in the door

    /** Where the eye has gone back a tenth of a block the doorway begins to cut away what lies before it. Nothing else may change there. */
    private void stands() {
        double[] far = {0.02, 0.07, 0.13, 0.18};
        List<double[]> pictures = new ArrayList<>();
        for (double d : far) {
            s.act("the eye " + d + " before the door", () -> {
                Vec3 v = Doorway.CASTLE.point(0, 1.62, -d);
                View.set(new Way.Eye(v.x, v.y, v.z, Doorway.CASTLE.yaw(), 0), 0, 1);
            });
            s.ticks(20);
            s.act("look", () -> {
                pictures.add(FlightPart.grid());
                Scene.shot("stands-" + d);
            });
        }
        s.act("look", () -> {
            View.free();
            double[] near = FlightPart.pair(pictures.get(0), pictures.get(1)), at = FlightPart.pair(pictures.get(1), pictures.get(2)), on = FlightPart.pair(pictures.get(2), pictures.get(3));
            boolean holds = at[1] <= 2 + 2 * Math.max(near[1], on[1]);
            String told = "before it " + FlightPart.both(near) + ", there " + FlightPart.both(at) + ", behind it " + FlightPart.both(on);
            // without Immersive Portals a shader pack's air is wrong in the door: known, and the pack has it
            if (Scene.PART.equals("passage-shaders")) Scene.line("known", "the land in the door stays as it is where the cutting begins", holds, "detail", told);
            else Scene.fact("the land in the door stays as it is where the cutting begins", holds, told);
        });
    }

    /** As the lobby keeps it: from the player's own eyes, without the hand and the game's signs. They fly, so they see more than somebody in the hall. */
    private void lastSight() {
        s.act("they fly", () -> { MC.player.getAbilities().flying = true; MC.player.setPos(MC.player.position().add(0, 0.6, 0)); MC.player.onUpdateAbilities(); MC.options.hideGui = true; });
        s.ticks(60);
        s.act("the world", () -> world = FlightPart.grid());
        s.ticks(40);
        s.act("its last sight", () -> {
            Scene.shot("left-0-world");
            still = FlightPart.pair(world, world = FlightPart.grid());
            from = Passage.From.of(MC.player.getPosition(1), MC.player.getViewYRot(1), MC.gameRenderer.getMainCamera());
            MC.options.hideGui = false;
            Scene.fact("they see more of the world than somebody in the hall", from.field() > MC.options.fov().get() + 5, from);
        });
    }

    private void asTheyLeft() {
        back("as in the hall", () -> new Passage.From(from.at(), from.yaw(), from.pitch(), 0), DOOR, Watch.SAMPLES, false);
        s.act("look", () -> wrong = FlightPart.pair(world, begin));
        s.ticks(20);
        back("as they left", () -> from, DOOR, Watch.SAMPLES, false);
        s.act("look", () -> {
            double[] same = FlightPart.pair(world, begin), cut = FlightPart.cut(way);
            String told = FlightPart.both(same) + ", the world and itself two seconds later " + FlightPart.both(still) + ", with the hall's field of view " + FlightPart.both(wrong);
            Scene.line("back", "pictures", way.size(), "apart", way.stream().map(FlightPart::told).toList());
            Scene.fact("the way back begins with the world as it was seen last", same[0] <= 2 + 2 * still[0] && same[1] <= 6 + 2 * still[1], told);
            Scene.fact("control: with the hall's field of view it doesn't", wrong[0] > same[0] * 1.5, told);
            Scene.fact("the way back: no cut, at its end neither", cut == null, way.size() + " steps, the largest " + FlightPart.largest(way) + (cut == null ? "" : ", a cut " + FlightPart.told(cut)));
        });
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
        if (arrives) there = System.nanoTime();
        // the picture after the world's first
        if (watch == Watch.SAMPLES && now == null && !went && crossing > 0 && settles < 0) {
            try (NativeImage one = before; NativeImage two = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
                settles = FlightPart.apart(last, FlightPart.grid(two));
                one.writeToFile(Path.of("wicketlook/shots", "world-0.png"));
                two.writeToFile(Path.of("wicketlook/shots", "world-1.png"));
            } catch (IOException x) { throw new IllegalStateException(x); }
            before = null;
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
                before = Screenshot.takeScreenshot(MC.getMainRenderTarget());
            }
            last = g;
            eye = at;
            if (pulls) goesOn(now);
        }
        if (watch == Watch.SAMPLES && (back || done > 0 && MC.screen == null && after++ <= AFTER)) goesBack(back ? now : null);
        went = pulls || back;
    }

    /** The first picture, and the two about the largest step, are written down once the way is over: writing one takes longer than ten pictures. */
    private void goesBack(Object now) {
        NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget());
        double[] g = FlightPart.grid(i);
        String n = name.replace(' ', '-');
        if (begin == null) {
            begin = g;
            keep(n + "-first", i);
        } else {
            double d = FlightPart.apart(last, g);
            way.add(new double[] {d, now != null ? (Double) get(now, "second") : 10 + after / 60.0});
            if (d > largest) {
                largest = d;
                keep(n + "-largest-0", before);
                keep(n + "-largest-1", i);
            }
        }
        last = g;
        if (before != null && !kept.containsValue(before)) before.close();
        before = i;
        if (now != null) { goesOn(now); return; }
        if (after <= AFTER) return;
        kept.forEach((k, p) -> { try { p.writeToFile(Path.of("wicketlook/shots", k + ".png")); } catch (IOException x) { throw new IllegalStateException(x); } });
        if (!kept.containsValue(before)) before.close();
        kept.values().stream().distinct().forEach(NativeImage::close);
        kept.clear();
        before = null;
    }

    private void keep(String as, NativeImage i) {
        NativeImage old = kept.put(as, i);
        if (old != null && old != i && old != before && !kept.containsValue(old)) old.close();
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
