package dev.acemagex.pollard.log;

import com.google.common.collect.MapMaker;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.SmallBodies;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.pollard.Pollard;
import dev.acemagex.pollard.item.PollardSounds;
import dev.acemagex.pollard.rules.Carrying;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.pollard.rules.Tow;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Whoever moves a trimmed log by hand: a short one on the shoulder, a longer one by one end along the ground. The log stays
 * the one thing it is and is only moved along each tick; who holds it stands here and nowhere else, and is never saved. As
 * soon as they can hold it no longer (dead, gone, in another level, far off at a stroke, riding, gliding, tiny), it lies where they
 * were, or where they last stood when there is nothing under them to bear it. Server thread, but for {@link #clicked} and
 * {@link #meant}.
 */
public final class Carriers {

    private static final ResourceLocation SLOWED = ResourceLocation.fromNamespaceAndPath(Pollard.MOD_ID, "carrying");
    /** Whoever comes this many blocks farther in one tick did not walk there. */
    private static final double A_STROKE = 8;
    /** How many blocks of pulling go to one sound. */
    private static final double SCRAPE = 1.5;
    /** The longest log's far end is no farther off than this. */
    private static final double NEAR_BY = 72;
    /** A client whose button is held down clicks again every 4 ticks: a click so soon after another is no new one. */
    private static final int HELD_DOWN = 6;

    private static final Map<ServerPlayer, Load> LOADS = new IdentityHashMap<>();
    /** When each player last clicked to move a log, on either side. By the player and not by the log: a button held down may reach another log, or a block, once the first is put down. */
    private static final Map<Player, Integer> CLICKS = new MapMaker().weakKeys().makeMap();

    /** One log in somebody's hands. */
    private static final class Load {
        private final ServerPlayer by;
        private final FelledLog log;
        /** How it is pulled; none when it is on a shoulder. */
        private Tow tow;
        private Vec3 was;
        /** Where they last had ground under them: in the middle of the block, for they may stand on its very edge. */
        private Vec3 stood;
        private double pulled;

        private Load(final ServerPlayer by, final FelledLog log, final Tow tow) {
            this.by = by;
            this.log = log;
            this.tow = tow;
            this.was = by.position();
            this.stood = was;
        }

        /** The way it points now, from its butt to its top. */
        private Vec3 points() {
            if (tow == null) return Vec3.directionFromRotation(0, by.getYRot());
            return log.grip() == Grip.TOP ? tow.pull() : tow.pull().reverse();
        }

        /** Where its middle is, as low as its lower end. */
        private Vec3 middle() {
            if (tow == null) return was;
            final Vec3 middle = tow.far().lerp(tow.near(), 0.5);
            return new Vec3(middle.x, Math.min(middle.y, was.y), middle.z);
        }

        /** How much higher its other end is. */
        private double steep() {
            return tow == null ? 0 : Math.abs(tow.far().y - was.y);
        }
    }

    private Carriers() {
    }

    // ---- taken up and put down -------------------------------------------------------------------------------------------

    /** Whoever sneaks and clicks a log with an empty hand means to move it. False when the click is not for this; a no is told to them. */
    static boolean take(final FelledLog log, final ServerPlayer by) {
        final Carrying rules = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(Logs.FELLED_LOG.get()).getData(Logs.CARRYING);
        if (rules == null || log.timber().isEmpty() || !by.isSecondaryUseActive() || !by.getMainHandItem().isEmpty() || !able(by)) return false;
        remember(by);
        if (SmallBodies.tiny(by)) {
            by.displayClientMessage(Component.translatable("pollard.carry.too_small"), true);
            return true;
        }
        final Timber timber = log.timber().get();
        final Optional<Component> no = timber.limbs().isEmpty() ? Handling.refused(log, by) : Optional.of(Component.translatable("pollard.carry.limbs"));
        if (no.isPresent()) {
            by.displayClientMessage(no.get(), true);
            return true;
        }
        final Vec3 butt = log.position();
        final Vec3 top = butt.relative(timber.toward(), timber.length());
        final boolean shoulder = rules.shoulders(timber);
        final boolean byButt = by.distanceToSqr(butt) <= by.distanceToSqr(top);
        final Load load = new Load(by, log, shoulder ? null : byButt ? Tow.taken(top, butt, timber.length()) : Tow.taken(butt, top, timber.length()));
        LOADS.put(by, load);
        log.take(by, shoulder ? Grip.SHOULDER : byButt ? Grip.BUTT : Grip.TOP);
        by.getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(new AttributeModifier(SLOWED, rules.load(timber).speed(timber) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        move(load);
        // let go at once when its other end is where nothing is loaded
        if (!log.held()) return true;
        sound(log, PollardSounds.HEAVE, by.position());
        by.displayClientMessage(Component.translatable(shoulder ? "pollard.carry.shoulder" : "pollard.carry.drag"), true);
        return true;
    }

    /** Whoever moves a log and sneaks and clicks somewhere puts it down there, or lets go of the one they pull. False when they move none. */
    static boolean put(final ServerPlayer by, final Vec3 there) {
        final Load load = LOADS.get(by);
        if (load == null || !by.isSecondaryUseActive()) return false;
        remember(by);
        final Optional<Landing.Spot> spot = Landing.room(load.log, load.tow == null ? there : load.middle(), load.points(), load.steep());
        final Optional<Component> no = spot.isEmpty() ? Optional.of(Component.translatable("pollard.carry.no_room")) : HeddleApi.actions().mayTouch(
                new TouchActor.Player(by), by.serverLevel(), BlockPos.containing(spot.get().at()), TouchKind.PLACE, LogKind.ID).reason();
        if (no.isPresent()) by.displayClientMessage(no.get(), true);
        else lay(load, spot.get());
        return true;
    }

    /** They hold it no longer, whether they mean to or not. It never drops as wood, and is never gone. */
    private static void drop(final Load load) {
        // killed by a command, or gone with its chunk, which has saved it lying
        if (load.log.isRemoved()) free(load);
        else lay(load, spot(load));
    }

    /** Where it lies when nobody has asked for a place: where it was, else where they last stood, in the wall if there is no room at all. */
    private static Landing.Spot spot(final Load load) {
        return Landing.room(load.log, load.middle(), load.points(), load.steep()).or(() -> Landing.room(load.log, load.stood, load.points(), 0))
                .orElseGet(() -> Landing.about(load.log.timber().orElseThrow(), load.stood, Landing.ways(load.points()).findFirst().orElseThrow()));
    }

    /** The same for a log that is saved while somebody moves it. */
    static Optional<Landing.Spot> spot(final FelledLog log) {
        return LOADS.values().stream().filter(load -> load.log == log).findFirst().map(Carriers::spot);
    }

    private static void lay(final Load load, final Landing.Spot spot) {
        load.log.lay(spot.timber(), spot.at());
        sound(load.log, PollardSounds.HEAVE, spot.at());
        free(load);
    }

    private static void free(final Load load) {
        LOADS.remove(load.by);
        load.by.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(SLOWED);
    }

    private static void sound(final FelledLog log, final Supplier<SoundEvent> what, final Vec3 at) {
        log.level().playSound(null, at.x, at.y, at.z, what.get(), SoundSource.BLOCKS, 0.8F, 0.8F + 0.2F * log.level().random.nextFloat());
    }

    // ---- on the way ------------------------------------------------------------------------------------------------------

    /** After all levels have ticked: a look at nothing while nobody moves a log. */
    public static void tick(final ServerTickEvent.Post event) {
        if (!LOADS.isEmpty()) List.copyOf(LOADS.values()).forEach(Carriers::tick);
    }

    private static void tick(final Load load) {
        if (!load.log.isRemoved() && able(load.by) && !SmallBodies.tiny(load.by) && load.by.level() == load.log.level() && load.by.position().closerThan(load.was, A_STROKE)) move(load);
        else drop(load);
    }

    /** Whether somebody as they are now can hold a log at all. */
    private static boolean able(final ServerPlayer by) {
        return by.isAlive() && !by.isRemoved() && !by.isSpectator() && !by.isPassenger() && !by.isFallFlying() && !by.isSleeping() && by.getY() >= by.level().getMinBuildHeight();
    }

    /** It comes along. A log whose far end would go where nothing is loaded is let go. */
    private static void move(final Load load) {
        final Vec3 feet = load.by.position();
        if (load.by.onGround()) load.stood = Vec3.atBottomCenterOf(load.by.getOnPos()).with(Direction.Axis.Y, feet.y);
        if (load.tow != null) {
            if (!load.log.loaded(new AABB(load.tow.after(feet).far(), feet))) {
                drop(load);
                return;
            }
            final Tow next = load.tow.pulled(feet, (from, down) -> Landing.ground(load.log, from, down));
            load.pulled += next.far().distanceTo(load.tow.far());
            load.tow = next;
            if (load.pulled > SCRAPE) {
                load.pulled = 0;
                sound(load.log, PollardSounds.DRAG, load.tow.far());
            }
        }
        load.was = feet;
        load.log.carry(load.tow == null ? feet : load.tow.far());
    }

    /** The server stops: all of it is let go before anything is saved. */
    public static void stopping(final ServerStoppingEvent event) {
        List.copyOf(LOADS.values()).forEach(Carriers::drop);
    }

    // ---- the click -------------------------------------------------------------------------------------------------------

    /** A click on a block, by whoever moves a log and sneaks, is for the log and not for what they hold. On both sides, or the client would set down a block for itself. */
    public static void clicked(final PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isSecondaryUseActive()) return;
        if (!(event.getEntity() instanceof ServerPlayer by ? again(by) || put(by, there(event.getHitVec())) : meant(event.getEntity(), false))) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** On top of a block at the point that was clicked, or on the floor before its side. */
    private static Vec3 there(final BlockHitResult hit) {
        return hit.getDirection() == Direction.UP ? hit.getLocation() : Vec3.atBottomCenterOf(hit.getBlockPos().relative(hit.getDirection()));
    }

    /** On a client: whether this click, on a log or on a block, is to take one up or for the one that they move. It looks for that one, for it is asked only by a click. */
    static boolean meant(final Player player, final boolean onLog) {
        if (again(player)) return true;
        final boolean takes = onLog && player.getMainHandItem().isEmpty();
        if (!takes && player.level().getEntitiesOfClass(FelledLog.class, player.getBoundingBox().inflate(NEAR_BY), log -> log.holder() == player).isEmpty()) return false;
        remember(player);
        return true;
    }

    /** Whether this click comes from a button that is still held down after one that took a log up or put it down. It is for nothing then. */
    static boolean again(final Player by) {
        final Integer last = CLICKS.get(by);
        if (last == null || now(by) - last > HELD_DOWN) return false;
        remember(by);
        return true;
    }

    private static void remember(final Player by) {
        CLICKS.put(by, now(by));
    }

    /** In ticks that go on while the game's own time is frozen. */
    private static int now(final Player by) {
        return by.getServer() == null ? by.tickCount : by.getServer().getTickCount();
    }
}
