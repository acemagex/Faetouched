package dev.acemagex.pollard.log;

import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.FindContext;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetFound;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TargetKind;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSettings;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.pollard.rules.Cuts;
import dev.acemagex.pollard.rules.LogRules;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.stint.api.StintApi;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;

/**
 * {@code pollard:log}: a felled log lying on the ground, known by its own UUID, so it stays the same target wherever it comes
 * to lie. Its numbers: {@code length} (blocks), {@code radius} (pixels, at the butt) and {@code limbs}.
 */
public final class LogKind implements TargetKind {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("pollard", "log");

    @Override
    public DataResult<TargetSpec> parse(final TargetSettings settings) {
        return LogRules.read(settings.json()).map(rules -> new Lying(settings.kind(), rules));
    }

    static TargetIdentity identity(final FelledLog log) {
        return TargetIdentity.ofEntity(ID, log.getUUID());
    }

    /** The log a stint is about, where it is loaded. */
    static Optional<FelledLog> log(final MinecraftServer server, final TargetIdentity identity) {
        if (!(identity.id() instanceof TargetId.OfEntity id)) return Optional.empty();
        return HeddleApi.targets().entity(server, id.uuid()).filter(FelledLog.class::isInstance).map(FelledLog.class::cast);
    }

    private record Lying(ResourceLocation kind, LogRules rules) implements TargetSpec {

        @Override
        public TargetFound find(final FindContext ctx) {
            if (!(ctx.touched() instanceof Touched.OfEntity touched) || !(touched.entity() instanceof FelledLog log) || log.timber().isEmpty()) return new TargetFound.NotThis();
            if (ctx.player().isPresent() && !handled(ctx.player().get())) return new TargetFound.NotThis();
            if (Cuts.next(log.timber().get()).isEmpty()) return new TargetFound.Refused(Component.translatable("pollard.log.a_length"));
            final Optional<Component> no = ctx.player().flatMap(player -> refusal(log, player));
            if (no.isPresent()) return new TargetFound.Refused(no.get());
            return new TargetFound.Found(new Target(identity(log), List.of()));
        }

        /** Whether this player touches as the file asks. */
        private boolean handled(final ServerPlayer player) {
            return (!rules.sneaking() || player.isSecondaryUseActive()) && (rules.with().isEmpty() || rules.with().get().is(player.getMainHandItem()));
        }

        /** Asked before the work begins. Once it has, whoever clicks takes it up, and is asked before they cut. */
        private static Optional<Component> refusal(final FelledLog log, final ServerPlayer player) {
            return !log.held() && StintApi.records(player.server).get(identity(log)).isPresent() ? Optional.empty() : Handling.refusal(log, player);
        }

        /** A log that is no more tells so itself, by leaving its level; one that is not found is not loaded. */
        @Override
        public StillThere stillThere(final TargetQuery query) {
            return log(query.server(), query.target().identity()).isPresent() ? StillThere.THERE : StillThere.UNKNOWN;
        }

        @Override
        public Map<String, Double> numbers(final TargetQuery query) {
            return log(query.server(), query.target().identity()).flatMap(FelledLog::timber).map(Lying::numbers).orElse(Map.of());
        }

        private static Map<String, Double> numbers(final Timber timber) {
            return Map.of("length", (double) timber.length(), "radius", (double) timber.radius(0), "limbs", (double) timber.limbs().size());
        }

        @Override
        public Set<EntityType<?>> claimEntities() {
            return Set.of(Logs.FELLED_LOG.get());
        }
    }
}
