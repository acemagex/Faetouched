package dev.acemagex.qualia.compat.kubejs;

import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.look.Recolour;
import dev.acemagex.qualia.look.Recolouring;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.QualiaValues;
import dev.acemagex.qualia.value.StackValues;
import dev.acemagex.qualia.value.Values;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;

/**
 * The read-only {@code Qualia} binding startup and client scripts see (0.6.0, suite/qualia/docs/scripts.md): the server
 * object's four reads, safe per frame on a client. It reads the carrier's own side (an entity's level, a stack's calling
 * thread), builds no rule context, writes nothing, and never throws: before the definitions arrive, or for an
 * undeclared quale or a carrier it cannot read, it answers 0, an empty string or false, with one log line per quale per
 * session. Qualia's core is looked up at each call, since KubeJS may build its bindings before Qualia exists.
 */
public final class QualiaReadScript {

    private static final Logger LOG = LogUtils.getLogger();
    /** The parsed-test cache's size; cleared when full (choice 6). */
    public static final int CACHE = 256;

    /** Where the reads come from: the carrier's kind, the definitions of its side, its stored values. */
    public record Source(Function<Object, Optional<Carrier>> carrierOf, Function<Object, QualeSet> definitions, Function<Object, QualiaValues> values) {

        /** The game's: Qualia's core, its definitions for the carrier's side. */
        static Source of(final QualiaCore core) {
            return new Source(StackValues::carrierOf,
                    c -> core.definitions().side(c instanceof Entity e ? e.level().isClientSide() : core.threadIsClient()), core::valuesOf);
        }
    }

    private final Supplier<Optional<Source>> source;
    private final Set<String> logged = ConcurrentHashMap.newKeySet();
    private final Map<String, Optional<IntPredicate>> tests = new HashMap<>();
    private Object testsFor;

    /** @param source empty while Qualia is not built yet */
    public QualiaReadScript(final Supplier<Optional<Source>> source) {
        this.source = source;
    }

    private record Found(Quale quale, QualiaValues values, QualeSet set) {
    }

    private Optional<Found> find(final Object carrier, final String quale, final String call) {
        final Optional<Source> s = source.get();
        if (s.isEmpty()) {
            quiet("loading", "Qualia (scripts): Qualia is not loaded yet, so {} answers quietly", call);
            return Optional.empty();
        }
        final Optional<Carrier> kind = carrier == null ? Optional.empty() : s.get().carrierOf().apply(carrier);
        if (kind.isEmpty()) {
            quiet("carrier " + (carrier == null ? "null" : carrier.getClass().getName()), "Qualia (scripts): {} reads an entity or an item stack, not {}", call, carrier);
            return Optional.empty();
        }
        final ResourceLocation id = quale == null ? null : ResourceLocation.tryParse(quale);
        final QualeSet set = s.get().definitions().apply(carrier);
        final Optional<Quale> q = id == null ? Optional.empty() : set.get(id);
        if (q.isEmpty() || !q.get().carries(kind.get())) {
            quiet("quale " + quale, "Qualia (scripts): no quale {} is declared for this carrier on this side (yet), so reads of it answer 0, \"\" or false", quale);
            return Optional.empty();
        }
        return Optional.of(new Found(q.get(), s.get().values().apply(carrier), set));
    }

    private void quiet(final String key, final String message, final Object... args) {
        if (logged.add(key)) LOG.info(message, args);
    }

    /**
     * Anything else that throws on the way (a value no JSON number can hold, such as NaN or a computed infinity; a shape
     * another mod adds) answers quietly too: a render function that threw would fill the log every frame.
     */
    private void threw(final String call, final String quale, final RuntimeException e) {
        quiet("threw " + call + " " + quale + " " + e.getClass().getName(), "Qualia (scripts): {} on {} failed ({}), so it answers quietly", call, quale, e.toString());
    }

    /** The value as a number (the shape's reading); the default when none is stored; 0 when it cannot be read. */
    public double read(final Object carrier, final String quale) {
        try {
            final Optional<Found> f = find(carrier, quale, "Qualia.read");
            if (f.isEmpty()) return 0.0;
            return f.get().quale().shape().read(Values.read(f.get().values(), f.get().quale()));
        } catch (final RuntimeException e) {
            threw("Qualia.read", quale, e);
            return 0.0;
        }
    }

    /** The value as data writes it ("silver", "70"; labels as a list); empty when it cannot be read. */
    public String written(final Object carrier, final String quale) {
        try {
            final Optional<Found> f = find(carrier, quale, "Qualia.written");
            if (f.isEmpty()) return "";
            final JsonElement w = f.get().quale().shape().written(Values.read(f.get().values(), f.get().quale()));
            return w.isJsonPrimitive() ? w.getAsString() : w.toString();
        } catch (final RuntimeException e) {
            threw("Qualia.written", quale, e);
            return "";
        }
    }

    /** Whether the carrier stores a value; false when it cannot be read. */
    public boolean isStored(final Object carrier, final String quale) {
        try {
            final Optional<Found> f = find(carrier, quale, "Qualia.isStored");
            return f.isPresent() && Values.isStored(f.get().values(), f.get().quale());
        } catch (final RuntimeException e) {
            threw("Qualia.isStored", quale, e);
            return false;
        }
    }

    /** A test the shape offers ({@code at_least}, {@code at_most}, {@code exactly}, {@code has}); false when it cannot be read or the test is refused. */
    public boolean test(final Object carrier, final String quale, final String test, final Object value) {
        try {
            final Optional<Found> f = find(carrier, quale, "Qualia.test");
            if (f.isEmpty()) return false;
            final Optional<IntPredicate> t = parsed(f.get(), test, value);
            return t.isPresent() && t.get().test(Values.read(f.get().values(), f.get().quale()));
        } catch (final RuntimeException e) {
            threw("Qualia.test", quale, e);
            return false;
        }
    }

    /**
     * A recoloured copy of a texture, for a script that chooses a texture (an EntityJS creature's {@code textureResource},
     * suite/qualia/docs/look-tints.md): its location as text, or {@code texture} unchanged when it cannot be made (a
     * server, off the render thread, a look switch off, an unreadable texture, a bad argument). Never throws.
     *
     * @param givenMode {@code "multiply"} (0.7.0), {@code "colourise"} (or {@code "colorize"}, 0.9.2) or {@code "hue_shift"}
     * @param colourOrDegrees {@code "#RRGGBB"} for {@code multiply} and {@code colourise}; a whole number from -360 to 360 for {@code hue_shift}
     */
    public String recoloured(final String texture, final String givenMode, final Object colourOrDegrees) {
        try {
            if (texture == null) return null;
            final String mode = givenMode == null ? null : dev.acemagex.heddle.api.Spelling.word(givenMode, Recolour.MODES);
            final Recolour.Mode m = "multiply".equals(mode) ? Recolour.Mode.MULTIPLY : "colourise".equals(mode) ? Recolour.Mode.COLOURISE
                    : "hue_shift".equals(mode) ? Recolour.Mode.HUE_SHIFT : null;
            if (m == null) {
                quiet("recoloured mode", "Qualia (scripts): Qualia.recoloured takes mode \"multiply\", \"colourise\" or \"hue_shift\", not {} (logged once), so it answers the texture unchanged", mode);
                return texture;
            }
            final Integer arg = m == Recolour.Mode.HUE_SHIFT ? degreesArg(colourOrDegrees) : colourArg(colourOrDegrees);
            if (arg == null) {
                // one line per mode, not per value: a script passing computed bad values would otherwise grow the log and the set
                quiet("recoloured arg " + m.id, "Qualia (scripts): Qualia.recoloured with mode {} takes {}, not {} (logged once per mode), so it answers the texture unchanged", mode,
                        m == Recolour.Mode.HUE_SHIFT ? "a whole number of degrees from -360 to 360" : "\"#RRGGBB\"", colourOrDegrees);
                return texture;
            }
            return Recolouring.recoloured(texture, m, arg);
        } catch (final RuntimeException e) {
            threw("Qualia.recoloured", texture, e);
            return texture;
        }
    }

    private static Integer colourArg(final Object o) {
        if (o == null) return null;
        final String s = o.toString();
        return s.matches("#[0-9A-Fa-f]{6}") ? Integer.parseInt(s.substring(1), 16) : null;
    }

    private static Integer degreesArg(final Object o) {
        if (!(o instanceof Number n)) return null;
        final double v = n.doubleValue();
        if (Double.isNaN(v) || v != Math.rint(v) || v < -360 || v > 360) return null;
        return Math.floorMod((int) v, 360);
    }

    /** A parsed test, cached by quale, test and written value while the definitions object stays the same. */
    private synchronized Optional<IntPredicate> parsed(final Found f, final String test, final Object value) {
        if (testsFor != f.set() || tests.size() >= CACHE) {
            tests.clear();
            testsFor = f.set();
        }
        final JsonElement json = QualiaScript.json(value);
        final String key = f.quale().id() + " " + test + " " + json;
        return tests.computeIfAbsent(key, k -> {
            final DataResult<IntPredicate> r = f.quale().shape().test(test, json);
            if (r.error().isPresent()) {
                // one line per quale and test, not per value: a script asking with a computed bad value would otherwise log each frame
                quiet("test " + f.quale().id() + " " + test, "Qualia (scripts): Qualia.test on {} refused: {}", f.quale().id(), r.error().get().message());
                return Optional.empty();
            }
            return Optional.of(r.getOrThrow());
        });
    }

    /** How many lines were logged, for the tests. */
    int logged() {
        return logged.size();
    }

    /** How many parsed tests the cache holds, for the tests. */
    synchronized int cached() {
        return tests.size();
    }
}
