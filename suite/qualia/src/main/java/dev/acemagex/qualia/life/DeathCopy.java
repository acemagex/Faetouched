package dev.acemagex.qualia.life;

import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.QualiaValues;
import dev.acemagex.qualia.value.Values;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/**
 * What a player's values become at a respawn after death, quale by quale, by each quale's {@code on_death}: needs no
 * game, so the plain Java tests hold it. A headless server has no player to kill; this function is the respawn's logic,
 * and the play stop checks it once by eye.
 */
public final class DeathCopy {

    private DeathCopy() {
    }

    /**
     * The values the new player keeps: each declared quale's value whose {@code on_death} keeps it; a value of a quale
     * that is not declared (its file removed or refused) is kept untouched, as on stacks, so putting the file back
     * restores it. Landed; null when nothing is kept.
     */
    public static QualiaValues kept(final QualiaValues before, final Function<ResourceLocation, Optional<Quale>> qualia) {
        if (before == null || before.isEmpty()) return null;
        final Map<ResourceLocation, Integer> out = new TreeMap<>(QualeSet.ORDER);
        before.map().forEach((id, v) -> {
            final Optional<Quale> q = qualia.apply(id);
            if (q.isEmpty() || q.get().onDeath().keep()) out.put(id, v);
        });
        return Values.land(out, qualia);
    }
}
