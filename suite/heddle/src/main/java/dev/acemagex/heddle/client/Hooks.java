package dev.acemagex.heddle.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.GeoRef;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.resources.model.BakedModel;
import org.slf4j.Logger;

/**
 * Heddle's optional hooks: the Photon effect player and the GeckoLib prop drawer (suite/heddle/docs/scenes-picking-and-effects.md), and
 * Sodium's and Iris's for faces with a light and a material of their own (suite/heddle/docs/own-faces.md).
 * Heddle names neither class: it reads {@code META-INF/heddle/hooks.properties} from its own jar and loads a class by
 * that name only when its mod is present ({@code tools/suite.js}, rule 4, checks the file). A hook that fails to load,
 * or throws, is logged once and its fallback runs (particles; the prop's block model). Under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on})
 * {@code /heddle test draw hooks off} turns the first two off, so the fallbacks can be seen with the mods installed. Client thread.
 * Internal.
 */
final class Hooks {

    private static final Logger LOG = LogUtils.getLogger();
    static final String FILE = "META-INF/heddle/hooks.properties";

    private final Optional<EffectHook> effects;
    private final Optional<GeoHook> geo;
    private final Optional<FaceHook> faces;
    private final Optional<MaterialHook> materials;
    private boolean on = true;

    private Hooks(final Optional<EffectHook> effects, final Optional<GeoHook> geo, final Optional<FaceHook> faces, final Optional<MaterialHook> materials) {
        this.effects = effects;
        this.geo = geo;
        this.faces = faces;
        this.materials = materials;
    }

    /** Loads each hook whose mod {@code loaded} says is present, from {@code properties}. */
    static Hooks load(final Properties properties, final Predicate<String> loaded) {
        return new Hooks(one(properties, "photon", EffectHook.class, loaded), one(properties, "geckolib", GeoHook.class, loaded),
                one(properties, "sodium", FaceHook.class, loaded), one(properties, "iris", MaterialHook.class, loaded));
    }

    /** Heddle's own hooks file, read from its jar; empty properties when missing (a hook-less build). */
    static Properties ownFile() {
        final Properties p = new Properties();
        try (InputStream in = Hooks.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in != null) p.load(in);
        } catch (final java.io.IOException | RuntimeException e) {
            LOG.error("Heddle: reading {} failed; no hooks", FILE, e);
        }
        return p;
    }

    static Hooks none() {
        return new Hooks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static <T> Optional<T> one(final Properties p, final String mod, final Class<T> type, final Predicate<String> loaded) {
        final String name = p.getProperty(mod);
        if (name == null || !loaded.test(mod)) return Optional.empty();
        try {
            final Class<?> c = Class.forName(name, true, Hooks.class.getClassLoader());
            if (!type.isAssignableFrom(c)) {
                LOG.error("Heddle: hook {} for {} is not a {}; its fallback runs", name, mod, type.getSimpleName());
                return Optional.empty();
            }
            final Object o = c.getDeclaredConstructor().newInstance();
            LOG.info("Heddle: {} hook loaded", mod);
            return Optional.of(type.cast(o));
        } catch (final ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOG.error("Heddle: loading the {} hook failed; its fallback runs", mod, e);
            return Optional.empty();
        }
    }

    Optional<EffectHook> effects() {
        return on ? effects : Optional.empty();
    }

    /** The model as it is drawn: with the light and the materials of its own faces where Sodium is, plain where it isn't. */
    BakedModel withOwnFaces(final BakedModel model) {
        return faces.map(f -> f.with(model, materials.orElse(MaterialHook.NONE))).orElseGet(() -> new PlainFaces(model));
    }

    Optional<GeoHook> geo() {
        return on && !geoFailed ? geo : Optional.empty();
    }

    /** The GeckoLib hook for one model: none for a model it failed on (0.24.1). */
    Optional<GeoHook> geo(final GeoRef ref) {
        return failedGeo.contains(ref) ? Optional.empty() : geo();
    }

    /** Whether each hook is loaded at all (for the test command). */
    String describe() {
        return "Photon " + (effects.isPresent() ? "loaded" : "absent") + ", GeckoLib " + (geo.isPresent() ? "loaded" : "absent") + (on ? "" : " (both off)");
    }

    private boolean geoFailed;
    private final Set<GeoRef> failedGeo = new HashSet<>();

    /**
     * The GeckoLib hook threw while drawing a model: that model's block model stands in for the session, logged once. When
     * GeckoLib itself is another than the hook was built for, the block models stand in for all.
     */
    void geoFailed(final GeoRef ref, final Throwable e) {
        if (e instanceof LinkageError) {
            if (!geoFailed) LOG.error("Heddle: the GeckoLib hook failed; props are drawn with their block models from now on", e);
            geoFailed = true;
        } else if (failedGeo.add(ref)) {
            LOG.error("Heddle: GeckoLib failed to draw {}; its props are drawn with their block models from now on", ref.model(), e);
        }
    }

    void setOn(final boolean value) {
        on = value;
        if (!value) geo.ifPresent(GeoHook::clear);
    }
}
