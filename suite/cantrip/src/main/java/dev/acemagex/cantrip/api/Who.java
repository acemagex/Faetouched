package dev.acemagex.cantrip.api;

import java.util.Set;

/**
 * Whom a burst, a zone, a pool or a line reaches (the contract, 2.13 and 3.5): everything in its way, or only what stands in one
 * of these relations to the caster. "Allies" never means the caster itself (the author, 2026-12-16, 151 B): a file that
 * wants both names both, {@code ["self", "ally"]}.
 *
 * @param relations which relations are reached; empty for everything, which is what harm uses
 */
public record Who(Set<Relation> relations) {

    /** What one living thing is to another. Another player and their summons and pets are allies. */
    public enum Relation { SELF, ALLY, ENEMY }

    public static final Who ALL = new Who(Set.of());
    public static final Who ALLIES = new Who(Set.of(Relation.ALLY));
    public static final Who ENEMIES = new Who(Set.of(Relation.ENEMY));

    public Who {
        relations = Set.copyOf(relations);
    }

    public boolean all() {
        return relations.isEmpty();
    }

    public boolean reaches(final Relation relation) {
        return all() || relations.contains(relation);
    }

    /** Whether the file names the caster: a helpful piece then reaches it, where an area otherwise spares it. */
    public boolean namesSelf() {
        return relations.contains(Relation.SELF);
    }
}
