package dev.acemagex.stint;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.FindContext;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.TargetFound;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.TypeLookup;
import dev.acemagex.stint.api.Acts;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.data.Readers;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;

/**
 * What Stint's plain tests read with: a real Heddle rule reader over Heddle's built-ins (as Knack's tests use; tests
 * may name Heddle's internals, the jars may not), two test step types, and a stand-in for Heddle's target reading that
 * takes {@code "kind"} and keeps the rest unread (Heddle's own kinds are Heddle's to test).
 */
public final class TestEnv {

    public static final ResourceLocation PLAIN = ResourceLocation.parse("test:plain");
    public static final ResourceLocation ANY_FAIL = ResourceLocation.parse("test:any_fail");
    public static final Reader RULES = rules();
    private static final Map<ResourceLocation, StepType<?, ?, ?>> TYPES = new HashMap<>();

    static {
        TYPES.put(PLAIN, new Plain(EnumSet.of(OnFail.COUNT_AS_MISSED)));
        TYPES.put(ANY_FAIL, new Plain(EnumSet.allOf(OnFail.class)));
        TYPES.put(ResourceLocation.parse("stint:live_session"), new Plain(EnumSet.allOf(OnFail.class)));
        TYPES.put(dev.acemagex.stint.step.Mark.ID, dev.acemagex.stint.step.Mark.INSTANCE);
        TYPES.put(dev.acemagex.stint.step.SetProps.ID, new dev.acemagex.stint.step.SetProps());
        TYPES.put(dev.acemagex.stint.step.BeatStep.ID, new dev.acemagex.stint.step.BeatStep());
        TYPES.put(dev.acemagex.stint.step.Drive.ID, new dev.acemagex.stint.step.Drive());
        TYPES.put(dev.acemagex.stint.step.RecallStep.ID, new dev.acemagex.stint.step.RecallStep());
        TYPES.put(dev.acemagex.stint.step.HammerStep.ID, new dev.acemagex.stint.step.HammerStep());
        TYPES.put(dev.acemagex.stint.step.SoundStep.ID, new dev.acemagex.stint.step.SoundStep());
        TYPES.put(dev.acemagex.stint.step.TraceStep.ID, new dev.acemagex.stint.step.TraceStep(id -> id.equals(dev.acemagex.stint.step.WebSource.ID)
                ? Optional.of(dev.acemagex.stint.step.WebSource.INSTANCE) : points(id)));
        TYPES.put(dev.acemagex.stint.step.ChiselStep.ID, new dev.acemagex.stint.step.ChiselStep(id -> id.equals(dev.acemagex.stint.step.WebSource.ID)
                ? Optional.of(dev.acemagex.stint.step.WebSource.INSTANCE) : points(id)));
        TYPES.put(dev.acemagex.stint.step.CarveStep.ID, new dev.acemagex.stint.step.CarveStep());
        TYPES.put(dev.acemagex.stint.link.LinkStep.ID, new dev.acemagex.stint.link.LinkStep());
    }

    private static Optional<dev.acemagex.stint.api.TracePathSource> points(final ResourceLocation id) {
        return id.equals(dev.acemagex.stint.step.PointsSource.ID) ? Optional.of(dev.acemagex.stint.step.PointsSource.INSTANCE)
                : id.equals(dev.acemagex.stint.table.SideSource.ID) ? Optional.of(new dev.acemagex.stint.table.SideSource()) : Optional.empty();
    }

    public static final Readers.Env ENV = new Readers.Env(RULES, id -> Optional.ofNullable(TYPES.get(id)), TestEnv::target);

    private TestEnv() {
    }

    private static Reader rules() {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.fixJava();
        return new Reader(lookup, null);
    }

    private static DataResult<TargetSpec> target(final JsonObject json, final Set<String> callerKeys, final dev.acemagex.heddle.api.RuleReader rules) {
        final JsonElement k = json.get("kind");
        if (k == null) return DataResult.error(() -> "no kind");
        final ResourceLocation kind = ResourceLocation.parse(k.getAsString().contains(":") ? k.getAsString() : "heddle:" + k.getAsString());
        return DataResult.success(new TargetSpec() {
            @Override
            public ResourceLocation kind() {
                return kind;
            }

            @Override
            public TargetFound find(final FindContext ctx) {
                return new TargetFound.NotThis();
            }

            @Override
            public StillThere stillThere(final TargetQuery query) {
                return StillThere.UNKNOWN;
            }
        });
    }

    public static JsonObject json(final String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    /** A step type with no settings, an int state and no acts. */
    public record Plain(Set<OnFail> offered) implements StepType<Unit, Integer, Unit> {
        @Override
        public DataResult<Unit> settings(final StepSettings in) {
            return in.json().keySet().isEmpty() ? DataResult.success(Unit.INSTANCE) : DataResult.error(() -> "no settings, not " + in.json().keySet());
        }

        @Override
        public StepFormat<Integer> state() {
            return StepFormat.of(Codec.INT, () -> 0);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Unit> acts() {
            return Acts.none();
        }

        @Override
        public Class<Unit> actType() {
            return Unit.class;
        }

        @Override
        public Map<String, Double> numbers(final Unit settings, final Integer state) {
            return Map.of("told", (double) state);
        }

        @Override
        public Set<OnFail> offers() {
            return offered;
        }

        @Override
        public void begin(final StepContext<Unit, Integer> ctx) {
        }
    }
}
