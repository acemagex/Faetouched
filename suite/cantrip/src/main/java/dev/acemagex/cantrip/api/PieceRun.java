package dev.acemagex.cantrip.api;

import dev.acemagex.heddle.api.Outcome;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * The one context a piece runs with (the contract, section 3.5): the resolved spell, the cast's record, what the piece
 * acts on, and everything it may do. Every point of damage goes through Cantrip's one damage function.
 *
 * <p><b>Implemented by Cantrip only;</b> may gain methods in any release.
 */
public interface PieceRun {

    /** The resolved spell's stat; empty where the spell has no such stat (a stat it does not define does not exist). */
    OptionalDouble stat(ResourceLocation stat);

    /** The spell's tags after the pair's stage (empty for a curio's or a status's action). */
    Set<ResourceLocation> tags();

    List<ResourceLocation> damageTypes();

    long castId();

    long rootId();

    int depth();

    boolean paid();

    boolean periodic();

    UUID caster();

    /** The combatant this piece acts on, if any. */
    Optional<UUID> target();

    /** The point this piece acts at, if any. */
    Optional<Vec3> point();

    /** For a trigger's action: the event's own caster (who hit, cast or applied), if any; a retaliation's mark. */
    Optional<UUID> source();

    /**
     * One hit through the damage function. Cantrip keys it for its cadence itself: this piece's place in the tree, the
     * current instance, the element and the target. {@code hitsCaster}: the caster may be hit (spared otherwise).
     */
    void hit(UUID target, ResourceLocation element, int amount, boolean hitsCaster);

    /** The same, and if the hit lands its target is pushed away from a point with this strength (toward it, below 0). */
    void hit(UUID target, ResourceLocation element, int amount, boolean hitsCaster, double push, Optional<Vec3> from);

    /** Runs one part of a delivery that splits (one of N bolts) under its own instance index. */
    void instance(int index, Runnable part);

    void applyStatus(UUID target, ResourceLocation status, int extraDuration);

    /** Ends a status on a target, as removed; never one that blocks a group of holds (clarity, a Species' immunity). */
    void removeStatus(UUID target, ResourceLocation status);

    /** Gives wards; with {@code upTo}, only as many as bring the target to that number. */
    void ward(UUID target, int wards, OptionalInt upTo);

    void heal(UUID target, double amount);

    /** Where a combatant stands, if it is still in the world (since 0.11.1). */
    Optional<Vec3> place(UUID who);

    /** A free cast of a spell from a point, aimed by a rule within a range, never at the combatants excluded, whom its
     *  bolts and lines go through; with
     *  {@link AimRule#AT_TARGET} at {@link #target()}, and the range and the excluded do not count. */
    void freeCast(ResourceLocation spell, Vec3 from, Set<UUID> exclude, AimRule aim, double range);

    /** Restores charges; an empty amount restores all. */
    void restoreCharges(ChargeSelector which, OptionalInt amount);

    /** Runs a Heddle outcome with a combatant as the context's entity. */
    void outcome(Outcome outcome, UUID subject);

    /** Runs one of this piece's child lists on each target, at a point if one is given. */
    void children(String list, Collection<UUID> targets, Optional<Vec3> point);

    /** Inside {@code cantrip:hit_pre} only: adds a percent to the hit about to land. */
    void modifyHit(int percent);

    /** Inside {@code cantrip:hit_pre} only: the hit does not land. */
    void cancelHit();
}
