package dev.acemagex.cantrip.workshop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.engine.Bonus;
import dev.acemagex.cantrip.engine.ResolvedSpell.Design;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.staff.MadeParts;
import dev.acemagex.cantrip.station.Codex;
import dev.acemagex.cantrip.station.StationView;
import dev.acemagex.cantrip.station.StationView.Would;
import dev.acemagex.cantrip.workshop.StandWords.Against;
import dev.acemagex.cantrip.workshop.StandWords.Held;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the staff stand says of each part: never more than Helve shows, each state with a mark, and differences where there are any. */
class StandWordsTest {

    /** Its records' codecs are made from its own, so it is loaded first, as the game does when it registers the message. */
    @SuppressWarnings("unused")
    private static final Object FIRST = StationView.TYPE;
    private static final ResourceLocation DAMAGE = StatDef.DAMAGE;
    private static final ResourceLocation RANGE = ResourceLocation.fromNamespaceAndPath("cantrip", "range");
    private static final StationView.Face NONE = new StationView.Face(Optional.empty(), Optional.empty(), Design.NO_GLYPH, List.of(), List.of(), Map.of());

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("t", path);
    }

    private static StationView.Face face(final String spell, final String glyph, final Design design, final Map<ResourceLocation, BigDecimal> stats) {
        return new StationView.Face(Optional.of(spell).filter(s -> !s.isEmpty()).map(StandWordsTest::id), Optional.of(glyph).filter(s -> !s.isEmpty()).map(StandWordsTest::id), design, List.of(), List.of(), stats);
    }

    private static StationView.Staff staff(final StationView.Face... faces) {
        final List<StationView.Face> all = new ArrayList<>(List.of(faces));
        while (all.size() < 4) all.add(NONE);
        return new StationView.Staff(false, Optional.empty(), Optional.empty(), Optional.empty(), all, List.of());
    }

    private static Map<ResourceLocation, BigDecimal> stats(final String damage, final String range) {
        return Map.of(DAMAGE, new BigDecimal(damage), RANGE, new BigDecimal(range));
    }

    /** The lines as their keys, without the mod's name, and what fills them. */
    private static List<String> say(final List<Component> lines) {
        assertTrue(lines.size() <= 3 && !lines.isEmpty(), "Helve shows one to three lines, not " + lines.size());
        return lines.stream().map(StandWordsTest::say).toList();
    }

    private static String say(final Component c) {
        final StringBuilder b = new StringBuilder();
        if (c.getContents() instanceof TranslatableContents t) {
            b.append(t.getKey().replaceFirst("^cantrip[.](workshop[.]|station[.])?", ""));
            if (t.getArgs().length > 0) b.append('(').append(Arrays.stream(t.getArgs()).map(a -> a instanceof Component x ? say(x) : String.valueOf(a)).collect(Collectors.joining("|"))).append(')');
        } else if (c.getContents() instanceof PlainTextContents p) {
            b.append(p.text());
        }
        c.getSiblings().forEach(s -> b.append(say(s)));
        return b.toString();
    }

    private static final String D = "stat.cantrip.damage";
    private static final String R = "stat.cantrip.range";

    @Test
    void aFaceSaysHowItsGlyphStandsAndItsNumbers() {
        final StationView.Staff s = staff(face("s1", "l1", Design.DESIGNED, stats("7", "12")), face("s2", "l2", Design.NOTHING_DESIGNED, stats("3", "0.50")), face("s3", "", Design.NO_GLYPH, stats("0.0", "8")));
        assertEquals(List.of("face(1|pair(spell.t.s1|glyph.t.l1))", "✔ works(glyph.t.l1)", "number(" + D + "|7), number(" + R + "|12)"), say(StandWords.face(0, s, false, Optional.empty(), List.of())));
        assertEquals(List.of("face(2|pair(spell.t.s2|glyph.t.l2))", "○ sleeps(glyph.t.l2)", "number(" + D + "|3), number(" + R + "|0.5)"), say(StandWords.face(1, s, false, Optional.empty(), List.of())));
        assertEquals(List.of("face(3|spell.t.s3)", "– plain", "number(" + D + "|0), number(" + R + "|8)"), say(StandWords.face(2, s, false, Optional.empty(), List.of())));
        assertEquals(List.of("face(4|staff.no_gem)", "no_glyph"), say(StandWords.face(3, s, false, Optional.empty(), List.of())));
    }

    @Test
    void aFaceWithoutAGemSaysWhatItsGlyphWorksWith() {
        final StationView.Staff s = staff(face("", "l1", Design.NO_GLYPH, Map.of()));
        final List<Codex.GlyphLine> works = List.of(new Codex.GlyphLine(id("j1"), List.of(Optional.of(id("s1")), Optional.empty()), 5), new Codex.GlyphLine(id("j2"), List.of(Optional.empty()), 3),
                new Codex.GlyphLine(id("j3"), List.of(Optional.empty()), 3), new Codex.GlyphLine(id("j4"), List.of(Optional.empty()), 3), new Codex.GlyphLine(id("j5"), List.of(Optional.empty()), 3));
        assertEquals(List.of("face(1|pair(staff.no_gem|glyph.t.l1))", "○ waits(glyph.t.l1)", "works_with(of(gem.t.j1|2|5), of(gem.t.j2|1|3), of(gem.t.j3|1|3), more(2))"),
                say(StandWords.face(0, s, false, Optional.empty(), works)));
    }

    @Test
    void anotherStaffAddsTheDifferencesAndSaysWhichItIs() {
        final StationView.Staff here = staff(face("s1", "l1", Design.DESIGNED, stats("7", "12")));
        final StationView.Staff other = staff(face("s2", "l3", Design.NOTHING_DESIGNED, stats("7", "14.5")));
        assertEquals(List.of("face(1|pair(spell.t.s1|glyph.t.l1))", "✔ works(glyph.t.l1)", "than_stand(number(" + R + "|12) (-2.5), number(" + D + "|7))"),
                say(StandWords.face(0, here, false, Optional.of(new Against(other, false)), List.of())), "what differs comes first");
        assertEquals(List.of("face(1|✔ pair(spell.t.s1|glyph.t.l1))", "in_hand(○ pair(spell.t.s2|glyph.t.l3))", "than_hand(number(" + R + "|12) (-2.5), number(" + D + "|7))"),
                say(StandWords.face(0, here, false, Optional.of(new Against(other, true)), List.of())));
        assertEquals("number(" + D + "|7), number(" + R + "|12)", say(StandWords.face(0, here, false, Optional.of(new Against(here, false)), List.of())).getLast(), "alike: nothing to say of the other");
        assertEquals("number(" + D + "|7), number(" + R + "|12)", say(StandWords.face(0, here, false, Optional.of(new Against(staff(), false)), List.of())).getLast(), "an empty face has no numbers to differ from");
    }

    @Test
    void onlySoManyNumbersInOneLine() {
        final Map<ResourceLocation, BigDecimal> many = StatDef.all().keySet().stream().limit(9).collect(Collectors.toMap(s -> s, s -> BigDecimal.TEN));
        final ResourceLocation last = many.keySet().stream().max(dev.acemagex.cantrip.station.Words.STATS).orElseThrow();
        final Map<ResourceLocation, BigDecimal> other = new java.util.HashMap<>(many);
        other.put(last, BigDecimal.ONE);
        final String line = say(StandWords.numbers(many, other, StandWords.THAN_NOW));
        assertEquals(StandWords.MOST_STATS, line.split("number[(]", -1).length - 1, line);
        assertTrue(line.startsWith("than_now(number(stat.cantrip." + last.getPath() + "|10) (+9)"), "the one that differs is told though it is the last: " + line);
    }

    @Test
    void aGemInTheHandSaysWhatWouldBe() {
        final StationView.Staff here = staff(face("s1", "l1", Design.DESIGNED, stats("7", "12")), face("", "l2", Design.NO_GLYPH, Map.of()), face("s3", "", Design.NO_GLYPH, stats("4", "4")));
        final StationView.Considered s2 = new StationView.Considered(id("s2"), List.of(new StationView.If(Would.SLEEPS, stats("9", "12")), new StationView.If(Would.WORKS, stats("9", "12")),
                new StationView.If(Would.PLAIN, stats("9", "12")), new StationView.If(Would.PLAIN, stats("9", "12"))));
        assertEquals(List.of("face(1|instead(pair(spell.t.s2|glyph.t.l1)|spell.t.s1))", "○ sleeps(glyph.t.l1)", "than_now(number(" + D + "|9) (+2), number(" + R + "|12))"), say(StandWords.tried(0, here, false, s2, Optional.empty())));
        assertEquals(List.of("face(2|pair(spell.t.s2|glyph.t.l2))", "✔ works(glyph.t.l2)", "number(" + D + "|9), number(" + R + "|12)"), say(StandWords.tried(1, here, false, s2, Optional.empty())));
        assertEquals("than_stand(number(" + D + "|9) (+2), number(" + R + "|12))", say(StandWords.tried(0, here, false, s2, Optional.of(new Against(here, false)))).getLast());

        final StationView.Considered s3 = new StationView.Considered(id("s3"), List.of(new StationView.If(Would.ELSEWHERE, Map.of()), new StationView.If(Would.ELSEWHERE, Map.of()),
                new StationView.If(Would.PLAIN, stats("4", "4")), new StationView.If(Would.ELSEWHERE, Map.of())));
        assertEquals(List.of("face(1|instead(pair(spell.t.s3|glyph.t.l1)|spell.t.s1))", "✖ elsewhere(spell.t.s3|3)"), say(StandWords.tried(0, here, false, s3, Optional.empty())));
        assertTrue(StandWords.refusal(0, here, false, id("s3")).isPresent());
        assertTrue(StandWords.refusal(2, here, false, id("s3")).isEmpty(), "a gem over one of its own kind is no second");
        assertTrue(StandWords.refusal(1, here, true, id("s2")).isPresent(), "a gem nobody knows stays");
        assertEquals(List.of("face(2|pair(staff.strange_gem|glyph.t.l2))", "strange"), say(StandWords.tried(1, here, true, s2, Optional.empty())));
        assertEquals(List.of("face(2|pair(staff.strange_gem|glyph.t.l2))", "strange"), say(StandWords.face(1, here, true, Optional.empty(), List.of())));
    }

    /** To a reader who has found every cut. */
    private static final Predicate<ResourceLocation> FOUND = s -> false;

    private static List<Component> shaft(final StationView.Staff s, final Optional<MadeParts.Part> made, final Held held) {
        return StandWords.shaft(Component.literal("Staff"), s, made, FOUND, held);
    }

    @Test
    void whatAWoodResistsIsSomethingItGives() {
        final StationView.Staff s = new StationView.Staff(true, Optional.of(id("f1")), Optional.of(id("w1")), Optional.empty(), List.of(NONE, NONE, NONE, NONE), List.of());
        final Optional<MadeParts.Part> made = Optional.of(new MadeParts.Part(Optional.empty(), List.of(), new TreeMap<>(Map.of(id("fire"), 20, id("ice"), -10))));
        assertEquals("staff.wood(wood.t.w1); page.resists(tag.t.fire 20%); page.weak(tag.t.ice 10%)", say(shaft(s, made, Held.GEM)).getLast());
        assertEquals("staff.wood(wood.t.w1); no_wood", say(shaft(s, Optional.empty(), Held.GEM)).getLast());
        assertEquals(List.of("staff.frame(frame.t.f1)", "page.resists(tag.t.fire 20%)", "page.weak(tag.t.ice 10%)"), say(StandWords.head(s, made, FOUND)));
    }

    @Test
    void aBonusForACutThatIsNotFoundDoesNotNameIt() {
        final StationView.Reached one = new StationView.Reached(false, Bonus.Scope.SPELL, Optional.of(id("s1")), DAMAGE, 0, 3, false, 1);
        final StationView.Staff s = new StationView.Staff(true, Optional.of(id("f1")), Optional.empty(), Optional.empty(), List.of(NONE, NONE, NONE, NONE), List.of(one));
        assertTrue(say(StandWords.head(s, Optional.empty(), FOUND)).get(1).contains("spell.t.s1"));
        final String said = say(StandWords.head(s, Optional.empty(), id("s1")::equals)).get(1);
        assertTrue(said.contains("not_found") && !said.contains("s1"), said);
    }

    @Test
    void theStaffAsAWhole() {
        final StationView.Reached reaches = new StationView.Reached(true, Bonus.Scope.GLOBAL, Optional.empty(), DAMAGE, 0.1, 0, false, 3);
        final StationView.Reached none = new StationView.Reached(true, Bonus.Scope.GLOBAL, Optional.empty(), RANGE, 0.1, 0, false, 0);
        final StationView.Reached frame = new StationView.Reached(false, Bonus.Scope.GLOBAL, Optional.empty(), RANGE, 0, 2, false, 4);
        final StationView.Staff s = new StationView.Staff(true, Optional.of(id("f1")), Optional.of(id("w1")), Optional.of(id("n1")), List.of(NONE, NONE, NONE, NONE), List.of(reaches, none, frame));
        final List<String> shaft = say(shaft(s, Optional.empty(), Held.NOTHING));
        assertEquals("yours(Staff)", shaft.get(0));
        assertTrue(shaft.get(1).startsWith("staff.wood(wood.t.w1); reach_line(") && shaft.get(1).contains("|3|4); ! reach_line(") && shaft.get(1).endsWith("|0|4)"), shaft.get(1));
        assertEquals("take", shaft.get(2));
        assertEquals("trade", say(shaft(s, Optional.empty(), Held.STAFF)).get(2));
        assertEquals(2, shaft(s, Optional.empty(), Held.GEM).size(), "a gem does nothing at the shaft, so nothing is offered");

        assertEquals("staff.frame(frame.t.f1)", say(StandWords.head(s, Optional.empty(), FOUND)).getFirst());
        assertTrue(say(StandWords.head(s, Optional.empty(), FOUND)).get(1).startsWith("reach_line("));
        assertEquals(List.of("Staff", "no_wood", "take"), say(shaft(staff(), Optional.empty(), Held.NOTHING)));
        assertEquals(List.of("no_frame"), say(StandWords.head(staff(), Optional.empty(), FOUND)));
        assertEquals(List.of("no_enchantment"), say(StandWords.grip(staff(), Optional.empty())));
        final List<String> grip = say(StandWords.grip(s, Optional.of(new MadeParts.Enchantment(100, List.of(id("burning")), List.of()))));
        assertEquals("staff.enchantment(enchantment.t.n1)", grip.getFirst());
        assertTrue(grip.get(1).startsWith("page.on_break ") && grip.get(2).startsWith("page.once_in("), grip.toString());
        assertTrue(grip.get(1).contains("enchantment_words.t.n1(words.leaves(status.t.burning))"), "a client that has the pack's own line can't find it: " + grip);
        assertEquals(1, StandWords.grip(s, Optional.empty()).size(), "an enchantment whose file is gone is only named");
    }

    @Test
    void anEmptyStandAndAStaffOfALaterVersion() {
        assertEquals(List.of("Stand", "no_staff"), say(StandWords.empty(Component.literal("Stand"), Held.NOTHING)));
        assertEquals(List.of("Stand", "set_down"), say(StandWords.empty(Component.literal("Stand"), Held.STAFF)));
        assertEquals(List.of("Staff", "staff.newer", "take"), say(StandWords.newer(Component.literal("Staff"), Held.NOTHING)));
        assertFalse(say(StandWords.newer(Component.literal("Staff"), Held.OTHER)).contains("take"));
    }
}
