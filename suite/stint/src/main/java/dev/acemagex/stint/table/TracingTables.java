package dev.acemagex.stint.table;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.api.Traced;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.step.TraceStep;
import dev.acemagex.stint.work.HalfWorked;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Tracing tables as a whole (0.31.0, docs/tracing-table.md): what is registered for them, and what players do at one: setting a piece
 * on, turning it, going round it, lifting it off. A stint there is one side's; each of these ends it, its line kept on the piece.
 */
public final class TracingTables {

    public static final String NAME = "tracing_table";
    /** How long a quarter turn is shown: the line of the side that comes up waits for it. */
    public static final int TURN_TICKS = 6;
    private static final ResourceLocation ASKER = ResourceLocation.fromNamespaceAndPath("stint", NAME);
    /** How much farther than they can reach a block a player may be from the table they turn a piece on with a key. */
    private static final double SLACK = 2;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Stint.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Stint.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Stint.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Stint.MOD_ID);

    public static final DeferredBlock<TracingTableBlock> BLOCK = BLOCKS.register(NAME, () -> new TracingTableBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).ignitedByLava().noOcclusion()));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TracingTableEntity>> TYPE = TYPES.register(NAME,
            () -> BlockEntityType.Builder.of(TracingTableEntity::new, BLOCK.get()).build(null));
    private static final DeferredHolder<DataComponentType<?>, DataComponentType<HalfTraced>> HALF_TRACED = COMPONENTS.registerComponentType("half_traced",
            b -> b.persistent(HalfTraced.CODEC).networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(HalfTraced.CODEC)));

    /** A turned piece whose next side lights up for a player once the turn is seen. Server thread. */
    private record Next(ResourceKey<Level> dimension, BlockPos pos, UUID player, long at) { }

    private static final List<Next> NEXT = new ArrayList<>();

    private TracingTables() {
    }

    public static void register(final IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TYPES.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(ITEM);
        });
    }

    static BlockEntityType<TracingTableEntity> type() {
        return TYPE.get();
    }

    /** The table at a place, with something on it. */
    public static Optional<TracingTableEntity> at(final BlockGetter level, final BlockPos pos) {
        return level.getBlockEntity(pos) instanceof TracingTableEntity t && !t.held().isEmpty() ? Optional.of(t) : Optional.empty();
    }

    /** The lines begun on a piece and not finished. */
    public static HalfTraced halfTraced(final ItemStack stack) {
        return stack.getOrDefault(HALF_TRACED.get(), HalfTraced.NONE);
    }

    private static void write(final ItemStack stack, final HalfTraced now) {
        if (now.lines().isEmpty()) stack.remove(HALF_TRACED.get());
        else stack.set(HALF_TRACED.get(), now);
    }

    // ---- what players do -------------------------------------------------------------------------------------------

    /** The table itself was used: sets on what is in the hand, or goes to work on what lies there. */
    static void used(final ItemStack held, final Level level, final BlockPos pos, final Player player) {
        if (!(player instanceof ServerPlayer p) || !(level.getBlockEntity(pos) instanceof TracingTableEntity table)) return;
        if (!table.held().isEmpty()) {
            work(p, table);
            return;
        }
        final PieceShape shape = PieceFiles.shape(held).orElse(null);
        if (held.isEmpty()) say(p, Component.translatable("stint.table.empty"));
        else if (shape == null) say(p, Component.translatable("stint.table.not_this", held.getHoverName()));
        else if (!room(level, table.middle(shape), shape)) say(p, Component.translatable("stint.table.no_room"));
        else if (may(p, pos, TouchKind.INSERT)) {
            table.set(held.consumeAndReturn(1, p), from(p, pos));
            sound(level, pos, SoundEvents.WOOD_PLACE);
            begin(p, table, true);
        }
    }

    private static boolean room(final Level level, final Vec3 middle, final PieceShape shape) {
        final Vec3 half = shape.middle().scale(0.95);
        return !level.getBlockCollisions(null, new AABB(middle.subtract(half), middle.add(half))).iterator().hasNext();
    }

    /** What lies there was clicked: whoever comes to it from another side has that side before them from now on. */
    static void work(final ServerPlayer player, final TracingTableEntity table) {
        final Direction from = from(player, table.getBlockPos());
        if (from != table.toward()) {
            if (!may(player, table.getBlockPos(), TouchKind.INTERACT)) return;
            leave(player.serverLevel(), table, player);
            table.workedFrom(from);
        }
        begin(player, table, true);
    }

    /** A quarter turn; false when they may not (server). */
    public static boolean turn(final ServerPlayer player, final TracingTableEntity table, final Way way) {
        if (table.held().isEmpty() || !may(player, table.getBlockPos(), TouchKind.INTERACT)) return false;
        leave(player.serverLevel(), table, player);
        table.turn(way.turn(table.lie(), table.toward()));
        sound(player.level(), table.getBlockPos(), SoundEvents.ITEM_FRAME_ROTATE_ITEM);
        NEXT.removeIf(n -> n.pos().equals(table.getBlockPos()) && n.dimension().equals(player.level().dimension()));
        NEXT.add(new Next(player.level().dimension(), table.getBlockPos(), player.getUUID(), player.serverLevel().getGameTime() + TURN_TICKS));
        return true;
    }

    /** A turn asked for by key, from as far as the table can be reached. */
    public static void turn(final ServerPlayer player, final BlockPos pos, final Way way) {
        if (player.isSpectator() || !player.level().isLoaded(pos) || !player.canInteractWithBlock(pos, SLACK)) return;
        at(player.level(), pos).ifPresent(t -> turn(player, t, way));
    }

    /** Lifts what lies there into the player's hand, its half-traced lines on it; false when they may not (server). */
    public static boolean lift(final ServerPlayer player, final TracingTableEntity table) {
        final BlockPos pos = table.getBlockPos();
        if (table.held().isEmpty() || !may(player, pos, TouchKind.EXTRACT)) return false;
        leave(player.serverLevel(), table, player);
        final ItemStack out = table.held();
        table.set(ItemStack.EMPTY, table.toward());
        sound(player.level(), pos, SoundEvents.ITEM_PICKUP);
        if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, out);
        else Engine.giveTo(player, out);
        return true;
    }

    /** The click that lifts, in the event for {@link HalfWorked#onRightClick}'s reason: the game skips the block's own use when a sneaking player's off hand is full. */
    public static void onRightClick(final PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !HalfWorked.lifting(e.getEntity())) return;
        final TracingTableEntity table = at(e.getLevel(), e.getPos()).orElse(null);
        if (table == null) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getEntity() instanceof ServerPlayer p) lift(p, table);
    }

    /** The table went: what lay on it falls, its half-traced lines on it. */
    static void gone(final Level level, final BlockPos pos) {
        final TracingTableEntity table = at(level, pos).orElse(null);
        if (table == null || !(level instanceof ServerLevel server)) return;
        keep(server, table);
        final ItemStack out = table.held();
        table.set(ItemStack.EMPTY, table.toward());
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), out);
        // whatever took the table may have asked no guard, so the stint on it is looked at from here
        if (Stint.engine() != null) Stint.engine().recheckAt(server, pos);
    }

    /** Something else emptied the table. */
    static void cleared(final ServerLevel level, final BlockPos pos) {
        if (Stint.engine() != null) Stint.engine().lifted(level, pos, null);
    }

    /** Each tick: the sides just turned to somebody light up. */
    public static void tick(final MinecraftServer server) {
        if (NEXT.isEmpty()) return;
        for (final Next n : List.copyOf(NEXT)) {
            final ServerPlayer p = server.getPlayerList().getPlayer(n.player());
            final ServerLevel level = server.getLevel(n.dimension());
            if (p != null && level != null && level.getGameTime() < n.at()) continue;
            NEXT.remove(n);
            if (p != null && p.level() == level && level.isLoaded(n.pos())) at(level, n.pos()).ifPresent(t -> begin(p, t, false));
        }
    }

    /** The server stops. */
    public static void stop() {
        NEXT.clear();
    }

    // ---- the stint on a side ---------------------------------------------------------------------------------------

    /** Begins on the side before the player, or goes on there. Told why not, and, when they asked for it, that there is nothing to do. */
    private static void begin(final ServerPlayer player, final TracingTableEntity table, final boolean asked) {
        // a side done while the piece lay here is left alone until it is clicked
        if (!asked && table.finished().stream().anyMatch(f -> f.side() == table.side())) return;
        final BlockPos pos = table.getBlockPos();
        final Vec3 top = Vec3.atBottomCenterOf(pos).add(0, TracingTableBlock.TOP, 0);
        final StintStart start = table.front().isEmpty() ? new StintStart.NotThis() : StintApi.stints().touch(player, new Touched.Block(pos, Direction.UP, top));
        if (start instanceof StintStart.Refused no) say(player, no.reason());
        else if (asked && start instanceof StintStart.NotThis) say(player, Component.translatable("stint.table.nothing"));
    }

    private static void leave(final ServerLevel level, final TracingTableEntity table, final ServerPlayer player) {
        keep(level, table);
        if (Stint.engine() != null) Stint.engine().lifted(level, table.getBlockPos(), player);
    }

    /** Writes what is traced of the side in work onto the piece. */
    private static void keep(final ServerLevel level, final TracingTableEntity table) {
        if (Stint.engine() == null) return;
        Stint.engine().at(level.dimension(), table.getBlockPos()).ifPresent(r -> r.steps().stream().filter(s -> s.type().equals(TraceStep.ID)).findFirst()
                .flatMap(StepView::traced).filter(t -> !t.isNone())
                .ifPresent(t -> write(table.held(), halfTraced(table.held()).with(table.side(), r.targetFile(), t))));
    }

    /**
     * A side is done: what the piece is now lies in its place, its line there half traced no longer. Not when something took the piece away
     * while the stint paid ({@code was} is what lay there then): it would be there twice.
     */
    public static void done(final TracingTableEntity table, final ItemStack was, final ResourceLocation target, final SequenceFile sequence, final ItemStack now) {
        if (table.isRemoved() || table.held() != was) return;
        final int side = table.side();
        if (!now.isEmpty()) write(now, halfTraced(now).with(side, target, Traced.NONE));
        table.worked(now, sequence.steps().stream().map(StepDef::settings)
                .flatMap(s -> s instanceof TraceStep.Settings t && t.sourceSettings() instanceof SideSource.Lines l
                        ? java.util.stream.Stream.of(new Finished(side, l.lines(), t.look().stroke(), t.look().width())) : java.util.stream.Stream.empty()).findFirst());
    }

    // ---- small things ----------------------------------------------------------------------------------------------

    /** The side of the table a player stands at. */
    private static Direction from(final Player player, final BlockPos pos) {
        final Vec3 to = player.position().subtract(Vec3.atBottomCenterOf(pos));
        return Direction.getNearest(to.x, 0, to.z);
    }

    private static void sound(final Level level, final BlockPos pos, final SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.8F, 1F);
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
