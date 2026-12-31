package dev.acemagex.trellis.wiring;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.Fan;
import dev.acemagex.helve.api.FanChoice;
import dev.acemagex.helve.api.FanHandle;
import dev.acemagex.helve.api.FanOwner;
import dev.acemagex.helve.api.Fans;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.Use;
import dev.acemagex.stint.api.ActSource;
import dev.acemagex.stint.api.LiveAct;
import dev.acemagex.stint.api.LiveContext;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintEndedEvent;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.trellis.core.rules.Defs.Settings;
import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenData;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.GardenState;
import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import dev.acemagex.trellis.core.rules.Rings;
import dev.acemagex.trellis.core.rules.PestState;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.rules.TileState;
import dev.acemagex.trellis.core.rules.TileState.Top;
import dev.acemagex.trellis.core.world.BoardWorld;
import dev.acemagex.trellis.core.world.GardeningTool;
import dev.acemagex.trellis.core.world.LastPlanted;
import dev.acemagex.trellis.core.world.PestEntity;
import dev.acemagex.trellis.core.world.Pressed;
import dev.acemagex.trellis.core.world.SeedItem;
import dev.acemagex.trellis.core.world.TileBlocks;
import dev.acemagex.trellis.core.world.TileEntity;
import dev.acemagex.trellis.core.world.TrellisData;
import dev.acemagex.trellis.core.world.TrellisRegistry;
import dev.acemagex.trellis.core.world.Unlocks;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * The wiring's server rows, {@code /trellis test row garden-<name>} (test switch only): each lays its own ground over a
 * corner of chunks it keeps loaded, begins a garden there through {@link GardenBegins} with a stand-in's own seeds, plays
 * it through the gardening tool's own clicks and Stint's api, and logs {@code [trellis-test] <name> ok} or {@code FAIL
 * <why>}. A row is a script of stages over server ticks. It needs {@code -Dheddle.test=true} (a stand-in may hold a
 * session only then) and {@code -Dstint.test=true} (Stint's own restart in one server).
 */
final class GardenRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int Y = 200;
    /** Ticks between a row letting its ground go and its verdict: a server stopping with chunks still being made may hang. */
    private static final int SETTLE = 100;
    /** A pest looks whether its garden is over only from its sixth tick on. */
    private static final int GONE = 10;
    private static final List<Script> RUNNING = new ArrayList<>();
    private static int slot;
    /** Each garden's end, by its record's key: the reason, and what it was put down to. */
    private static final Map<String, String> ENDS = new HashMap<>();

    private static final List<String> FIRST = ids("trellis_test", "dewcap", "glimmerbean", "thimbleroot", "hushmoss");
    private static final List<String> QUICK = ids("trellis_test_quick", "ash", "bell", "clover", "dill");
    private static final String ELDER = "trellis_test_quick:elder";
    private static final String NIBBLER = "trellis_test:nibbler";
    private static final String GRUBLING = "trellis_test:grubling";

    private GardenRows() {
    }

    private static List<String> ids(final String namespace, final String... paths) {
        return java.util.Arrays.stream(paths).map(p -> namespace + ":" + p).toList();
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("trellis").requires(s -> s.hasPermission(2))
                .then(Commands.literal("test")
                        .then(Commands.literal("row").then(Commands.argument("name", StringArgumentType.word()).executes(GardenRows::row)))
                        .then(Commands.literal("garden").then(Commands.argument("from", BlockPosArgument.blockPos()).then(Commands.argument("to", BlockPosArgument.blockPos())
                                .then(Commands.argument("species", StringArgumentType.greedyString()).executes(GardenRows::garden))))))));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            for (final Script s : List.copyOf(RUNNING)) if (s.tick()) RUNNING.remove(s);
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> RUNNING.clear());
        NeoForge.EVENT_BUS.addListener(StintEndedEvent.class, e -> ENDS.put(e.record().identity().asKey(), e.reason() + e.detail().map(d -> " " + key(d)).orElse("")));
    }

    /** A garden of Stint's begun by the player who types it, with no plot staked and no sockets. */
    private static int garden(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Optional<Component> why = GardenBegins.begin(c.getSource().getPlayerOrException(), BlockPosArgument.getLoadedBlockPos(c, "from"),
                BlockPosArgument.getLoadedBlockPos(c, "to"), List.of(StringArgumentType.getString(c, "species").trim().split(" +")));
        c.getSource().sendSuccess(() -> why.orElse(Component.literal("trellis: garden begun")), false);
        return why.isEmpty() ? 1 : 0;
    }

    // ---- a row as a script -----------------------------------------------------------------------------------------

    private static final class Failed extends RuntimeException {
        Failed(final String why) {
            super(why, null, false, false);
        }
    }

    private static void check(final boolean right, final Supplier<String> why) {
        if (!right) throw new Failed(why.get());
    }

    private record Stage(String what, int timeout, BooleanSupplier until, Runnable then) {
    }

    private static final class Script {
        final String row;
        final Deque<Stage> stages = new ArrayDeque<>();
        final List<Runnable> cleanup = new ArrayList<>();
        int waited;
        String verdict;
        int settling;

        Script(final String row) {
            this.row = row;
        }

        Script run(final Runnable what) {
            return when("", 1, () -> true, what);
        }

        Script after(final int ticks, final Runnable what) {
            final int[] n = {0};
            return when("", ticks + 5, () -> n[0]++ >= ticks, what);
        }

        Script when(final String what, final int timeout, final BooleanSupplier until, final Runnable then) {
            stages.add(new Stage(what, timeout, until, then));
            return this;
        }

        boolean tick() {
            if (verdict == null) {
                play();
                return false;
            }
            if (++settling < SETTLE) return false;
            LOG.info("[trellis-test] {} {}", row, verdict.isEmpty() ? "ok" : "FAIL " + verdict);
            return true;
        }

        private void play() {
            try {
                while (!stages.isEmpty()) {
                    final Stage s = stages.peek();
                    if (!s.until().getAsBoolean()) {
                        if (++waited > s.timeout()) throw new Failed("waited " + s.timeout() + " ticks for " + s.what());
                        return;
                    }
                    stages.poll();
                    waited = 0;
                    s.then().run();
                }
                verdict = "";
            } catch (final Failed f) {
                verdict = f.getMessage();
            } catch (final RuntimeException ex) {
                LOG.error("Trellis: row {} threw", row, ex);
                verdict = "threw " + ex;
            }
            for (final Runnable c : cleanup) {
                try {
                    c.run();
                } catch (final RuntimeException ex) {
                    LOG.warn("Trellis: row {}'s clean-up threw: {}", row, ex.toString());
                }
            }
        }
    }

    // ---- the ground, and what stands on it -------------------------------------------------------------------------

    /** A rectangle of grass blocks on stone, its chunks kept loaded by the row. */
    private static final class Plot {
        final ServerLevel level;
        final BlockPos origin;
        final int width;
        final int depth;
        final List<ChunkPos> chunks = new ArrayList<>();
        /** The garden begun on it last. */
        String key = "";

        Plot(final ServerLevel level, final int width, final int depth) {
            this.level = level;
            this.width = width;
            this.depth = depth;
            final int cx = (level.getSharedSpawnPos().getX() >> 4) + 60 + 10 * (slot % 16);
            final int cz = (level.getSharedSpawnPos().getZ() >> 4) - 60 - 10 * (slot / 16);
            slot++;
            this.origin = new BlockPos(cx * 16 - 4, Y, cz * 16 - 4);
            for (int x = cx - 1; x <= (origin.getX() + width) >> 4; x++) for (int z = cz - 1; z <= (origin.getZ() + depth) >> 4; z++) chunks.add(new ChunkPos(x, z));
            force(true);
            for (final ChunkPos c : chunks) level.getChunk(c.x, c.z);
            fill(-2, -1, Blocks.STONE);
            fill(0, 0, Blocks.GRASS_BLOCK);
            fill(1, 5, Blocks.AIR);
        }

        private void fill(final int from, final int to, final Block with) {
            for (final BlockPos p : BlockPos.betweenClosed(origin.offset(-2, from, -2), origin.offset(width + 1, to, depth + 1))) level.setBlock(p, with.defaultBlockState(), 2);
        }

        void force(final boolean on) {
            for (final ChunkPos c : chunks) level.setChunkForced(c.x, c.z, on);
        }

        boolean anyLoaded() {
            return chunks.stream().anyMatch(c -> level.getChunkSource().hasChunk(c.x, c.z));
        }

        /** Every chunk it keeps loaded ticks the entities in it: forcing a chunk asks for that, and it may come seconds later. */
        boolean ticking() {
            return chunks.stream().allMatch(c -> level.isPositionEntityTicking(new BlockPos(c.getMiddleBlockX(), Y, c.getMiddleBlockZ())));
        }

        BlockPos far() {
            return origin.offset(width - 1, 0, depth - 1);
        }

        Optional<StintBoard> find() {
            return StintBoard.at(level, origin).map(b -> (StintBoard) b);
        }

        StintBoard board() {
            return find().orElseThrow(() -> new Failed("there is no garden on the plot"));
        }

        RecordView record() {
            return board().record().orElseThrow();
        }

        GardenRun run() {
            return board().run().orElseThrow(() -> new Failed("the garden is not in memory"));
        }

        String end() {
            return ENDS.getOrDefault(key, "none");
        }

        boolean plays() {
            return find().flatMap(StintBoard::play).isPresent();
        }

        GardenSession session() {
            return board().play().orElseThrow(() -> new Failed("the garden cannot be read"));
        }

        long deadline() {
            return record().steps().get(0).deadline().orElse(-1);
        }

        BlockPos at(final Tile t) {
            return origin.offset(t.x(), 0, t.z());
        }

        /** Every block of its three layers. */
        List<BlockState> blocks() {
            final List<BlockState> out = new ArrayList<>();
            for (final BlockPos p : BlockPos.betweenClosed(origin, far().above(2))) out.add(level.getBlockState(p));
            return out;
        }

        List<PestEntity> pests() {
            return level.getEntitiesOfClass(PestEntity.class, new AABB(origin.getX(), Y, origin.getZ(), origin.getX() + width, Y + 4, origin.getZ() + depth).inflate(16), Entity::isAlive);
        }

        /** Runs inside the garden's next tick, where its rules may be changed. */
        void next(final Consumer<GardenSession> what) {
            run().testNext = what;
        }

        /** Interior tiles with nothing on them, untilled, side by side in a row: as many as asked. */
        List<Tile> free(final int n) {
            final GardenSession s = session();
            for (int z = 1; z < depth - 1; z++) {
                final List<Tile> row = new ArrayList<>();
                for (int x = 1; x < width - 1; x++) {
                    final Tile t = new Tile(x, z);
                    final TileState st = s.tile(t);
                    if (st.empty() && !st.tilled()) row.add(t);
                    else row.clear();
                    if (row.size() == n) return row;
                }
            }
            throw new Failed("no " + n + " free tiles in a row on this board");
        }

        /** Every block of the board is what the rules say stands there, and reads back as it, and every pest they keep has its one entity. */
        void agrees() {
            final GardenSession s = session();
            final BoardWorld w = board().world();
            for (int z = 0; z < depth; z++) {
                for (int x = 0; x < width; x++) {
                    final Tile t = new Tile(x, z);
                    final Top top = s.tile(t).top();
                    final String id = top instanceof Top.Plant p ? p.species() : top instanceof Top.Weed d ? d.type() : null;
                    if (id != null) {
                        check(level.getBlockEntity(w.ground(t).above()) instanceof TileEntity e && e.id().equals(id), () -> "what stands at " + t + " does not say it is " + id);
                    }
                    w.place((pos, state) -> {
                        final BlockState found = level.getBlockState(pos);
                        check(found == state, () -> "at " + t + " stands " + found + ", and the rules say " + state);
                    }, t, s.tile(t), false);
                    check(w.read(t).equals(Optional.of(s.tile(t))), () -> "the blocks at " + t + " read back as " + w.read(t) + ", and the rules say " + s.tile(t));
                }
            }
            onePestEach();
        }

        void onePestEach() {
            final List<UUID> rules = session().pests().stream().map(PestState::id).sorted().toList();
            final List<UUID> there = pests().stream().map(Entity::getUUID).sorted().toList();
            check(rules.equals(there), () -> "the rules keep " + rules.size() + " pest(s), and " + there.size() + " entities stand there");
        }

        /** The plot afterwards: no garden, no held tile, no weed, no pest. */
        void over() {
            check(find().isEmpty(), () -> "the garden is still there");
            int tiles = 0;
            for (final BlockPos p : BlockPos.betweenClosed(origin, far().above())) {
                final BlockState s = level.getBlockState(p);
                if (!TrellisRegistry.isTile(s.getBlock())) continue;
                tiles++;
                check(!s.getValue(TileBlocks.HELD), () -> "a tile is still held: " + s);
                check(!s.hasProperty(TileBlocks.EDGE) || !s.getValue(TileBlocks.EDGE), () -> "the edge is still marked: " + s);
                check(!(s.getBlock() instanceof TileBlocks.Weed), () -> "a weed is left");
                check(!(s.getBlock() instanceof TileBlocks.Plant) || !s.getValue(TileBlocks.DRY) && !s.getValue(TileBlocks.POLLINATING) && !s.getValue(TileBlocks.DEFENDED), () -> "a plant is left as it was in play: " + s);
            }
            final int n = tiles;
            check(n >= width * depth - 1, () -> "only " + n + " garden blocks are left on the plot");
            check(pests().isEmpty(), () -> pests().size() + " pest(s) left");
        }
    }

    // ---- stand-ins -------------------------------------------------------------------------------------------------

    private static FakePlayer standIn(final Plot plot, final String name) {
        final FakePlayer p = FakePlayerFactory.get(plot.level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name));
        p.moveTo(plot.origin.getX() - 1.5, Y + 1, plot.origin.getZ() - 1.5, 0F, 0F);
        p.getInventory().clearContent();
        p.setGameMode(GameType.SURVIVAL);
        leave(p);
        return p;
    }

    private static void leave(final FakePlayer p) {
        for (final var v : List.copyOf(HeddleApi.activities().list(p))) HeddleApi.activities().get(p, v.kind(), v.key()).ifPresent(Activity::end);
    }

    private static void give(final FakePlayer p, final List<String> species, final int n) {
        for (final String s : species) p.getInventory().add(SeedItem.of(s, n));
    }

    private static int seeds(final FakePlayer p, final String species) {
        return p.getInventory().items.stream().filter(i -> species.equals(SeedItem.species(i))).mapToInt(ItemStack::getCount).sum();
    }

    private static void hold(final FakePlayer p, final Mode mode) {
        final ItemStack tool = new ItemStack(TrellisRegistry.GARDENING_TOOL.get());
        tool.set(TrellisRegistry.MODE.get(), mode);
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        p.getInventory().selected = 8;
        p.setItemInHand(InteractionHand.MAIN_HAND, tool);
    }

    /** A right-click on a tile's ground with the gardening tool, as the server takes one from a player. */
    private static void click(final Plot plot, final FakePlayer p, final Mode mode, final Tile t) {
        hold(p, mode);
        final BlockPos pos = plot.at(t);
        p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false)));
    }

    private static void planted(final Plot plot, final FakePlayer p, final Tile t, final String species) {
        StintApi.stints().act(p, plot.board().identity(), TrellisWiring.STEP, new GardenAct.Plant(t, species, false));
        accepted(plot, p.getScoreboardName() + "'s planting");
    }

    private static void accepted(final Plot plot, final String what) {
        final String why = plot.run().lastRefusal;
        check(why == null, () -> what + " was refused: " + why);
    }

    private static void refused(final Plot plot, final String key, final String what) {
        final String why = plot.run().lastRefusal;
        check(key.equals(why), () -> what + " was " + (why == null ? "taken" : "refused as " + why) + ", not refused as " + key);
    }

    private static String begin(final Plot plot, final FakePlayer p, final List<String> four) {
        final String said = GardenBegins.begin(p, plot.origin, plot.far(), four).map(GardenRows::key).orElse("begun");
        if (said.equals("begun")) plot.key = plot.board().identity().asKey();
        return said;
    }

    private static String key(final Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString();
    }

    /** Begins a garden with a stand-in's own seeds, or fails the row. */
    private static void begun(final Plot plot, final FakePlayer p, final List<String> four) {
        give(p, four, 1);
        final String said = begin(plot, p, four);
        check(said.equals("begun"), () -> "beginning was refused: " + said);
    }

    private static int holders(final Plot plot) {
        return plot.record().holders().size();
    }

    private static int mattock(final Plot plot) {
        return plot.session().available(Mode.MATTOCK);
    }

    /** The world's clock, the one Stint's deadlines are on, set forward. */
    private static void clock(final Plot plot, final long to) {
        ((ServerLevelData) plot.level.getServer().overworld().getLevelData()).setGameTime(to);
    }

    /** As after a restart, in one server: Stint's records saved, read back, and its engine made anew. */
    private static void restart(final Plot plot) {
        command(plot, "stint test restart");
    }

    private static void command(final Plot plot, final String line) {
        plot.level.getServer().getCommands().performPrefixedCommand(plot.level.getServer().createCommandSourceStack(), line);
    }

    // ---- the rows --------------------------------------------------------------------------------------------------

    private static int row(final CommandContext<CommandSourceStack> c) {
        final String name = StringArgumentType.getString(c, "name");
        final ServerLevel level = c.getSource().getLevel();
        final Script s = new Script(name);
        final boolean known = switch (name) {
            case "garden-plot-ticks" -> plotTicks(s, plot(s, level, 12, 12));
            case "garden-begin" -> begins(s, plot(s, level, 26, 26));
            case "garden-win" -> win(s, plot(s, level, 12, 12), plot(s, level, 12, 12));
            case "garden-party" -> party(s, plot(s, level, 12, 12));
            case "garden-leave" -> leaves(s, plot(s, level, 14, 14));
            case "garden-unload" -> unload(s, plot(s, level, 26, 14));
            case "garden-restart" -> restarted(s, plot(s, level, 14, 14));
            case "garden-deadline" -> deadline(s, plot(s, level, 14, 14));
            case "garden-changed" -> changed(s, plot(s, level, 12, 12), plot(s, level, 12, 12), plot(s, level, 12, 12));
            case "garden-finished" -> finished(s, plot(s, level, 12, 12), plot(s, level, 12, 12));
            case "garden-pests" -> pests(s, plot(s, level, 14, 14));
            case "garden-unseen" -> unseen(s, plot(s, level, 12, 12));
            case "garden-caught" -> caught(s, plot(s, level, 12, 12));
            case "garden-pace" -> pace(s, plot(s, level, 14, 14));
            case "garden-dug" -> dug(s, plot(s, level, 12, 12));
            case "garden-sockets" -> sockets(s, plot(s, level, 12, 12));
            case "garden-ring" -> ring(s, plot(s, level, 14, 14));
            case "garden-mana" -> manaRing(s, plot(s, level, 12, 12));
            case "garden-modes" -> modes(s, plot(s, level, 12, 12));
            case "garden-nodata" -> nodata(s, plot(s, level, 12, 12));
            default -> false;
        };
        c.getSource().sendSuccess(() -> Component.literal("trellis: " + (known ? "running " : "no row ") + name), false);
        if (known) RUNNING.add(s);
        return known ? 1 : 0;
    }

    private static Plot plot(final Script s, final ServerLevel level, final int width, final int depth) {
        final Plot plot = new Plot(level, width, depth);
        s.cleanup.add(() -> {
            if (plot.find().isPresent()) command(plot, "stint prune " + plot.origin.getX() + " " + plot.origin.getY() + " " + plot.origin.getZ());
            plot.force(false);
        });
        // a pest made on a chunk that ticks no entities yet stands there unseen until it does: in the full pack that was about
        // two seconds after forcing, likely C2ME's doing (B-211, 2026-12-18; a bare server never showed it), so no row goes on
        // until its plot ticks
        s.when("the plot's chunks to tick entities", 400, plot::ticking, () -> { });
        return plot;
    }

    /** A fresh plot's chunks tick entities by the time its row begins a garden there: a pest made on it at once moves at once. */
    private static boolean plotTicks(final Script s, final Plot plot) {
        final net.minecraft.world.entity.item.ItemEntity[] e = new net.minecraft.world.entity.item.ItemEntity[1];
        s.run(() -> {
            check(plot.ticking(), () -> "the plot's chunks tick no entities yet");
            e[0] = new net.minecraft.world.entity.item.ItemEntity(plot.level, plot.origin.getX() + 1.5, Y + 1, plot.origin.getZ() + 1.5,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK));
            e[0].setNeverPickUp();
            plot.level.addFreshEntity(e[0]);
            s.cleanup.add(() -> e[0].discard());
        }).after(5, () -> check(e[0].tickCount >= 4, () -> "an entity put on the plot ticked " + e[0].tickCount + " times in 5 ticks"));
        return true;
    }

    /** A refused begin changes nothing; one that is taken takes four seeds, lays the board and sets the tier's timer. */
    private static boolean begins(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_a");
        s.run(() -> {
            for (final BlockPos p : BlockPos.betweenClosed(plot.origin.above(), plot.far().above())) {
                switch (Math.floorMod(p.getX() + p.getZ(), 4)) {
                    case 0 -> plot.level.setBlock(p, Blocks.SHORT_GRASS.defaultBlockState(), 2);
                    case 1 -> {
                        plot.level.setBlock(p, Blocks.TALL_GRASS.defaultBlockState(), 2 | 16);
                        plot.level.setBlock(p.above(), Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
                    }
                    case 2 -> plot.level.setBlock(p, Blocks.SNOW.defaultBlockState(), 2);
                    default -> { }
                }
            }
            final List<String> bred = List.of(FIRST.get(0), FIRST.get(1), FIRST.get(2), "trellis_test:moonbell");
            refusedBegin(plot, a, FIRST, "trellis.refuse.begin.seeds");
            give(a, FIRST, 2);
            give(a, List.of("trellis_test:moonbell"), 2);
            refusedBegin(plot, a, FIRST.subList(0, 3), "trellis.refuse.begin.four");
            refusedBegin(plot, a, bred, "trellis.refuse.begin.locked");
            plot.level.setBlock(plot.origin.offset(3, 0, 3), Blocks.STONE.defaultBlockState(), 2);
            refusedBegin(plot, a, FIRST, "trellis.stake.ground");
            plot.level.setBlock(plot.origin.offset(3, 0, 3), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            a.moveTo(plot.origin.getX() - 12, Y + 1, plot.origin.getZ());
            refusedBegin(plot, a, FIRST, "trellis.refuse.begin.far");
            a.moveTo(plot.origin.getX() - 1.5, Y + 1, plot.origin.getZ() - 1.5);
            a.setGameMode(GameType.CREATIVE);
            refusedBegin(plot, a, FIRST, "heddle.activity.not_survival");
            a.setGameMode(GameType.SURVIVAL);
            for (final String sp : FIRST) check(seeds(a, sp) == 2, () -> "a refused begin took a seed of " + sp);

            final long now = plot.level.getServer().overworld().getGameTime();
            final String said = begin(plot, a, FIRST);
            check(said.equals("begun"), () -> "beginning was refused: " + said);
            for (final String sp : FIRST) check(seeds(a, sp) == 1, () -> seeds(a, sp) + " seeds of " + sp + " are left, not 1");
            check(plot.deadline() == now + 540 * 20, () -> "the timer runs out in " + (plot.deadline() - now) + " ticks, not tier 1's " + 540 * 20);
            LOG.info("[trellis-test] garden-begin: a board of {} x {} laid in {} ms", plot.width, plot.depth, String.format(java.util.Locale.ROOT, "%.1f", GardenMechanic.begunNanos / 1e6));
            plot.agrees();
            check(plot.level.getBlockState(plot.origin).getValue(TileBlocks.EDGE), () -> "the corner is no edge");
        }).after(60, () -> {
            check(plot.find().isPresent(), () -> "the garden failed by its own blocks");
            plot.agrees();
            check(plot.session().now() >= 55, () -> "it ticked " + plot.session().now() + " times in 60");
            for (final BlockPos p : BlockPos.betweenClosed(plot.origin.above(2), plot.far().above(2))) check(plot.level.getBlockState(p).isAir(), () -> "above the board stands " + plot.level.getBlockState(p));
            // what a begin costs once the server is warm: the same plot again and again
            final List<String> took = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                command(plot, "stint reset " + plot.origin.getX() + " " + plot.origin.getY() + " " + plot.origin.getZ());
                plot.fill(0, 0, Blocks.GRASS_BLOCK);
                plot.fill(1, 5, Blocks.AIR);
                begun(plot, a, FIRST);
                took.add(String.format(java.util.Locale.ROOT, "%.1f", GardenMechanic.begunNanos / 1e6));
            }
            LOG.info("[trellis-test] garden-begin: laid again eight times in {} ms", took);
        });
        return true;
    }

    private static void refusedBegin(final Plot plot, final FakePlayer p, final List<String> four, final String key) {
        final List<BlockState> was = plot.blocks();
        final String said = begin(plot, p, four);
        check(said.equals(key), () -> "beginning was answered " + said + ", not " + key);
        check(plot.find().isEmpty(), () -> "a begin refused as " + key + " left a garden");
        check(plot.blocks().equals(was), () -> "a begin refused as " + key + " changed a block");
        check(HeddleApi.activities().list(p).isEmpty(), () -> "a begin refused as " + key + " left a session");
    }

    /** A whole garden by the tool's clicks: two win it, one who left does not; and what it leaves. */
    private static boolean win(final Script s, final Plot plot, final Plot next) {
        final FakePlayer a = standIn(plot, "garden_win_a");
        final FakePlayer b = standIn(plot, "garden_win_b");
        final FakePlayer c = standIn(plot, "garden_win_c");
        final List<Tile> t = new ArrayList<>();
        s.run(() -> {
            begun(plot, a, QUICK);
            click(plot, b, Mode.FIST, new Tile(0, 0));
            click(plot, c, Mode.FIST, new Tile(0, 0));
            check(holders(plot) == 3, () -> "it has " + holders(plot) + " gardeners, not 3");
            t.addAll(plot.free(3));
            click(plot, a, Mode.MATTOCK, t.get(0));
            accepted(plot, "tilling");
            click(plot, b, Mode.MATTOCK, t.get(1));
            click(plot, a, Mode.MATTOCK, t.get(2));
        }).after(2, () -> {
            // the first seed in hand, by a click on tilled soil; the other named, as the picker will
            click(plot, a, Mode.FIST, t.get(0));
            accepted(plot, "planting by a click");
            planted(plot, b, t.get(1), QUICK.get(1));
        }).after(2, plot::agrees).when("two plants fully grown", 100, () -> stage(plot, t.get(0)) == 3 && stage(plot, t.get(1)) == 3, () -> {
            click(plot, a, Mode.BRUSH, t.get(0));
            click(plot, a, Mode.BRUSH, t.get(1));
            accepted(plot, "the brush");
        }).when("a bred seed", 60, () -> plot.session().view().hand().stream().anyMatch(h -> h.bred() && h.species().equals(ELDER)), () -> {
            click(plot, b, Mode.FIST, t.get(2));
            accepted(plot, "planting the bred seed");
            check(plot.session().tile(t.get(2)).top() instanceof Top.Plant p && p.species().equals(ELDER) && p.defended(), () -> "what was planted is " + plot.session().tile(t.get(2)));
            leave(c);
            check(holders(plot) == 2, () -> "it has " + holders(plot) + " gardeners after one left");
        }).when("the garden to be won", 120, () -> plot.find().isEmpty(), () -> {
            plot.over();
            check(Unlocks.get(a).contains(ELDER) && Unlocks.get(b).contains(ELDER), () -> "its gardeners unlocked " + Unlocks.get(a) + " and " + Unlocks.get(b));
            check(!Unlocks.get(c).contains(ELDER), () -> "one who left before the end unlocked it too");
            for (final FakePlayer p : List.of(a, b)) check(HeddleApi.activities().list(p).isEmpty(), () -> p.getScoreboardName() + "'s session still runs");
            check(QUICK.stream().allMatch(q -> seeds(a, q) == 0), () -> "seeds came back");
            final BlockState bred = plot.level.getBlockState(plot.at(t.get(2)).above());
            check(bred.getBlock() instanceof TileBlocks.Plant && bred.getValue(TileBlocks.STAGE) == 3, () -> "where the bred plant stood is " + bred);
            harvests(plot, a, t.get(2), ELDER, 2, Map.of(Items.GLOW_BERRIES, 1));
            // the seed's tooltip, asked for as the game asks: the winner's says nothing of a lock, the leaver's does
            check(told(plot, a).equals(ELDER_LINES), () -> "the elder's seed tells one who won it " + told(plot, a));
            check(told(plot, c).equals(Stream.concat(ELDER_LINES.stream(), Stream.of("trellis.seed.locked")).toList()), () -> "the elder's seed tells one who left " + told(plot, c));
            final BlockPos young = plot.at(t.get(1)).above();
            plot.level.setBlock(young, plot.level.getBlockState(young).setValue(TileBlocks.STAGE, 1), 2);
            harvests(plot, a, t.get(1), QUICK.get(1), 1, Map.of());
            // what the unlock is for: bringing it to another plot
            final List<String> four = List.of(ELDER, QUICK.get(0), QUICK.get(1), QUICK.get(2));
            a.moveTo(next.origin.getX(), Y + 1, next.origin.getZ());
            c.moveTo(next.origin.getX(), Y + 1, next.origin.getZ());
            give(c, four, 1);
            final String stranger = begin(next, c, four);
            check(stranger.equals("trellis.refuse.begin.locked"), () -> "one who never won it was answered " + stranger);
            begun(next, a, four);
        });
        return true;
    }

    private static final List<String> ELDER_LINES = List.of("trellis.seed.tier_crossbreed", "trellis.seed.growth", "trellis.seed.water", "trellis.seed.worth", "trellis.seed.produce");

    /** Trellis's own lines in the tooltip of an elder's seed, by key. */
    private static List<String> told(final Plot plot, final FakePlayer p) {
        return SeedItem.of(ELDER, 1).getTooltipLines(Item.TooltipContext.of(plot.level), p, TooltipFlag.NORMAL).stream()
                .map(l -> l.getContents() instanceof TranslatableContents c ? c.getKey() : "").filter(k -> k.startsWith("trellis.seed.")).toList();
    }

    /** A player breaks an old garden's plant: its seeds, and what its species leaves, lie there. */
    private static void harvests(final Plot plot, final FakePlayer p, final Tile t, final String species, final int seeds, final Map<Item, Integer> besides) {
        final BlockPos at = plot.at(t).above();
        p.moveTo(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
        check(p.gameMode.destroyBlock(at), () -> "the plant at " + t + " would not break");
        int seed = 0;
        final Map<Item, Integer> other = new HashMap<>();
        for (final ItemEntity e : plot.level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2))) {
            if (species.equals(SeedItem.species(e.getItem()))) seed += e.getItem().getCount();
            else other.merge(e.getItem().getItem(), e.getItem().getCount(), Integer::sum);
            e.discard();
        }
        final int found = seed;
        check(found == seeds, () -> "harvesting " + species + " gave " + found + " of its seeds, not " + seeds);
        check(other.equals(besides), () -> "harvesting " + species + " gave " + other + " beside its seeds, not " + besides);
    }

    private static int stage(final Plot plot, final Tile t) {
        return plot.session().tile(t).top() instanceof Top.Plant p ? p.stage() : -1;
    }

    /** As many gardeners as the setting says, with the tool in hand; one pool of charges; one act a tile a tick. */
    private static boolean party(final Script s, final Plot plot) {
        final List<FakePlayer> p = new ArrayList<>();
        for (final String n : List.of("a", "b", "c", "d", "e")) p.add(standIn(plot, "garden_party_" + n));
        final GardenData data = TrellisData.get();
        final String[] said = new String[1];
        s.cleanup.add(0, () -> TrellisData.swapForTest(data));
        s.run(() -> {
            check(data.settings().party() == 4, () -> "the setting is " + data.settings().party());
            TrellisData.swapForTest(withParty(data, 3));
            begun(plot, p.get(0), QUICK);
            final StintStart empty = StintApi.stints().touch(p.get(1), new Touched.Block(plot.origin, Direction.UP, Vec3.atCenterOf(plot.origin)));
            check(empty instanceof StintStart.NotThis && holders(plot) == 1, () -> "an empty hand was answered " + empty.getClass().getSimpleName());
            for (int i = 1; i < 4; i++) click(plot, p.get(i), Mode.FIST, new Tile(0, 0));
            check(holders(plot) == 3 && !plot.board().holds(p.get(3)), () -> "with a setting of 3 it has " + holders(plot) + " gardeners");
            TrellisData.swapForTest(data);
            for (int i = 3; i < 5; i++) click(plot, p.get(i), Mode.FIST, new Tile(0, 0));
            check(holders(plot) == 4 && !plot.board().holds(p.get(4)), () -> "it has " + holders(plot) + " gardeners, not the setting's 4");

            final List<Tile> t = plot.free(4);
            final int before = mattock(plot);
            click(plot, p.get(0), Mode.MATTOCK, t.get(0));
            accepted(plot, "the first till");
            click(plot, p.get(1), Mode.MATTOCK, t.get(0));
            refused(plot, "trellis.refuse.busy", "a second act on the tile in one tick");
            check(mattock(plot) == before - 1, () -> "two acts on one tile left " + mattock(plot) + " charges of " + before);
            click(plot, p.get(1), Mode.MATTOCK, t.get(1));
            click(plot, p.get(2), Mode.MATTOCK, t.get(2));
            check(before == 3 && mattock(plot) == 0, () -> "three gardeners' tills left " + mattock(plot) + " of " + before);
            click(plot, p.get(3), Mode.MATTOCK, t.get(3));
            refused(plot, "trellis.refuse.no_charge", "a fourth gardener's till");

            leave(p.get(1));
            click(plot, p.get(4), Mode.FIST, new Tile(0, 0));
            check(holders(plot) == 4 && plot.board().holds(p.get(4)), () -> "a freed place was not taken");
            // what a client names is taken only within its player's reach; a click is the server's own
            final GardenAct near = new GardenAct.Plant(new Tile(0, 0), QUICK.get(0), false);
            final GardenAct far = new GardenAct.Plant(new Tile(plot.width - 1, plot.depth - 1), QUICK.get(0), false);
            plot.run().testCall = ctx -> {
                // said after the tick: Stint logs what is thrown inside it, and goes on
                try {
                    handed(plot, ctx, p.get(0), far, ActSource.CLIENT, "trellis.refuse.far");
                    handed(plot, ctx, p.get(0), far, ActSource.SERVER, "trellis.refuse.edge");
                    handed(plot, ctx, p.get(0), near, ActSource.CLIENT, "trellis.refuse.edge");
                    said[0] = "";
                } catch (final Failed f) {
                    said[0] = f.getMessage();
                }
            };
        }).after(5, () -> {
            check("".equals(said[0]), () -> said[0] == null ? "the garden did not tick" : said[0]);
            plot.agrees();
        });
        return true;
    }

    /** An act handed to the garden itself as Stint hands one over: the call's own context, with the player who sent it. */
    @SuppressWarnings("unchecked")
    private static void handed(final Plot plot, final LiveContext<Unit, GardenRun, GardenView> ctx, final FakePlayer from, final GardenAct act, final ActSource source, final String refused) {
        final var as = (LiveContext<Unit, GardenRun, GardenView>) Proxy.newProxyInstance(LiveContext.class.getClassLoader(), new Class<?>[] {LiveContext.class},
                (self, method, args) -> method.getName().equals("player") ? Optional.of(from) : method.invoke(ctx, args));
        GardenMechanic.INSTANCE.act(new LiveAct<>(as, act, source));
        refused(plot, refused, "a planting at " + act + " from " + source);
    }

    private static GardenData withParty(final GardenData d, final int party) {
        final Settings s = d.settings();
        return new GardenData(d.species(), d.pairs(), d.pests(), d.weeds(), d.tiers(), new Settings(s.startMana(), s.startSeeds(), party, s.caps(), s.refill(),
                s.maxCap(), s.waterBoost(), s.prices(), s.harvestStep(), s.harvestMax(), s.eatSeconds(), s.weedTilesCap(), s.board()));
    }

    /** A garden with a plant and a pest on its way to it, its board otherwise as it came. */
    private static void stocked(final Plot plot) {
        plot.next(g -> {
            g.testPutPlant(new Tile(plot.width - 3, plot.depth - 3), QUICK.get(0));
            g.testAddPest(NIBBLER, 1, 1);
        });
    }

    /** Nobody there: the rules and their pests stand still, and the timer runs on. Anybody with the tool takes it up. */
    private static boolean leaves(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_leave_a");
        final FakePlayer b = standIn(plot, "garden_leave_b");
        final long[] at = new long[2];
        final Vec3[] stood = new Vec3[1];
        s.run(() -> {
            begun(plot, a, QUICK);
            stocked(plot);
        }).after(50, () -> {
            plot.onePestEach();
            check(plot.pests().get(0).position().distanceTo(Vec3.atBottomCenterOf(plot.origin.offset(1, 1, 1))) > 0.7, () -> "the pest has not set out");
            leave(a);
            check(holders(plot) == 0, () -> "somebody still holds it");
            at[0] = plot.session().now();
            at[1] = plot.deadline();
        }).after(15, () -> stood[0] = plot.pests().get(0).position()).after(60, () -> {
            check(plot.session().now() == at[0], () -> "with nobody there it ticked on, " + (plot.session().now() - at[0]) + " times");
            check(plot.deadline() == at[1], () -> "its timer moved");
            plot.onePestEach();
            final double gone = plot.pests().get(0).position().distanceTo(stood[0]);
            check(gone < 0.1, () -> "with nobody there its pest walked " + gone + " blocks");
            click(plot, b, Mode.FIST, new Tile(0, 0));
            check(plot.board().holds(b), () -> "a second gardener could not take it up");
        }).after(60, () -> {   // longer than a pest may stand before it looks for a way again
            check(plot.session().now() >= at[0] + 55, () -> "taken up again it ticked " + (plot.session().now() - at[0]) + " times in 60");
            final double gone = plot.pests().get(0).position().distanceTo(stood[0]);
            check(gone > 0.7, () -> "taken up again its pest walked " + gone + " blocks");
            plot.agrees();
        });
        return true;
    }

    /** The plot unloads and comes back: the same garden, and each pest once. */
    private static boolean unload(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_unload_a");
        final GardenState[] was = new GardenState[1];
        final Entity[] pest = new Entity[1];
        s.run(() -> {
            begun(plot, a, QUICK);
            stocked(plot);
        }).after(40, () -> {
            leave(a);
            was[0] = plot.session().checkpoint();
            pest[0] = plot.pests().get(0);
            plot.force(false);
        }).when("the plot to unload", 2400, () -> !plot.anyLoaded(), () -> { }).after(100, () -> {
            check(!plot.plays() && !plot.anyLoaded(), () -> "the garden can be read with its plot unloaded");
            // not only out of sight: an entity the game keeps in memory would come back by itself
            check(pest[0].isRemoved(), () -> "its pest was never removed");
            plot.force(true);
        }).when("the garden to come back", 400, plot::plays, () -> { })
                // long enough for a pest of no garden's, saved with its chunk, to have given itself up
                .after(GONE + 5, () -> {
            check(plot.session().checkpoint().equals(was[0]), () -> "it came back another garden");
            plot.agrees();
            check(plot.pests().size() == 1 && plot.pests().get(0) != pest[0], () -> plot.pests().size() + " pests came back, not one made again");
            click(plot, a, Mode.FIST, new Tile(0, 0));
        }).after(30, () -> check(plot.session().now() > was[0].meta().tick() + 20, () -> "taken up again it does not tick"));
        return true;
    }

    /** Stint made anew from what it saved, mid-garden: the same garden, its pest neither lost nor doubled. */
    private static boolean restarted(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_restart_a");
        final GardenState[] was = new GardenState[1];
        final Entity[] pest = new Entity[1];
        s.run(() -> {
            begun(plot, a, QUICK);
            stocked(plot);
        }).after(40, () -> {
            final List<Tile> t = plot.free(1);
            click(plot, a, Mode.MATTOCK, t.get(0));
            accepted(plot, "a till");
            was[0] = plot.session().checkpoint();
            pest[0] = plot.pests().get(0);
            restart(plot);
            check(!plot.plays(), () -> "the garden was read before its plot was compared");
        }).when("the garden to be read back", 40, plot::plays, () -> check(plot.session().checkpoint().equals(was[0]), () -> "it is another garden"))
                .after(15, () -> {
                    check(plot.session().now() == was[0].meta().tick(), () -> "with nobody holding it, it ticked");
                    plot.agrees();
                    check(pest[0].isAlive(), () -> "its pest gave up while the garden could not be read");
                    click(plot, a, Mode.FIST, new Tile(0, 0));
                }).after(30, () -> {
                    check(plot.session().now() > was[0].meta().tick() + 20, () -> "taken up again it does not tick");
                    plot.agrees();
                });
        return true;
    }

    /** The tier's timer runs out with the plot unloaded: lost when it is back, and the plot put in order. */
    private static boolean deadline(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_deadline_a");
        s.run(() -> {
            begun(plot, a, QUICK);
            stocked(plot);
        }).after(20, () -> {
            plot.onePestEach();
            leave(a);
            plot.force(false);
        }).when("the plot to unload", 2400, () -> !plot.anyLoaded(), () -> {
            clock(plot, plot.deadline() + 10);
        }).after(100, () -> {
            check(plot.find().isPresent(), () -> "it ended with nothing loaded");
            plot.force(true);
        }).when("the loss", 400, () -> plot.find().isEmpty(), () -> { }).after(GONE, () -> {
            plot.over();
            check(plot.end().equals("FAILED trellis.end.timer"), () -> "it ended as " + plot.end());
            check(Unlocks.get(a).isEmpty(), () -> "a lost garden unlocked " + Unlocks.get(a));
        });
        return true;
    }

    /** A holder's own punch changes nothing; a block changed from outside loses the garden, and leaves the plot in order. */
    private static boolean changed(final Script s, final Plot plot, final Plot away, final Plot pruned) {
        final FakePlayer a = standIn(plot, "garden_changed_a");
        s.run(() -> {
            begun(plot, a, QUICK);
            stocked(plot);
        }).after(10, () -> {
            hold(a, Mode.FIST);
            for (final GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                a.setGameMode(mode);
                a.gameMode.destroyBlock(plot.origin.offset(2, 0, 2));
                check(TrellisRegistry.isTile(plot.level.getBlockState(plot.origin.offset(2, 0, 2)).getBlock()), () -> "a punch in " + mode + " broke a held tile");
            }
            a.setGameMode(GameType.SURVIVAL);
        }).after(20, () -> {
            check(plot.find().isPresent(), () -> "a punch lost the garden");
            plot.agrees();
            plot.next(g -> g.testPutPlant(new Tile(5, 5), QUICK.get(0)));
        }).after(5, () -> {
            check(plot.level.getBlockState(plot.origin.offset(5, 1, 5)).getBlock() instanceof TileBlocks.Plant, () -> "no plant stands on the tile that is changed");
            plot.level.setBlock(plot.origin.offset(5, 0, 5), Blocks.STONE.defaultBlockState(), 3);
        }).when("the garden to be lost", 100, () -> plot.find().isEmpty(), () -> { }).after(GONE, () -> {
            plot.over();
            check(plot.end().startsWith("FAILED stint.zone.disturbed"), () -> "it ended as " + plot.end());
            check(plot.level.getBlockState(plot.origin.offset(5, 0, 5)).is(Blocks.STONE), () -> "the block that was changed was changed again");
            check(plot.level.getBlockState(plot.origin.offset(5, 1, 5)).isAir(), () -> "the plant whose soil was taken hangs in the air");
            check(HeddleApi.activities().list(a).isEmpty(), () -> "its gardener's session still runs");
            check(QUICK.stream().allMatch(q -> seeds(a, q) == 0), () -> "seeds came back");
            // and what nobody holds breaks like any block
            a.gameMode.destroyBlock(plot.origin.offset(2, 0, 2));
            check(plot.level.getBlockState(plot.origin.offset(2, 0, 2)).isAir(), () -> "a tile of a garden that is over does not break");
            // another, changed while nobody watched it: its end is heard with no loading before it, and long after the change,
            // so nothing but the garden's own end takes the plant that stood there
            a.moveTo(away.origin.getX() - 1.5, Y + 1, away.origin.getZ() - 1.5);
            begun(away, a, QUICK);
            stocked(away);
        }).after(10, () -> away.next(g -> {
            g.testPutPlant(new Tile(5, 5), QUICK.get(0));
            // an obstacle cleared beside it would make the plant fall by itself
            for (final Tile t : List.of(new Tile(4, 5), new Tile(6, 5), new Tile(5, 4), new Tile(5, 6))) g.testEmpty(t);
        })).after(5, () -> {
            restart(away);
            away.level.setBlock(away.origin.offset(5, 0, 5), Blocks.STONE.defaultBlockState(), 2);
            check(away.level.getBlockState(away.origin.offset(5, 1, 5)).getBlock() instanceof TileBlocks.Plant, () -> "no plant stands on the tile that is changed unseen");
        }).when("the second garden to be lost", 100, () -> away.find().isEmpty(), () -> { }).after(GONE, () -> {
            away.over();
            check(away.end().equals("FAILED stint.zone.changed_while_down"), () -> "the second ended as " + away.end());
            check(away.level.getBlockState(away.origin.offset(5, 1, 5)).isAir(), () -> "the plant whose soil was taken unseen hangs in the air");
            // and one taken from under its tiles by an operator: they stay held, and break by hand
            a.moveTo(pruned.origin.getX() - 1.5, Y + 1, pruned.origin.getZ() - 1.5);
            leave(a);
            begun(pruned, a, QUICK);
            command(pruned, "stint prune " + pruned.origin.getX() + " " + pruned.origin.getY() + " " + pruned.origin.getZ());
            check(pruned.find().isEmpty() && pruned.level.getBlockState(pruned.origin).getValue(TileBlocks.HELD), () -> "pruned, its corner is " + pruned.level.getBlockState(pruned.origin));
            hold(a, Mode.FIST);
            a.gameMode.destroyBlock(pruned.origin);
            check(pruned.level.getBlockState(pruned.origin).isAir(), () -> "a held tile no garden holds does not break");
        });
        return true;
    }

    /** Completed from the console, a garden waits for a touch, its pests gone and nothing unlocked; reset, it is over at once. */
    private static boolean finished(final Script s, final Plot plot, final Plot reset) {
        final FakePlayer a = standIn(plot, "garden_finished_a");
        final FakePlayer b = standIn(plot, "garden_finished_b");
        final String at = " " + plot.origin.getX() + " " + plot.origin.getY() + " " + plot.origin.getZ();
        s.run(() -> {
            begun(plot, a, QUICK);
            stocked(plot);
        }).after(10, () -> {
            plot.onePestEach();
            command(plot, "stint complete" + at);
            check(plot.find().isPresent(), () -> "completed from the console it did not wait");
        }).after(GONE, () -> {
            check(plot.pests().isEmpty(), () -> "its pests stay while it waits");
            check(plot.find().isPresent(), () -> "it did not wait for a touch");
            click(plot, a, Mode.FIST, new Tile(0, 0));
            plot.over();
            check(Unlocks.get(a).isEmpty(), () -> "completed by a command it unlocked " + Unlocks.get(a));
            a.moveTo(reset.origin.getX() - 1.5, Y + 1, reset.origin.getZ() - 1.5);
            begun(reset, a, QUICK);
            stocked(reset);
        }).after(10, () -> {
            reset.onePestEach();
            command(reset, "stint reset " + reset.origin.getX() + " " + reset.origin.getY() + " " + reset.origin.getZ());
            check(reset.find().isEmpty() && reset.end().equals("RESET_BY_COMMAND"), () -> "reset, it ended as " + reset.end());
        }).after(GONE, () -> {
            reset.over();
            // what stands on an old garden cleared away, its soil is ground to stake again
            reset.fill(1, 5, Blocks.AIR);
            a.moveTo(reset.origin.getX() - 1.5, Y + 1, reset.origin.getZ() - 1.5);
            begun(reset, a, QUICK);
            // a friend who would begin one just there is refused, and not taken into this one
            b.moveTo(reset.origin.getX() - 1.5, Y + 1, reset.origin.getZ() - 1.5);
            hold(b, Mode.MATTOCK);
            give(b, QUICK, 1);
            final String said = begin(reset, b, QUICK);
            check(said.equals("trellis.refuse.begin.overlap"), () -> "a garden staked over one in play was answered " + said);
            check(holders(reset) == 1 && !reset.board().holds(b), () -> "who tried holds the garden in play");
            check(QUICK.stream().allMatch(q -> seeds(b, q) == 1), () -> "and lost seeds");
        }).after(5, reset::agrees);
        return true;
    }

    /** Pests through Stint: what they report reaches the rules, and who may hurt one. */
    private static boolean pests(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_pests_a");
        final FakePlayer b = standIn(plot, "garden_pests_b");
        final Tile plant = new Tile(6, 6);
        s.run(() -> {
            begun(plot, a, QUICK);
            plot.next(g -> g.testAddPest(NIBBLER, 3, 3));
        }).after(5, () -> {
            final PestEntity e = plot.pests().get(0);
            check(health(plot) == 2, () -> "it starts with health " + health(plot));
            hold(b, Mode.FIST);
            punch(e, b);
            check(health(plot) == 2, () -> "one who holds no place here hurt it");
            hold(a, Mode.MATTOCK);
            punch(e, a);
            check(health(plot) == 2, () -> "the mattock hurt it");
            hold(a, Mode.FIST);
            punch(e, a);
            check(health(plot) == 1, () -> "a fist left it health " + health(plot));
            punch(e, a);
            check(plot.session().pests().isEmpty() && !e.isAlive(), () -> "two fists did not finish it");
            plot.next(g -> {
                g.testPutPlant(plant, QUICK.get(0));
                g.testAddPest(NIBBLER, 5, 6);
            });
        }).when("a pest to eat the plant beside it", 600, () -> plot.session().tile(plant).empty() && !plot.session().pests().isEmpty() && plot.session().now() > 60, () -> {
            final PestEntity e = plot.pests().get(0);
            e.kill();
            check(plot.session().pests().isEmpty() && !e.isAlive(), () -> "/kill did not remove it from the rules");
            plot.next(g -> g.testAddPest(NIBBLER, 3, 3));
        }).after(5, () -> {
            leave(a);
            plot.pests().get(0).kill();
        }).after(30, () -> {
            check(plot.session().pests().size() == 1 && plot.pests().isEmpty(), () -> "killed with nobody there, " + plot.session().pests().size() + " in the rules and " + plot.pests().size() + " about");
            click(plot, a, Mode.FIST, new Tile(0, 0));
        }).after(30, plot::onePestEach);
        return true;
    }

    private static int health(final Plot plot) {
        return plot.session().pests().iterator().next().health();
    }

    private static void punch(final PestEntity e, final ServerPlayer by) {
        e.hurt(by.damageSources().playerAttack(by), 1);
    }

    /** Stands in for Helve, which opens nothing for a stand-in player: the ring opened last, and what was said of it since. */
    private static final class Shown implements Fans, FanHandle {
        private Fan fan;
        private FanOwner owner;
        private ServerPlayer player;
        private boolean live;
        int opened;
        final Map<String, FanChoice> drawn = new HashMap<>();
        final Map<String, FanChoice> changed = new HashMap<>();

        @Override
        public Optional<FanHandle> open(final ServerPlayer to, final Fan what, final FanOwner by) {
            close();
            fan = what;
            owner = by;
            player = to;
            live = true;
            opened++;
            drawn.clear();
            changed.clear();
            return Optional.of(this);
        }

        @Override
        public Optional<FanHandle> of(final ServerPlayer whose) {
            return live && whose == player ? Optional.of(this) : Optional.empty();
        }

        @Override
        public ResourceLocation kind() {
            return fan.kind();
        }

        @Override
        public boolean live() {
            return live;
        }

        @Override
        public void draw(final FanChoice c) {
            drawn.put(c.key(), c);
        }

        @Override
        public void changed(final FanChoice c) {
            changed.put(c.key(), c);
        }

        @Override
        public void close() {
            if (!live) return;
            live = false;
            owner.closed(player);
        }

        void pick(final String key) {
            check(live && fan.choices().stream().anyMatch(c -> c.key().equals(key)), () -> "no ring with " + key + " is open");
            live = false;
            owner.picked(player, key);
        }

        boolean shows(final ResourceLocation kind) {
            return live && fan.kind().equals(kind);
        }

        /** What stands under a choice now. */
        Component tag(final String key) {
            final FanChoice opened = fan.choices().stream().filter(c -> c.key().equals(key)).findFirst().orElseThrow(() -> new Failed("no choice " + key));
            return changed.getOrDefault(key, drawn.getOrDefault(key, opened)).tag();
        }

        Optional<String> middle() {
            return fan.choices().stream().filter(FanChoice::middle).map(FanChoice::key).findFirst();
        }
    }

    private static Shown shown(final Script s) {
        final Shown out = new Shown();
        GardenRings.fans = () -> out;
        s.cleanup.add(() -> GardenRings.fans = HelveApi::fans);
        return out;
    }

    /** What a gardener's game sends of a press on a tile, standing beside it. */
    private static void press(final Plot plot, final FakePlayer p, final Mode mode, final Tile t, final boolean held) {
        hold(p, mode);
        p.moveTo(plot.origin.getX() + t.x() + 0.5, Y + 1, plot.origin.getZ() + t.z() - 0.5, 0F, 0F);
        GardeningTool.pressed(p, new Pressed(plot.at(t), held));
    }

    private static boolean grows(final Plot plot, final Tile t) {
        return plot.session().tile(t).top() instanceof Top.Plant;
    }

    /** A press on an empty tilled tile opens the ring of seeds, a second one plants the kind planted last, a hold leaves it, and a tile that is taken closes it. */
    private static boolean ring(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_ring");
        final FakePlayer b = standIn(plot, "garden_ring_b");
        final Shown shown = shown(s);
        s.cleanup.add(() -> List.of(a, b).forEach(p -> LastPlanted.forget(p.getUUID())));
        final List<Tile> t = new ArrayList<>();
        s.run(() -> {
            begun(plot, a, QUICK);
            t.addAll(plot.free(3));
            for (final Tile k : t) press(plot, a, Mode.MATTOCK, k, false);
        }).after(2, () -> {
            for (final Tile k : t) check(plot.session().tile(k).tilled(), () -> "a press did not till " + k);
            check(shown.opened == 0, () -> "a ring opened over untilled ground");
            press(plot, a, Mode.MATTOCK, t.get(0), false);
            check(shown.shows(GardenRings.SEEDS) && shown.fan.choices().size() == 4, () -> "a press on an empty tilled tile opened no ring of the four seeds");
            check(shown.middle().isEmpty() && !grows(plot, t.get(0)), () -> "something was chosen before the player chose");
            for (final Rings.SeedChoice c : Rings.seeds(plot.session().seeds(), null)) {
                check(shown.tag(c.key()).equals(GardenRings.count(c.left())), () -> "under " + c.key() + " stands " + shown.tag(c.key()).getString() + ", and " + c.left() + " are left");
            }
            press(plot, a, Mode.MATTOCK, t.get(0), false);
            check(shown.live && shown.opened == 1 && !grows(plot, t.get(0)), () -> "a second press with nothing in the middle did something");
            shown.pick(shown.fan.choices().get(0).key());
            check(grows(plot, t.get(0)), () -> "the seed picked was not planted");
        }).after(2, () -> {
            press(plot, a, Mode.MATTOCK, t.get(1), false);
            check(shown.middle().equals(Optional.of(shown.fan.choices().get(0).key())), () -> "the kind planted last is not in the middle: " + shown.middle());
            final int before = shown.opened;
            press(plot, a, Mode.MATTOCK, t.get(1), false);
            check(!shown.live && shown.opened == before && grows(plot, t.get(1)), () -> "a second press did not plant the kind in the middle");
            check(plot.session().tile(t.get(1)).top() instanceof Top.Plant p && p.species().equals(LastPlanted.of(a)), () -> "another kind was planted");
        }).after(2, () -> {
            press(plot, a, Mode.MATTOCK, t.get(2), false);
            check(shown.shows(GardenRings.SEEDS), () -> "no ring over the third tile");
            final int before = shown.opened;
            press(plot, a, Mode.MATTOCK, t.get(2), true);
            check(shown.shows(GardenRings.SEEDS) && shown.opened == before, () -> "a hold that began before the ring was seen put another in its place");
            press(plot, b, Mode.MATTOCK, t.get(0), true);
            check(shown.opened == before, () -> "one who is no gardener here was offered the garden's mana");
            // b joins with a click of the tool in the other hand, which opens no ring: it plants the first seed there is
            final ItemStack tool = b.getMainHandItem().copy();
            b.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            b.setItemInHand(InteractionHand.OFF_HAND, tool);
            final BlockPos at = plot.at(t.get(2));
            tool.useOn(new UseOnContext(b, InteractionHand.OFF_HAND, new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false)));
            check(shown.opened == before, () -> "the tool in the other hand opened a ring, which goes at once");
        }).after(3, () -> {
            check(grows(plot, t.get(2)), () -> "the tool in the other hand planted nothing");
            check(plot.session().tile(t.get(2)).top() instanceof Top.Plant p && p.species().equals(LastPlanted.of(b)), () -> "what the tool in the other hand planted is not the kind planted last: " + LastPlanted.of(b));
            check(!shown.live, () -> "the ring stays open over a tile that is taken");
            final int before = shown.opened;
            hold(a, Mode.MATTOCK);
            a.moveTo(plot.origin.getX() - 20, Y + 1, plot.origin.getZ() - 20, 0F, 0F);
            GardeningTool.pressed(a, new Pressed(plot.at(t.get(0)), true));
            check(shown.opened == before, () -> "a press from twenty blocks away was taken");
        });
        return true;
    }

    /** A press on a part of the sockets, held as long as it asks, as Helve hands one over; what it was refused for, or "done". */
    private static String work(final Plot plot, final FakePlayer p, final String part) {
        final SeedSockets s = SeedSockets.of(p).orElseThrow(() -> new Failed("there are no sockets to press " + part));
        final Use u = new Use(p, new SurfaceId(dev.acemagex.trellis.Trellis.id("row"), plot.origin), part, Use.Phase.PRESS);
        final Answer may = s.mayUse(u);
        if (!may.yes()) return may.reason().map(GardenRows::key).orElse("no");
        final boolean held = s.hold(u).ticks() > 0;
        s.used(u);
        if (held) s.used(u.at(Use.Phase.HELD));
        s.used(u.at(Use.Phase.END));
        return "done";
    }

    private static void works(final Plot plot, final FakePlayer p, final String part, final String expected) {
        final String said = work(plot, p, part);
        check(said.equals(expected), () -> "a press on " + part + " was " + said + ", not " + expected);
    }

    /**
     * Two clicks stake a plot and hang its sockets; four marks and the tool held begin the garden there, and the seeds go
     * only then. Each part in one tick, since Helve keeps nothing for a stand-in longer.
     */
    private static boolean sockets(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_sockets");
        s.run(() -> {
            give(a, QUICK, 1);
            click(plot, a, Mode.MATTOCK, new Tile(0, 0));
            check(SeedSockets.of(a).isEmpty(), () -> "one corner hung the sockets");
            final BlockPos stone = plot.origin.offset(2, 0, 2);
            final BlockState was = plot.level.getBlockState(stone);
            plot.level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
            click(plot, a, Mode.MATTOCK, new Tile(2, 2));
            plot.level.setBlockAndUpdate(stone, was);
            click(plot, a, Mode.MATTOCK, new Tile(plot.width - 1, plot.depth - 1));
            works(plot, a, "seed_0", "trellis.refuse.socket.hand");
            works(plot, a, "begin", "trellis.refuse.begin.four");
            final java.util.function.IntConsumer mark = k -> {
                a.getInventory().selected = k;
                works(plot, a, "seed_" + k, "done");
            };
            for (int k = 0; k < 3; k++) mark.accept(k);
            works(plot, a, "seed_3", "trellis.refuse.begin.different");
            mark.accept(3);
            mark.accept(0);
            works(plot, a, "begin", "trellis.refuse.begin.four");
            mark.accept(0);
            for (final String sp : QUICK) check(seeds(a, sp) == 1, () -> "a mark took a seed of " + sp);
            check(plot.find().isEmpty(), () -> "a garden began by itself");
            works(plot, a, "begin", "done");
            plot.key = plot.board().identity().asKey();
            for (final String sp : QUICK) check(seeds(a, sp) == 0, () -> "a seed of " + sp + " was not taken");
            check(SeedSockets.of(a).isEmpty(), () -> "the sockets stay over the garden");
        }).after(2, () -> {
            check(plot.find().isPresent(), () -> "the garden is gone");
            SeedSockets.open(a, plot.origin, plot.far());
            a.moveTo(plot.origin.getX() - 20, Y + 1, plot.origin.getZ() - 20, 0F, 0F);
            SeedSockets.tickAll();
            check(SeedSockets.of(a).isEmpty(), () -> "the sockets stay as their player walks away");
        });
        return true;
    }

    /** The wheel goes through the modes of the tool in the main hand, both ways round, and does nothing to anything else. */
    private static boolean modes(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_modes");
        s.run(() -> {
            hold(a, Mode.MATTOCK);
            GardeningTool.turned(a, 1);
            check(GardeningTool.mode(a.getMainHandItem()) == Mode.WATERING_CAN, () -> "one on from the mattock came " + GardeningTool.mode(a.getMainHandItem()));
            GardeningTool.turned(a, -2);
            check(GardeningTool.mode(a.getMainHandItem()) == Mode.TROWEL, () -> "two back from the watering can came " + GardeningTool.mode(a.getMainHandItem()));
            final ItemStack tool = a.getMainHandItem().copy();
            a.setItemInHand(InteractionHand.OFF_HAND, tool);
            a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blocks.STONE));
            GardeningTool.turned(a, 1);
            check(GardeningTool.mode(tool) == Mode.TROWEL && !a.getMainHandItem().has(TrellisRegistry.MODE.get()), () -> "the wheel changed something else than a tool in the main hand");
        });
        return true;
    }

    /** The button held opens the ring of what mana buys: kept true to the garden, and closed as the tool goes away. */
    private static boolean manaRing(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_mana");
        final Shown shown = shown(s);
        final int[] had = new int[2];
        final Tile t = new Tile(3, 3);
        s.run(() -> {
            begun(plot, a, QUICK);
            press(plot, a, Mode.MATTOCK, t, true);
            check(shown.shows(GardenRings.PURCHASES) && shown.fan.choices().size() == plot.session().offers().size(), () -> "the button held opened no ring of what mana buys");
            check(shown.fan.choices().stream().noneMatch(c -> c.key().equals("summon") && c.grey()), () -> "a seed is grey with " + plot.session().mana() + " mana");
            press(plot, a, Mode.MATTOCK, t, true);
            check(shown.opened == 1, () -> "a hold that began before the ring was seen put another in its place");
            StintApi.stints().act(a, plot.board().identity(), TrellisWiring.STEP, new GardenAct.Buy(Purchase.RAISE, Mode.SCYTHE));
            accepted(plot, "the raise");
        }).after(2, () -> {
            for (final Rings.Offer o : plot.session().offers()) {
                check(shown.tag(o.key()).equals(GardenRings.cost(o.price())), () -> "under " + o.key() + " stands " + shown.tag(o.key()).getString() + ", and it costs " + o.price());
            }
            check(shown.changed.keySet().equals(java.util.Set.of("raise_scythe")), () -> "the raise that costs more now was not made another offer: " + shown.changed.keySet());
            check(shown.drawn.containsKey("summon") && shown.drawn.get("summon").grey(), () -> "a seed is not grey with " + plot.session().mana() + " mana");
            a.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }).after(2, () -> {
            check(!shown.live, () -> "the ring stays open with the tool put away");
            plot.next(g -> g.testMana(50));
        }).after(2, () -> {
            had[0] = plot.session().view().hand().stream().mapToInt(GardenView.Seeds::count).sum();
            had[1] = plot.session().shownMana();
            press(plot, a, Mode.FIST, t, true);
            shown.pick("summon");
            check(plot.session().view().hand().stream().mapToInt(GardenView.Seeds::count).sum() == had[0] + 1, () -> "no seed came");
            check(plot.session().shownMana() < had[1], () -> "it cost nothing");
            plot.next(g -> g.testMana(50));
        }).after(2, () -> {
            press(plot, a, Mode.FIST, t, true);
            // another gardener's raise, in the tick of the pick: the ring still shows the old price
            StintApi.stints().act(a, plot.board().identity(), TrellisWiring.STEP, new GardenAct.Buy(Purchase.RAISE, Mode.MATTOCK));
            accepted(plot, "the raise before the pick");
            had[1] = plot.session().shownMana();
            check(had[1] >= 20, () -> "too little mana is left to tell: " + had[1]);
            shown.pick("raise_mattock");
            check(plot.session().shownMana() == had[1], () -> "a purchase cost more than its player was shown");
        });
        return true;
    }

    /** Under the ground a burrower takes no click, on the server and on a client, which has no garden to ask: what is sent to it must say so. */
    private static boolean unseen(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_unseen");
        s.run(() -> {
            begun(plot, a, QUICK);
            plot.next(g -> g.testAddPest(GRUBLING, 3, 3));
        }).after(5, () -> {
            check(plot.session().pests().iterator().next().under(), () -> "it did not begin under the ground");
            check(!plot.pests().get(0).isPickable(), () -> "the server lets a click hit it under the ground");
            check(!asSent(plot).isPickable(), () -> "a client lets a click hit it under the ground");
            plot.next(g -> g.testPutPlant(new Tile(4, 3), QUICK.get(0)));
        }).when("it to come up beside a plant", 100, () -> !plot.session().pests().iterator().next().under(), () -> { }).after(2, () -> {
            check(plot.pests().get(0).isPickable(), () -> "the server lets no click hit it as it eats");
            check(asSent(plot).isPickable(), () -> "a client lets no click hit it as it eats");
        });
        return true;
    }

    /** The plot's one pest as a client has it: made anew from what is sent of it, and bound to no garden. */
    private static PestEntity asSent(final Plot plot) {
        final PestEntity e = plot.pests().get(0);
        final PestEntity seen = (PestEntity) java.util.Objects.requireNonNull(e.getType().create(plot.level));
        final var sent = e.getEntityData().getNonDefaultValues();
        if (sent != null) seen.getEntityData().assignValues(sent);
        return seen;
    }

    /** Nobody leads a pest away, and no boat takes it up. */
    private static boolean caught(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_caught");
        s.run(() -> {
            begun(plot, a, QUICK);
            plot.next(g -> g.testAddPest(NIBBLER, 3, 3));
        }).after(5, () -> {
            final PestEntity e = plot.pests().get(0);
            a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LEAD));
            e.interact(a, InteractionHand.MAIN_HAND);
            check(!e.isLeashed(), () -> "a lead holds it");
            check(a.getMainHandItem().getCount() == 1, () -> "the lead is gone");
            final Boat boat = new Boat(plot.level, e.getX(), e.getY(), e.getZ());
            plot.level.addFreshEntity(boat);
            s.cleanup.add(boat::discard);
        }).after(20, () -> check(!plot.pests().get(0).isPassenger(), () -> "a boat took it up"));
        return true;
    }

    /**
     * A pest looks about once a second: more often is paths found for nothing, less often is a pest that seems asleep.
     * Counted by the ways it sets out on, not by what it reports; and played before the rows that need a pest in time.
     */
    private static boolean pace(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_pace");
        final int[] before = new int[1];
        s.run(() -> {
            begun(plot, a, QUICK);
            plot.next(g -> {
                g.testPutPlant(new Tile(12, 12), QUICK.get(0));
                g.testAddPest(NIBBLER, 1, 1);
            });
        }).after(40, () -> before[0] = PestEntity.pathsStarted()).after(100, () -> {
            final int looks = PestEntity.pathsStarted() - before[0];
            check(looks >= 4 && looks <= 6, () -> "it looked about " + looks + " times in 100 ticks, not 5");
        });
        return true;
    }

    /** What grew in a garden stands on its ground afterwards: dug away below, a plant falls with what it leaves, and grass goes. */
    private static boolean dug(final Script s, final Plot plot) {
        final BlockPos grown = plot.at(new Tile(3, 3));
        final BlockPos grass = plot.at(new Tile(6, 3));
        final BlockPos left = plot.at(new Tile(9, 3));
        final BlockPos held = plot.at(new Tile(3, 7));
        s.run(() -> {
            for (final BlockPos p : List.of(grown, grass, left, held)) {
                plot.level.setBlockAndUpdate(p, TrellisRegistry.SOIL.get().defaultBlockState().setValue(TileBlocks.HELD, p == held));
                plot.level.setBlockAndUpdate(p.above(), p == grass ? TrellisRegistry.GRASS.get().defaultBlockState()
                        : TrellisRegistry.PLANT.get().defaultBlockState().setValue(TileBlocks.STAGE, 3).setValue(TileBlocks.HELD, p == held));
                if (plot.level.getBlockEntity(p.above()) instanceof TileEntity e) e.id(QUICK.get(0));
            }
            // beside the one that stays, a block that changes: nothing to it
            plot.level.setBlockAndUpdate(left.above().east(), Blocks.STONE.defaultBlockState());
            for (final BlockPos p : List.of(grown, grass, held)) plot.level.destroyBlock(p, false);
        }).after(5, () -> {
            check(plot.level.getBlockState(grown.above()).isAir(), () -> "the plant hangs in the air");
            check(plot.level.getBlockState(grass.above()).isAir(), () -> "the grass hangs in the air");
            check(plot.level.getBlockState(left.above()).getBlock() instanceof TileBlocks.Plant, () -> "a plant on its own soil fell");
            check(plot.level.getBlockState(held.above()).getBlock() instanceof TileBlocks.Plant, () -> "a plant in play fell by itself: that is the garden's to say");
            final int seeds = plot.level.getEntitiesOfClass(ItemEntity.class, new AABB(grown).inflate(2)).stream().map(ItemEntity::getItem)
                    .filter(i -> QUICK.get(0).equals(SeedItem.species(i))).mapToInt(ItemStack::getCount).sum();
            check(seeds == 2, () -> "the plant that fell left " + seeds + " seed(s), not 2");
            plot.level.getEntitiesOfClass(ItemEntity.class, new AABB(grown).inflate(8)).forEach(Entity::discard);
        });
        return true;
    }

    /** The garden's seeds gone from the data: it stands still, comes back with them, and otherwise is lost in good order. */
    private static boolean nodata(final Script s, final Plot plot) {
        final FakePlayer a = standIn(plot, "garden_nodata_a");
        final GardenData[] data = new GardenData[1];
        final GardenState[] was = new GardenState[1];
        s.cleanup.add(0, () -> {
            if (data[0] != null) TrellisData.swapForTest(data[0]);
        });
        s.run(() -> {
            begun(plot, a, QUICK);
            stocked(plot);
        }).after(20, () -> {
            // a reload that loses its data under a running garden changes nothing: it keeps what it began with
            data[0] = TrellisData.swapForTest(GardenData.EMPTY);
            plot.next(g -> g.testAddPest(NIBBLER, 2, 2));
        }).after(10, () -> {
            check(plot.session().pests().size() == 2, () -> "it keeps " + plot.session().pests().size() + " pests, not 2");
            plot.agrees();
            was[0] = plot.session().checkpoint();
            restart(plot);
        }).after(30, () -> {
            check(plot.find().isPresent() && !plot.plays(), () -> "with its data gone, the garden " + (plot.find().isEmpty() ? "ended" : "plays"));
            check(plot.pests().size() == 2, () -> "its pests went with the data");
            click(plot, a, Mode.MATTOCK, new Tile(2, 2));
            check(plot.board().holds(a), () -> "nobody can hold it");
            TrellisData.swapForTest(data[0]);
        }).when("the garden to be read once its data is back", 40, plot::plays, () -> { }).after(5, () -> {
            check(plot.session().now() > was[0].meta().tick() && plot.session().now() < was[0].meta().tick() + 60, () -> "it went from " + was[0].meta().tick() + " to " + plot.session().now());
            plot.agrees();
            TrellisData.swapForTest(GardenData.EMPTY);
            restart(plot);
        }).after(10, () -> {
            check(!plot.plays(), () -> "with its data gone again it plays");
            clock(plot, plot.deadline() + 10);
        }).when("the loss", 100, () -> plot.find().isEmpty(), () -> { }).after(GONE, () -> {
            plot.over();
            check(plot.end().equals("FAILED trellis.end.timer"), () -> "it ended as " + plot.end());
        });
        return true;
    }
}
