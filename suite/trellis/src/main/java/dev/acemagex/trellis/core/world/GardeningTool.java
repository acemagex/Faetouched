package dev.acemagex.trellis.core.world;

import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Staking;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.rules.TileState;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * {@code trellis:gardening_tool}: one item, its mode a data component ("the tools are all modes of one gardening tool").
 * A click on a board's tile is an act in the tool's mode, or a choice of seed on an empty tilled one, and the button held
 * there a choice of what mana buys; on ground outside a board a click stakes a corner; sneaking and turning the mouse wheel
 * ({@link Turned}), or using it in the air, changes the mode. A gardener's game sends {@link Pressed} for their own garden; every other click is the game's own, used
 * up on both sides (the suite's in-play rule 1).
 */
public final class GardeningTool extends Item {

    /** What a plot may be staked on: dirt, and the soil an old garden left (the author, 2026-12-16). */
    public static final TagKey<Block> PLOT_GROUND = TagKey.create(Registries.BLOCK, Trellis.id("plot_ground"));

    /** A first click waiting for its second: a staking corner, the brush's first plant, the trowel's plant. */
    private record Pending(BlockPos pos, ResourceKey<Level> level, boolean corner, long at) {
    }

    /** How much farther than a player's reach a press may lie: they moved on while it came. */
    private static final double SLACK = 1;

    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final int PENDING_TICKS = 60 * 20;

    /** Keeps a first click, and tells its player's game, which draws it. */
    private static void keep(final ServerPlayer player, final BlockPos pos, final boolean corner) {
        PENDING.put(player.getUUID(), new Pending(pos, player.level().dimension(), corner, player.level().getGameTime()));
        PacketDistributor.sendToPlayer(player, new Picked(Optional.of(pos), corner, PENDING_TICKS));
    }

    /**
     * The first click this one is the second to: a corner to a corner, a tile to a tile, in one world. Null when there is
     * none, or it waited too long; whatever waited is forgotten, as its player's game is told.
     */
    private static Pending take(final ServerPlayer player, final boolean corner) {
        final Pending first = PENDING.remove(player.getUUID());
        if (first == null) return null;
        PacketDistributor.sendToPlayer(player, Picked.NOTHING);
        final boolean fits = first.corner == corner && first.level.equals(player.level().dimension()) && player.level().getGameTime() - first.at <= PENDING_TICKS;
        return fits ? first : null;
    }

    /** A player left or went to another world: their game forgets the first click by itself. */
    static void forget(final UUID player) {
        PENDING.remove(player);
    }

    static void forgetAll() {
        PENDING.clear();
    }

    public GardeningTool(final Properties p) {
        super(p);
    }

    public static Mode mode(final ItemStack s) {
        final Mode m = s.get(TrellisRegistry.MODE.get());
        return m == null ? Mode.MATTOCK : m;
    }

    @Override
    public Component getName(final ItemStack stack) {
        return Component.translatable("item.trellis.gardening_tool.in", Component.translatable("trellis.mode." + mode(stack).key()));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        final ItemStack s = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) return InteractionResultHolder.pass(s);
        if (!level.isClientSide) turn(player, s, 1);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    private static void turn(final Player player, final ItemStack tool, final int steps) {
        final Mode next = mode(tool).turned(steps);
        tool.set(TrellisRegistry.MODE.get(), next);
        player.displayClientMessage(Component.translatable("trellis.mode.now", Component.translatable("trellis.mode." + next.key())), true);
    }

    /** A player's game says the wheel was turned. */
    public static void turned(final ServerPlayer player, final int steps) {
        if (player.isAlive() && !player.isSpectator() && inHand(player)) turn(player, player.getMainHandItem(), steps);
    }

    @Override
    public InteractionResult useOn(final UseOnContext ctx) {
        final Level level = ctx.getLevel();
        if (level.isClientSide || !(ctx.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        final ServerLevel sl = (ServerLevel) level;
        final BlockPos pos = ctx.getClickedPos();
        final var board = Boards.at(sl, pos);
        if (board.isPresent()) work(board.get(), player, mode(ctx.getItemInHand()), pos);
        else stake(sl, player, pos);
        return InteractionResult.SUCCESS;
    }

    /** Whether a click with the tool may do something to a block: a garden's tile, or where a plot's corner may go. */
    public static boolean works(final BlockState s) {
        return TrellisRegistry.isTile(s.getBlock()) || s.is(PLOT_GROUND) || s.canBeReplaced();
    }

    /** The tool is in the player's main hand; either side. */
    public static boolean inHand(final Player player) {
        return player.getMainHandItem().getItem() instanceof GardeningTool;
    }

    /** What a gardener's game sends in place of a click on their garden. It is not taken at its word: neither the reach, nor the tool, nor the garden. */
    public static void pressed(final ServerPlayer player, final Pressed p) {
        if (!player.isAlive() || player.isSpectator() || !inHand(player) || !player.canInteractWithBlock(p.pos(), SLACK)) return;
        final ServerLevel level = player.serverLevel();
        if (!level.isLoaded(p.pos()) || !level.mayInteract(player, p.pos())) return;
        final Optional<Board> board = Boards.at(level, p.pos());
        if (board.isEmpty()) return;
        final Board h = board.get();
        // anybody else's click is the game's own, which a claim may refuse: they lost their place while this one came
        if (!h.holds(player)) player.displayClientMessage(Component.translatable("trellis.refuse.left"), true);
        else if (!p.held()) work(h, player, mode(player.getMainHandItem()), p.pos());
        else if (playing(h, player).isPresent()) h.offerPurchases(player, h.world().tile(p.pos()));
    }

    /** A click on a garden: joins it, chooses a seed, or does what the mode does there. A tool in the other hand plants the first seed there is: a ring is closed as soon as the main hand holds no tool. */
    private static void work(final Board h, final ServerPlayer player, final Mode mode, final BlockPos pos) {
        final Optional<Component> why = h.join(player);
        if (why.isPresent()) {
            player.displayClientMessage(why.get(), true);
            return;
        }
        // taking a garden up may end it: its timer had run out, or it was won and waited for a holder
        final Optional<GardenSession> s = playing(h, player);
        if (s.isEmpty()) return;
        final Tile t = h.world().tile(pos);
        if (inHand(player) && takesSeed(s.get().tile(t), mode) && h.offerSeeds(player, t)) return;
        final GardenAct act = act(h.world(), s.get(), player, mode, t);
        if (act == null) return;
        h.act(player, act);
        if (act instanceof GardenAct.Plant p) LastPlanted.planted(player, s.get(), p);
    }

    /** The garden to be worked; empty, and its player told so, when the data loaded now can't carry it. */
    private static Optional<GardenSession> playing(final Board h, final ServerPlayer player) {
        final Optional<GardenSession> s = h.play();
        if (s.isEmpty() && !h.gone()) player.displayClientMessage(Component.translatable("trellis.refuse.data"), true);
        return s;
    }

    /** Any mode on an empty tilled tile plants, but the trowel's: it puts a plant there. */
    private static boolean takesSeed(final TileState t, final Mode mode) {
        return t.tilled() && t.top() instanceof Top.None && mode != Mode.TROWEL;
    }

    /** The act a click makes; null while a two-click act waits for its second. */
    static GardenAct act(final BoardWorld w, final GardenSession s, final ServerPlayer player, final Mode mode, final Tile t) {
        // for one who was shown no choice, a machine's player say: the first seed in the hand, bred ones first
        if (takesSeed(s.tile(t), mode)) {
            final var seed = s.seeds().stream().sorted((a, b) -> Boolean.compare(b.bred(), a.bred())).findFirst();
            if (seed.isPresent()) return new GardenAct.Plant(t, seed.get().species(), seed.get().bred());
        }
        if (mode == Mode.BRUSH || mode == Mode.TROWEL) {
            final Pending first = take(player, false);
            if (first == null || !w.contains(first.pos)) {
                keep(player, w.ground(t), false);
                player.displayClientMessage(Component.translatable("trellis.pick.second"), true);
                return null;
            }
            final Tile a = w.tile(first.pos);
            return mode == Mode.BRUSH ? new GardenAct.Brush(a, t) : new GardenAct.Trowel(a, t);
        }
        return new GardenAct.Use(mode, t);
    }

    /** Staking: two corners of the ground, then the rule (the contract's "Where a plot may be staked"). */
    static void stake(final ServerLevel level, final ServerPlayer player, final BlockPos pos) {
        // no plot has such a corner: it neither takes the place of the one marked nor uses it up
        if (!level.getBlockState(pos).is(PLOT_GROUND)) {
            player.displayClientMessage(Component.translatable("trellis.stake.corner"), true);
            return;
        }
        final Pending first = take(player, true);
        if (first == null) {
            keep(player, pos, true);
            player.displayClientMessage(Component.translatable("trellis.stake.first", pos.getX(), pos.getY(), pos.getZ()), false);
            return;
        }
        final String why = stakeProblem(level, first.pos, pos);
        player.displayClientMessage(why == null
                ? Component.translatable("trellis.stake.ok", Math.abs(pos.getX() - first.pos.getX()) + 1, Math.abs(pos.getZ() - first.pos.getZ()) + 1)
                : Component.translatable(why), false);
        if (why == null) Boards.staked(player, first.pos, pos);
    }

    /** Null when the rectangle between two ground corners may be staked; otherwise the reason key. Either side: a client asks it of the blocks it has. */
    public static String stakeProblem(final Level level, final BlockPos a, final BlockPos b) {
        final int w = Math.abs(a.getX() - b.getX()) + 1;
        final int d = Math.abs(a.getZ() - b.getZ()) + 1;
        if (!withinSize(w, d) || w - 2 < 4 || d - 2 < 4) return Staking.check(w, d, new Staking.Column[0], a.getY(), b.getY());
        final Staking.Column[] cols = grounds(level, a, b).stream().map(g -> new Staking.Column(level.getBlockState(g).is(PLOT_GROUND), g.getY(),
                clear(level, g.above()) && clear(level, g.above(2)))).toArray(Staking.Column[]::new);
        return Staking.check(w, d, cols, a.getY(), b.getY());
    }

    /** No larger than the largest plot, its edge counted. */
    public static boolean withinSize(final int width, final int depth) {
        return width - 2 <= 24 && depth - 2 <= 24;
    }

    /** Each column's ground between two corners, row by row: its highest solid block from two above the first corner's level to two below. */
    public static List<BlockPos> grounds(final Level level, final BlockPos a, final BlockPos b) {
        final BlockPos o = new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()));
        final List<BlockPos> out = new ArrayList<>();
        for (int z = 0; z <= Math.abs(a.getZ() - b.getZ()); z++) {
            for (int x = 0; x <= Math.abs(a.getX() - b.getX()); x++) {
                BlockPos g = o.offset(x, 2, z);
                while (g.getY() > o.getY() - 2 && passable(level, g)) g = g.below();
                out.add(g);
            }
        }
        return out;
    }

    /** Air or replaceable, a fluid included: above the ground, whatever stands there. */
    private static boolean passable(final Level level, final BlockPos p) {
        final BlockState s = level.getBlockState(p);
        return s.isAir() || s.canBeReplaced();
    }

    /** What may stand above a plot's ground: air or replaceable, never a fluid (a watery rectangle is refused). */
    private static boolean clear(final Level level, final BlockPos p) {
        return passable(level, p) && level.getBlockState(p).getFluidState().isEmpty();
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext ctx, final java.util.List<Component> lines, final TooltipFlag flag) {
        lines.add(Component.translatable("item.trellis.gardening_tool.tip"));
    }

    static String lower(final Mode m) {
        return m.name().toLowerCase(Locale.ROOT);
    }
}
