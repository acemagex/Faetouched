package dev.acemagex.heddle.parts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** What is in a thing, and in that, and that the reading always ends (0.24.0). The things here are words. */
class PartWalkTest {

    private final Map<String, List<PartWalk.Part<String>>> inside = new HashMap<>();
    private final List<String> refused = new ArrayList<>();
    /** The kinds of reason, in the same order: the log says each once for an item. */
    private final List<PartWalk.Why> kinds = new ArrayList<>();
    private final List<String> failed = new ArrayList<>();
    private Function<String, Iterator<PartWalk.Part<String>>> source = t -> inside.getOrDefault(t, List.of()).iterator();
    private final PartWalk<String> walk = new PartWalk<>(3, 8, t -> source.apply(t), String::equals, (holder, why, text) -> {
        refused.add(holder + ": " + text);
        kinds.add(why);
    }, (holder, ex) -> failed.add(holder + ": " + ex.getMessage()));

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
        assertEquals(List.of(PartWalk.Why.NAMED_TWICE, PartWalk.Why.SLASH), kinds);
    }

    /** A full first part pushes the rest out of the whole list, and out of nothing else. */
    @Test
    void theWholeListIsCountedInItsOrder() {
        put("axe", "head=bag", "haft=ash");
        put("bag", IntStream.range(0, 8).mapToObj(i -> "p" + i + "=t" + i).toArray(String[]::new));
        assertEquals(List.of("head=bag", "haft=ash"), said(walk.direct("axe")));
        assertEquals(Optional.of("ash"), walk.find("axe", "haft"));
        assertEquals(8, walk.all("axe").size());
        assertEquals("head/p6", walk.all("axe").get(7).name());
    }

    @Test
    void anOwnerThatFailsHasNoParts() {
        axe();
        final Function<String, Iterator<PartWalk.Part<String>>> before = source;
        source = t -> {
            if (t.equals("iron head")) throw new NoSuchMethodError("another version");
            if (t.equals("ash haft")) throw new IllegalStateException("not ready");
            return before.apply(t);
        };
        assertEquals(List.of("head=iron head", "haft=ash haft", "binding=cord"), said(walk.all("axe")));
        assertEquals(List.of("iron head: another version", "ash haft: not ready"), failed);
        source = t -> Arrays.asList(new PartWalk.Part<>("head", "iron"), null).iterator();
        assertEquals(List.of(), walk.direct("axe"), "a list that fails halfway counts for nothing");
        assertEquals(3, failed.size());
        source = before;
        assertEquals(6, walk.all("axe").size(), "and it is asked again");
    }

    /** Its answer would need its answer. */
    @Test
    void anOwnerThatAsksBackIsToldNone() {
        axe();
        final Function<String, Iterator<PartWalk.Part<String>>> before = source;
        source = t -> {
            assertEquals(List.of(), walk.all(t));
            assertEquals(Optional.empty(), walk.find("axe", "haft"));
            return before.apply(t);
        };
        assertEquals(List.of("head=iron head", "haft=ash haft", "binding=cord"), said(walk.direct("axe")));
        assertEquals("axe: its source asks for the parts of a stack while it answers, and is told none", refused.get(0));
        assertEquals(List.of(), failed);
    }

    @Test
    void aListWithoutEndIsLeft() {
        source = t -> t.equals("sack") ? Collections.nCopies(Integer.MAX_VALUE, new PartWalk.Part<>("a", "nail")).iterator() : Collections.emptyIterator();
        assertEquals(List.of("a=nail"), said(walk.direct("sack")));
        assertTrue(refused.contains("sack: its source lists more than 32"), refused.toString());
        refused.clear();
        source = t -> Collections.nCopies(Integer.MAX_VALUE, new PartWalk.Part<String>("a", null)).iterator();
        assertEquals(List.of(), walk.all("sack"));
        assertEquals(List.of("sack: its source lists more than 32"), refused);
    }

    @Test
    void aThingThatIsNothingIsNoPart() {
        inside.put("box", List.of(new PartWalk.Part<>("empty", null), new PartWalk.Part<>("full", "nail")));
        assertEquals(List.of("full=nail"), said(walk.all("box")));
        assertEquals(List.of(), refused);
    }
}
