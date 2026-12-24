package net.faetouched.fixes.fix.neoforge;

import java.util.Stack;

/**
 * Fix {@code neoforge_cancelled_hits}. NeoForge puts a record of every hit on a stack the creature keeps
 * ({@code LivingEntity.damageContainers}) and takes it off when the hit is done. When a mod cancels the hit in
 * {@code LivingIncomingDamageEvent}, {@code hurt} returns without taking it off, so every cancelled hit stays with the
 * creature, attacker included, until it unloads (NeoForge's issue 3793, mended by them for 26.1 only). In this pack
 * Instinct and Cantrip cancel hits, and other mods can too.
 */
public final class CancelledHit {

    private CancelledHit() {
    }

    /**
     * Takes {@code hit} off if it is still the newest. Anything else on top means that somebody has already taken it
     * off, and the rest belongs to hits still going on, so nothing is touched.
     */
    public static <T> void takeOff(final Stack<T> hits, final T hit) {
        if (!hits.isEmpty() && hits.peek() == hit) {
            hits.pop();
        }
    }
}
