package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * Worn curios joined [contract 2.9, "Curios"]: each worn source becomes one trigger whose one action is its named effect's
 * delivery, with every worn result of that effect in the delivery's child list, in the order of the results' IDs. A
 * source with no result of its effect worn makes nothing, and a result with no source does nothing ("143 - B", the
 * author, 2026-12-15); two sources of one effect make two effects, each with every result ("144 - B"). The same curio
 * worn twice counts once.
 */
public final class Curios {

    /** One whole effect: the trigger, and the source and the named effect it came from. */
    public record Joined(ResourceLocation source, ResourceLocation effect, Model.Trigger trigger) { }

    private record Kept(long version, long generation, List<Joined> joined) { }

    private final Pipeline.Reread reread;
    private final Map<UUID, Kept> cache = new HashMap<>();

    public Curios(final Pipeline.Reread reread) {
        this.reread = reread;
    }

    /** What a bearer's worn curios make whole, in the order of the sources' IDs; kept until the loadout or the data changes. */
    public List<Joined> of(final Definitions defs, final UUID bearer, final Loadout loadout) {
        if (loadout.sources().isEmpty() || loadout.results().isEmpty()) return List.of();
        final Kept k = cache.get(bearer);
        if (k != null && k.version() == loadout.version() && k.generation() == defs.generation()) return k.joined();
        final List<Joined> made = join(defs, loadout, reread);
        cache.put(bearer, new Kept(loadout.version(), defs.generation(), made));
        return made;
    }

    static List<Joined> join(final Definitions defs, final Loadout loadout, final Pipeline.Reread reread) {
        final List<Joined> out = new ArrayList<>();
        for (final ResourceLocation id : new TreeSet<>(loadout.sources())) {
            final Defs.CurioSource source = defs.curioSources().get(id);
            if (source == null) continue;
            final Defs.NamedEffect effect = defs.namedEffects().get(source.effect());
            if (effect == null) continue;
            final List<Model.PieceCall> payload = new ArrayList<>();
            boolean any = false;
            for (final ResourceLocation r : new TreeSet<>(loadout.results())) {
                final Defs.CurioResult result = defs.curioResults().get(r);
                if (result == null || !result.effect().equals(effect.id())) continue;
                payload.addAll(result.actions());             // each call's path holds its file's ID, so two results never share a ledger key
                any = true;
            }
            if (!any) continue;
            final Map<String, List<Model.PieceCall>> children = new HashMap<>(effect.deliver().children());
            final List<Model.PieceCall> list = new ArrayList<>(effect.deliver().children(effect.results()));
            list.addAll(payload);
            children.put(effect.results(), list);
            Model.PieceCall deliver = new Model.PieceCall(effect.deliver().piece(), effect.deliver().settings(), effect.deliver().read(), children,
                    effect.deliver().path());
            if (!source.settings().isEmpty()) deliver = reread.apply(deliver, source.settings());
            out.add(new Joined(id, effect.id(), source.trigger().doing(List.of(deliver))));
        }
        return List.copyOf(out);
    }

    /** What is worn of one named effect: its sources and its results, each once, in the order of their IDs. */
    public record Worn(ResourceLocation effect, List<ResourceLocation> sources, List<ResourceLocation> results) {
        /** Whether it does anything: with one half missing it does not. */
        public boolean whole() {
            return !sources.isEmpty() && !results.isEmpty();
        }
    }

    /** Every effect something worn belongs to, whole or not, in the order of their IDs [contract 3.8, the third warning]. */
    public static List<Worn> worn(final Definitions defs, final Loadout loadout) {
        final Map<ResourceLocation, List<ResourceLocation>> sources = new TreeMap<>();
        final Map<ResourceLocation, List<ResourceLocation>> results = new TreeMap<>();
        for (final ResourceLocation id : new TreeSet<>(loadout.sources())) {
            final Defs.CurioSource s = defs.curioSources().get(id);
            if (s != null && defs.namedEffects().containsKey(s.effect())) sources.computeIfAbsent(s.effect(), k -> new ArrayList<>()).add(id);
        }
        for (final ResourceLocation id : new TreeSet<>(loadout.results())) {
            final Defs.CurioResult r = defs.curioResults().get(id);
            if (r != null && defs.namedEffects().containsKey(r.effect())) results.computeIfAbsent(r.effect(), k -> new ArrayList<>()).add(id);
        }
        final TreeSet<ResourceLocation> effects = new TreeSet<>(sources.keySet());
        effects.addAll(results.keySet());
        return effects.stream().map(e -> new Worn(e, List.copyOf(sources.getOrDefault(e, List.of())), List.copyOf(results.getOrDefault(e, List.of())))).toList();
    }

    /** Forgets bearers who are gone; called from the battle's periodic clean. */
    void keepOnly(final Predicate<UUID> there) {
        cache.keySet().removeIf(there.negate());
    }

    void clear() {
        cache.clear();
    }
}
