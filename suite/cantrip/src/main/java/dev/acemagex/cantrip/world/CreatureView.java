package dev.acemagex.cantrip.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.staff.StaffLines;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * What a player sees of a creature's magic by looking at it: its Kind, what it resists and is weak to at this moment (its
 * statuses and a break counted), and how near it is to breaking. Made on the server when it is asked for, sent, and put into
 * words on the client. Names no other mod: a mod that shows creatures (Jade) has a class of its own that asks here.
 *
 * @param resists each element whose resistance is not 0 now, in the elements' order
 * @param fill    its break meter, in whole percent
 * @param broken  the ticks it is still broken; 0 when it is not
 */
public record CreatureView(Optional<ResourceLocation> kind, List<Resist> resists, int fill, int broken) {

    public record Resist(ResourceLocation element, int colour, int value) {
        private static final Codec<Resist> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("element").forGetter(Resist::element),
                Codec.INT.fieldOf("colour").forGetter(Resist::colour),
                Codec.INT.fieldOf("value").forGetter(Resist::value)).apply(i, Resist::new));
    }

    public static final Codec<CreatureView> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.optionalFieldOf("kind").forGetter(CreatureView::kind),
            Resist.CODEC.listOf().optionalFieldOf("resists", List.of()).forGetter(CreatureView::resists),
            Codec.INT.optionalFieldOf("fill", 0).forGetter(CreatureView::fill),
            Codec.INT.optionalFieldOf("broken", 0).forGetter(CreatureView::broken)).apply(i, CreatureView::new));

    public CreatureView {
        resists = List.copyOf(resists);
    }

    /** A creature as it stands now; nothing for one that Cantrip has nothing to say of. */
    public static Optional<CreatureView> of(final LivingEntity e) {
        if (!(e.level() instanceof ServerLevel level) || !e.isAlive()) return Optional.empty();
        final World w = Cantrip.worlds().at(level);
        final LivingCombatant c = w.of(e);
        final List<Resist> resists = new ArrayList<>();
        Cantrip.definitions().elements().values().forEach(el -> {
            final int v = w.battle().resistanceNow(c, el.id());
            if (v != 0) resists.add(new Resist(el.id(), el.colour(), v));
        });
        final Battle.MeterNow m = w.battle().meterNow(c);
        final CreatureView out = new CreatureView(w.battle().natural(c) ? c.nature().kind() : Optional.empty(), resists, m.fill(), m.broken());
        return out.says() ? Optional.of(out) : Optional.empty();
    }

    private boolean says() {
        return kind.isPresent() || !resists.isEmpty() || fill > 0 || broken > 0;
    }

    /** In words: "Kind: Undead", "Resists: Fire 50%", "Weak to: Lightning 50%", "Break: 40%" or "Broken: 3 s". */
    public List<Component> lines() {
        final List<Component> out = new ArrayList<>();
        kind.ifPresent(k -> out.add(Component.translatable("cantrip.creature.kind", StaffLines.name("kind", k)).withStyle(ChatFormatting.GRAY)));
        some(v -> v > 0).ifPresent(l -> out.add(Component.translatable("cantrip.creature.resists", l).withStyle(ChatFormatting.GRAY)));
        some(v -> v < 0).ifPresent(l -> out.add(Component.translatable("cantrip.creature.weak", l).withStyle(ChatFormatting.GRAY)));
        if (broken > 0) out.add(Component.translatable("cantrip.creature.broken", Math.ceilDiv(broken, 20)).withStyle(ChatFormatting.GOLD));
        else if (fill > 0) out.add(Component.translatable("cantrip.creature.break", fill).withStyle(ChatFormatting.GRAY));
        return out;
    }

    /** "Fire 50%, Ice 25%", each in its element's colour. */
    private Optional<MutableComponent> some(final Predicate<Integer> which) {
        MutableComponent out = null;
        for (final Resist r : resists) {
            if (!which.test(r.value())) continue;
            final MutableComponent one = Component.empty().append(StaffLines.name("tag", r.element())).append(" " + Math.abs(r.value()) + "%").withStyle(s -> s.withColor(r.colour()));
            out = out == null ? Component.empty().append(one) : out.append(", ").append(one);
        }
        return Optional.ofNullable(out);
    }
}
