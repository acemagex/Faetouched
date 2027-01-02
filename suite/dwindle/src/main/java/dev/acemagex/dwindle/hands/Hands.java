package dev.acemagex.dwindle.hands;

import com.mojang.logging.LogUtils;
import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.dwindle.cells.House;
import dev.acemagex.dwindle.cells.Kind;
import dev.acemagex.dwindle.cells.Kinds;
import dev.acemagex.dwindle.cells.Piece;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.Yield;
import dev.acemagex.dwindle.tiny.Refused;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.SmallBodies;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DirtPathBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Tiny hands set tiny blocks and small furniture down and take them up (docs/tiny-hands.md), and carve real blocks (docs/tiny-carving.md). All of it
 * happens on the server; a player's own computer only says what was aimed at. What goes into the world comes out of the bag, and the other
 * way round, by {@link Bag}.
 */
public final class Hands {

    /** Ticks that the button is held before one comes off, and how soon after one the next is let go at the earliest. */
    public static final int HELD = 5;
    private static final int SOONEST = HELD - 1;
    /** A look from a moment ago may have been so far away: in blocks. */
    private static final double LATE = 0.25;
    private static final double SKIN = 1e-4;
    /** So many tiny blocks are told of one change at most, and of small pieces as many as fit into those. */
    private static final int TOLD = 4096;
    private static final int TOLD_SMALL = 8 * TOLD;
    /** Ticks between two looks for whole ones in a bag. */
    private static final int OFTEN = 20;
    private static final double NEAR = 0.5;

    /** Ticks after which the same words are said again. Before that the button was never let go. */
    private static final int AGAIN = 4 * HELD;
    private static final ResourceLocation ASKS = Dwindle.id("tiny_hands");
    private static final Logger LOG = LogUtils.getLogger();

    // why not, in words
    private static final Optional<Component> LARGE_HAND = Optional.of(Component.translatable("dwindle.tiny.large_hand"));
    private static final Optional<Component> NOTHING = Optional.of(Component.translatable("dwindle.tiny.nothing"));
    private static final Optional<Component> KIND = Optional.of(Component.translatable("dwindle.tiny.kind"));
    private static final Optional<Component> NO_AIR = Optional.of(Component.translatable("dwindle.tiny.no_air"));
    private static final Optional<Component> NO_ROOM = Optional.of(Component.translatable("dwindle.tiny.no_room"));
    private static final Optional<Component> NO_HOLD = Optional.of(Component.translatable("dwindle.tiny.no_hold"));
    private static final Optional<Component> IN_THE_WAY = Optional.of(Component.translatable("dwindle.tiny.in_the_way"));
    private static final Optional<Component> NO_SLOT = Optional.of(Component.translatable("dwindle.tiny.no_slot"));
    private static final Optional<Component> TOO_MANY = Optional.of(Component.translatable("dwindle.tiny.too_many"));
    private static final Optional<Component> FORBIDDEN = Optional.of(Component.translatable("dwindle.tiny.forbidden"));
    private static final Optional<Component> STAYS = Optional.of(Component.translatable("dwindle.tiny.stays"));
    private static final Optional<Component> SPECIAL = Optional.of(Component.translatable("dwindle.tiny.special"));
    private static final Optional<Component> ALIKE = Optional.of(Component.translatable("dwindle.tiny.alike"));
    private static final Optional<Component> PLAIN = Optional.of(Component.translatable("dwindle.tiny.plain"));
    private static final Optional<Component> TOOL = Optional.of(Component.translatable("dwindle.tiny.tool"));
    private static final Optional<Component> CRUMBLES = Optional.of(Component.translatable("dwindle.tiny.crumbles"));

    private static final Map<ServerPlayer, Long> TOOK = new WeakHashMap<>();

    /** What somebody was told who holds the button, and when they last tried. */
    private record Said(Component what, long tick) { }

    private static final Map<ServerPlayer, Said> SAID = new WeakHashMap<>();
    /** Blocks whose own code failed here: each is told of once. */
    private static final Set<Block> ODD = new HashSet<>();

    private Hands() {
    }

    public static void register(final IEventBus modBus, final IEventBus game) {
        Pouch.begin();
        Heap.COMPONENTS.register(modBus);
        Heap.ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(Pouch.ITEM);
        });
        // after a mod's own work with a block in the hand, and before it is refused
        game.addListener(EventPriority.LOW, UseItemOnBlockEvent.class, Hands::usesOn);
        // after the rule how near a tiny player must be to it, and after a backpack that wants it
        game.addListener(EventPriority.LOW, ItemEntityPickupEvent.Pre.class, Hands::picks);
        game.addListener(ItemEntityPickupEvent.Post.class, e -> {
            if (!e.getOriginalStack().is(Pouch.ITEM)) return;
            final Bag bag = new Bag(e.getPlayer());
            bag.gather();
            bag.join();
        });
        game.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer player && player.tickCount % OFTEN == 0 && player.isAlive()) new Bag(player).join();
        });
        game.addListener(ServerStoppedEvent.class, e -> {
            TinyLevel.forget();
            TOOK.clear();
            SAID.clear();
        });
    }

    // ---- which kinds ------------------------------------------------------------------------------------------------

    /** Whether a tiny hand sets this item down. A block that two items set down is of the one it names itself, or it would come back as another. */
    private static boolean sets(@Nullable final Item kind) {
        return kind instanceof BlockItem item && item.getBlock().asItem() == kind && (Kinds.whole(item.getBlock().defaultBlockState()) || Kinds.small(item.getBlock().defaultBlockState()));
    }

    private static boolean ours(final ItemStack stack) {
        return stack.is(Heap.ITEM) || stack.is(Pouch.ITEM);
    }

    /** What lies in a heap, or is chosen in a pouch. */
    @Nullable
    private static Kind tiny(final ItemStack ours) {
        final Pile pile = ours.is(Heap.ITEM) ? Heap.in(ours) : Pouch.chosen(ours);
        return pile == null ? null : pile.kind();
    }

    /** What a hand holds to set down: of a heap and a pouch what lies in them, if anything. */
    @Nullable
    private static Item item(final ItemStack stack) {
        if (!ours(stack)) return stack.getItem();
        final Kind kind = tiny(stack);
        return kind == null ? null : kind.item().orElse(null);
    }

    // ---- a click ----------------------------------------------------------------------------------------------------

    private static void usesOn(final UseItemOnBlockEvent e) {
        final Player player = e.getPlayer();
        if (player == null) return;
        final ItemStack stack = e.getItemStack();
        final boolean ours = ours(stack);
        final boolean tiny = SmallBodies.tiny(player);
        final UseOnContext on = e.getUseOnContext();
        final BlockHitResult hit = new BlockHitResult(on.getClickLocation(), on.getClickedFace(), on.getClickedPos(), on.isInside());
        if (e.getUsePhase() == UseItemOnBlockEvent.UsePhase.BLOCK && tiny) {
            // any other click on a candle lights it
            final BlockState at = points(player.level(), hit);
            if (at.getBlock() instanceof CandleBlock && at.getBlock().asItem() == item(stack) && at.getValue(CandleBlock.CANDLES) < CandleBlock.MAX_CANDLES) e.cancelWithResult(ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION);
        }
        if (e.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK) return;
        if (!ours && (!tiny || !(stack.getItem() instanceof BlockItem) || stack.has(DataComponents.FOOD) || stack.is(Refused.ITEMS))) return;
        final Item item = item(stack);
        final boolean can = sets(item);
        // the other words say what a hand of this size can't do yet
        if (!ours && !can) return;
        if (player.level().isClientSide) {
            e.cancelWithResult(tiny && can ? ItemInteractionResult.SUCCESS : ItemInteractionResult.FAIL);
            return;
        }
        final Optional<Kind> kind = ours ? Optional.ofNullable(tiny(stack)) : Kind.of(stack, player.registryAccess());
        final Optional<Component> why = !tiny ? LARGE_HAND : item == null ? NOTHING : !can ? KIND : kind.isEmpty() ? SPECIAL
                : set((ServerPlayer) player, on.getHand(), kind.get(), ours ? ItemStack.EMPTY : stack, hit);
        why.ifPresent(says -> Refused.tell(player, says));
        e.cancelWithResult(why.isPresent() ? ItemInteractionResult.FAIL : ItemInteractionResult.CONSUME);
    }

    /** The tiny block or small piece that somebody points at, or air. */
    private static BlockState points(final Level level, final BlockHitResult hit) {
        final TinyCells cells = TinyBlock.in(level, hit.getBlockPos());
        return cells == TinyCells.NONE ? Blocks.AIR.defaultBlockState() : cells.state(TinyBlock.at(cells, hit));
    }

    /**
     * One that is to be set down.
     *
     * @param in   the world of its size
     * @param n    how many of its kind it costs
     * @param gone what goes back into the bag, since this takes its place
     */
    private record One(TinyLevel in, BlockPos at, Piece next, int n, Piece gone) {

        /** All of it: a door stands in two places. */
        Map<BlockPos, Piece> all() {
            final Map<BlockPos, Piece> out = new LinkedHashMap<>(Map.of(at, next));
            if (next.state().hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) out.put(at.above(), next.now(next.state().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER)));
            return out;
        }
    }

    /**
     * Sets one tiny block or small piece down where a hand points.
     *
     * @param real the real blocks of this kind in the hand, of which one is opened when nothing tiny of it is left; empty for a heap or a pouch
     * @return why not, and nothing when it stands
     */
    public static Optional<Component> set(final ServerPlayer player, final InteractionHand hand, final Kind kind, final ItemStack real, final BlockHitResult hit) {
        final ServerLevel level = player.serverLevel();
        if (!sets(kind.item().orElse(null))) return KIND;
        final BlockItem item = (BlockItem) kind.item().get();
        final Block block = item.getBlock();
        final TinyLevel whole = TinyLevel.from(level, hit.getBlockPos());
        final BlockState full = points(level, hit).getBlock() instanceof FlowerPotBlock pot ? potted(pot, block) : null;
        if (full != null && Spot.small(TinyBlock.at(TinyBlock.in(level, hit.getBlockPos()), hit))) {
            // it is one piece from then on, with room for what the pot carries
            if (!kind.own().plain()) return PLAIN;
            final BlockPos at = whole.halves().place(hit.getBlockPos(), TinyBlock.at(TinyBlock.in(level, hit.getBlockPos()), hit));
            return set(player, kind, real, hit, new One(whole.halves(), at, new Piece(full, whole.halves().piece(at).own()), 1, Piece.AIR));
        }

        final boolean furniture = Kinds.small(block.defaultBlockState());
        final TinyLevel small = furniture ? whole.halves() : whole;
        final BlockHitResult aims = inside(level, small, hit);
        final BlockPlaceContext to = ask(small.getBlockState(aims.getBlockPos()).getBlock(), () -> new BlockPlaceContext(small, player, hand, new ItemStack(item), aims), null);
        if (to == null) return NO_ROOM;
        final BlockPos at = to.getClickedPos();
        if (!free(level, small.real(at))) return NO_AIR;
        final BlockState was = small.getBlockState(at);
        if (!ask(was.getBlock(), to::canPlace, false) || !furniture && TinyBlock.in(level, small.real(at)).furnished(small.spot(at))) return NO_ROOM;
        if (block.defaultBlockState().hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && !small.getBlockState(at.above()).canBeReplaced()) return NO_ROOM;

        final BlockState next = ask(block, () -> {
            if (furniture) return alone(small.offers(item, to));
            final BlockState s = block.getStateForPlacement(to);
            return s != null && s.canSurvive(small, at) ? s : null;
        }, null);
        if (next == null) return NO_HOLD;
        // a path under something is earth, and powder in water is stone: what stands is what comes back
        if (!(furniture ? Kinds.small(next) : Kinds.whole(next)) || next.getBlock().asItem() != item) return KIND;
        final boolean more = next.is(was.getBlock());
        final int n = Kinds.pieces(next) - (more ? Kinds.pieces(was) : 0);
        if (n < 1) return NO_ROOM;
        final Piece stood = small.piece(at);
        if (more && !stood.own().equals(kind.own())) return ALIKE;
        return set(player, kind, real, hit, new One(small, at, new Piece(next, kind.own()), n, more ? Piece.AIR : stood));
    }

    /** What stands there is known: now whether it may and can be paid, and then it is done, or nothing of it. */
    private static Optional<Component> set(final ServerPlayer player, final Kind kind, final ItemStack real, final BlockHitResult hit, final One one) {
        final ServerLevel level = player.serverLevel();
        final TinyLevel small = one.in;
        final Map<BlockPos, Piece> parts = one.all();
        final List<BlockPos> blocks = parts.keySet().stream().map(small::real).distinct().toList();
        if (!blocks.stream().allMatch(b -> free(level, b))) return NO_AIR;
        for (final Map.Entry<BlockPos, Piece> p : parts.entrySet()) if (stands(level, small, player, p.getKey(), p.getValue().state())) return IN_THE_WAY;
        final boolean costs = !player.hasInfiniteMaterials();
        final Bag bag = new Bag(player);
        if (costs && !bag.can(kind, one.n, real)) return NO_SLOT;
        for (final BlockPos b : blocks) {
            final Optional<Component> ward = ward(player, level, b, TouchKind.PLACE);
            if (ward.isPresent()) return ward;
        }

        parts.forEach(small::note);
        final List<Piece> off = settles(small, parts.keySet());
        final Map<BlockPos, TinyCells> all = cells(level, small);
        if (all == null) return TOO_MANY;
        final List<BlockSnapshot> before = blocks.stream().map(b -> BlockSnapshot.create(level.dimension(), level, b)).toList();
        final List<BlockSnapshot> fresh = before.stream().filter(b -> level.getBlockState(b.getPos()).isAir()).toList();
        fresh.forEach(b -> House.set(level, b.getPos(), all.remove(b.getPos())));
        final Map<BlockPos, TinyCells> stood = now(level, small);
        final boolean no = before.size() == 1 ? EventHooks.onBlockPlace(player, before.getFirst(), hit.getDirection()) : EventHooks.onMultiBlockPlace(player, before, hit.getDirection());
        // whoever is asked may have done something there themselves: then nothing is set, and nothing paid
        if (no || !stood.equals(now(level, small)) || costs && !bag.spend(kind, one.n, real)) {
            for (final BlockSnapshot b : fresh) if (level.getBlockState(b.getPos()).is(TinyBlockEntity.BLOCK.get())) back(level, b);
            return FORBIDDEN;
        }
        puts(level, all);
        final SoundType sounds = one.next.state().getSoundType();
        if (level.getBlockEntity(small.real(one.at)) instanceof TinyBlockEntity here) here.sounds(small.spot(one.at), sounds.getPlaceSound(), sounds.getPitch());
        final Vec3 middle = small.real(new AABB(one.at)).getCenter();
        gains(player, bag, middle, one.gone);
        off.forEach(s -> gains(player, bag, middle, s));
        bag.join();
        return Optional.empty();
    }

    /** Whether tiny blocks may be in this real one: it is air, or they are there already. */
    private static boolean free(final ServerLevel level, final BlockPos pos) {
        final BlockState there = level.getBlockState(pos);
        return (there.isAir() || there.is(TinyBlockEntity.BLOCK.get())) && !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos);
    }

    /** A chest stays by itself: what lies in one is kept by its one place. */
    @Nullable
    private static BlockState alone(@Nullable final BlockState s) {
        return s != null && s.hasProperty(ChestBlock.TYPE) ? s.setValue(ChestBlock.TYPE, ChestType.SINGLE) : s;
    }

    /** An empty pot with this flower in it, or null where it doesn't go in. */
    @Nullable
    private static BlockState potted(final FlowerPotBlock pot, final Block flower) {
        final Supplier<? extends Block> full = pot.getEmptyPot() == pot ? pot.getFullPotsView().get(BuiltInRegistries.BLOCK.getKey(flower)) : null;
        return full == null ? null : full.get().defaultBlockState();
    }

    /** The same look in the small world. A whole tiny block on a small piece meets the free place before it. */
    private static BlockHitResult inside(final ServerLevel level, final TinyLevel small, final BlockHitResult hit) {
        final Vec3 out = Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(SKIN);
        final Vec3 place = small.tiny(hit.getLocation());
        final BlockPos on;
        if (level.getBlockState(hit.getBlockPos()).is(TinyBlockEntity.BLOCK.get())) {
            final int spot = TinyBlock.at(TinyBlock.in(level, hit.getBlockPos()), hit);
            final Vec3 by = hit.getLocation();
            // what is set down is as large as what it is set against, smaller, or larger
            if (Spot.small(spot) == small.small()) on = small.place(hit.getBlockPos(), spot);
            else on = BlockPos.containing(small.tiny(small.small() ? by.subtract(out) : by.add(out)));
        } else on = BlockPos.containing(small.tiny(hit.getLocation().subtract(out)));
        return new BlockHitResult(place, hit.getDirection(), on, hit.isInside());
    }

    /** Whether somebody stands where it would be. */
    private static boolean stands(final ServerLevel level, final TinyLevel small, final ServerPlayer player, final BlockPos at, final BlockState next) {
        final List<AABB> boxes = ask(next.getBlock(), () -> next.getCollisionShape(small, at, CollisionContext.of(player)), Shapes.block()).toAabbs().stream().map(b -> small.real(b.move(at)).deflate(1e-6)).toList();
        if (boxes.isEmpty()) return false;
        for (final Entity e : level.getEntities((Entity) null, boxes.stream().reduce(AABB::minmax).get(), e -> e.blocksBuilding && !e.isRemoved() && !e.isSpectator())) {
            if (boxes.stream().anyMatch(e.getBoundingBox()::intersects)) return true;
        }
        return false;
    }

    // ---- taken up ---------------------------------------------------------------------------------------------------

    /** A player held the button on one for long enough, or so their computer says. */
    public static void asked(final ServerPlayer player, final BlockPos pos, final int spot) {
        final ServerLevel level = player.serverLevel();
        if (!SmallBodies.tiny(player) || player.isSpectator() || !player.isAlive() || spot < 0 || spot >= Spot.ALL || !level.isLoaded(pos) || !player.canInteractWithBlock(pos, 1)) return;
        final double one = Spot.size(spot) / TinyCells.SIDE;
        final Vec3 from = Vec3.atLowerCornerOf(pos).add(Spot.corner(spot).scale(1.0 / TinyCells.SIDE));
        final double far = player.blockInteractionRange() + LATE;
        if (new AABB(from, from.add(one, one, one)).distanceToSqr(player.getEyePosition()) > far * far) return;
        final long now = level.getGameTime();
        final Long last = TOOK.get(player);
        if (last != null && now >= last && now - last < SOONEST) return;
        TOOK.put(player, now);
        take(player, pos, spot).ifPresent(says -> tell(player, says, now));
    }

    /** Once while the button is held, not at every one that is tried. */
    private static void tell(final ServerPlayer player, final Component says, final long now) {
        final Said last = SAID.get(player);
        final boolean told = last != null && last.what.equals(says) && now >= last.tick && now - last.tick < AGAIN;
        if (told || Refused.tell(player, says)) SAID.put(player, new Said(says, now));
    }

    /**
     * Takes one tiny block or small piece up, and with it what held to it; or one pixel off a real block.
     *
     * @return why not, and nothing when it is gone or never was there
     */
    public static Optional<Component> take(final ServerPlayer player, final BlockPos pos, final int spot) {
        final ServerLevel level = player.serverLevel();
        final BlockState real = level.getBlockState(pos);
        final boolean begins = !real.is(TinyBlockEntity.BLOCK.get());
        if (begins && !Kinds.carved(level, pos, real)) return Optional.empty();
        final TinyCells uncut = begins ? TinyCells.uncut(Piece.of(Carving.kept(real))) : TinyBlock.in(level, pos);
        final BlockState was = uncut.state(spot);
        if (was.isAir()) return Optional.empty();
        if (!(Spot.small(spot) ? Kinds.small(was) : Kinds.whole(was))) return STAYS;
        final Optional<Component> ward = ward(player, level, pos, TouchKind.BREAK);
        if (ward.isPresent()) return ward;
        final boolean carves = uncut.rest(spot);
        BlockState gives = null;
        if (carves && !player.hasInfiniteMaterials()) {
            if (!was.canHarvestBlock(level, pos, player)) return TOOL;
            // if its pixels only gave nothing, somebody large could take the rest away and have it mended
            gives = Yield.of(level, pos, was, player.getMainHandItem(), player);
            if (gives == null) return CRUMBLES;
        }
        final Piece lifted = begins ? Carving.lifts(level, pos, was) : null;
        if (begins && lifted == null) return SPECIAL;
        final TinyCells stood = begins ? TinyCells.uncut(lifted) : uncut;

        // asked about as a block of tiny ones, whole as it is: to a mod that fells trees or counts ores this is no log and no ore that broke
        final TinyBlockEntity here = begins ? TinyBlockEntity.begins(level, pos, stood) : (TinyBlockEntity) level.getBlockEntity(pos);
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), player)).isCanceled()) {
            if (begins) Carving.back(level, pos, real, lifted);
            return FORBIDDEN;
        }
        // whoever was asked took it themselves, or changed it: it went where they say
        if (level.getBlockEntity(pos) != here || here.cells() != stood) return Optional.empty();

        final TinyLevel whole = TinyLevel.from(level, pos);
        final TinyLevel small = Spot.small(spot) ? whole.halves() : whole;
        final BlockPos at = small.place(pos, spot);
        small.note(at, Piece.AIR);
        final List<Piece> off = settles(small, List.of(at));
        final Map<BlockPos, TinyCells> all = cells(level, small);
        if (all == null) {
            if (begins) Carving.back(level, pos, real, lifted);
            return TOO_MANY;
        }
        // in creative it falls out, as from a real one
        final List<ItemStack> inside = was.getBlock() instanceof ChestBlock && !player.hasInfiniteMaterials() ? here.empties(spot) : List.of();
        here.sounds(spot, was.getSoundType().getBreakSound(), was.getSoundType().getPitch());
        puts(level, all);
        final Vec3 middle = small.real(new AABB(at)).getCenter();
        final Bag bag = new Bag(player);
        if (!carves) gains(player, bag, middle, stood.piece(spot));
        else if (gives != null && level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) gains(player, bag, middle, Yield.of(stood.piece(spot), gives, level.registryAccess()).kind(), Kinds.pieces(was));
        off.forEach(s -> gains(player, bag, middle, s));
        for (final ItemStack s : inside) {
            player.getInventory().add(s);
            if (!s.isEmpty()) falls(level, middle, s);
        }
        bag.join();
        if (carves) Carving.wears(player, pos, was);
        return Optional.empty();
    }

    /**
     * What a hand changes by using it, such as a trapdoor that opens, and what follows from that: a torch that stood on it comes off. All of it
     * or nothing.
     *
     * @param what what becomes of what, by the real block and the {@link Spot} in it
     * @return whether it is done; who tried it has read why not
     */
    public static boolean changes(final ServerPlayer player, final BlockPos in, final Map<BlockPos, Map<Integer, BlockState>> what) {
        final ServerLevel level = player.serverLevel();
        final TinyLevel whole = TinyLevel.from(level, in);
        final List<BlockPos> large = new ArrayList<>();
        final List<BlockPos> small = new ArrayList<>();
        what.forEach((pos, states) -> states.forEach((spot, s) -> {
            final TinyLevel of = Spot.small(spot) ? whole.halves() : whole;
            of.note(of.place(pos, spot), s);
            (Spot.small(spot) ? small : large).add(of.place(pos, spot));
        }));
        final List<Piece> off = settles(whole, large, small);
        final Map<BlockPos, TinyCells> all = cells(level, whole);
        if (all == null) {
            Refused.tell(player, TOO_MANY.orElseThrow());
            return false;
        }
        puts(level, all);
        final Bag bag = new Bag(player);
        off.forEach(s -> gains(player, bag, Vec3.atCenterOf(in), s));
        bag.join();
        return true;
    }

    /** What came off goes into the bag, and to the ground when it is full: onto a heap of its kind that lies there. */
    private static void gains(final ServerPlayer player, final Bag bag, final Vec3 at, final Piece off) {
        Kinds.paid(off).forEach((kind, n) -> gains(player, bag, at, kind, n));
    }

    private static void gains(final ServerPlayer player, final Bag bag, final Vec3 at, final Kind kind, final int n) {
        if (player.hasInfiniteMaterials() || kind.item().isEmpty() || n == 0) return;
        final Pile more = new Pile(kind, n);
        if (bag.add(more.kind(), more.count())) return;
        final ServerLevel level = player.serverLevel();
        for (final ItemEntity lies : level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(at, NEAR, NEAR, NEAR), ItemEntity::isAlive)) {
            final Pile p = Heap.in(lies.getItem());
            if (p == null || !p.kind().equals(more.kind()) || !p.fits(more.count())) continue;
            lies.setItem(Heap.of(p.plus(more.count())));
            return;
        }
        falls(level, at, Heap.of(more));
    }

    private static void falls(final ServerLevel level, final Vec3 at, final ItemStack what) {
        final ItemEntity falls = new ItemEntity(level, at.x, at.y, at.z, what, 0, 0, 0);
        falls.setDefaultPickUpDelay();
        level.addFreshEntity(falls);
    }

    /** A heap on the ground goes to its kind: the game would want a slot for it. */
    private static void picks(final ItemEntityPickupEvent.Pre e) {
        final ItemEntity lies = e.getItemEntity();
        final ItemStack stack = lies.getItem();
        if (!ours(stack) || lies.isRemoved() || e.canPickup() != TriState.DEFAULT) return;
        final Player player = e.getPlayer();
        final Pile pile = Heap.in(stack);
        final Bag bag = new Bag(player);
        if (pile != null && !lies.hasPickUpDelay() && (lies.getTarget() == null || lies.getTarget().equals(player.getUUID())) && bag.add(pile.kind(), pile.count())) {
            e.setCanPickup(TriState.FALSE);
            player.take(lies, 1);
            // who is asked after this looks at the stack, and not at whether it still lies there: a backpack would take it again
            stack.setCount(0);
            lies.discard();
            bag.join();
            return;
        }
        // in creative the game takes up what the bag has no room for, and throws it away
        if (player.hasInfiniteMaterials() && player.getInventory().getFreeSlot() < 0) e.setCanPickup(TriState.FALSE);
    }

    // ---- the small world --------------------------------------------------------------------------------------------

    /** Another mod's block may not bear to be asked here: then it says what it is given instead, and the log says so once. */
    private static <T> T ask(final Block of, final Supplier<T> what, final T otherwise) {
        try {
            return what.get();
        } catch (final RuntimeException | LinkageError e) {
            if (ODD.add(of)) LOG.warn("Dwindle: {} can't be asked how it stands among tiny blocks", of, e);
            return otherwise;
        }
    }

    /**
     * What stood beside it is told, and so on: a fence lets go of it, a flower falls. Gives back what fell. The tiny blocks come first, and
     * then the small pieces beside all of them that changed: no tiny block holds to a small piece.
     */
    private static List<Piece> settles(final TinyLevel in, final Collection<BlockPos> begins) {
        return in.small() ? settles(in, List.of(), begins) : settles(in, begins, List.of());
    }

    /**
     * @param large where tiny blocks changed
     * @param small and where small pieces did
     */
    private static List<Piece> settles(final TinyLevel in, final Collection<BlockPos> large, final Collection<BlockPos> small) {
        final List<Piece> off = new ArrayList<>();
        tells(in, large, TOLD, off);
        final TinyLevel halves = in.halves();
        final List<BlockPos> then = new ArrayList<>(small);
        then.addAll(halves.touched());
        for (final BlockPos p : then) {
            // the tiny block that it stood in has grown over its place, as stairs do at a corner
            final Piece s = halves.piece(p);
            if (s.isAir() || !halves.filled(p)) continue;
            off.add(s);
            halves.note(p, Piece.AIR);
        }
        tells(halves, then, TOLD_SMALL, off);
        return off;
    }

    private static void tells(final TinyLevel small, final Collection<BlockPos> begins, final int most, final List<Piece> off) {
        final Deque<BlockPos> next = new ArrayDeque<>(begins);
        for (int n = 0; n < most && !next.isEmpty(); n++) {
            final BlockPos p = next.remove();
            for (final Direction d : Direction.values()) {
                final BlockPos beside = p.relative(d);
                final Piece stood = small.piece(beside);
                if (stood.isAir()) continue;
                final BlockState s = stood.state();
                final BlockState now = ask(s.getBlock(), () -> told(small, beside, s, d.getOpposite(), p), s);
                // it never becomes another kind, or more of its own: what stands there is what somebody paid for
                if (now == s || !now.isAir() && (now.getBlock().asItem() != s.getBlock().asItem() || Kinds.pieces(now) != Kinds.pieces(s))) continue;
                if (now.isAir()) off.add(stood);
                small.note(beside, now);
                next.add(beside);
            }
        }
    }

    /** In the game a cactus falls a tick after its sand. It asks for that tick, and here no time goes by. Under a stone a path asks too, and becomes earth: here it stays. */
    private static BlockState told(final TinyLevel small, final BlockPos at, final BlockState s, final Direction from, final BlockPos by) {
        small.waited();
        final BlockState now = s.updateShape(from, small.getBlockState(by), small, at, by);
        final boolean falls = small.waited() && !(s.getBlock() instanceof DirtPathBlock) && !(s.getBlock() instanceof FarmBlock) && !s.canSurvive(small, at);
        return falls ? Blocks.AIR.defaultBlockState() : now;
    }

    /** What stands now in each real block that something was noted in. */
    private static Map<BlockPos, TinyCells> now(final ServerLevel level, final TinyLevel small) {
        final Map<BlockPos, TinyCells> out = new HashMap<>();
        small.changes().keySet().forEach(pos -> out.put(pos, TinyBlock.in(level, pos)));
        return out;
    }

    /** The real blocks with what was noted in them; null when one would have too many kinds. */
    @Nullable
    private static Map<BlockPos, TinyCells> cells(final ServerLevel level, final TinyLevel small) {
        final Map<BlockPos, TinyCells> out = new HashMap<>();
        try {
            small.changes().forEach((pos, what) -> out.put(pos, TinyBlock.in(level, pos).set(what)));
        } catch (final IllegalArgumentException e) {
            return null;
        }
        return out;
    }

    private static void puts(final ServerLevel level, final Map<BlockPos, TinyCells> all) {
        all.forEach((pos, cells) -> {
            if (!(level.getBlockEntity(pos) instanceof TinyBlockEntity here)) return;
            here.put(cells);
            if (level.getBlockEntity(pos) != here) return;
            // nothing is left in it: then it is air
            if (here.nothing()) level.removeBlock(pos, false);
            else here.heals();
        });
    }

    /** As it was before, for everybody, as the game does it itself. */
    private static void back(final ServerLevel level, final BlockSnapshot before) {
        level.restoringBlockSnapshots = true;
        try {
            before.restore(before.getFlags() | Block.UPDATE_CLIENTS);
        } finally {
            level.restoringBlockSnapshots = false;
        }
    }

    /** Whoever may not build there may not build small either. */
    private static Optional<Component> ward(final ServerPlayer player, final ServerLevel level, final BlockPos pos, final TouchKind what) {
        if (!player.mayBuild()) return FORBIDDEN;
        final Verdict v = HeddleApi.actions().mayTouch(new TouchActor.Player(player), level, pos, what, ASKS);
        return v.passed() ? Optional.empty() : v.reason();
    }

    // ---- the pouch --------------------------------------------------------------------------------------------------

    /** The wheel was turned with the pouch in the hand. */
    public static void chooses(final ServerPlayer player, final int by) {
        for (final InteractionHand hand : InteractionHand.values()) {
            final ItemStack stack = player.getItemInHand(hand);
            // an empty one leaves the wheel to the other hand, as on their own computer
            if (Pouch.chosen(stack) == null) continue;
            Pouch.put(stack, Pouch.in(stack).step(by));
            final Pile now = Pouch.chosen(stack);
            player.displayClientMessage(Pouch.says(now, player.level()), true);
            return;
        }
    }
}
