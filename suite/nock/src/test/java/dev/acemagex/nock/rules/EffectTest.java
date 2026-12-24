package dev.acemagex.nock.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** What a part's figure is said to do. */
class EffectTest {

    @Test
    void theGamesOwnFigureIsPlain() {
        assertEquals(List.of(new Effect("nock.part.hits_plain", 0, true)), Effect.head(2));
        assertEquals(List.of(new Effect("nock.part.strays_plain", 0, true)), Effect.feathers(1));
        assertEquals(new Effect("nock.part.flies_plain", 0, true), Effect.wood(1, 0.5).getFirst());
        // what rounds to nothing is nothing
        assertEquals("nock.part.strays_plain", Effect.feathers(1.004).getFirst().key());
    }

    @Test
    void moreAndLess() {
        assertEquals(List.of(new Effect("nock.part.hits_harder", 25, false)), Effect.head(2.5));
        assertEquals(List.of(new Effect("nock.part.hits_weaker", 50, false)), Effect.head(1));
        assertEquals(List.of(new Effect("nock.part.strays_less", 50, false)), Effect.feathers(0.5));
        assertEquals(List.of(new Effect("nock.part.strays_more", 50, false)), Effect.feathers(1.5));
        assertEquals("nock.part.flies_faster", Effect.wood(1.1, 1).getFirst().key());
        assertEquals("nock.part.flies_slower", Effect.wood(0.9, 1).getFirst().key());
    }

    /** The game's arrow never breaks, so any wood that does tells how often. */
    @Test
    void howOftenAWoodSurvives() {
        assertEquals(new Effect("nock.part.survives", 75, false), Effect.wood(1.1, 0.75).get(1));
        assertEquals(new Effect("nock.part.survives", 0, false), Effect.wood(1, 0).get(1));
        assertEquals(new Effect("nock.part.survives", 100, true), Effect.wood(1, 1).get(1));
        assertEquals(new Effect("nock.part.survives", 99, false), Effect.wood(1, 0.998).get(1));
    }
}
