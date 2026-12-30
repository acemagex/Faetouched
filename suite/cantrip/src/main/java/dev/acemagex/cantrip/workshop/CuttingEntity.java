package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.station.Cutting;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.Part;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A cutting block: raw gems of one kind, the cut gems on its tray, and an arc of cuts for each player who is near, since each knows
 * others. A cut spends one raw gem and lays one cut gem on the tray, both at once. No hopper or pipe reaches either.
 */
public final class CuttingEntity extends WorkshopEntity {

    /** Blocks from its middle within which a player gets an arc, and beyond which it goes: apart, so that nobody's flickers. */
    private static final double COMES = 5;
    private static final double GOES = 6.5;
    /** Ticks between two looks for who is near and what they know. */
    private static final int LOOKS = 5;

    private static final ResourceLocation KIND = Cantrip.id("cutting_block");
    /** Every cutting block that is loaded. Server thread only. */
    private static final Set<CuttingEntity> LOADED = new HashSet<>();

    private final CuttingHands hands = new CuttingHands(this);
    private final Map<UUID, CuttingMarks> marks = new HashMap<>();
    /** Neither is ever changed where it lies: another takes its place. */
    private ItemStack raw = ItemStack.EMPTY;
    private ItemStack tray = ItemStack.EMPTY;
    /** Whether a stand near by has a staff, where a cut gem could go: without one there is no arrow. */
    private boolean stands;

    public CuttingEntity(final BlockPos pos, final BlockState state) {
        super(Workshop.CUTTING.get(), pos, state);
    }

    // ---- what lies here ------------------------------------------------------------------------------------------------------

    /** The gem type a stack is, uncut. */
    static Optional<Defs.Gem> type(final ItemStack stack) {
        return Cutting.type(Cantrip.definitions(), stack);
    }

    /** The raw gems, not to be changed. */
    public ItemStack raw() {
        return raw;
    }

    /** The cut gems, not to be changed. */
    public ItemStack tray() {
        return tray;
    }

    /** Other raw gems, or none: what was here is the caller's to give away. */
    public void lay(final ItemStack next) {
        raw = next;
        show(CuttingShape.RAW::equals);
        arcs();
    }

    /** Whether there is a cut gem to send, and a staff near by to send it to. */
    boolean sends() {
        return stands && !tray.isEmpty();
    }

    /** One cut gem, taken off to be sent. */
    ItemStack one() {
        final ItemStack was = tray;
        tray = was.getCount() > 1 ? was.copyWithCount(was.getCount() - 1) : ItemStack.EMPTY;
        show(CuttingShape.TRAY::equals);
        return was.copyWithCount(1);
    }

    /** The cut gems, taken off. */
    ItemStack take() {
        final ItemStack was = tray;
        tray = ItemStack.EMPTY;
        show(CuttingShape.TRAY::equals);
        return was;
    }

    @Override
    protected List<ItemStack> fall() {
        final List<ItemStack> out = Stream.of(raw, tray).filter(s -> !s.isEmpty()).toList();
        raw = ItemStack.EMPTY;
        tray = ItemStack.EMPTY;
        return out;
    }

    // ---- a cut ---------------------------------------------------------------------------------------------------------------

    /** Whether this player may cut one of the raw gems into that now, and the reason if they may not. */
    Answer mayCut(final ServerPlayer player, final ResourceLocation spell) {
        for (final TouchKind kind : List.of(TouchKind.EXTRACT, TouchKind.INSERT)) {           // it uses up what lies there and lays another
            final Answer door = mayTouch(player, kind);
            if (!door.yes()) return door;
        }
        if (!CantripItems.CASTER.get(player).known().contains(spell)) return Answer.NO;
        final ItemStack gem = Cutting.cut(Cantrip.definitions(), raw, spell);
        if (gem.isEmpty()) return Answer.NO;
        if (!tray.isEmpty() && !ItemStack.isSameItemSameComponents(tray, gem)) return Answer.no(Component.translatable("cantrip.workshop.tray_taken", tray.getHoverName()));
        return tray.getCount() >= gem.getMaxStackSize() ? Answer.no(Component.translatable("cantrip.workshop.tray_full")) : Answer.YES;
    }

    /** Cuts one, if it may still be: of two players who are done with the last raw gem at once, the second gets nothing. */
    public boolean cut(final ServerPlayer player, final ResourceLocation spell) {
        if (!mayCut(player, spell).yes()) return false;
        final ItemStack gem = Cutting.cut(Cantrip.definitions(), raw, spell);
        raw = raw.getCount() > 1 ? raw.copyWithCount(raw.getCount() - 1) : ItemStack.EMPTY;
        tray = tray.isEmpty() ? gem : tray.copyWithCount(tray.getCount() + 1);
        show(part -> true);
        sound(SoundEvents.AMETHYST_CLUSTER_BREAK);
        arcs();
        return true;
    }

    // ---- its parts -----------------------------------------------------------------------------------------------------------

    @Override
    protected ResourceLocation kind() {
        return KIND;
    }

    @Override
    public CuttingHands hands() {
        return hands;
    }

    @Override
    protected Optional<String> beside(final ServerPlayer player) {
        return hands.beside(player);
    }

    private Part lying(final String key, final AABB box, final ItemStack what, final float scale) {
        final Part part = new Part(key, box, Optional.empty(), new PropPose(box.getCenter(), new Vector3f(90, StandShape.yaw(front()), 0), scale, new Vec3(0.5, 0.5, 0.5)), 1, false);
        return what.isEmpty() ? part : part.showing(new PropModel.Item(what));
    }

    @Override
    protected List<Part> parts() {
        final List<Part> out = new ArrayList<>();
        out.add(lying(CuttingShape.RAW, CuttingShape.rawBox(front()), raw, CuttingShape.RAW_SCALE));
        out.add(lying(CuttingShape.TRAY, CuttingShape.trayBox(front()), tray, CuttingShape.TRAY_SCALE));
        if (sends()) out.add(Part.at(CuttingShape.SEND, CuttingShape.arrow(front()), 0.2, 0.12).asArrow());
        return out;
    }

    // ---- an arc for each player who is near ----------------------------------------------------------------------------------

    /** Every arc as it should be now. */
    private void arcs() {
        if (level == null || level.isClientSide()) return;
        for (final CuttingMarks m : List.copyOf(marks.values())) if (raw.isEmpty() || !near(m.player(), GOES)) {
            marks.remove(m.player().getUUID());
            m.remove();
        }
        if (raw.isEmpty() || isRemoved()) return;
        for (final ServerPlayer p : server().players()) {
            final CuttingMarks has = marks.get(p.getUUID());
            if (has != null && has.player() == p) has.show();
            else if (near(p, COMES)) {
                if (has != null) has.remove();
                final CuttingMarks now = new CuttingMarks(this, p);
                marks.put(p.getUUID(), now);
                now.show();
            }
        }
    }

    private boolean near(final ServerPlayer p, final double within) {
        return p.level() == level && p.isAlive() && !p.isRemoved() && !p.isSpectator() && p.position().distanceToSqr(worldPosition.getCenter()) <= within * within;
    }

    /** This player's arc, if they have one, for a test. */
    public Optional<CuttingMarks> arc(final ServerPlayer player) {
        return Optional.ofNullable(marks.get(player.getUUID()));
    }

    static void tick(final int now) {
        if (now % LOOKS == 0) for (final CuttingEntity c : List.copyOf(LOADED)) {
            c.arcs();
            c.stands();
        }
    }

    private void stands() {
        if (isRemoved() || StandEntity.near(level, worldPosition).isEmpty() != stands) return;
        stands = !stands;
        show(part -> false);
    }

    static void clear() {
        LOADED.clear();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide() && !isRemoved()) LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level == null || level.isClientSide()) return;
        LOADED.remove(this);
        marks.values().forEach(CuttingMarks::remove);
        marks.clear();
    }

    // ---- saved ---------------------------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!raw.isEmpty()) tag.put("raw", raw.save(registries));
        if (!tray.isEmpty()) tag.put("tray", tray.save(registries));
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        raw = ItemStack.parseOptional(registries, tag.getCompound("raw"));
        tray = ItemStack.parseOptional(registries, tag.getCompound("tray"));
        if (level != null && !level.isClientSide()) show(part -> true);                      // written over where it stands, by a command
    }
}
