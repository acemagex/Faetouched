package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.ChargeSelector;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.engine.StatDef;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;

/**
 * What the game tells the battle [contract 2.4, 2.7, 2.12]: hits, heals, deaths, whom a mob hunts, a night slept. Listened to
 * last, so what other mods make of a hit or a heal is settled. Nothing here changes a hit that is neither a spell's nor a
 * player's weapon's.
 */
final class GameHits {

    /** What a player deals by structure as a weapon does, and is none: thorns, a thrown potion (the pack names them). */
    private static final TagKey<DamageType> NOT_WEAPON_HITS = TagKey.create(Registries.DAMAGE_TYPE, Cantrip.id("not_weapon_hits"));
    private static final ResourceLocation PHYSICAL = Cantrip.id("physical");

    private final Worlds worlds;

    GameHits(final Worlds worlds) {
        this.worlds = worlds;
    }

    void register(final IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, false, LivingIncomingDamageEvent.class, this::incoming);
        bus.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Pre.class, this::weapon);
        bus.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, this::dealt);
        bus.addListener(EventPriority.LOWEST, false, LivingHealEvent.class, this::healed);
        bus.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, this::died);
        bus.addListener(EventPriority.LOWEST, false, LivingChangeTargetEvent.class, this::hunts);
        bus.addListener(PlayerWakeUpEvent.class, this::woke);
        // A summon is a spell, not a herd: it drops nothing.
        bus.addListener(LivingDropsEvent.class, e -> { if (e.getEntity().hasData(CantripEntities.SUMMON.get())) e.setCanceled(true); });
        bus.addListener(LivingExperienceDropEvent.class, e -> { if (e.getEntity().hasData(CantripEntities.SUMMON.get())) e.setCanceled(true); });
        // Nor does it leave a wild creature behind: what it turned or split into would bear no mark of ours, and stay for good.
        bus.addListener(LivingConversionEvent.Pre.class, e -> { if (e.getEntity().hasData(CantripEntities.SUMMON.get())) e.setCanceled(true); });
        bus.addListener(MobSplitEvent.class, e -> { if (e.getParent().hasData(CantripEntities.SUMMON.get())) e.setCanceled(true); });
    }

    private Optional<World> at(final LivingEntity e) {
        return e.level() instanceof ServerLevel l ? Optional.of(worlds.at(l)) : Optional.empty();
    }

    /** A spell's hit opens no window, so a sword right after it lands whole [contract 2.12, point 2]. */
    private void incoming(final LivingIncomingDamageEvent e) {
        final Optional<World> w = at(e.getEntity());
        if (w.isEmpty()) return;
        if (w.get().ours(e.getSource()).isPresent()) {
            e.setInvulnerabilityTicks(0);
            return;
        }
        // A summon's own blow is its spell's hit [contract 3.5], of the spell's element and amount.
        final Entity by = e.getSource().getEntity();
        if (by == null || w.get().battle.summoned(by.getUUID()).isEmpty() || LivingCombatant.ofAnElement(e.getSource())) return;
        e.setCanceled(true);
        w.get().battle.minionHit(by.getUUID(), e.getEntity().getUUID());
    }

    /** The player a hit is by weapon of: what struck is they themselves, or something they shot or threw. */
    private static Optional<ServerPlayer> striker(final DamageSource s) {
        if (!(s.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return Optional.empty();
        final Entity direct = s.getDirectEntity();
        final boolean weapon = direct == p || direct instanceof Projectile shot && shot.getOwner() == p;
        return weapon && !s.is(NOT_WEAPON_HITS) && !LivingCombatant.ofAnElement(s) ? Optional.of(p) : Optional.empty();
    }

    private void weapon(final LivingDamageEvent.Pre e) {
        final Optional<World> w = at(e.getEntity());
        final Optional<ServerPlayer> p = striker(e.getSource());
        if (w.isEmpty() || p.isEmpty() || p.get() == e.getEntity() || e.getNewDamage() <= 0) return;
        w.get().struck(p.get().getUUID(), e.getEntity().getUUID());
        e.setNewDamage((float) w.get().battle.weaponHit(w.get().of(p.get()), w.get().of(e.getEntity()),
                List.of(new Battle.WeaponPart(PHYSICAL, e.getNewDamage())), Optional.empty()));
    }

    private void dealt(final LivingDamageEvent.Post e) {
        final Optional<World> w = at(e.getEntity());
        if (w.isEmpty()) return;
        final double amount = e.getNewDamage() + e.getReduction(DamageContainer.Reduction.ABSORPTION);
        final Optional<World.Dealing> ours = w.get().ours(e.getSource());
        if (ours.isPresent()) {
            ours.get().dealt += amount;
            return;
        }
        if (amount <= 0) return;
        final Entity by = e.getSource().getEntity();
        final boolean living = by instanceof LivingEntity && by != e.getEntity();
        if (living && by instanceof ServerPlayer p && !(p instanceof FakePlayer)) worlds.combat(p);
        w.get().battle.hurt(w.get().of(e.getEntity()), living ? Optional.of(by.getUUID()) : Optional.empty(), living, amount);
    }

    private void healed(final LivingHealEvent e) {
        final Optional<World> w = at(e.getEntity());
        if (w.isEmpty() || w.get().healing) return;
        final double room = e.getEntity().getMaxHealth() - e.getEntity().getHealth();
        if (e.getEntity().isAlive()) w.get().battle.healed(w.get().of(e.getEntity()), Math.min(e.getAmount(), room), Optional.<UUID>empty());
    }

    private void died(final LivingDeathEvent e) {
        final Optional<World> w = at(e.getEntity());
        if (w.isEmpty()) return;
        if (e.getEntity() instanceof ServerPlayer p) {
            respawn(w.get(), p);
            w.get().ownersGone.add(p.getUUID());
        }
        final Entity by = e.getSource().getEntity();
        w.get().battle.died(w.get().of(e.getEntity()), by instanceof LivingEntity && by != e.getEntity() ? Optional.of(by.getUUID()) : Optional.empty());
    }

    /** What dying does to a staff's charges, by each spell's profile [contract 2.7]: done now, while the staff is still on
     *  them. */
    private void respawn(final World w, final ServerPlayer p) {
        if (!worlds.staves().look(p) && worlds.staves().bearing(p.getUUID()).isEmpty()) return;
        for (int i = 0; i < Loadout.FACES; i++) {
            final Optional<ResolvedSpell> r = w.battle.resolve(p.getUUID(), i);
            final Defs.Recharge profile = r.map(x -> Cantrip.definitions().recharges().get(x.recharge())).orElse(null);
            if (profile != null) worlds.staves().of(p.getUUID()).respawn(r.get().spell(), r.get().whole(StatDef.MAX_CHARGES, 0), profile.respawn());
        }
        worlds.staves().write(p);
    }

    private void hunts(final LivingChangeTargetEvent e) {
        final LivingEntity next = e.getNewAboutToBeSetTarget();
        if (next != null && at(e.getEntity()).flatMap(w -> w.battle.summoned(e.getEntity().getUUID())).filter(s -> s.owner().equals(next.getUUID())).isPresent()) {
            e.setCanceled(true);                                                          // a summon never turns on its owner
            return;
        }
        if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && !(p instanceof FakePlayer)) worlds.combat(p);
    }

    /** A whole night: neither woken nor got up (the game wakes every sleeper so when the night is skipped). */
    private void woke(final PlayerWakeUpEvent e) {
        if (e.wakeImmediately() || e.updateLevel() || !(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        worlds.staves().look(p);
        worlds.at(p.serverLevel()).battle.restore(p.getUUID(), Battle.Avenue.REST, ChargeSelector.ALL, OptionalInt.empty());
        worlds.staves().write(p);
    }
}
