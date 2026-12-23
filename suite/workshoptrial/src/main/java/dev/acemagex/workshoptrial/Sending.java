package dev.acemagex.workshoptrial;

import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.GemStack;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.staff.StaffEdits;
import dev.acemagex.cantrip.station.Words;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** One click sends the cut gem on a cutting block's tray to a socket on a stand nearby (the author's ruling, 2026-12-22). */
final class Sending {

    private static final int NEAR = 4;

    private Sending() {
    }

    /** A socket the gem would fit: {@code replaces} the gem already there, if one is. */
    record Place(TrialEntity stand, int face, boolean works, Optional<ResourceLocation> replaces, boolean mine, double far) {
    }

    /** What the arrow says, and where it points. No lines: there is no arrow. */
    record Answer(List<Component> lines, Optional<Place> to) {
        static final Answer NOTHING = new Answer(List.of(), Optional.empty());
    }

    private static Optional<ResourceLocation> on(final StaffData d, final int i) {
        return CantripItems.spellOf(d.faces().get(i).gem().stack());
    }

    private static List<TrialEntity> stands(final ServerPlayer p, final BlockPos from) {
        final List<TrialEntity> out = new ArrayList<>();
        for (final BlockPos at : BlockPos.betweenClosed(from.offset(-NEAR, -2, -NEAR), from.offset(NEAR, 2, NEAR))) {
            if (p.level().isLoaded(at) && p.level().getBlockEntity(at) instanceof TrialEntity e && e.kind() == TrialBlock.Kind.STAND && WorkshopTrial.isStaff(e.stack())) out.add(e);
        }
        return out;
    }

    /** Empty sockets first; then the player's own staff, the nearest stand, and the sockets whose glyph works with the gem. */
    static List<Place> places(final ServerPlayer p, final TrialEntity cutter) {
        final Optional<ResourceLocation> spell = CantripItems.spellOf(cutter.tray());
        final List<Place> out = new ArrayList<>();
        if (spell.isEmpty()) return out;
        for (final TrialEntity stand : stands(p, cutter.getBlockPos())) {
            final StaffData d = WorkshopTrial.staff(stand.stack());
            if (!d.readable() || holds(d, spell.get())) continue;
            for (int i = 0; i < 4; i++) {
                if (d.faces().get(i).gem().unreadable()) continue;
                final boolean works = Captions.resolved(p, d.withFace(i, d.faces().get(i).withGem(GemStack.of(cutter.tray()))), i).filter(r -> r.design() == ResolvedSpell.Design.DESIGNED).isPresent();
                out.add(new Place(stand, i, works, on(d, i), WorkshopTrial.mine(p, stand.stack()), stand.getBlockPos().distSqr(cutter.getBlockPos())));
            }
        }
        out.sort(Comparator.comparing((Place x) -> x.replaces().isPresent()).thenComparing(x -> !x.mine()).thenComparingDouble(Place::far)
                .thenComparing(x -> x.stand().getBlockPos()).thenComparing(x -> !x.works()).thenComparingInt(Place::face));
        return out;
    }

    private static boolean holds(final StaffData d, final ResourceLocation spell) {
        for (int i = 0; i < 4; i++) if (on(d, i).filter(spell::equals).isPresent()) return true;
        return false;
    }

    /** @param step how often this player has sneaked and clicked to point the arrow elsewhere */
    static Answer answer(final ServerPlayer p, final TrialEntity cutter, final int step) {
        final Optional<ResourceLocation> spell = CantripItems.spellOf(cutter.tray());
        if (spell.isEmpty() || stands(p, cutter.getBlockPos()).isEmpty()) return Answer.NOTHING;
        final List<Place> all = places(p, cutter);
        final MutableComponent what = Component.literal("Send ").append(Words.name("spell", spell.get()));
        if (all.isEmpty()) return new Answer(List.of(what, red("✖ ").append(Words.name("spell", spell.get())).append(" is already on every staff here")), Optional.empty());
        final boolean full = all.getFirst().replaces().isPresent();
        if (full && step == 0) return new Answer(List.of(what, red("✖ No empty face"), grey("Sneak and click to choose one to replace")), Optional.empty());
        final Place to = all.get(Math.floorMod(full ? step - 1 : step, all.size()));
        final MutableComponent where = Component.literal("→ To the stand: " + Captions.SIDES[to.face()].toLowerCase(java.util.Locale.ROOT) + " face" + (to.mine() ? ", your staff" : ""));
        final Component state = to.replaces().<Component>map(r -> Component.literal("⚠ Replaces ").append(Words.name("spell", r)).withStyle(ChatFormatting.YELLOW))
                .orElseGet(() -> to.works() ? Component.literal("✔ The glyph works with it").withStyle(ChatFormatting.GREEN) : Component.literal("○ No glyph works with it there").withStyle(ChatFormatting.YELLOW));
        return new Answer(List.of(where, state, grey("Click to send. Sneak and click for another place")), Optional.of(to));
    }

    private static MutableComponent red(final String s) {
        return Component.literal(s).withStyle(ChatFormatting.RED);
    }

    private static Component grey(final String s) {
        return Component.literal(s).withStyle(ChatFormatting.GRAY);
    }

    /** Everything is asked before anything is written: the gem leaves the tray and enters the socket, or neither happens. */
    static void send(final ServerPlayer p, final TrialEntity cutter, final TrialEntity stand, final int face, final int seen, final int seenThere) {
        if (cutter.revision() != seen || stand.revision() != seenThere) {
            WorkshopTrial.say(p, "It changed. Look again");
            return;
        }
        if (places(p, cutter).stream().noneMatch(x -> x.stand() == stand && x.face() == face)) {
            WorkshopTrial.say(p, "It can't go there");
            return;
        }
        final StaffData d = WorkshopTrial.staff(stand.stack());
        final GemStack old = d.faces().get(face).gem();
        final DataResult<StaffData> next = StaffEdits.gem(d, face, GemStack.of(cutter.tray()), g -> CantripItems.spellOf(g.stack()));
        next.error().ifPresent(e -> WorkshopTrial.say(p, e.message()));
        next.result().ifPresent(n -> {
            final ItemStack staff = stand.stack().copy();
            staff.set(CantripItems.STAFF.get(), n);
            cutter.setTray(cutter.tray().copyWithCount(cutter.tray().getCount() - 1));
            stand.receive(staff, "g" + face, cutter.getBlockPos());
            WorkshopTrial.give(p, old.stack());
            p.level().playSound(null, stand.getBlockPos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1, 1);
        });
    }
}
