package dev.acemagex.qualia.rule;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.Shape;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code qualia:quale_is}, a condition: the quale passes a test its shape offers ({@code at_least}, {@code at_most},
 * {@code exactly}, and for labels {@code has} and {@code lacks}), written as the rule's one key that is not one of its
 * own settings or Heddle's ({@link RuleReader#reserved}), with its value written as the shape reads data. Checked when
 * the rule is read if the quale is declared then (and no reload is under way), else at its first answer, which then
 * logs once and says no.
 */
public final class QualeIs implements Condition {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("qualia", "quale_is");
    /** The rule's own settings; Heddle's keys ({@link RuleReader#reserved}) are skipped too, and the one other key is its test. */
    private static final Set<String> OWN = Set.of("quale", "carrier");

    private final QualiaCore core;
    private final JsonObject source;
    private final ResourceLocation quale;
    private final Optional<Carrier> carrier;
    private final String test;
    private final JsonElement written;

    /** The test resolved against one definition, kept until the definitions reload: one volatile holder, read once. */
    private volatile Resolved resolved;

    private record Resolved(Quale quale, DataResult<IntPredicate> test) {
    }

    private QualeIs(final QualiaCore core, final JsonObject source, final ResourceLocation quale, final Optional<Carrier> carrier, final String test, final JsonElement written) {
        this.core = core;
        this.source = source.deepCopy();
        this.quale = quale;
        this.carrier = carrier;
        this.test = test;
        this.written = written.deepCopy();
    }

    public static ConditionType type(final QualiaCore core) {
        return new ConditionType() {
            @Override
            public DataResult<Condition> parse(final JsonObject settings, final RuleReader reader) {
                final DataResult<ResourceLocation> q = RuleSupport.quale(settings);
                if (q.error().isPresent()) return q.map(x -> null);
                final DataResult<Optional<Carrier>> c = RuleSupport.carrier(settings);
                if (c.error().isPresent()) return c.map(x -> null);
                String test = null;
                for (final String key : settings.keySet()) {
                    if (OWN.contains(key) || RuleReader.reserved(key)) continue;
                    if (Shape.reserved(key)) return DataResult.error(() -> "quale_is: \"" + key + "\" is not a test");
                    if (test != null) return DataResult.error(() -> "quale_is: one test, not two (\"" + key + "\" as well)");
                    test = key;
                }
                if (test == null) return DataResult.error(() -> "quale_is: needs one test, such as at_least, at_most, exactly or has");
                final QualeIs rule = new QualeIs(core, settings, q.getOrThrow(), c.getOrThrow(), test, settings.get(test));
                final Optional<Quale> declared = core.definitions().forReadCheck().get(q.getOrThrow());
                if (declared.isPresent()) {
                    final DataResult<IntPredicate> t = testFor(declared.get(), test, rule.written);
                    if (t.error().isPresent()) return t.map(x -> null);
                }
                return DataResult.success(rule);
            }

            /** Answers on a client (B-114, H8): reads a stack's component or an entity's synced attachment and the synced definitions, with no random draw. */
            @Override
            public boolean answersOnClient(final JsonObject settings) {
                return true;
            }

            /** 0.10.0: with the item named as its carrier. With none named the quale chooses, and it may choose the fluid or the entity. */
            @Override
            public boolean readsStackAlone(final JsonObject settings) {
                return RuleSupport.namesItem(settings);
            }
        };
    }

    private static DataResult<IntPredicate> testFor(final Quale q, final String test, final JsonElement written) {
        return q.shape().test(test, written).mapError(m -> "quale_is: " + q.id() + ": " + test + ": " + m);
    }

    private DataResult<IntPredicate> test(final Quale q) {
        final Resolved r = resolved;
        if (r != null && r.quale() == q) return r.test();
        final Resolved made = new Resolved(q, testFor(q, test, written));
        resolved = made;
        return made.test();
    }

    @Override
    public Verdict test(final RuleContext ctx) {
        final Optional<Quale> q = RuleSupport.resolve(core, quale, ctx, ID.toString());
        if (q.isEmpty()) return Verdict.no(Component.translatable("qualia.rule.undeclared", quale.toString()));
        final DataResult<IntPredicate> t = test(q.get());
        if (t.error().isPresent()) {
            final String why = t.error().get().message();
            RuleSupport.once(core.definitions().serverGeneration(), "error", "Qualia: a " + ID + " rule is wrong for " + quale + " as declared now: " + why);
            return Verdict.no(Component.translatable("qualia.rule.bad", quale.toString(), why));
        }
        final Carrier kind = RuleSupport.readCarrier(carrier, q.get(), ctx);
        final Optional<?> stack = QualiaCore.stackOf(ctx, kind);
        if (stack.isEmpty()) return Verdict.no(Component.translatable("qualia.rule.no_carrier", quale.toString(), kind.id()));
        final int found = core.read(stack.get(), kind, q.get());
        final boolean passed = t.getOrThrow().test(found);
        return Verdict.of(passed, Component.translatable("qualia.rule.quale_is", quale.toString(), test, written.toString(), q.get().shape().written(found).toString()));
    }

    @Override
    public JsonElement source() {
        return source.deepCopy();
    }
}
