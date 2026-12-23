package dev.acemagex.trellis.core.world;

import dev.acemagex.heddle.api.Describing;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.trellis.core.rules.Defs.Species;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * A seed's species in lines a player reads. Registered as Heddle's describer of {@code trellis:species}, so another mod
 * can show it too, and the seed's own tooltip asks through the same door.
 */
final class SeedLines {

    private SeedLines() {
    }

    /** The describer. */
    static List<Component> describe(final Describing<String> d) {
        final SeedBook book = SeedBook.here();
        // a client is told of the species a moment after it joins
        if (d.value().isEmpty() || book.entries().isEmpty()) return List.of();
        final Optional<SeedBook.Entry> entry = book.get(d.value());
        return lines(entry, locked(entry, d.viewer().map(Unlocks::get)), SeedLines::itemName);
    }

    /** A crossbreed this viewer has not bred and defended. With no viewer nobody is told so. */
    static boolean locked(final Optional<SeedBook.Entry> entry, final Optional<Set<String>> unlocked) {
        return entry.isPresent() && entry.get().crossbreed() && unlocked.isPresent() && !unlocked.get().contains(entry.get().species().id());
    }

    /** The seed's own tooltip: under its name, before what other mods add. */
    static void tooltip(final ItemTooltipEvent e) {
        final String species = SeedItem.species(e.getItemStack());
        if (species.isEmpty()) return;
        // only this one component: a stack may carry others whose own mods write their lines themselves
        final DataComponentMap only = DataComponentMap.builder().set(TrellisRegistry.SPECIES.get(), species).build();
        e.getToolTip().addAll(Math.min(1, e.getToolTip().size()), HeddleApi.describers().describe(only, e.getContext(), e.getFlags(), e.getEntity()));
    }

    /** {@code locked}: the viewer may not bring it to a plot. */
    static List<Component> lines(final Optional<SeedBook.Entry> entry, final boolean locked, final Function<String, Component> itemName) {
        if (entry.isEmpty()) return List.of(line("trellis.seed.unknown").withStyle(ChatFormatting.RED));
        final Species s = entry.get().species();
        final List<Component> out = new ArrayList<>();
        out.add(line(entry.get().crossbreed() ? "trellis.seed.tier_crossbreed" : "trellis.seed.tier", s.tier()).withStyle(ChatFormatting.GREEN));
        out.add(plain("trellis.seed.growth", number(3 * s.growth()), number(s.fertility())));
        out.add(plain("trellis.seed.water", number(s.water()), number(s.wilt())));
        out.add(plain("trellis.seed.worth", s.mana(), number(s.hardiness()), s.difficulty(), s.plot()));
        if (!s.produce().isEmpty()) out.add(plain("trellis.seed.produce", itemName.apply(s.produce())));
        if (locked) out.add(line("trellis.seed.locked").withStyle(ChatFormatting.RED));
        return List.copyOf(out);
    }

    /** At most two decimals, and none where there are none. */
    static String number(final double v) {
        final BigDecimal b = BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        return b.toPlainString();
    }

    private static Component itemName(final String id) {
        return Optional.ofNullable(ResourceLocation.tryParse(id)).flatMap(BuiltInRegistries.ITEM::getOptional)
                .map(i -> i.getDescription()).orElseGet(() -> Component.literal(id));
    }

    private static MutableComponent line(final String key, final Object... args) {
        return Component.translatable(key, args);
    }

    private static Component plain(final String key, final Object... args) {
        return line(key, args).withStyle(ChatFormatting.GRAY);
    }
}
