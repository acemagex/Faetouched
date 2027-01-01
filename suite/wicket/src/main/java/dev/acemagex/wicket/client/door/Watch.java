package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.door.Vigil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The player who waits in the world beside the castle, as the world's own server sees them. {@link Vigil} says what may happen to
 * them, and this makes it so: nobody steers them, so the server alone moves them, and the game's own side follows it.
 */
public final class Watch {

    /** A killing blow leaves them this much: half a heart. */
    private static final float LEFT = 1;

    /** The session whose player is looked after, until they have arrived in it or it is closed. */
    private static volatile Session watched;
    private static volatile long struck;
    private static int shown;

    private Watch() {
    }

    static void listen() {
        NeoForge.EVENT_BUS.addListener(EntityTickEvent.Pre.class, e -> {
            if (Sessions.back == null) return;
            // whoever waits behind the door has no hands, in the world or in the castle
            if (e.getEntity() instanceof ServerPlayer p ? stands(p) : e.getEntity() instanceof LocalPlayer && Sessions.inBack()) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(EntityInvulnerabilityCheckEvent.class, e -> {
            final Vigil v = of(e.getEntity());
            if (v != null && !v.mayBeHurt()) e.setInvulnerable(true);
        });
        // after all that armour, effects and mods have made of it. What a golden apple's hearts take in is a blow too, a snowball is none
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LivingDamageEvent.Post.class, e -> {
            final Vigil v = of(e.getEntity());
            if (v != null && (e.getNewDamage() > 0 || e.getReduction(DamageContainer.Reduction.ABSORPTION) > 0)) strike(v, e.getSource().getMsgId());
        });
        // a totem was asked before. First of all, so that no mod digs a grave for somebody who lives
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, LivingDeathEvent.class, e -> {
            final Vigil v = of(e.getEntity());
            if (v == null) return;
            if (v.mayDie()) {
                // they had walked back into the castle, and are brought to see it
                strike(v, e.getSource().getMsgId());
                return;
            }
            e.setCanceled(true);
            e.getEntity().setHealth(LEFT);
            strike(v, e.getSource().getMsgId());
        });
        // the land behind the door is the one they were last in
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, EntityTravelToDimensionEvent.class, e -> {
            final Vigil v = of(e.getEntity());
            if (v != null && (v.isStill() || v.isCarried())) e.setCanceled(true);
        });
    }

    static void begin(final Session s) {
        struck = 0;
        shown = 0;
        watched = s;
    }

    /** One more picture of whatever they are in. Nothing harms them before the second one of the world after all that had waited is told. The castle may be gone by then. */
    static void picture() {
        final Session s = watched;
        if (s == null || s.vigil.state() != Vigil.State.THROUGH || ++shown < 2) return;
        s.vigil.over();
        end();
    }

    /** They have arrived, or their world is closed. */
    static void end() {
        watched = null;
    }

    private static Vigil of(final Entity e) {
        final Session s = watched;
        // the hands of a machine are a player too, and nobody waits in them. Nor does a guest
        return s != null && e instanceof ServerPlayer p && p.server == s.server && !(p instanceof FakePlayer) && s.server.isSingleplayerOwner(p.getGameProfile()) ? s.vigil : null;
    }

    /** They died over there just before they were away, and the game hasn't heard of it: nobody would tell it any more. */
    static void bringsTheDead(final Session s, final LocalPlayer there) {
        final ServerPlayer p = onTheServer(s, there);
        if (p != null && p.isDeadOrDying()) strike(s.vigil, "as they walked away");
    }

    private static void strike(final Vigil v, final String by) {
        if (!v.strike()) return;
        struck = System.nanoTime();
        Sessions.LOG.info("Wicket: the player who waits in the world was hurt ({}), so they are brought there", by);
    }

    /** Milliseconds since the blow. */
    static long sinceTheBlow() {
        return struck == 0 ? 0 : (System.nanoTime() - struck) / 1_000_000;
    }

    // ---------------------------------------------------------------- asked by the hooks, on the world's own thread

    /** Whether nothing of theirs goes on. A world that was left dead stays as it was left until somebody is there to see it. */
    public static boolean stands(final ServerPlayer p) {
        final Vigil v = of(p);
        return v != null && (v.isStill() || v.isCarried() && p.isDeadOrDying());
    }

    /** Asked once before each tick of theirs. While they stand still, what pushes them may not add up until the way opens: nothing slows them, and they would be flung off by all of it at once. */
    public static boolean skipsTheirTick(final ServerPlayer p) {
        final Session s = watched;
        final Vigil v = of(p);
        if (v == null || s == null || s.vigil != v) return false;
        if (!v.isStill()) s.rest = null;
        else if (s.rest == null) s.rest = p.getDeltaMovement();
        else p.setDeltaMovement(s.rest);
        return stands(p);
    }

    /** Before each tick of theirs, and before they are written down. Some mods take the last heart without a blow, and then nobody was asked. */
    public static void keepsAlive(final ServerPlayer p) {
        final Vigil v = of(p);
        if (v == null || !v.diedHere(p.isDeadOrDying())) return;
        p.setHealth(LEFT);
        p.deathTime = 0;
        strike(v, "no blow");
    }

    /**
     * The server has moved them as it moves everybody, and is about to put them back to where their own game last had them. But their
     * game only follows here, so what it would have told of the move is done in its place.
     *
     * @return whether they stay where they are now
     */
    public static boolean isCarried(final ServerPlayer p, final double fromX, final double fromY, final double fromZ) {
        final Vigil v = of(p);
        if (v == null || !v.isCarried() || p.isPassenger() || p.isDeadOrDying()) return false;
        final double x = p.getX() - fromX, y = p.getY() - fromY, z = p.getZ() - fromZ;
        p.doCheckFallDamage(x, y, z, p.onGround());
        if (x != 0 || y != 0 || z != 0) p.serverLevel().getChunkSource().move(p);
        return true;
    }

    // ---------------------------------------------------------------- the game's own side

    private static ServerPlayer onTheServer(final Session s, final LocalPlayer there) {
        final ServerPlayer p = s.server.getPlayerList().getPlayer(there.getUUID());
        return p == null || p.level().dimension() != there.level().dimension() ? null : p;
    }

    /** With the world's values in the game's fields, once a tick. */
    static void follow(final Session s) {
        if (s.vigil.isCarried()) takeAlong(s, Minecraft.getInstance().player);
    }

    private static void takeAlong(final Session s, final LocalPlayer there) {
        if (there.isPassenger()) return;
        final ServerPlayer p = onTheServer(s, there);
        if (p == null || p.isPassenger()) return;
        final Vec3 at = p.position();
        there.setOldPosAndRot();
        there.setPos(at);
        // whoever walks through while the one over there is falling falls on
        there.setDeltaMovement(p.getDeltaMovement());
        there.setOnGround(p.onGround());
    }

    /** The step of somebody who didn't walk: they are where they are, and fall on if they were falling. */
    static void asTheyStand(final Session s, final LocalPlayer there) {
        takeAlong(s, there);
        // whoever waits is never ticked on this side, and it is a tick that gives them their own size
        there.refreshDimensions();
        there.setOldPosAndRot();
        final ServerPlayer p = onTheServer(s, there);
        there.setDeltaMovement(p == null || there.isPassenger() ? Vec3.ZERO : p.getDeltaMovement());
    }
}
