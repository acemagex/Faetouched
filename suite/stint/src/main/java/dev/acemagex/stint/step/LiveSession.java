package dev.acemagex.stint.step;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.stint.api.LiveMechanic;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;

/**
 * {@code stint:live_session}: a time-gated step on a zone (its {@code length} the session's length on the world's clock)
 * that runs a live mechanic named in its settings (Stint 0.9.0; a stub before it). The step type holds only what its data
 * says and which mechanic its acts belong to; the sessions themselves are the engine's ({@link Host}).
 */
public final class LiveSession implements StepType<LiveSession.Settings, Unit, Object> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "live_session");
    /** Where the step's shown data names its mechanic, so a client knows whose views and acts they are. */
    public static final String SHOWN_MECHANIC = "mechanic";
    private static final StepFormat<Unit> STATE = StepFormat.of(Codec.unit(Unit.INSTANCE), () -> Unit.INSTANCE);

    /** How often a session's views may be sent, a second. */
    public static final int DEFAULT_CHANGES = 4;
    public static final int MAX_CHANGES = 10;

    /** The mechanic, its own settings, and how many of its views a second its watchers are sent at most. */
    public record Settings(ResourceLocation mechanicId, LiveMechanic<?, ?, ?, ?> mechanic, Object mechanicSettings, int changesPerSecond) { }

    /** The engine's side of a live session. */
    public interface Host {
        void begin(StepContext<Settings, Unit> ctx);

        void act(StepAct<Settings, Unit, Object> act);

        void deadline(StepContext<Settings, Unit> ctx);

        void left(StepContext<Settings, Unit> ctx);
    }

    private final Function<ResourceLocation, Optional<LiveMechanic<?, ?, ?, ?>>> mechanics;
    private final Host host;

    public LiveSession(final Function<ResourceLocation, Optional<LiveMechanic<?, ?, ?, ?>>> mechanics, final Host host) {
        this.mechanics = mechanics;
        this.host = host;
    }

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        final JsonObject json = in.json();
        for (final String k : json.keySet()) {
            if (!k.equals("mechanic") && !k.equals("mechanic_settings") && !k.equals("changes_per_second")) return DataResult.error(() -> "stint:live_session has no key \"" + k + "\"");
        }
        final ResourceLocation id = json.has("mechanic") && json.get("mechanic").isJsonPrimitive() ? ResourceLocation.tryParse(json.get("mechanic").getAsString()) : null;
        if (id == null) return DataResult.error(() -> "stint:live_session names its \"mechanic\" (an ID)");
        final Optional<LiveMechanic<?, ?, ?, ?>> m = mechanics.apply(id);
        if (m.isEmpty()) return DataResult.error(() -> "no live mechanic " + id + " is registered");
        final JsonObject own = json.has("mechanic_settings") && json.get("mechanic_settings").isJsonObject() ? json.getAsJsonObject("mechanic_settings") : new JsonObject();
        final DataResult<?> s = m.get().settings(new StepSettings(own, in.rules(), in.sequence(), in.step()));
        if (s.error().isPresent()) return DataResult.error(() -> id + ": " + s.error().get().message());
        int changes = DEFAULT_CHANGES;
        if (json.has("changes_per_second")) {
            final com.google.gson.JsonElement c = json.get("changes_per_second");
            final double v = c.isJsonPrimitive() && c.getAsJsonPrimitive().isNumber() ? c.getAsDouble() : Double.NaN;
            if (!(v >= 1 && v <= MAX_CHANGES) || v != Math.rint(v)) return DataResult.error(() -> "\"changes_per_second\" is a whole number from 1 to " + MAX_CHANGES + ", not " + c);
            changes = (int) v;
        }
        return DataResult.success(new Settings(id, m.get(), s.result().orElseThrow(), changes));
    }

    @Override
    public StepFormat<Unit> state() {
        return STATE;
    }

    /** No act belongs to the step type itself: each is its mechanic's ({@link #acts(Settings)}). */
    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Object> acts() {
        return StreamCodec.of((b, a) -> {
            throw new IllegalArgumentException("a live session's acts are its mechanic's");
        }, b -> {
            throw new IllegalArgumentException("a live session's acts are its mechanic's");
        });
    }

    @Override
    public Class<Object> actType() {
        return Object.class;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, ?> acts(final Settings s) {
        return s.mechanic().acts();
    }

    @Override
    public Class<?> actType(final Settings s) {
        return s.mechanic().actType();
    }

    @Override
    public boolean clientActs() {
        return true;
    }

    @Override
    public Set<OnFail> offers() {
        return EnumSet.of(OnFail.COUNT_AS_MISSED, OnFail.FAIL_STINT);
    }

    @Override
    public void begin(final StepContext<Settings, Unit> ctx) {
        host.begin(ctx);
    }

    @Override
    public void act(final StepAct<Settings, Unit, Object> act) {
        host.act(act);
    }

    @Override
    public void deadline(final StepContext<Settings, Unit> ctx) {
        host.deadline(ctx);
    }

    @Override
    public void left(final StepContext<Settings, Unit> ctx) {
        host.left(ctx);
    }

    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, Unit> ctx) {
        final CompoundTag t = new CompoundTag();
        t.putString(SHOWN_MECHANIC, ctx.settings().mechanicId().toString());
        return Optional.of(t);
    }
}
