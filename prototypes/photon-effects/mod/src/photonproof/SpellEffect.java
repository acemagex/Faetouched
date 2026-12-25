package photonproof;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXRuntime;
import com.lowdragmc.photon.client.fx.IEffectExecutor;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.Emitter;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.HDRGradient;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import photonproof.MomentObject.Moment;

/**
 * One saved spell as a player's game has it: split into an effect for each moment, with every spell colour put in as a gradient of
 * Photon's own. Each pair of colours is bound once and kept. It only calls Photon and registers nothing with it.
 */
final class SpellEffect {

    /** One moment as its file has it: its objects and the most particles they may show together. */
    private record Part(CompoundTag fx, int most) {
    }

    private record Bound(Moment moment, int gem, int wood) {
    }

    private final Map<Moment, Part> parts = new EnumMap<>(Moment.class);
    private final Map<Bound, FX> bound = new HashMap<>();
    /** How many spell colours have been given a cast's colour so far. */
    int filled;
    /** Set when something of ours is left in what is handed to Photon. */
    boolean leftOver;

    SpellEffect(final CompoundTag project) {
        final ListTag all = project.getCompound("data").getCompound("fx").getCompound("fxData").getList("fxObjects", Tag.TAG_COMPOUND);
        for (final Tag t : all) {
            final CompoundTag o = (CompoundTag) t;
            if (!"spell_moment".equals(o.getString("type"))) continue;
            final CompoundTag data = o.getCompound("data");
            parts.put(Moment.valueOf(data.getString("moment")), new Part(under(all, id(o)), data.getInt("most")));
        }
    }

    Set<Moment> moments() {
        return parts.keySet();
    }

    private static String id(final CompoundTag o) {
        return o.getCompound("data").getCompound("transform").getString("id");
    }

    /** Everything below the moment {@code top}, as an effect of its own; a plain empty object of Photon's stands for the moment, with its place and turn. */
    private static CompoundTag under(final ListTag all, final String top) {
        final Set<String> in = new HashSet<>(Set.of(top));
        final ListTag kept = new ListTag();
        for (boolean more = true; more; ) {
            more = false;
            for (final Tag t : all) {
                final CompoundTag o = (CompoundTag) t;
                if (in.contains(o.getCompound("data").getCompound("transform").getString("_parentId")) && in.add(id(o))) {
                    kept.add(o.copy());
                    more = true;
                }
            }
        }
        for (final Tag t : all) {
            if (!top.equals(id((CompoundTag) t))) continue;
            final CompoundTag stand = ((CompoundTag) t).copy();
            stand.putString("type", "empty");
            stand.getCompound("data").remove("moment");
            stand.getCompound("data").remove("most");
            kept.add(0, stand);
        }
        final CompoundTag data = new CompoundTag(), fx = new CompoundTag();
        data.put("fxObjects", kept);
        fx.put("fxData", data);
        return fx;
    }

    /** Puts the cast's colours in place of every spell colour below {@code tag}; gives how many there were. */
    static int bind(final Tag tag, final int gem, final int wood) {
        int n = 0;
        if (tag instanceof final CompoundTag c) {
            for (final String key : List.copyOf(c.getAllKeys())) {
                if (isSpellColour(c.get(key))) {
                    c.put(key, bound(c.getCompound(key).getCompound("data"), gem, wood));
                    n++;
                } else n += bind(c.get(key), gem, wood);
            }
        } else if (tag instanceof final ListTag l) {
            for (int i = 0; i < l.size(); i++) {
                if (isSpellColour(l.get(i))) {
                    l.set(i, bound(l.getCompound(i).getCompound("data"), gem, wood));
                    n++;
                } else n += bind(l.get(i), gem, wood);
            }
        }
        return n;
    }

    private static boolean isSpellColour(final Tag tag) {
        return tag instanceof final CompoundTag c && "spell_colour".equals(c.getString("type"));
    }

    private static CompoundTag bound(final CompoundTag data, final int gem, final int wood) {
        return gradient("wood".equals(data.getString("of")) ? wood : gem, data.getFloat("white"), data.getFloat("fade"), data.getFloat("glow")).serializeWrapper();
    }

    static HDRGradient gradient(final int colour, final float white, final float fade, final float glow) {
        final GradientColor g = new GradientColor();
        g.getAP().clear();
        g.getRgbP().clear();
        g.getAP().add(new Vector2f(0F, 1F));
        g.getAP().add(new Vector2f(1F, fade));
        for (int t = 0; t < 2; t++) {
            final float w = t == 0 ? white : 0F;
            g.getRgbP().add(new Vector4f(t, part(colour >> 16, w) * glow, part(colour >> 8, w) * glow, part(colour, w) * glow));
        }
        return new HDRGradient(g);
    }

    private static float part(final int bits, final float white) {
        final float v = (bits & 0xFF) / 255F;
        return v + (1F - v) * white;
    }

    Playing play(final Moment moment, final int gem, final int wood, final int most, final Vec3 at, final float size) {
        final Part part = parts.get(moment);
        final FX fx = bound.computeIfAbsent(new Bound(moment, gem, wood), k -> {
            final CompoundTag copy = part.fx.copy();
            filled += bind(copy, gem, wood);
            leftOver |= copy.toString().contains("spell_");
            final FX f = new FX();
            f.deserializeNBT(Platform.getFrozenRegistry(), copy);
            return f;
        });
        return new Playing(fx, Math.min(most, part.most), at, size);
    }

    /** One moment as it plays. It can move, and be let go: what is in the air then lives out its life. */
    static final class Playing implements IEffectExecutor {
        final FXRuntime runtime;

        Playing(final FX fx, final int most, final Vec3 at, final float size) {
            runtime = fx.createRuntime();
            move(at);
            runtime.getRoot().updateScale(new Vector3f(size));
            final List<ParticleEmitter> emitters = new ArrayList<>();
            for (final IFXObject o : runtime.objects.values()) if (o instanceof final ParticleEmitter e) emitters.add(e);
            runtime.emit(this);
            // only now: emit() puts every object back to what its file says, and a cap set before it is lost without a word
            for (final ParticleEmitter e : emitters) e.runtime().maxParticles.set(Math.min(e.config.getMaxParticles(), Math.max(1, most / emitters.size())));
        }

        void move(final Vec3 at) {
            runtime.getRoot().updatePos(at.toVector3f());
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
}
