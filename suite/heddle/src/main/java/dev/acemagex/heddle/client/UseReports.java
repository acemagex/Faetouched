package dev.acemagex.heddle.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.client.UnusedUseClick;
import dev.acemagex.heddle.api.client.UnusedUseClientHandler;
import dev.acemagex.heddle.input.InputSettings;
import dev.acemagex.heddle.input.UnusedUsePayload;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.blaze3d.platform.InputConstants;
import org.slf4j.Logger;

/**
 * The client's half of the unused right-click (suite/heddle/docs/zone-watches-and-input.md). The game's own right-click
 * runs in {@code Minecraft.startUseItem}; Heddle's mixin calls {@link #head} at its start and {@link #tail} at its last
 * instruction, which only a click that fell through both hands reaches (every return inside the loop is an instruction
 * of its own; the guards at the top jump to the last one too, so {@link #head} notes whether the press passed them).
 *
 * <p><b>A fresh press only:</b> the use key's own input event sets a flag, and the first {@code startUseItem} after it
 * takes the flag whether that call was used, refused or unused; only a call that took it may be reported. A held
 * button's 4-tick repeats, and the second call of a mining press's first tick, find no flag. Client thread. Internal.
 */
public final class UseReports {

    private static final Logger LOG = LogUtils.getLogger();

    private final Supplier<InputSettings> settings;
    private final Map<ResourceLocation, UnusedUseClientHandler> handlers = new LinkedHashMap<>();
    private final Set<ResourceLocation> failed = new HashSet<>();
    private boolean fresh;
    private boolean took;
    private boolean passed;

    /** Since 0.10.0: true while a pick volume that takes use is under the crosshair, so the click is the pick's, never unused. */
    private volatile java.util.function.BooleanSupplier holdBack = () -> false;

    void holdBackWhile(final java.util.function.BooleanSupplier s) {
        holdBack = s;
    }

    UseReports(final Supplier<InputSettings> settings) {
        this.settings = settings;
    }

    void register(final ResourceLocation id, final UnusedUseClientHandler handler) {
        if (handlers.putIfAbsent(id, handler) != null) throw new IllegalStateException("Heddle: a second unused right-click handler " + id);
    }

    /** InputEvent.MouseButton.Pre: the use key bound to a mouse button went down. */
    void onMouse(final InputEvent.MouseButton.Pre e) {
        final Minecraft mc = Minecraft.getInstance();
        if (e.getAction() == InputConstants.PRESS && mc.screen == null && mc.options.keyUse.matchesMouse(e.getButton())) fresh = true;
    }

    /** InputEvent.Key: the use key bound to a keyboard key went down. */
    void onKey(final InputEvent.Key e) {
        final Minecraft mc = Minecraft.getInstance();
        if (e.getAction() == InputConstants.PRESS && mc.screen == null && mc.options.keyUse.matches(e.getKey(), e.getScanCode())) fresh = true;
    }

    /** The press arrived (true once per press); taken by the first call after it. Package-private for tests. */
    boolean take() {
        final boolean f = fresh;
        fresh = false;
        return f;
    }

    void press() {
        fresh = true;
    }

    /** At the start of Minecraft.startUseItem. */
    public void head(final Minecraft mc) {
        took = take();
        if (mc.player == null || mc.gameMode == null) {
            passed = false;
            return;
        }
        final boolean destroying = mc.gameMode.isDestroying();
        passed = !destroying && !mc.player.isHandsBusy();
        // the game ignores a right-click while a block is being broken; with input.while_mining on it is unused
        // ... unless a pick volume taking use is under the crosshair: the click is the pick's (suite/heddle/docs/scenes-picking-and-effects.md)
        if (took && destroying && settings.get().whileMining() && !holdBack.getAsBoolean()) report(mc, true);
    }

    /** At the last instruction of Minecraft.startUseItem. */
    public void tail(final Minecraft mc) {
        final boolean report = passed && took;
        passed = false;
        took = false;
        if (!report || mc.player == null) return;
        if (settings.get().neverWhileSneaking() && mc.player.isSecondaryUseActive()) return;
        report(mc, false);
    }

    private void report(final Minecraft mc, final boolean whileMining) {
        final LocalPlayer player = mc.player;
        if (player == null || mc.getConnection() == null || !mc.getConnection().hasChannel(UnusedUsePayload.TYPE)) return;
        final HitResult hit = mc.hitResult != null ? mc.hitResult : BlockHitResult.miss(player.getEyePosition(), Direction.UP, player.blockPosition());
        final UnusedUseClick click = new UnusedUseClick(player, hit, whileMining);
        final Map<ResourceLocation, Long> notes = NoteCollector.collect(handlers, h -> h.note(click), (handler, message, cause) -> {
            if (!failed.add(handler)) return;
            if (cause != null) LOG.error(message, cause);
            else LOG.warn(message);
        });
        final int slot = player.getInventory().selected;
        final UnusedUsePayload payload;
        if (hit instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) {
            payload = new UnusedUsePayload(UnusedUsePayload.Kind.BLOCK, b.getBlockPos(), b.getDirection(), b.getLocation(), 0, slot, whileMining, notes);
        } else if (hit instanceof EntityHitResult eh && eh.getType() == HitResult.Type.ENTITY) {
            payload = new UnusedUsePayload(UnusedUsePayload.Kind.ENTITY, BlockPos.ZERO, Direction.UP, eh.getLocation(), eh.getEntity().getId(), slot, whileMining, notes);
        } else {
            final Vec3 at = hit.getLocation();
            payload = new UnusedUsePayload(UnusedUsePayload.Kind.MISS, BlockPos.containing(at), Direction.UP, at, 0, slot, whileMining, notes);
        }
        PacketDistributor.sendToServer(payload);
    }
}
