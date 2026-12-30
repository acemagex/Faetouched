package dev.acemagex.heddle.input;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.SyncChannel;
import dev.acemagex.heddle.api.UnusedUseEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The server's half of the unused right-click (suite/heddle/docs/zone-watches-and-input.md): receives {@code heddle:unused_use}, makes
 * the checks it can, and posts {@link UnusedUseEvent}. Also holds the switches' sync channel. Internal.
 */
public final class UnusedUseService {

    private static final Logger LOG = LogUtils.getLogger();
    /** Vanilla's bound on a use-on's point from the block's centre, per axis (ServerGamePacketListenerImpl.handleUseItemOn). */
    private static final double POINT_LIMIT = 1.0000001;

    private static volatile UnusedUseService instance;

    private final Supplier<InputSettings> settings;
    private final IntSupplier perSecond;
    private final java.util.function.BooleanSupplier allowFakePlayers;
    private final Map<UUID, int[]> counts = new HashMap<>();
    @Nullable
    private SyncChannel<InputSettings> channel;

    public UnusedUseService(final Supplier<InputSettings> settings, final IntSupplier perSecond, final java.util.function.BooleanSupplier allowFakePlayers) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.perSecond = Objects.requireNonNull(perSecond, "perSecond");
        this.allowFakePlayers = Objects.requireNonNull(allowFakePlayers, "allowFakePlayers");
        instance = this;
    }

    /** The running service, for the test world's rows (a headless server has no client to send a report). */
    @Nullable
    public static UnusedUseService instance() {
        return instance;
    }

    public void setChannel(final SyncChannel<InputSettings> channel) {
        this.channel = channel;
    }

    /**
     * The server config was edited while the server runs: the switches go to every client again at once, on the server
     * thread (the config watcher calls from its own), so a live edit needs no /reload or rejoin.
     */
    public void pushSettings() {
        final SyncChannel<InputSettings> c = channel;
        final net.minecraft.server.MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (c != null && server != null) server.execute(() -> c.push(server));
    }

    /** The settings the client holds (the server's, once sent), or the defaults before any arrive. */
    public InputSettings clientSettings() {
        final SyncChannel<InputSettings> c = channel;
        return c == null ? InputSettings.DEFAULT : c.clientValue().orElse(InputSettings.DEFAULT);
    }

    /** The payload handler, on the server's main thread. */
    public void onPayload(final UnusedUsePayload payload, final IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) receive(player, payload, player.getServer() == null ? 0 : player.getServer().getTickCount());
    }

    /**
     * Checks a report and posts the event; answers why it was dropped, or null when it was posted. Public for the test
     * world's rows (a headless server has no client to send one).
     */
    @Nullable
    public String receive(final ServerPlayer player, final UnusedUsePayload p, final int tick) {
        return receive(player, p, tick, settings.get());
    }

    /** As above, checked against the given switches (the test world's rows try both without editing the config). */
    @Nullable
    public String receive(final ServerPlayer player, final UnusedUsePayload p, final int tick, final InputSettings settings) {
        if (player instanceof FakePlayer && !allowFakePlayers.getAsBoolean()) return "a machine's stand-in player";
        if (!player.isAlive()) return "dead";
        if (player.isSpectator()) return "a spectator";
        if (player.containerMenu != player.inventoryMenu) return "a menu is open";
        if (player.isUsingItem()) return "an item is in use";
        if (player.getInventory().selected != p.slot()) return "another hotbar slot";
        final int[] c = counts.computeIfAbsent(player.getUUID(), u -> new int[] {tick / 20, 0});
        if (c[0] != tick / 20) {
            c[0] = tick / 20;
            c[1] = 0;
        }
        if (++c[1] > Math.max(1, perSecond.getAsInt())) return "too many in a second";
        if (settings.neverWhileSneaking() && player.isSecondaryUseActive()) return "sneaking (input.sneaking_at_usable is never)";
        final Vec3 at = p.location();
        if (!Double.isFinite(at.x) || !Double.isFinite(at.y) || !Double.isFinite(at.z)) return "a point that is not a number";
        final HitResult hit;
        switch (p.kind()) {
            case BLOCK -> {
                if (!player.canInteractWithBlock(p.pos(), 1.0)) return "out of reach";
                // vanilla's own bound on a use-on's point (ServerGamePacketListenerImpl.handleUseItemOn): within the block
                final Vec3 off = at.subtract(Vec3.atCenterOf(p.pos()));
                if (Math.abs(off.x) >= POINT_LIMIT || Math.abs(off.y) >= POINT_LIMIT || Math.abs(off.z) >= POINT_LIMIT) return "a point off the block";
                hit = new BlockHitResult(at, p.face(), p.pos(), false);
            }
            case ENTITY -> {
                final Entity e = player.serverLevel().getEntity(p.entityId());
                if (e == null || !player.canInteractWithEntity(e, 1.0)) return "no such entity in reach";
                if (!e.getBoundingBox().inflate(1.0).contains(at)) return "a point off the entity";
                hit = new EntityHitResult(e, at);
            }
            default -> {
                // a miss lies at the end of the client's pick ray (GameRenderer.pick, as long as the larger of the two
                // reaches): no farther than that, and a block's grace
                final double reach = Math.max(player.blockInteractionRange(), player.entityInteractionRange()) + 1.0;
                if (player.getEyePosition().distanceToSqr(at) > reach * reach) return "a point out of reach";
                // the block the point is in, as the game's own miss has it: the report's block is unchecked, and could be anywhere
                hit = BlockHitResult.miss(at, p.face(), BlockPos.containing(at));
            }
        }
        if (p.whileMining() && !settings.whileMining()) return "while mining (input.while_mining is off)";
        // under the test property, one line per report taken, for the author's check by eye (docs/testing.md, section 4)
        if (allowFakePlayers.getAsBoolean()) LOG.info("Heddle: an unused right-click from {} at {} ({}{})", player.getGameProfile().getName(), hit.getType(),
                p.kind() == UnusedUsePayload.Kind.BLOCK ? p.pos().toShortString() : "", p.whileMining() ? ", while mining" : "");
        try {
            NeoForge.EVENT_BUS.post(new UnusedUseEvent(player, hit, p.whileMining(), p.notes()));
        } catch (final RuntimeException e) {
            LOG.error("Heddle: a listener of UnusedUseEvent failed", e);
        }
        return null;
    }

    /** A player left: forget their count. */
    public void forget(final UUID player) {
        counts.remove(player);
    }

}
