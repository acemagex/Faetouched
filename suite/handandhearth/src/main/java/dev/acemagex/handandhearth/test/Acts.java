package dev.acemagex.handandhearth.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.DataResult;
import dev.acemagex.handandhearth.data.Definitions;
import dev.acemagex.handandhearth.data.Definitions.Files;
import dev.acemagex.handandhearth.data.Definitions.Loaded;
import dev.acemagex.handandhearth.data.Definitions.Readers;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.host.HostEntity;
import dev.acemagex.handandhearth.host.Pieces;
import dev.acemagex.handandhearth.rules.Work;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;

/** What the rows of every station do: a hand, a machine, other files, somebody who guards a place, and what fell. */
public final class Acts {

    private static final Component SHUT = Component.literal("shut by the row");
    /** The place nobody may touch, for the rows about that. */
    @Nullable
    private static BlockPos shut;
    /** What nobody may do there; null for anything. */
    @Nullable
    private static TouchKind shutTo;
    private static int hands;

    private Acts() {
    }

    /** Somebody who guards one place, as a claim would. */
    public static void register(final RegisterHeddleEvent e) {
        e.touchGuard(ResourceLocation.fromNamespaceAndPath("handandhearth", "test"), q -> q.pos().equals(shut) && (shutTo == null || shutTo == q.kind()) ? Verdict.no(SHUT) : Verdict.yes());
    }

    /** Nobody may do this there until the row ends, or until {@link #open}; null for anything. */
    public static void shut(final Scene s, final BlockPos pos, @Nullable final TouchKind to) {
        s.afterwards(Acts::open);
        shut = pos;
        shutTo = to;
    }

    public static void open() {
        shut = null;
        shutTo = null;
    }

    // ---- a hand --------------------------------------------------------------------------------------------------------

    /** A stand-in with this in the main hand: each time another one, so that no two clicks are one key held down. */
    public static FakePlayer hand(final Scene s, final ItemStack stack) {
        final String name = "hearth" + hands++;
        return ready(s, FakePlayerFactory.get(s.level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name)), stack);
    }

    /** Somebody real with this in the main hand, where a stand-in would be taken for the machine that clicks with one. What they are sent goes nowhere. */
    public static ServerPlayer person(final Scene s, final ItemStack stack) {
        final FakePlayer stand = hand(s, ItemStack.EMPTY);
        final ServerPlayer p = new ServerPlayer(s.level.getServer(), s.level, stand.getGameProfile(), ClientInformation.createDefault());
        p.connection = stand.connection;
        return ready(s, p, stack);
    }

    private static <P extends ServerPlayer> P ready(final Scene s, final P p, final ItemStack stack) {
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(s.at.getX() + 0.5, s.at.getY(), s.at.getZ() + 2.5, 180, 0);
        p.getInventory().clearContent();
        p.setShiftKeyDown(false);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return p;
    }

    public static FakePlayer offhand(final Scene s, final ItemStack stack) {
        final FakePlayer p = hand(s, ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.OFF_HAND, stack);
        return p;
    }

    public static FakePlayer in(final GameType mode, final FakePlayer p) {
        p.setGameMode(mode);
        return p;
    }

    public static FakePlayer sneaking(final FakePlayer p) {
        p.setShiftKeyDown(true);
        return p;
    }

    public static ItemStack of(final Item item) {
        return new ItemStack(item);
    }

    /** A press of the use key on the top of a block, as the game's own handler takes it. */
    public static ItemStack use(final Scene s, final ServerPlayer p, final BlockPos pos) {
        return use(s, p, pos, InteractionHand.MAIN_HAND);
    }

    public static ItemStack use(final Scene s, final ServerPlayer p, final BlockPos pos, final InteractionHand hand) {
        p.gameMode.useItemOn(p, s.level, p.getItemInHand(hand), hand, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
        return p.getItemInHand(hand);
    }

    // ---- time and files -------------------------------------------------------------------------------------------------

    /** So many ticks as they pass with somebody near, and a look after them. */
    public static void pass(final HostEntity here, final long ticks) {
        here.older(ticks);
        here.look();
    }

    /**
     * Other files in the place of the server's until the row ends: these processes, and every station with nothing said of it
     * but what the row says. With no process there is no station either, but the row's. What the rows before left standing
     * looks too, so a row leaves it its station.
     *
     * @param outcome reads what a file runs as its work is lifted
     */
    public static void files(final Scene s, final Map<ResourceLocation, String> stations, final Map<ResourceLocation, String> processes, final Function<JsonElement, DataResult<Outcome>> outcome) {
        final Loaded<Item, Quantity, Outcome, PropModel> before = HearthData.server();
        final List<String> wrong = new ArrayList<>();
        final Map<ResourceLocation, JsonElement> work = new TreeMap<>();
        processes.forEach((id, text) -> work.put(id, JsonParser.parseString(text)));
        final Map<ResourceLocation, JsonElement> places = new TreeMap<>();
        stations.forEach((id, text) -> places.put(id, JsonParser.parseString(text)));
        // the reader has a remark on an empty file, such as a handle that does nothing: right, and nothing to do with the row
        final List<String> empty = new ArrayList<>();
        if (!work.isEmpty()) before.definitions().stations().keySet().stream().filter(id -> !places.containsKey(id)).toList().forEach(id -> {
            places.put(id, JsonParser.parseString("{ \"format\": 1 }"));
            empty.add("Hand and Hearth: station " + id + ": ");
        });
        final Loaded<Item, Quantity, Outcome, PropModel> now = Definitions.read(new Files(places, work, List.of()),
                new Readers<>(HearthData.ITEM, json -> DataResult.error(() -> "no readings here"), outcome, json -> HearthData.look(s.level.registryAccess(), json), json -> true, HearthData.GAME), wrong::add, line -> {
                    if (empty.stream().noneMatch(line::startsWith)) wrong.add(line);
                });
        s.check(wrong.isEmpty(), "the row's own files: " + wrong);
        s.afterwards(() -> HearthData.use(before));
        HearthData.use(now);
    }

    // ---- what is there ---------------------------------------------------------------------------------------------------

    public static boolean half(final ItemStack stack, final Item item, final String stage, final long ticks, final String dose) {
        final Work w = stack.get(Pieces.WORK.get());
        return stack.is(item) && w != null && w.stage().equals(stage) && w.dose(dose) == ticks * 1000;
    }

    public static int fallen(final Scene s, final Predicate<ItemStack> what) {
        return s.level.getEntitiesOfClass(ItemEntity.class, new AABB(s.at).inflate(6)).stream().map(ItemEntity::getItem).filter(what).mapToInt(ItemStack::getCount).sum();
    }

    public static void sweep(final Scene s) {
        s.level.getEntitiesOfClass(ItemEntity.class, new AABB(s.at).inflate(6)).forEach(ItemEntity::discard);
    }

    public static IItemHandler handler(final Scene s, final BlockPos pos) {
        final IItemHandler h = s.level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        s.check(h != null, "machines find nothing at " + pos);
        return h;
    }

    public static HopperBlockEntity hopper(final Scene s, final BlockPos pos) {
        s.level.setBlock(pos, Blocks.HOPPER.defaultBlockState(), 3);
        return (HopperBlockEntity) s.level.getBlockEntity(pos);
    }
}
