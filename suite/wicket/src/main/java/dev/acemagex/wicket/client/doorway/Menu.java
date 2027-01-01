package dev.acemagex.wicket.client.doorway;

import dev.acemagex.wicket.doorway.Bloom;
import dev.acemagex.wicket.doorway.Feel;
import dev.acemagex.wicket.doorway.Gilt;
import dev.acemagex.wicket.doorway.Stand;
import dev.acemagex.wicket.doorway.Wheel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleToIntFunction;
import java.util.function.Predicate;
import java.util.stream.LongStream;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;

/** One orb beside the door and the wheel of worlds or servers that grows out of it: what it holds, and how it looks. */
final class Menu {

    /** Stand-ins, until the castle has its own look. An orb's middle, rim and shine, and the same while it is looked at. */
    private static final int CORE = 0x4A8FB4E8, RIM = 0xD8D6E8FF, SHINE = 0xF0FFFFFF, CORE_GREEN = 0x6A46D860, RIM_GREEN = 0xF08CFF9A;
    static final int GLASS = 0x99E4EEFF, GREEN = 0xF07CF58A, WHITE = 0xFFFFFFFF, PALE = 0xFFC4C8D4, DULL = 0xFF666666, BACK = 0x70101018, VEIL = 0xB8101018;
    /** The plain outline of the one in the centre, and the least and the most that the outline of the one the door leads to shines. */
    private static final int GOLD = 0xF0E6B04A, DIM = 0xB4744E1C, BRIGHT = 0xFFFFEBA6;
    /** So much of that is in the glow about it, right beside it. */
    private static final double GLOWS = 0.55;
    /** The size of one point of the letters, in metres. */
    private static final double NAME = 0.0125, WORDS = 0.0095, ORB_NAME = 0.0135, LABEL = 0.0095;
    /** How far the edge behind a thumbnail stands out. */
    private static final double EDGE = 0.014;
    /** How far the plate behind the words goes beyond them, where they lie over the thumbnails. */
    private static final double VEIL_EDGE = 0.03;

    /** What the menu needs to know of the things on its wheel beside themselves. */
    interface Say {

        /** Whether the door leads there or is about to. */
        boolean chosen(Hung h);

        /** What stands under its name. */
        List<Component> words(Hung h);

        boolean dull(Hung h);

        /** The outline of the one the door leads to. */
        Gilt gilt();

        /** How much of that is seen about this one, 0 to 1. */
        double lit(Hung h);

        /** The own words of plus, minus and the way to the world played last. */
        Component label(Menu m, Stand.Kind k);
    }

    /** Where the orb is, and how the wheel stands: turned to where its reader was as it opened. */
    private final Stand home;
    Stand stand;
    final Component name, none;
    final Bloom bloom = new Bloom();
    private final Say say;
    private final Map<Stand.Kind, Bloom.Hover> hovers = new EnumMap<>(Stand.Kind.class);
    /** Whether the reader is so close that the words stand lower, how far those have come down, and how far up the reader sees. */
    private boolean low;
    private final Bloom.Way down = new Bloom.Way();
    private double half = 35;
    private Vec3 eye;
    private List<Hung> things = List.of();
    /** The one that was played last, or -1 where nobody can say, as with servers. */
    private int last = -1;
    Wheel wheel = new Wheel(0, 0);
    /** How much of the open wheel is left while something else grows out of it in its place, 0 to 1. */
    double left = 1;

    /** @param none what is said where there is no thing yet */
    Menu(final Stand home, final Component name, final Component none, final Say say) {
        this.home = home;
        stand = home;
        eye = home.point(0, 0, 1);
        this.name = name;
        this.none = none;
        this.say = say;
        for (final Stand.Kind k : Stand.Kind.values()) hovers.put(k, new Bloom.Hover());
    }

    Hung at(final long place) {
        final int i = wheel.thing(place);
        return i < 0 || i >= things.size() ? null : things.get(i);
    }

    Hung centred() {
        return at(wheel.place());
    }

    /** The list as it is now. What was in the centre stays there, or its neighbour if it is gone. */
    void things(final List<Hung> now) {
        if (now == things) return;
        final Hung was = centred();
        final int before = Math.max(0, wheel.centred());
        things = now;
        int i = was == null ? Math.max(0, index(say::chosen)) : index(h -> h.is(was.choice()));
        if (i < 0) i = Math.clamp(before, 0, Math.max(0, now.size() - 1));
        wheel.set(now.size(), i);
        last = -1;
        for (int k = 0; k < now.size(); k++) if (now.get(k).played() > (last < 0 ? -1 : now.get(last).played())) last = k;
    }

    private int index(final Predicate<Hung> is) {
        for (int i = 0; i < things.size(); i++) if (is.test(things.get(i))) return i;
        return -1;
    }

    /** The wheel grows, turned to its reader, with the chosen one in the centre, or the first of the list. */
    void open() {
        // one that is still to be seen goes on as it stands
        if (bloom.wheel() == 0) stand = home.facing(eye);
        wheel = new Wheel(things.size(), Math.max(0, index(say::chosen)));
        bloom.open(true);
    }

    void close() {
        wheel.letGo();
        bloom.open(false);
    }

    /** Turns to the world played last, the shorter way round. */
    void toLast() {
        if (last >= 0) wheel.turnTo(wheel.placeOf(last));
    }

    /** Turns to the one the door leads to. False: it isn't on the wheel yet. */
    boolean toChosen() {
        final int i = index(say::chosen);
        if (i >= 0) wheel.turnTo(wheel.placeOf(i));
        return i >= 0;
    }

    private boolean lastThere() {
        return Stand.last(wheel, last) > 0.5;
    }

    /** One that only just grows stays: where it will be, nobody can see yet. */
    void punchedBeside() {
        if (bloom.wheel() > 0.5) close();
    }

    /** How many things came into the centre. */
    int step(final Stand.Kind looked, final double seconds) {
        bloom.step(seconds);
        hovers.forEach((k, h) -> h.step(k == looked, seconds));
        return wheel.step(seconds);
    }

    /** @param sees how far the reader sees up from the middle of their view, in degrees */
    void readFrom(final Vec3 eye, final double sees, final double seconds) {
        this.eye = eye;
        half = sees;
        low = stand.tooClose(eye, sees, low);
        down.step(low, seconds);
    }

    /** Whether the orb or anything of the wheel is what the eye looks at, also while the one becomes the other. */
    boolean before(final Vec3 eye, final Vec3 look) {
        return bloom.isOpen() || bloom.wheel() > 0 ? left > 0 && stand.wheel(eye, look, wheel, lastThere()) != null : home.orb(eye, look) != null;
    }

    Stand.Spot spot(final Vec3 eye, final Vec3 look) {
        // on its way it is neither: a click then would hit what isn't there yet
        if (bloom.isOpen()) return bloom.wheel() * left > 0.5 ? stand.wheel(eye, look, wheel, lastThere()) : null;
        return bloom.orb() > 0.5 ? home.orb(eye, look) : null;
    }

    // ---------------------------------------------------------------- how it looks

    void draw(final Ink ink) {
        if (bloom.orb() > 0) orb(ink, bloom.orb());
        if (bloom.wheel() * left > 0) wheel(ink, bloom.wheel() * left);
    }

    private void orb(final Ink ink, final double there) {
        final Bloom.Hover h = hovers.get(Stand.Kind.ORB);
        final double size = there * h.size(), seen = home.orbSeen(ink.eye);
        ink.ball(home.middle(), Feel.ORB * size, Ink.faint(Ink.between(h.now(), CORE, CORE_GREEN), seen), Ink.faint(Ink.between(h.now(), RIM, RIM_GREEN), seen), Ink.faint(SHINE, seen));
        ink.sheet(home.point(0, Feel.ORB_NAME * size, 0), home.yaw(), 0, size, () -> ink.words(List.of(name.getVisualOrderText()), 0, -ink.high(1, ORB_NAME) / 2, 0, ORB_NAME, Ink.faint(Ink.between(h.now(), WHITE, GREEN), there * seen), 0));
    }

    /** Everything stands about the wheel's middle by {@code there}, so it grows out of it and shrinks back into it. */
    private void wheel(final Ink ink, final double there) {
        LongStream.rangeClosed(Stand.first(wheel), Stand.last(wheel)).boxed().filter(p -> at(p) != null)
                .sorted(Comparator.comparingDouble(p -> -Math.abs(p - wheel.at()))).forEach(p -> thumbnail(ink, at(p), p - wheel.at(), Stand.angle(wheel, p), there));
        arrow(ink, Stand.Kind.DOWN, -1, there);
        arrow(ink, Stand.Kind.UP, 1, there);
        button(ink, Stand.Kind.MINUS, stand.away(), -1, there, 1);
        button(ink, Stand.Kind.PLUS, stand.away(), 1, there, 1);
        button(ink, Stand.Kind.LAST, -stand.away(), 0, there, Stand.last(wheel, last));
        if (things.isEmpty()) words(ink, List.of(none), 0, there);
        for (long p = wheel.place() - 1; p <= wheel.place() + 1; p++) {
            final Hung h = at(p);
            if (h == null || Stand.words(p - wheel.at()) == 0) continue;
            final List<Component> l = new ArrayList<>();
            l.add(h.name());
            l.addAll(say.words(h));
            words(ink, l, p - wheel.at(), there);
        }
    }

    private void thumbnail(final Ink ink, final Hung h, final double places, final double angle, final double there) {
        final double seen = Stand.seen(angle) * Math.min(1, 2 * there), half = Feel.SIDE / 2;
        ink.sheet(stand.point(0, Stand.up(angle) * there, Stand.out(angle) * there), stand.yaw(), angle, Stand.size(angle) * there, () -> {
            final double edge = half + EDGE;
            ink.plate(-edge, -edge, edge, edge, -0.004, Ink.faint(BACK, seen));
            outline(ink, half, Stand.words(places), say.lit(h), seen);
            ink.image(h.picture.at(), -half, -half, half, half, 0, Ink.faint(say.dull(h) ? DULL : WHITE, seen));
        });
    }

    /** @param centred how close it is to the centre, and {@code lit} how much the door leads to it, both 0 to 1 */
    private void outline(final Ink ink, final double half, final double centred, final double lit, final double seen) {
        final double there = Math.max(centred, lit) * seen, to = half + Feel.GOLD + (Feel.GOLD_LIT - Feel.GOLD) * lit;
        if (there == 0) return;
        final Gilt g = say.gilt();
        final DoubleToIntFunction gold = round -> Ink.faint(Ink.between(lit, GOLD, Ink.between(g.bright(round), DIM, BRIGHT)), there);
        ink.band(half, to, -0.002, gold, gold);
        if (lit > 0) ink.band(to, to + Feel.GOLD_GLOW, -0.002, round -> Ink.faint(GOLD, lit * seen * GLOWS * g.bright(round)), round -> Ink.faint(GOLD, 0));
    }

    private void arrow(final Ink ink, final Stand.Kind k, final int up, final double there) {
        final Bloom.Hover h = hovers.get(k);
        ink.sheet(stand.point(0, up * Feel.ARROW_UP * there, Feel.ARROW_OUT * there), stand.yaw(), 0, h.size() * there, () -> ink.arrow(Feel.ARROW, up, 0, Ink.faint(Ink.between(h.now(), GLASS, GREEN), there)));
    }

    /** @param side 1: right of the wheel, -1: left of it */
    private void button(final Ink ink, final Stand.Kind k, final int side, final int up, final double there, final double seen) {
        if (seen == 0) return;
        final Bloom.Hover h = hovers.get(k);
        final double arm = Feel.BUTTON * 0.72, thick = Feel.BUTTON * 0.2;
        ink.sheet(stand.point(side * Feel.BUTTON_ASIDE * there, up * Feel.BUTTON_UP * there, Feel.BUTTON_OUT * there), stand.yaw(), 0, h.size() * there, () -> {
            final int colour = Ink.faint(Ink.between(h.now(), GLASS, GREEN), there * seen);
            if (k == Stand.Kind.LAST) clock(ink, arm, thick * 0.6, colour);
            else ink.plate(-arm, -thick, arm, thick, 0, colour);
            if (k == Stand.Kind.PLUS) {
                // in two pieces: where the bars crossed it would be twice as dense
                ink.plate(-thick, -arm, thick, -thick, 0, colour);
                ink.plate(-thick, thick, thick, arm, 0, colour);
            }
            ink.words(List.of(say.label(this, k).getVisualOrderText()), side * Feel.BUTTON * 1.3, -ink.high(1, LABEL) / 2, 0, LABEL, Ink.faint(WHITE, h.now() * there * seen), side);
        });
    }

    /** A frame with two hands, in pieces that don't lie over each other. */
    private static void clock(final Ink ink, final double arm, final double thick, final int colour) {
        final double in = arm - 2 * thick;
        ink.plate(-arm, -arm, arm, -in, 0, colour);
        ink.plate(-arm, in, arm, arm, 0, colour);
        ink.plate(-arm, -in, -in, in, 0, colour);
        ink.plate(in, -in, arm, in, 0, colour);
        ink.plate(-thick, -in * 0.75, thick, thick, 0, colour);
        ink.plate(thick, -thick, in * 0.65, thick, 0, colour);
    }

    /** The name and what is said of it, for the one that is so many places from the centre. They go up and down with it. */
    private void words(final Ink ink, final List<Component> words, final double places, final double there) {
        final double seen = Stand.words(places);
        final List<FormattedCharSequence> name = ink.cut(words.getFirst(), (int) (Feel.WORDS_WIDE / NAME), 1), rest = new ArrayList<>();
        for (final Component c : words.subList(1, words.size())) rest.addAll(ink.cut(c, (int) (Feel.WORDS_WIDE / WORDS), 2));
        final double under = ink.high(rest.size(), WORDS), over = under + ink.high(1, NAME), lying = down.now();
        final Stand.Lines at = stand.lines(ink.eye, half, over, lying);
        ink.sheet(stand.point(0, (at.up() - places * Feel.WORDS_GO * at.size()) * there, at.out() * there), stand.yaw(), 0, (0.8 + 0.2 * seen) * at.size() * there, () -> {
            final double wide = Math.max(ink.wide(name, NAME), ink.wide(rest, WORDS)) / 2 + VEIL_EDGE;
            ink.plate(-wide, -over - VEIL_EDGE, wide, VEIL_EDGE / 2, -0.004, Ink.faint(VEIL, seen * there * lying));
            ink.words(name, 0, -over, 0, NAME, Ink.faint(WHITE, seen * there), 0);
            ink.words(rest, 0, -under, 0, WORDS, Ink.faint(PALE, seen * there), 0);
        });
    }

    static Component red(final Component c) {
        return c.copy().withStyle(ChatFormatting.RED);
    }

    static Component gold(final Component c) {
        return c.copy().withStyle(ChatFormatting.GOLD);
    }

    /** For a trial: how it stands, in one line. */
    @Override
    public String toString() {
        return things.size() + " things, " + (bloom.isOpen() ? "open" : "shut") + ", orb " + bloom.orb() + ", wheel " + bloom.wheel() + ", at " + wheel.at() + " with " + wheel.speed();
    }
}
