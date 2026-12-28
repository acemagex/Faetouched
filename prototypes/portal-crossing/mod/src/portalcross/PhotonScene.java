package portalcross;

import com.google.gson.JsonObject;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXRuntime;
import com.lowdragmc.photon.client.fx.IEffectExecutor;
import com.lowdragmc.photon.client.gameobject.FXObject;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.data.EmissionSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.light.LightObject;
import com.mojang.blaze3d.platform.NativeImage;
import de.nick1st.imm_ptl.events.DimensionEvents;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import qouteall.imm_ptl.core.ClientWorldLoader;
import qouteall.imm_ptl.core.portal.Portal;

/**
 * Photon's effects beside Immersive Portals. The effect is one still green spot, so two pictures of it can be compared:
 * each is taken with it and again just after it has ended, and only the difference is written. check-photon.js judges.
 */
final class PhotonScene {

    private static final double EYES = 101.62;
    /** Parts of the picture, in hundredths: left, right, top, bottom. The middle lies wholly inside the portal, the side holds a spot at x 3.4. */
    private static final int[] MIDDLE = {40, 60, 35, 65}, SIDE = {3, 18, 35, 65}, ALL = {0, 100, 0, 100};

    private final PortalCross cross;
    private FXRuntime playing, other;
    private double[] before;
    private int glErrors;

    static void add(final PortalCross cross) {
        new PhotonScene(cross).script();
    }

    private PhotonScene(final PortalCross cross) {
        this.cross = cross;
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, e -> {
            while (GL11.glGetError() != GL11.GL_NO_ERROR) glErrors++;
        });
    }

    private void script() {
        final boolean whole = !Boolean.getBoolean("portalcross.short");
        cross.client(() -> Minecraft.getInstance().options.hideGui = true);
        part("own", () -> dot(own(), 0.5, 3.5, 1));
        if (whole) wallAndLight("");
        underShaders(whole);
        part("through", () -> dot(nether(), 0.5, 7.5, 2));
        if (!whole) return;
        cross.client(() -> other = dot(own(), 3.4, 3.5, 1));
        cross.ticks(12);
        // the spot beside the portal stays for both pictures, so the middle changes only by the one inside it
        part("both", () -> dot(nether(), 0.5, 7.5, 2));
        cross.client(() -> other.destroy(true));
        part("behind", () -> dot(own(), 0.5, 7.5, 2));
        crossing();
        cross.walk(180, 45);
        ended();
    }

    /** An effect of the far world is still the same one, and still seen, when the player has walked to it. */
    private void crossing() {
        cross.client(() -> playing = dot(nether(), 0.5, 7.5, 2));
        cross.walk(0, 60);
        cross.command("execute in minecraft:the_nether run tp @s 0.5 100 11.0 180 0");
        cross.ticks(30);
        picturesOf("crossed");
    }

    private void wallAndLight(final String shaders) {
        cross.command("execute in minecraft:overworld run fill -5 100 2 5 106 2 minecraft:stone");
        cross.ticks(20);
        part("wall" + shaders, () -> dot(own(), 0.5, 3.5, 1));
        cross.command("execute in minecraft:overworld run fill -5 100 2 5 106 2 minecraft:air");
        cross.ticks(20);
        part("light" + shaders, () -> play(own(), new LightObject(), 0.5, 2.5));
    }

    /**
     * The same with the pack's shader pack, first without a portal, then beside one, which stays. Immersive Portals then
     * lays each portal over the finished picture, and so over an effect in front of it: that part is only looked at.
     */
    private void underShaders(final boolean whole) {
        cross.client(() -> shaders(true));
        cross.ticks(100);
        part("own-shaders", () -> dot(own(), 0.5, 3.5, 1));
        if (whole) wallAndLight("-shaders");
        cross.needPortal();
        part("beside-shaders", () -> dot(own(), 3.4, 3.5, 1));
        part("front-shaders", () -> dot(own(), 0.5, 3.5, 1));
        part("through-shaders", () -> dot(nether(), 0.5, 7.5, 2));
        part("behind-shaders", () -> dot(own(), 0.5, 7.5, 2));
        cross.client(() -> shaders(false));
        cross.ticks(40);
    }

    /** By name, so that the test mod also loads without Iris. */
    private static void shaders(final boolean on) {
        try {
            final Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            final Object iris = api.getMethod("getInstance").invoke(null), config = api.getMethod("getConfig").invoke(iris);
            Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, on);
            if ((boolean) api.getMethod("isShaderPackInUse").invoke(iris) != on) throw new IllegalStateException("the shader pack is not " + (on ? "on" : "off"));
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The far world ends while the player is at home: its effects are gone from the engine, the player's own stay. */
    private void ended() {
        final int[] counted = new int[2];
        cross.client(() -> {
            playing = dot(nether(), 0.5, 7.5, 2);
            other = dot(own(), 3.4, 3.5, 1);
        });
        cross.ticks(10);
        cross.server(() -> {
            for (final ServerLevel l : PortalCross.server().getAllLevels()) {
                for (final Portal p : l.getEntitiesOfClass(Portal.class, PortalCross.player().getBoundingBox().inflate(64))) p.discard();
            }
        });
        cross.ticks(100);
        cross.client(() -> {
            counted[0] = effectsIn(Level.NETHER);
            // the list of what is left, as it comes from a server that has removed a dimension
            NeoForge.EVENT_BUS.post(new DimensionEvents.CLIENT_DIMENSION_UPDATE_EVENT(List.of(Level.OVERWORLD, Level.END)));
            counted[1] = effectsIn(Level.NETHER);
            final JsonObject o = row("ended");
            o.addProperty("held", counted[0]);
            o.addProperty("left", counted[1]);
            o.addProperty("own", effectsIn(Level.OVERWORLD));
            PortalCross.line(o);
        });
        cross.ticks(20);
    }

    // ---- one part: with the effect, without it, the difference ---------------------------------------------------

    private void part(final String name, final Supplier<FXRuntime> effect) {
        cross.client(() -> {
            glErrors = 0;
            playing = effect.get();
        });
        cross.ticks(12);
        picturesOf(name);
    }

    private void picturesOf(final String name) {
        final JsonObject[] o = new JsonObject[1];
        cross.client(() -> {
            before = picture(name);
            o[0] = row(name);
            o[0].addProperty("alive", playing.isAlive() && playing.isValid());
            o[0].addProperty("sideNow", Math.round(before[1] * 100) / 100.0);
            playing.destroy(true);
        });
        cross.ticks(8);
        cross.client(() -> {
            final double[] after = picture(name + "-without");
            final String[] what = {"middle", "side", "light"};
            for (int i = 0; i < what.length; i++) o[0].addProperty(what[i], Math.round((before[i] - after[i]) * 100) / 100.0);
            PortalCross.line(o[0]);
        });
    }

    private JsonObject row(final String name) {
        final JsonObject o = new JsonObject();
        o.addProperty("part", "photon " + name);
        o.addProperty("client", PortalCross.name(Minecraft.getInstance().level));
        o.addProperty("glErrors", glErrors);
        return o;
    }

    /** How green the middle and the side are, and how light the whole picture is, each 0 to 255. */
    private static double[] picture(final String name) {
        final Path to = Path.of("shots", name + ".png");
        try (NativeImage img = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            Files.createDirectories(to.getParent());
            img.writeToFile(to);
            return new double[] {mean(img, MIDDLE, true), mean(img, SIDE, true), mean(img, ALL, false)};
        } catch (final IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static double mean(final NativeImage img, final int[] part, final boolean green) {
        final int w = img.getWidth(), h = img.getHeight();
        double sum = 0;
        int n = 0;
        for (int x = w * part[0] / 100; x < w * part[1] / 100; x += 2) {
            for (int y = h * part[2] / 100; y < h * part[3] / 100; y += 2) {
                final int abgr = img.getPixelRGBA(x, y), r = abgr & 0xFF, g = abgr >> 8 & 0xFF, b = abgr >> 16 & 0xFF;
                sum += green ? g - (r + b) / 2.0 : (r + g + b) / 3.0;
                n++;
            }
        }
        return sum / n;
    }

    // ---- the effects ------------------------------------------------------------------------------------------------

    private static ClientLevel own() {
        return Minecraft.getInstance().level;
    }

    private static ClientLevel nether() {
        return ClientWorldLoader.getWorld(Level.NETHER);
    }

    /** One particle that neither moves nor fades, in vanilla's round glow. Too dim for bloom. */
    private static FXRuntime dot(final ClientLevel level, final double x, final double z, final float size) {
        final ParticleEmitter e = new ParticleEmitter();
        e.setName("Dot");
        e.config.setLooping(false);
        e.config.setDuration(4000);
        e.config.setStartLifetime(NumberFunction.constant(4000));
        e.config.setStartSpeed(NumberFunction.constant(0));
        e.config.setStartSize(new NumberFunction3(size, size, size));
        e.config.setStartColor(NumberFunction.color(0xFF209020));
        e.config.emission.setEmissionRate(NumberFunction.constant(0));
        final EmissionSetting.Burst one = new EmissionSetting.Burst();
        one.setCount(NumberFunction.constant(1));
        e.config.emission.getBursts().add(one);
        final Sphere sphere = new Sphere();
        sphere.setRadius(0.001F);
        e.config.shape.setShape(sphere);
        final MaterialSetting glow = new MaterialSetting(new TextureMaterial(ResourceLocation.withDefaultNamespace("textures/particle/glow.png")));
        // without CUSTOM a slot follows its material, and what is set here is passed over in silence
        glow.setRenderStateSource(MaterialSetting.RenderStateSource.CUSTOM);
        final BlendMode add = BlendMode.Preset.ADDITIVE.create(), blend = glow.getBlendMode();
        blend.setSrcColorFactor(add.getSrcColorFactor());
        blend.setDstColorFactor(add.getDstColorFactor());
        blend.setSrcAlphaFactor(add.getSrcAlphaFactor());
        blend.setDstAlphaFactor(add.getDstAlphaFactor());
        e.config.renderer.getMaterials().clear();
        e.config.renderer.getMaterials().add(glow);
        return play(level, e, x, z);
    }

    private static FXRuntime play(final ClientLevel level, final IFXObject object, final double x, final double z) {
        final FX fx = new FX();
        fx.getFxData().objects().add(object);
        final FXRuntime runtime = fx.createRuntime();
        runtime.getRoot().updatePos(new Vector3f((float) x, (float) EYES, (float) z));
        runtime.emit((IEffectExecutor) () -> level);
        return runtime;
    }

    /** What the particle engine holds, ticked or not. */
    private static int effectsIn(final ResourceKey<Level> dimension) {
        int n = 0;
        try {
            for (final String name : List.of("particles", "particlesToAdd")) {
                final Field f = ParticleEngine.class.getDeclaredField(name);
                f.setAccessible(true);
                final Object held = f.get(Minecraft.getInstance().particleEngine);
                final Collection<?> queues = held instanceof Map<?, ?> m ? m.values() : List.of(held);
                for (final Object queue : queues) {
                    for (final Object p : (Collection<?>) queue) if (p instanceof final FXObject o && o.getLevel() != null && o.getLevel().dimension() == dimension) n++;
                }
            }
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return n;
    }
}
