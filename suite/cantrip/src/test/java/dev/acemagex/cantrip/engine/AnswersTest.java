package dev.acemagex.cantrip.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.heddle.api.Condition;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Which of a Species' behaviours answers, and when it may again. */
class AnswersTest {

    private static final ResourceLocation FIRE = ResourceLocation.parse("cantrip:fire");
    private static final ResourceLocation ICE = ResourceLocation.parse("cantrip:ice");
    private static final UUID WHO = new UUID(1, 1);

    private Answers answers;
    private final RandomSource random = RandomSource.create(7);
    private final List<String> asked = new ArrayList<>();

    @BeforeEach
    void fresh() {
        answers = new Answers();
        asked.clear();
    }

    private static Defs.Behaviour behaviour(final String name, final int chance, final int cooldown, final List<ResourceLocation> elements, final Optional<Condition> when) {
        return new Defs.Behaviour(ResourceLocation.parse("test:" + name), TestEnv.BEHAVIOURS.get(ResourceLocation.parse("other:hops")), name, chance, cooldown, elements, when, false, Optional.empty());
    }

    private static Defs.Behaviour plain(final String name) {
        return behaviour(name, 100, 0, List.of(), Optional.empty());
    }

    /** Who answered, or "nobody"; those named here find no way to. */
    private String ask(final UUID who, final long now, final List<Defs.Behaviour> all, final Set<ResourceLocation> of, final Predicate<Condition> holds, final String... cannot) {
        return answers.ask(who, all, of, now, random, holds, b -> {
            asked.add(b.id().getPath());
            return !List.of(cannot).contains(b.id().getPath());
        }).map(b -> b.id().getPath()).orElse("nobody");
    }

    private String ask(final long now, final List<Defs.Behaviour> all, final String... cannot) {
        return ask(WHO, now, all, Set.of(FIRE), c -> true, cannot);
    }

    @Test
    void theFirstThatCanIsTheAnswerAndNoOtherIsAsked() {
        assertEquals("a", ask(0, List.of(plain("a"), plain("b"))));
        assertEquals(List.of("a"), asked);
        assertEquals("b", ask(0, List.of(plain("a"), plain("b")), "a"));
        assertEquals("nobody", ask(0, List.of(plain("a"), plain("b")), "a", "b"));
        assertEquals("nobody", ask(0, List.of()));
    }

    @Test
    void oneThatAnsweredRestsAndOneThatCouldNotDoesNot() {
        final List<Defs.Behaviour> all = List.of(behaviour("a", 100, 20, List.of(), Optional.empty()));
        assertEquals("nobody", ask(100, all, "a"));
        assertEquals("a", ask(100, all), "it had found no way to, so it does not rest");
        assertEquals("nobody", ask(119, all));
        assertEquals("a", ask(new UUID(2, 2), 119, all, Set.of(FIRE), c -> true), "each creature rests by itself");
        assertEquals("a", ask(120, all));
        answers.gone(WHO);
        assertEquals("a", ask(121, all), "forgotten with its creature");
        answers.clear();
        assertEquals("a", ask(122, all), "and with a reload");
    }

    @Test
    void twoOfOneIdRestApart() {
        final List<Defs.Behaviour> all = List.of(behaviour("a", 100, 20, List.of(FIRE), Optional.empty()), behaviour("a", 100, 20, List.of(ICE), Optional.empty()));
        assertEquals("a", ask(WHO, 0, all, Set.of(FIRE), c -> true));
        assertEquals("a", ask(WHO, 0, all, Set.of(ICE), c -> true));
        assertEquals("nobody", ask(WHO, 0, all, Set.of(FIRE, ICE), c -> true));
    }

    @Test
    void itsElementsAndItsConditionAreAskedFirst() {
        final List<Defs.Behaviour> fire = List.of(behaviour("a", 100, 0, List.of(FIRE), Optional.empty()));
        assertEquals("a", ask(WHO, 0, fire, Set.of(ICE, FIRE), c -> true), "one of them is enough");
        assertEquals("nobody", ask(WHO, 0, fire, Set.of(ICE), c -> true));
        assertEquals("nobody", ask(WHO, 0, fire, Set.of(), c -> true), "a spell of no element");
        final List<Defs.Behaviour> when = List.of(behaviour("a", 100, 0, List.of(), Optional.of(TestEnv.RULES.condition(TestEnv.json("{'type':'test:anything'}")).getOrThrow())));
        asked.clear();
        assertEquals("nobody", ask(WHO, 0, when, Set.of(), c -> false));
        assertEquals(List.of(), asked, "the behaviour is not asked at all");
        assertEquals("a", ask(WHO, 0, when, Set.of(), c -> true));
    }

    @Test
    void theBlowsOfOneTickAreOne() {
        final UUID other = new UUID(3, 3);
        assertEquals(new Answers.Blow(Set.of(FIRE, ICE), WHO, 7.5, false), new Answers.Blow(Set.of(FIRE), WHO, 5, true).and(new Answers.Blow(Set.of(ICE), other, 2.5, false)));
        assertEquals(new Answers.Blow(Set.of(FIRE), WHO, 2, true), new Answers.Blow(Set.of(FIRE), WHO, 1, true).and(new Answers.Blow(Set.of(FIRE), WHO, 1, true)), "a pulse only where all are");
    }

    @Test
    void itsChanceIsRolledEachTime() {
        final List<Defs.Behaviour> all = List.of(behaviour("a", 30, 0, List.of(), Optional.empty()));
        int n = 0;
        for (int i = 0; i < 2000; i++) if (ask(i, all).equals("a")) n++;
        assertEquals(600, n, 80, "of 2000 at 30 in 100");
    }
}
