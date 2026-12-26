package photonproof;

import com.google.gson.JsonObject;
import com.lowdragmc.photon.client.fx.FXRuntime;
import com.lowdragmc.photon.client.gameobject.light.LightObject;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.EffectRun;
import dev.acemagex.heddle.api.client.ClientEffectHandle;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.client.effect.SpellHook;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Heddle's own player of spell files (0.28.0): the bolt saved into a live folder and played as a mod plays any effect, by its ID
 * through Heddle's effect slot. Nothing here calls Photon to play.
 */
final class PlayerScene {

    private static final Path LIVE = Path.of("kubejs/assets/proof/heddle_effects");
    private static final Vec3 HAND = new Vec3(0.5, -58.5, 5), HIT = new Vec3(0.5, -58.5, 6), LEFT = new Vec3(-2.5, -58.5, 6), RIGHT = new Vec3(3.5, -58.5, 6);
    private static final int VIOLET = 0xFF9B4DFF, GREEN = 0xFF35D07F, WOOD = 0xFFC98A4B;

    private static double[] empty;
    private static ClientEffectHandle held;

    static void add(final Driver d) {
        d.client(() -> {
            Files.createDirectories(LIVE);
            save("bolt", bolt());
            final CompoundTag newer = bolt();
            newer.getCompound("meta").putInt("version_num", 99);
            save("newer", newer);
            final CompoundTag strange = bolt();
            for (final Tag t : objects(strange)) if (!((CompoundTag) t).getString("type").equals("spell_moment")) ((CompoundTag) t).putString("type", "photon_of_tomorrow");
            save("strange", strange);
            Files.writeString(LIVE.resolve("broken.spellfx"), "{ data: { fx: ");
            empty = Driver.shot("7-empty");
        });
        d.command("heddle effects live on");
        d.ticks(60);
        d.client(() -> {
            final Map<?, ?> files = (Map<?, ?>) call(spells(), "files"), not = (Map<?, ?>) call(spells(), "unplayable");
            Driver.check("the bolt is read from the live folder", files.containsKey(id("bolt")));
            Driver.check("a file of a newer Photon is refused, with why", String.valueOf(not.get(id("newer"))).contains("newer Photon"));
            Driver.check("half a file is told in the chat", chat("broken"));
        });
        cast(d, "violet", VIOLET);
        cast(d, "green", GREEN);
        // between two points, made one block long and stretched to six
        d.client(() -> HeddleClientApi.effects().play(EffectRun.between(call("bolt/flight", LEFT, VIOLET, 1), new Anchor.Point(Minecraft.getInstance().level.dimension(), RIGHT, Optional.empty()))));
        d.ticks(10);
        d.client(() -> {
            tell("line", Driver.shot("7-line"));
            final FXRuntime r = runtime();
            Driver.check("a line is as long as the two points are apart", Math.abs(r.getRoot().transform().scale().y - 6) < 0.01);
            Driver.check("a line points from one to the other", r.getRoot().transform().rotation().transform(new org.joml.Vector3f(0, 1, 0)).distance(1, 0, 0) < 0.01);
        });
        gone(d, "the line");
        // a wind-up made for 40 ticks, cast in 20
        d.client(() -> held = HeddleClientApi.effects().start(EffectRun.timed(call("bolt/charge", HAND, VIOLET, 1), 20)));
        d.ticks(5);
        d.client(() -> Driver.check("a wind-up made for 40 ticks goes twice as fast in one of 20", Math.abs((float) field(runtime(), "rate") - 2) < 0.15));
        gone(d, "the wind-up");
        // wide, and let go by hand: its fade comes by itself
        d.client(() -> held = HeddleClientApi.effects().start(EffectRun.timed(call("bolt/linger", HIT, VIOLET, 3), 1200)));
        d.ticks(30);
        d.client(() -> {
            tell("linger, 3 wide", Driver.shot("7-wide"));
            Driver.check("the moment's own most holds", sprites() > 0 && sprites() <= 200);
        });
        // the game throws every particle away at a reload
        d.client(() -> Minecraft.getInstance().reloadResourcePacks());
        d.ticks(40);
        d.client(() -> {
            Driver.check("a held moment is there again after a resource reload", sprites() > 0);
            held.stop();
        });
        d.ticks(3);
        d.client(() -> Driver.check("its fade follows by itself", runs().stream().anyMatch(r -> String.valueOf(call(field(r, "ask"), "moment")).contains("FADE"))));
        gone(d, "the zone and its fade");
        // what can't be played: the plain mark in the cast's colour, and words
        mark(d, "newer", VIOLET);
        mark(d, "strange", GREEN);
        mark(d, "nowhere", VIOLET);
        // a light widens with its effect
        d.client(() -> held = HeddleClientApi.effects().start(EffectRun.timed(call("bolt/flight", HIT, GREEN, 3), 60)));
        d.ticks(5);
        d.client(() -> runtime().objects.values().forEach(o -> {
            if (o instanceof final LightObject l) {
                final float now = l.runtime().range.get().getFloat(0, () -> 0.5F), own = l.config.getRange().getFloat(0, () -> 0.5F);
                Driver.check("a light reaches three times as far at three times the size", Math.abs(now - 3 * own) < 0.05F * own);
            }
        }));
        gone(d, "a flight with a light");
        d.command("heddle effects list");
        d.command("heddle effects cost proof:bolt");
        d.command("heddle effects preview proof:bolt");
        d.client(() -> Minecraft.getInstance().options.hideGui = false);
        d.ticks(45);
        d.client(() -> Driver.shot("7-preview"));
        d.command("heddle effects stop");
        d.client(() -> Minecraft.getInstance().options.hideGui = true);
        gone(d, "the preview");
    }

    private static void cast(final Driver d, final String gem, final int argb) {
        for (final String m : new String[]{"charge", "release", "flight", "impact", "linger", "fade"}) {
            final boolean lasts = m.equals("charge") || m.equals("flight") || m.equals("linger");
            final EffectCall at = call("bolt/" + m, m.equals("charge") || m.equals("release") ? HAND : HIT, argb, 1);
            d.client(() -> {
                if (lasts) held = HeddleClientApi.effects().start(EffectRun.timed(at, 25));
                else HeddleClientApi.effects().play(at);
            });
            d.ticks(lasts ? 18 : 4);
            d.client(() -> {
                final double[] seen = Driver.shot("7-" + gem + "-" + m);
                tell(gem + " " + m, seen);
                Driver.check(gem + " " + m + " is Photon's, and is seen", sprites() > 0 && seen[0] + seen[1] + seen[2] > empty[0] + empty[1] + empty[2] + 0.05);
                // a wind-up and a fade are in the wood's colour
                if (!m.equals("charge") && !m.equals("fade")) Driver.check(gem + " " + m + " is " + gem, argb == GREEN ? seen[1] - empty[1] > seen[2] - empty[2] : seen[2] - empty[2] > seen[1] - empty[1]);
            });
            gone(d, gem + " " + m);
        }
    }

    private static void mark(final Driver d, final String file, final int argb) {
        d.client(() -> HeddleClientApi.effects().play(call(file + "/impact", HIT, argb, 1)));
        d.ticks(3);
        d.client(() -> {
            final double[] seen = Driver.shot("7-mark-" + file);
            tell("mark for " + file, seen);
            Driver.check(file + ": the plain mark shows, in the cast's colour", runs().stream().anyMatch(r -> (boolean) field(r, "mark"))
                    && (argb == GREEN ? seen[1] - empty[1] > seen[2] - empty[2] : seen[2] - empty[2] > seen[1] - empty[1]) && seen[0] + seen[1] + seen[2] > empty[0] + empty[1] + empty[2] + 0.05);
            Driver.check(file + ": the chat says why", chat("proof:" + file + " can't be played"));
        });
        gone(d, "the mark for " + file);
    }

    /** Nothing of a run may stay behind: a run kept is a leak in every fight. */
    private static void gone(final Driver d, final String what) {
        final int[] waited = {0};
        d.until(() -> runs().isEmpty() || ++waited[0] > 160);
        d.client(() -> Driver.check(what + " is gone when it is over", runs().isEmpty()));
    }

    // ---- the files --------------------------------------------------------------------------------------------------

    /** The bolt as the editor saves it, with a length for its wind-up, which the proof's own moment has no field for. */
    private static CompoundTag bolt() throws Exception {
        final java.io.File f = new java.io.File("bolt.spellfx");
        if (!f.exists()) SpellProject.TYPE.saveProjectToFile(Bolt.fill(new SpellProject()), f);
        final CompoundTag tag = SpellProject.read(f);
        for (final Tag t : objects(tag)) {
            final CompoundTag data = ((CompoundTag) t).getCompound("data");
            if (data.getString("moment").equals("charge")) data.putInt("length", 40);
        }
        return tag;
    }

    private static ListTag objects(final CompoundTag project) {
        return project.getCompound("data").getCompound("fx").getCompound("fxData").getList("fxObjects", Tag.TAG_COMPOUND);
    }

    private static void save(final String name, final CompoundTag project) throws Exception {
        Files.writeString(LIVE.resolve(name + ".spellfx"), project.toString());
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("proof", path);
    }

    private static EffectCall call(final String path, final Vec3 at, final int gem, final float scale) {
        return EffectCall.at(id(path), new Anchor.Point(Minecraft.getInstance().level.dimension(), at, Optional.empty())).withColour(gem).withSecond(WOOD).withScale(scale);
    }

    // ---- looks inside Heddle, which has no API for them --------------------------------------------------------------

    private static Object layered() {
        return call(HeddleClientApi.effects(), "layered");
    }

    private static Object spells() {
        return call(layered(), "spells");
    }

    private static List<?> runs() {
        return (List<?>) field(layered(), "runs");
    }

    private static int sprites() {
        return runs().stream().map(r -> (SpellHook.Played) field(r, "spell")).filter(java.util.Objects::nonNull).mapToInt(SpellHook.Played::sprites).sum();
    }

    private static FXRuntime runtime() {
        return (FXRuntime) field(runs().stream().map(r -> field(r, "spell")).filter(java.util.Objects::nonNull).findFirst().orElseThrow(), "runtime");
    }

    private static boolean chat(final String part) {
        final List<?> said = (List<?>) field(Minecraft.getInstance().gui.getChat(), "allMessages");
        return said.stream().anyMatch(m -> ((net.minecraft.client.GuiMessage) m).content().getString().contains(part));
    }

    private static Object field(final Object of, final String name) {
        for (Class<?> c = of.getClass(); c != null; c = c.getSuperclass()) {
            try {
                final Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(of);
            } catch (final NoSuchFieldException e) {
                // a class above has it
            } catch (final ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("no " + name + " in " + of.getClass());
    }

    private static Object call(final Object of, final String name) {
        try {
            final Method m = of.getClass().getDeclaredMethod(name);
            m.setAccessible(true);
            return m.invoke(of);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void tell(final String what, final double[] seen) {
        final JsonObject o = new JsonObject();
        o.addProperty("played", what);
        o.addProperty("particles", sprites());
        o.add("added", Driver.rounded(seen[0] - empty[0], seen[1] - empty[1], seen[2] - empty[2]));
        Driver.say(o);
    }

    private PlayerScene() {
    }
}
