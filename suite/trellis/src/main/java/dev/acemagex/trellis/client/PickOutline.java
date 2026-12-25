package dev.acemagex.trellis.client;

import dev.acemagex.heddle.api.BlockFace;
import dev.acemagex.heddle.api.client.BlockOutline;
import dev.acemagex.heddle.api.client.FaceOutline;
import dev.acemagex.heddle.api.client.FaceOutlineHandle;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.OutlineHandle;
import dev.acemagex.heddle.api.client.OutlineWidth;
import dev.acemagex.trellis.core.world.GardeningTool;
import dev.acemagex.trellis.core.world.Picked;
import dev.acemagex.trellis.core.world.TileBlocks;
import dev.acemagex.trellis.core.world.TrellisRegistry;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Between the two clicks of a plot's corners, or of the brush or the trowel: the first clicked block outlined, and for
 * corners the plot they would make with the block in sight, green where it may be staked and red with the reason where
 * not. The rule is the server's own, asked of the blocks this client has. While the tool is in hand. Client thread.
 */
final class PickOutline {

    private static final int FIRST = 0xFFFFE9A8;
    private static final int MAY = 0xFF7BE36B;
    private static final int NOT = 0xFFFF6060;
    /** The ground may change under a plot while its corner is held: looked at again this often, in ticks. */
    private static final int AGAIN = 10;

    private Picked picked = Picked.NOTHING;
    private long until;
    private ClientLevel level;
    private OutlineHandle first;
    private FaceOutlineHandle plot;
    private BlockPos aimed;
    private long lookedAt;
    /** What the plot's outline shows now. */
    private Set<BlockFace> faces = Set.of();
    private boolean may;
    private String said = "";

    static void register() {
        final PickOutline o = new PickOutline();
        Picked.onClient(o::told);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> o.tick());
    }

    private void told(final Picked p) {
        hide();
        final Minecraft mc = Minecraft.getInstance();
        picked = p;
        level = p.pos().isEmpty() ? null : mc.level;
        until = level == null ? 0 : level.getGameTime() + p.ticks();
    }

    private void tick() {
        if (picked.pos().isEmpty()) return;
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer player = mc.player;
        if (player == null || mc.level != level || level.getGameTime() > until) {
            hide();
            picked = Picked.NOTHING;
            level = null;
            return;
        }
        if (!(player.getMainHandItem().getItem() instanceof GardeningTool) && !(player.getOffhandItem().getItem() instanceof GardeningTool)) {
            hide();
            return;
        }
        final BlockPos from = picked.pos().get();
        if (first == null || !first.shown()) first = HeddleClientApi.outlines().show(new BlockOutline(from, FIRST, OutlineWidth.MEDIUM, true));
        if (!picked.corner()) return;
        final BlockPos at = mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
        // a click on a running garden works it: no corner there
        if (at == null || held(at)) {
            hidePlot();
            return;
        }
        final long now = level.getGameTime();
        if (at.equals(aimed) && now - lookedAt < AGAIN) return;
        aimed = at;
        lookedAt = now;
        show(player, from, at);
    }

    private boolean held(final BlockPos at) {
        final BlockState s = level.getBlockState(at);
        return TrellisRegistry.isTile(s.getBlock()) && s.getValue(TileBlocks.HELD);
    }

    private void show(final LocalPlayer player, final BlockPos from, final BlockPos at) {
        final String why = GardeningTool.stakeProblem(level, from, at);
        final int w = Math.abs(from.getX() - at.getX()) + 1;
        final int d = Math.abs(from.getZ() - at.getZ()) + 1;
        final Set<BlockFace> now = new HashSet<>();
        // a rectangle past the largest plot is not looked over: only its reason is given
        if (GardeningTool.withinSize(w, d)) for (final BlockPos g : GardeningTool.grounds(level, from, at)) now.add(new BlockFace(g, Direction.UP));
        // the same ground looked at again keeps its outline
        if (plot == null || !plot.shown() || may != (why == null) || !faces.equals(now)) {
            if (plot != null) plot.remove();
            faces = now;
            may = why == null;
            plot = now.isEmpty() ? null : HeddleClientApi.outlines().showFaces(new FaceOutline(now, may ? MAY : NOT, OutlineWidth.MEDIUM, true, false));
        }
        final String say = w + " " + d + " " + why;
        if (say.equals(said)) return;
        said = say;
        player.displayClientMessage(why == null ? Component.translatable("trellis.stake.fits", w, d) : Component.translatable("trellis.stake.not", w, d, Component.translatable(why)), true);
    }

    private void hide() {
        if (first != null) first.remove();
        first = null;
        hidePlot();
    }

    private void hidePlot() {
        if (plot != null) plot.remove();
        plot = null;
        aimed = null;
        said = "";
    }
}
