package dev.acemagex.dwindle.body;

import com.mojang.logging.LogUtils;
import dev.acemagex.dwindle.api.DwindleApi;
import dev.acemagex.dwindle.api.SizeChange;
import dev.acemagex.dwindle.rules.Num;
import dev.acemagex.dwindle.rules.Room;
import dev.acemagex.dwindle.tiny.WayBack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Shrinking and growing, on the server. The body changes in one tick, and only after room was found for it: a body that grew bit by bit
 * could walk under a bed meanwhile. Growing never fails for anybody alive (docs/growing.md has the order of the search).
 */
public final class Sizes implements DwindleApi.Backend {

    private static final Logger LOG = LogUtils.getLogger();

    /** How often a small player's last place with room is looked for, in ticks. */
    private static final int LOOKS = 20;
    /** So many ticks in a block, and a small player is lifted out of it. */
    private static final int BURIED = 4;
    /** So many ticks in the air without a fall behind them, and something carries a small player: longer than two jumps. */
    private static final int ALOFT = 30;
    /** Less than this is no fall yet. A hang glider keeps it at 1; whoever falls freely is past it long before. */
    private static final double NO_FALL = 1.5;
    /** Nearer than this a grown body has not moved, as a player sees it. */
    private static final double ASIDE = 0.5;

    /** What is known of a small player from one tick to the next; never saved. */
    private static final class Watch {
        double size;
        /** Where a place with room was looked for last. */
        @Nullable Vec3 looked;
        /** Where they last stood in no block, and for how many ticks they have been in one. */
        @Nullable Vec3 free;
        int buried;
        /** For how many ticks they have been in the air without falling. */
        int aloft;

        Watch(final double size) {
            this.size = size;
        }
    }

    // by UUID: the game tells players apart by a number that a new body gets only after it was made
    private final Map<UUID, Watch> watched = new HashMap<>();
    /** Who died small, and wakes big at a spot that was looked for with the small body. */
    private final Set<UUID> woken = new HashSet<>();

    // ---- asked for ----------------------------------------------------------------------------------------------------

    @Override
    public double sizeOf(final ServerPlayer player) {
        return Small.OF.get(player).size();
    }

    @Override
    public SizeChange shrink(final ServerPlayer player) {
        return size(player, Settings.server().get(Num.SIZE));
    }

    @Override
    public SizeChange size(final ServerPlayer player, final double size) {
        final double to = Mth.clamp(size, Num.SIZE.least(), Num.SIZE.most());
        final Small is = Small.OF.get(player);
        if (to == is.size()) return to == 1 && player.getScale() < 1 ? SizeChange.STILL_SMALL : SizeChange.ALREADY;
        if (!player.isAlive()) return SizeChange.DEAD;
        return to < is.size() ? shrinks(player, is, to) : grows(player, is, to);
    }

    private SizeChange shrinks(final ServerPlayer player, final Small is, final double to) {
        if (player.isSpectator()) return SizeChange.SPECTATOR;
        if (player.isPassenger()) return SizeChange.RIDING;
        if (player.isSleeping()) return SizeChange.SLEEPING;
        final Small.Place here = new Small.Place(player.level().dimension(), player.position());
        Small.OF.set(player, is.isSmall() ? is.withSize(to) : new Small(to, Optional.empty(), Optional.of(here)));
        Body.size(player, to);
        watch(player);
        put(player, player.serverLevel(), player.position(), player.getYRot());
        if (!is.isSmall()) WayBack.tells(player);
        return SizeChange.DONE;
    }

    private SizeChange grows(final ServerPlayer player, final Small is, final double to) {
        if (player.isSleeping()) player.stopSleepInBed(true, true);
        if (player.isPassenger()) player.stopRiding();
        final SizeChange how = player.isSpectator() ? SizeChange.DONE : settle(player, is, body(player, Body.sizeWith(player, to)), player.getEyePosition(), () -> Body.size(player, to));
        Body.size(player, to);
        // big again: the places are done with, and only now
        Small.OF.set(player, to < 1 ? is.withSize(to) : Small.BIG);
        watch(player);
        tell(player);
        return to == 1 && player.getScale() < 1 ? SizeChange.STILL_SMALL : how;
    }

    // ---- finding room -------------------------------------------------------------------------------------------------

    private static EntityDimensions body(final ServerPlayer player, final double size) {
        return player.getDefaultDimensions(Pose.STANDING).scale((float) size);
    }

    /**
     * Finds room for a body, has it grow, and puts it there. In this order: here or moved aside; near by, where the eyes can see; the
     * newest place with room; where they shrank; where they would wake. The first two lead through no wall, and at the next two they were
     * themselves.
     */
    private SizeChange settle(final ServerPlayer player, final Small is, final EntityDimensions body, final Vec3 eyes, final Runnable grow) {
        final ServerLevel level = player.serverLevel();
        final Vec3 at = player.position();
        final LevelGround here = new LevelGround(level, player, body, eyes).carried(carried(player));
        final Optional<Room.Spot> aside = Room.aside(here, at.x, at.y, at.z, here.halfWidth(), Room.FINE);
        final Optional<Room.Spot> near = aside.isPresent() ? aside : Room.seen(here, at.x, at.y, at.z);
        if (near.isPresent()) {
            grow.run();
            final Vec3 to = vec(near.get());
            put(player, level, to, player.getYRot());
            return to.distanceTo(at) < ASIDE ? SizeChange.DONE : SizeChange.MOVED;
        }
        final List<Small.Place> known = new ArrayList<>();
        is.newest().ifPresent(known::add);
        is.shrank().ifPresent(known::add);
        for (final Small.Place place : known) {
            final ServerLevel there = player.server.getLevel(place.dimension());
            if (there == null) continue;
            final Vec3 was = place.at();
            final LevelGround ground = new LevelGround(there, player, body, was).loads(was.x, was.z);
            final Optional<Room.Spot> spot = Room.aside(ground, was.x, was.y, was.z, ground.halfWidth(), Room.FINE);
            if (spot.isEmpty()) continue;
            grow.run();
            if (put(player, there, vec(spot.get()), player.getYRot())) return SizeChange.BACK;
        }
        grow.run();
        home(player, body);
        return SizeChange.HOME;
    }

    /** Where they would wake after a death. The body is big by now, and the game measures the world's spawn by it. */
    private static void home(final ServerPlayer player, final EntityDimensions body) {
        // true: as after the End, so that a respawn anchor keeps its charge
        final DimensionTransition wakes = player.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING);
        if (put(player, wakes.newLevel(), clear(player, wakes.newLevel(), body, wakes.pos()), wakes.yRot())) return;
        // somebody forbade the way to that world: at the top of this one
        LOG.warn("Dwindle: {} was not let into {}, so they grow under the open sky here", player.getScoreboardName(), wakes.newLevel().dimension().location());
        final Vec3 at = player.position();
        put(player, player.serverLevel(), clear(player, player.serverLevel(), body, at), player.getYRot());
    }

    /** This spot, or the first room above it. A place outside the world's border has none at any height: then above the world's spawn. */
    private static Vec3 clear(final ServerPlayer player, final ServerLevel level, final EntityDimensions body, final Vec3 from) {
        if (new LevelGround(level, player, body, from).loads(from.x, from.z).free(from.x, from.y, from.z)) return from;
        return above(player, level, body, from).or(() -> above(player, level, body, Vec3.atBottomCenterOf(level.getSharedSpawnPos()))).orElse(from);
    }

    /** From this height up the first place with room and a floor, or the first with room at all. */
    private static Optional<Vec3> above(final ServerPlayer player, final ServerLevel level, final EntityDimensions body, final Vec3 from) {
        final LevelGround ground = new LevelGround(level, player, body, from).loads(from.x, from.z);
        final double x = Mth.floor(from.x) + 0.5;
        final double z = Mth.floor(from.z) + 0.5;
        final int top = level.getMaxBuildHeight();
        int free = top + 1;
        for (int y = top; y >= Math.max(Mth.floor(from.y), level.getMinBuildHeight()); y--) if (ground.free(x, y, z)) free = y;
        for (int y = free; y <= top; y++) if (ground.fits(x, y, z)) return Optional.of(new Vec3(x, y, z));
        return free > top ? Optional.empty() : Optional.of(new Vec3(x, free, z));
    }

    private static Vec3 vec(final Room.Spot s) {
        return new Vec3(s.x(), s.y(), s.z());
    }

    /** Stands the player there without speed or a fall behind them, and tells them their size first, so that their own computer has the right box when it gets there. */
    private static boolean put(final ServerPlayer player, final ServerLevel level, final Vec3 at, final float yaw) {
        tell(player);
        player.setDeltaMovement(Vec3.ZERO);
        player.teleportTo(level, at.x, at.y, at.z, yaw, player.getXRot());
        // or, inside a player's own tick, the game puts them back to where the tick began
        player.connection.resetPosition();
        player.resetFallDistance();
        return player.level() == level && player.position().distanceToSqr(at) < 1e-6;
    }

    /** The game sends changed attributes only at the end of the tick, after everything else that is sent now. */
    private static void tell(final ServerPlayer player) {
        player.connection.send(new ClientboundUpdateAttributesPacket(player.getId(), player.getAttributes().getSyncableAttributes()));
    }

    // ---- each tick ----------------------------------------------------------------------------------------------------

    /** From the size they have now. */
    private void watch(final ServerPlayer player) {
        watched.put(player.getUUID(), new Watch(player.getScale()));
    }

    /** At the start of a player's tick. */
    public void ticks(final ServerPlayer player) {
        final Small is = Small.OF.get(player);
        if (is.isSmall() && player.isAlive() && !player.isSpectator()) {
            final Watch w = watched.computeIfAbsent(player.getUUID(), id -> new Watch(player.getScale()));
            final double before = w.size;
            final boolean grew = player.getScale() > before + 1e-6;
            // on a ride the game sees to where they sit: the look comes once they are off it
            if (!grew || !player.isPassenger()) w.size = player.getScale();
            if (grew && !player.isPassenger()) grownByOthers(player, is, before);
            w.aloft = aloft(player) ? w.aloft + 1 : 0;
            liftsOut(player, is, w);
            if (player.tickCount % LOOKS == 0) looksForRoom(player, is, w);
        }
        Body.follow(player);
    }

    /** Whether something carries them through the air, so that they can grow there: wings, or what keeps them from falling though no wall is near. */
    private boolean carried(final ServerPlayer player) {
        final Watch w = watched.get(player.getUUID());
        return player.isFallFlying() || w != null && w.aloft >= ALOFT;
    }

    /** Who climbs a wall or clings to one isn't carried: grown, they would fall. */
    private static boolean aloft(final ServerPlayer player) {
        return !player.onGround() && !player.isPassenger() && !player.isInWater() && player.fallDistance < NO_FALL && !player.onClimbable()
                && player.level().noBlockCollision(player, player.getBoundingBox().inflate(player.getBbWidth()));
    }

    /** Something else made a small player larger where there is no room for it. One whom we never made small is left alone. */
    private void grownByOthers(final ServerPlayer player, final Small is, final double before) {
        final EntityDimensions body = body(player, player.getScale());
        final Vec3 at = player.position();
        final Vec3 eyes = before > 0 ? at.add(0, body(player, before).eyeHeight(), 0) : player.getEyePosition();
        if (new LevelGround(player.serverLevel(), player, body, eyes).free(at.x, at.y, at.z)) return;
        settle(player, is, body, eyes, () -> Body.follow(player));
    }

    /**
     * Something was set down where a small player stood, or fell on them. The game pushes a body out to the side only, and only from what
     * it can't see through, so they come out beside it or on top, or else where there was room for them.
     */
    private void liftsOut(final ServerPlayer player, final Small is, final Watch w) {
        final Vec3 at = player.position();
        if (player.isPassenger() || player.isSleeping() || player.noPhysics || !inBlock(player)) {
            w.free = at;
            w.buried = 0;
            return;
        }
        if (++w.buried < BURIED) return;
        w.buried = 0;
        final Vec3 from = w.free == null || w.free.distanceTo(at) > 1 ? at : w.free;
        final LevelGround ground = new LevelGround(player.serverLevel(), player, player.getDimensions(player.getPose()), player.getEyePosition());
        final Optional<Room.Spot> out = Room.out(ground, from.x, from.y, from.z);
        if (out.isPresent()) put(player, player.serverLevel(), vec(out.get()), player.getYRot());
        else settle(player, is, body(player, player.getScale()), player.getEyePosition(), () -> { });
    }

    /** Whether the middle of the body is in a block: its rim may be, for a moment, in one behind a portal. */
    private static boolean inBlock(final ServerPlayer player) {
        final AABB box = player.getBoundingBox();
        for (final VoxelShape s : player.level().getBlockCollisions(player, box.deflate(box.getXsize() * 0.4, box.getYsize() * 0.1, box.getZsize() * 0.4))) if (!s.isEmpty()) return true;
        return false;
    }

    /** Remembers where a normal body has room. */
    private static void looksForRoom(final ServerPlayer player, final Small is, final Watch w) {
        final Vec3 at = player.position();
        if (!player.onGround() || player.isPassenger() || w.looked != null && at.distanceToSqr(w.looked) < 1e-4) return;
        w.looked = at;
        final LevelGround ground = new LevelGround(player.serverLevel(), player, body(player, Body.sizeWith(player, 1)), player.getEyePosition());
        Room.aside(ground, at.x, at.y, at.z, ground.halfWidth(), Room.COARSE)
                .ifPresent(s -> Small.OF.update(player, now -> now.withNewest(new Small.Place(player.level().dimension(), vec(s)))));
    }

    // ---- a new body ---------------------------------------------------------------------------------------------------

    /** Joined: their size stands in our state alone. */
    public void joined(final ServerPlayer player) {
        Settings.tell(player);
        final Small is = Small.OF.get(player);
        if (!is.isSmall()) return;
        Body.size(player, is.size());
        watch(player);
        WayBack.tells(player);
        // one who sits in a boat stays there; a boat moves its rider itself. From no size at all: once they are off it there is a look for room
        if (player.isPassenger()) {
            watched.put(player.getUUID(), new Watch(0));
            tell(player);
            return;
        }
        final Vec3 at = player.position();
        // something may stand there by now, or something else that made them smaller still may be gone. Room to crawl is room, and a spectator needs none
        final LevelGround low = new LevelGround(player.serverLevel(), player, player.getDimensions(Pose.SWIMMING), player.getEyePosition()).loads(at.x, at.z);
        if (player.isSpectator() || low.empty(at.x, at.y, at.z)) put(player, player.serverLevel(), at, player.getYRot());
        else settle(player, is, body(player, player.getScale()), player.getEyePosition(), () -> { });
    }

    /** The game made a new body, after a death or the End. What is kept of the old one is on it already. */
    public void renewed(final ServerPlayer old, final ServerPlayer now, final boolean death) {
        final Small was = Small.OF.get(old);
        if (!was.isSmall()) return;
        if (death && Settings.server().staysAfterDeath()) {
            // the places stay behind with the old body, or growing would be a way back to where one died
            Small.OF.set(now, new Small(was.size(), Optional.empty(), Optional.empty()));
        }
        final Small is = Small.OF.get(now);
        if (is.isSmall()) Body.size(now, is.size());
        else woken.add(now.getUUID());
    }

    /** The new body stands in the world, and the player's own computer has a new one too. */
    public void stands(final ServerPlayer player) {
        final boolean wokeBig = woken.remove(player.getUUID());
        if (Small.OF.get(player).isSmall()) {
            watch(player);
            put(player, player.serverLevel(), player.position(), player.getYRot());
        } else if (wokeBig) {
            final EntityDimensions body = body(player, player.getScale());
            final Vec3 at = clear(player, player.serverLevel(), body, player.position());
            if (at.equals(player.position())) return;
            // until the game is done here the connection belongs to the old body, and a teleport moves that one
            player.moveTo(at);
            put(player, player.serverLevel(), at, player.getYRot());
        }
    }

    public void left(final ServerPlayer player) {
        watched.remove(player.getUUID());
        woken.remove(player.getUUID());
    }
}
