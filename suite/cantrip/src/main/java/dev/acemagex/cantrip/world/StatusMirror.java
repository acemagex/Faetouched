package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.Model;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** What a status does to the game's own body [contract 2.10]: its mob effects, for as long as it lasts, and a root, which holds
 *  its bearer's speed at nothing. A blink still moves the rooted; a push does too. */
final class StatusMirror {

    static final ResourceLocation ROOT = Cantrip.id("root");
    private static final List<Holder<Attribute>> HELD = List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED, Attributes.JUMP_STRENGTH);

    private final World world;

    StatusMirror(final World world) {
        this.world = world;
    }

    void changed(final Battle.StatusChange c) {
        final Optional<LivingEntity> e = world.living(c.who());
        if (e.isEmpty()) return;
        final Defs.Status d = Cantrip.definitions().statuses().get(c.status());
        if (d != null) for (final Model.MobEffectSpec m : d.mobEffects()) effect(e.get(), m, c);
        hold(e.get());
    }

    private static void effect(final LivingEntity e, final Model.MobEffectSpec m, final Battle.StatusChange c) {
        final Optional<Holder.Reference<MobEffect>> effect = BuiltInRegistries.MOB_EFFECT.getHolder(m.effect());
        if (effect.isEmpty()) return;
        if (c.stacks() > 0) {
            e.addEffect(new MobEffectInstance(effect.get(), c.ticksLeft().orElse(MobEffectInstance.INFINITE_DURATION), m.amplifier(), false, false, true));
            return;
        }
        // Only ours: a stronger one of the game's own (a potion) stays.
        final MobEffectInstance has = e.getEffect(effect.get());
        if (has != null && has.getAmplifier() == m.amplifier() && !has.isVisible()) e.removeEffect(effect.get());
    }

    /** Held while any status it has holds it. */
    void hold(final LivingEntity e) {
        final boolean held = world.battle.statuses().of(e.getUUID()).keySet().stream().map(Cantrip.definitions().statuses()::get).anyMatch(d -> d != null && d.controls().root());
        for (final Holder<Attribute> a : HELD) {
            final AttributeInstance i = e.getAttribute(a);
            if (i == null) continue;
            if (!held) i.removeModifier(ROOT);
            else if (!i.hasModifier(ROOT)) i.addTransientModifier(new AttributeModifier(ROOT, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
