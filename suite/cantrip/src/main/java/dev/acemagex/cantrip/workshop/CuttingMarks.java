package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.station.Cutting;
import dev.acemagex.cantrip.station.StationView;
import dev.acemagex.cantrip.workshop.CutArc.Mark;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.Hold;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.SurfaceHandle;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** One player's arc over a cutting block. Only they see it and only they can press its marks. */
public final class CuttingMarks implements SurfaceOwner {

    /** Ticks the button is held for a cut, which is final. */
    static final int CUT_TICKS = 20;
    private static final String MARK = "mark_";

    /** What an arc is laid out from. */
    private record Of(ItemStack one, Direction front, Set<ResourceLocation> known, int page, long generation) {
        boolean same(final Of o) {
            return o != null && page == o.page && generation == o.generation && front == o.front && known.equals(o.known) && ItemStack.isSameItemSameComponents(one, o.one);
        }
    }

    private final CuttingEntity block;
    private final ServerPlayer player;
    private int page;
    @Nullable
    private Of shown;
    private CutArc arc = CutArc.EMPTY;
    @Nullable
    private SurfaceHandle handle;

    CuttingMarks(final CuttingEntity block, final ServerPlayer player) {
        this.block = block;
        this.player = player;
    }

    ServerPlayer player() {
        return player;
    }

    /** The part a cut stands on now, if it is on the page that is open, for a test. */
    public Optional<String> part(final ResourceLocation spell) {
        return IntStream.range(0, arc.marks().size()).filter(i -> arc.marks().get(i).equals(Optional.of(new Mark.Cut(spell)))).mapToObj(i -> MARK + i).findFirst();
    }

    /** How many marks stand there, for a test. */
    public int size() {
        return (int) arc.marks().stream().filter(Optional::isPresent).count();
    }

    /** As it should be now; nothing is sent if that is as it was. */
    void show() {
        final Of of = new Of(block.raw(), block.front(), CantripItems.CASTER.get(player).known(), page, Cantrip.definitions().generation());
        if (handle != null && handle.live() && of.same(shown)) return;
        final CutArc was = arc;
        arc = CuttingEntity.type(block.raw()).map(g -> laid(g, of.known())).orElse(CutArc.EMPTY);
        page = arc.page();
        shown = new Of(of.one(), of.front(), of.known(), page, of.generation());
        if (handle == null || !handle.live()) {
            handle = HelveApi.surfaces().put(player, new SurfaceId(Cantrip.id("cuts/" + player.getUUID()), block.getBlockPos()), block.origin(),
                    IntStream.range(0, arc.marks().size()).mapToObj(i -> part(i)).flatMap(Optional::stream).toList(), this);
            return;
        }
        for (int i = 0; i < Math.max(was.marks().size(), arc.marks().size()); i++) {
            final Optional<Part> now = i < arc.marks().size() ? part(i) : Optional.empty();
            if (now.isPresent()) handle.changed(now.get());
            else handle.drop(MARK + i);
        }
    }

    private CutArc laid(final Defs.Gem gem, final Set<ResourceLocation> known) {
        final List<ResourceLocation> all = Sight.parts().cuts(gem.id());
        final List<ResourceLocation> theirs = all.stream().filter(known::contains).toList();
        return CutArc.of(theirs, all.size() - theirs.size(), page);
    }

    void remove() {
        if (handle != null) handle.remove();
        handle = null;
        shown = null;
    }

    // ---- its marks -----------------------------------------------------------------------------------------------------------

    private Optional<Part> part(final int place) {
        final Vec3 at = CuttingShape.mark(block.front(), arc.from(place));
        // Placeholders, but for the cuts themselves: a grey pane for what isn't found, an arrow at each end.
        return arc.marks().get(place).map(m -> Part.at(MARK + place, at, 0.3, 0.3)
                .showing(new PropModel.Item(switch (m) {
                    case Mark.Cut c -> Cutting.cut(Cantrip.definitions(), block.raw(), c.spell());
                    case Mark.Unknown u -> new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
                    case Mark.Turn t -> new ItemStack(Items.ARROW);
                }))
                .posed(new PropPose(at, new Vector3f(0, StandShape.yaw(block.front()), m instanceof Mark.Turn ? place == 0 ? 135 : -45 : 0), CuttingShape.MARK_SCALE, new Vec3(0.5, 0.5, 0.5)))
                .withAlpha(m instanceof Mark.Cut ? 0.75F : 0.5F));
    }

    private Optional<Mark> mark(final String part) {
        if (!part.startsWith(MARK) || part.length() != MARK.length() + 1) return Optional.empty();
        final int place = part.charAt(MARK.length()) - '0';
        return place >= 0 && place < arc.marks().size() ? arc.marks().get(place) : Optional.empty();
    }

    @Override
    public Look look(final ServerPlayer player, final String part) {
        return mark(part).map(m -> new Look(switch (m) {
            case Mark.Cut c -> cut(c.spell());
            case Mark.Unknown u -> CuttingWords.unknown(u.count());
            case Mark.Turn t -> CuttingWords.page(arc.page(), arc.pages());
        }, ItemStack.EMPTY)).orElse(Look.NOTHING);
    }

    private List<Component> cut(final ResourceLocation spell) {
        final Sight sight = Sight.of(player);
        final Optional<Sight.Read> staff = sight.reads(block.getLevel(), block.getBlockPos());
        final Optional<StationView.Considered> would = staff.map(s -> sight.tried(s.staff(), Cutting.cut(Cantrip.definitions(), block.raw(), spell), spell));
        final Set<Integer> shut = staff.map(s -> IntStream.range(0, s.staff().faces().size()).filter(i -> s.staff().faces().get(i).gem().unreadable()).boxed().collect(Collectors.toSet())).orElse(Set.of());
        return CuttingWords.cut(spell, would, shut, staff.filter(Sight.Read::inHand).isPresent(), block.mayCut(player, spell).reason());
    }

    @Override
    public Answer mayUse(final Use use) {
        return mark(use.part()).map(m -> switch (m) {
            case Mark.Cut c -> block.mayCut(use.player(), c.spell());
            case Mark.Unknown u -> Answer.NO;
            case Mark.Turn t -> Answer.YES;
        }).orElse(Answer.NO);
    }

    @Override
    public Hold hold(final Use use) {
        return mark(use.part()).filter(m -> m instanceof Mark.Cut).isPresent() ? Hold.of(CUT_TICKS) : Hold.NONE;
    }

    @Override
    public void used(final Use use) {
        final Optional<Mark> m = mark(use.part());
        if (use.phase() == Use.Phase.PRESS && m.isPresent() && m.get() instanceof Mark.Turn t) {
            page = t.to();
            show();
        }
        if (use.phase() == Use.Phase.HELD && m.isPresent() && m.get() instanceof Mark.Cut c) block.cut(use.player(), c.spell());
    }
}
