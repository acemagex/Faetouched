package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.block.WorkshopBlock;
import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.helve.api.Part;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The staff on a stand, and its parts as they are seen. It offers the staff to nobody but a hand: no hopper or pipe reaches it. */
public final class StandEntity extends WorkshopEntity {

    /** How near another stand has to be to be read, as near as a thing can be sent: blocks to the side, and up or down. */
    static final int NEAR = 4;
    static final int NEAR_UP = 2;

    private static final ResourceLocation KIND = Cantrip.id("staff_stand");
    /** How many places a workstation had: the staff on its bench, the one beside it, and the raw gems. */
    private static final int OLD_PLACES = 3;
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);
    /** Every stand that is loaded, so that nobody has to search the blocks around one. Server thread only. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, StandEntity>> LOADED = new HashMap<>();

    private final StandHands hands = new StandHands(this);
    /** Never changed once it lies here: another takes its place. What is seen of it is told apart by that. */
    private ItemStack staff = ItemStack.EMPTY;
    /** What lay beside the staff in a workstation that this stand took the place of, until somebody takes it. */
    private List<ItemStack> remains = List.of();
    /** It has just taken a workstation's place. */
    private boolean tookOver;

    public StandEntity(final BlockPos pos, final BlockState state) {
        super(Workshop.STAND.get(), pos, state);
    }

    // ---- what lies here ------------------------------------------------------------------------------------------------------

    static boolean isStaff(final ItemStack stack) {
        return stack.getItem() instanceof StaffItem;
    }

    static StaffData data(final ItemStack staff) {
        return staff.getOrDefault(CantripItems.STAFF.get(), StaffData.BARE);
    }

    /** The staff, not to be changed; empty if there is none. */
    public ItemStack staff() {
        return staff;
    }

    /** Another staff, or none: what was here is the caller's to give away. */
    public void lay(final ItemStack next) {
        staff = next;
        show(part -> !part.equals(StandShape.TURN) && !part.equals(StandShape.REMAINS));
    }

    public List<ItemStack> remains() {
        return remains;
    }

    /** All of that, which is the caller's to give away. */
    List<ItemStack> gather() {
        final List<ItemStack> was = remains;
        remains = List.of();
        show(StandShape.REMAINS::equals);
        return was;
    }

    /** What was saved here as a workstation, place by place: its first staff stands here now. */
    private void takeOver(final CompoundTag tag, final HolderLookup.Provider registries) {
        final NonNullList<ItemStack> lay = NonNullList.withSize(OLD_PLACES, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, lay, registries);
        final ItemStack first = lay.stream().filter(StandEntity::isStaff).findFirst().orElse(ItemStack.EMPTY);
        staff = first;
        remains = lay.stream().filter(s -> !s.isEmpty() && s != first).toList();
        tookOver = true;
    }

    /** The same staff with something else on one of its faces. */
    void write(final StaffData next, final int face) {
        final ItemStack now = staff.copy();
        now.set(CantripItems.STAFF.get(), next);
        staff = now;
        show(StandShape.face(face)::equals);
    }

    /** Turns the staff by a quarter. A click names a face, not a side, so what was seen before still counts. */
    void turn() {
        server().setBlock(worldPosition, getBlockState().setValue(WorkshopBlock.FACING, front().getClockWise()), Block.UPDATE_ALL);
    }

    @Override
    protected List<ItemStack> fall() {
        final List<ItemStack> was = Stream.concat(Stream.of(staff), remains.stream()).filter(s -> !s.isEmpty()).toList();
        staff = ItemStack.EMPTY;
        remains = List.of();
        return was;
    }

    // ---- its parts -----------------------------------------------------------------------------------------------------------

    @Override
    protected ResourceLocation kind() {
        return KIND;
    }

    @Override
    public StandHands hands() {
        return hands;
    }

    @Override
    protected Optional<String> beside(final ServerPlayer player) {
        return hands.beside(player);
    }

    private static Part part(final String key, final AABB box) {
        return new Part(key, box, Optional.empty(), new PropPose(box.getCenter(), new Vector3f(), 1, Vec3.ZERO), 1, false);
    }

    @Override
    protected List<Part> parts() {
        final boolean readable = !staff.isEmpty() && data(staff).readable();
        final Part shaft = part(StandShape.SHAFT, StandShape.shaft(!readable))
                .posed(new PropPose(StandShape.staff(), new Vector3f(0, StandShape.yaw(front()), StandShape.STAFF_ROLL), StandShape.STAFF_SCALE, MIDDLE));
        final List<Part> out = new ArrayList<>();
        out.add(staff.isEmpty() ? shaft : shaft.showing(new PropModel.Item(staff)));
        if (!remains.isEmpty()) {
            final AABB box = StandShape.remains();
            out.add(part(StandShape.REMAINS, box).showing(new PropModel.Item(remains.getFirst())).posed(new PropPose(box.getCenter(), new Vector3f(90, 0, 0), StandShape.REMAINS_SCALE, MIDDLE)));
        }
        if (staff.isEmpty()) return out;
        out.add(part(StandShape.TURN, StandShape.ring()).showing(new PropModel.Model(Cantrip.id("heddle_prop/turning_ring"))).posed(new PropPose(new Vec3(0, StandShape.TOP, 0), new Vector3f(), 1, new Vec3(0.5, 0, 0.5))));
        if (!readable) return out;
        out.add(part(StandShape.HEAD, StandShape.head()));
        out.add(part(StandShape.GRIP, StandShape.grip()));
        for (int i = 0; i < Loadout.FACES; i++) out.add(socket(i));
        return out;
    }

    private Part socket(final int face) {
        final StaffData.Face f = data(staff).faces().get(face);
        final Direction side = StandShape.side(front(), face);
        final ItemStack gem = f.gem().unreadable() ? new ItemStack(Items.BARRIER) : f.gem().stack();
        final Part at = part(StandShape.face(face), StandShape.socket(side)).posed(new PropPose(StandShape.gem(side), new Vector3f(0, StandShape.yaw(side), 0), StandShape.GEM_SCALE, MIDDLE));
        return gem.isEmpty() ? at.showing(new PropModel.Block(Blocks.LIGHT_GRAY_STAINED_GLASS.defaultBlockState())).posed(new PropPose(StandShape.gem(side), new Vector3f(), 0.12F, MIDDLE)).withAlpha(0.6F)
                : at.showing(new PropModel.Item(gem));
    }

    // ---- the stands around ---------------------------------------------------------------------------------------------------

    @Override
    public void onLoad() {
        super.onLoad();
        if (level == null || level.isClientSide() || isRemoved()) return;
        LOADED.computeIfAbsent(level.dimension(), d -> new HashMap<>()).put(worldPosition, this);
        // A workstation is a whole cube, so its place was saved as dark, and a saved chunk is not lit again by itself.
        if (tookOver) level.getChunkSource().getLightEngine().checkBlock(worldPosition);
        tookOver = false;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        final Map<BlockPos, StandEntity> here = level == null || level.isClientSide() ? null : LOADED.get(level.dimension());
        if (here != null) here.remove(worldPosition, this);
    }

    static void clear() {
        LOADED.clear();
    }

    /** The other stands near a place with a staff on them that can be read, the nearest first; of two as near, always the same one. */
    static List<StandEntity> near(final Level level, final BlockPos from) {
        return LOADED.getOrDefault(level.dimension(), Map.of()).values().stream().filter(s -> !s.staff.isEmpty() && data(s.staff).readable()).filter(s -> {
            final BlockPos d = s.worldPosition.subtract(from);
            return !d.equals(BlockPos.ZERO) && Math.abs(d.getX()) <= NEAR && Math.abs(d.getZ()) <= NEAR && Math.abs(d.getY()) <= NEAR_UP;
        }).sorted(Comparator.<StandEntity>comparingDouble(s -> s.worldPosition.distSqr(from)).thenComparing(s -> s.worldPosition)).toList();
    }

    // ---- saved ---------------------------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!staff.isEmpty()) tag.put("staff", staff.save(registries));
        if (remains.isEmpty()) return;
        final ListTag all = new ListTag();
        remains.forEach(s -> all.add(s.save(registries)));
        tag.put("remains", all);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        staff = ItemStack.parseOptional(registries, tag.getCompound("staff"));
        remains = tag.getList("remains", Tag.TAG_COMPOUND).stream().flatMap(t -> ItemStack.parse(registries, t).stream()).toList();
        if (tag.contains("Items")) takeOver(tag, registries);                                 // a stand writes no such list, a workstation did
        if (level != null && !level.isClientSide()) show(part -> true);                      // written over where it stands, by a command
    }
}
