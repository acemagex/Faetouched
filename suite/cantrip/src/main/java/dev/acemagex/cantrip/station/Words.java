package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.engine.Bonus;
import dev.acemagex.cantrip.engine.Curios;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.staff.MadeParts;
import dev.acemagex.cantrip.staff.PairWords;
import dev.acemagex.cantrip.staff.StaffLines;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/** The workstation's and the codex's sentences. What a pack has written a line for says that line; the rest is made from the
 *  files, so it is never wrong, if plain. */
public final class Words {

    /** The order a spell's stats are told in: what it does, then how far and how long, then what it costs. */
    public static final List<ResourceLocation> ORDER = List.of(StatDef.DAMAGE, StatDef.NUM_PROJECTILES, StatDef.NUM_TARGETS, StatDef.NUM_SUMMONS, StatDef.MINION_DAMAGE, StatDef.MINION_HEALTH,
            StatDef.MINION_DURATION, StatDef.HEAL, StatDef.WARD, StatDef.RANGE, StatDef.RADIUS, StatDef.DURATION, StatDef.PULSE, StatDef.CAST_TIME, StatDef.MAX_CHARGES, StatDef.COOLDOWN,
            StatDef.RECOVERY, StatDef.SPEED, StatDef.KNOCKBACK);
    /** That order, and after it any other stat by its ID. */
    public static final Comparator<ResourceLocation> STATS =
            Comparator.<ResourceLocation>comparingInt(s -> ORDER.contains(s) ? ORDER.indexOf(s) : ORDER.size()).thenComparing(Comparator.naturalOrder());

    private Words() {
    }

    public static MutableComponent name(final String kind, final ResourceLocation id) {
        return StaffLines.name(kind, id);
    }

    public static MutableComponent stat(final ResourceLocation id) {
        return Component.translatableWithFallback("cantrip.stat." + id.getNamespace() + "." + id.getPath(), id.getPath().replace('_', ' '));
    }

    /** A number as a player writes it: no needless zeros, and its sign. */
    static String signed(final double n) {
        final String s = new BigDecimal(Double.toString(n)).stripTrailingZeros().toPlainString();
        return n > 0 ? "+" + s : s;
    }

    /** "+2 projectiles", "-25% damage", both, or that it depends. */
    private static MutableComponent change(final ResourceLocation stat, final double percent, final double flat, final boolean varies) {
        final StringBuilder b = new StringBuilder();
        if (percent != 0) b.append(signed(percent)).append('%');
        if (flat != 0) b.append(b.isEmpty() ? "" : " ").append(signed(flat));
        return b.isEmpty() || varies ? Component.translatable("cantrip.words.varies", stat(stat)) : Component.translatable("cantrip.words.change", b.toString(), stat(stat));
    }

    /** What a pair does, in one or more phrases: the pack's own line for it, else its file's. */
    public static List<Component> pair(final PairWords.Pair p) {
        final String own = own(p);
        return Language.getInstance().has(own) ? List.of(Component.translatable(own)) : made(p);
    }

    /** The same in one line, for a server to send: whether the pack has a line of its own is for the client to find. */
    public static Component pairLine(final PairWords.Pair p) {
        return Component.translatableWithFallback(own(p), "%s", joined(made(p), "; "));
    }

    private static String own(final PairWords.Pair p) {
        return "cantrip.pair." + p.id().getNamespace() + "." + p.id().getPath().replace('/', '.');
    }

    private static List<Component> made(final PairWords.Pair p) {
        final List<Component> out = new ArrayList<>();
        p.changes().forEach(c -> out.add(change(c.stat(), c.percent(), c.flat(), c.varies())));
        p.elements().forEach(e -> out.add(Component.translatable("cantrip.words.adds_hit", name("tag", e))));
        p.tags().forEach(t -> out.add(Component.translatable("cantrip.words.counts_as", name("tag", t))));
        p.statuses().forEach(s -> out.add(Component.translatable("cantrip.words.leaves", name("status", s))));
        p.pieces().forEach(x -> out.add(Component.translatable("cantrip.words.adds", name("piece", x))));
        if (p.triggers()) out.add(Component.translatable("cantrip.words.answers"));
        p.settings().forEach(s -> out.add(Component.translatable("cantrip.words.setting", Component.translatableWithFallback("cantrip.setting." + s.key(), s.key().replace('_', ' ')), s.value())));
        return out;
    }

    /** "Fire damage +25%". */
    public static MutableComponent bonus(final StationView.Reached r) {
        return Component.translatable("cantrip.words.bonus", to(r.scope(), r.of(), r.stat()), change(r.stat(), r.percent(), r.flat(), r.varies()));
    }

    /** @param secret whether it is for one cut that its reader has not learned: said, and not named */
    public static MutableComponent bonus(final MadeParts.Gives g, final boolean secret) {
        return Component.translatable("cantrip.words.bonus", secret ? Component.translatable("cantrip.station.not_found") : to(g.scope(), g.of(), g.stat()),
                change(g.stat(), g.percent(), g.flat(), g.varies()));
    }

    private static MutableComponent to(final Bonus.Scope scope, final Optional<ResourceLocation> of, final ResourceLocation stat) {
        return scope == Bonus.Scope.GLOBAL ? Component.translatable("cantrip.words.every_spell") : name(scope == Bonus.Scope.TAG ? "tag" : "spell", of.orElse(stat));
    }

    /** What an enchantment does on a break: the pack's own line for it, else its file's pieces. */
    public static List<Component> enchantment(final ResourceLocation id, final MadeParts.Enchantment e) {
        final String own = own(id);
        return Language.getInstance().has(own) ? List.of(Component.translatable(own)) : made(e);
    }

    /** The same in one line, for a server to send: whether the pack has a line of its own is for the client to find. */
    public static Component enchantmentLine(final ResourceLocation id, final MadeParts.Enchantment e) {
        return Component.translatableWithFallback(own(id), "%s", joined(made(e), ", "));
    }

    private static String own(final ResourceLocation id) {
        return "cantrip.enchantment_words." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }

    private static List<Component> made(final MadeParts.Enchantment e) {
        final List<Component> out = new ArrayList<>();
        e.pieces().forEach(p -> out.add(name("piece", p)));
        e.statuses().forEach(s -> out.add(Component.translatable("cantrip.words.leaves", name("status", s))));
        return out;
    }

    /** Ticks as seconds: "5", "1.5". */
    public static String seconds(final int ticks) {
        return new BigDecimal(ticks).divide(BigDecimal.valueOf(20)).stripTrailingZeros().toPlainString();
    }

    /** The pack's own line for a curio, if it has one. For a client: whose language it is. */
    public static Optional<Component> curio(final boolean source, final ResourceLocation id) {
        final String own = own(source, id);
        return Language.getInstance().has(own) ? Optional.of(Component.translatable(own)) : Optional.empty();
    }

    /** The same for a server to send: a dash where the pack has none. */
    public static Component curioLine(final boolean source, final ResourceLocation id) {
        return Component.translatableWithFallback(own(source, id), "–");
    }

    private static String own(final boolean source, final ResourceLocation id) {
        return "cantrip." + (source ? "curio_source" : "curio_result") + "_words." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }

    /** What is worn of one effect, and which half is missing [contract 3.8, the third warning]. */
    public static MutableComponent worn(final Curios.Worn w) {
        final MutableComponent effect = name("effect", w.effect());
        if (w.results().isEmpty()) return Component.translatable("cantrip.words.nothing_adds", effect, all("curio_source", w.sources()));
        if (w.sources().isEmpty()) return Component.translatable("cantrip.words.nothing_starts", effect, all("curio_result", w.results()));
        return Component.translatable("cantrip.words.whole", effect, all("curio_source", w.sources()), all("curio_result", w.results()));
    }

    public static MutableComponent all(final String kind, final List<ResourceLocation> ids) {
        return joined(ids.stream().map(id -> (Component) name(kind, id)).toList(), ", ");
    }

    public static MutableComponent joined(final List<Component> of, final String between) {
        final MutableComponent out = Component.empty();
        for (int i = 0; i < of.size(); i++) out.append(i == 0 ? "" : between).append(of.get(i));
        return out;
    }
}
