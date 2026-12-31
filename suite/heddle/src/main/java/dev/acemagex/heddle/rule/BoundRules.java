package dev.acemagex.heddle.rule;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.RuleWords;
import dev.acemagex.heddle.api.Verdict;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** The three bound rule kinds, which are what {@link Reader} hands back for every {@code { "type": ... }}. */
final class BoundRules {

    private static final Logger LOG = LogUtils.getLogger();

    private BoundRules() {
    }

    static Component unknownReason(final RuleKind kind, final ResourceLocation id) {
        return Component.translatableWithFallback("heddle.rule.unknown_type", "No %s type %s is registered", kind.word, id.toString());
    }

    static Component serverOnlyReason() {
        return Component.translatableWithFallback("heddle.rule.server_only", "This needs the server");
    }

    static final class BoundCondition extends Bound<Condition> implements Condition {
        @Nullable private final Component reasonOverride;
        @Nullable private final Component words;

        BoundCondition(final Reader reader, final ResourceLocation id, final JsonObject settings, final JsonElement source, @Nullable final Component reasonOverride,
                @Nullable final Component words) {
            super(reader, RuleKind.CONDITION, id, settings, source);
            this.reasonOverride = reasonOverride;
            this.words = words;
        }

        @Override
        public Component says() {
            if (words != null) return words;
            final Condition c = current();
            return c == null ? unread(id, settings) : said(c::says, RuleWords.condition(id));
        }

        @Override
        DataResult<Condition> parseWith(final Object type, final RuleReader parseReader) {
            return ((ConditionType) type).parse(settings, parseReader);
        }

        @Override
        boolean declaresClient(final Object type) {
            return ((ConditionType) type).answersOnClient(settings);
        }

        @Override
        boolean declaresStackAlone(final Object type) {
            return ((ConditionType) type).readsStackAlone(settings);
        }

        @Override
        public boolean readsStackAlone() {
            return resolved().readsStackAlone();
        }

        @Override
        public boolean answersOnClient() {
            return resolved().answersOnClient();
        }

        @Override
        public Verdict test(final RuleContext ctx) {
            final Resolved<Condition> r = resolved();
            final Verdict v;
            // An unknown type answers as it does on a server, before the client check (Gemini's last pass, finding 2).
            if (r.rule() == null) {
                v = Verdict.no(unknownReason(kind, id));
            } else if (ctx.level().isClientSide() && !r.answersOnClient()) {
                warnServerOnly();
                v = Verdict.no(serverOnlyReason());
            } else {
                v = r.rule().test(ctx);
            }
            if (!v.passed() && reasonOverride != null) return Verdict.no(reasonOverride);
            return v;
        }

        @Override
        public JsonElement source() {
            return source;
        }

        @Override
        public String toString() {
            return "Condition[" + id + "]";
        }
    }

    /**
     * A quantity read from data. Since 0.4.0 it is also the guard against infinity: whatever type answered (Heddle's,
     * a mod's, a script's), a caller never gets infinity or NaN; it gets 0, the quantity stand-in, and the log one
     * warning per rule (not per evaluation).
     */
    static final class BoundQuantity extends Bound<Quantity> implements Quantity {
        private final AtomicBoolean warned = new AtomicBoolean();
        @Nullable private final Component words;

        BoundQuantity(final Reader reader, final ResourceLocation id, final JsonObject settings, final JsonElement source, @Nullable final Component words) {
            super(reader, RuleKind.QUANTITY, id, settings, source);
            this.words = words;
        }

        @Override
        public Component says() {
            if (words != null) return words;
            final Quantity q = current();
            return q == null ? RuleWords.quantity(id) : said(q::says, RuleWords.quantity(id));
        }

        @Override
        public Component saysValue(final double value) {
            final Quantity q = current();
            return q == null ? RuleWords.number(value) : said(() -> q.saysValue(value), RuleWords.number(value));
        }

        @Override
        DataResult<Quantity> parseWith(final Object type, final RuleReader parseReader) {
            return ((QuantityType) type).parse(settings, parseReader);
        }

        @Override
        boolean declaresClient(final Object type) {
            return ((QuantityType) type).answersOnClient(settings);
        }

        @Override
        boolean declaresStackAlone(final Object type) {
            return ((QuantityType) type).readsStackAlone(settings);
        }

        @Override
        public boolean readsStackAlone() {
            return resolved().readsStackAlone();
        }

        @Override
        public boolean answersOnClient() {
            return resolved().answersOnClient();
        }

        @Override
        public double value(final RuleContext ctx) {
            final Resolved<Quantity> r = resolved();
            final Quantity q = r.rule();
            if (q == null) return 0.0;
            if (ctx.level().isClientSide() && !r.answersOnClient()) {
                warnServerOnly();
                return 0.0;
            }
            final double v = q.value(ctx);
            if (Double.isFinite(v)) return v;
            if (warned.compareAndSet(false, true)) {
                LOG.warn("Heddle: the {} rule {} answered {}, which is not a finite number; it answers 0 instead (logged once for this rule): {}",
                        kind.word, id, v, source);
            }
            return 0.0;
        }

        @Override
        public JsonElement source() {
            return source;
        }

        @Override
        public String toString() {
            return "Quantity[" + id + "]";
        }
    }

    static final class BoundOutcome extends Bound<Outcome> implements Outcome {
        BoundOutcome(final Reader reader, final ResourceLocation id, final JsonObject settings, final JsonElement source) {
            super(reader, RuleKind.OUTCOME, id, settings, source);
        }

        @Override
        DataResult<Outcome> parseWith(final Object type, final RuleReader parseReader) {
            return ((OutcomeType) type).parse(settings, parseReader);
        }

        @Override
        boolean declaresClient(final Object type) {
            // Outcomes never run on a client (since 0.2.0); OutcomeType.answersOnClient is for symmetry and its answer is ignored.
            return false;
        }

        @Override
        boolean declaresStackAlone(final Object type) {
            return false;
        }

        @Override
        public boolean answersOnClient() {
            return false;
        }

        @Override
        public void apply(final RuleContext ctx, final Outputs outputs) {
            if (ctx.level().isClientSide()) {
                warnServerOnly();
                return;
            }
            final Outcome o = current();
            if (o != null) o.apply(ctx, outputs);
        }

        @Override
        public JsonElement source() {
            return source;
        }

        @Override
        public String toString() {
            return "Outcome[" + id + "]";
        }
    }

    /** Words about one named subject: "the item is Stick (tool)". */
    private static Component ofSubject(final Component words, final String subject) {
        return Component.translatableWithFallback("heddle.rule.says_of", "%s (%s)", Builtins.grouped(words), RuleWords.plain(subject));
    }

    /** The words of a condition no type stands behind here: one of the game's predicates by the name of its test, any other by its type's. */
    private static Component unread(final ResourceLocation id, final JsonObject settings) {
        if (!id.equals(Reader.PREDICATE)) return RuleWords.condition(id);
        final String test = settings.get("predicate") instanceof JsonObject p && p.get("condition") instanceof JsonPrimitive n ? n.getAsString() : id.getPath();
        return Builtins.say("heddle.condition.predicate.says", "the game's test \"%s\" holds", RuleWords.plain(test.substring(test.indexOf(':') + 1)));
    }

    /** What a quantity read from data resolved to: its type's own, past the wrappings of data and subject. */
    @Nullable
    static Quantity typeOf(final Quantity q) {
        if (q instanceof FocusedQuantity f) return f.inner.current();
        return q instanceof BoundQuantity b ? b.current() : q;
    }

    static Component noSubjectReason(final String name) {
        return Component.translatableWithFallback("heddle.rule.no_subject", "No subject named %s", name);
    }

    /**
     * A condition written with {@code "subject"}: tested on the context focused on that subject. A missing subject, or an
     * entity that is gone, says no (with the rule's own reason when it has one); nothing is logged, since an empty input
     * is a normal answer.
     */
    static final class FocusedCondition implements Condition {
        private final BoundCondition inner;
        private final String subject;
        @Nullable private final Component reasonOverride;

        FocusedCondition(final BoundCondition inner, final String subject, @Nullable final Component reasonOverride) {
            this.inner = inner;
            this.subject = subject;
            this.reasonOverride = reasonOverride;
        }

        @Override
        public Component says() {
            return inner.words != null ? inner.words : ofSubject(inner.says(), subject);
        }

        @Override
        public boolean answersOnClient() {
            return inner.answersOnClient();
        }

        int clientWarningsLogged() {
            return inner.clientWarningsLogged();
        }

        @Override
        public Verdict test(final RuleContext ctx) {
            // An unknown type skips the client check and answers as on a server (Gemini's last pass, finding 2).
            if (ctx.level().isClientSide() && inner.refusesOnClient()) {
                inner.warnServerOnly();
                return Verdict.no(reasonOverride != null ? reasonOverride : serverOnlyReason());
            }
            final RuleContext focused = ctx.focus(subject).orElse(null);
            if (focused == null) return Verdict.no(reasonOverride != null ? reasonOverride : noSubjectReason(subject));
            return inner.test(focused);
        }

        @Override
        public JsonElement source() {
            return inner.source();
        }

        @Override
        public String toString() {
            return inner + "@" + subject;
        }
    }

    /** A quantity written with {@code "subject"}: 0 for a missing subject or an entity that is gone. */
    static final class FocusedQuantity implements Quantity {
        private final BoundQuantity inner;
        private final String subject;

        FocusedQuantity(final BoundQuantity inner, final String subject) {
            this.inner = inner;
            this.subject = subject;
        }

        @Override
        public Component says() {
            return inner.words != null ? inner.words : ofSubject(inner.says(), subject);
        }

        @Override
        public Component saysValue(final double value) {
            return inner.saysValue(value);
        }

        @Override
        public boolean answersOnClient() {
            return inner.answersOnClient();
        }

        int clientWarningsLogged() {
            return inner.clientWarningsLogged();
        }

        @Override
        public double value(final RuleContext ctx) {
            // An unknown type skips the client check and answers as on a server (Gemini's last pass, finding 2).
            if (ctx.level().isClientSide() && inner.refusesOnClient()) {
                inner.warnServerOnly();
                return 0.0;
            }
            final RuleContext focused = ctx.focus(subject).orElse(null);
            return focused == null ? 0.0 : inner.value(focused);
        }

        @Override
        public JsonElement source() {
            return inner.source();
        }

        @Override
        public String toString() {
            return inner + "@" + subject;
        }
    }

    /**
     * An outcome written with {@code "subject"}: run on the context focused on that subject (a named slot's current stack
     * standing in for it) with a view of that one slot as its outputs: an empty view for an input (a subject with no
     * slot) or an entity. Does nothing when there is neither a slot nor a subject by that name, or the entity is gone.
     */
    static final class FocusedOutcome implements Outcome {
        private final BoundOutcome inner;
        private final String subject;

        FocusedOutcome(final BoundOutcome inner, final String subject) {
            this.inner = inner;
            this.subject = subject;
        }

        @Override
        public boolean answersOnClient() {
            return inner.answersOnClient();
        }

        int clientWarningsLogged() {
            return inner.clientWarningsLogged();
        }

        @Override
        public void apply(final RuleContext ctx, final Outputs outputs) {
            if (ctx.level().isClientSide()) {
                inner.warnServerOnly();
                return;
            }
            final RuleContext focused = ctx.focus(subject, outputs).orElse(null);
            if (focused == null) return;
            inner.apply(focused, outputs.focus(subject));
        }

        @Override
        public JsonElement source() {
            return inner.source();
        }

        @Override
        public String toString() {
            return inner + "@" + subject;
        }
    }

    /** A bare number where a quantity is expected. */
    record Constant(double value, JsonElement source) implements Quantity {
        @Override
        public double value(final RuleContext ctx) {
            return value;
        }

        @Override
        public Component says() {
            return RuleWords.number(value);
        }

        @Override
        public boolean answersOnClient() {
            return true;
        }

        @Override
        public boolean readsStackAlone() {
            return true;
        }
    }
}
