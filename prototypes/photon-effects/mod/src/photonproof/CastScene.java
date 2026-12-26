package photonproof;

import com.google.gson.JsonObject;
import com.lowdragmc.photon.client.gameobject.light.LightObject;
import net.minecraft.world.phys.Vec3;
import photonproof.MomentObject.Moment;

/** The saved text played as a cast in the world: its moments one after another, in two gems, and once under a small cap. */
final class CastScene {

    private static final int WOOD = 0xC98A4B;
    private static final Vec3 HAND = new Vec3(0.5, -58.5, 5), HIT = new Vec3(0.5, -58.5, 6);

    private static SpellEffect bolt;
    private static SpellEffect.Playing now;
    private static double[] empty;

    static void add(final Driver d) {
        d.client(() -> {
            // alone, without the editor's scene before it, the file is made here
            if (!EditorScene.TEXT.exists()) SpellProject.TYPE.saveProjectToFile(Bolt.fill(new SpellProject()), EditorScene.TEXT);
            bolt = new SpellEffect(SpellProject.read(EditorScene.TEXT));
            Driver.check("the file splits into six moments", bolt.moments().size() == 6);
            empty = Driver.shot("4-empty");
        });
        cast(d, "violet", 0x9B4DFF);
        d.client(() -> {
            Driver.check("every spell colour was given the cast's", bolt.filled == Bolt.COLOURS);
            Driver.check("nothing of ours is left in what Photon plays", !bolt.leftOver);
        });
        cast(d, "green", 0x35D07F);
        // a zone three times as wide: the area grows, the sprites keep their size
        d.client(() -> now = bolt.play(Moment.linger, 0x9B4DFF, WOOD, 4000, HIT, 3F));
        d.ticks(30);
        d.client(() -> {
            tell("violet, 3 wide", "linger", Driver.shot("5-violet-linger-wide"));
            now.letGo();
        });
        d.ticks(30);
        // the same linger, at most 20
        d.client(() -> now = bolt.play(Moment.linger, 0x9B4DFF, WOOD, 20, HIT, 1F));
        d.ticks(30);
        d.client(() -> {
            tell("capped at 20", "linger", null);
            Driver.check("the cap holds", now.particles() > 0 && now.particles() <= 20);
            now.letGo();
        });
        d.ticks(30);
    }

    private static void cast(final Driver d, final String gem, final int argb) {
        moment(d, gem, argb, Moment.charge, HAND, 20, true);
        moment(d, gem, argb, Moment.release, HAND, 3, false);
        d.client(() -> now = bolt.play(Moment.flight, argb, WOOD, 4000, new Vec3(-3, -58.5, 6), 1F));
        for (int i = 1; i <= 12; i++) {
            final double x = -3 + i * 0.35;
            d.client(() -> now.move(new Vec3(x, -58.5, 6)));
        }
        d.client(() -> {
            tell(gem, "flight", Driver.shot("5-" + gem + "-flight"));
            now.runtime.objects.values().forEach(o -> {
                if (o instanceof final LightObject l) Driver.check("the light flies in " + gem, (l.config.getColor().get(1F, () -> 0F).intValue() & 0xFFFFFF) == argb);
            });
            now.letGo();
        });
        d.ticks(16);
        d.client(() -> Driver.check("a flight let go is gone when its sprites are", now.particles() == 0));
        moment(d, gem, argb, Moment.impact, HIT, 4, false);
        moment(d, gem, argb, Moment.linger, HIT, 30, true);
        moment(d, gem, argb, Moment.fade, HIT, 6, false);
    }

    private static void moment(final Driver d, final String gem, final int argb, final Moment m, final Vec3 at, final int look, final boolean lasts) {
        d.client(() -> now = bolt.play(m, argb, WOOD, 4000, at, 1F));
        d.ticks(look);
        d.client(() -> {
            tell(gem, m.name(), Driver.shot("5-" + gem + "-" + m));
            Driver.check(gem + " " + m + " draws", now.particles() > 0);
            if (lasts) now.letGo();
        });
        d.ticks(32);
    }

    private static void tell(final String gem, final String moment, final double[] seen) {
        final JsonObject o = new JsonObject();
        o.addProperty("cast", gem);
        o.addProperty("moment", moment);
        o.addProperty("particles", now.particles());
        // how much red, green and blue the effect added to the empty scene
        if (seen != null) o.add("added", Driver.rounded(seen[0] - empty[0], seen[1] - empty[1], seen[2] - empty[2]));
        Driver.say(o);
    }

    private CastScene() {
    }
}
