package dev.acemagex.effluvia.world;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.data.GasFile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** What each gas does to a living thing inside it, from the gas files' {@code effects}. Server side only. */
final class CloudEffects {

    /** Ticks left at which a mob effect is given again, so that it is not given anew every tick. */
    private static final int RUNS_LOW = 40;
    /** Begins the key an entity keeps the time of its last hit under, one for each type of damage. */
    private static final String HIT_AT = "effluvia:hit/";

    private record Potion(Holder<MobEffect> effect, int ticks, int amplifier) {
    }

    private record Hit(ResourceKey<DamageType> type, float amount, int every) {
    }

    private record Does(List<Potion> potions, List<Hit> hits) {
    }

    private final Map<CloudBlock, Does> byCloud = new HashMap<>();

    void add(final CloudBlock cloud, final GasFile gas) {
        if (gas.effects().isEmpty()) {
            return;
        }
        final Does does = new Does(new ArrayList<>(), new ArrayList<>());
        for (final GasFile.Effect effect : gas.effects()) {
            switch (effect) {
                case final GasFile.Potion p -> does.potions.add(new Potion(
                        BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(p.effect())).orElseThrow(), p.seconds() * 20, p.amplifier()));
                case final GasFile.Damage d -> does.hits.add(new Hit(
                        ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse(d.type())), (float) d.amount(), d.every()));
            }
        }
        byCloud.put(cloud, does);
    }

    void inside(final CloudBlock cloud, final LivingEntity entity) {
        final Does does = byCloud.get(cloud);
        if (does == null) {
            return;
        }
        for (final Potion p : does.potions) {
            final MobEffectInstance has = entity.getEffect(p.effect);
            if (has == null || !has.isInfiniteDuration() && has.getDuration() <= RUNS_LOW) {
                entity.addEffect(new MobEffectInstance(p.effect, p.ticks, p.amplifier));
            }
        }
        for (final Hit h : does.hits) {
            if (isTime(entity, h)) {
                entity.hurt(entity.damageSources().source(h.type), h.amount);
            }
        }
    }

    /** Notes the hit too: one entity in many cells, or in clouds of two gases that hurt alike, is hit once. */
    private static boolean isTime(final LivingEntity entity, final Hit h) {
        final CompoundTag data = entity.getPersistentData();
        final String key = HIT_AT + h.type.location();
        final long now = entity.level().getGameTime();
        final long since = now - data.getLong(key);
        if (data.contains(key) && since >= 0 && since < h.every) {
            return false;
        }
        data.putLong(key, now);
        return true;
    }
}
