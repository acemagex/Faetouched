package dev.acemagex.heddle.parts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** What is in a thing, and in that, and that the reading always ends (0.24.0). The things here are words. */
class PartWalkTest {

    private final Map<String, List<PartWalk.Part<String>>> inside = new HashMap<>();
    private final List<String> refused = new ArrayList<>();
    private final PartWalk<String> walk = new PartWalk<>(3, 8, t -> inside.getOrDefault(t, List.of()), String::equals, (holder, why) -> refused.add(holder + ": " + why));

    /** Parts written {@code name=thing}. */
    private void put(final String holder, final String... parts) {
        final List<PartWalk.Part<String>> out = new ArrayList<>();
        for (final String p : parts) out.add(new PartWalk.Part<>(p.split("=")[0], p.split("=")[1]));
        inside.put(holder, out);
    }

    private static List<String> said(final List<PartWalk.Part<String>> parts) {
        return parts.stream().map(p -> p.name() + "=" + p.thing()).toList();
    }

    private void axe() {
        put("axe", "head=iron head", "haft=ash haft", "binding=cord");
        put("iron head", "edge=steel bit", "body=iron");
        put("steel bit", "ore=magnetite");
    }

    @Test
    void theDirectPartsComeInTheirOwnersOrder() {
        axe();
        assertEquals(List.of("head=iron head", "haft=ash haft", "binding=cord"), said(walk.direct("axe")));
        assertEquals(List.of(), walk.direct("cord"));
        assertEquals(List.of(), refused);
    }

    @Test
    void everythingComesWithItsPathAndAHolderBeforeWhatIsInIt() {
        axe();
        assertEquals(List.of("head=iron head", "head/edge=steel bit", "head/edge/ore=magnetite", "head/body=iron", "haft=ash haft", "binding=cord"), said(walk.all("axe")));
        assertEquals(List.of(), refused);
    }

    @Test
    void aPartIsFoundByItsPath() {
        axe();
        assertEquals(Optional.of("ash haft"), walk.find("axe", "haft"));
        assertEquals(Optional.of("magnetite"), walk.find("axe", "head/edge/ore"));
        for (final String none : List.of("edge", "head/haft", "haft/edge", "", "/head", "head/", "head//edge")) assertEquals(Optional.empty(), walk.find("axe", none), none);
    }

    @Test
    void whatWouldBeInItselfIsLeftOut() {
        put("box", "a=box", "b=lid");
        assertEquals(List.of("b=lid"), said(walk.direct("box")));
        assertEquals(List.of("b=lid"), said(walk.all("box")));
        assertEquals(Optional.empty(), walk.find("box", "a"));
        refused.clear();
        put("lid", "c=box", "d=nail");
        assertEquals(List.of("b=lid", "b/d=nail"), said(walk.all("box")));
        assertEquals(List.of("box: it would be in itself, as a", "lid: it would be in itself, as c"), refused);
        assertEquals(Optional.empty(), walk.find("box", "b/c"));
    }

    @Test
    void twoOfTheSameSideBySideAreNoCircle() {
        put("chest", "left=strap", "right=strap");
        put("strap", "buckle=iron");
        assertEquals(List.of("left=strap", "left/buckle=iron", "right=strap", "right/buckle=iron"), said(walk.all("chest")));
        assertEquals(List.of(), refused);
    }

    @Test
    void itEndsWhereItIsTooDeep() {
        for (int i = 0; i < 9; i++) put("doll" + i, "in=doll" + (i + 1));
        assertEquals(List.of("in=doll1", "in/in=doll2", "in/in/in=doll3"), said(walk.all("doll0")));
        assertEquals(List.of("doll3: it is 3 deep, and what is in it is not read"), refused);
        assertEquals(Optional.of("doll3"), walk.find("doll0", "in/in/in"));
        assertEquals(Optional.empty(), walk.find("doll0", "in/in/in/in"));
    }

    @Test
    void thereIsAMostForOneThingAndForAll() {
        put("sack", IntStream.range(0, 12).mapToObj(i -> "p" + i + "=t" + i).toArray(String[]::new));
        assertEquals(8, walk.direct("sack").size());
        assertEquals(List.of("sack: more than 8 parts"), refused);
        put("rack", "a=shelf", "b=board", "c=nail");
        put("shelf", IntStream.range(0, 6).mapToObj(i -> "s" + i + "=u" + i).toArray(String[]::new));
        final List<PartWalk.Part<String>> all = walk.all("rack");
        assertEquals(8, all.size());
        assertEquals("b", all.get(7).name());
        assertTrue(refused.contains("rack: more than 8 parts"));
    }

    @Test
    void aNameIsUsedOnceAndHasNoSlash() {
        put("axe", "head=one", "head=two", "a/b=three", "haft=four");
        assertEquals(List.of("head=one", "haft=four"), said(walk.direct("axe")));
        assertEquals(List.of("axe: two parts are called head", "axe: a part's own name has no /: a/b"), refused);
    }
}
