package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.Expr;
import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.json.Json;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The condition language, and the printing of numbers as the trial's JavaScript printed them. */
class ExprTest {
    static final Map<String, Expr.Kind> NAMES = Map.of(
            "gap", new Expr.Kind("number", null, null, new double[] {0, 128}, 999.0, "blocks"),
            "time_here", new Expr.Kind("number", null, null, new double[] {0, 1e9}, null, "ticks"),
            "near", Expr.Kind.number(null),
            "going", new Expr.Kind("one_of", java.util.List.of("idle", "no_way"), null, null, null, null),
            "prey", Expr.Kind.of("creature"),
            "calm", Expr.Kind.of("yesno"));

    static String wrong(final String text) {
        return assertThrows(Expr.Wrong.class, () -> Expr.type(Expr.parse(text), NAMES, n -> "there is no \"" + n + "\"")).getMessage();
    }

    @Test
    void numbersAreWrittenAsJavaScriptWritesThem() {
        assertEquals("5", Json.number(5.0));
        assertEquals("0", Json.number(-0.0));
        assertEquals("4.6", Json.number(4.6));
        assertEquals("0.005", Json.number(0.005));
        assertEquals("0.0005", Json.number(0.0005));
        assertEquals("1e-7", Json.number(1e-7));
        assertEquals("10000000", Json.number(1e7));
        assertEquals("-2.5", Json.number(-2.5));
        assertEquals("2.25", Json.number(45 / 20.0));
        assertEquals("1e+21", Json.number(1e21));
        assertEquals(4.6, Mind.round(4.6 * 1.0000000001));
        assertEquals(5.0, Mind.round(4.998));
        assertEquals(-2.0, Mind.round(-2.005)); // half up, as JavaScript's Math.round
    }

    @Test
    void aWordKeepsItsCommasForSpacesOfEveryKind() {
        assertEquals("812,71,-340", Mind.round(" 812 71\t-340 "));
        assertEquals("a,b", Mind.round("a" + (char) 0xA0 + "b" + (char) 0xFEFF));
    }

    @Test
    void theTypesAndTheirWords() {
        assertTrue(wrong("gap < 3 && calm").contains("cannot read \"&\" at character 9: write \"and\""));
        assertEquals("has() asks after a creature, a place or a crossing, and gap is a number", wrong("has(gap)"));
        assertEquals("going is never 'stuck': it is one of idle, no_way", wrong("going == 'stuck'"));
        assertEquals("not wants a yesno, and prey is a creature: ask has(prey)", wrong("not prey"));
        assertEquals("two comparisons in a row: join them with \"and\"", wrong("1 < gap < 3"));
        assertEquals("there is no foo(): there are has(), min(), max(), random()", wrong("foo(1)"));
        assertEquals("cannot compare gap (number) with 'x' (word)", wrong("gap == 'x'"));
        assertEquals("time_here and gap are not of one kind: time_here is in ticks, gap in blocks", wrong("time_here > gap"));
        assertEquals("time_here + 1 and gap are not of one kind: time_here + 1 is in ticks, gap in blocks", wrong("time_here + 1 < gap"));
        assertEquals("the two of min() are not of one kind: gap is in blocks, time_here in ticks", wrong("min(gap, time_here) > 1"));
        // a number with no unit fits anything; * and / give none
        Expr.type(Expr.parse("gap < near and time_here > near and gap * 2 > time_here / 20"), NAMES, n -> n);
    }

    @Test
    void bracketsWhereTheTextNeedsThem() {
        assertEquals("(gap + 1) * 2 < 3", Expr.show(Expr.parse("(gap + 1) * 2 < 3")));
        assertEquals("gap - (near - 1) > 0", Expr.show(Expr.parse("gap - (near - 1) > 0")));
        assertEquals("calm and (gap < 1 or near > 2)", Expr.show(Expr.parse("calm and (gap < 1 or near > 2)")));
        assertEquals("not (gap < 5)", Expr.show(Expr.parse("not (gap < 5)")));
        assertEquals("not has(prey)", Expr.show(Expr.parse("not has(prey)")));
    }

    @Test
    void valuesAsJavaScriptReadsThem() {
        final Map<String, Object> v = Map.of("gap", 4.0, "near", 0.0, "calm", false, "going", "idle");
        final Expr.Get get = v::get;
        assertEquals(Boolean.TRUE, Expr.run(Expr.parse("gap / near == 0"), get)); // a division by 0 is 0
        assertEquals(Boolean.FALSE, Expr.run(Expr.parse("has(prey)"), get));
        assertEquals(Boolean.TRUE, Expr.run(Expr.parse("going == 'idle' and not calm"), get));
        assertEquals("gap (4) < 5 and calm (no)", Expr.show(Expr.parse("gap < 5 and calm"), get));
    }

    @Test
    void aNoBreakSpaceReadsAsASpace() {
        assertEquals("gap < 5", Expr.show(Expr.parse("gap" + (char) 0xA0 + "< 5")));
    }
}
