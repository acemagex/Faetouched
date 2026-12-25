package dev.acemagex.cantrip.staff;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.item.ItemHooks;
import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.cantrip.world.Keeping;
import dev.acemagex.cantrip.world.Worlds;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.PlayerData;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.SyncChannel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** What Cantrip registers for items and players: its two components, the caster's data, the sync channel, the hooks behind its
 *  item classes, and the broken staff. It registers no staff of its own but a test one: the pack's staves are the pack's. */
public final class CantripItems {

    private CantripItems() {
    }

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Cantrip.MOD_ID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StaffData>> STAFF = COMPONENTS.registerComponentType("staff",
            b -> b.persistent(StaffData.CODEC).networkSynchronized(StaffData.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CutGem>> CUT_GEM = COMPONENTS.registerComponentType("cut_gem",
            b -> b.persistent(CutGem.CODEC).networkSynchronized(CutGem.STREAM_CODEC));

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Cantrip.MOD_ID);
    public static final PlayerData<CasterData> CASTER = PlayerData.builder(CasterData.CODEC, CasterData.STREAM_CODEC, () -> CasterData.EMPTY)
            .format(1).keepOnDeath().register(ATTACHMENTS, "caster");

    /** {@code cantrip:statuses} on every living entity: statuses, wards and the break meter [contract 4]. */
    public static final Supplier<AttachmentType<Keeping>> KEEPING = ATTACHMENTS.register("statuses", () -> AttachmentType.builder(Keeping::of).serialize(Worlds.KEEPING).build());

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Cantrip.MOD_ID);
    /** {@code cantrip:broken_staff}: what is left of a staff that broke. A plain item; the pack says what it burns for and is made into. */
    public static final DeferredItem<Item> BROKEN_STAFF = ITEMS.registerSimpleItem("broken_staff");
    /** {@code cantrip:test_staff}, only under {@code -Dcantrip.test=true}. */
    public static final ResourceLocation TEST_STAFF = Cantrip.id("test_staff");

    private static SyncChannel<PartsValue> parts;
    private static SyncChannel<PairWords> pairs;
    private static SyncChannel<CurioParts> curios;
    private static SyncChannel<MadeParts> making;

    public static void register(final IEventBus modBus) {
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        if (Cantrip.TEST) {
            ITEMS.registerItem(TEST_STAFF.getPath(), StaffItem::new, new Item.Properties());
        }
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) e.accept(BROKEN_STAFF);
        });
        modBus.addListener(RegisterHeddleEvent.class, CantripItems::registerHeddle);
        ItemHooks.install(new Hooks());
    }

    private static void registerHeddle(final RegisterHeddleEvent e) {
        parts = e.syncChannel(Cantrip.id("parts"), PartsValue.STREAM_CODEC, server -> PartsValue.of(Cantrip.definitions()));
        pairs = e.syncChannel(Cantrip.id("pairs"), PairWords.STREAM_CODEC, server -> PairWords.of(Cantrip.definitions()));
        curios = e.syncChannel(Cantrip.id("curios"), CurioParts.STREAM_CODEC, server -> CurioParts.of(Cantrip.definitions()));
        making = e.syncChannel(Cantrip.id("making"), MadeParts.STREAM_CODEC, server -> MadeParts.of(Cantrip.definitions()));
        e.describer(STAFF.get(), d -> StaffLines.of(d.value(), parts(d.viewer().map(Player::level).orElse(null))));
        e.describer(CUT_GEM.get(), d -> StaffLines.of(d.value(), parts(d.viewer().map(Player::level).orElse(null))));
    }

    /** The parts as a side knows them: the server from its files, a client from what it was sent. With no level to tell the
     *  side by, whichever is there. */
    private static PartsValue parts(final Level level) {
        if (level != null && !level.isClientSide()) return PartsValue.of(Cantrip.definitions());
        final Optional<PartsValue> sent = parts == null ? Optional.empty() : parts.clientValue();
        return sent.orElseGet(() -> PartsValue.of(Cantrip.definitions()));
    }

    /** A client's: what the server last sent it, or nothing yet. */
    public static PartsValue sentParts() {
        return parts.clientValue().orElse(PartsValue.EMPTY);
    }

    public static PairWords sentPairs() {
        return pairs.clientValue().orElse(PairWords.EMPTY);
    }

    public static CurioParts sentCurios() {
        return curios.clientValue().orElse(CurioParts.EMPTY);
    }

    public static MadeParts sentMaking() {
        return making.clientValue().orElse(MadeParts.EMPTY);
    }

    /** The spell a stack is a cut gem of. */
    public static Optional<ResourceLocation> spellOf(final ItemStack stack) {
        return Optional.ofNullable(stack.get(CUT_GEM.get())).map(CutGem::spell);
    }

    static Optional<ResourceLocation> spellOf(final GemStack gem) {
        return gem.look(CantripItems::spellOf);
    }

    /** What the client's half does with a right-click; set by it as it loads, and nothing on a dedicated server. */
    @FunctionalInterface
    public interface ClientUse {
        InteractionResultHolder<ItemStack> use(Player player, InteractionHand hand, ItemStack stack);
    }

    private static volatile ClientUse clientUse = (player, hand, stack) -> InteractionResultHolder.pass(stack);

    public static void clientUse(final ClientUse use) {
        clientUse = use;
    }

    private static volatile Runnable reading = () -> { };

    /** Opens the codex; set by the client's half. */
    public static void reading(final Runnable open) {
        reading = open;
    }

    private static volatile Supplier<Optional<Player>> looking = Optional::empty;

    /** Who reads a tooltip; set by the client's half. */
    public static void looking(final Supplier<Optional<Player>> viewer) {
        looking = viewer;
    }

    /** What every other mod says of a gem, through Heddle: its spell is on its face's line already. */
    private static List<Component> others(final ItemStack gem, final Item.TooltipContext context, final TooltipFlag flag, final Optional<Player> viewer) {
        if (gem.isEmpty()) return List.of();
        gem.remove(CUT_GEM.get());
        return HeddleApi.describers().describe(gem, context, flag, viewer.orElse(null));
    }

    private static final class Hooks implements ItemHooks {
        @Override
        public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
            final ItemStack stack = player.getItemInHand(hand);
            // The client decides and sends Cantrip's own message; the game's use packet, which follows, does nothing here.
            return level.isClientSide() ? clientUse.use(player, hand, stack) : InteractionResultHolder.pass(stack);
        }

        @Override
        public boolean sameStaff(final ItemStack before, final ItemStack now) {
            if (!ItemStack.isSameItem(before, now)) return false;
            final StaffData a = before.get(STAFF.get());
            final StaffData b = now.get(STAFF.get());
            if (a == b) return true;
            // With no ID yet (never attuned) two staves are one if they are made alike.
            return a != null && b != null && a.id().equals(b.id()) && (a.id().isPresent() || a.sameParts(b));
        }

        @Override
        public void staffLines(final ItemStack stack, final Item.TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
            final StaffData staff = stack.get(STAFF.get());
            if (staff == null) return;
            final Optional<Player> viewer = looking.get();
            if (viewer.filter(p -> staff.id().isEmpty() || !staff.id().equals(CASTER.get(p).staff())).isPresent()) {
                lines.add(Component.translatable("cantrip.staff.not_attuned").withStyle(ChatFormatting.GRAY));
            }
            lines.addAll(StaffLines.of(staff, parts(null), gem -> others(gem, context, flag, viewer)));
        }

        @Override
        public void gemLines(final ItemStack stack, final Item.TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
            final CutGem gem = stack.get(CUT_GEM.get());
            if (gem != null) lines.addAll(StaffLines.of(gem, parts(null)));
        }

        @Override
        public void read(final Player player) {
            if (looking.get().filter(player::equals).isPresent()) reading.run();
        }
    }

    /** The staff held becomes this player's: it gets its ID if it has none. Whether it is a staff Cantrip can use. */
    public static boolean attune(final net.minecraft.server.level.ServerPlayer player, final ItemStack stack) {
        if (!(stack.getItem() instanceof StaffItem)) return false;
        final StaffData data = stack.getOrDefault(STAFF.get(), StaffData.BARE);
        if (!data.readable()) return false;
        final StaffData named = data.id().isPresent() ? data : data.withId(UUID.randomUUID());
        if (named != stack.get(STAFF.get())) stack.set(STAFF.get(), named);
        CASTER.update(player, c -> c.withStaff(named.id().orElseThrow()));
        return true;
    }
}
