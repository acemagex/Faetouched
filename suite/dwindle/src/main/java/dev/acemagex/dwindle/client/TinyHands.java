package dev.acemagex.dwindle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.dwindle.cells.Kinds;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.hands.Hands;
import dev.acemagex.dwindle.hands.Heap;
import dev.acemagex.dwindle.hands.Pile;
import dev.acemagex.dwindle.hands.Pouch;
import dev.acemagex.dwindle.net.ChooseMessage;
import dev.acemagex.dwindle.net.TakeMessage;
import dev.acemagex.heddle.api.SmallBodies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** What a tiny hand does on the player's own computer: which tiny block the button is held on, the wheel over a pouch, and how heaps look. */
final class TinyHands {

    /** Where the small ones of a heap lie in its picture, and how large each is. */
    private static final float[][] LIE = {{0.02f, 0, 0.1f}, {0.5f, 0, 0.02f}, {0.34f, 0, 0.52f}, {0.28f, 0.46f, 0.24f}};
    private static final float EACH = 0.46f;
    /** Four figures fit into a slot at this size. */
    private static final float FIGURES = 0.6f;
    private static final int SLOT = 16;

    private static BlockPos on = BlockPos.ZERO;
    private static int spot = -1;
    private static int since;
    private static int last;

    private TinyHands() {
    }

    static void register(final IEventBus modBus, final IEventBus game) {
        game.addListener(LeftClickBlock.class, TinyHands::holds);
        game.addListener(InputEvent.MouseScrollingEvent.class, TinyHands::turns);
        modBus.addListener(RegisterClientExtensionsEvent.class, e -> e.registerItem(new Picture(), Heap.ITEM.get()));
        modBus.addListener(RegisterItemDecorationsEvent.class, e -> {
            e.register(Heap.ITEM, (gui, font, stack, x, y) -> count(gui, font, Heap.in(stack), x, y));
            e.register(Pouch.ITEM, (gui, font, stack, x, y) -> count(gui, font, Pouch.chosen(stack), x, y));
        });
    }

    /** The game knows only the real block that one digs at, and here it is a tiny one in it, or a pixel of it: held for a moment, that comes off. */
    private static void holds(final LeftClickBlock e) {
        final Player player = e.getEntity();
        final Minecraft mc = Minecraft.getInstance();
        if (!e.getLevel().isClientSide || player != mc.player || !SmallBodies.tiny(player) || !takes(e.getLevel(), e.getPos())) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || !hit.getBlockPos().equals(e.getPos())) return;
        final int now = TinyBlock.at(TinyBlock.in(e.getLevel(), e.getPos()), hit);
        if (player.isCreative()) {
            // the game itself waits between two clicks there
            if (e.getAction() == LeftClickBlock.Action.START) PacketDistributor.sendToServer(new TakeMessage(e.getPos(), now));
            return;
        }
        if (e.getAction() != LeftClickBlock.Action.CLIENT_HOLD) return;
        final int tick = player.tickCount;
        if (now != spot || !e.getPos().equals(on) || tick - last > 1 || tick < last) since = tick;
        on = e.getPos();
        spot = now;
        last = tick;
        if (tick - since < Hands.HELD) return;
        since = tick;
        PacketDistributor.sendToServer(new TakeMessage(on, spot));
    }

    /** Whether tiny hands take single ones out of this real block, or pixels off it. */
    static boolean takes(final Level level, final BlockPos pos) {
        final BlockState s = level.getBlockState(pos);
        return s.is(TinyBlockEntity.BLOCK.get()) || Kinds.carved(level, pos, s);
    }

    /** Sneaking, with the pouch in the hand. */
    private static void turns(final InputEvent.MouseScrollingEvent e) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !mc.player.isShiftKeyDown() || e.getScrollDeltaY() == 0) return;
        // in the other hand of somebody large it does nothing, and the wheel stays the hotbar's
        if (Pouch.chosen(mc.player.getMainHandItem()) == null && (!SmallBodies.tiny(mc.player) || Pouch.chosen(mc.player.getOffhandItem()) == null)) return;
        e.setCanceled(true);
        // as on the hotbar: down is the next one
        PacketDistributor.sendToServer(new ChooseMessage(e.getScrollDeltaY() < 0));
    }

    private static boolean count(final GuiGraphics gui, final Font font, @Nullable final Pile pile, final int x, final int y) {
        if (pile == null) return false;
        final String says = pile.count() < 100_000 ? Integer.toString(pile.count()) : pile.count() / 1000 + "k";
        final PoseStack pose = gui.pose();
        pose.pushPose();
        pose.translate(x + SLOT, y + SLOT, 200);
        pose.scale(FIGURES, FIGURES, 1);
        gui.drawString(font, says, -font.width(says), -font.lineHeight + 1, 0xFFFFFF, true);
        pose.popPose();
        return true;
    }

    /** A few small ones of what the heap is of, each as the game draws it in a hand. */
    private static final class Picture implements IClientItemExtensions {
        private BlockEntityWithoutLevelRenderer draws;

        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (draws == null) {
                final Minecraft mc = Minecraft.getInstance();
                draws = new BlockEntityWithoutLevelRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()) {
                    @Override
                    public void renderByItem(final ItemStack stack, final ItemDisplayContext where, final PoseStack pose, final MultiBufferSource buffers, final int light, final int overlay) {
                        final Pile pile = Heap.in(stack);
                        final ItemStack one = pile == null ? ItemStack.EMPTY : Pile.item(pile.kind()).map(ItemStack::new).orElse(ItemStack.EMPTY);
                        if (one.isEmpty()) return;
                        for (int i = 0; i < Math.min(LIE.length, pile.count()); i++) {
                            pose.pushPose();
                            pose.translate(LIE[i][0] + EACH / 2, LIE[i][1] + EACH / 2, LIE[i][2] + EACH / 2);
                            pose.scale(EACH, EACH, EACH);
                            mc.getItemRenderer().renderStatic(one, ItemDisplayContext.NONE, light, overlay, pose, buffers, mc.level, 0);
                            pose.popPose();
                        }
                    }
                };
            }
            return draws;
        }
    }
}
