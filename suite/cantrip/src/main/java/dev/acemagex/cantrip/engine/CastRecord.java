package dev.acemagex.cantrip.engine;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

/**
 * What every cast, and everything a cast makes, carries [contract 2.9; sketch 5]: a bolt, a zone, a pool, a status stack, a
 * summon and a queued action each keep the record they were made under, so depth and the root's budget follow a chain
 * across ticks.
 *
 * @param castId this cast's (or action's) own ID
 * @param rootId the paid cast (or reactive root) at the bottom of the chain
 * @param depth  0 for a player's paid cast or a reactive root; one more for each trigger
 * @param paid   a cast a player started; false for a trigger's free cast or action
 * @param marks  what is inherited by everything this causes
 * @param caster who acts
 * @param about  the spell this record is a cast's or a pair's action of; {@link About#NOTHING} for a curio's or a status's
 * @param slot   the staff's face of a paid cast, -1 otherwise
 */
public record CastRecord(long castId, long rootId, int depth, boolean paid, Marks marks, UUID caster, About about, int slot) {

    /**
     * The inherited marks [contract 2.9].
     *
     * @param periodic caused by a status's, a zone's or a pool's pulse
     * @param reactive under a root no cast started (a hurt from outside Cantrip, a recharge)
     * @param minion   caused by a minion's attack
     * @param fromBreak caused by a staff's break effect: nothing that carries it fires a break effect [contract 2.13]
     * @param sources  the curio sources already in the chain, each as {@code <wearer>|<source ID>}: a source never fires
     *                 again in a chain it is part of, and another's may (the author, 2026-12-16)
     */
    public record Marks(boolean periodic, boolean reactive, boolean minion, boolean fromBreak, Set<String> sources) {
        public static final Marks NONE = new Marks(false, false, false, false, Set.of());
        static final Marks REACTIVE = new Marks(false, true, false, false, Set.of());

        public Marks {
            sources = Set.copyOf(sources);
        }

        Marks asPeriodic() {
            return new Marks(true, reactive, minion, fromBreak, sources);
        }

        Marks asMinion() {
            return new Marks(periodic, reactive, true, fromBreak, sources);
        }

        Marks asFromBreak() {
            return new Marks(periodic, reactive, minion, true, sources);
        }

        Marks with(final String source) {
            final Set<String> all = new HashSet<>(sources);
            all.add(source);
            return new Marks(periodic, reactive, minion, fromBreak, all);
        }
    }

    /** A record's spell, its tags after the pair's stage, and which stats it has once resolved ({@code has_stat}). */
    public record About(Optional<ResourceLocation> spell, Set<ResourceLocation> tags, Set<ResourceLocation> stats) {
        public static final About NOTHING = new About(Optional.empty(), Set.of(), Set.of());

        public About {
            tags = Set.copyOf(tags);
            stats = Set.copyOf(stats);
        }

        public static About of(final ResolvedSpell spell) {
            return new About(Optional.of(spell.spell()), spell.tagSet(), spell.stats().keySet());
        }
    }

    /** Free in the sense of include_free: not paid by a player (a reactive root counts as free). */
    public boolean free() {
        return !paid;
    }

    public boolean periodic() {
        return marks.periodic();
    }

    public boolean reactive() {
        return marks.reactive();
    }

    public boolean minion() {
        return marks.minion();
    }

    public boolean fromBreak() {
        return marks.fromBreak();
    }

    public Optional<ResourceLocation> spell() {
        return about.spell();
    }

    public Set<ResourceLocation> tags() {
        return about.tags();
    }

    /** A player's paid cast: a root of its own. */
    public static CastRecord paid(final long id, final UUID caster, final About about, final int slot) {
        return new CastRecord(id, id, 0, true, Marks.NONE, caster, about, slot);
    }

    /** A root no cast started: a hurt, a death, a heal or a weapon hit from outside Cantrip, a creature's starting coat. */
    public static CastRecord reactive(final long id, final UUID bearer) {
        return new CastRecord(id, id, 0, false, Marks.REACTIVE, bearer, About.NOTHING, -1);
    }

    /** A root for a staff's own change of charges (a recharge, a rest, a site, an item): reactive, about one spell. */
    public static CastRecord upkeep(final long id, final UUID caster, final ResourceLocation spell) {
        return new CastRecord(id, id, 0, false, Marks.REACTIVE, caster,
                new About(Optional.of(spell), Set.of(), Set.of()), -1);
    }

    /** The record of an action a trigger sets off from an event under this record; {@code source} is the curio source's
     *  mark when the trigger is one's. */
    public CastRecord triggered(final long newId, final UUID bearer, final About what, final Optional<String> source) {
        return new CastRecord(newId, rootId, depth + 1, false, source.map(marks::with).orElse(marks), bearer, what, -1);
    }

    /** A staff's break effect, set off by a hit under this record [contract 2.13]: a trigger's action of no spell's, with
     *  the mark that keeps it, and all it causes, from firing another. */
    public CastRecord breakEffect(final long newId, final UUID player) {
        return new CastRecord(newId, rootId, depth + 1, false, marks.asFromBreak(), player, About.NOTHING, -1);
    }

    /** A creature's own reaction to an event under this record [contract 2.9]: a root of its own, so it is never charged
     *  to a player, with the depth (one deeper) and the marks carried on, so a chain through creatures still ends. */
    public CastRecord reaction(final long newId, final UUID creature) {
        return new CastRecord(newId, newId, depth + 1, false, marks, creature, About.NOTHING, -1);
    }

    /** A free cast this record makes: one deeper, its marks kept but for {@code reactive}'s meaning (it stays on). */
    public CastRecord freeCast(final long newId, final UUID who, final About what) {
        return new CastRecord(newId, rootId, depth + 1, false, marks, who, what, -1);
    }

    /** One deeper, same root and marks, paid included (a status's pulse): a pulse of a paid
     *  chain is periodic, not free; only what a trigger casts is free. */
    public CastRecord deeper(final long newId) {
        return new CastRecord(newId, rootId, depth + 1, paid, marks, caster, about, -1);
    }

    /** The same record about a spell: a trigger's restore names the spell whose charges moved, not the one it came from. */
    public CastRecord about(final ResourceLocation spell) {
        return new CastRecord(castId, rootId, depth, paid, marks, caster, new About(Optional.of(spell), Set.of(), Set.of()), slot);
    }

    /** A creature's own blow linked to the chain that struck it (contract 2.9): one deeper in that chain, with the sources
     *  and the break effect in it, but neither a pulse nor a minion's attack, whatever of the chain's last touched the creature. */
    public CastRecord answered(final long newId) {
        return new CastRecord(newId, rootId, depth + 1, paid, new Marks(false, marks.reactive(), false, marks.fromBreak(), marks.sources()), caster, about, -1);
    }

    /** The same record under IDs of another battle's (a status taken up again): its depth, marks and spell stay. */
    CastRecord renumbered(final long newId, final long newRoot) {
        return new CastRecord(newId, newRoot, depth, paid, marks, caster, about, slot);
    }

    /** The same record, marked periodic (what a pulse does is periodic). */
    public CastRecord asPeriodic() {
        return periodic() ? this : new CastRecord(castId, rootId, depth, paid, marks.asPeriodic(), caster, about, slot);
    }

    /** The same record, marked as a minion's attack. */
    public CastRecord asMinion() {
        return minion() ? this : new CastRecord(castId, rootId, depth, paid, marks.asMinion(), caster, about, slot);
    }
}
