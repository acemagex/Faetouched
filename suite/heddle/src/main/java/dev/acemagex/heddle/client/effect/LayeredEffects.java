package dev.acemagex.heddle.client.effect;

import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.client.effect.MomentRun.Ask;
import dev.acemagex.heddle.client.effect.MomentRun.Place;
import dev.acemagex.heddle.effect.EffectLayer;
import dev.acemagex.heddle.effect.EffectMoment;
import dev.acemagex.heddle.effect.LayeredEffect;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The effect files of format 2 on this client, and what of them is playing. An effect is played by its ID: a plain one by
 * the file's, a spell's moment by the file's and the moment's word ({@code x:firebolt/flight}). Client thread only. Internal.
 */
public final class LayeredEffects {

    private static final Logger LOG = LogUtils.getLogger();

    /** What Photon does for a run, given by whoever holds the hook. */
    public interface PhotonHandles {
        void move(Object handle, Vec3 to);

        void finish(Object handle);
    }

    private Map<ResourceLocation, LayeredEffect> files = Map.of();
    private final List<MomentRun> runs = new ArrayList<>();
    private final Set<String> told = new HashSet<>();
    private final IntSupplier cap;
    private final PhotonHandles photon;
    private @Nullable ClientLevel level;
    private long clock;
    private int live;
    final EffectBudget.Meter all = new EffectBudget.Meter();
    /** Where the runs begun now are counted besides: the preview's. */
    private EffectBudget.@Nullable Meter counting;

    public LayeredEffects(final IntSupplier cap, final PhotonHandles photon) {
        this.cap = cap;
        this.photon = photon;
    }

    public void files(final Map<ResourceLocation, LayeredEffect> read) {
        files = read;
        told.clear();
    }

    public Map<ResourceLocation, LayeredEffect> files() {
        return files;
    }

    /** Whether an effect ID is one of these files', whether or not the file has layers for the moment it names. */
    public boolean has(final ResourceLocation id) {
        return files.containsKey(id) || EffectMoment.split(id).filter(p -> files.containsKey(p.file())).isPresent();
    }

    /** Begins an effect: empty when there is nothing to it: the moment has no layers, the ID names no moment of a spell's file, or its place is gone. */
    public Optional<MomentRun> begin(final ResourceLocation id, final int ticks, final float scale, final int gem, final int wood,
            final java.util.function.Supplier<Optional<Place>> where, final MomentRun.Photon starter) {
        final LayeredEffect whole = files.get(id);
        if (whole != null) {
            if (whole.plain().isEmpty()) once("whole " + id, "Heddle: {} is a spell's effect: play one of its moments, such as {}/{}", id, id, whole.moments().keySet().iterator().next().word());
            return begin(new Ask(id, Optional.empty(), ticks, scale, gem, wood, where, starter));
        }
        return EffectMoment.split(id).flatMap(p -> begin(new Ask(p.file(), Optional.of(p.moment()), ticks, scale, gem, wood, where, starter)));
    }

    /** The same again for the ticks it has left, from the files as they are now. */
    public Optional<MomentRun> again(final MomentRun run) {
        run.replace();
        return begin(run.ask.with(run.left()));
    }

    private Optional<MomentRun> begin(final Ask ask) {
        final ClientLevel now = Minecraft.getInstance().level;
        final LayeredEffect file = files.get(ask.file());
        if (now == null || file == null) return Optional.empty();
        final List<EffectLayer> layers = ask.moment().isPresent() ? file.moments().getOrDefault(ask.moment().get(), List.of()) : file.plain();
        // a moment with no layers of its own may still have a fade to come after it
        if (layers.isEmpty() && ask.moment().filter(file::fadesAfter).isEmpty()) return Optional.empty();
        final Optional<Place> first = ask.where().get();
        if (first.isEmpty()) return Optional.empty();
        if (now != level) clear(now);
        final MomentRun run = new MomentRun(ask, now, layers, first.get(), counting);
        for (final EffectLayer l : layers) cloud(run, l).ifPresent(c -> put(run, c));
        runs.add(run);
        return Optional.of(run);
    }

    private static void put(final MomentRun run, final LayerCloud c) {
        run.clouds.add(c);
        Minecraft.getInstance().particleEngine.add(c);
    }

    /** The game throws every particle away at a resource reload: what a run still has to show gets a cloud anew. */
    private void clouds(final MomentRun run) {
        for (final LayerCloud c : List.copyOf(run.clouds)) {
            if (c.here(clock)) continue;
            run.clouds.remove(c);
            if (c.isAlive() && !run.over(c.layer())) cloud(run, c.layer()).ifPresent(n -> put(run, n.from(c)));
        }
    }

    private Optional<LayerCloud> cloud(final MomentRun run, final EffectLayer layer) {
        return switch (layer.what()) {
            case EffectLayer.What.Sprites s -> Optional.of(new LayerCloud(this, run, layer, sprites(run.ask.file(), s.frames()), null));
            case EffectLayer.What.Vanilla v -> vanilla(run, layer, v).map(o -> new LayerCloud(this, run, layer, new TextureAtlasSprite[0], o));
            case EffectLayer.What.Photon p -> Optional.empty();   // started when its time comes, in tick
        };
    }

    private TextureAtlasSprite[] sprites(final ResourceLocation file, final List<ResourceLocation> ids) {
        final TextureAtlas atlas = (TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        final TextureAtlasSprite[] out = new TextureAtlasSprite[ids.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = atlas.getSprite(ids.get(i));
            if (out[i].contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
                once("sprite " + ids.get(i), "Heddle: effect {} names the sprite {}, and there is no assets/{}/textures/particle/{}.png (a new picture is seen after F3+T)", file, ids.get(i),
                        ids.get(i).getNamespace(), ids.get(i).getPath());
            }
        }
        return out;
    }

    private Optional<ParticleOptions> vanilla(final MomentRun run, final EffectLayer layer, final EffectLayer.What.Vanilla v) {
        final Optional<ParticleOptions> read = ParticleTypes.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, run.level.registryAccess()), v.options())
                .resultOrPartial(msg -> once("particle " + run.ask.file() + v.options(), "Heddle: a particle of effect {} not read: {}", run.ask.file(), msg));
        if (!v.coloured()) return read;
        final int rgb = layer.colour().table(run.ask.gem(), run.ask.wood())[0];
        return read.map(o -> o instanceof DustParticleOptions d ? new DustParticleOptions(Vec3.fromRGB24(rgb).toVector3f(), Math.min(4F, d.getScale() * run.ask.scale())) : o);
    }

    /** Once a client tick, after the game's own particles: Photon's layers, fades, and what is over. */
    public void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) clear(mc.level);
        if (mc.level == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
        int n = 0;
        for (final MomentRun run : List.copyOf(runs)) {
            run.refresh(clock);
            photon(run);
            if (run.over() && !run.faded) {
                run.faded = true;
                run.stop();
                letGo(run);
                if (!run.replaced()) run.ask.moment().filter(m -> files.containsKey(run.ask.file()) && files.get(run.ask.file()).fadesAfter(m)).ifPresent(m -> {
                    final EffectBudget.Meter was = counting;
                    counting = run.meter;
                    begin(run.ask.with(EffectMoment.FADE, 0, run.now()));
                    counting = was;
                });
            }
            clouds(run);
            for (final LayerCloud c : run.clouds) n += c.sprites();
            if (run.faded && run.clouds.isEmpty()) runs.remove(run);
        }
        live = n;
        all.most = Math.max(all.most, n);
        clock++;
    }

    private void photon(final MomentRun run) {
        for (int i = 0; i < run.layers.size(); i++) {
            final EffectLayer l = run.layers.get(i);
            if (!(l.what() instanceof EffectLayer.What.Photon p)) continue;
            if (run.photon[i] != null) {
                if (run.over(l)) {
                    photon.finish(run.photon[i]);
                    run.photon[i] = null;
                } else {
                    photon.move(run.photon[i], run.now().at());
                }
            } else if (run.age(l) == 0 && !run.over(l)) {
                run.photon[i] = run.ask.photon().start(p.fx(), p.coloured() ? 0xFF000000 | l.colour().table(run.ask.gem(), run.ask.wood())[0] : 0);
            }
        }
    }

    private void letGo(final MomentRun run) {
        for (int i = 0; i < run.photon.length; i++) {
            if (run.photon[i] != null) photon.finish(run.photon[i]);
            run.photon[i] = null;
        }
    }

    private void clear(final @Nullable ClientLevel now) {
        runs.forEach(MomentRun::stop);
        runs.forEach(this::letGo);
        runs.clear();
        live = 0;
        level = now;
    }

    long clock() {
        return clock;
    }

    /** The share of its sprites a layer at a place may let go now. */
    float share(final Vec3 at) {
        final Minecraft mc = Minecraft.getInstance();
        final double far = Math.sqrt(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(at));
        return EffectBudget.share(live, cap.getAsInt(), mc.options.particles().get().getId(), far);
    }

    /** Whether one more sprite may be added: asked for each, since many layers may begin in one tick. */
    boolean room() {
        return live < cap.getAsInt();
    }

    void added() {
        live++;
    }

    /** How many sprites the runs counted by a meter have now, their fades with them, and not what was replaced. */
    int sprites(final EffectBudget.Meter of) {
        int n = 0;
        for (final MomentRun r : runs) if (r.meter == of && !r.replaced()) for (final LayerCloud c : r.clouds) n += c.sprites();
        return n;
    }

    /** How many sprites there are now, of every effect. */
    int live() {
        return live;
    }

    int cap() {
        return cap.getAsInt();
    }

    /** Has the runs begun by {@code what} counted by a meter too, with the fades that follow them. */
    void counted(final EffectBudget.Meter by, final Runnable what) {
        counting = by;
        try {
            what.run();
        } finally {
            counting = null;
        }
    }

    /** Files read together, each refusal logged. A file refused now that was read before keeps its last good form. */
    public LayeredEffect.Library read(final Map<ResourceLocation, JsonElement> effects, final Map<ResourceLocation, JsonElement> layers, final boolean keep) {
        final LayeredEffect.Library read = LayeredEffect.Library.read(effects, layers);
        final Map<ResourceLocation, LayeredEffect> out = new java.util.TreeMap<>(read.effects());
        read.refused().forEach((id, why) -> {
            LOG.error("Heddle: effect file {} not read: {}", id, why);
            if (keep && files.containsKey(id)) out.put(id, files.get(id));
        });
        files(Map.copyOf(out));
        return read;
    }

    private void once(final String key, final String message, final Object... args) {
        if (told.add(key)) LOG.warn(message, args);
    }
}
