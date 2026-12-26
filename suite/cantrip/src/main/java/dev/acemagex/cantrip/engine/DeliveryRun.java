package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.api.PieceRun;
import dev.acemagex.cantrip.api.Who;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * What a built-in delivery may do besides a {@link PieceRun}: reach the world through the engine and its {@link Arena}.
 * Internal: deliveries from other mods are not allowed yet (sketch 4). Every reach runs the named child list on
 * what it lands on, under the same record.
 */
public interface DeliveryRun extends PieceRun {

    /** N bolts from the caster along its aim, each its own instance; each runs {@code child} where it lands. */
    void bolts(int count, double spreadDegrees, double speed, double range, boolean gravity, int pierce, String child);

    /** How many of the bolts asked for one volley may have: at least one, and no more than the settings' most; what is cut is told. */
    int volley(int asked);

    /** A line from the caster's eye for {@code range}, stopping at the first wall, every living thing crossed in turn. */
    void line(double range, double width, int maxTargets, Who who, String child);

    /** Every living thing within {@code radius} of the aimed point, with line of sight from it. */
    void burst(double range, double radius, boolean needsSurface, Who who, String child);

    /** A chain: what this run acts on first, then each time the nearest enemy within {@code range} of the last that it has
     *  not reached yet, until {@code targets} are reached. */
    void chain(int targets, double range, String child);

    /** An area that stays, where its kind lies: {@code child} runs on what is inside every {@code pulse} ticks, as a periodic pulse. */
    void area(AreaKind kind, double range, double radius, int duration, int pulse, Who who, String child, String onEnd);

    /** Summons {@code count} of an entity type, owned by the caster, with the minion stats and an element for its attacks.
     *  With {@code maxActive}, no more than that many of this type stand for one owner: a new one takes the oldest's place. */
    void summon(ResourceLocation entity, int count, int health, int damage, int duration, ResourceLocation element, OptionalInt maxActive);

    /** Moves the caster to the aimed point within {@code range}; fires cantrip:moved. */
    void blink(double range);

    /** Runs {@code child} on the caster. */
    void self(String child);

    /** A damage piece with no element of its own: one hit per damage type of the spell, by the battle's
     *  {@code MultiTypePolicy} (sketch 6.2, choice 8.3's seam). */
    void hitEachType(java.util.UUID target, int amount, boolean hitsCaster, double push, Optional<Vec3> from);

    /** Where the caster stands now, if it is there: what a push from the caster is measured from. */
    Optional<Vec3> casterAt();

    /** The stack count a per_stack pulse multiplies amounts by; 1 everywhere else (sketch 6.7). */
    int stacks();
}
