package dev.acemagex.knack.behaviour.strike;

import dev.acemagex.heddle.api.BreakRequest;
import dev.acemagex.heddle.api.BreakResult;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TimedHit;
import dev.acemagex.heddle.api.TimedInput;
import dev.acemagex.heddle.api.TimedInputHandler;
import dev.acemagex.heddle.api.TimedState;
import dev.acemagex.heddle.api.TimedTarget;
import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackContext;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The strike's server half, Heddle's {@link TimedInputHandler} for {@code knack:timed_strike}: engaged while the held
 * stack carries the beat's knack (the owner's key is the knack's ID); applies to a block the strike may break; a hit
 * breaks it through {@code KnackCosts.strike}, which pays the strike's cost and the tool's per-block costs before it
 * breaks anything, and shows a refusal on the action bar.
 */
public final class StrikeHandler implements TimedInputHandler {

    public static final StrikeHandler INSTANCE = new StrikeHandler();

    private StrikeHandler() {
    }

    /** The held stack's context for the beat's knack, typed, if it carries it. */
    static Optional<KnackContext<TimedStrike.Settings>> held(final ServerPlayer player, final TimedInput input) {
        final ResourceLocation knack = ResourceLocation.tryParse(input.owner().key());
        if (knack == null) return Optional.empty();
        for (final KnackContext<TimedStrike.Settings> k : KnackApi.knacks().held(player, TimedStrike.INSTANCE)) {
            if (k.id().equals(knack)) return Optional.of(k);
        }
        return Optional.empty();
    }

    /** Whether a refusal is Knack's "This would break your tool", which Knack shows itself. */
    static boolean aboutTheCost(final Component reason) {
        return reason.getContents() instanceof TranslatableContents t && COST_KEY.equals(t.getKey());
    }

    static final String COST_KEY = "knack.cost.would_break";

    @Override
    public boolean engaged(final TimedState state) {
        return held(state.player(), state.input()).isPresent();
    }

    @Override
    public boolean applies(final TimedTarget target) {
        return held(target.player(), target.input()).map(k -> TimedStrike.applies(
                HeddleApi.tools().correctFor(target.player().getMainHandItem(), target.state()),
                target.state().getDestroySpeed(target.player().level(), target.pos()), k.settings().maxHardness())).orElse(false);
    }

    @Override
    public void hit(final TimedHit hit) {
        held(hit.player(), hit.input()).ifPresent(k -> {
            final BreakResult r = KnackApi.costs().strike(k, hit.pos(), BreakRequest.of(TimedStrike.ID).maxHardness(k.settings().maxHardness()));
            // a refusal for the cost was already shown by Knack, at most once a second; show only the others
            if (r instanceof BreakResult.Refused refused && !aboutTheCost(refused.reason())) hit.player().displayClientMessage(refused.reason(), true);
        });
    }
}
