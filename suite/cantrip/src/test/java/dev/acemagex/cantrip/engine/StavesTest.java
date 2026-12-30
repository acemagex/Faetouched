package dev.acemagex.cantrip.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.DataReader;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.ReadEnv;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** {@link Staves} over a folder of data files: the slice's, read as any pack's would be, with controls; and, when
 *  {@code node tools/suite.js staves} asks, the folder it names. */
class StavesTest {

    /** A folder's definitions, every item, block, creature and mob effect taken as there: a pack's own IDs are not the
     *  business of this run. What the loader refuses or reports is printed above the list. */
    static DataReader.Result read(final Path folder) {
        return DataReader.read(TestEnv.withFolder(folder), new ReadEnv(TestEnv.RULES, TestEnv.PIECES, TestEnv.BEHAVIOURS, x -> true, x -> true, x -> true, x -> true, x -> true, 1));
    }

    private static Definitions slice() {
        return read(Path.of(System.getProperty("cantrip.slice"))).definitions();
    }

    @Test
    void theSlicesWorstStavesComeFirstWithTheirPartsNamed() {
        final Definitions d = slice();
        assertEquals(TestEnv.slice().definitions().counts(), d.counts(), "a folder reads as the mod's own loader reads it");
        final Staves.Limits limits = new Staves.Limits(500, 80, 12, 10, 10, 500);
        final List<Staves.Measure> all = Staves.measure(d, 150, 2, limits);
        for (int i = 1; i < all.size(); i++) assertTrue(all.get(i - 1).over(limits) >= all.get(i).over(limits), "worst first");
        final String report = Staves.report(all, limits, 5);
        assertTrue(report.startsWith("150 staves, "), report);
        assertTrue(report.contains("cantrip_test:"), report);
        assertTrue(all.stream().anyMatch(m -> m.damage() > 500) && all.stream().anyMatch(m -> m.over(limits) <= 1), "some past the limits and some not: " + report);
        assertTrue(all.stream().anyMatch(m -> m.held() > 10), "a root's time is measured");
        assertFalse(Staves.report(all, new Staves.Limits(5000, 5000, 5000, 100, 5000, 5000), 5).contains("\n- "), "a control: nothing past limits nobody reaches");
    }

    @Test
    void aRunawayPartInAFolderIsNamedAtTheTop() {
        // A wood written with a mistake, +2500% for +25%: the run over the folder must put a staff of it first.
        final var files = TestEnv.sliceFiles();
        TestEnv.put(files, "wood", "cantrip_test:w9", "{\"format\":1,\"logs\":[\"minecraft:cherry_log\"],\"bonuses\":[{\"scope\":\"tag\",\"tag\":\"cantrip:fire\",\"stat\":\"damage\",\"percent\":2500}]}");
        final Definitions d = DataReader.read(files, TestEnv.env()).definitions();
        final List<Staves.Measure> all = Staves.measure(d, 60, 1, new Staves.Limits(800, 250, 18, 50, 10, 500));
        assertEquals(Optional.of(ResourceLocation.parse("cantrip_test:w9")), all.get(0).staff().wood(), Staves.parts(all.get(0).staff()));
    }

    /** What a hand on these faces lands on one creature no file names, nothing ever broken: "tick: amount" for each hit. */
    private static List<String> landed(final String... faces) {
        final Harness h = new Harness(slice(), 1);
        h.settings = Harness.NO_BREAK;
        final Harness.Stand caster = h.caster();
        h.loadout(caster, Harness.staff(1, Harness.faces(faces)));
        h.enemy("dummy", 100_000, 0, null, new Vec3(1.5, 0, 0)).undying = true;
        final List<String> out = new ArrayList<>();
        h.battle.onHit(r -> out.add(h.tick + ": " + r.landed()));
        final Staves.Hand hand = new Staves.Hand(h, caster);
        for (int t = 0; t < Staves.TICKS; t++) {
            hand.tick(0);
            h.step();
        }
        return out;
    }

    @Test
    void aHandHoldsAWindupToItsEndAndThenWaitsForIt() {
        // S7: 30 to wind up, then 40 of cooldown: begun at 0, 70 and 140, cast 30 later each time, 14 a cast.
        assertEquals(List.of("30: 14", "100: 14", "170: 14"), landed("s7"));
    }

    @Test
    void aHandHoldsAStreamForEveryPulseOfIt() {
        // S8: 60 long with a pulse every 10, the first at once and none at the end; 40 of cooldown from its end.
        assertEquals(List.of("0: 3", "10: 3", "20: 3", "30: 3", "40: 3", "50: 3", "100: 3", "110: 3", "120: 3", "130: 3", "140: 3", "150: 3"), landed("s8"));
    }

    @Test
    void nothingElseIsCastMeanwhile() {
        // S1 is ready all the while, and comes after the windup's own recovery of 10.
        assertEquals(List.of("30: 14", "40: 6"), landed("s7", "s1").subList(0, 2));
    }

    @Test
    void stavesWithHeldSpellsAreTriedToo() {
        final Set<String> tried = new HashSet<>();
        final Random rnd = new Random(3);
        for (int i = 0; i < 60; i++) Staves.random(slice(), rnd, i + 1).faces().forEach(f -> f.spell().ifPresent(s -> tried.add(s.getPath())));
        assertEquals(Set.of("s1", "s2", "s3", "s4", "s5", "s6", "s7", "s8", "s9"), tried);
    }

    /** The command's run: {@code cantrip.staves} is the folder, {@code cantrip.staves.out} where the list goes. */
    @Test
    @EnabledIfSystemProperty(named = "cantrip.staves", matches = ".+")
    void overAFolder() throws IOException {
        final DataReader.Result r = read(Path.of(System.getProperty("cantrip.staves")));
        final Definitions d = r.definitions();
        final StringBuilder s = new StringBuilder();
        s.append("Read: ").append(d.counts()).append('\n');
        r.log().forEach(l -> s.append(l).append('\n'));
        r.reports().forEach(l -> s.append("reported: ").append(l).append('\n'));
        dev.acemagex.cantrip.data.Deepest.of(d).ifPresent(w -> s.append("The deepest weakness: ").append(w).append('\n'));
        if (d.spells().values().stream().noneMatch(x -> x.gem().isPresent())) {
            s.append("No spell in this folder is a gem's cut, so there is no staff to try.\n");
        } else {
            final Staves.Limits l = new Staves.Limits(Integer.getInteger("cantrip.staves.damage"), Integer.getInteger("cantrip.staves.cast"),
                    Integer.getInteger("cantrip.staves.charges"), Integer.getInteger("cantrip.staves.held"), Integer.getInteger("cantrip.staves.effects"),
                    Integer.getInteger("cantrip.staves.spent"));
            s.append(Staves.report(Staves.measure(d, Integer.getInteger("cantrip.staves.count"), 1, l), l, 40));
        }
        Files.writeString(Path.of(System.getProperty("cantrip.staves.out")), s.toString());
    }
}
