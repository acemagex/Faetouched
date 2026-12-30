package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.block.StaffStandBlock;
import dev.acemagex.cantrip.api.block.WorkshopBlock;
import dev.acemagex.cantrip.api.block.WorkshopHooks;
import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.PickButton;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The staff workshop: blocks worked by hand in the world, one for each job. What a pack's {@link WorkshopBlock}s do. */
public final class Workshop {

    private Workshop() {
    }

    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Cantrip.MOD_ID);
    /** Its blocks are the packs', which join it in {@link #blocks}. */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StandEntity>> STAND = ENTITIES.register("staff_stand", () -> BlockEntityType.Builder.of(StandEntity::new).build(null));

    private static final DeferredRegister.Blocks TEST_BLOCKS = DeferredRegister.createBlocks(Cantrip.MOD_ID);
    private static final DeferredRegister.Items TEST_ITEMS = DeferredRegister.createItems(Cantrip.MOD_ID);

    public static void register(final IEventBus modBus, final IEventBus bus) {
        ENTITIES.register(modBus);
        if (Cantrip.TEST) {
            TEST_ITEMS.registerItem("test_staff_stand", p -> new BlockItem(BuiltInRegistries.BLOCK.get(Cantrip.id("test_staff_stand")), p), new Item.Properties());
            TEST_BLOCKS.registerBlock("test_staff_stand", StaffStandBlock::new, BlockBehaviour.Properties.of().strength(1));
            TEST_BLOCKS.register(modBus);
            TEST_ITEMS.register(modBus);
        }
        modBus.addListener(BlockEntityTypeAddBlocksEvent.class, Workshop::blocks);
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, Workshop::sneaking);
        bus.addListener(ServerTickEvent.Post.class, e -> Sight.tick(e.getServer()));
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> Sight.left(e.getEntity().getUUID()));
        bus.addListener(ServerStoppedEvent.class, e -> {
            Sight.clear();
            StandEntity.clear();
        });
        WorkshopHooks.install(new Hooks());
    }

    private static void blocks(final BlockEntityTypeAddBlocksEvent e) {
        final Block[] stands = BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof StaffStandBlock).toArray(Block[]::new);
        if (stands.length > 0) e.modify(STAND.get(), stands);
    }

    /** The game passes a block over for one who sneaks with something in a hand, and the staff there would cast at it. */
    private static void sneaking(final PlayerInteractEvent.RightClickBlock e) {
        final Player player = e.getEntity();
        if (!player.isSecondaryUseActive() || !e.getUseBlock().isDefault() || !(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof WorkshopBlock)) return;
        for (final InteractionHand hand : InteractionHand.values()) if (player.getItemInHand(hand).getItem() instanceof StaffItem) e.setUseBlock(TriState.TRUE);
    }

    private static final class Hooks implements WorkshopHooks {
        @Override
        public BlockEntity entity(final WorkshopBlock block, final BlockPos pos, final BlockState state) {
            return new StandEntity(pos, state);
        }

        /** A stint's place is the stint's; any other click stays with the block, or the staff in the hand would cast. A machine's hand does nothing here, as at the parts. */
        @Override
        public boolean click(final Level level, final BlockPos pos, final Player player) {
            if (HeddleApi.inputClaims().under(player, PickButton.USE).filter(c -> c.outranks(InputClaims.SPELL_BAND)).isPresent()) return false;
            if (player instanceof ServerPlayer p && !(p instanceof FakePlayer) && !p.isSpectator() && level.getBlockEntity(pos) instanceof WorkshopEntity e) e.clicked(p);
            return true;
        }

        @Override
        public void removed(final Level level, final BlockPos pos) {
            if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof WorkshopEntity e)) return;
            e.fall().forEach(s -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), s));
        }
    }
}
