package dev.acemagex.cantrip.staff;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.engine.Loadout;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Changes to a staff's parts, with the rules that hold whoever makes them [contract 3.1]: each gives a new staff, or says why
 *  not. {@link #glyph} is the operator's and writes over what is there; what a player makes is for good, and
 *  {@link #make}, {@link #carve} and {@link #enchant} refuse to do it twice. */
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

    /** A plain staff item made a staff of this frame and wood. Refused on one that has either. */
    static Either<StaffData, Component> make(final StaffData staff, final ResourceLocation frame, final Optional<ResourceLocation> wood) {
        if (!staff.readable()) return newer();
        if (staff.frame().isPresent() || staff.wood().isPresent()) return Either.right(Component.translatable("cantrip.make.made"));
        return Either.left(staff.withFrame(Optional.of(frame)).withWood(wood));
    }

    /** A glyph on a face that has none; on the first such face when none is named. */
    static Either<StaffData, Component> carve(final StaffData staff, final OptionalInt slot, final ResourceLocation glyph) {
        if (!staff.readable()) return newer();
        final OptionalInt at = slot.isPresent() ? slot : MakeSettings.free(staff.faces().stream().map(StaffData.Face::glyph).toList());
        if (at.isEmpty()) return Either.right(Component.translatable("cantrip.make.faces_full"));
        final StaffData.Face face = staff.faces().get(at.getAsInt());
        if (face.glyph().isPresent()) return Either.right(Component.translatable("cantrip.make.face_taken", at.getAsInt() + 1));
        return Either.left(staff.withFace(at.getAsInt(), face.withGlyph(Optional.of(glyph))));
    }

    /** An enchantment on a staff that has none [the author, 152 B]. */
    static Either<StaffData, Component> enchant(final StaffData staff, final ResourceLocation enchantment) {
        if (!staff.readable()) return newer();
        if (staff.enchantment().isPresent()) return Either.right(Component.translatable("cantrip.make.enchanted"));
        return Either.left(staff.withEnchantment(Optional.of(enchantment)));
    }

    private static Either<StaffData, Component> newer() {
        return Either.right(Component.translatable("cantrip.staff.newer"));
    }
}
