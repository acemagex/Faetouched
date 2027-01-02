package dev.acemagex.dwindle.cells;

import dev.acemagex.heddle.api.SmallBodies;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;

/**
 * One real block full of tiny ones (docs/tiny-blocks.md). What stands in it is the block entity's; this asks there for its shape, its
 * sounds and what a tiny hand does. Its state says what light it gives to the large world, and which of its sides keep light out: the game
 * asks for those where no block entity can be read. Where a real block was carved (docs/tiny-carving.md), it is as hard as that one was.
 */
public final class TinyBlock extends Block implements EntityBlock {

    /** What the real world sees of its lamps. */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
    /** A lamp of 15 lights a room of tiny blocks, and the grass before the door no more than a candle does. */
    private static final int WEAKER = 4;
    /** What the game looks at to know which sides let nothing through, by a bit for each: a thin plate on every one of those. */
    private static final VoxelShape[] PLATES = new VoxelShape[1 << Direction.values().length];

    static {
        for (int sides = 0; sides < PLATES.length; sides++) {
            PLATES[sides] = Shapes.empty();
            for (final Direction d : Direction.values()) {
                if ((sides >> d.ordinal() & 1) == 0) continue;
                final AABB far = new AABB(0, 0, 0, 1, 1, 1).move(Vec3.atLowerCornerOf(d.getNormal()).scale(15.0 / 16));
                PLATES[sides] = Shapes.or(PLATES[sides], Shapes.create(far.intersect(new AABB(0, 0, 0, 1, 1, 1))));
            }
        }
    }

    /** As much light as a real block leaves in the corners beside it. */
    private static final float SHADE = 0.2f;

    /** Inside the block that was hit, not on its face. */
    private static final double SKIN = 1e-4;
    /** What is underfoot begins at most so far down: a carpet is stepped over for what it lies on, as in the game. */
    private static final double UNDERFOOT = 0.1 / TinyCells.SIDE;

    TinyBlock() {
        super(BlockBehaviour.Properties.of().strength(0.6f).sound(SoundType.WOOD).dynamicShape().noLootTable()
                // or water would wash it away, and rain fall through its roofs: the game can't tell from a shape that differs from place to place
                .forceSolidOn()
                .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).isRedstoneConductor((s, l, p) -> in(l, p).thick() && asBefore(l, p, false, r -> r.isRedstoneConductor(l, p)))
                .lightLevel(s -> s.getValue(LIGHT)));
        BlockState open = defaultBlockState().setValue(LIGHT, 0);
        for (final BooleanProperty side : PipeBlock.PROPERTY_BY_DIRECTION.values()) open = open.setValue(side, false);
        registerDefaultState(open);
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIGHT);
        PipeBlock.PROPERTY_BY_DIRECTION.values().forEach(builder::add);
    }

    /** The state that goes with what stands in it. */
    static BlockState of(final TinyCells cells) {
        BlockState out = TinyBlockEntity.BLOCK.get().defaultBlockState().setValue(LIGHT, gives(cells));
        for (final Direction d : Direction.values()) out = out.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), cells.shut(d));
        return out;
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new TinyBlockEntity(pos, state);
    }

    /** What stands there; none where the block entity hasn't come yet. */
    public static TinyCells in(final BlockGetter level, final BlockPos pos) {
        return level.getBlockEntity(pos) instanceof TinyBlockEntity t ? t.cells() : TinyCells.NONE;
    }

    private static int gives(final TinyCells cells) {
        final BlockState rest = cells.rest();
        final int lamps = Mth.ceil((float) cells.brightest() / WEAKER);
        return rest == null ? lamps : Math.max(lamps, Mth.ceil((float) rest.getLightEmission(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) * cells.left() / TinyCells.SIZE));
    }

    /** What is left of a real block there, or null. */
    @Nullable
    private static BlockState rest(final BlockGetter level, final BlockPos pos) {
        return in(level, pos).rest();
    }

    /** The {@link Spot} of what stands nearest to a place in the world, in the tiny block that this place lies in. */
    public static int at(final TinyCells cells, final BlockPos pos, final Vec3 place) {
        final Vec3 in = place.subtract(Vec3.atLowerCornerOf(pos)).scale(TinyCells.SIDE);
        final int last = TinyCells.SIDE - 1;
        final int cell = Spot.whole(Math.clamp(Mth.floor(in.x), 0, last), Math.clamp(Mth.floor(in.y), 0, last), Math.clamp(Mth.floor(in.z), 0, last));
        return cells.nearest(cell, in.subtract(Spot.corner(cell)));
    }

    /** What a look or a click meets. */
    public static int at(final TinyCells cells, final BlockHitResult hit) {
        return at(cells, hit.getBlockPos(), hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(SKIN)));
    }

    // ---- shapes -----------------------------------------------------------------------------------------------------

    /** A world whose places are half as large as a tiny block. Where one is filled in part, this block stands for it, with that part as its body. */
    public interface Halves {
        VoxelShape part(BlockPos pos);

        /** The same of what holds other things there, which for soul sand is more than its body. */
        VoxelShape holds(BlockPos pos);
    }

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return level instanceof Halves h ? h.part(pos) : in(level, pos).outline();
    }

    /**
     * A whole block where its block entity isn't there to ask: a contraption of Create's that comes apart asks so before it sets the block
     * down, and throws away what has no body if something stands in the way.
     */
    @Override
    protected VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        if (level instanceof Halves h) return h.part(pos);
        return level.getBlockEntity(pos) instanceof TinyBlockEntity t ? t.cells().body() : Shapes.block();
    }

    /** From the state alone: light is worked out on a thread where no block entity can be asked, and the game remembers by states which sides are hidden. */
    @Override
    protected VoxelShape getOcclusionShape(final BlockState state, final BlockGetter level, final BlockPos pos) {
        int sides = 0;
        for (final Direction d : Direction.values()) if (state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d))) sides |= 1 << d.ordinal();
        return PLATES[sides];
    }

    @Override
    protected boolean useShapeForLightOcclusion(final BlockState state) {
        return true;
    }

    /** Of a real size nothing stands on tiny blocks or hangs from them, but what did on a real one stays while the place it needs is there. */
    @Override
    protected VoxelShape getBlockSupportShape(final BlockState state, final BlockGetter level, final BlockPos pos) {
        return level instanceof Halves h ? h.holds(pos) : in(level, pos).holds();
    }

    /** What a tiny climber holds on to in it. */
    public static VoxelShape ladders(final BlockGetter level, final BlockPos pos) {
        return in(level, pos).ladders();
    }

    /** The same of what is left of a real block, if that one was of this kind. */
    public static VoxelShape rest(final BlockGetter level, final BlockPos pos, final TagKey<Block> kind) {
        final TinyCells cells = in(level, pos);
        return cells.rest() != null && cells.rest().is(kind) ? cells.holds() : Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(final BlockState state, final PathComputationType type) {
        return false;
    }

    @Override
    protected boolean propagatesSkylightDown(final BlockState state, final BlockGetter level, final BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(final BlockState state, final BlockGetter level, final BlockPos pos) {
        return in(level, pos).thick() ? SHADE : 1;
    }

    // ---- what is left of a real block -------------------------------------------------------------------------------

    /** As hard for a large hand as before, and by the same tool. */
    @Override
    protected float getDestroyProgress(final BlockState state, final Player player, final BlockGetter level, final BlockPos pos) {
        final BlockState rest = rest(level, pos);
        return rest == null ? super.getDestroyProgress(state, player, level, pos) : rest.getDestroyProgress(player, level, pos);
    }

    @Override
    public boolean canHarvestBlock(final BlockState state, final BlockGetter level, final BlockPos pos, final Player player) {
        return asBefore(level, pos, super.canHarvestBlock(state, level, pos, player), r -> r.canHarvestBlock(level, pos, player));
    }

    @Override
    public float getExplosionResistance(final BlockState state, final BlockGetter level, final BlockPos pos, final Explosion blast) {
        return asBefore(level, pos, super.getExplosionResistance(state, level, pos, blast), r -> r.getExplosionResistance(level, pos, blast));
    }

    @Override
    public boolean canEntityDestroy(final BlockState state, final BlockGetter level, final BlockPos pos, final Entity by) {
        return asBefore(level, pos, super.canEntityDestroy(state, level, pos, by), r -> r.canEntityDestroy(level, pos, by));
    }

    @Override
    public MapColor getMapColor(final BlockState state, final BlockGetter level, final BlockPos pos, final MapColor otherwise) {
        return asBefore(level, pos, otherwise, r -> r.getMapColor(level, pos));
    }

    /** Glass and the like beside it, whose picture runs on from block to block, still joins it. */
    @Override
    public BlockState getAppearance(final BlockState state, final BlockAndTintGetter level, final BlockPos pos, final Direction side, @Nullable final BlockState asks, @Nullable final BlockPos from) {
        return asBefore(level, pos, state, r -> r);
    }

    /** A plant stays as long as a torch would in its place, if it would stay on the whole block: it is asked itself, by its own rule. */
    @Override
    public TriState canSustainPlant(final BlockState state, final BlockGetter level, final BlockPos pos, final Direction side, final BlockState plant) {
        final BlockState rest = rest(level, pos);
        if (rest == null || !(level instanceof LevelReader all)) return TriState.DEFAULT;
        final boolean stays = state.isFaceSturdy(level, pos, side, SupportType.CENTER) && plant.canSurvive(new AsBefore(all, pos, rest), pos.relative(side));
        return stays ? TriState.TRUE : TriState.FALSE;
    }

    @Override
    public boolean isPortalFrame(final BlockState state, final BlockGetter level, final BlockPos pos) {
        return asBefore(level, pos, super.isPortalFrame(state, level, pos), r -> r.isPortalFrame(level, pos));
    }

    @Override
    public boolean isConduitFrame(final BlockState state, final LevelReader level, final BlockPos pos, final BlockPos conduit) {
        return asBefore(level, pos, super.isConduitFrame(state, level, pos, conduit), r -> r.isConduitFrame(level, pos, conduit));
    }

    @Override
    public boolean isFireSource(final BlockState state, final LevelReader level, final BlockPos pos, final Direction side) {
        return asBefore(level, pos, super.isFireSource(state, level, pos, side), r -> r.isFireSource(level, pos, side));
    }

    @Override
    public float getEnchantPowerBonus(final BlockState state, final LevelReader level, final BlockPos pos) {
        return asBefore(level, pos, super.getEnchantPowerBonus(state, level, pos), r -> r.getEnchantPowerBonus(level, pos));
    }

    @Override
    public float getFriction(final BlockState state, final LevelReader level, final BlockPos pos, @Nullable final Entity entity) {
        return asBefore(level, pos, super.getFriction(state, level, pos, entity), r -> r.getFriction(level, pos, entity));
    }

    /** What is left of a real block answers as that one did; for plain tiny blocks it is the other answer. */
    private static <T> T asBefore(final BlockGetter level, final BlockPos pos, final T otherwise, final Function<BlockState, T> asks) {
        final BlockState rest = rest(level, pos);
        return rest == null ? otherwise : asks.apply(rest);
    }

    // ---- what one does with it --------------------------------------------------------------------------------------

    /** Steps sound as what is underfoot, and a blow as what is left of a real block. */
    @Override
    public SoundType getSoundType(final BlockState state, final LevelReader level, final BlockPos pos, final Entity entity) {
        final TinyCells cells = in(level, pos);
        final BlockState on = entity == null || cells == TinyCells.NONE ? null : cells.state(at(cells, pos, entity.position().subtract(0, UNDERFOOT, 0)));
        if (on != null && !on.isAir()) return on.getSoundType();
        return cells.rest() != null ? cells.rest().getSoundType() : super.getSoundType(state, level, pos, entity);
    }

    /** Doors, levers and chests are for tiny hands. */
    @Override
    protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
        if (!SmallBodies.tiny(player) || !(level.getBlockEntity(pos) instanceof TinyBlockEntity here)) return InteractionResult.PASS;
        final int at = at(here.cells(), hit);
        if (!TinyWorks.works(here.cells().state(at))) return InteractionResult.PASS;
        if (!level.isClientSide) TinyWorks.use(here, at, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** On a client now and then, for each real block near by. */
    @Override
    public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
        TinyFlame.burn(level, pos, in(level, pos));
    }

    // ---- carried ----------------------------------------------------------------------------------------------------

    /** Nothing but what the item holds: one that holds nothing, or nothing that can be read, stays an item. */
    @Override
    public BlockState getStateForPlacement(final BlockPlaceContext to) {
        return TinyItem.in(to.getItemInHand()).filter(c -> c.cells().standing() > 0).map(c -> of(c.cells().turned(House.turn(to.getHorizontalDirection())))).orElse(null);
    }

    /** An empty one, such as a command or another mod's undoing leaves, looks like air: then it mustn't be in anybody's way either. */
    @Override
    protected boolean canBeReplaced(final BlockState state, final BlockPlaceContext by) {
        return by.getLevel().getBlockEntity(by.getClickedPos()) instanceof TinyBlockEntity here && here.nothing();
    }

    /** It was packed as somebody saw it who looked north: now whoever sets it down sees it so. */
    @Override
    public void setPlacedBy(final Level level, final BlockPos pos, final BlockState state, @Nullable final LivingEntity by, final ItemStack from) {
        super.setPlacedBy(level, pos, state, by, from);
        if (by != null && level.getBlockEntity(pos) instanceof TinyBlockEntity here) here.turn(House.turn(by.getDirection()));
    }

    @Override
    public BlockState playerWillDestroy(final Level level, final BlockPos pos, final BlockState state, final Player player) {
        if (level.getBlockEntity(pos) instanceof TinyBlockEntity here) here.takes(player, state.canHarvestBlock(level, pos, player));
        return super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * The one place where what stands in it leaves it, whoever takes the block away: as loot it could come twice, or not at all. What moves
     * the block takes its block entity off first, and then nothing falls.
     */
    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moved) {
        // a placing that somebody refuses is taken back so, and the stack in the hand still holds it all
        if (!state.is(next.getBlock()) && !level.restoringBlockSnapshots && level.getBlockEntity(pos) instanceof TinyBlockEntity here) here.gone();
        super.onRemove(state, level, pos, next, moved);
    }

    /** For a look at it, and for who copies it in creative: without what lies in the chests, which only the server knows. */
    @Override
    public ItemStack getCloneItemStack(final BlockState state, final HitResult target, final LevelReader level, final BlockPos pos, @Nullable final Player player) {
        return level.getBlockEntity(pos) instanceof TinyBlockEntity here ? here.copy(player == null ? Direction.NORTH : player.getDirection()) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack getCloneItemStack(final LevelReader level, final BlockPos pos, final BlockState state) {
        return getCloneItemStack(state, null, level, pos, null);
    }
}
