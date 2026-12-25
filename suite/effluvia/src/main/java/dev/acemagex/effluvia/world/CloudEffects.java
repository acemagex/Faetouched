package dev.acemagex.effluvia.world;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.WornSlot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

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

    /** @param masks the items that, worn, keep all of it off */
    private record Does(List<Potion> potions, List<Hit> hits, Set<Item> masks) {
    }

    /** What an entity had on its head, and until when that is taken as still so: a body touches many cells in a tick. */
    private record Head(long until, Set<Item> items) {
    }

    /** Ticks for which a look at an entity's head holds. */
    private static final int LOOK_HOLDS = 10;

    private final Map<CloudBlock, Does> byCloud = new HashMap<>();
    private final Map<LivingEntity, Head> heads = new WeakHashMap<>();

    void add(final CloudBlock cloud, final GasFile gas, final List<Definitions.Mask> masks) {
        if (gas.effects().isEmpty()) {
            return;
        }
        final Does does = new Does(new ArrayList<>(), new ArrayList<>(), masks.stream().filter(m -> m.gases().contains(gas.id()))
                .map(m -> BuiltInRegistries.ITEM.get(ResourceLocation.parse(m.item()))).collect(Collectors.toSet()));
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
        if (does == null || isMasked(entity, does.masks)) {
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

    private boolean isMasked(final LivingEntity entity, final Set<Item> masks) {
        if (masks.isEmpty()) {
            return false;
        }
        final long now = entity.level().getGameTime();
        Head head = heads.get(entity);
        if (head == null || now >= head.until || head.until - now > LOOK_HOLDS) {
            head = new Head(now + LOOK_HOLDS, onHead(entity));
            heads.put(entity, head);
        }
        return head.items.stream().anyMatch(masks::contains);
    }

    /** The head's armour slot, and whatever Curios has it wear. */
    private static Set<Item> onHead(final LivingEntity entity) {
        return HeddleApi.worn().of(entity).stream()
                .filter(w -> w.slot().group().equals(WornSlot.CURIOS) || w.slot().id().equals(EquipmentSlot.HEAD.getName()))
                .map(w -> w.stack().getItem()).collect(Collectors.toSet());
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
