package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.data.Nature;
import dev.acemagex.cantrip.engine.CastRecord;
import dev.acemagex.cantrip.engine.Combatant;
import dev.acemagex.cantrip.engine.Model;
import dev.acemagex.heddle.api.SmallBodies;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** A living entity as the engine sees it [contract 2.4, 2.13]. Made anew wherever one is asked for; it holds nothing. */
record LivingCombatant(LivingEntity entity, World world) implements Combatant {

    /** Entity types no spell touches, from the pack: wisps, people of the pack [contract 3.5]. */
    static final TagKey<EntityType<?>> SPARED = TagKey.create(Registries.ENTITY_TYPE, Cantrip.id("spared"));

    @Override
    public UUID id() {
        return entity.getUUID();
    }

    @Override
    public boolean alive() {
        return entity.isAlive();
    }

    @Override
    public boolean isPlayer() {
        return entity instanceof Player;
    }

    @Override
    public boolean spared() {
        return entity.isInvulnerable() || !entity.attackable() || entity.getType().is(SPARED) || entity instanceof Player p && (p.isCreative() || p.isSpectator());
    }

    @Override
    public double health() {
        return entity.getHealth();
    }

    @Override
    public double absorption() {
        return entity.getAbsorptionAmount();
    }

    @Override
    public double maxHealth() {
        return entity.getMaxHealth();
    }

    @Override
    public Nature nature() {
        return isPlayer() ? Nature.NONE : world.nature(entity.getType());
    }

    @Override
    public Vec3 position() {
        return entity.position();
    }

    @Override
    public boolean groundWithin(final double under) {
        return Aim.groundWithin(entity, under);
    }

    @Override
    public Vec3 middle() {
        return Aim.middle(entity);
    }

    /**
     * The game's own hurt: the element's damage type, the caster as the cause, nothing as what struck [contract 2.4 step 7].
     * Where a creature refuses it as a whole and the hit met a part of it, the part is tried: some answer only for their
     * parts, others only for the whole.
     */
    @Override
    public Taken receive(final ResourceLocation element, final int amount, final CastRecord record, final Vec3 impact) {
        final Defs.Element e = Cantrip.definitions().elements().get(element);
        if (e == null) return Taken.REFUSED;
        final Entity owner = world.level.getEntity(record.caster());
        // A summon that was called before its caster shrank strikes for itself: in the caster's name the blow would do nothing.
        final Entity caster = SmallBodies.tiny(owner) ? world.battle.striking().map(world.level::getEntity).orElse(owner) : owner;
        final DamageSource source = new DamageSource(world.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, e.damageType())), null, caster, from(caster, impact));
        final World.Dealing d = new World.Dealing(source);
        world.begin(d);
        try {
            entity.hurt(source, amount);
            if (d.dealt <= 0 && entity.isAlive()) world.arena.part(entity).ifPresent(p -> p.hurt(source, amount));
        } finally {
            world.end();
        }
        final boolean died = entity.isDeadOrDying();
        return d.dealt > 0 || died ? new Taken(d.dealt, died, true) : Taken.REFUSED;
    }

    /** Where the hit came from, which is what a shield is turned against: the caster's eye for a hit on the body itself, else
     *  its own place (an area's centre). */
    private Vec3 from(final Entity caster, final Vec3 impact) {
        return caster != null && entity.getBoundingBox().inflate(1).contains(impact) ? caster.getEyePosition() : impact;
    }

    @Override
    public boolean tiny() {
        return SmallBodies.tiny(entity);
    }

    @Override
    public void brushed(final UUID by, final Vec3 impact) {
        if (world.level.getEntity(by) instanceof Player p) SmallBodies.brush(p, entity, from(p, impact));
    }

    @Override
    public boolean harmedBy(final Model.MobEffectSpec effect) {
        return BuiltInRegistries.MOB_EFFECT.getOptional(effect.effect()).filter(e -> e.getCategory() == MobEffectCategory.HARMFUL).isPresent();
    }

    /** As the game pushes: away from a point on the flat, less a creature's resistance to it; a strength below 0 pulls. */
    @Override
    public void push(final Vec3 from, final double strength) {
        final double dx = from.x - entity.getX();
        final double dz = from.z - entity.getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        entity.knockback(Math.abs(strength), strength > 0 ? dx : -dx, strength > 0 ? dz : -dz);
        entity.hurtMarked = true;
    }

    @Override
    public void heal(final double amount) {
        final boolean was = world.healing;
        world.healing = true;
        try {
            entity.heal((float) amount);
        } finally {
            world.healing = was;
        }
    }

    @Override
    public Optional<SummonRecord> summon() {
        return world.battle.summoned(entity.getUUID());
    }

    @Override
    public Optional<UUID> tamedBy() {
        return entity instanceof OwnableEntity o ? Optional.ofNullable(o.getOwnerUUID()) : Optional.empty();
    }

    @Override
    public Optional<UUID> hunts() {
        return entity instanceof Mob m ? Optional.ofNullable(m.getTarget()).map(Entity::getUUID) : Optional.empty();
    }

    /** Whether a source's type is one of the elements': ours, whoever deals it. */
    static boolean ofAnElement(final DamageSource source) {
        final Optional<ResourceKey<DamageType>> key = source.typeHolder().unwrapKey();
        return key.isPresent() && Cantrip.definitions().elements().values().stream().anyMatch(e -> e.damageType().equals(key.get().location()));
    }
}
