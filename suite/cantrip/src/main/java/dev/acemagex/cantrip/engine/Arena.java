package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.api.AimRule;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * The world as deliveries see it, across levels (sketch 5): the core over real levels (raycasts, bursts with line of
 * sight, its entities), the tests over pens of stand-ins. Every list comes back in a fixed order.
 */
public interface Arena {

    Optional<Combatant> get(UUID id);

    /** Living combatants within {@code radius} of a point, by distance then UUID. */
    List<Combatant> near(Vec3 at, double radius);

    /** What a delivery reaches, now or later; the engine's continuation runs once per landing, in order. */
    void deliver(Delivery request, Consumer<Landing> landed);

    /** Makes a minion owned by the request's caster; returns its combatant (absent if it could not be placed). */
    Optional<Combatant> summon(SummonRequest request);

    /** Where a caster's look ends within range (a zone's place): in a creature's middle, at a block, or in the air. */
    Optional<Vec3> aimPoint(UUID caster, double range);

    /** The ground at or under what a caster looks at within range (a pool's place, a summon's); empty where there is none near. */
    Optional<Vec3> aimGround(UUID caster, double range);

    /** The ground at or under a point; empty where there is none near. */
    Optional<Vec3> ground(Vec3 at);

    /** Removes a summon past its end. */
    void unsummon(UUID summon);

    /** Moves a combatant (a blink); returns where it left from, if it moved. */
    Optional<Vec3> move(UUID who, double range);

    /** A target by a rule from a point within a range, never one excluded, and only one the engine allows (an enemy, not
     *  spared, not at peace: contract 2.13). */
    Optional<Combatant> aim(Vec3 from, Set<UUID> exclude, AimRule rule, double range, RandomSource random, Predicate<Combatant> allowed);

    /**
     * A delivery: what kind, from whom, along which settings, under which record. {@code from} is the point it starts at
     * when a trigger runs it (the event's place, or a free cast's origin); empty for a player's cast, which starts at the
     * caster's eye. {@code toward} is the combatant a free cast aimed at. A bolt and a line go from the start toward
     * {@code toward} (else along the caster's aim); a burst lands on {@code toward} if given, else at {@code from}, else
     * where the caster aims. A delivery reports everything in its way but the caster's own body on a line or a bolt, allies
     * too; whom it acts on, and at most how many, is the engine's to say. {@code first}: whether it is the first piece of a
     * spell as it is cast. {@code elements}: those of the spell as cast, its pair's among them; none for one of no spell's.
     * {@code passes}: whom a bolt or a line goes through as if they were not there: the one a free cast comes from.
     */
    record Delivery(Kind kind, UUID caster, Optional<Vec3> from, Optional<UUID> toward, double range, double radiusOrWidth, int count, double spread,
            double speed, boolean gravity, int pierce, boolean needsSurface, CastRecord record, boolean first, List<ResourceLocation> elements,
            Set<UUID> passes) {

        /** Whether its caster's own client has shown it at the press: the first piece of a spell a player cast, not what that
         *  lets go in turn, nor a trigger's or a later pulse's. */
        public boolean atPress() {
            return first && record.depth() == 0 && record.paid() && !record.periodic();
        }

        public enum Kind { BOLT, LINE, BURST }
    }

    /** One landing: the instance (a bolt's index), what it hit in order, and where. {@code met}: for a line, which runs on
     *  past whom it strikes, where it met each of them; empty for the others. */
    record Landing(int instance, List<UUID> targets, Vec3 point, List<Vec3> met) {

        public Landing(final int instance, final List<UUID> targets, final Vec3 point) {
            this(instance, targets, point, List.of());
        }

        /** Where it struck this one. */
        Vec3 at(final UUID target) {
            final int i = targets.indexOf(target);
            return i < 0 || met.isEmpty() ? point : met.get(i);
        }
    }

    /** What a landing of a bolt or a line came to, before it does it: whom it acts on, none of those merely in its way. Also a
     *  chain's each further creature, and a blink's caster where they have come to. For looks alone; a burst shows itself. */
    default void landed(final Delivery.Kind kind, final CastRecord record, final List<UUID> on, final Vec3 at) {
    }

    record SummonRequest(UUID owner, ResourceLocation entity, int health, Optional<Vec3> at, CastRecord record) { }
}
