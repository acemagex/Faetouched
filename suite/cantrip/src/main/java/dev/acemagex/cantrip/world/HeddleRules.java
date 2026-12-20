package dev.acemagex.cantrip.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.cantrip.engine.Combatant;
import dev.acemagex.cantrip.engine.Event;
import dev.acemagex.cantrip.engine.RuleHost;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.staff.Staves;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;

/** Heddle's rules for the engine, over real contexts [contract 2.9]. A rule that throws answers as if it were not there and is
 *  logged once, so a pack's mistake never stops a fight. */
final class HeddleRules implements RuleHost {

    private static final Logger LOG = LogUtils.getLogger();

    private final World world;
    private final Set<String> told = new HashSet<>();

    HeddleRules(final World world) {
        this.world = world;
    }

    private void failed(final Object rule, final RuntimeException e) {
        if (told.add(String.valueOf(rule))) LOG.error("Cantrip: a rule failed, and is taken as not there: {}", rule, e);
    }

    @Override
    public double quantity(final Quantity q, final RuleContext ctx) {
        try {
            return q.value(ctx);
        } catch (final RuntimeException e) {
            failed(q.source(), e);
            return 0;
        }
    }

    @Override
    public boolean condition(final Condition c, final RuleContext ctx) {
        try {
            return c.test(ctx).passed();
        } catch (final RuntimeException e) {
            failed(c.source(), e);
            return false;
        }
    }

    @Override
    public void outcome(final Outcome o, final RuleContext ctx) {
        try {
            o.apply(ctx, Outputs.builder().build());
        } catch (final RuntimeException e) {
            failed(o.source(), e);
        }
    }

    @Override
    public RuleContext of(final Combatant c) {
        final Entity e = ((LivingCombatant) c).entity();
        final RuleContext.Builder b = RuleContext.of(world.level).position(e.blockPosition()).entity(e);
        if (e instanceof ServerPlayer p) b.actor(p);
        return b.build();
    }

    /** The number is not in the context: {@code cantrip:break_step} asks the battle for it, by the context's entity. */
    @Override
    public RuleContext of(final Combatant c, final ResourceLocation number, final double value) {
        return of(c);
    }

    @Override
    public RuleContext event(final Event e, final UUID bearer) {
        final RuleContext.Builder b = RuleContext.of(world.level);
        e.position().ifPresent(p -> b.position(BlockPos.containing(p)));
        world.living(bearer).ifPresent(x -> {
            b.entity(x);
            if (x instanceof ServerPlayer p) b.actor(p);
        });
        e.caster().flatMap(world::living).ifPresent(x -> b.entitySubject("caster", x));
        e.target().flatMap(world::living).ifPresent(x -> b.entitySubject("target", x));
        final Staves staves = world.staves;
        e.caster().flatMap(staves::stack).ifPresent(s -> b.itemSubject("staff", s));
        final Optional<StaffData> staff = e.caster().flatMap(staves::bearing).map(x -> x.data());
        if (staff.isPresent() && e.record().slot() >= 0) {
            final StaffData.Face f = staff.get().faces().get(e.record().slot());
            if (!f.gem().isEmpty()) b.itemSubject("gem", f.gem().stack());
        }
        return b.build();
    }
}
