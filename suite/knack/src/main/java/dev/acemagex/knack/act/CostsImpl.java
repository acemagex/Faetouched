package dev.acemagex.knack.act;

import dev.acemagex.heddle.api.Charge;
import dev.acemagex.heddle.api.PlayerActions;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.knack.api.CostSpec;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackContext;
import dev.acemagex.knack.api.KnackCostRefused;
import dev.acemagex.knack.api.KnackCosts;
import dev.acemagex.knack.api.Knacks;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * Knack's {@link KnackCosts}: every cost through Heddle's {@code PlayerActions.charge}, which never takes a tool's last
 * point (api-sketch-0.1.md, section 3.5; P8).
 */
public final class CostsImpl implements KnackCosts {

    private final Supplier<PlayerActions> actions;
    private final Knacks knacks;
    private final Map<UUID, Long> toldAt = new ConcurrentHashMap<>();

    public CostsImpl(final Supplier<PlayerActions> actions, final Knacks knacks) {
        this.actions = actions;
        this.knacks = knacks;
    }

    @Override
    public int amount(final KnackContext<?> knack, final CostWhen when) {
        final Optional<CostSpec> cost = knack.knack().cost(when);
        if (cost.isEmpty()) return 0;
        final ItemStack stack = knack.carried().map(c -> c.stack()).orElse(knack.player().getItemInHand(InteractionHand.MAIN_HAND));
        final RuleContext ctx = RuleContext.of(knack.player().level()).actor(knack.player()).item(stack).build();
        return rounded(cost.get().amount().value(ctx));
    }

    /** A cost's amount: rounded to the nearest whole number, never below 0; 0 for a value that is not finite. */
    public static int rounded(final double v) {
        if (!Double.isFinite(v)) return 0;
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, Math.round(v)));
    }

    private static ServerPlayer server(final KnackContext<?> knack) {
        if (!(knack.player() instanceof ServerPlayer p)) throw new IllegalStateException("Knack: a cost is taken on the server only");
        return p;
    }

    @Override
    public Charge check(final KnackContext<?> knack, final CostWhen when, @Nullable final BlockPos breakingNext) {
        final int amount = amount(knack, when);
        if (amount <= 0) return new Charge.Taken(0);
        return actions.get().charge(server(knack), InteractionHand.MAIN_HAND, amount, breakingNext, true);
    }

    @Override
    public Charge take(final KnackContext<?> knack, final CostWhen when, @Nullable final BlockPos breakingNext) {
        final int amount = amount(knack, when);
        if (amount <= 0) return new Charge.Taken(0);
        final ServerPlayer p = server(knack);
        final Charge c = actions.get().charge(p, InteractionHand.MAIN_HAND, amount, breakingNext, false);
        if (c instanceof Charge.WouldBreak wb) refused(knack, when, wb, Optional.ofNullable(breakingNext));
        return c;
    }

    /** Tells the player (at most once a second) and the behaviour. */
    private void refused(final KnackContext<?> knack, final CostWhen when, final Charge.WouldBreak wb, final Optional<BlockPos> pos) {
        final ServerPlayer p = server(knack);
        final long now = p.level().getGameTime();
        final Long last = toldAt.get(p.getUUID());
        if (last == null || now - last >= 20 || now < last) {
            toldAt.put(p.getUUID(), now);
            p.displayClientMessage(Component.translatable("knack.cost.would_break"), true);
        }
        tell(knack, when, wb, pos, p);
    }

    @SuppressWarnings("unchecked")
    private static <S> void tell(final KnackContext<S> knack, final CostWhen when, final Charge.WouldBreak wb, final Optional<BlockPos> pos, final ServerPlayer p) {
        try {
            knack.knack().behaviour().costRefused(new KnackCostRefused<>(p, knack, when, wb, pos));
        } catch (final RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(CostsImpl.class).error("Knack: {}'s behaviour threw in costRefused", knack.id(), e);
        }
    }

    public void forget(final UUID player) {
        toldAt.remove(player);
    }
}
