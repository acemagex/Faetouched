package dev.acemagex.stint.link;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.block.LinkBoardBlock;
import dev.acemagex.stint.api.block.LinkBoardHooks;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.work.HalfWorked;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Boards as a whole (0.29.0, docs/linking.md): what is registered for them (the blocks and items are the packs'), what is written on rings not yet a
 * sheet, and laying down and lifting off.
 */
public final class LinkBoards implements LinkBoardHooks {

    public static final String NAME = "links";
    private static final ResourceLocation ASKER = ResourceLocation.fromNamespaceAndPath("stint", "link_board");

    private static DeferredHolder<DataComponentType<?>, DataComponentType<Links>> links;
    private static DeferredHolder<BlockEntityType<?>, BlockEntityType<LinkBoardEntity>> type;

    /** The {@code stint:links} component: how many links of how many are closed. Rings without it have none. */
    public record Links(int done, int total) {
        private static final Codec<Links> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("done").forGetter(Links::done),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("total").forGetter(Links::total)).apply(i, Links::new));
        private static final StreamCodec<io.netty.buffer.ByteBuf, Links> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Links::done, ByteBufCodecs.VAR_INT, Links::total, Links::new);
        static final Links NONE = new Links(0, 1);

        /** The same share of a sheet of so many links, were its size changed since; never all, for a finished sheet is another item. */
        public int in(final int now) {
            final long d = now == total ? done : (long) done * now / total;
            return (int) Math.max(0, Math.min(now - 1, d));
        }
    }

    private LinkBoards() {
    }

    public static void register(final IEventBus modBus) {
        final DeferredRegister.DataComponents components = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, "stint");
        links = components.registerComponentType(NAME, b -> b.persistent(Links.CODEC).networkSynchronized(Links.STREAM_CODEC));
        components.register(modBus);
        final DeferredRegister<BlockEntityType<?>> types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "stint");
        type = types.register("link_board", () -> BlockEntityType.Builder.of(LinkBoardEntity::new).build(null));
        types.register(modBus);
        modBus.addListener(BlockEntityTypeAddBlocksEvent.class, e -> {
            final Block[] all = BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof LinkBoardBlock).toArray(Block[]::new);
            if (all.length > 0) e.modify(type.get(), all);
        });
        LinkBoardHooks.install(new LinkBoards());
    }

    static BlockEntityType<LinkBoardEntity> type() {
        return type.get();
    }

    public static Links links(final ItemStack stack) {
        return stack.getOrDefault(links.get(), Links.NONE);
    }

    /** Rings with no link closed carry nothing, so they stack with fresh ones. */
    static void write(final ItemStack stack, final Links now) {
        if (now.done() <= 0) stack.remove(links.get());
        else stack.set(links.get(), now);
    }

    /** What a target file's sequence has linked: its first {@code stint:link} step's settings. */
    static Optional<LinkPlan> plan(final StintData data, final ResourceLocation target) {
        if (data == null) return Optional.empty();
        return data.target(target).flatMap(t -> data.sequence(t.sequence())).stream().flatMap(s -> s.steps().stream()).map(StepDef::settings)
                .flatMap(s -> s instanceof LinkPlan p ? Stream.of(p) : Stream.empty()).findFirst();
    }

    @Override
    public BlockEntity entity(final BlockPos pos, final BlockState state) {
        return new LinkBoardEntity(pos, state);
    }

    @Override
    public void used(final ItemStack held, final Level level, final BlockPos pos, final Player player) {
        if (!(player instanceof ServerPlayer p) || !(level.getBlockEntity(pos) instanceof LinkBoardEntity board)) return;
        final LinkPlan plan = board.plan().orElse(null);
        if (plan == null) {
            say(p, Component.translatable("stint.link.no_plan"));
        } else if (!board.held().isEmpty()) {
            if (!board.unfinished()) say(p, Component.translatable("stint.link.lift"));
        } else if (!held.is(plan.rings()) && !held.is(plan.sheet())) {
            say(p, Component.translatable("stint.link.lay", plan.rings().getDescription()));
        } else if (may(p, pos, TouchKind.INSERT)) {
            board.lay(held.consumeAndReturn(1, p));
        }
    }

    @Override
    public void gone(final Level level, final BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof LinkBoardEntity board) || board.held().isEmpty()) return;
        final ItemStack out = board.held();
        board.lay(ItemStack.EMPTY);
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), out);
        // whatever took the board may have asked no guard, so the stint on it is looked at from here
        if (level instanceof ServerLevel server && Stint.engine() != null) Stint.engine().recheckAt(server, pos);
    }

    /** The click that lifts, in the event for {@link HalfWorked#onRightClick}'s reason: the game skips the block's own use when a sneaking player's off hand is full. */
    public static void onRightClick(final PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !HalfWorked.lifting(e.getEntity())) return;
        if (!(e.getLevel().getBlockEntity(e.getPos()) instanceof LinkBoardEntity board) || board.held().isEmpty()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getEntity() instanceof ServerPlayer p) lift(p, board);
    }

    /** Lifts what lies there into the player's hand, as far linked as it is; false when they may not. Its stint, if one is under way, ends (server). */
    public static boolean lift(final ServerPlayer player, final LinkBoardEntity board) {
        final BlockPos pos = board.getBlockPos();
        final Engine engine = Stint.engine();
        if (engine == null || board.held().isEmpty()) return false;
        if (!may(player, pos, TouchKind.EXTRACT)) return false;
        final ItemStack out = board.held();
        board.lay(ItemStack.EMPTY);
        engine.lifted(player.serverLevel(), pos, player);
        if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, out);
        else Engine.giveTo(player, out);
        return true;
    }

    private static boolean may(final ServerPlayer player, final BlockPos pos, final TouchKind kind) {
        final Verdict v = HeddleApi.actions().mayTouch(new TouchActor.Player(player), player.serverLevel(), pos, kind, ASKER);
        v.reason().ifPresent(why -> say(player, why));
        return v.passed();
    }

    private static void say(final ServerPlayer player, final Component line) {
        player.displayClientMessage(line, true);
    }
}
