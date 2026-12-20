package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.api.Who;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Self, ally and enemy [contract 2.13, the table]: a player, their summons and their tamed animals are one another's
 * allies and every other player's with theirs; any creature is any other creature's ally; the two sides are enemies. An
 * ally is never the bearer itself (the author, 2026-12-16, 151 B). And who is at peace, for an aim that picks for itself.
 */
public final class Relations {

    private Relations() {
    }

    /** Who a living thing answers to: a summon's owner, a tamed animal's owner, followed to the end; itself otherwise. */
    static UUID lead(final Arena arena, final Combatant c) {
        final Set<UUID> seen = new HashSet<>();
        Combatant at = c;
        while (seen.add(at.id())) {
            final Optional<UUID> owner = at.summon().map(Combatant.SummonRecord::owner).or(at::tamedBy);
            if (owner.isEmpty()) return at.id();
            final Optional<Combatant> next = arena.get(owner.get());
            if (next.isEmpty()) return owner.get();
            at = next.get();
        }
        return at.id();
    }

    /** Whether it stands on the players' side: a player, a player's summon, a tamed animal. */
    static boolean ofPlayers(final Arena arena, final Combatant c) {
        if (c.isPlayer() || c.tamedBy().isPresent()) return true;
        return c.summon().isPresent() && arena.get(lead(arena, c)).map(Combatant::isPlayer).orElse(false);
    }

    public static Who.Relation of(final Arena arena, final Combatant bearer, final Combatant other) {
        if (bearer.id().equals(other.id())) return Who.Relation.SELF;
        return ofPlayers(arena, bearer) == ofPlayers(arena, other) ? Who.Relation.ALLY : Who.Relation.ENEMY;
    }

    /** Whether a creature is no threat to a player's side: it hunts neither the player nor their summons nor their pets.
     *  (The battle adds the other half: the player has not struck it lately.) */
    static boolean huntsNone(final Arena arena, final UUID player, final Combatant creature) {
        return creature.hunts().flatMap(arena::get).map(prey -> !lead(arena, prey).equals(player)).orElse(true);
    }
}
