package dev.acemagex.workshoptrial;

import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.ChargeSelector;
import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.GemStack;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.staff.StaffEdits;
import dev.acemagex.cantrip.station.Cutting;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A throwaway trial of the staff workshop: two stands, a cutting block and an attuning stone, worked by hand. Never merged, never
 * shipped; it reaches into Cantrip's own classes, which no real mod of the suite may do. See README.md.
 */
@Mod(WorkshopTrial.MOD_ID)
public final class WorkshopTrial {

    public static final String MOD_ID = "workshoptrial";
    public static final ResourceLocation SCENE = id("workshop");
    private static final String TEST_WORLD = "Faetouched Test";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);

    static final DeferredBlock<TrialBlock> STAND = block("stand", TrialBlock.Kind.STAND);
    static final DeferredBlock<TrialBlock> CUTTER = block("cutting_block", TrialBlock.Kind.CUTTER);
    static final DeferredBlock<TrialBlock> STONE = block("attuning_stone", TrialBlock.Kind.STONE);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrialEntity>> ENTITY = ENTITIES.register("part",
            () -> BlockEntityType.Builder.of(TrialEntity::new, STAND.get(), CUTTER.get(), STONE.get()).build(null));

    private static DeferredBlock<TrialBlock> block(final String name, final TrialBlock.Kind kind) {
        final DeferredBlock<TrialBlock> b = BLOCKS.registerBlock(name, p -> new TrialBlock(p, kind), BlockBehaviour.Properties.of().strength(1).noOcclusion().sound(SoundType.WOOD));
        ITEMS.registerItem(name, p -> new BlockItem(b.get(), p), new Item.Properties());
        return b;
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public WorkshopTrial(final IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, WorkshopTrial::messages);
        // Heddle wants a handler for every scene that is picked. This one does nothing: the client's own message says what was seen.
        modBus.addListener(RegisterHeddleEvent.class, e -> e.pickHandler(SCENE, new PickHandler() {
            @Override
            public void picked(final PickEvent event) {
            }
        }));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(
                Commands.literal("workshoptrial").requires(s -> s.hasPermission(2)).executes(c -> place(c.getSource()))));
    }

    // ---- messages -----------------------------------------------------------------------------------------------------------

    /** "What is this part?", asked while the player looks at it. */
    public record Ask(BlockPos pos, String part) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(id("ask"));
        static final StreamCodec<RegistryFriendlyByteBuf, Ask> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Ask::pos, ByteBufCodecs.stringUtf8(16), Ask::part, Ask::new);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    /** A click, or a hold carried through. {@code seen} is the block's revision the player saw: an older one is refused. */
    public record Act(BlockPos pos, String part, boolean held, int seen) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(id("act"));
        static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Act::pos, ByteBufCodecs.stringUtf8(16), Act::part,
                ByteBufCodecs.BOOL, Act::held, ByteBufCodecs.VAR_INT, Act::seen, Act::new);

        @Override
        public Type<Act> type() {
            return TYPE;
        }
    }

    /** "Where would the gem on this tray go?", asked near a cutting block with one. */
    public record AskSend(BlockPos pos, int step) implements CustomPacketPayload {
        public static final Type<AskSend> TYPE = new Type<>(id("ask_send"));
        static final StreamCodec<RegistryFriendlyByteBuf, AskSend> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, AskSend::pos, ByteBufCodecs.VAR_INT, AskSend::step, AskSend::new);

        @Override
        public Type<AskSend> type() {
            return TYPE;
        }
    }

    /** The answer: face -1 when the arrow points nowhere. No lines: no arrow. */
    public record SendsTo(BlockPos pos, List<Component> lines, BlockPos to, int face) implements CustomPacketPayload {
        public static final Type<SendsTo> TYPE = new Type<>(id("sends_to"));
        static final StreamCodec<RegistryFriendlyByteBuf, SendsTo> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, SendsTo::pos, ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), SendsTo::lines,
                BlockPos.STREAM_CODEC, SendsTo::to, ByteBufCodecs.VAR_INT, SendsTo::face, SendsTo::new);

        @Override
        public Type<SendsTo> type() {
            return TYPE;
        }
    }

    /** The click on the arrow, with both blocks as the player saw them. */
    public record Send(BlockPos pos, int seen, BlockPos to, int face, int seenThere) implements CustomPacketPayload {
        public static final Type<Send> TYPE = new Type<>(id("send"));
        static final StreamCodec<RegistryFriendlyByteBuf, Send> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Send::pos, ByteBufCodecs.VAR_INT, Send::seen, BlockPos.STREAM_CODEC, Send::to,
                ByteBufCodecs.VAR_INT, Send::face, ByteBufCodecs.VAR_INT, Send::seenThere, Send::new);

        @Override
        public Type<Send> type() {
            return TYPE;
        }
    }

    /** The caption for a part. */
    public record Says(BlockPos pos, String part, List<Component> lines) implements CustomPacketPayload {
        public static final Type<Says> TYPE = new Type<>(id("says"));
        static final StreamCodec<RegistryFriendlyByteBuf, Says> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Says::pos, ByteBufCodecs.stringUtf8(16), Says::part,
                ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), Says::lines, Says::new);

        @Override
        public Type<Says> type() {
            return TYPE;
        }
    }

    /** The client's half sets this as it loads. */
    static volatile java.util.function.Consumer<Says> shown = s -> { };
    static volatile java.util.function.Consumer<SendsTo> pointed = s -> { };

    private static void messages(final RegisterPayloadHandlersEvent e) {
        final PayloadRegistrar r = e.registrar("1");
        r.playToServer(Ask.TYPE, Ask.CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer p) {
                final TrialEntity be = near(p, m.pos());
                if (be != null) PacketDistributor.sendToPlayer(p, new Says(m.pos(), m.part(), Captions.of(p, be, m.part())));
            }
        });
        r.playToServer(Act.TYPE, Act.CODEC, (m, c) -> {
            if (!(c.player() instanceof ServerPlayer p)) return;
            final TrialEntity be = near(p, m.pos());
            if (be == null) return;
            if (be.revision() != m.seen()) say(p, "It changed while you clicked");
            else act(p, be, m.part(), m.held());
        });
        r.playToServer(AskSend.TYPE, AskSend.CODEC, (m, c) -> {
            if (!(c.player() instanceof ServerPlayer p) || !p.level().isLoaded(m.pos()) || p.distanceToSqr(m.pos().getCenter()) > 144) return;
            if (!(p.level().getBlockEntity(m.pos()) instanceof TrialEntity be) || be.kind() != TrialBlock.Kind.CUTTER) return;
            final Sending.Answer a = Sending.answer(p, be, m.step());
            PacketDistributor.sendToPlayer(p, new SendsTo(m.pos(), a.lines(), a.to().map(t -> t.stand().getBlockPos()).orElse(BlockPos.ZERO), a.to().map(Sending.Place::face).orElse(-1)));
        });
        r.playToServer(Send.TYPE, Send.CODEC, (m, c) -> {
            if (!(c.player() instanceof ServerPlayer p) || !p.level().isLoaded(m.to())) return;
            final TrialEntity be = near(p, m.pos());
            if (be != null && be.kind() == TrialBlock.Kind.CUTTER && p.level().getBlockEntity(m.to()) instanceof TrialEntity stand) Sending.send(p, be, stand, m.face(), m.seen(), m.seenThere());
        });
        r.playToClient(Says.TYPE, Says.CODEC, (m, c) -> shown.accept(m));
        r.playToClient(SendsTo.TYPE, SendsTo.CODEC, (m, c) -> pointed.accept(m));
    }

    private static TrialEntity near(final ServerPlayer p, final BlockPos pos) {
        // The parts stand up to two blocks above their block.
        if (p.isSpectator() || !p.level().isLoaded(pos) || !p.canInteractWithBlock(pos, 2.5)) return null;
        return p.level().getBlockEntity(pos) instanceof TrialEntity e ? e : null;
    }

    static void say(final ServerPlayer p, final String text) {
        p.displayClientMessage(Component.literal(text), true);
    }

    // ---- what a click does --------------------------------------------------------------------------------------------------

    static boolean isStaff(final ItemStack s) {
        return s.getItem() instanceof StaffItem;
    }

    static StaffData staff(final ItemStack s) {
        return s.getOrDefault(CantripItems.STAFF.get(), StaffData.BARE);
    }

    static boolean mine(final ServerPlayer p, final ItemStack s) {
        return isStaff(s) && staff(s).id().isPresent() && staff(s).id().equals(CantripItems.CASTER.get(p).staff());
    }

    /** A socket's number, or -1 if the part is none. */
    static int number(final String part, final char kind) {
        if (part.length() < 2 || part.length() > 3 || part.charAt(0) != kind || !part.chars().skip(1).allMatch(c -> c >= '0' && c <= '9')) return -1;
        return Integer.parseInt(part.substring(1));
    }

    static void act(final ServerPlayer p, final TrialEntity be, final String part, final boolean held) {
        switch (be.kind()) {
            case STAND -> stand(p, be, part);
            case CUTTER -> cutter(p, be, part, held);
            case STONE -> stone(p, held);
        }
    }

    /** Into the main hand if it is free, else the inventory, else the ground. */
    static void give(final ServerPlayer p, final ItemStack s) {
        if (s.isEmpty()) return;
        if (p.getMainHandItem().isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, s);
        else if (!p.getInventory().add(s) || !s.isEmpty()) p.drop(s, false);
    }

    private static void stand(final ServerPlayer p, final TrialEntity be, final String part) {
        final ItemStack hand = p.getMainHandItem();
        if (isStaff(hand)) {
            final ItemStack was = be.stack();
            be.set(hand.copy());
            p.setItemInHand(InteractionHand.MAIN_HAND, was);
            return;
        }
        if (be.stack().isEmpty()) return;
        if (part.equals("shaft")) {
            if (!hand.isEmpty()) return;
            final ItemStack was = be.stack();
            be.set(ItemStack.EMPTY);
            give(p, was);
            return;
        }
        final int i = number(part, 'g');
        if (i < 0 || i > 3) return;
        final boolean gem = CantripItems.spellOf(hand).isPresent();
        if (!gem && !hand.isEmpty()) return;
        final StaffData d = staff(be.stack());
        final GemStack old = d.faces().get(i).gem();
        if (!gem && old.isEmpty()) return;
        final DataResult<StaffData> next = StaffEdits.gem(d, i, gem ? GemStack.of(hand) : GemStack.EMPTY, g -> CantripItems.spellOf(g.stack()));
        next.error().ifPresent(e -> say(p, e.message()));
        next.result().ifPresent(n -> {
            final ItemStack changed = be.stack().copy();
            changed.set(CantripItems.STAFF.get(), n);
            be.set(changed);
            if (gem) hand.shrink(1);
            give(p, old.stack());
        });
    }

    static boolean trayTakes(final TrialEntity cutter, final ItemStack cut) {
        final ItemStack t = cutter.tray();
        return t.isEmpty() || ItemStack.isSameItemSameComponents(t, cut) && t.getCount() < t.getMaxStackSize();
    }

    private static void cutter(final ServerPlayer p, final TrialEntity be, final String part, final boolean held) {
        final ItemStack hand = p.getMainHandItem();
        final ItemStack raw = be.stack();
        if (part.equals("raw")) {
            if (hand.isEmpty()) {
                be.set(ItemStack.EMPTY);
                give(p, raw);
            } else if (Cutting.type(Cantrip.definitions(), hand).isPresent()) {
                if (raw.isEmpty()) be.set(hand.split(hand.getCount()));
                else if (ItemStack.isSameItemSameComponents(raw, hand)) {
                    final int n = Math.min(hand.getCount(), raw.getMaxStackSize() - raw.getCount());
                    hand.shrink(n);
                    be.set(raw.copyWithCount(raw.getCount() + n));
                }
            }
            return;
        }
        if (part.equals("tray")) {
            if (!hand.isEmpty() || be.tray().isEmpty()) return;
            final ItemStack was = be.tray();
            be.setTray(ItemStack.EMPTY);
            give(p, was);
            return;
        }
        final int i = number(part, 'c');
        if (!held || i < 0 || i >= be.cuts().size()) return;
        final ResourceLocation spell = CantripItems.spellOf(be.cuts().get(i)).orElse(null);
        if (spell == null || !CantripItems.CASTER.get(p).known().contains(spell)) return;
        final ItemStack cut = Cutting.cut(Cantrip.definitions(), raw, spell);
        if (cut.isEmpty()) return;
        if (!trayTakes(be, cut)) {
            say(p, "Clear the tray first");
            return;
        }
        be.set(raw.copyWithCount(raw.getCount() - 1));
        be.setTray(cut.copyWithCount(be.tray().getCount() + 1));
    }

    /** The staff the stone answers about: the main hand's, or, with that hand empty, the player's own in the other. */
    static ItemStack atStone(final ServerPlayer p) {
        if (isStaff(p.getMainHandItem())) return p.getMainHandItem();
        return p.getMainHandItem().isEmpty() && mine(p, p.getOffhandItem()) ? p.getOffhandItem() : ItemStack.EMPTY;
    }

    private static void stone(final ServerPlayer p, final boolean held) {
        final ItemStack s = atStone(p);
        if (s.isEmpty()) return;
        if (mine(p, s)) {
            if (held) return;
            // As Cantrip's own recharge sites do it.
            Cantrip.staves().look(p);
            Cantrip.worlds().at(p.serverLevel()).battle().restore(p.getUUID(), Battle.Avenue.SITE, ChargeSelector.ALL, OptionalInt.empty());
            Cantrip.staves().write(p);
            say(p, "Your staff is recharged");
        } else if (held) {
            say(p, CantripItems.attune(p, s) ? "This staff is yours now" : "This staff can't be made yours");
        }
    }

    // ---- setting it up ------------------------------------------------------------------------------------------------------

    private static int place(final CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final ServerPlayer p = source.getPlayerOrException();
        if (!source.getServer().getWorldData().getLevelName().startsWith(TEST_WORLD)) {
            source.sendFailure(Component.literal("Only in a world named \"" + TEST_WORLD + "\": these blocks vanish when the trial jar is taken out"));
            return 0;
        }
        final Direction ahead = p.getDirection();
        final Direction right = ahead.getClockWise();
        final BlockPos middle = p.blockPosition().relative(ahead, 3);
        final List<Supplier<TrialBlock>> row = List.of(STAND, STAND, CUTTER, STONE);
        for (int i = 0; i < row.size(); i++) {
            for (int y = 0; y < 3; y++) {
                final var there = p.level().getBlockState(middle.relative(right, i * 2 - 3).above(y));
                if (!there.isAir() && !(there.getBlock() instanceof TrialBlock)) {
                    source.sendFailure(Component.literal("No room: seven blocks across and three high must be clear, three blocks ahead of you"));
                    return 0;
                }
            }
        }
        for (int i = 0; i < row.size(); i++) p.level().setBlockAndUpdate(middle.relative(right, i * 2 - 3), row.get(i).get().defaultBlockState());
        source.sendSuccess(() -> Component.literal(stock(p, ahead.getOpposite(), middle.relative(right, -1), middle.relative(right, -3), middle.relative(right, 1))
                ? "Left to right: another staff, your staff (the face towards you empty), the cutting block with raw gems, the attuning stone" : "The blocks stand, but the pack's test staves and gems are not in this game"), false);
        return 1;
    }

    private static ItemStack item(final String path) {
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("faetouched", path)));
    }

    /** The pack's first test staves (cantrip_pens.js holds the same two), the first turned so that the face without a gem looks at the player; raw gems; every cut known. */
    private static boolean stock(final ServerPlayer p, final Direction near, final BlockPos first, final BlockPos second, final BlockPos cutting) {
        if (item("cantrip_staff").isEmpty() || Cantrip.definitions().spells().isEmpty()) return false;
        CantripItems.CASTER.update(p, c -> c.withKnown(Cantrip.definitions().spells().keySet()));
        final ItemStack mine = staff("1", "s1 l1 s2 l4 s3 l2 - l6", (Math.floorMod(near.get2DDataValue() + 2, 4) + 1) % 4);
        CantripItems.attune(p, mine);
        final ItemStack other = staff("2", "s1 l5 s2 l3 s3 l1 s5 l1", 0);
        other.set(CantripItems.STAFF.get(), staff(other).withId(java.util.UUID.randomUUID()));
        if (p.level().getBlockEntity(first) instanceof TrialEntity e) e.set(mine);
        if (p.level().getBlockEntity(second) instanceof TrialEntity e) e.set(other);
        if (p.level().getBlockEntity(cutting) instanceof TrialEntity e) {
            e.setTray(ItemStack.EMPTY);
            e.set(item("cantrip_raw_j5").copyWithCount(8));
        }
        p.getInventory().add(item("cantrip_raw_j1").copyWithCount(8));
        return true;
    }

    private static ItemStack staff(final String kind, final String parts, final int turn) {
        final String[] w = parts.split(" ");
        StaffData d = StaffData.BARE;
        for (int i = 0; i < 4; i++) {
            final ResourceLocation glyph = ResourceLocation.fromNamespaceAndPath("faetouched", w[i * 2 + 1]);
            final int at = (i + turn) % 4;
            StaffData.Face f = d.faces().get(at).withGlyph(java.util.Optional.of(glyph));
            if (!w[i * 2].equals("-")) {
                final ResourceLocation spell = ResourceLocation.fromNamespaceAndPath("faetouched", w[i * 2]);
                final ResourceLocation type = Cantrip.definitions().spells().get(spell).gem().orElseThrow();
                final ItemStack gem = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(Cantrip.definitions().gems().get(type).cut()));
                gem.set(CantripItems.CUT_GEM.get(), dev.acemagex.cantrip.staff.CutGem.of(spell));
                f = f.withGem(GemStack.of(gem));
            }
            d = d.withFace(at, f);
        }
        final ItemStack out = item("cantrip_staff");
        out.set(CantripItems.STAFF.get(), new StaffData(d.id(), java.util.Optional.of(ResourceLocation.fromNamespaceAndPath("faetouched", "f" + kind)), java.util.Optional.of(ResourceLocation.fromNamespaceAndPath("faetouched", "w" + kind)),
                java.util.Optional.of(ResourceLocation.fromNamespaceAndPath("faetouched", "n1")), d.faces(), d.charges(), d.rest(), d.newer()));
        return out;
    }
}
