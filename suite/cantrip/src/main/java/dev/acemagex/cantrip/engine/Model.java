package dev.acemagex.cantrip.engine;

import com.google.gson.JsonObject;
import dev.acemagex.cantrip.api.Who;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Outcome;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * The engine's value types, read from data (sketch 7): piece calls, boons, triggers and their filters, statuses'
 * controls. Immutable; maps and lists are copied in.
 */
public final class Model {

    private Model() {
    }

    /**
     * One piece in a spell's tree: its ID, its settings as written, what the piece read from them at load, and its
     * child lists. {@code path} is its place in the tree ("cast", "cast/on_hit/0"), which the hit ledger keys on.
     */
    public record PieceCall(ResourceLocation piece, JsonObject settings, Object read, Map<String, List<PieceCall>> children, String path) {
        public PieceCall {
            children = Map.copyOf(children);
        }

        public List<PieceCall> children(final String list) {
            return children.getOrDefault(list, List.of());
        }

        /** Whether it is this piece, or one stands anywhere under it. */
        public boolean has(final ResourceLocation other) {
            return piece.equals(other) || children.values().stream().flatMap(List::stream).anyMatch(c -> c.has(other));
        }
    }

    /** The one kind of object that holds bonuses, resistance changes, triggers and controls [contract 2.3]. */
    public record Boon(List<Bonus> bonuses, Map<ResourceLocation, Integer> resistances, List<Trigger> triggers,
            Optional<Redirect> redirect, Controls controls) {
        public static final Boon EMPTY = new Boon(List.of(), Map.of(), List.of(), Optional.empty(), Controls.NONE);

        public Boon {
            bonuses = List.copyOf(bonuses);
            resistances = Map.copyOf(resistances);
            triggers = List.copyOf(triggers);
        }
    }

    /** A redirect: the hit passes to the applier of one of the target's statuses [contract 2.4 step 3]. */
    public record Redirect(ResourceLocation status) { }

    /** Controls a status or a boon holds [contract 2.10; sketch 6.7]. {@code blocks}: the control groups no status of which
     *  can take while this one is held, which is what clarity is. */
    public record Controls(boolean silence, boolean root, OptionalInt floor, Set<ResourceLocation> blocks) {
        public static final Controls NONE = new Controls(false, false, OptionalInt.empty(), Set.of());

        public Controls {
            blocks = Set.copyOf(blocks);
        }
    }

    /** A bonus a pair gives one stat of its own spell: in spell scope, and a base where the spell lacks the stat. */
    public record StatChange(Amount percent, Amount flat) { }

    public enum Stacking { REFRESH, EXTEND, STACK, REPLACE }

    /** Cantrip's events [contract 2.9]. {@code KILL} is a Cantrip hit's; {@code DIED} any combatant's death, of anything. */
    public enum EventKind { CAST, HIT_PRE, HIT, RESISTED, HEALED, KILL, DIED, BREAK, BREAK_ENDED, WARDED, STATUS_APPLIED, STATUS_ENDED, SUMMON_MADE, SUMMON_LOST, WARD_LOST, HURT, MOVED, CHARGES }

    /** Which side of an event a trigger's bearer must be (sketch 6.5). */
    public enum As { CASTER, TARGET, OWNER, NEAR }

    /**
     * A subscription [contract 2.9; sketch 6.5]. {@code key} names it for its cooldown and its once-a-cast (the file it is
     * in and its place there). {@code oncePerCast}: it acts once for each root, whatever the cast leaves behind.
     */
    public record Trigger(String key, EventKind on, As as, double range, Match match, Optional<Condition> when, Include include,
            boolean oncePerCast, int cooldown, boolean anySpell, List<PieceCall> actions) {
        public Trigger {
            actions = List.copyOf(actions);
        }

        /** The same subscription with these actions (a curio source's, once its effect is joined). */
        public Trigger doing(final List<PieceCall> pieces) {
            return new Trigger(key, on, as, range, match, when, include, oncePerCast, cooldown, anySpell, pieces);
        }
    }

    /** The marked events a trigger answers only when it says so [contract 2.9]. */
    public record Include(boolean free, boolean periodic, boolean minions, boolean assists) { }

    /**
     * Cantrip's own filter of an event, evaluated before {@code when} and needing no game (sketch 7).
     *
     * @param relation    what the event's other party is to the bearer: self, an ally or an enemy [contract 2.9, 2.13]
     * @param broken      whether the event's target is a broken creature
     * @param sameSpecies whether the event's other party is of the bearer's own Species
     */
    public record Match(Optional<ResourceLocation> spell, Optional<ResourceLocation> tag, Optional<ResourceLocation> element,
            Optional<ResourceLocation> status, Set<ResourceLocation> targetStatus, Optional<ResourceLocation> hasStat, Optional<String> reason,
            Optional<Boolean> fresh, Optional<Boolean> byBearer, Optional<Boolean> sourceLiving, Optional<Who.Relation> relation, Optional<Boolean> broken,
            Optional<Boolean> sameSpecies) {
        public static final Match ANY = new Match(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Set.of(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

        public Match {
            targetStatus = Set.copyOf(targetStatus);
        }
    }

    /** A status's pulse: its period and the pieces it runs on its bearer; with {@code perStack} every amount a piece
     *  of the pulse reads is multiplied by the stack count, so N stacks make one hit of N (sketch 6.7). */
    public record Pulse(int every, boolean perStack, List<PieceCall> actions) {
        public Pulse {
            actions = List.copyOf(actions);
        }
    }

    /** A game mob effect mirrored while a status is active (applied by M2b). */
    public record MobEffectSpec(ResourceLocation effect, int amplifier) { }

    /** The Heddle outcomes a status runs to show itself, at start, at a change of stack count and at the end. */
    public record Show(Optional<Outcome> start, Optional<Outcome> change, Optional<Outcome> end) {
        public static final Show NONE = new Show(Optional.empty(), Optional.empty(), Optional.empty());
    }
}
