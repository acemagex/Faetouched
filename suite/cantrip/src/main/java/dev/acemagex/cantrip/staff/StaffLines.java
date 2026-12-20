package dev.acemagex.cantrip.staff;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** A staff in words [contract 3.1]: its tooltip, what another mod shows of it through Heddle's describers, and the commands'.
 *  A part's name is its translation, {@code cantrip.<kind>.<namespace>.<path>}, or its ID where a pack has written none. */
public final class StaffLines {

    private StaffLines() {
    }

    public static MutableComponent name(final String kind, final ResourceLocation id) {
        return Component.translatableWithFallback("cantrip." + kind + "." + id.getNamespace() + "." + id.getPath().replace('/', '.'), id.toString());
    }

    /**
     * @param more what else is to be said of a gem, from its own stack (another mod's quality of it)
     */
    public static List<Component> of(final StaffData staff, final PartsValue parts, final Function<ItemStack, List<Component>> more) {
        final List<Component> out = new ArrayList<>();
        if (!staff.readable()) {
            out.add(Component.translatable("cantrip.staff.newer").withStyle(ChatFormatting.RED));
            return out;
        }
        part(out, "frame", staff.frame());
        part(out, "wood", staff.wood());
        part(out, "enchantment", staff.enchantment());
        for (int i = 0; i < staff.faces().size(); i++) {
            out.add(face(i, staff.faces().get(i), parts));
            for (final Component line : more.apply(staff.faces().get(i).gem().stack())) out.add(Component.literal("   ").append(line));
        }
        return out;
    }

    /** A staff's lines with nothing said of its gems but their spells. */
    public static List<Component> of(final StaffData staff, final PartsValue parts) {
        return of(staff, parts, gem -> List.of());
    }

    private static void part(final List<Component> out, final String kind, final Optional<ResourceLocation> id) {
        id.ifPresent(x -> out.add(Component.translatable("cantrip.staff." + kind, name(kind, x)).withStyle(ChatFormatting.GRAY)));
    }

    /** "1 Bolt + Split": the spell in its colour, the glyph dark where the two have no design. */
    private static Component face(final int slot, final StaffData.Face f, final PartsValue parts) {
        final Optional<ResourceLocation> spell = f.gem().look(s -> Optional.ofNullable(s.get(CantripItems.CUT_GEM.get()))).map(CutGem::spell);
        final MutableComponent gem = spell.<MutableComponent>map(s -> name("spell", s).withStyle(st -> st.withColor(parts.colour(s))))
                .orElseGet(() -> Component.translatable(f.gem().isEmpty() ? "cantrip.staff.no_gem" : "cantrip.staff.strange_gem").withStyle(ChatFormatting.DARK_GRAY));
        final MutableComponent line = Component.literal((slot + 1) + " ").withStyle(ChatFormatting.DARK_GRAY).append(gem);
        f.glyph().ifPresent(g -> {
            final boolean works = spell.isPresent() && parts.designed(spell.get(), g);
            line.append(Component.literal(" + ").withStyle(ChatFormatting.DARK_GRAY)).append(name("glyph", g).withStyle(works ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
        });
        return line;
    }

    public static List<Component> of(final CutGem gem, final PartsValue parts) {
        return List.of(name("spell", gem.spell()).withStyle(st -> st.withColor(parts.colour(gem.spell()))));
    }
}
