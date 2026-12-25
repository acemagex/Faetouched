package dev.acemagex.cantrip.data;

import com.google.gson.JsonObject;
import dev.acemagex.cantrip.api.SpeciesBehaviour;
import dev.acemagex.cantrip.engine.Amount;
import dev.acemagex.cantrip.engine.Bonus;
import dev.acemagex.cantrip.engine.Model;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Outcome;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * One record per data kind (sketch 7), as the reader leaves it: every ID it names resolved, every check passed. Item,
 * entity and mob-effect IDs stay IDs (never registry lookups), so plain tests can hold them.
 */
public final class Defs {

    private Defs() {
    }

    public enum TagKind { ELEMENT, SCHOOL, THEME, DELIVERY, CREATURE_KIND, CREATURE_TYPE, SPECIES, OTHER }

    /** {@code look}: what its spells show where they have nothing of their own. */
    public record Element(ResourceLocation id, ResourceLocation damageType, int colour, int defaultResistance, Look look) { }

    public record Tag(ResourceLocation id, TagKind kind) { }

    /** How a spell with a {@code cast_time} uses it [contract 3.3; the sketch of 0.5.0, section 7]. {@code WINDUP}: held that long,
     *  then cast. {@code STREAM}: cast at once and again each {@code pulse} while held, that long at most. */
    public enum Channel { WINDUP, STREAM }

    /** A spell: the gem type it is a cut of (none for a spell only a trigger casts), its tags in file order (the damage
     *  types among them), its base stats, its profile, its tree, how it is held if it has a {@code cast_time}, and its own look. */
    public record Spell(ResourceLocation id, Optional<ResourceLocation> gem, List<ResourceLocation> tags, List<ResourceLocation> damageTypes, int level,
            Map<ResourceLocation, BigDecimal> stats, ResourceLocation recharge, Model.PieceCall cast, Channel channel, Look look) {
        public Spell {
            tags = List.copyOf(tags);
            damageTypes = List.copyOf(damageTypes);
            stats = Map.copyOf(stats);
        }
    }

    /** Game things a file names: IDs, or one tag of the game's, never both. */
    public record Things(List<ResourceLocation> ids, Optional<ResourceLocation> tag) {
        public Things {
            ids = List.copyOf(ids);
        }
    }

    /** A gem type [contract 2.6]: the items that are it uncut, the one item a cut one is, its colour. Its cuts are the
     *  spells that name it. */
    public record Gem(ResourceLocation id, Things raw, ResourceLocation cut, int colour) { }

    /** A glyph: the symbol traced (Stint's, by ID). It holds no bonus: what it does is always a pair's. */
    public record Glyph(ResourceLocation id, ResourceLocation paths) { }

    /**
     * A pair: what one glyph does to one spell [contract 2.6; sketch 7]. {@code pieceSettings} maps a piece's path in the
     * spell's tree ("cast", "cast/on_hit/1") to the settings the pair changes there (keys the piece opens);
     * {@code addChildren} maps "path|list" to pieces appended to that piece's child list (lists the piece opens).
     */
    public record Pair(ResourceLocation id, ResourceLocation spell, ResourceLocation glyph, Map<ResourceLocation, Model.StatChange> stats,
            Map<String, JsonObject> pieceSettings, Map<String, List<Model.PieceCall>> addChildren, List<ResourceLocation> addTags,
            List<ResourceLocation> addDamageTypes, List<Model.Trigger> triggers) {
        public Pair {
            stats = Map.copyOf(stats);
            pieceSettings = Map.copyOf(pieceSettings);
            addChildren = Map.copyOf(addChildren);
            addTags = List.copyOf(addTags);
            addDamageTypes = List.copyOf(addDamageTypes);
            triggers = List.copyOf(triggers);
        }
    }

    /** A status [contract 2.10]: duration empty means permanent; {@code groups} are the control groups it holds its
     *  bearer by, each of which leaves its clarity when the status ends. */
    public record Status(ResourceLocation id, Model.Stacking stacking, int maxStacks, OptionalInt duration, Model.Boon boon,
            Optional<Model.Pulse> pulse, List<Model.MobEffectSpec> mobEffects, Model.Controls controls, Set<ResourceLocation> groups, Model.Show show) {
        public Status {
            mobEffects = List.copyOf(mobEffects);
            groups = Set.copyOf(groups);
        }
    }

    /** A group of crowd control [contract 2.10, "Clarity"]: the status that keeps a target clear of it once a hold ends. */
    public record ControlGroup(ResourceLocation id, ResourceLocation clarity) { }

    /** How a restore avenue refills: all, a number, or nothing. */
    public record Restore(boolean all, int amount) {
        public static final Restore NONE = new Restore(false, 0);
        public static final Restore ALL = new Restore(true, 0);

        public boolean none() {
            return !all && amount <= 0;
        }
    }

    public enum Respawn { KEEP, ALL, EMPTY }

    public record TimeAvenue(int every, int amount, boolean inCombat) { }

    /** A recharge profile [contract 2.7]: every avenue as data. */
    public record Recharge(ResourceLocation id, Optional<TimeAvenue> time, Restore rest, Restore site, boolean items, boolean triggers, Respawn respawn) { }

    /** A frame from a stave pattern [contract 2.5]: its pattern (Stint's carving's, by ID), its bonuses, and the resistances
     *  its bearer gets. */
    public record Frame(ResourceLocation id, ResourceLocation pattern, List<Bonus> bonuses, Map<ResourceLocation, Integer> resistances) {
        public Frame {
            bonuses = List.copyOf(bonuses);
            resistances = Map.copyOf(resistances);
        }
    }

    /** A wood [contract 2.5]: the logs a staff of it is carved from, its bonuses, and the resistances its bearer gets.
     *  @param colour what an effect's layers take where they ask for the wood's (0.14.0); without it, the gem's */
    public record Wood(ResourceLocation id, Things logs, List<Bonus> bonuses, Map<ResourceLocation, Integer> resistances, Optional<Integer> colour) {
        public Wood {
            bonuses = List.copyOf(bonuses);
            resistances = Map.copyOf(resistances);
        }
    }

    /** An enchantment [contract 2.13]: the staff's break effect and nothing else, with its cooldown for each player. */
    public record Enchantment(ResourceLocation id, int cooldown, List<Model.PieceCall> breakEffect) {
        public Enchantment {
            breakEffect = List.copyOf(breakEffect);
        }
    }

    /** A named effect [contract 2.9, "Curios"]: one delivery, and the child list worn results go into. */
    public record NamedEffect(ResourceLocation id, Model.PieceCall deliver, String results) { }

    /** A curio source: a trigger with no action of its own, the effect it makes, and what it changes in that effect. */
    public record CurioSource(ResourceLocation id, Things items, ResourceLocation effect, Model.Trigger trigger, JsonObject settings) { }

    /** A curio result: what it adds to every one of its effect. */
    public record CurioResult(ResourceLocation id, Things items, ResourceLocation effect, List<Model.PieceCall> actions) {
        public CurioResult {
            actions = List.copyOf(actions);
        }
    }

    /** The entity types a Kind or a Type falls on when no Species answers for them: IDs, and the game's entity type tags. */
    public record Entities(List<ResourceLocation> types, List<ResourceLocation> tags) {
        public Entities {
            types = List.copyOf(types);
            tags = List.copyOf(tags);
        }

        /** Whether this entity type is among them; {@code in} says which of the game's tags it is in. */
        public boolean has(final ResourceLocation type, final Predicate<ResourceLocation> in) {
            return types.contains(type) || tags.stream().anyMatch(in);
        }
    }

    /** A Kind [contract 2.13]: what its creatures are immune to, each value standing in place of their whole total, and the
     *  reactions all of them have. {@code priority} settles only which Kind an entity type two files name has. */
    public record Kind(ResourceLocation id, Entities entities, int priority, Map<ResourceLocation, Integer> immunities, List<Model.Trigger> triggers) {
        public Kind {
            immunities = Map.copyOf(immunities);
            triggers = List.copyOf(triggers);
        }
    }

    /** A Type [contract 2.13]: resistances, added to a creature's others (numbers or quantities), the statuses it starts
     *  with, and its reactions. */
    public record Type(ResourceLocation id, Entities entities, Map<ResourceLocation, Amount> resistances, List<ResourceLocation> statuses, List<Model.Trigger> triggers) {
        public Type {
            resistances = Map.copyOf(resistances);
            statuses = List.copyOf(statuses);
            triggers = List.copyOf(triggers);
        }
    }

    /** What a Species changes of the pack's break meter: its share of health, its window, the pause after one (ticks). */
    public record BreakRule(OptionalInt share, OptionalInt window, OptionalInt lockout) {
        public static final BreakRule NONE = new BreakRule(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty());
    }

    /**
     * A behaviour a Species names [contract 2.13].
     *
     * @param does     the code registered under the ID
     * @param read     what it read from its own settings
     * @param chance   in percent, each time it might answer
     * @param cooldown ticks after an answer before it answers again
     * @param elements what it answers; empty for all
     * @param periodic whether a status's, a zone's and a pool's pulses count as blows
     * @param show     run on the creature as it answers
     */
    public record Behaviour(ResourceLocation id, SpeciesBehaviour<?> does, Object read, int chance, int cooldown, List<ResourceLocation> elements, Optional<Condition> when,
            boolean periodic, Optional<Outcome> show) {
        public Behaviour {
            elements = List.copyOf(elements);
        }
    }

    /** A Species [contract 2.13]: the whole answer for its entity types: their one Kind, their Types, and what is its own.
     *  {@code clarity}: how long it stays clear of a group of holds, where that differs from the group's own. */
    public record Species(ResourceLocation id, List<ResourceLocation> entities, ResourceLocation kind, List<ResourceLocation> types, Map<ResourceLocation, Amount> resistances,
            BreakRule breaks, Map<ResourceLocation, Integer> clarity, List<ResourceLocation> statuses, List<Model.Trigger> triggers, List<Behaviour> behaviours) {
        public Species {
            entities = List.copyOf(entities);
            types = List.copyOf(types);
            resistances = Map.copyOf(resistances);
            clarity = Map.copyOf(clarity);
            statuses = List.copyOf(statuses);
            triggers = List.copyOf(triggers);
            behaviours = List.copyOf(behaviours);
        }
    }

    public record ResistanceDisplay(ResourceLocation id, ResourceLocation element, Outcome show) { }

    /** How a break meter shows [contract 2.13, "What shows on the target"]: the outcomes run when its fill crosses one of
     *  {@code steps} equal steps, when the creature breaks, and when the break ends. At most one for the pack. */
    public record BreakDisplay(ResourceLocation id, int steps, Optional<Outcome> onFill, Optional<Outcome> onBreak, Optional<Outcome> onEnd) { }
}
