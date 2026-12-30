package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.engine.Curios;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.GemStack;
import dev.acemagex.cantrip.staff.PairWords;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.staff.WornCurios;
import dev.acemagex.cantrip.station.Readings;
import dev.acemagex.cantrip.station.StationView;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.SurfaceHandle;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What one player reads in the workshop: the numbers last worked out for them, kept for a second while nothing they come from changes,
 * since a caption is asked for several times a second; and the mark over a staff on another stand while theirs is compared with it. Server
 * thread only.
 */
public final class Sight {

    /** Different staves and gems remembered: every staff on a stand near by, and a gem tried on each, with some to spare. */
    private static final int KEPT = 32;
    /** Ticks a reading counts for: a bonus may be a quantity of Heddle's, which nothing here is told of when it changes. */
    private static final int FRESH = 20;
    /** Ticks a mark stays after it was last asked for: a caption is asked for every few ticks. */
    private static final int MARKED = 12;

    private static final Map<UUID, Sight> ALL = new HashMap<>();

    /** All that a reading is worked out from. {@code gem}: empty for the staff as it is. */
    private record Of(StaffData staff, GemStack gem, Optional<UUID> attuned, WornCurios worn, long generation) { }

    private record Kept(Object what, int at) { }

    private record Mark(BlockPos over, SurfaceHandle handle) { }

    private final ServerPlayer player;
    private final Map<Of, Kept> kept = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(final Map.Entry<Of, Kept> eldest) {
            return size() > KEPT;
        }
    };
    @Nullable
    private Mark mark;
    private int until;

    private Sight(final ServerPlayer player) {
        this.player = player;
    }

    /** A player who has come back from death is another object, and what was read for the one before is dropped. */
    public static Sight of(final ServerPlayer player) {
        final Sight was = ALL.get(player.getUUID());
        if (was != null && was.player == player) return was;
        if (was != null) was.unmark();
        final Sight now = new Sight(player);
        ALL.put(player.getUUID(), now);
        return now;
    }

    // ---- what a staff comes to -----------------------------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private <T> T read(final StaffData staff, final GemStack gem, final Supplier<T> work) {
        Cantrip.staves().look(player);                                                        // what they wear may just have changed
        final Of of = new Of(staff, gem, CantripItems.CASTER.get(player).staff(), Cantrip.staves().wornBy(player.getUUID()), Cantrip.definitions().generation());
        final int now = player.server.getTickCount();
        Kept was = kept.get(of);
        if (was == null || now - was.at() >= FRESH) kept.put(of, was = new Kept(work.get(), now));
        return (T) was.what();
    }

    StationView.Staff staff(final StaffData d) {
        return read(d, GemStack.EMPTY, () -> Readings.staff(player, d, CantripItems.CASTER.get(player).staff()));
    }

    /** @param gem a cut gem of this spell */
    StationView.Considered tried(final StaffData d, final ItemStack gem, final ResourceLocation spell) {
        final GemStack one = GemStack.of(gem);
        return read(d, one, () -> Readings.considered(player, d, one, spell));
    }

    /** Every effect that something this player wears belongs to, whole or not. */
    static List<Curios.Worn> worn(final ServerPlayer player) {
        Cantrip.staves().look(player);
        final WornCurios worn = Cantrip.staves().wornBy(player.getUUID());
        return Curios.worn(Cantrip.definitions(), new Loadout(0, Optional.empty(), Optional.empty(), Optional.empty(), List.of(), worn.sources(), worn.results()));
    }

    // ---- which staff is read ------------------------------------------------------------------------------------------------

    /** The staff that a block of the workshop reads for a player. {@code inHand}: it is in their main hand, not on a stand. */
    record Read(StaffData staff, boolean inHand) { }

    /**
     * The one in the main hand, and with one there that can't be read none at all; else their own on a stand near by, else the nearest
     * there. A mark is shown over the stand it is read from.
     */
    Optional<Read> reads(final Level level, final BlockPos from) {
        final ItemStack hand = player.getMainHandItem();
        if (StandEntity.isStaff(hand)) return Optional.of(StandEntity.data(hand)).filter(StaffData::readable).map(d -> new Read(d, true));
        final Optional<UUID> mine = CantripItems.CASTER.get(player).staff();
        final List<StandEntity> near = StandEntity.near(level, from);
        final Optional<StandEntity> read = near.stream().filter(s -> mine.isPresent() && StandEntity.data(s.staff()).id().equals(mine)).findFirst().or(() -> near.stream().findFirst());
        read.ifPresent(this::mark);
        return read.map(s -> new Read(StandEntity.data(s.staff()), false));
    }

    // ---- the parts there are, for a glyph's list -----------------------------------------------------------------------------

    private static Definitions partsOf;
    private static PartsValue parts;
    private static PairWords pairs;

    static PartsValue parts() {
        look();
        return parts;
    }

    static PairWords pairs() {
        look();
        return pairs;
    }

    private static void look() {
        final Definitions now = Cantrip.definitions();
        if (partsOf == now) return;
        parts = PartsValue.of(now);
        pairs = PairWords.of(now);
        partsOf = now;
    }

    // ---- the mark ------------------------------------------------------------------------------------------------------------

    /** The mark is there for one player, and nothing can be done with it. */
    private static final SurfaceOwner MARK = new SurfaceOwner() {
        @Override
        public Look look(final ServerPlayer player, final String part) {
            return Look.words(Component.translatable("cantrip.workshop.compared"));
        }

        @Override
        public Answer mayUse(final Use use) {
            return Answer.NO;
        }

        @Override
        public void used(final Use use) {
        }
    };

    /** Shows this player that the staff on this stand is the one theirs is compared with, for as long as it is asked for again. */
    private void mark(final StandEntity over) {
        until = player.server.getTickCount() + MARKED;
        final BlockPos at = over.getBlockPos();
        if (mark != null && mark.over().equals(at) && mark.handle().live()) return;
        unmark();
        final Vec3 origin = Vec3.atBottomCenterOf(at);
        final Vec3 to = player.position().subtract(origin);
        // A placeholder: a spyglass over the staff, turned to whoever reads.
        final PropPose pose = new PropPose(StandShape.above(), new Vector3f(0, (float) Math.toDegrees(Math.atan2(to.x, to.z)), 0), 0.35F, new Vec3(0.5, 0.5, 0.5));
        final Part part = Part.at("mark", StandShape.above(), 0.2, 0.2).showing(new PropModel.Item(new ItemStack(Items.SPYGLASS))).posed(pose);
        mark = new Mark(at.immutable(), HelveApi.surfaces().put(player, new SurfaceId(Cantrip.id("compared/" + player.getUUID()), at), origin, List.of(part), MARK));
    }

    private void unmark() {
        if (mark != null) mark.handle().remove();
        mark = null;
    }

    /** Whether the stand at this place has this player's mark, for a test. */
    public boolean marks(final BlockPos at) {
        return mark != null && mark.over().equals(at) && mark.handle().live();
    }

    static void tick(final MinecraftServer server) {
        for (final Sight s : ALL.values()) if (s.mark != null && server.getTickCount() > s.until) s.unmark();
    }

    static void left(final UUID player) {
        final Sight was = ALL.remove(player);
        if (was != null) was.unmark();
    }

    static void clear() {
        for (final Iterator<Sight> all = ALL.values().iterator(); all.hasNext(); all.remove()) all.next().unmark();
        partsOf = null;
        parts = null;
        pairs = null;
    }
}
