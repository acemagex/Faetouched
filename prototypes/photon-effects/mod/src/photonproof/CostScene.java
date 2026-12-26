package photonproof;

import com.google.gson.JsonObject;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXRuntime;
import com.lowdragmc.photon.client.fx.IEffectExecutor;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.Emitter;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import dev.acemagex.gobo.client.SpellColour;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.EffectRun;
import dev.acemagex.heddle.api.client.ClientEffectHandle;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Frame times with nothing, 2,000 of Photon's sprites (drawn by the processor's way and by the card's), and 2,000 of Heddle's; there and back, shaders off and on. */
final class CostScene {

    private static final Vec3 AT = new Vec3(0.5, -58, 6);
    private static final int GEM = 0xFF9B4DFF, SETTLE = 40, MEASURE = 80;

    private static Playing photon;
    private static ClientEffectHandle heddle;

    static void add(final Driver d) {
        for (final boolean shaders : new boolean[]{false, true}) {
            d.client(() -> Driver.shaders(shaders));
            d.ticks(shaders ? 100 : 20);
            for (final String what : new String[]{"nothing", "photon", "photonCard", "heddle", "heddle", "photonCard", "photon", "nothing"}) one(d, what, shaders);
        }
    }

    private static void one(final Driver d, final String what, final boolean shaders) {
        d.client(() -> {
            if (what.startsWith("photon")) photon = new Playing(cloud(what.equals("photonCard")), 4000, AT, 1F);
            else if (what.equals("heddle")) {
                final var call = EffectCall.at(ResourceLocation.fromNamespaceAndPath("photonproof", "cloud"), new Anchor.Point(Minecraft.getInstance().level.dimension(), AT, Optional.empty())).withColour(GEM);
                heddle = HeddleClientApi.effects().start(EffectRun.timed(call, 400));
            }
        });
        d.ticks(SETTLE);
        d.client(() -> {
            d.frameCount = 0;
            d.tickNanos = 0;
            d.tickCount = 0;
            d.frames = new long[200_000];
        });
        d.ticks(MEASURE);
        d.client(() -> {
            final long[] f = Arrays.copyOf(d.frames, d.frameCount);
            d.frames = null;
            Arrays.sort(f);
            final JsonObject o = new JsonObject();
            o.addProperty("cost", what);
            o.addProperty("shaders", shaders);
            o.addProperty("frames", f.length);
            o.add("ms mean, middle, slowest 1%", Driver.rounded(Arrays.stream(f).average().orElse(0) / 1e6, f[f.length / 2] / 1e6, f[f.length * 99 / 100] / 1e6));
            o.add("ms a tick", Driver.rounded(d.tickNanos / 1e6 / d.tickCount));
            if (photon != null) o.addProperty("sprites", photon.particles());
            o.add("picture", Driver.rounded(Driver.shot("6-" + what + (shaders ? "-shaders" : ""))));
            Driver.say(o);
            if (photon != null) photon.letGo();
            if (heddle != null) heddle.stop();
            photon = null;
            heddle = null;
        });
        d.ticks(30);
    }

    private static FX cloud(final boolean card) {
        final FX fx = new FX();
        for (int i = 0; i < 4; i++) {
            final ParticleEmitter e = Bolt.emitter("Cloud " + i, 500, 20, 0F, 0.2F, 1.5F, gem());
            e.config.renderer.setUseGPUInstance(card);
            fx.getFxData().objects().add(e);
        }
        return fx;
    }

    /** The gradient that a cast in this gem is given. */
    private static NumberFunction gem() {
        final CompoundTag tag = new CompoundTag();
        tag.put("colour", new SpellColour(SpellColour.Of.gem, 0F, 1F, 1F).serializeWrapper());
        HeddleClientApi.spellFiles().colour(tag, GEM, 0);
        return NumberFunction.deserializeWrapper(tag.get("colour"));
    }

    /** One of Photon's effects as it plays. Let go, what is in the air lives out its life. */
    private static final class Playing implements IEffectExecutor {
        final FXRuntime runtime;

        Playing(final FX fx, final int most, final Vec3 at, final float size) {
            runtime = fx.createRuntime();
            runtime.getRoot().updatePos(at.toVector3f());
            runtime.getRoot().updateScale(new Vector3f(size));
            final List<ParticleEmitter> emitters = new ArrayList<>();
            for (final IFXObject o : runtime.objects.values()) if (o instanceof final ParticleEmitter e) emitters.add(e);
            runtime.emit(this);
            // only now: emit() puts every object back to what its file says, and a cap set before it is lost without a word
            for (final ParticleEmitter e : emitters) e.runtime().maxParticles.set(Math.min(e.config.getMaxParticles(), Math.max(1, most / emitters.size())));
        }

        void letGo() {
            runtime.destroy(false);
        }

        int particles() {
            int n = 0;
            for (final IFXObject o : runtime.objects.values()) if (o instanceof final Emitter e) n += e.getParticleAmount();
            return n;
        }

        @Override
        public Level getLevel() {
            return Minecraft.getInstance().level;
        }
    }

    private CostScene() {
    }
}
