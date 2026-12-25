package dev.acemagex.trellis.client;

import dev.acemagex.trellis.core.world.GardeningTool;
import dev.acemagex.trellis.core.world.Pressed;
import dev.acemagex.trellis.core.world.TileBlocks;
import dev.acemagex.trellis.core.world.TrellisRegistry;
import dev.acemagex.trellis.wiring.client.GardenViews;
import dev.acemagex.trellis.wiring.client.RingPress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A gardener's right button on their own garden, the gardening tool in hand: the game's click is taken away, and the
 * server is told what the press was once that is known ({@link Press}). Anywhere else the click goes its usual way, one
 * that joins a garden included, but once for each press: the game's repeats would answer the ring that click opened, work
 * the plant it set, stake a plot of one block, or pass over the mode it chose. While a ring of choices is open Helve takes the button first, and
 * nothing comes here.
 */
final class PressInput {

    private final Press<BlockPos> press = new Press<>();
    private final Repeats repeats = new Repeats();
    /** The click the game is making began a press. It asks for the main hand first, then for the other. */
    private boolean anew;
    /** The button came down on something else and is still down: moved onto the garden it does nothing there. */
    private boolean elsewhere;

    static void register() {
        final PressInput i = new PressInput();
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, i::clicked);
        // after Helve, which may have used the press in this very tick
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ClientTickEvent.Post.class, e -> i.tick());
    }

    private void clicked(final InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isUseItem()) return;
        final Minecraft mc = Minecraft.getInstance();
        if (e.getHand() == InteractionHand.MAIN_HAND) {
            anew = repeats.anew();
            final BlockPos at = aimed(mc);
            if (at != null || press.down()) {
                nothing(e);
                if (at != null && !elsewhere) press.clicked(at).ifPresent(PressInput::send);
                return;
            }
            elsewhere = true;
        }
        if (!anew && works(mc, e.getHand())) nothing(e);
    }

    private static void nothing(final InputEvent.InteractionKeyMappingTriggered e) {
        e.setCanceled(true);
        e.setSwingHand(false);
    }

    /** The tool in this hand would do something with the click. */
    private static boolean works(final Minecraft mc, final InteractionHand hand) {
        if (mc.player == null || mc.level == null || !(mc.player.getItemInHand(hand).getItem() instanceof GardeningTool)) return false;
        final BlockPos at = mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
        return Repeats.works(at != null, at != null && GardeningTool.works(mc.level.getBlockState(at)), mc.player.isShiftKeyDown());
    }

    /** The tile of the player's own garden in sight, the tool in hand; null for anything else. */
    private static BlockPos aimed(final Minecraft mc) {
        final LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !GardeningTool.inHand(player)) return null;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        final BlockPos at = hit.getBlockPos();
        final BlockState s = mc.level.getBlockState(at);
        if (!TrellisRegistry.isTile(s.getBlock()) || !s.getValue(TileBlocks.HELD)) return null;
        return GardenViews.holds(player.getUUID(), mc.level.dimension(), at) ? at : null;
    }

    private void tick() {
        final Minecraft mc = Minecraft.getInstance();
        final boolean down = mc.options.keyUse.isDown();
        if (!down) elsewhere = false;
        repeats.tick(down);
        if (!press.down()) return;
        if (mc.player == null || mc.screen != null || !GardeningTool.inHand(mc.player) || RingPress.taken()) {
            press.forget();
            elsewhere = down;
            return;
        }
        press.tick(down).forEach(PressInput::send);
    }

    private static void send(final Press.Done<BlockPos> done) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        if (!done.held()) player.swing(InteractionHand.MAIN_HAND);
        PacketDistributor.sendToServer(new Pressed(done.at(), done.held()));
    }
}
