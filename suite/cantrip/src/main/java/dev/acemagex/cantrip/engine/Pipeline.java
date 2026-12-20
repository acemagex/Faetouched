package dev.acemagex.cantrip.engine;

import com.google.gson.JsonObject;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.heddle.api.RuleContext;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/**
 * From a staff's face to a resolved spell [contract 2.8]: the base spell; the pair's design (the only stage that changes
 * tags); the frame and the wood; the bearer's statuses (each once); then every stat by the one rule. Curios and the
 * enchantment never give a stat. Cached on (loadout version, status-set version, definitions' generation).
 */
public final class Pipeline {

    /** Re-reads one piece call with settings merged in (the piece's own read checks them again). */
    public interface Reread extends BiFunction<Model.PieceCall, JsonObject, Model.PieceCall> { }

    private final Reread reread;
    private final RuleHost host;
    private final Instruments instruments;
    private final Map<String, ResolvedSpell> cache = new HashMap<>();

    public Pipeline(final Reread reread, final RuleHost host, final Instruments instruments) {
        this.reread = reread;
        this.host = host;
        this.instruments = instruments;
    }

    /** A source of bonuses beside the spell and its design: its bonuses, and the context its quantities read. */
    public record Source(List<Bonus> bonuses, Supplier<RuleContext> context) { }

    /**
     * A staff's face. {@code statusBoons} are the bearer's statuses' boons, one per status; {@code statusVersion} changes
     * whenever they do; {@code bearerContext} is what a frame's, a wood's or a status's quantity reads.
     */
    public Optional<ResolvedSpell> resolve(final Definitions defs, final java.util.UUID bearer, final Loadout loadout, final int slot,
            final List<Model.Boon> statusBoons, final long statusVersion, final Supplier<RuleContext> bearerContext) {
        if (slot < 0 || slot >= Loadout.FACES || !loadout.firstOfItsSpell(slot)) return Optional.empty();
        final String key = bearer + "|slot" + slot + "|" + loadout.version() + "|" + statusVersion + "|" + defs.generation();
        final ResolvedSpell hit = cache.get(key);
        if (hit != null) return Optional.of(hit);
        final Loadout.Face f = loadout.faces().get(slot);
        final Optional<ResolvedSpell> r = build(defs, f.spell().get(), slot, f.glyph(), f.gemContext().orElse(bearerContext),
                frameAndWood(defs, loadout), statusBoons, bearerContext);
        r.ifPresent(v -> cache.put(key, v));
        return r;
    }

    /**
     * A free cast's spell [sketch 6.3]: through the bearer's loadout when the spell sits in it, else the base spell with
     * the bearer's statuses alone (no glyph, no frame, no wood).
     */
    public Optional<ResolvedSpell> resolveFree(final Definitions defs, final java.util.UUID bearer, final Optional<Loadout> loadout,
            final ResourceLocation spell, final List<Model.Boon> statusBoons, final long statusVersion, final Supplier<RuleContext> bearerContext) {
        if (loadout.isPresent()) {
            final int slot = loadout.get().slotOf(spell);
            if (slot >= 0) return resolve(defs, bearer, loadout.get(), slot, statusBoons, statusVersion, bearerContext);
        }
        final String key = bearer + "|free" + spell + "|" + loadout.map(Loadout::version).orElse(-1L) + "|" + statusVersion + "|" + defs.generation();
        final ResolvedSpell hit = cache.get(key);
        if (hit != null) return Optional.of(hit);
        final Optional<ResolvedSpell> r = build(defs, spell, -1, Optional.empty(), bearerContext, List.of(), statusBoons, bearerContext);
        r.ifPresent(v -> cache.put(key, v));
        return r;
    }

    public void clear() {
        cache.clear();
    }

    /** How many resolved spells the cache holds before it is emptied: old keys (past loadout and status versions) pile up. */
    static final int CACHE_CAP = 4096;

    /** Empties the cache once it passes {@link #CACHE_CAP}; called from the battle's periodic clean. */
    public void trim() {
        if (cache.size() > CACHE_CAP) cache.clear();
    }

    int cacheSize() {
        return cache.size();
    }

    private static List<Bonus> frameAndWood(final Definitions defs, final Loadout l) {
        final List<Bonus> out = new ArrayList<>();
        l.frame().map(defs.frames()::get).ifPresent(f -> out.addAll(f.bonuses()));
        l.wood().map(defs.woods()::get).ifPresent(w -> out.addAll(w.bonuses()));
        return out;
    }

    private Optional<ResolvedSpell> build(final Definitions defs, final ResourceLocation spellId, final int slot, final Optional<ResourceLocation> glyph,
            final Supplier<RuleContext> gemContext, final List<Bonus> staffBonuses, final List<Model.Boon> statuses,
            final Supplier<RuleContext> bearerContext) {
        final Defs.Spell spell = defs.spells().get(spellId);
        if (spell == null) return Optional.empty();
        final Optional<Defs.Pair> design = glyph.flatMap(g -> defs.design(spellId, g));
        final ResolvedSpell.Design state = glyph.isEmpty() ? ResolvedSpell.Design.NO_GLYPH
                : design.isPresent() ? ResolvedSpell.Design.DESIGNED : ResolvedSpell.Design.NOTHING_DESIGNED;

        // Stage 2: the pair's design (the only stage that changes tags).
        final LinkedHashSet<ResourceLocation> tags = new LinkedHashSet<>(spell.tags());
        final LinkedHashSet<ResourceLocation> types = new LinkedHashSet<>(spell.damageTypes());
        Model.PieceCall cast = spell.cast();
        final Map<ResourceLocation, BigDecimal> bases = new TreeMap<>(spell.stats());
        bases.putIfAbsent(StatDef.RECOVERY, StatDef.DEFAULT_RECOVERY);
        final List<Model.Trigger> triggers = new ArrayList<>();
        final List<Contribution> contributions = new ArrayList<>();
        if (design.isPresent()) {
            final Defs.Pair d = design.get();
            tags.addAll(d.addTags());
            types.addAll(d.addDamageTypes());
            cast = merge(cast, d);
            triggers.addAll(d.triggers());
            for (final Map.Entry<ResourceLocation, Model.StatChange> e : d.stats().entrySet()) {
                final BigDecimal flat = number(e.getValue().flat(), gemContext);
                final BigDecimal percent = number(e.getValue().percent(), gemContext);
                if (!bases.containsKey(e.getKey())) {
                    bases.put(e.getKey(), flat);                          // a design's flat on a stat the spell lacks becomes its base
                    contributions.add(new Contribution(e.getKey(), percent, BigDecimal.ZERO));
                } else {
                    contributions.add(new Contribution(e.getKey(), percent, flat));
                }
            }
        }
        final Set<ResourceLocation> tagSet = Set.copyOf(tags);
        // Stages 3 and 4: read against the tags after stage 2.
        for (final Bonus b : staffBonuses) collect(b, spellId, tagSet, bearerContext, contributions);
        for (final Model.Boon boon : statuses) {
            for (final Bonus b : boon.bonuses()) collect(b, spellId, tagSet, bearerContext, contributions);
        }
        // Stage 5: every stat the spell has, by the one rule; bonuses on a stat it lacks are ignored.
        final Map<ResourceLocation, BigDecimal> stats = new LinkedHashMap<>();
        for (final Map.Entry<ResourceLocation, BigDecimal> e : bases.entrySet()) {
            final StatDef def = StatDef.get(e.getKey()).orElseThrow();
            BigDecimal pct = BigDecimal.ZERO;
            BigDecimal flat = BigDecimal.ZERO;
            for (final Contribution c : contributions) {
                if (c.stat().equals(e.getKey())) {
                    pct = pct.add(c.percent());
                    flat = flat.add(c.flat());
                }
            }
            stats.put(e.getKey(), StatResolver.value(def, e.getValue(), pct, flat));
        }
        return Optional.of(new ResolvedSpell(spellId, slot, List.copyOf(tags), List.copyOf(types), stats, cast, triggers, state, spell.recharge(), spell.channel()));
    }

    private record Contribution(ResourceLocation stat, BigDecimal percent, BigDecimal flat) { }

    private void collect(final Bonus b, final ResourceLocation spell, final Set<ResourceLocation> tags, final Supplier<RuleContext> ctx,
            final List<Contribution> out) {
        if (!b.appliesTo(spell, tags)) return;
        out.add(new Contribution(b.stat(), number(b.percent(), ctx), number(b.flat(), ctx)));
    }

    private BigDecimal number(final Amount a, final Supplier<RuleContext> ctx) {
        final double raw = a.raw(host, ctx);
        if (!Double.isFinite(raw)) instruments.nonFinite();
        return StatResolver.input(raw);
    }

    /** The design's settings and added children, merged into a copy of the cast tree, each changed piece read again. */
    private Model.PieceCall merge(final Model.PieceCall node, final Defs.Pair d) {
        final Map<String, List<Model.PieceCall>> children = new TreeMap<>();
        for (final Map.Entry<String, List<Model.PieceCall>> e : node.children().entrySet()) {
            final List<Model.PieceCall> list = new ArrayList<>();
            for (final Model.PieceCall c : e.getValue()) list.add(merge(c, d));
            children.put(e.getKey(), list);
        }
        for (final Map.Entry<String, List<Model.PieceCall>> e : d.addChildren().entrySet()) {
            final int bar = e.getKey().indexOf('|');
            final String path = bar < 0 ? "cast" : e.getKey().substring(0, bar);
            final String list = bar < 0 ? e.getKey() : e.getKey().substring(bar + 1);
            if (path.equals(node.path())) children.computeIfAbsent(list, k -> new ArrayList<>()).addAll(e.getValue());
        }
        Model.PieceCall out = new Model.PieceCall(node.piece(), node.settings(), node.read(), children, node.path());
        final JsonObject extra = d.pieceSettings().get(node.path());
        if (extra != null && !extra.isEmpty()) out = reread.apply(out, extra);
        return out;
    }
}
