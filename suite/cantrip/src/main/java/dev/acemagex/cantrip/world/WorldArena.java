package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.AimRule;
import dev.acemagex.cantrip.cast.SpellShape;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.data.Look;
import dev.acemagex.cantrip.engine.Arena;
import dev.acemagex.cantrip.engine.AreaKind;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.CastRecord;
import dev.acemagex.cantrip.engine.Combatant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/** The engine's arena over a real level [contract 3.4, 3.5]. Every list comes nearest first, then by UUID. */
final class WorldArena implements Arena {

    private final World world;
    /** The press whose cast is under way; 0 for none. */
    int press;
    /** The part of each creature this tick's deliveries met, for a creature that answers only for its parts. */
    private final Map<UUID, PartEntity<?>> parts = new HashMap<>();

    WorldArena(final World world) {
        this.world = world;
    }

    void newTick() {
        parts.clear();
    }

    Optional<PartEntity<?>> part(final LivingEntity of) {
        return Optional.ofNullable(parts.get(of.getUUID()));
    }

    private List<UUID> ids(final List<Aim.Met> met) {
        met.forEach(m -> {
            if (m.part() != null) parts.put(m.creature().getUUID(), m.part());
        });
        return met.stream().map(m -> m.creature().getUUID()).toList();
    }

    @Override
    public Optional<Combatant> get(final UUID id) {
        return world.living(id).map(world::of);
    }

    @Override
    public List<Combatant> near(final Vec3 at, final double radius) {
        final List<Aim.Met> met = Aim.around(world.level, at, radius);
        ids(met);
        return met.stream().map(m -> (Combatant) world.of(m.creature())).toList();
    }

    /** Where a delivery starts and which way it goes: a player's cast from the eye along the look; a trigger's from its
     *  place, a little off the ground, toward whom it aims, else as its caster looks. */
    private record Way(Vec3 from, Vec3 dir) { }

    private Optional<Way> way(final Delivery d) {
        final Entity shooter = world.level.getEntity(d.caster());
        final Optional<Vec3> start = d.from().map(f -> f.add(0, 0.5, 0)).or(() -> Optional.ofNullable(shooter).map(Entity::getEyePosition));
        if (start.isEmpty()) return Optional.empty();
        final Optional<Vec3> to = d.toward().flatMap(world::living).map(Aim::middle);
        final Vec3 dir = to.isPresent() ? to.get().subtract(start.get()).normalize() : shooter == null ? Vec3.ZERO : shooter.getLookAngle();
        return dir.lengthSqr() < 1.0E-6 ? Optional.empty() : Optional.of(new Way(start.get(), dir));
    }

    @Override
    public void deliver(final Delivery d, final Consumer<Landing> landed) {
        final Entity shooter = world.level.getEntity(d.caster());
        switch (d.kind()) {
            case LINE -> way(d).ifPresent(w -> {
                final Aim.Ray end = Aim.toBlock(world.level, w.from(), w.dir(), d.range());
                final List<Aim.Met> met = Aim.along(world.level, shooter, w.from(), end.at(), d.radiusOrWidth()).stream()
                        .filter(m -> !d.passes().contains(m.creature().getUUID())).toList();
                Shows.line(world.level, w.from(), end.at(), d);
                landed.accept(new Landing(0, ids(met), end.centre(), met.stream().map(m -> w.from().add(w.dir().scale(m.distance()))).toList()));
            });
            case BURST -> centre(d, shooter).ifPresent(c -> {
                Shows.burst(world.level, c, d);
                landed.accept(new Landing(0,
                    ids(Aim.around(world.level, c, d.radiusOrWidth()).stream().filter(m -> Aim.clear(world.level, c, Aim.middle(m.part() != null ? m.part() : m.creature()))).toList()), c));
            });
            case BOLT -> way(d).ifPresent(w -> bolts(d, shooter, w, landed));
        }
    }

    @Override
    public void landed(final Delivery.Kind kind, final CastRecord record, final List<UUID> on, final Vec3 at) {
        // A bolt struck in one place; a line runs through whom it acts on, and ends somewhere if that is nobody.
        final List<Vec3> there = kind == Delivery.Kind.BOLT ? List.of() : on.stream().map(world::living).flatMap(Optional::stream).map(Aim::middle).toList();
        Shows.hit(world.level, there.isEmpty() ? List.of(at) : there, record);
    }

    private Optional<Vec3> centre(final Delivery d, final Entity shooter) {
        final Optional<Vec3> on = d.toward().flatMap(world::living).map(Aim::middle);
        if (on.isPresent()) return on;
        if (d.from().isPresent()) return d.from().map(f -> f.add(0, 0.5, 0));
        if (shooter == null) return Optional.empty();
        final Aim.Ray r = Aim.ray(world.level, shooter, shooter.getEyePosition(), shooter.getLookAngle(), d.range(), Aim.ASSIST);
        return d.needsSurface() && r.met().isEmpty() && r.block().isEmpty() ? Optional.empty() : Optional.of(r.centre());
    }

    /** A level fan about the way: each bolt its own instance, and its first step taken now. */
    private void bolts(final Delivery d, final Entity shooter, final Way w, final Consumer<Landing> landed) {
        final Optional<Defs.Spell> spell = d.record().spell().map(Cantrip.definitions().spells()::get);
        final int by = Shows.shown(world.level, d).isPresent() ? press : 0;                   // not one a trigger, or this one, lets go in turn
        for (int i = 0; i < d.count(); i++) {
            final int index = i;
            final SpellBolt b = new SpellBolt(CantripEntities.BOLT.get(), world.level);
            b.launch(shooter, new SpellBolt.Press(by, i), w.from(), SpellShape.fan(w.dir(), i, d.count(), d.spread()), SpellShape.pace(d.speed()), d.range(), d.gravity(), d.pierce(),
                    spell.map(WorldArena::looks).orElse(ItemStack.EMPTY), Shows.hues(world.level, d.record()), d.record().spell(), d.elements(),
                    (met, at) -> landed.accept(new Landing(index, met.map(m -> ids(List.of(m))).orElse(List.of()), at)));
            b.passes(d.passes());
            if (world.level.addFreshEntity(b)) b.step();
        }
    }

    private static ItemStack looks(final Defs.Spell s) {
        return Shows.bolt(s.id(), Look.of(Cantrip.definitions(), s), s.gem().map(Cantrip.definitions().gems()::get).map(Defs.Gem::cut));
    }

    /** Shows a zone or a pool the engine has made. */
    void show(final Battle.AreaMade z) {
        final SpellArea e = new SpellArea(z.kind() == AreaKind.ZONE ? CantripEntities.ZONE.get() : CantripEntities.POOL.get(), world.level);
        e.show(z.point(), z.radius(), Shows.hues(world.level, z.record()), z.record().spell(), z.duration());
        world.level.addFreshEntity(e);
    }

    /** A creature ready to be put down, and where. */
    record Placed(Mob mob, Vec3 at) { }

    Optional<Placed> summonPlace(final UUID owner, final ResourceLocation entity, final Optional<Vec3> from) {
        final Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(entity);
        final Optional<Vec3> at = from.flatMap(this::ground).or(() -> aimGround(owner, SpellShape.SUMMON_RANGE));
        if (type.isEmpty()) Summons.notACreature(entity);
        if (type.isEmpty() || at.isEmpty()) return Optional.empty();
        if (!(type.get().create(world.level) instanceof Mob m)) {
            Summons.notACreature(entity);
            return Optional.empty();
        }
        return Summons.room(world.level, m, at.get()).map(p -> new Placed(m, p));
    }

    @Override
    public Optional<Combatant> summon(final SummonRequest request) {
        final Optional<Placed> placed = summonPlace(request.owner(), request.entity(), request.at());
        if (placed.isEmpty()) return Optional.empty();
        final Mob m = placed.get().mob();
        Summons.prepare(world, m, request, placed.get().at());
        if (!world.level.addFreshEntity(m)) return Optional.empty();
        Shows.hit(world.level, List.of(Aim.middle(m)), request.record());
        return Optional.of(world.of(m));
    }

    @Override
    public void unsummon(final UUID summon) {
        world.living(summon).ifPresent(e -> {
            world.level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY(0.5), e.getZ(), 8, e.getBbWidth() / 3, e.getBbHeight() / 4, e.getBbWidth() / 3, 0.02);
            e.discard();
        });
    }

    @Override
    public Optional<Vec3> aimPoint(final UUID caster, final double range) {
        return world.living(caster).map(c -> Aim.point(world.level, c, c.getEyePosition(), c.getLookAngle(), range));
    }

    @Override
    public Optional<Vec3> aimGround(final UUID caster, final double range) {
        return world.living(caster).flatMap(c -> Aim.place(world.level, c, c.getEyePosition(), c.getLookAngle(), range));
    }

    @Override
    public Optional<Vec3> ground(final Vec3 at) {
        return Aim.ground(world.level, at.add(0, 0.1, 0));
    }

    @Override
    public Optional<Vec3> move(final UUID who, final double range) {
        final Optional<LivingEntity> e = world.living(who);
        final Optional<Vec3> to = e.flatMap(x -> Aim.standing(world.level, x, x.getEyePosition(), x.getLookAngle(), range));
        if (to.isEmpty()) return Optional.empty();
        final Vec3 left = e.get().position();
        e.get().stopRiding();
        if (e.get() instanceof ServerPlayer p) p.connection.teleport(to.get().x, to.get().y, to.get().z, p.getYRot(), p.getXRot());
        else e.get().teleportTo(to.get().x, to.get().y, to.get().z);
        e.get().resetFallDistance();
        return Optional.of(left);
    }

    @Override
    public Optional<Combatant> aim(final Vec3 from, final Set<UUID> exclude, final AimRule rule, final double range, final RandomSource random, final Predicate<Combatant> allowed) {
        final Vec3 eye = from.add(0, 0.5, 0);
        final List<Combatant> there = near(from, range).stream().filter(c -> !exclude.contains(c.id())).filter(allowed)
                .filter(c -> Aim.clear(world.level, eye, Aim.middle(((LivingCombatant) c).entity()))).toList();
        if (there.isEmpty()) return Optional.empty();
        return Optional.of(switch (rule) {
            case RANDOM -> there.get(random.nextInt(there.size()));
            case AWAY -> there.get(there.size() - 1);
            default -> there.get(0);
        });
    }
}
