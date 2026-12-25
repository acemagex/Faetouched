package dev.acemagex.knack.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.knack.Knack;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.behaviour.ramp.Ramp;
import dev.acemagex.knack.behaviour.speed.SpeedModifiers;
import dev.acemagex.knack.data.Definitions;
import dev.acemagex.knack.data.KnackSet;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import org.slf4j.Logger;

/**
 * Knack's own server rows (0.4.3), under the test switch: {@code /knack test row <name>}, run from the console of a bare
 * server ({@code testing/world.json}). A stand-in player gets the packets a real client sends, one tick after another, with
 * knacks of the row's own in place of the loaded ones. Each answers {@code [knack-test] <row> ok} or
 * {@code [knack-test] <row> FAIL <why>}. Internal: test only.
 */
public final class KnackRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation RAMP = ResourceLocation.fromNamespaceAndPath("knacktest", "ramp");
    private static final ResourceLocation TAGGED = ResourceLocation.fromNamespaceAndPath("knacktest", "tagged");
    /** The one knack of {@link TestPack}: it costs 3 for an item in a tag that no other file names. */
    private static final ResourceLocation INLINE_TAG = ResourceLocation.fromNamespaceAndPath("knack_test", "inline_tag");
    /** Up a step every 10 ticks of mining, and down after 10 without. */
    private static final String RAMP_FILE = "{ 'format': 1, 'behaviour': 'knack:ramp', 'settings': { 'max_multiplier': 2, 'ramp_ticks': 40, 'step': 0.25, 'grace_ticks': 10 } }";
    private static final String PICKS_FILE = "{ 'format': 1, 'stacks': { 'type': 'heddle:item_is', 'item': '#minecraft:pickaxes' }, 'slots': [ { 'id': 'active', 'kind': 'active',"
            + " 'source': 'innate', 'pick': [ { 'when': { 'type': 'heddle:item_is', 'item': 'minecraft:diamond_pickaxe' }, 'knack': 'knacktest:ramp' } ] } ] }";
    private static final String TAGGED_FILE = "{ 'format': 1, 'order': 1, 'stacks': { 'type': 'heddle:item_is', 'item': '#knacktest:tagged' }, 'slots': [ { 'id': 'active', 'kind': 'active',"
            + " 'source': 'conferred', 'knacks': [ 'knacktest:ramp' ] } ] }";
    private static final BlockPos BLOCK = new BlockPos(0, 101, 2);
    /** The most a player who holds no knack may cost a tick: one look in the cache, and no map or list. */
    private static final int IDLE_BYTES = 100;
    private static final String NAMED = "a worn and named pickaxe with no knack";

    private KnackRows() {
    }

    /** Joins {@code /knack}, whose own commands are registered before it. */
    public static void register(final CommandDispatcher<CommandSourceStack> d) {
        final Map<String, Function<MinecraftServer, String>> rows = Map.of("menu-open", KnackRows::menuOpen, "tags-reload", KnackRows::tagsReload, "idle-cost", KnackRows::idleCost,
                "inline-tag", KnackRows::inlineTag);
        final LiteralArgumentBuilder<CommandSourceStack> row = Commands.literal("row").requires(s -> s.hasPermission(2));
        rows.forEach((name, test) -> row.then(Commands.literal(name).executes(c -> run(name, test, c.getSource().getServer()) ? 1 : 0)));
        d.register(Commands.literal("knack").then(Commands.literal("test").then(row)));
    }

    private static boolean run(final String name, final Function<MinecraftServer, String> test, final MinecraftServer server) {
        final Definitions definitions = Knack.definitions();
        final KnackSet loaded = definitions.get(LogicalSide.SERVER);
        String why;
        try {
            definitions.set(LogicalSide.SERVER, Definitions.readAll(Map.of(RAMP, json(RAMP_FILE)),
                    Map.of(ResourceLocation.fromNamespaceAndPath("knacktest", "picks"), json(PICKS_FILE), TAGGED, json(TAGGED_FILE)), Map.of(),
                    Knack.env(LogicalSide.SERVER, server.registryAccess()), m -> LOG.warn("[knack-test] {}: {}", name, m)));
            why = test.apply(server);
        } catch (final RuntimeException ex) {
            LOG.error("Knack: row {} threw", name, ex);
            why = "threw " + ex;
        } finally {
            definitions.set(LogicalSide.SERVER, loaded);
            definitions.dropPrevious();
        }
        LOG.info("[knack-test] {} {}", name, why == null ? "ok" : "FAIL " + why);
        return why == null;
    }

    private static JsonElement json(final String text) {
        return JsonParser.parseString(text.replace('\'', '"'));
    }

    // ---------- the rows: what is wrong, or null ----------

    /**
     * A ramp builds only while its player mines. Under a screen that Escape, the server or a mod opened, the client says
     * nothing more, not even that it stopped (Minecraft.tick handles no keys then): the last the server hears is a START and
     * some swings.
     */
    private static String menuOpen(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        final FakePlayer p = player(server, new ItemStack(Items.DIAMOND_PICKAXE));
        final BlockPos far = BLOCK.south(40);
        final BlockState was = level.getBlockState(BLOCK);
        final BlockState farWas = level.getBlockState(far);
        final long time = level.getGameTime();
        level.setBlock(BLOCK, Blocks.OBSIDIAN.defaultBlockState(), 3);
        level.setBlock(far, Blocks.OBSIDIAN.defaultBlockState(), 3);
        try {
            // the control: held on the block, a client swings every tick
            act(p, Action.START_DESTROY_BLOCK);
            for (int i = 0; i < 50; i++) mine(p);
            if (step(p) != 2) return "mining for 50 ticks built " + step(p) + ", not 2";
            act(p, Action.ABORT_DESTROY_BLOCK);
            for (int i = 0; i < 40; i++) tick(p);
            if (step(p) != 1) return "40 ticks after the button was let go the step is still " + step(p);
            act(p, Action.START_DESTROY_BLOCK);
            for (int i = 0; i < 12; i++) mine(p);
            final double before = step(p);
            double most = before;
            for (int i = 0; i < 60; i++) {
                tick(p);
                most = Math.max(most, step(p));
            }
            if (before != 1.25) return "12 ticks of mining built " + before + ", not 1.25";
            if (most != before || step(p) != 1) return "with a screen open the step went from " + before + " to " + most + ", and is " + step(p) + " after 60 ticks";
            // a gap in the connection looks the same, and ends with swings at the same block and no new START
            for (int i = 0; i < 12; i++) mine(p);
            if (step(p) != 1.25) return "12 more ticks of mining after the silence built " + step(p) + ", not 1.25";
            // the same block out of reach, which the server refuses
            act(p, Action.ABORT_DESTROY_BLOCK);
            for (int i = 0; i < 40; i++) tick(p);
            act(p, Action.START_DESTROY_BLOCK, far);
            for (int i = 0; i < 30; i++) mine(p);
            return step(p) == 1 ? null : "swings after a START 40 blocks off built " + step(p);
        } finally {
            level.setBlock(BLOCK, was, 3);
            level.setBlock(far, farWas, 3);
            time(server, time);
            forget(p);
        }
    }

    /** A reload brings the new files first and the new tags after them: a stack seen in between is asked again. */
    private static String tagsReload(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        final ItemStack stick = new ItemStack(Items.STICK);
        if (KnackApi.knacks().toolTypeOf(stick, level).isPresent()) return "a stick has a tool type before the tag names it";
        final Map<TagKey<Item>, List<Holder<Item>>> tags = new HashMap<>();
        BuiltInRegistries.ITEM.getTags().forEach(t -> tags.put(t.getFirst(), List.copyOf(held(t))));
        final Map<TagKey<Item>, List<Holder<Item>>> with = new HashMap<>(tags);
        with.put(TagKey.create(Registries.ITEM, TAGGED), List.of(BuiltInRegistries.ITEM.wrapAsHolder(Items.STICK)));
        try {
            bind(server, with);
            return KnackApi.knacks().toolTypeOf(stick, level).filter(t -> t.id().equals(TAGGED)).isPresent() ? null : "a stick has no tool type after the tag named it";
        } finally {
            with.put(TagKey.create(Registries.ITEM, TAGGED), List.of());
            bind(server, with);
        }
    }

    private static List<Holder<Item>> held(final Pair<TagKey<Item>, HolderSet.Named<Item>> tag) {
        final List<Holder<Item>> out = new ArrayList<>();
        tag.getSecond().forEach(out::add);
        return out;
    }

    /**
     * As ReloadableServerResources.updateRegistryTags does it, but with the event a client posts: at a server's own,
     * NeoForge applies the data maps of the load it belongs to, and here there was none.
     */
    private static void bind(final MinecraftServer server, final Map<TagKey<Item>, List<Holder<Item>>> tags) {
        BuiltInRegistries.ITEM.bindTags(tags);
        NeoForge.EVENT_BUS.post(new TagsUpdatedEvent(server.registryAccess(), true, false));
    }

    /**
     * A tag named in a file's own predicate is known when the server first starts, before the game fills its tags. It says
     * so only on a server that has loaded its data once: at a reload the tags of the load before are there.
     */
    private static String inlineTag(final MinecraftServer server) {
        // the set the server loaded, which run() has put the row's own in place of
        final KnackSet loaded = Knack.definitions().previousServer().orElseThrow();
        final KnackDefinition<?> knack = loaded.knack(INLINE_TAG).orElse(null);
        if (knack == null) return "its file was refused: " + loaded.refused().get("knack " + INLINE_TAG);
        final double tagged = cost(server, knack, Items.STICK);
        final double other = cost(server, knack, Items.STONE);
        return tagged == 3 && other == 0 ? null : "it costs " + tagged + " for an item in the tag, not 3, and " + other + " for another, not 0";
    }

    private static double cost(final MinecraftServer server, final KnackDefinition<?> knack, final Item tool) {
        return knack.cost(CostWhen.ACTIVATION).orElseThrow().amount().value(RuleContext.of(server.overworld()).item(new ItemStack(tool)).build());
    }

    /**
     * What Knack's own tick costs a player with nothing to do for it. Judged by what it makes, which is the same on a busy
     * computer; the time is only logged.
     */
    private static String idleCost(final MinecraftServer server) {
        String why = null;
        final Map<String, ItemStack> hands = new java.util.LinkedHashMap<>();
        hands.put("an empty hand", ItemStack.EMPTY);
        hands.put("a stick", new ItemStack(Items.STICK));
        hands.put("a sword", new ItemStack(Items.DIAMOND_SWORD));
        hands.put("a pickaxe with no knack", new ItemStack(Items.IRON_PICKAXE));
        final ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
        worn.setDamageValue(7);
        hands.put("a worn pickaxe with no knack", worn);
        final ItemStack named = worn.copy();
        named.set(DataComponents.CUSTOM_NAME, Component.literal("named"));
        hands.put(NAMED, named);
        hands.put("a pickaxe with a ramp, not mining", new ItemStack(Items.DIAMOND_PICKAXE));
        final LongSupplier allocated;
        try {
            allocated = allocated();
        } catch (final ReflectiveOperationException e) {
            return "this Java does not count what a thread allocates: " + e;
        }
        for (int round = 0; round < 2; round++) {
            for (final Map.Entry<String, ItemStack> e : hands.entrySet()) {
                final FakePlayer p = player(server, e.getValue());
                for (int i = 0; i < 50_000; i++) SpeedModifiers.tick(p);
                final long bytes = allocated.getAsLong();
                final long nanos = System.nanoTime();
                for (int i = 0; i < 50_000; i++) SpeedModifiers.tick(p);
                final long took = System.nanoTime() - nanos;
                final long made = allocated.getAsLong() - bytes;
                if (round == 1) LOG.info("[knack-test] idle-cost: {}: {} ns and {} bytes a tick", e.getKey(), took / 50_000, made / 50_000);
                // a name is hashed at each look, by the game's own code: logged, not judged
                if (round == 1 && !e.getKey().equals(NAMED) && !e.getValue().is(Items.DIAMOND_PICKAXE) && made / 50_000 > IDLE_BYTES) why = e.getKey() + " costs " + made / 50_000 + " bytes a tick, over " + IDLE_BYTES;
                forget(p);
            }
        }
        return why;
    }

    /** What this thread has allocated so far, in bytes. The counter is an extension not every Java has, so it is looked up by name. */
    private static LongSupplier allocated() throws ReflectiveOperationException {
        final Method count = Class.forName("com.sun.management.ThreadMXBean").getMethod("getCurrentThreadAllocatedBytes");
        final Object threads = ManagementFactory.getThreadMXBean();
        return () -> {
            try {
                return (long) count.invoke(threads);
            } catch (final ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        };
    }

    // ---------- the stand-in ----------

    private static FakePlayer player(final MinecraftServer server, final ItemStack hand) {
        final FakePlayer p = new FakePlayer(server.overworld(), new GameProfile(new UUID(0x4B4E41434BL, 0x524F5753L), "knack_rows"));
        new Silent(server, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(0.5, 100, 0.5, 0, 0);
        p.setNoGravity(true); // a real client would say where it stands
        p.setItemInHand(InteractionHand.MAIN_HAND, hand);
        return p;
    }

    /** One tick with the button held on a block, as the client tells it: a swing, then the player's own tick. */
    private static void mine(final ServerPlayer p) {
        p.connection.handleAnimate(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
        tick(p);
    }

    /** A tick as the server gives it: the world's time, which the player's clock reads, then the player's own tick. */
    private static void tick(final ServerPlayer p) {
        time(p.server, p.server.overworld().getGameTime() + 1);
        p.doTick();
    }

    private static void time(final MinecraftServer server, final long to) {
        ((ServerLevelData) server.overworld().getLevelData()).setGameTime(to);
    }

    private static void act(final ServerPlayer p, final Action what) {
        act(p, what, BLOCK);
    }

    private static void act(final ServerPlayer p, final Action what, final BlockPos at) {
        p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(what, at, Direction.NORTH));
    }

    private static double step(final ServerPlayer p) {
        return Ramp.stepOf(KnackApi.running().view(p, RAMP));
    }

    /** What a logout clears. */
    private static void forget(final FakePlayer p) {
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
    }

    /** The stand-in's connection: open, with nobody at the other end. The constructor gives it to the player. */
    private static final class Silent extends ServerGamePacketListenerImpl {

        Silent(final MinecraftServer server, final ServerPlayer p) {
            super(server, open(), p, CommonListenerCookie.createInitial(p.getGameProfile(), false));
        }

        private static Connection open() {
            final Connection c = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(c);
            return c;
        }

        @Override
        public void send(final Packet<?> packet) { }

        @Override
        public void send(final Packet<?> packet, final PacketSendListener listener) { }
    }
}
