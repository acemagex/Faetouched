package dev.acemagex.heddle.script;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.medium.MediumService;
import dev.acemagex.heddle.rule.TypeLookup;
import java.util.Objects;
import java.util.function.Predicate;
import org.slf4j.Logger;

/**
 * Where a script binding hands one load of the scripts to Heddle's core. The KubeJS plugin
 * ({@code dev.acemagex.heddle.compat.kubejs}) is its only caller in the game; it names no script engine type, so a
 * binding for another script engine could use it too.
 *
 * <p><b>Threads.</b> A load may be handed over from a thread that is not the server's (KubeJS loads the integrated
 * server's scripts the first time on the client's thread, before that server exists), while rules may be evaluated on
 * the server thread. That is safe without moving the work: {@link TypeLookup#putSource} runs under the lookup's lock and
 * writes the new source map (volatile) before it raises the generation (volatile), so a rule that sees the new
 * generation also sees the new types, and one that still sees the old generation resolves again at its next evaluation;
 * the medium's script slot is one volatile reference to an immutable slot. {@code ScriptHostTest} runs loads on one
 * thread while another evaluates.
 */
public final class ScriptHost {

    private static final Logger LOG = LogUtils.getLogger();
    private static volatile Bound bound;

    private record Bound(TypeLookup lookup, MediumService medium, Predicate<String> reservedNamespace) {
    }

    private ScriptHost() {
    }

    /** Called once by Heddle's constructor (and by tests, again for each). */
    public static void init(final TypeLookup lookup, final MediumService medium, final Predicate<String> reservedNamespace) {
        bound = new Bound(Objects.requireNonNull(lookup), Objects.requireNonNull(medium), Objects.requireNonNull(reservedNamespace));
    }

    private static Bound bound() {
        final Bound b = bound;
        if (b == null) throw new IllegalStateException("Heddle's script host is used before Heddle loaded");
        return b;
    }

    /** A new, empty load of types. */
    public static ScriptTypes newTypes() {
        return new ScriptTypes(bound().reservedNamespace());
    }

    /** A new, empty load of the medium engine. */
    public static ScriptMedium newMedium() {
        return new ScriptMedium(bound().reservedNamespace());
    }

    /** Replaces the scripts' types whole with this load's (an empty load removes them all). */
    public static void install(final ScriptTypes types) {
        bound().lookup().putSource(types.source());
        LOG.info("Heddle: {} script types loaded (source {})", types.size(), ScriptTypes.SOURCE);
    }

    /** Replaces the scripts' medium engine with this load's, or empties the slot when the load gave none. */
    public static void install(final ScriptMedium medium) {
        final Bound b = bound();
        final ScriptMedium.Builder given = medium.given();
        if (given == null || given.id() == null) {
            b.medium().clearScript();
            return;
        }
        if (b.medium().putScript(given.id(), given.engine(b.medium().amountOf()))) LOG.info("Heddle: script medium engine {} answers", given.id());
    }

    /** Takes out everything the scripts gave (the server stopped): no function of a closed world's scripts outlives it. */
    public static void clear() {
        final Bound b = bound;
        if (b == null) return;
        b.lookup().removeSource(ScriptTypes.SOURCE);
        b.medium().clearScript();
    }
}
