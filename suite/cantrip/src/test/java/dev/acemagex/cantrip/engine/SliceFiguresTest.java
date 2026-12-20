package dev.acemagex.cantrip.engine;

import static dev.acemagex.cantrip.engine.Harness.rl;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.Definitions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The figures of the contract's 5.5 and 5.6, run through the engine against the stand-in pens: the sums a staff makes, what
 * a hit lands unbroken and broken, how many hits break each enemy, the biggest casts, and what each part adds in ten
 * seconds, with the break and without it, against the simulator (prototypes/magic/slice-sim; without: BREAK=off).
 */
class SliceFiguresTest {

    private static final Definitions DEFS = TestEnv.slice().definitions();

    /** A harness with the caster holding a staff, and the reports of every landed hit. */
    private static final class Fight {
        final Harness h = new Harness(DEFS);
        final List<Battle.HitReport> hits = new ArrayList<>();
        final Harness.Stand caster = h.caster();

        Fight(final Loadout staff) {
            h.loadout(caster, staff);
            h.battle.onHit(hits::add);
        }

        Fight(final String... faces) {
            this(Harness.staff(1, Harness.faces(faces)));
        }

        /** No creature is ever broken: the figures of a hit and a staff apart from the break. */
        Fight unbroken() {
            h.settings = Harness.NO_BREAK;
            return this;
        }

        Battle.CastResult cast() {
            return h.battle.cast(caster, 0);
        }

        /** Casts whenever allowed, until the pen is empty or the tick limit; returns the paid casts made. */
        int castUntilClear(final int maxTicks) {
            int casts = 0;
            for (int i = 0; i < maxTicks && !h.pens.enemies().isEmpty(); i++) {
                if (cast() == Battle.CastResult.CAST) casts++;
                h.step();
            }
            return casts;
        }

        List<Integer> landed() {
            return hits.stream().map(Battle.HitReport::landed).toList();
        }

        Harness.Stand dummy(final double x) {
            final Harness.Stand d = h.enemy("dummy", 1000, 0, null, new Vec3(x, 0, 0));
            d.undying = true;
            return d;
        }
    }

    /** One stat of one face on a staff of this frame and this wood. */
    private static int stat(final String frame, final String wood, final String face, final String stat) {
        final Fight f = new Fight(Harness.staff(1, frame, wood, null, Harness.faces(face)));
        return f.h.battle.resolve(f.caster.id, 0).orElseThrow().whole(Harness.c(stat), -1);
    }

    @Test
    void theSumsAStaffMakes() {
        // The contract's first table of 5.5, row by row: bare, F1, F1 + W1, F2, W2.
        final String[][] staves = {{null, null}, {"f1", null}, {"f1", "w1"}, {"f2", null}, {null, "w2"}};
        final Object[][] rows = {
            {"s1", "damage", 6, 9, 11, 6, 6},
            {"s1+l1", "damage", 4, 7, 9, 4, 4},
            {"s1+l1", "num_projectiles", 3, 3, 3, 3, 3},
            {"s2", "damage", 10, 15, 15, 10, 10},
            {"s2", "max_charges", 6, 6, 6, 6, 8},
            {"s3", "damage", 7, 11, 11, 7, 7},
            {"s3", "radius", 3, 3, 4, 3, 3},
            {"s3+l2", "damage", 5, 9, 9, 5, 5},
            {"s4", "damage", 3, 3, 3, 3, 3},
            {"s4", "duration", 160, 160, 160, 160, 200},
            {"s5", "num_summons", 1, 1, 1, 2, 1},
            {"s5", "minion_damage", 4, 4, 4, 3, 4},
            {"s5", "minion_health", 20, 20, 20, 30, 20},
            {"s5+l1", "num_summons", 2, 2, 2, 3, 2},
            {"s1", "range", 32, 40, 40, 32, 32}};
        for (final Object[] row : rows) {
            for (int i = 0; i < staves.length; i++) {
                assertEquals(row[i + 2], stat(staves[i][0], staves[i][1], (String) row[0], (String) row[1]),
                        row[0] + " " + row[1] + " on " + staves[i][0] + " " + staves[i][1]);
            }
        }
    }

    @Test
    void hitsAfterResistanceMatchTheTable() {
        // Rounded up, the default (the reference game's rule): S1 on E3 is 7.5 → 8, S3 on E2 is 3.5 → 4.
        final String[][] rows = {{"s1", "6", "3", "8", "6"}, {"s2", "10", "15", "10", "15"}, {"s3", "7", "4", "7", "7"}};
        final String[] pens = {"E1", "E2", "E3", "E4"};
        for (final String[] row : rows) {
            for (int i = 0; i < pens.length; i++) {
                final Fight f = new Fight(row[0]);
                f.h.pen(pens[i]);
                assertEquals(Battle.CastResult.CAST, f.cast());
                f.h.run(2);
                assertEquals(Integer.parseInt(row[i + 1]), f.hits.get(0).landed(), row[0] + " on " + pens[i]);
            }
        }
    }

    @Test
    void s4HurtsOnlyWhatDoesNotOptOutOfPoison() {
        for (final String pen : List.of("E2", "E3")) {
            final Fight f = new Fight("s4");
            f.h.pen(pen);
            f.cast();
            f.h.run(200);
            assertTrue(f.hits.isEmpty(), "K2 and K3 opt out of Poison with 100 of their own: " + pen);
        }
        final Fight f = new Fight("s4");
        f.h.pen("E1");
        f.cast();
        f.h.run(200);
        assertEquals(3, f.hits.get(0).landed());
        assertEquals(7, f.hits.size(), "E1 (20) dies on the seventh pulse of 3");
        assertTrue(f.h.pens.enemies().isEmpty());
    }

    @Test
    void castsToKillOnePenUnbroken() {
        Fight f = new Fight("s1").unbroken();
        f.h.pen("E1");
        assertEquals(4, f.castUntilClear(400), "S1 kills E1 in 4");
        f = new Fight("s2").unbroken();
        f.h.pen("E2");
        assertEquals(4, f.castUntilClear(400), "S2 kills E2 in 4 of 6");
        f = new Fight("s1").unbroken();
        f.h.pen("E2");
        f.castUntilClear(200);                     // before combat ends and the time recharge resumes
        assertEquals(1, f.h.pens.enemies().size(), "a bar of S1 does not kill E2");
        assertEquals(60 - 36, f.h.pens.enemies().get(0).health(), 1e-6, "12 charges deal 36 to E2");
        f = new Fight("s3").unbroken();
        f.h.pen("E1");
        assertEquals(3, f.castUntilClear(400), "S3 kills E1 in 3");
        f = new Fight("s3").unbroken();
        f.h.pen("E3");
        assertEquals(2, f.castUntilClear(400), "S3 clears the swarm in 2");
    }

    @Test
    void theMinionLeavesASliverOnE1AfterSixHits() {
        final Fight f = new Fight("s5");
        final Harness.Stand e1 = f.h.pen("E1").get(0);
        f.cast();
        for (int t = 0; t < 400 && e1.alive(); t++) f.h.step();
        assertEquals(7, f.hits.stream().filter(r -> r.target().equals(e1.id)).count(), "3.33 a hit: six leave a sliver, the seventh kills");
    }

    @Test
    void theBiggestCastsWithoutABreak() {
        // S1 + L1 on F1 and W1, at point blank: three bolts of 9.
        Fight f = new Fight(Harness.staff(1, "f1", "w1", null, Harness.faces("s1+l1")));
        f.dummy(1.5);
        f.cast();
        assertEquals(List.of(9, 9, 9), f.landed());
        // The same on an E3 with both cuts: Fire at -25 - 25 = -50, ⌈9 × 1.5⌉ = 14 a bolt.
        f = new Fight(Harness.staff(1, "f1", "w1", null, Harness.faces("s1+l1"))).unbroken();
        Harness.Stand e3 = f.h.enemy("e3", 12, 0, "silverfish", new Vec3(1.5, 0, 0));
        e3.undying = true;
        f.h.give(e3, "cut_f");
        f.cast();
        assertEquals(List.of(14, 14, 14), f.landed());
        // S2 on F1 on E2 with cut-L: 15 at -75 is 26.25, up to 27: the slice's biggest unbroken hit (38 once broken, at -150).
        f = new Fight(Harness.staff(1, "f1", null, null, Harness.faces("s2")));
        f.h.give(f.h.pen("E2").get(0), "cut_l");
        f.cast();
        assertEquals(List.of(27), f.landed());
        // S3 + L2 on E2: 3 Ice and 8 Lightning (5 at Ice 50 is 2.5 → 3; 5 at Lightning −50 is 7.5 → 8), in the order of the
        // spell's damage types, its own before the glyph's.
        f = new Fight("s3+l2");
        f.h.pen("E2");
        f.cast();
        assertEquals(List.of(3, 8), f.landed());
        // and on F1 in the swarm, every one already cut: (9 + ⌈9 × 1.25⌉ = 12) × 6 = 126
        f = new Fight(Harness.staff(1, "f1", null, null, Harness.faces("s3+l2"))).unbroken();
        for (final Harness.Stand s : f.h.pen("E3")) {
            s.undying = true;
            f.h.give(s, "cut_l");
        }
        f.cast();
        assertEquals(126, f.landed().stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void theOneRoundingOnASmallHit() {
        assertEquals(5, DamageFunction.lands(3, -35, 15, Rounding.UP), "⌈3 × 1.35 × 1.15⌉ = ⌈4.66⌉; rounded twice it was ⌈5 × 1.15⌉ = 6");
    }

    @Test
    void aHoldInNumbers() {
        // S4 + L6: the pulse at 20 roots for 40 ticks, the one at 40 finds it held, it ends at 60, clarity runs to 160, and
        // the last pulse, at 160, roots again: statuses end before zones pulse.
        final Fight f = new Fight("s4+l6");
        final Harness.Stand d = f.dummy(5);
        f.cast();
        final List<Integer> held = new ArrayList<>();
        for (int t = 1; t <= 260; t++) {
            f.h.step();
            if (f.h.battle.statuses().get(d.id, rl("rooted")).isPresent()) held.add(t);
        }
        assertEquals(80, held.size(), "held 80 ticks of 200");
        assertEquals(20, held.get(0));
        assertEquals(59, held.get(39));
        assertEquals(160, held.get(40));
        assertEquals(8, f.hits.size(), "every pulse still lands its damage, whatever its root did");
    }

    // ---- with the break: the contract's 5.6, and the biggest casts of 5.5 ----

    /** One spell, or a minion, on one enemy that cannot die: which landing breaks it, what lands until then and after. */
    private static String hitByHit(final String face, final String pen) {
        final Fight f = new Fight(face);
        final Harness.Stand e = f.h.pen(pen).get(0);
        for (final Harness.Stand s : f.h.pens.enemies()) s.undying = true;
        final int[] brokeOn = {-1};
        f.h.battle.onEvent(x -> { if (x.kind() == Model.EventKind.BREAK && x.target().equals(java.util.Optional.of(e.id)) && brokeOn[0] < 0) brokeOn[0] = (int) f.hits.stream().filter(r -> r.target().equals(e.id)).count(); });
        for (int t = 0; t < 300; t++) {
            if (f.h.battle.breaks().broken(e.id, f.h.tick) && f.hits.stream().filter(r -> r.target().equals(e.id)).count() > brokeOn[0] + 2) break;
            if (!face.startsWith("s5") && !face.startsWith("s4") || t == 0) f.h.battle.cast(f.caster, 0);
            f.h.step();
        }
        final List<Integer> on = f.hits.stream().filter(r -> r.target().equals(e.id)).map(Battle.HitReport::landed).toList();
        if (brokeOn[0] < 0) return on.isEmpty() ? "immune" : on + " unbroken";
        return on.get(0) + ", hit " + (brokeOn[0] + 1) + ", " + on.get(on.size() - 1);
    }

    @Test
    void hitByHitAgainstEachEnemy() {
        final String[][] rows = {
            {"s1", "6, hit 1, 6", "3, hit 5, 5", "8, hit 1, 9"},
            {"s2", "10, hit 1, 10", "15, hit 1, 20", "10, hit 1, 10"},
            {"s3", "7, hit 1, 7", "4, hit 4, 6", "7, hit 1, 7"},
            {"s4", "3, hit 2, 3", "immune", "immune"},
            {"s5", "4, hit 2, 4", "2, hit 8, 3", "4, hit 1, 4"}};
        final StringBuilder off = new StringBuilder();
        for (final String[] row : rows) {
            for (int i = 0; i < 3; i++) {
                final String got = hitByHit(row[0], "E" + (i + 1));
                if (!got.equals(row[i + 1])) off.append(row[0]).append(" on E").append(i + 1).append(": ").append(got).append(", the page ").append(row[i + 1]).append('\n');
            }
        }
        assertEquals("", off.toString(), "what lands, the hit that breaks, what lands broken");
        // S3 + L2, two elements: on E2 the Ice hit fills 3 and the Lightning hit breaks it, both at the unbroken values; then 4 and 10.
        final Fight f = new Fight("s3+l2");
        f.h.pen("E2").get(0).undying = true;
        f.cast();
        f.h.run(45);
        f.cast();
        assertEquals(List.of(3, 8, 4, 10), f.landed());
        // S4 hurts what is immune to it while it is broken, and only then.
        final Fight g = new Fight("s4", "s2");
        final Harness.Stand e2 = g.h.pen("E2").get(0);
        e2.undying = true;
        g.cast();
        g.h.run(30);
        g.h.battle.cast(g.caster, 1);
        g.h.run(130);
        assertEquals(List.of(15, 2, 2, 2, 2, 2), g.landed(), "the line breaks it at tick 30; pulses at 40 to 120, and none at 140");
    }

    @Test
    void hitByHitForCurioResultsBurstsAndASword() {
        // The rest of 5.6's table: R1's 3 Lightning, L3's burst of 6 Physical, L6's of 6 Arcane, and a sword of 6 (5 after E1's armour).
        final Object[][] rows = {
            {"lightning", 3, "3, hit 2, 3", "5, hit 2, 6", "3, hit 1, 3"}, {"physical", 6, "6, hit 1, 6", "3, hit 5, 5", "6, hit 1, 6"},
            {"arcane", 6, "6, hit 1, 6", "6, hit 3, 6", "3, hit 1, 5"}, {"sword", 6, "5, hit 1, 5", "3, hit 5, 5", "6, hit 1, 6"}};
        for (final Object[] row : rows) {
            final boolean sword = row[0].equals("sword");
            final Definitions defs = EngineRulesTest.with("spell", "cantrip_test:one", "{\"format\":1,\"tags\":[],\"stats\":{\"range\":30,\"max_charges\":99,\"recovery\":0},\"recharge\":\"cantrip_test:heavy\","
                    + "\"cast\":{\"piece\":\"burst\",\"radius\":0.5,\"on_hit\":[{\"piece\":\"damage\",\"element\":\"cantrip:" + (sword ? "fire" : row[0]) + "\",\"amount\":" + row[1] + "}]}}");
            for (int i = 0; i < 3; i++) {
                final Harness h = new Harness(defs);
                h.loadout(h.caster(), Harness.staff(1, Harness.faces("one")));
                final Harness.Stand e = h.pen("E" + (i + 1)).get(0);
                e.undying = true;
                final List<Integer> landed = new ArrayList<>();
                h.battle.onHit(r -> landed.add(r.landed()));
                int broke = 0;
                for (int n = 1; n <= 20 && (broke == 0 || n <= broke + 1); n++) {
                    if (sword) landed.add((int) h.battle.weaponHit(h.caster(), e, List.of(new Battle.WeaponPart(Harness.c("physical"), i == 0 ? 5 : 6)), java.util.Optional.empty()));
                    else h.battle.cast(h.caster(), 0);
                    if (broke == 0 && h.battle.breaks().broken(e.id, h.tick)) broke = n;
                }
                assertEquals(row[i + 2], landed.get(0) + ", hit " + broke + ", " + landed.get(landed.size() - 1), row[0] + " on E" + (i + 1));
            }
        }
    }

    @Test
    void aGhostUnderASwordAndAMinion() {
        final Definitions defs = EngineRulesTest.with("tag", "cantrip_test:ghost", "{\"format\":1,\"kind\":\"creature_kind\"}",
                "kind", "cantrip_test:ghost", "{\"format\":1,\"entities\":[\"minecraft:phantom\"],\"immunities\":{\"cantrip:physical\":100}}");
        // health; the sword's hit that breaks, its hit that kills; the tick a minion breaks it, the tick it kills (-1: not in its life).
        // and then the two together: the tick they break it, the tick they kill it.
        final int[][] rows = {{14, 4, 7, 80, 160}, {20, 5, 9, 100, 240}, {200, 50, 158, -1, -1}, {300, 75, 256, -1, -1}};
        final List<String> together = new ArrayList<>();
        for (final int[] row : rows) {
            final Harness h = new Harness(defs);
            final Harness.Stand ghost = h.enemy("ghost", row[0], 0, "phantom", new Vec3(5, 0, 0));
            int swings = 0;
            int broke = -1;
            while (ghost.alive() && swings < 1000) {
                while (h.tick < swings * 12.5) h.step();
                ghost.health -= (float) h.battle.weaponHit(h.caster(), ghost, List.of(new Battle.WeaponPart(Harness.c("physical"), 6)), java.util.Optional.empty());
                swings++;
                if (broke < 0 && h.battle.breaks().broken(ghost.id, h.tick)) broke = swings;
            }
            assertEquals(row[1] + ", " + row[2], broke + ", " + swings, "a sword of 6 on " + row[0] + " health");
            final Harness g = new Harness(defs);
            g.loadout(g.caster(), Harness.staff(1, Harness.faces("s5")));
            final Harness.Stand again = g.enemy("ghost", row[0], 0, "phantom", new Vec3(5, 0, 0));
            g.battle.cast(g.caster(), 0);
            int at = -1;
            int dead = -1;
            for (int t = 1; t <= 400 && dead < 0; t++) {
                g.step();
                if (at < 0 && g.battle.breaks().broken(again.id, g.tick)) at = t;
                if (!again.alive()) dead = t;
            }
            assertEquals(row[3] + ", " + row[4], at + ", " + dead, "a minion of 4 on " + row[0] + " health");
            // The two together: one minion for its twenty seconds, and the sword until the end.
            final Harness b = new Harness(defs);
            b.loadout(b.caster(), Harness.staff(1, Harness.faces("s5")));
            final Harness.Stand both = b.enemy("ghost", row[0], 0, "phantom", new Vec3(5, 0, 0));
            int n = 0;
            int first = -1;
            while (both.alive() && n < 1000) {
                if (b.tick == 0) b.battle.cast(b.caster(), 0);
                if (b.tick >= n * 12.5) {
                    both.health -= (float) b.battle.weaponHit(b.caster(), both, List.of(new Battle.WeaponPart(Harness.c("physical"), 6)), java.util.Optional.empty());
                    n++;
                }
                if (first < 0 && b.battle.breaks().broken(both.id, b.tick)) first = (int) b.tick;
                if (both.alive()) b.step();
            }

            together.add(first + " " + b.tick);
        }
        assertEquals(List.of("25 50", "38 75", "380 1650", "675 2938"), together, "a sword and one minion: the tick of the break, the tick of the kill");
    }

    @Test
    void theBiggestCastsWithABreak() {
        final String[] all = {"o1", "o2", "o3", "r1", "r2", "r3", "r4"};
        // One hit: S2 on F1 on a broken E2 with cut-L, at -150: 37.5, up to 38; with no cut, 30.
        for (final boolean cut : new boolean[] {true, false}) {
            final Fight f = new Fight(Harness.staff(1, "f1", null, null, Harness.faces("s2")));
            final Harness.Stand e2 = f.h.pen("E2").get(0);
            e2.undying = true;
            if (cut) f.h.give(e2, "cut_l");
            f.cast();
            f.h.run(30);
            f.cast();
            assertEquals(cut ? 38 : 30, f.hits.get(1).landed());
        }
        // One cast on one target: S1 + L1 on F1 and W1 at an E3 with both cuts and a chill, which it breaks: 14, 18, 18, O1's and O2's
        // chains 5 each, and N1's 5 apart.
        Fight f = new Fight(Harness.staff(1, "f1", "w1", "n1", Harness.faces("s1+l1"), all));
        final Harness.Stand e3 = f.h.enemy("e3", 12, 0, "silverfish", new Vec3(1.5, 0, 0));
        e3.undying = true;
        for (final String s : List.of("cut_f", "cut_l", "chill")) f.h.give(e3, s);
        f.cast();
        f.h.run(5);
        assertEquals(65, f.hits.stream().filter(r -> !r.hit().record().periodic()).mapToInt(Battle.HitReport::landed).sum());
        assertEquals(60, f.hits.stream().filter(r -> !r.hit().record().fromBreak()).mapToInt(Battle.HitReport::landed).sum());
        // One cast on all targets: S3 + L2 on F1 in the cut and chilled swarm: six of 9 and 14, two chains of three 5s, six N1 of 5.
        f = new Fight(Harness.staff(1, "f1", null, "n1", Harness.faces("s3+l2"), "o1", "o2", "r1", "r2"));
        for (final Harness.Stand s : f.h.pen("E3")) {
            s.undying = true;
            f.h.give(s, "cut_l");
            f.h.give(s, "chill");
        }
        f.cast();
        f.h.run(5);
        assertEquals(198, f.landed().stream().mapToInt(Integer::intValue).sum());
        assertEquals(168, f.hits.stream().filter(r -> !r.hit().record().fromBreak()).mapToInt(Battle.HitReport::landed).sum());
        // A cast of minions, its whole life: three of 3, twenty hits each, on what resists nothing.
        f = new Fight(Harness.staff(1, "f2", null, null, Harness.faces("s5+l1")));
        f.dummy(5);
        f.cast();
        f.h.run(420);
        assertEquals(180, f.landed().stream().mapToInt(Integer::intValue).sum());
    }

    /** One paid S2 + L3 through {@code n} wounded minions of the caster's own, at creatures broken, chilled and cut to
     *  Lightning: damage on one, on all, the same with break effects, free actions but break effects, free casts, drops. */
    private static String spending(final String frame, final String summon, final int n, final boolean swarm, final boolean mortal) {
        final Fight f = new Fight(Harness.staff(1, frame, "w1", "n1", Harness.faces("s2+l3", summon, "s1", "s3"), "o1", "o2", "o3", "r1", "r2", "r3", "r4"));
        for (int i = 0; i < 3; i++) {
            f.h.battle.cast(f.caster, 1);
            f.h.run(10);
        }
        final List<Harness.Stand> minions = f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).toList();
        assertEquals(n, minions.size());
        for (int i = 0; i < n; i++) {
            minions.get(i).pos = new Vec3(1 + 0.1 * i, 0, 0);
            minions.get(i).health = 5;
        }
        final List<Harness.Stand> there = new ArrayList<>();
        for (int i = 0; i < (swarm ? 6 : 1); i++) there.add(f.h.enemy("e" + i, swarm ? 12 : 300, 0, swarm ? "silverfish" : "ravager", new Vec3(3 + 0.5 * i, 0, 0)));
        for (final Harness.Stand s : there) {
            s.undying = !mortal;
            f.h.give(s, "cut_l");
            f.h.give(s, "chill");
            f.h.battle.breaks().fill(s.id, 1, new Breaks.Rule(1, 100, 100), f.h.tick);          // broken in silence: a real break would wake O2 first
        }
        final int[] acts = {0, 0};
        f.h.battle.onAction(a -> { if (!a.breakEffect()) acts[0]++; });
        f.h.battle.onEvent(e -> { if (e.kind() == Model.EventKind.CAST && !e.record().paid()) acts[1]++; });
        f.cast();
        f.h.run(5);
        final List<Battle.HitReport> on = f.hits.stream().filter(r -> there.stream().anyMatch(s -> s.id.equals(r.target())) && !r.hit().record().periodic()).toList();
        final List<Integer> sums = new ArrayList<>();
        for (final boolean effects : new boolean[] {false, true}) {
            final List<Battle.HitReport> counted = on.stream().filter(r -> effects || !r.hit().record().fromBreak()).toList();
            sums.add(there.stream().mapToInt(s -> counted.stream().filter(r -> r.target().equals(s.id)).mapToInt(Battle.HitReport::landed).sum()).max().orElse(0));
            sums.add(counted.stream().mapToInt(Battle.HitReport::landed).sum());
        }
        return sums + " actions " + acts[0] + " casts " + acts[1] + " drops " + f.h.battle.instruments().budgetDrops();
    }

    @Test
    void theMostACastDoesThatKillsItsCastersOwnMinions() {
        final String[][] rows = {
            {"f1", "s5+l1", "6", ""}, {"f2", "s5+l1", "8", ""}, {"f2", "s5+l3", "6", ""}};
        // On one, on all, and the same two with break effects. On F1 the simulator has the same 274 and 280, 981 and 1011; on F2 it has
        // less (183), since it strikes the creatures before the minions, and of nine hits in a tick the limit of eight drops the last.
        final StringBuilder got = new StringBuilder();
        for (final String[] row : rows) {
            final int n = Integer.parseInt(row[2]);
            got.append(String.join(" ", row)).append(": one ").append(spending(row[0], row[1], n, false, false)).append("; six ").append(spending(row[0], row[1], n, true, false))
                    .append("; six that die ").append(spending(row[0], row[1], n, true, true)).append('\n');
        }
        assertEquals("""
                f1 s5+l1 6 : one [274, 274, 280, 280] actions 7 casts 6 drops 0; six [166, 981, 171, 1011] actions 7 casts 6 drops 0; six that die [23, 138, 23, 138] actions 13 casts 12 drops 0
                f2 s5+l1 8 : one [225, 225, 225, 225] actions 9 casts 8 drops 0; six [135, 810, 135, 810] actions 9 casts 8 drops 0; six that die [15, 90, 15, 90] actions 15 casts 14 drops 0
                f2 s5+l3 6 : one [149, 149, 149, 149] actions 13 casts 6 drops 0; six [116, 640, 116, 660] actions 13 casts 6 drops 0; six that die [15, 90, 15, 90] actions 18 casts 11 drops 1
                """, got.toString());
    }

    /** Ten seconds of random play on E4, which does not die: the mean of many fights. */
    private static double tenSeconds(final Loadout staff, final boolean breaks) {
        double sum = 0;
        final int fights = 300;
        for (int seed = 0; seed < fights; seed++) {
            final Fight f = new Fight(staff);
            if (!breaks) f.unbroken();
            f.h.pen("E4").get(0).undying = true;
            final Random rnd = new Random(seed);
            final List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3));
            for (int t = 0; t < 200; t++) {
                Collections.shuffle(order, rnd);
                for (final int s : order) if (f.h.battle.cast(f.caster, s) == Battle.CastResult.CAST) break;
                if (t == 199) break;                                                  // the simulator ends on tick 199 too: no pulse at 200
                f.h.step();
            }
            sum += f.hits.stream().mapToInt(Battle.HitReport::landed).sum();
        }
        return sum / fights;
    }

    @Test
    void whatEachPartAddsInTenSecondsIsTheSimulatorsFigure() {
        final List<Loadout.Face> plain = Harness.faces("s1", "s2", "s3", "s4");
        final List<Loadout.Face> glyphs = Harness.faces("s1+l1", "s2+l4", "s3+l2", "s4+l5");
        final Object[][] rows = {
            {"bare", Harness.staff(1, plain), 185, 194},
            {"glyphs", Harness.staff(1, glyphs), 264, 279},
            {"and F1", Harness.staff(1, "f1", null, null, glyphs), 419, 442},
            {"and W1", Harness.staff(1, "f1", "w1", null, glyphs), 471, 494},
            {"and N1", Harness.staff(1, "f1", "w1", "n1", glyphs), 471, 500},
            {"and O1, R1", Harness.staff(1, "f1", "w1", "n1", glyphs, "o1", "r1"), 513, 546},
            {"and O1, O2, R1, R2", Harness.staff(1, "f1", "w1", "n1", glyphs, "o1", "o2", "r1", "r2"), 542, 602},
            {"and every curio", Harness.staff(1, "f1", "w1", "n1", glyphs, "o1", "o2", "o3", "r1", "r2", "r3", "r4"), 641, 725}};
        final StringBuilder off = new StringBuilder();
        for (final Object[] row : rows) {
            for (final boolean breaks : new boolean[] {false, true}) {
                final double got = tenSeconds((Loadout) row[1], breaks);
                final int want = (Integer) row[breaks ? 3 : 2];
                if (Math.abs(got - want) > want * 0.02) off.append(row[0]).append(breaks ? ", with breaks" : "").append(": the engine ").append(Math.round(got)).append(", the simulator ").append(want).append('\n');
            }
        }
        assertEquals("", off.toString(), "within 2% of the simulator, two programs written apart");
    }
}
