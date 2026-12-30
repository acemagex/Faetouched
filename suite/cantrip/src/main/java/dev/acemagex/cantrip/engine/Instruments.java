package dev.acemagex.cantrip.engine;

import java.util.Map;
import java.util.TreeMap;

/**
 * What the engine counts (sketch 5): drops by each guard, non-finite numbers, and the maxima the random-loadout test
 * holds against its ceilings. Plain counters; nothing reads them in play but a debug command (M2b) and the tests.
 */
public final class Instruments {

    /** {@code CONTROL}: a status of a control group refused, its target held by the group or clear of it. {@code OWN_CHAIN}:
     *  a curio source that would have fired again in a chain it is part of. Neither is a budget.
     *  {@code BOLT_CAP}: a volley cut to the most bolts one may have.
     *  {@code CREATURE}: a creature's own reaction refused, by its budget a tick or the depth; no player's work is lost by it.
     *  {@code TOO_LARGE}: a tiny player's spell met somebody who isn't. {@code TOO_SMALL}: a tiny player's summon was refused. */
    public enum Drop { SPARED, CADENCE, TARGET_TICK_CAP, DEPTH, ROOT_BUDGET, TICK_BUDGET, QUEUE_CAP, SUMMON_CAP, BOLT_CAP, REDIRECT_LOOP, CONTROL, OWN_CHAIN, CREATURE, TOO_LARGE, TOO_SMALL }

    private final Map<Drop, Integer> drops = new TreeMap<>();
    private int nonFinite;
    private int maxHit;
    private int maxQueueTicks;

    /** Counts from nothing again. */
    public void reset() {
        drops.clear();
        nonFinite = 0;
        maxHit = 0;
        maxQueueTicks = 0;
    }

    public void drop(final Drop d) {
        drops.merge(d, 1, Integer::sum);
    }

    public int drops(final Drop d) {
        return drops.getOrDefault(d, 0);
    }

    /** Drops by the chains' and the players' budgets and the queue (what the random test requires to be 0). */
    public int budgetDrops() {
        return drops(Drop.DEPTH) + drops(Drop.ROOT_BUDGET) + drops(Drop.TICK_BUDGET) + drops(Drop.QUEUE_CAP);
    }

    public void nonFinite() {
        nonFinite++;
    }

    public int nonFiniteCount() {
        return nonFinite;
    }

    public void hit(final int amount) {
        maxHit = Math.max(maxHit, amount);
    }

    public int maxHit() {
        return maxHit;
    }

    public void queueTicks(final int ticks) {
        maxQueueTicks = Math.max(maxQueueTicks, ticks);
    }

    public int maxQueueTicks() {
        return maxQueueTicks;
    }

    @Override
    public String toString() {
        return "drops " + drops + ", non-finite " + nonFinite + ", max hit " + maxHit + ", max queue ticks " + maxQueueTicks;
    }
}
