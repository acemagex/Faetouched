package dev.acemagex.cantrip.staff;

import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.engine.Loadout;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/** Changes to a staff's parts, with the rules that hold whoever makes them [contract 3.1]: each gives a new staff, or says why
 *  not. Commands for now; the workstation's later. */
public final class StaffEdits {

    private StaffEdits() {
    }

    private static Optional<String> bars(final StaffData staff, final int slot) {
        if (!staff.readable()) return Optional.of("this staff was written by a later Cantrip: it is left as it is");
        if (slot < 0 || slot >= Loadout.FACES) return Optional.of("a staff's faces are 1 to " + Loadout.FACES);
        return Optional.empty();
    }

    /**
     * A gem set on a face, or ({@link GemStack#EMPTY}) taken off it. A staff holds a spell once at most: a second gem of one
     * is refused, as the workstation will.
     *
     * @param spellOf the spell a gem is a cut of, if it is one
     */
    public static DataResult<StaffData> gem(final StaffData staff, final int slot, final GemStack gem, final Function<GemStack, Optional<ResourceLocation>> spellOf) {
        final Optional<String> bar = bars(staff, slot);
        if (bar.isPresent()) return DataResult.error(bar::get);
        // Nobody could give it back: its item is not in the game now, and may be again.
        if (staff.faces().get(slot).gem().unreadable()) return DataResult.error(() -> "the gem on face " + (slot + 1) + " is one this game cannot read: it is left where it is");
        if (!gem.isEmpty()) {
            final Optional<ResourceLocation> spell = spellOf.apply(gem);
            if (spell.isEmpty()) return DataResult.error(() -> "that is no cut gem");
            for (int i = 0; i < Loadout.FACES; i++) {
                final int at = i;
                if (i != slot && spellOf.apply(staff.faces().get(i).gem()).equals(spell)) {
                    return DataResult.error(() -> spell.get() + " is on face " + (at + 1) + " already: a staff holds a spell once");
                }
            }
        }
        return DataResult.success(staff.withFace(slot, staff.faces().get(slot).withGem(gem)));
    }

    public static DataResult<StaffData> glyph(final StaffData staff, final int slot, final Optional<ResourceLocation> glyph) {
        final Optional<String> bar = bars(staff, slot);
        return bar.<DataResult<StaffData>>map(b -> DataResult.error(() -> b))
                .orElseGet(() -> DataResult.success(staff.withFace(slot, staff.faces().get(slot).withGlyph(glyph))));
    }
}
