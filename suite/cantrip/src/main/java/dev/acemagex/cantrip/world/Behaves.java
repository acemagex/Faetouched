package dev.acemagex.cantrip.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.Answering;
import dev.acemagex.cantrip.api.SpeciesBehaviour;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.Answers;
import dev.acemagex.cantrip.engine.Event;
import dev.acemagex.cantrip.engine.Model;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;

/** A level's creatures as their Species has them answer spells ({@code behaviours}, 0.11.0). */
final class Behaves {

    /** What a blow that is no spell's is of, as a weapon's is. */
    private static final ResourceLocation PHYSICAL = Cantrip.id("physical");

    private final World world;
    private final Answers answers = new Answers();
    /** Who was hurt this tick, and by what: they answer at its end, once, so that nobody is moved while a spell goes through
     *  whom it reached. */
    private final Map<UUID, Answers.Blow> struck = new LinkedHashMap<>();
    private final Set<ResourceLocation> failed = new HashSet<>();
    /** Who is told a word that is not taken back yet. */
    private final Set<UUID> told = new HashSet<>();

    Behaves(final World world) {
        this.world = world;
    }

    private List<Defs.Behaviour> of(final LivingEntity e) {
        return world.battle().behaviours(world.of(e));
    }

    /** The way a bolt goes on that was about to strike this creature; empty for one that strikes. */
    Optional<Vec3> bolt(final LivingEntity e, final SpellBolt bolt, final Vec3 way) {
        final List<Defs.Behaviour> all = of(e);
        if (all.isEmpty()) return Optional.empty();
        final Answer a = new Answer(this, e, Optional.ofNullable(bolt.getOwner() instanceof LivingEntity x ? x : null), way, 0);
        final List<Vec3> goes = new ArrayList<>();
        ask(e, all, bolt.elements(), b -> {
            does(b).bolt(b.read(), a).filter(v -> v.lengthSqr() > 1.0E-6).ifPresent(goes::add);
            return !goes.isEmpty();
        });
        return goes.stream().findFirst();
    }

    @SuppressWarnings("unchecked")
    private static SpeciesBehaviour<Object> does(final Defs.Behaviour b) {
        return (SpeciesBehaviour<Object>) b.does();
    }

    /** Someone was hurt by somebody: by a spell, a weapon or a bite. */
    void heard(final Event e) {
        if (e.kind() != Model.EventKind.HURT || e.fields().dealt() <= 0 || e.target().isEmpty() || e.striker().isEmpty() || e.striker().equals(e.target())) return;
        struck.merge(e.target().get(), new Answers.Blow(Set.of(e.fields().element().orElse(PHYSICAL)), e.striker().get(), e.fields().dealt(), e.record().marks().periodic()), Answers.Blow::and);
    }

    /** After everything else of the tick. What an answer brings about in turn is answered in the next. */
    void tick() {
        told.removeIf(who -> world.living(who).map(this::takenBack).orElse(true));
        if (struck.isEmpty()) return;
        final Map<UUID, Answers.Blow> now = new LinkedHashMap<>(struck);
        struck.clear();
        now.forEach((who, s) -> {
            final LivingEntity e = world.living(who).filter(LivingEntity::isAlive).orElse(null);
            final List<Defs.Behaviour> all = e == null ? List.of() : of(e);
            if (all.isEmpty()) return;
            final Optional<LivingEntity> by = world.living(s.by());
            final Vec3 way = by.map(x -> e.position().subtract(x.position())).filter(v -> v.lengthSqr() > 1.0E-6).map(Vec3::normalize).orElse(Vec3.ZERO);
            final Answer a = new Answer(this, e, by, way, s.dealt());
            ask(e, all, s.elements(), b -> (b.periodic() || !s.pulse()) && does(b).struck(b.read(), a));
        });
    }

    private void ask(final LivingEntity e, final List<Defs.Behaviour> all, final Set<ResourceLocation> elements, final Predicate<Defs.Behaviour> does) {
        answers.ask(e.getUUID(), all, elements, world.level.getGameTime(), e.getRandom(), c -> world.rules().condition(c, world.rules().of(world.of(e))), b -> {
            try {
                return does.test(b);
            } catch (final RuntimeException x) {
                if (failed.add(b.id())) LogUtils.getLogger().error("Cantrip: the behaviour {} failed (told once), and is taken as doing nothing", b.id(), x);
                return false;
            }
        }).flatMap(Defs.Behaviour::show).ifPresent(o -> world.rules().outcome(o, world.rules().of(world.of(e))));
    }

    void gone(final UUID who) {
        answers.gone(who);
        told.remove(who);
    }

    /** One that comes into the level, its words with it. */
    void arrived(final LivingEntity e) {
        if (e.hasData(CantripEntities.TOLD.get())) told.add(e.getUUID());
    }

    private boolean tell(final LivingEntity e, final String word, final int ticks) {
        if (!driver().drives(e)) return false;
        driver().tell(e, word, true);
        e.setData(CantripEntities.TOLD.get(), Told.with(e.getData(CantripEntities.TOLD.get()), word, world.level.getGameTime() + Math.clamp(ticks, 20, Told.LONGEST)));
        told.add(e.getUUID());
        return true;
    }

    /** Takes back every word whose time is up; whether that was the last. One that nothing drives just now keeps them: a tree that
     *  a reload took away knows them still when it is back, and nothing it is told meanwhile reaches it. */
    private boolean takenBack(final LivingEntity e) {
        final Map<String, Long> words = e.getData(CantripEntities.TOLD.get());
        final List<String> over = Told.over(words, world.level.getGameTime());
        if (over.isEmpty()) return words.isEmpty();
        if (!driver().drives(e)) return false;
        over.forEach(w -> driver().tell(e, w, false));
        final Map<String, Long> left = Told.without(words, over);
        if (left.isEmpty()) e.removeData(CantripEntities.TOLD.get());
        else e.setData(CantripEntities.TOLD.get(), left);
        return left.isEmpty();
    }

    private static Driver driver() {
        return Cantrip.worlds().driver();
    }

    void reread() {
        answers.clear();
    }

    private record Answer(Behaves in, LivingEntity creature, Optional<LivingEntity> by, Vec3 way, double dealt) implements Answering {
        @Override
        public ServerLevel level() {
            return (ServerLevel) creature.level();
        }

        @Override
        public RandomSource random() {
            return creature.getRandom();
        }

        @Override
        public Optional<Vec3> room(final Vec3 at) {
            return Aim.ground(level(), at).filter(g -> {
                final var body = creature.getDimensions(creature.getPose()).makeBoundingBox(g);
                return level().noCollision(creature, body) && !level().containsAnyLiquid(body);
            });
        }

        @Override
        public boolean driven() {
            return driver().drives(creature);
        }

        @Override
        public boolean tell(final String word, final int ticks) {
            return in.tell(creature, word, ticks);
        }

        @Override
        public boolean put(final Vec3 at) {
            if (driven()) return false;
            final EntityTeleportEvent e = NeoForge.EVENT_BUS.post(new EntityTeleportEvent(creature, at.x, at.y, at.z));
            if (e.isCanceled()) return false;
            creature.stopRiding();
            creature.teleportTo(e.getTargetX(), e.getTargetY(), e.getTargetZ());
            creature.resetFallDistance();
            if (creature instanceof Mob m) m.getNavigation().stop();                      // its way was from where it stood
            return true;
        }
    }
}
