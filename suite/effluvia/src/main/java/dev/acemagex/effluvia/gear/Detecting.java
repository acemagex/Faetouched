package dev.acemagex.effluvia.gear;

import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.engine.GasLevel;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

/** A held item that gives a signal for the gases round its holder, such as a lamp. It never lights them. */
public final class Detecting {

    /** Ticks between two looks. */
    private static final int EVERY = 20;
    /** The item's model shows it, by custom model data {@link #BLUE_MODEL}. */
    private static final String BLUE = "blue";
    private static final CustomModelData BLUE_MODEL = new CustomModelData(1);
    /** The holder sees smoke. */
    private static final String GUTTER = "gutter";
    // The cells looked at: three by three columns, from the block below the feet to two above the head.
    private static final int DOWN = 1;
    private static final int UP = 3;

    private Detecting() {
    }

    public static void tick(final ServerPlayer player, final GasLevel gas, final Gear gear) {
        if (player.tickCount % EVERY != 0) {
            return;
        }
        final Map<String, Set<Integer>> all = new LinkedHashMap<>();
        for (final InteractionHand hand : InteractionHand.values()) {
            final ItemStack held = player.getItemInHand(hand);
            if (gear.detectors().containsKey(held.getItem())) {
                final Map<String, Set<Integer>> given = look(player.blockPosition(), gas, gear.detectors().get(held.getItem()));
                colour(held, given.containsKey(BLUE));
                given.forEach((signal, gases) -> all.computeIfAbsent(signal, s -> new LinkedHashSet<>()).addAll(gases));
            }
        }
        tell(player, all, gear);
    }

    /** Each signal given here, with the gases that give it, both in the order they were met. */
    public static Map<String, Set<Integer>> look(final BlockPos feet, final GasLevel gas, final Map<Integer, String> signals) {
        final Map<String, Set<Integer>> given = new LinkedHashMap<>();
        for (final BlockPos p : BlockPos.betweenClosed(feet.offset(-1, -DOWN, -1), feet.offset(1, UP, 1))) {
            final int number = CellAccess.gasOf(gas.cellAt(p.getX(), p.getY(), p.getZ()));
            final String signal = signals.get(number);
            if (signal != null) {
                given.computeIfAbsent(signal, s -> new LinkedHashSet<>()).add(number);
            }
        }
        return given;
    }

    private static void colour(final ItemStack held, final boolean toBlue) {
        final boolean blue = BLUE_MODEL.equals(held.get(DataComponents.CUSTOM_MODEL_DATA));
        if (toBlue && !blue) {
            held.set(DataComponents.CUSTOM_MODEL_DATA, BLUE_MODEL);
        } else if (!toBlue && blue) {
            held.remove(DataComponents.CUSTOM_MODEL_DATA);
        }
    }

    private static void tell(final ServerPlayer player, final Map<String, Set<Integer>> given, final Gear gear) {
        if (given.containsKey(GUTTER)) {
            player.serverLevel().sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 1, player.getZ(), 3, 0.15, 0.15, 0.15, 0.01);
        }
        if (!given.isEmpty()) {
            player.displayClientMessage(words(given, gear), true);
        }
    }

    private static Component words(final Map<String, Set<Integer>> given, final Gear gear) {
        final MutableComponent all = Component.empty();
        given.forEach((signal, gases) -> {
            final MutableComponent names = Component.empty();
            for (final int g : gases) {
                names.append(names.getSiblings().isEmpty() ? "" : ", ").append(gear.fluids().get(g).getFluidType().getDescription());
            }
            all.append(all.getSiblings().isEmpty() ? "" : " ").append(switch (signal) {
                case BLUE -> Component.translatable("effluvia.detector.blue", names);
                case GUTTER -> Component.translatable("effluvia.detector.gutter", names);
                default -> Component.translatable("effluvia.detector.other", signal, names);
            });
        });
        return all;
    }
}
