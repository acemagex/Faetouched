package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Nature;
import dev.acemagex.cantrip.data.Defs;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * The random-loadout test over any data [contract 5.7, "Over every real part"]: staves drawn from the frames, woods, cuts,
 * glyphs, enchantments and curios of a set of definitions, each fought for ten seconds and measured. Nothing fails here:
 * what comes back is a list, worst first, of the staves past a limit, with their parts named, for the author to fix or to
 * let stand. It sees runaway numbers, never whether a build is dull, nor what comes back through the game or turns on aim.
 */
final class Staves {

    static final int TICKS = 200;

    private Staves() {
    }

    /** The limits a staff is held to: numbers the author sets for the pack. {@code held}: percent of the fight.
     *  {@code effects}: free actions of one cast, break effects apart. {@code spent}: what one cast that kills the caster's own
     *  minions may do to a crowd, which is allowed play and has a line of its own (the author, 154 A). */
    record Limits(int damage, int cast, int charges, int held, int effects, int spent) { }

    /** One staff's worst over every target, and what it is made of. {@code target}: the one its damage was highest on. */
    record Measure(Loadout staff, int damage, int cast, int charges, int held, int effects, int spent, String target) {
        /** How far past its limits a staff is: the largest share of any limit it uses (1 is the limit itself). */
        double over(final Limits l) {
            return java.util.stream.DoubleStream.of((double) damage / l.damage(), (double) cast / l.cast(), (double) charges / l.charges(), (double) held / l.held(),
                    (double) effects / l.effects(), (double) spent / l.spent()).max().orElseThrow();
        }
    }

    /** {@code count} random staves of these definitions, measured; the worst first. */
    static List<Measure> measure(final Definitions defs, final int count, final long seed, final Limits limits) {
        final List<Measure> out = new ArrayList<>();
        final Random rnd = new Random(seed);
        for (int i = 0; i < count; i++) out.add(fight(defs, random(defs, rnd, i + 1), seed + i));
        out.sort(Comparator.comparingDouble((Measure m) -> m.over(limits)).reversed());
        return out;
    }

    private static <T> Optional<ResourceLocation> one(final Random rnd, final SortedMap<ResourceLocation, T> from) {
        if (from.isEmpty() || rnd.nextInt(8) == 0) return Optional.empty();
        return Optional.of(List.copyOf(from.keySet()).get(rnd.nextInt(from.size())));
    }

    /** A staff as a player could build one: four different cuts, a glyph on each that works with it more often than not. */
    static Loadout random(final Definitions d, final Random rnd, final long version) {
        final List<ResourceLocation> cuts = new ArrayList<>(d.spells().values().stream().filter(s -> s.gem().isPresent()).map(Defs.Spell::id).toList());
        java.util.Collections.shuffle(cuts, rnd);
        final List<Loadout.Face> faces = new ArrayList<>();
        for (final ResourceLocation spell : cuts.subList(0, Math.min(Loadout.FACES, cuts.size()))) {
            final List<ResourceLocation> works = d.pairs().values().stream().filter(p -> p.spell().equals(spell)).map(Defs.Pair::glyph).toList();
            final ResourceLocation glyph = !works.isEmpty() && rnd.nextInt(4) > 0 ? works.get(rnd.nextInt(works.size())) : one(rnd, d.glyphs()).orElse(null);
            faces.add(Loadout.Face.of(spell, glyph));
        }
        // Curios have no cap, so half the staves wear every one there is, and the rest a random share.
        final int share = rnd.nextInt(2) == 0 ? 100 : rnd.nextInt(101);
        return new Loadout(version, one(rnd, d.frames()), one(rnd, d.woods()), one(rnd, d.enchantments()), faces,
                d.curioSources().keySet().stream().filter(x -> rnd.nextInt(100) < share).toList(),
                d.curioResults().keySet().stream().filter(x -> rnd.nextInt(100) < share).toList());
    }

    /** One fight's numbers, and the casts that killed a minion of the caster's own. */
    private static final class Counts {
        final Map<Long, Integer> damage = new HashMap<>();
        final Map<Long, Integer> effects = new HashMap<>();
        final Set<Long> spent = new HashSet<>();
        int holds;

        int most(final Map<Long, Integer> per, final boolean own) {
            return per.entrySet().stream().filter(e -> spent.contains(e.getKey()) == own).mapToInt(Map.Entry::getValue).max().orElse(0);
        }
    }

    private static Harness.Stand undying(final Harness h, final String name, final Nature nature, final Vec3 at) {
        final Harness.Stand s = h.pens.add(new Harness.Stand(name, false, false, nature, 100_000, 0, at));
        s.undying = true;
        s.hunts = Optional.of(Harness.CASTER);
        return s;
    }

    /** One hand on a staff: it casts whatever is ready the tick it may, and holds a spell that is held to its very end, with no
     *  other cast meanwhile; as {@code cast.Casting} runs one a player never lets go of. */
    static final class Hand {
        private final Harness h;
        private final Harness.Stand caster;
        private Optional<ResolvedSpell> held = Optional.empty();
        private Optional<Battle.Stream> stream = Optional.empty();
        private int slot;
        private long ends;
        private long pulse;

        Hand(final Harness h, final Harness.Stand caster) {
            this.h = h;
            this.caster = caster;
        }

        /** One tick. {@code from}: the face it tries first. */
        void tick(final int from) {
            if (held.isPresent()) {
                hold();
                return;
            }
            for (int i = 0; i < Loadout.FACES; i++) if (press((from + i) % Loadout.FACES)) return;
        }

        /** Whether it cast, or began to hold. */
        private boolean press(final int face) {
            final Battle.Ready r = h.battle.ready(caster, face, true);
            if (r.result() != Battle.CastResult.CAST) return false;
            final ResolvedSpell s = r.spell().orElseThrow();
            if (s.held().isEmpty()) return h.battle.cast(caster, face) == Battle.CastResult.CAST;
            held = r.spell();
            slot = face;
            ends = h.tick + s.whole(StatDef.CAST_TIME, 1);
            pulse = h.tick + s.whole(StatDef.PULSE, 1);
            stream = s.held().get() == Defs.Channel.STREAM ? h.battle.open(caster, face, true).stream() : Optional.empty();
            return true;
        }

        private void hold() {
            if (stream.isPresent()) {
                for (; pulse <= h.tick && pulse < ends; pulse += held.get().whole(StatDef.PULSE, 1)) h.battle.pulse(stream.get());
            }
            if (h.tick < ends) return;
            held = Optional.empty();
            if (stream.isPresent()) h.battle.close(stream.get());
            else h.battle.cast(caster, slot);
            stream = Optional.empty();
        }
    }

    private static Counts play(final Harness h, final Loadout staff, final Harness.Stand first, final long seed) {
        final Counts c = new Counts();
        final Harness.Stand caster = h.caster();
        h.loadout(caster, staff);
        h.battle.onHit(r -> { if (h.pens.stands.get(r.target()).summon.isEmpty()) c.damage.merge(r.hit().record().rootId(), r.landed(), Integer::sum); });
        h.battle.onAction(a -> { if (!a.breakEffect()) c.effects.merge(a.action().rootId(), 1, Integer::sum); });
        h.battle.onEvent(e -> { if (e.kind() == Model.EventKind.KILL && h.pens.stands.get(e.target().orElseThrow()).summon.isPresent()) c.spent.add(e.record().rootId()); });
        final Random rnd = new Random(seed);
        final Hand hand = new Hand(h, caster);
        for (int t = 0; t < TICKS; t++) {
            hand.tick(rnd.nextInt(Loadout.FACES));
            h.step();
            if (h.battle.statuses().of(first.id).keySet().stream().map(h.defs.statuses()::get).anyMatch(s -> s != null && !s.groups().isEmpty())) c.holds++;
        }
        return c;
    }

    /** Ten seconds against one creature no file names, then one of each the files describe, none of which can die but each
     *  of which breaks; then against six at once, with minions that go from one to the next and are killed. */
    static Measure fight(final Definitions d, final Loadout staff, final long seed) {
        int damage = 0;
        int cast = 0;
        int held = 0;
        int effects = 0;
        String worst = UNNAMED;
        final SortedMap<String, Nature> creatures = new TreeMap<>(d.natures());
        creatures.put(UNNAMED, Nature.NONE);
        for (final Map.Entry<String, Nature> creature : creatures.entrySet()) {
            final Harness h = new Harness(d, seed);
            final Counts c = play(h, staff, undying(h, "target", creature.getValue(), new Vec3(1.5, 0, 0)), seed);
            final int total = c.damage.values().stream().mapToInt(Integer::intValue).sum();
            if (total > damage) {
                damage = total;
                worst = creature.getKey();
            }
            cast = Math.max(cast, c.most(c.damage, false));
            held = Math.max(held, c.holds * 100 / TICKS);
            effects = Math.max(effects, c.most(c.effects, false));
        }
        final Harness crowd = new Harness(d, seed);
        crowd.roaming = true;
        Harness.Stand first = null;
        for (int i = 0; i < 6; i++) {
            final Harness.Stand s = undying(crowd, "crowd" + i, Nature.NONE, new Vec3(2 + i, 0, i % 2));
            if (i == 0) first = s;
        }
        final Counts c = play(crowd, staff, first, seed);
        int charges = 0;
        for (int i = 0; i < Loadout.FACES; i++) charges = Math.max(charges, crowd.battle.resolve(Harness.CASTER, i).map(r -> r.whole(StatDef.MAX_CHARGES, 0)).orElse(0));
        return new Measure(staff, damage, cast, charges, held, Math.max(effects, c.most(c.effects, false)), c.most(c.damage, true), worst);
    }

    static final String UNNAMED = "a creature no file names";

    /** A staff's parts, named. */
    static String parts(final Loadout l) {
        final StringBuilder s = new StringBuilder();
        s.append("frame ").append(l.frame().map(ResourceLocation::toString).orElse("none")).append("; wood ").append(l.wood().map(ResourceLocation::toString).orElse("none"))
                .append("; enchantment ").append(l.enchantment().map(ResourceLocation::toString).orElse("none")).append("; faces ");
        s.append(String.join(", ", l.faces().stream().filter(f -> f.spell().isPresent())
                .map(f -> f.spell().get() + f.glyph().map(g -> " with " + g).orElse("")).toList()));
        final List<String> worn = new ArrayList<>();
        l.sources().forEach(x -> worn.add(x.toString()));
        l.results().forEach(x -> worn.add(x.toString()));
        return s.append("; curios ").append(worn.isEmpty() ? "none" : String.join(", ", worn)).toString();
    }

    /** The report: how many staves, how many past a limit, and those, worst first, each limit passed marked. */
    static String report(final List<Measure> all, final Limits l, final int most) {
        final List<Measure> past = all.stream().filter(m -> m.over(l) > 1).toList();
        final StringBuilder s = new StringBuilder();
        s.append(all.size()).append(" staves, ").append(past.size()).append(" past a limit (damage in ten seconds ").append(l.damage()).append(", damage of one cast ")
                .append(l.cast()).append(", charges ").append(l.charges()).append(", time held ").append(l.held()).append("%, effects of one cast ").append(l.effects())
                .append(", a cast on a crowd that kills its caster's own minions ").append(l.spent()).append(")\n");
        for (final Measure m : past.subList(0, Math.min(most, past.size()))) {
            final List<String> over = new ArrayList<>();
            if (m.damage() > l.damage()) over.add(m.damage() + " damage in ten seconds, on " + m.target());
            if (m.cast() > l.cast()) over.add(m.cast() + " from one cast");
            if (m.charges() > l.charges()) over.add(m.charges() + " charges");
            if (m.held() > l.held()) over.add("held " + m.held() + "% of the time");
            if (m.effects() > l.effects()) over.add(m.effects() + " effects from one cast, break effects apart");
            if (m.spent() > l.spent()) over.add(m.spent() + " on a crowd from one cast that kills its caster's own minions");
            s.append("- ").append(String.join("; ", over)).append(": ").append(parts(m.staff())).append('\n');
        }
        if (past.size() > most) s.append("(").append(past.size() - most).append(" more)\n");
        return s.toString();
    }
}
