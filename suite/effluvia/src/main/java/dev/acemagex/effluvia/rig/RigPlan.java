package dev.acemagex.effluvia.rig;

import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.data.Reaction;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.rig.Chamber.Piece;
import dev.acemagex.effluvia.rig.Chamber.Sign;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The test rig's chambers for a set of definitions, and where each stands. It names blocks by id and touches no world:
 * {@link Rig} builds it. In every chamber the gas keeps to itself until its red block is broken.
 */
final class RigPlan {

    enum Section {
        /** Each gas on its own. */
        SOLO,
        /** Each two gases, the lighter below. */
        DENSITY,
        /** Gases next to each other in density, side by side. */
        SIDE,
        /** Gas through leaves, fences, bars, chains and panes. */
        PERMEABLE,
        /** Each reaction. */
        REACTIONS,
        /** Those that explode, with room around them. */
        BLASTS;

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** What the signs call things. */
    interface Names {
        String gas(GasFile gas);

        String block(String id);

        String fluid(String id);
    }

    /** Which chambers of the chosen sections to keep: those with one gas, those of one reaction, or all (both empty). */
    record Focus(String gas, String rule) {
        static final Focus ALL = new Focus("", "");

        private boolean gas(final String... in) {
            return rule.isEmpty() && (gas.isEmpty() || List.of(in).contains(gas));
        }

        private boolean rule(final Reaction r) {
            return rule.isEmpty() ? gas.isEmpty() || r.gases().contains(gas) || r.rig() != null && r.rig().partner() instanceof final Reaction.OfGas g && g.gas().equals(gas)
                    : rule.equals(r.id());
        }
    }

    record Row(Section section, List<Chamber> chambers) {
    }

    /** Both corners are in it. */
    record Box(int x1, int y1, int z1, int x2, int y2, int z2) {
        int cells() {
            return (x2 - x1 + 1) * (y2 - y1 + 1) * (z2 - z1 + 1);
        }

        String size() {
            return (x2 - x1 + 1) + " x " + (y2 - y1 + 1) + " x " + (z2 - z1 + 1) + " = " + cells() + " cells";
        }

        @Override
        public String toString() {
            return x1 + " " + y1 + " " + z1 + " to " + x2 + " " + y2 + " " + z2;
        }
    }

    /** The longest a row grows, shells included. */
    static final int ROW_LENGTH = 64;
    static final int GAP = 2;
    /** Air over the tallest chamber, for the signs. */
    static final int HEADROOM = 2;
    private static final int FULL = CellAccess.MAX_LAYERS;
    /** A gas that settles would turn into its fluid behind the divider if its cells were full. */
    private static final int SHORT = FULL - 1;
    private static final int PART = 3;
    private static final String START = "break the red block through the gap in the front";

    private record Permeable(String block, Map<String, String> state, List<Integer> thick) {
    }

    private static final List<Permeable> PERMEABLE = List.of(
            new Permeable("minecraft:oak_leaves", Map.of("persistent", "true"), List.of(1, 2, 5)),
            new Permeable("minecraft:oak_fence", Map.of(), List.of(1)),
            new Permeable("minecraft:iron_bars", Map.of(), List.of(1)),
            new Permeable("minecraft:chain", Map.of(), List.of(1)),
            new Permeable("minecraft:glass_pane", Map.of(), List.of(1)));

    private final Definitions all;
    private final Names names;
    private final Focus focus;
    final List<Row> rows = new ArrayList<>();
    /** What has no chamber, and why. */
    final List<String> missing = new ArrayList<>();
    /** The room a blast needs around it: the furthest reach of any. */
    final int blastGap;

    RigPlan(final Definitions all, final Names names, final Set<Section> sections, final Focus focus) {
        this.all = all;
        this.names = names;
        this.focus = focus;
        this.blastGap = Math.max(GAP, all.reactions().stream().mapToInt(RigPlan::reach).max().orElse(0));
        final List<GasFile> gases = all.gases();
        if (sections.contains(Section.SOLO)) {
            row(Section.SOLO, gases.stream().filter(g -> focus.gas(g.id())).map(this::solo));
        }
        if (sections.contains(Section.DENSITY)) {
            row(Section.DENSITY, gases.stream().flatMap(a -> gases.stream().skip(gases.indexOf(a) + 1L)
                    .filter(b -> focus.gas(a.id(), b.id())).map(b -> density(a, b))));
        }
        if (sections.contains(Section.SIDE)) {
            final List<GasFile> sorted = gases.stream().sorted(Comparator.comparingInt(g -> g.motion().density())).toList();
            row(Section.SIDE, Stream.iterate(1, i -> i < sorted.size(), i -> i + 1).filter(i -> focus.gas(sorted.get(i - 1).id(), sorted.get(i).id()))
                    .map(i -> side(sorted.get(i - 1), sorted.get(i))));
        }
        if (sections.contains(Section.PERMEABLE)) {
            final List<GasFile> firsts = Stream.of(true, false).flatMap(up -> gases.stream().filter(g -> g.motion().rising() == up).limit(1))
                    .filter(g -> focus.gas(g.id())).toList();
            row(Section.PERMEABLE, PERMEABLE.stream().flatMap(p -> firsts.stream().flatMap(g -> p.thick.stream().map(k -> permeable(p, g, k)))));
        }
        reactions(sections);
    }

    private void row(final Section section, final Stream<Chamber> chambers) {
        final List<Chamber> made = chambers.toList();
        // What the open sky does to a gas by itself must not spoil what the chamber is there to show.
        made.stream().filter(c -> !c.ofPlace && c.gases.stream().anyMatch(f -> minds(all.gases().get(f.gas())))).forEach(c -> c.roof = Chamber.SHADE);
        if (!made.isEmpty()) {
            rows.add(new Row(section, made));
        }
    }

    /** Whether a rule of the open sky alone holds for this gas. */
    private boolean minds(final GasFile g) {
        return all.reactions().stream().anyMatch(r -> r.gas().equals(g.id()) && r.with().isEmpty() && r.when().contains(Condition.SKY));
    }

    List<Chamber> chambers() {
        return rows.stream().flatMap(r -> r.chambers.stream()).toList();
    }

    // --- Where they stand ---

    /** Gives each chamber its place from this corner on, a row along x and the next one further along z, and returns the box they fill. */
    Box place(final int x, final int y, final int z) {
        int endX = x;
        int endY = y;
        int endZ = z;
        int rowZ = z;
        boolean first = true;
        boolean blastBefore = false;
        for (final Row row : rows) {
            final boolean blast = row.section == Section.BLASTS;
            int at = x;
            boolean fresh = true;
            for (final Chamber c : row.chambers) {
                if (fresh || at > x && at - x + c.width + 2 > ROW_LENGTH) {
                    rowZ = first ? z : endZ + 1 + (blast || blastBefore ? blastGap : GAP);
                    at = x;
                    fresh = false;
                    first = false;
                    blastBefore = blast;
                }
                c.x = at;
                c.y = y;
                c.z = rowZ;
                endX = Math.max(endX, at + c.width + 1);
                endY = Math.max(endY, y + c.height + 1 + HEADROOM);
                endZ = Math.max(endZ, rowZ + c.depth + 1);
                at += c.width + 2 + (blast ? blastGap : GAP);
            }
        }
        return new Box(x, y, z, endX, endY, endZ);
    }

    // --- Gases ---

    private int number(final GasFile g) {
        return all.gasIndex(g.id());
    }

    private GasFile gas(final String id) {
        return all.gases().get(all.gasIndex(id));
    }

    private static int most(final GasFile g) {
        return g.motion().settles() ? SHORT : FULL;
    }

    /** Fills layers of a chamber. A gas that settles gets only the one it rests on, or it would level out behind the divider. */
    private void fill(final Chamber c, final int from, final int count, final GasFile g) {
        for (int y = from; y < from + count; y++) {
            if (!rests(g, y == from, y == from + count - 1)) {
                continue;
            }
            for (int x = 0; x < c.width; x++) {
                for (int z = 0; z < c.depth; z++) {
                    c.fill(x, y, z, number(g), most(g));
                }
            }
        }
    }

    private static boolean rests(final GasFile g, final boolean lowest, final boolean highest) {
        return !g.motion().settles() || (g.motion().rising() ? highest : lowest);
    }

    private Chamber solo(final GasFile g) {
        final Chamber c = new Chamber(3, 2 * PART + 1, 3);
        fill(c, g.motion().rising() ? 0 : PART + 1, PART, g);
        c.divideLayer(PART);
        c.sign = new Sign(names.gas(g) + " alone", "it " + (g.motion().rising() ? "rises" : "sinks") + " through the hole and spreads" + maySettle(g), START, List.of());
        return c;
    }

    private String maySettle(final GasFile... gases) {
        final String into = Stream.of(gases).map(GasFile::settlesInto).filter(Objects::nonNull).map(names::fluid).collect(Collectors.joining(" and "));
        return into.isEmpty() ? "" : "; full cells may then settle into " + into;
    }

    /** One cell wide: in a wider column two gases that meet through one hole trade places only under it, and never sort themselves out. */
    private Chamber density(final GasFile a, final GasFile b) {
        final boolean first = a.motion().density() <= b.motion().density();
        final GasFile light = first ? a : b;
        final GasFile heavy = first ? b : a;
        final Chamber c = new Chamber(1, 2 * PART + 1, 1);
        fill(c, 0, PART, light);
        fill(c, PART + 1, PART, heavy);
        c.divideLayer(PART);
        c.sign = new Sign(names.gas(a) + " and " + names.gas(b) + ", one over the other", "the lighter " + names.gas(light) + " ends on top" + mayReact(a, b) + maySettle(a, b), START, List.of());
        return c;
    }

    /** Each lies one cell deep where it rests. Gases pass each other only up and down, so two that go the same way lie on different levels, the denser above. */
    private Chamber side(final GasFile light, final GasFile heavy) {
        final Chamber c = new Chamber(2 * PART + 1, 2, 3);
        final boolean rises = light.motion().rising();
        final boolean apart = rises && !heavy.motion().rising();
        final int hole = rises ? 0 : 1;
        for (int z = 0; z < c.depth; z++) {
            for (int x = 0; x < PART; x++) {
                c.fill(x, apart ? 1 : 0, z, number(light), most(light));
                c.fill(PART + 1 + x, apart ? 0 : 1, z, number(heavy), most(heavy));
                if (!apart) {
                    // What holds the one that would leave its level.
                    c.put(rises ? x : PART + 1 + x, rises ? 1 : 0, z, Chamber.GLASS);
                }
            }
            c.put(PART, 0, z, Chamber.DIVIDER);
            c.put(PART, 1, z, Chamber.DIVIDER);
        }
        c.divide(PART, hole, Chamber.DIVIDER);
        c.sign = new Sign(names.gas(light) + " and " + names.gas(heavy) + ", side by side",
                "the denser " + names.gas(heavy) + " gets under the " + names.gas(light) + " and stays over none of it" + mayReact(light, heavy) + maySettle(light, heavy), START, List.of());
        return c;
    }

    private String mayReact(final GasFile a, final GasFile b) {
        return all.reactions().stream().filter(r -> reacts(r, a, b) || reacts(r, b, a)).findFirst().map(r -> "; they may also react (" + title(r.id()) + ")").orElse("");
    }

    private static boolean reacts(final Reaction r, final GasFile gas, final GasFile partner) {
        return r.gas().equals(gas.id()) && r.with().contains(new Reaction.OfGas(partner.id()));
    }

    private Chamber permeable(final Permeable p, final GasFile g, final int thick) {
        final int part = 2;
        final Chamber c = new Chamber(3, 2 * part + 1 + thick, 3);
        final Piece piece = new Piece(p.block, p.state, false);
        if (g.motion().rising()) {
            fill(c, 0, part, g);
            c.divideLayer(part);
            c.putLayers(part + 1, thick, piece);
        } else {
            c.putLayers(part, thick, piece);
            c.divideLayer(part + thick);
            fill(c, part + thick + 1, part, g);
        }
        c.sign = new Sign(names.gas(g) + " through " + thick + " of " + names.block(p.block), "all of it passes into the far part", START, List.of());
        return c;
    }

    // --- Reactions ---

    private void reactions(final Set<Section> sections) {
        final List<Chamber> calm = new ArrayList<>();
        final List<Chamber> blasts = new ArrayList<>();
        final List<Chamber> chains = new ArrayList<>();
        final Set<String> chained = new HashSet<>();
        for (final Reaction r : all.reactions()) {
            final int reach = reach(r);
            if (!focus.rule(r) || !sections.contains(reach > 0 ? Section.BLASTS : Section.REACTIONS)) {
                continue;
            }
            final Reaction.Partner partner = partner(r);
            if (r.with().isEmpty() && r.when().contains(Condition.ULTRAWARM)) {
                missing.add(title(r.id()) + ": it needs an ultrawarm dimension, which the rig cannot be");
                continue;
            }
            if (partner == null && !r.with().isEmpty()) {
                missing.add(title(r.id()) + ": its first partner is a tag, and its file has no rig that names a block");
                continue;
            }
            final Chamber c = r.with().isEmpty() ? alone(r) : meeting(r, partner);
            c.reach = reach;
            (reach > 0 ? blasts : calm).add(c);
            if (reach > 0 && chained.add(r.gas()) && gas(r.gas()).motion().rising() && partner instanceof final Reaction.OfBlock b) {
                chains.add(chain(r, b));
            }
        }
        row(Section.REACTIONS, calm.stream());
        row(Section.BLASTS, Stream.concat(blasts.stream(), chains.stream()));
    }

    /** Whether it needs neither a partner nor a place nor a time. */
    static boolean byItself(final Reaction r) {
        return r.with().isEmpty() && r.when().equals(List.of(Condition.ALWAYS));
    }

    /** What stands for the partner; null if nothing can. */
    private static Reaction.Partner partner(final Reaction r) {
        if (r.rig() != null && r.rig().partner() != null) {
            return r.rig().partner();
        }
        final Predicate<Reaction.Partner> single = p -> switch (p) {
            case final Reaction.OfGas g -> true;
            case final Reaction.OfBlock b -> !b.ref().startsWith("#");
            case final Reaction.OfFluid f -> !f.ref().startsWith("#");
        };
        return r.with().stream().limit(1).filter(single).findFirst().orElse(null);
    }

    /** Explosion rays start at up to 1.3 times the strength and lose 0.225 every 0.3 blocks of air. */
    static int reach(final Reaction r) {
        return r.burst() instanceof final Reaction.Explosion e ? (int) Math.round(e.maxPower() * 1.3 / 0.75) : 0;
    }

    private static String floor(final Reaction r) {
        return r.rig() == null ? null : r.rig().floor();
    }

    private void putPartner(final Chamber c, final Reaction r, final Reaction.Partner partner, final int x, final int y) {
        if (floor(r) != null) {
            c.put(x, y - 1, 0, floor(r));
        }
        switch (partner) {
            case final Reaction.OfGas g -> c.fill(x, y, 0, all.gasIndex(g.gas()), r.rig() == null || r.rig().layers() == 0 ? most(gas(g.gas())) : r.rig().layers());
            case final Reaction.OfBlock b -> c.put(x, y, 0, new Piece(b.ref(), b.state(), false));
            case final Reaction.OfFluid f -> c.put(x, y, 0, new Piece(f.ref(), Map.of(), true));
        }
    }

    /**
     * The gas and its partner touch only along an edge, across which nothing reacts or moves, until the divider goes. The
     * cell beside it then moves into the divider's place whole, next to the partner.
     */
    private Chamber meeting(final Reaction r, final Reaction.Partner partner) {
        final GasFile g = gas(r.gas());
        final int gas = number(g);
        final boolean up = g.motion().rising();
        final int cells = r.rig() == null ? 1 : r.rig().cells();
        final Chamber c;
        if (!(partner instanceof Reaction.OfFluid) && most(g) < r.minLayers()) {
            // The rule wants a full cell of a gas that must not lie full: two short ones meet once the divider is gone.
            c = new Chamber(3, 2, 1);
            final int gasY = up ? 0 : 1;
            c.fill(0, gasY, 0, gas, most(g));
            c.fill(1, gasY, 0, gas, most(g));
            c.put(2, gasY, 0, Chamber.GLASS);
            c.put(0, 1 - gasY, 0, Chamber.GLASS);
            c.divide(1, 1 - gasY, Chamber.DIVIDER);
            putPartner(c, r, partner, 2, 1 - gasY);
        } else if (partner instanceof Reaction.OfFluid && !up) {
            // A fluid never flows up into the divider's place.
            c = new Chamber(1, cells + 2, 1);
            putPartner(c, r, partner, 0, 0);
            c.divide(0, 1, Chamber.DIVIDER);
            for (int y = 2; y < cells + 2; y++) {
                c.fill(0, y, 0, gas, most(g));
            }
        } else {
            final boolean fluid = partner instanceof Reaction.OfFluid;
            c = new Chamber(2, cells + (fluid ? 2 : 1), 1);
            final int level = up ? cells : 0;
            for (int i = 0; i < cells; i++) {
                final int y = up ? i : i + 1;
                c.fill(0, y, 0, gas, most(g));
                c.put(1, y, 0, Chamber.GLASS);
            }
            c.divide(0, level, Chamber.DIVIDER);
            putPartner(c, r, partner, 1, level);
            if (fluid) {
                // What it makes rises out of the way into the cell over the divider's, and only then can the fluid flow.
                c.put(1, level + 1, 0, Chamber.GLASS);
            }
        }
        // Every other gas the rule takes is named as well.
        final String partners = Stream.concat(Stream.of(partner), r.with().stream().filter(p -> p instanceof Reaction.OfGas && !p.equals(partner)))
                .map(this::name).collect(Collectors.joining(" or "));
        final List<String> beware = beware(r);
        all.reactions().stream().filter(o -> byItself(o) && c.gases.stream().anyMatch(f -> f.gas() == all.gasIndex(o.gas()))).forEach(o -> beware.add("now and then the "
                + names.gas(gas(o.gas())) + " changes by itself first (" + title(o.id()) + "): then build it again"));
        c.sign = new Sign(names.gas(g) + " and " + partners + " (" + title(r.id()) + ")", expect(r, name(partner)), START, beware);
        return c;
    }

    /** A pocket of nine cells, one of which goes off beside the partner: the blast must set off the rest. */
    private Chamber chain(final Reaction r, final Reaction.OfBlock partner) {
        final Chamber c = new Chamber(4, 2, 3);
        for (int x = 0; x < 4; x++) {
            for (int z = 0; z < 3; z++) {
                if (x > 0) {
                    c.fill(x, 0, z, number(gas(r.gas())), FULL);
                } else {
                    c.put(x, 0, z, Chamber.GLASS);
                }
                if (z > 0 || x > 1) {
                    c.put(x, 1, z, Chamber.GLASS);
                }
            }
        }
        putPartner(c, r, partner, 0, 1);
        c.divide(1, 1, Chamber.DIVIDER);
        c.reach = reach(r);
        c.sign = new Sign("Nine cells of " + names.gas(gas(r.gas())) + " and " + name(partner) + " (" + title(r.id()) + ")",
                "each blast sets off the gas it reaches, a few cells a tick; a weak one may stop short", START, beware(r));
        return c;
    }

    /** A rule of a place or a time alone: a column of gas with a cell to move into. The rig cannot make the place. */
    private Chamber alone(final Reaction r) {
        final GasFile g = gas(r.gas());
        final int cells = 2;
        final Chamber c = new Chamber(1, cells + 2, 1);
        final boolean up = g.motion().rising();
        c.divide(0, up ? cells : 1, Chamber.DARK_DIVIDER);
        for (int i = 0; i < cells; i++) {
            c.fill(0, up ? i : i + 2, 0, number(g), FULL);
        }
        c.ofPlace = true;
        if (r.when().contains(Condition.STORM)) {
            c.roof = Chamber.WINDOW;
        }
        final List<String> beware = beware(r);
        // Only gas shut away under the divider is out of the sky and the weather.
        if (!up || r.when().stream().allMatch(w -> w == Condition.ALWAYS || w == Condition.WARM)) {
            beware.add("it may start by itself (/gamerule randomTickSpeed 0 stops that)");
        }
        c.sign = new Sign(names.gas(g) + " by itself (" + title(r.id()) + ")", expect(r, ""), START, beware);
        return c;
    }

    // --- Words ---

    private List<String> beware(final Reaction r) {
        final List<String> out = new ArrayList<>();
        r.when().stream().map(RigPlan::need).filter(n -> !n.isEmpty()).forEach(n -> out.add("needs " + n + ": build it there"));
        if (r.skipUltrawarm()) {
            out.add("never in the Nether");
        }
        if (r.burst() instanceof final Reaction.Explosion e) {
            out.add("it " + (e.breaksBlocks() ? "explodes and breaks blocks" : "flashes, breaking nothing") + (e.fire() ? ", with fire" : "")
                    + ", up to " + reach(r) + " blocks away: test in creative, on cleared ground");
        }
        return out;
    }

    private static String need(final Condition c) {
        return switch (c) {
            case ALWAYS -> "";
            case ULTRAWARM -> "the Nether";
            case DAY -> "daylight (/time set day)";
            case STORM -> "a thunderstorm in the rain (/weather thunder)";
            case WARM -> "a warm biome (desert, savanna, badlands)";
            case SNOWY -> "a snowy biome or cold high ground";
            case SKY -> "open sky (plain glass is open)";
        };
    }

    /** What the chamber should show, as its file says or as its rule does. */
    private String expect(final Reaction r, final String partner) {
        if (r.rig() != null && r.rig().expect() != null) {
            return r.rig().expect();
        }
        final String gas = names.gas(gas(r.gas()));
        final String used = r.consume() == 0 ? "the " + gas + " stays" : r.consume() == Reaction.ALL || r.consume() == FULL ? "the " + gas + " is used up"
                : "the " + gas + " loses " + layers(r.consume()) + " at a time";
        final String other = r.consumeOther() > 0 ? "; the " + partner + " loses " + layers(r.consumeOther()) : "";
        final String what = switch (r.result()) {
            case null -> r.burst() instanceof Reaction.Explosion ? "the " + gas + " goes off" : used;
            case final Reaction.MakeGas m -> "the " + gas + " turns to " + names.gas(gas(m.gas())) + (m.ratio() > 0 ? ", " + m.ratio() + " layers for each" : "")
                    + (gas(m.gas()).settlesInto() == null ? "" : ", which settles into " + names.fluid(gas(m.gas()).settlesInto()));
            case final Reaction.PutBlock b when !b.atPartner() -> "the " + gas + " becomes " + names.block(b.block());
            case final Reaction.PutFluid f when !f.atPartner() -> "the " + gas + " becomes " + names.fluid(f.fluid());
            case final Reaction.PutBlock b -> "the " + partner + (b.block().equals("minecraft:air") ? " goes" : " becomes " + names.block(b.block())) + "; " + used;
            case final Reaction.PutFluid f -> "the " + partner + " becomes " + names.fluid(f.fluid()) + "; " + used;
            case final Reaction.SetState s -> "the " + partner + " turns to " + s.state().entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).sorted()
                    .collect(Collectors.joining(", ")) + "; " + used;
            case final Reaction.Tick t -> "the " + partner + " gets " + t.times() + " random ticks; " + used;
        };
        return what + other;
    }

    private static String layers(final int n) {
        return n == 1 ? "a layer" : n + " layers";
    }

    private String name(final Reaction.Partner p) {
        return switch (p) {
            case final Reaction.OfGas g -> names.gas(gas(g.gas()));
            case final Reaction.OfBlock b -> names.block(b.ref());
            case final Reaction.OfFluid f -> names.fluid(f.ref());
        };
    }

    /** An id's last part in plain words. */
    static String title(final String id) {
        return Stream.of(id.substring(id.indexOf(':') + 1).split("[_/]")).filter(w -> !w.isEmpty())
                .map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1)).collect(Collectors.joining(" "));
    }
}
