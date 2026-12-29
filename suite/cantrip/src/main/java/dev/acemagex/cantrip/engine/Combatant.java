package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.data.Nature;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * A living thing spells can reach (sketch 5). The playable core (M2b) wraps a LivingEntity; the tests use stand-ins.
 * Everything the engine needs of the world about one combatant goes through here, so the rules run with no game.
 */
public interface Combatant {

    UUID id();

    boolean alive();

    boolean isPlayer();

    /** [contract 2.4] step 1, but for the caster itself, which the engine spares unless the hit says otherwise:
     *  invulnerable things, creative and spectator players, the spared tag (M2b). */
    boolean spared();

    double health();

    double absorption();

    /** Its maximum health now; a break meter is a share of it, read at each hit. */
    double maxHealth();

    /** What it is by the data files [contract 2.13]: the core asks {@code Definitions.nature} with its entity type. The
     *  engine asks only of creatures: a player and a player's summon have none, whatever this says. */
    Nature nature();

    default Optional<ResourceLocation> kind() {
        return nature().kind();
    }

    default List<ResourceLocation> types() {
        return nature().types();
    }

    default Optional<ResourceLocation> species() {
        return nature().species();
    }

    Vec3 position();

    /** Whether a block is at most so far under its feet, or under what carries it. */
    boolean groundWithin(double under);

    /** The middle of its body, which what is aimed at it goes for. */
    default Vec3 middle() {
        return position();
    }

    /** [contract 2.4] step 7: the game's own hurt with Cantrip's source. Returns what was taken and whether it died. */
    Taken receive(ResourceLocation element, int amount, CastRecord record, Vec3 impact);

    /** Restores health, capped at its maximum (never resisted). */
    void heal(double amount);

    /** Its summon record, if a spell made it. */
    Optional<SummonRecord> summon();

    /** The player who tamed it, if it is a tamed animal (the core: the game's own owner). */
    Optional<UUID> tamedBy();

    /** Whether its body is tiny, as a player who has shrunk is. */
    default boolean tiny() {
        return false;
    }

    /** A tiny player's hit came to it, and it is not tiny: what it feels of that, in place of the hit. */
    default void brushed(final UUID by, final Vec3 impact) {
    }

    /** Whether the game counts this effect of a status as a harmful one. */
    default boolean harmedBy(final Model.MobEffectSpec effect) {
        return false;
    }

    /** What it is hunting now, if anything (a mob's attack target): a creature hunting none of a player's side is at
     *  peace with it, and an aim that picks for itself passes it over [contract 2.13]. */
    Optional<UUID> hunts();

    /** The piece's own push [contract 2.12, point 4], after a hit that landed: away from a point, or toward it when the
     *  strength is below 0. */
    void push(Vec3 from, double strength);

    /** What became of a hit: what was dealt, whether it died of it, and whether the game took the hit at all. A creature may
     *  refuse one (a shielded phase, another mod's cancel): then nothing was dealt. */
    record Taken(double dealt, boolean died, boolean took) {
        public Taken(final double dealt, final boolean died) {
            this(dealt, died, true);
        }

        public static final Taken REFUSED = new Taken(0, false, false);
    }

    /** A summon's owner, the record of the cast that made it, its element for attacks and when it ends (game ticks). */
    record SummonRecord(UUID owner, CastRecord record, ResourceLocation element, int damage, long endsAt) { }
}
