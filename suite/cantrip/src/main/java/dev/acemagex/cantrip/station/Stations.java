package dev.acemagex.cantrip.station;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.ChargeSelector;
import dev.acemagex.cantrip.api.block.BlockHooks;
import dev.acemagex.cantrip.api.block.StaffStandBlock;
import dev.acemagex.cantrip.api.block.WorkshopHooks;
import dev.acemagex.cantrip.api.block.WorkstationBlock;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.ChargeBook;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.PickButton;
import dev.vfyjxf.taffy.style.TaffyPosition;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The workstation [contract 3.8; the sketch of 0.5.0, sections 2 and 3]: what a pack's {@link WorkstationBlock} does, its screen's
 * slots, what is asked at it, what its player is shown, and the filling of a staff at any recharge site [contract 2.7].
 */
public final class Stations {

    private Stations() {
    }

    /** The screen's size and where its slots are, in GUI pixels; the client's half draws the rest round them. */
    public static final int WIDTH = 384;
    public static final int HEIGHT = 236;
    public static final int FACES_X = 106;
    public static final int FACES_Y = 18;
    public static final int FACE_HEIGHT = 32;

    /** The slots' places in the menu. A shift-click goes to the first that takes it, so the bench comes before the other staff. */
    public static final int SLOT_BENCH = 0;
    public static final int SLOT_COMPARE = 1;
    public static final int SLOT_FACES = 2;
    public static final int SLOT_RAW = SLOT_FACES + Loadout.FACES;
    public static final int SLOT_CUT = SLOT_RAW + 1;
    public static final int SLOT_INVENTORY = SLOT_CUT + 1;

    public static final TagKey<Block> RECHARGE_SITES = TagKey.create(Registries.BLOCK, Cantrip.id("recharge_sites"));

    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Cantrip.MOD_ID);
    /** Its blocks are the packs', which join it in {@link #blocks}. */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntity>> ENTITY = ENTITIES.register("workstation", () -> BlockEntityType.Builder.<BlockEntity>of(Stations::behind).build(null));

    private static final DeferredRegister.Blocks TEST_BLOCKS = DeferredRegister.createBlocks(Cantrip.MOD_ID);
    private static final DeferredRegister.Items TEST_ITEMS = DeferredRegister.createItems(Cantrip.MOD_ID);

    public static void register(final IEventBus modBus, final IEventBus bus) {
        ENTITIES.register(modBus);
        if (Cantrip.TEST) {
            TEST_ITEMS.registerItem("test_workstation", p -> new BlockItem(BuiltInRegistries.BLOCK.get(Cantrip.id("test_workstation")), p), new Item.Properties());
            TEST_BLOCKS.registerBlock("test_workstation", WorkstationBlock::new, BlockBehaviour.Properties.of().strength(1));
            TEST_BLOCKS.register(modBus);
            TEST_ITEMS.register(modBus);
        }
        modBus.addListener(BlockEntityTypeAddBlocksEvent.class, Stations::blocks);
        modBus.addListener(RegisterPayloadHandlersEvent.class, Stations::messages);
        bus.addListener(ServerTickEvent.Post.class, e -> e.getServer().getPlayerList().getPlayers().forEach(Stations::look));
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, Stations::site);
        BlockHooks.install(new Hooks());
    }

    /** Behind a block that was saved as a workstation: it may be a stand by now ({@link StaffStandBlock#takesOver}), and the game drops what doesn't fit its block. */
    private static BlockEntity behind(final BlockPos pos, final BlockState state) {
        return state.getBlock() instanceof StaffStandBlock stand ? WorkshopHooks.get().entity(stand, pos, state) : new StationEntity(pos, state);
    }

    private static void blocks(final BlockEntityTypeAddBlocksEvent e) {
        final Block[] all = BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof WorkstationBlock).toArray(Block[]::new);
        if (all.length > 0) e.modify(ENTITY.get(), all);
    }

    // ---- the screen's frame -------------------------------------------------------------------------------------------------

    /** Makes the screen's root, which draws all but the slots; set by the client's half as it loads. */
    private static volatile Supplier<UIElement> roots = UIElement::new;
    private static volatile Consumer<StationView> shown = v -> { };

    public static void client(final Supplier<UIElement> root, final Consumer<StationView> show) {
        roots = root;
        shown = show;
    }

    private static ItemSlot slot(final UIElement root, final Slot slot, final int x, final int y) {
        final ItemSlot s = new ItemSlot(slot);
        s.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y));
        root.addChild(s);
        return s;
    }

    /** Both sides make the same slots in the same order: a slot is known by its number. */
    private static ModularUI screen(final BlockUIMenuType.BlockUIHolder holder) {
        final Player player = holder.player;
        final boolean client = player.level().isClientSide();
        // In single player both sides are made in one program, and the hook is there for both.
        final UIElement root = client ? roots.get() : new UIElement();
        root.layout(l -> l.width(WIDTH).height(HEIGHT));
        final StationEntity station = !client && player.level().getBlockEntity(holder.pos) instanceof StationEntity e ? e : null;
        final Container of = station != null ? station.stacks() : new SimpleContainer(StationEntity.SIZE);
        slot(root, new StationSlots.Staff(of, StationEntity.BENCH), 9, 18);
        slot(root, new StationSlots.Staff(of, StationEntity.COMPARE), 9, 39);
        for (int i = 0; i < Loadout.FACES; i++) slot(root, new StationSlots.Face(of, StationEntity.BENCH, i), FACES_X + 8, FACES_Y + 6 + FACE_HEIGHT * i);
        slot(root, new StationSlots.Raw(of, StationEntity.RAW, client ? StationSlots.rawAsSent(Stations::sent) : s -> Cutting.type(Cantrip.definitions(), s).isPresent()), 9, 75);
        slot(root, station != null && player instanceof ServerPlayer p ? new StationSlots.Cut(new StationSession(p, station), of, StationEntity.RAW) : new StationSlots.CutShown(new SimpleContainer(1)), 79, 75);
        final Inventory inv = player.getInventory();
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) slot(root, new Slot(inv, 9 + row * 9 + col, 0, 0), 214 + col * 18, 152 + row * 18);
        for (int col = 0; col < 9; col++) slot(root, new Slot(inv, col, 0, 0), 214 + col * 18, 210);
        return new ModularUI(UI.of(root), player);
    }

    private static PartsValue sent() {
        return CantripItems.sentParts();
    }

    private static final class Hooks implements BlockHooks {
        @Override
        public InteractionResult use(final Level level, final BlockPos pos, final Player player) {
            if (claimed(player)) return InteractionResult.PASS;                               // a stint's place is the stint's
            if (!(player instanceof ServerPlayer p)) return InteractionResult.sidedSuccess(level.isClientSide());
            if (inHand(p)) fill(p);
            BlockUIMenuType.openUI(p, pos);
            return InteractionResult.CONSUME;
        }

        @Override
        public BlockEntity entity(final BlockPos pos, final BlockState state) {
            return new StationEntity(pos, state);
        }

        @Override
        public void removed(final Level level, final BlockPos pos) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StationEntity e) e.drop(level);
        }

        @Override
        public ModularUI screen(final BlockUIMenuType.BlockUIHolder holder) {
            return Stations.screen(holder);
        }

        /** The server's word: this very station, and within reach. A client's menu is closed by the server. */
        @Override
        public boolean stillValid(final BlockUIMenuType.BlockUIHolder holder) {
            if (holder.player.level().isClientSide()) return true;
            return holder.player.containerMenu.slots.size() > SLOT_CUT && holder.player.containerMenu.slots.get(SLOT_CUT) instanceof StationSlots.Cut c
                    ? Container.stillValidBlockEntity(c.session.station, holder.player)
                    : holder.player.level().getBlockEntity(holder.pos) instanceof StationEntity e && Container.stillValidBlockEntity(e, holder.player);
        }
    }

    // ---- what is asked and shown --------------------------------------------------------------------------------------------

    private static void messages(final RegisterPayloadHandlersEvent e) {
        final PayloadRegistrar r = e.registrar("4");
        r.playToServer(StationRequest.TYPE, StationRequest.CODEC, (m, c) -> { if (c.player() instanceof ServerPlayer p) request(p, m); });
        r.playToClient(StationView.TYPE, StationView.CODEC, (m, c) -> shown.accept(m));
    }

    private static Optional<StationSession> session(final ServerPlayer p) {
        final AbstractContainerMenu menu = p.containerMenu;
        return menu.slots.size() > SLOT_CUT && menu.slots.get(SLOT_CUT) instanceof StationSlots.Cut c ? Optional.of(c.session) : Optional.empty();
    }

    public static void request(final ServerPlayer p, final StationRequest m) {
        if (p.isSpectator() || p.containerMenu.containerId != m.container() || !p.containerMenu.stillValid(p)) return;
        session(p).ifPresent(s -> {
            final SimpleContainer stacks = s.station.stacks();
            switch (m.act()) {
                case CHOOSE -> s.choose(m.spell());
                case ATTUNE -> {
                    if (CantripItems.attune(p, stacks.getItem(StationEntity.BENCH))) stacks.setChanged();
                }
                case TRADE -> {
                    final ItemStack bench = stacks.getItem(StationEntity.BENCH);
                    stacks.setItem(StationEntity.BENCH, stacks.getItem(StationEntity.COMPARE));
                    stacks.setItem(StationEntity.COMPARE, bench);
                }
            }
        });
    }

    private static void look(final ServerPlayer p) {
        session(p).flatMap(s -> s.look(p.containerMenu)).ifPresent(v -> PacketDistributor.sendToPlayer(p, v));
    }

    // ---- a recharge site [contract 2.7] -------------------------------------------------------------------------------------

    private static boolean claimed(final Player player) {
        return HeddleApi.inputClaims().under(player, PickButton.USE).filter(c -> c.outranks(InputClaims.SPELL_BAND)).isPresent();
    }

    /** Whether the player's own staff is in either hand: asked on both sides. */
    private static boolean inHand(final Player player) {
        final var mine = CantripItems.CASTER.get(player).staff();
        if (mine.isEmpty()) return false;
        for (final InteractionHand h : InteractionHand.values()) {
            final StaffData d = player.getItemInHand(h).get(CantripItems.STAFF.get());
            if (d != null && d.id().equals(mine)) return true;
        }
        return false;
    }

    /** A pack's shrine: the click is used up on both sides, or the staff would cast at it as well. */
    private static void site(final PlayerInteractEvent.RightClickBlock e) {
        final Player player = e.getEntity();
        final BlockState state = e.getLevel().getBlockState(e.getPos());
        if (!state.is(RECHARGE_SITES) || state.getBlock() instanceof WorkstationBlock || player.isSecondaryUseActive() || player.isSpectator() || !inHand(player) || claimed(player)) return;
        if (player instanceof ServerPlayer p && e.getHand() == InteractionHand.MAIN_HAND) fill(p);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
        e.setCanceled(true);
    }

    public static int spent(final ChargeBook book) {
        return book.state().values().stream().mapToInt(ChargeBook.SpellState::spent).sum();
    }

    private static void fill(final ServerPlayer p) {
        if (refill(p)) p.displayClientMessage(Component.translatable("cantrip.filled"), true);
    }

    /** Fills the player's own staff as every recharge site does; whether anything was spent of it. */
    public static boolean refill(final ServerPlayer p) {
        Cantrip.staves().look(p);
        final int before = spent(Cantrip.staves().of(p.getUUID()));
        Cantrip.worlds().at(p.serverLevel()).battle().restore(p.getUUID(), Battle.Avenue.SITE, ChargeSelector.ALL, OptionalInt.empty());
        Cantrip.staves().write(p);
        return spent(Cantrip.staves().of(p.getUUID())) < before;
    }
}
