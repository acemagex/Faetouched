package dev.acemagex.heddle.rule;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.RuleReader;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * A rule bound late: it holds its type's ID and its settings, resolves them against the lookup, and resolves again
 * whenever the lookup's generation has moved (one int compare per evaluation). While its type is unknown, or after a
 * late resolve found bad settings, {@link Resolved#rule()} is null and the rule answers as a stand-in.
 *
 * <p>Since 0.6.0 (B-114, H8), each resolve also works out whether the rule can answer on a client: true only when its
 * type declared {@code true} for these settings and every nested rule its {@code parse} read through the handed reader
 * answered {@code true}. It is recomputed on every re-resolve and never kept across a reload.
 *
 * @param <R> the rule interface (Condition, Quantity, Outcome)
 */
abstract class Bound<R> {

    private static final Logger LOG = LogUtils.getLogger();

    /** One consistent resolve at a lookup generation: the parsed rule (or null for stand-in) and whether it can answer on a client. */
    record Resolved<R>(int generation, @Nullable R rule, boolean answersOnClient) {
    }

    /** What one parse produced: the rule, and whether its type and every nested rule read through the handed reader answered yes for a client. */
    private record Parsed<R>(R rule, boolean answersOnClient) {
    }

    final Reader reader;
    final RuleKind kind;
    final ResourceLocation id;
    final JsonObject settings;
    final JsonElement source;
    private volatile Resolved<R> state;
    private final AtomicBoolean clientWarned = new AtomicBoolean();
    private final AtomicInteger clientLogCount = new AtomicInteger();

    Bound(final Reader reader, final RuleKind kind, final ResourceLocation id, final JsonObject settings, final JsonElement source) {
        this.reader = reader;
        this.kind = kind;
        this.id = id;
        this.settings = settings;
        this.source = source;
    }

    /** Parses the settings with this type object (a ConditionType, QuantityType or OutcomeType) through {@code parseReader}. */
    abstract DataResult<R> parseWith(Object type, RuleReader parseReader);

    /**
     * Whether {@code type} declares that a rule with {@link #settings} can answer on a client (called after a
     * successful {@link #parseWith}). Outcomes always return false (their type's answer is ignored).
     */
    abstract boolean declaresClient(Object type);

    /** The first resolve, at read time: bad settings of a known type are an error; an unknown type is not. */
    final DataResult<Void> first() {
        final TypeLookup lookup = reader.lookup();
        final int g = lookup.generation();
        final Object type = lookup.find(kind, id);
        if (type == null) {
            lookup.warnUnknown(kind, id);
            state = new Resolved<>(g, null, false);
            return DataResult.success(null);
        }
        final DataResult<Parsed<R>> r = parse(type);
        if (r.error().isPresent()) return DataResult.error(() -> id + ": " + r.error().get().message());
        final Parsed<R> p = r.result().orElseThrow();
        state = new Resolved<>(g, p.rule(), p.answersOnClient());
        return DataResult.success(null);
    }

    /**
     * Whether this rule, evaluated on a client, gives the server-only stand-in: it resolved to a rule that cannot answer
     * there. A rule that resolved to none (an unknown type) does not: it answers as on a server. Read from one resolve, so
     * a change of types between two reads cannot mislabel it (B-114, Gemini's last pass).
     */
    final boolean refusesOnClient() {
        final Resolved<R> r = resolved();
        return r.rule() != null && !r.answersOnClient();
    }

    /** The current resolve, re-resolving first if the types changed. */
    final Resolved<R> resolved() {
        final TypeLookup lookup = reader.lookup();
        final int g = lookup.generation();
        final Resolved<R> s = state;
        if (s != null && s.generation() == g) return s;
        synchronized (this) {
            final int currentGen = lookup.generation();
            final Resolved<R> again = state;
            if (again != null && again.generation() == currentGen) return again;
            final Object type = lookup.find(kind, id);
            final Resolved<R> next;
            if (type == null) {
                lookup.warnUnknown(kind, id);
                next = new Resolved<>(currentGen, null, false);
            } else {
                final DataResult<Parsed<R>> r = parse(type);
                if (r.error().isPresent()) {
                    LOG.warn("Heddle: the {} type {} no longer reads this rule's settings ({}); it answers as a stand-in until the types change again: {}",
                            kind.word, id, r.error().get().message(), source);
                    next = new Resolved<>(currentGen, null, false);
                } else {
                    final Parsed<R> p = r.result().orElseThrow();
                    next = new Resolved<>(currentGen, p.rule(), p.answersOnClient());
                }
            }
            state = next;
            return next;
        }
    }

    /** The resolved rule, resolving again first if the types changed; null means "answer as a stand-in". */
    @Nullable
    final R current() {
        return resolved().rule();
    }

    /** Logs once for this rule that it was evaluated on a client where it cannot answer. */
    final void warnServerOnly() {
        if (clientWarned.compareAndSet(false, true)) {
            clientLogCount.incrementAndGet();
            LOG.warn("Heddle: the {} rule {} cannot answer on a client; it answers {} instead (logged once for this rule): {}",
                    kind.word, id,
                    switch (kind) {
                        case CONDITION -> "no";
                        case QUANTITY -> "0";
                        case OUTCOME -> "by doing nothing";
                    },
                    source);
        }
    }

    /** Package-private for tests: how many times this rule has logged its client-side stand-in warning (0 or 1). */
    final int clientWarningsLogged() {
        return clientLogCount.get();
    }

    private DataResult<Parsed<R>> parse(final Object type) {
        final Reader.Recording recording = reader.recording();
        try {
            final DataResult<R> r = parseWith(type, recording);
            if (r.error().isPresent()) return DataResult.error(() -> r.error().get().message());
            final R made = r.result().orElseThrow();
            final boolean declared = declaresClient(type);
            return DataResult.success(new Parsed<>(made, declared && recording.allAnswerOnClient()));
        } catch (final RuntimeException e) {
            return DataResult.error(() -> "its type threw " + e);
        }
    }
}
