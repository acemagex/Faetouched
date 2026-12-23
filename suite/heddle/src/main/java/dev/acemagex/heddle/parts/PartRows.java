package dev.acemagex.heddle.parts;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.PartSource;
import dev.acemagex.heddle.api.StackPart;
import dev.acemagex.heddle.api.StackParts;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import org.slf4j.Logger;

/**
 * Stacks in stacks on a real server (0.24.0), under the test switch: {@code /heddle test row parts}. The game's own bundle
 * stands in for assembled equipment, since real stacks nest in it; a barrier block says it contains itself. It answers
 * {@code [heddle-test] parts ok} or {@code [heddle-test] parts FAIL <why>}. Internal: test only.
 */
public final class PartRows {

    private static final Logger LOG = LogUtils.getLogger();

    private final StackParts parts;

    public PartRows(final StackParts parts) {
        this.parts = parts;
    }

    /** The two test sources. */
    public static void sources(final BiConsumer<Item, PartSource> to) {
        to.accept(Items.BUNDLE, stack -> {
            final List<StackPart> out = new ArrayList<>();
            for (final ItemStack in : stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).items()) out.add(new StackPart("slot_" + out.size(), in));
            return out;
        });
        to.accept(Items.BARRIER, stack -> List.of(new StackPart("self", stack), new StackPart("nothing", ItemStack.EMPTY), new StackPart("stick", new ItemStack(Items.STICK))));
    }

    /** Joins {@code /heddle}, whose own commands are registered before it. */
    public void register(final CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("heddle").then(Commands.literal("test")
                .then(Commands.literal("row").requires(s -> s.hasPermission(2)).then(Commands.literal("parts").executes(c -> run())))));
    }

    private int run() {
        String why;
        try {
            why = wrong();
        } catch (final RuntimeException ex) {
            LOG.error("Heddle: row parts threw", ex);
            why = "threw " + ex;
        }
        LOG.info("[heddle-test] parts {}", why == null ? "ok" : "FAIL " + why);
        return why == null ? 1 : 0;
    }

    private static ItemStack bundle(final ItemStack... in) {
        final ItemStack b = new ItemStack(Items.BUNDLE);
        b.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(in)));
        return b;
    }

    private static List<String> named(final List<StackPart> parts) {
        return parts.stream().map(p -> p.name() + "=" + p.stack().getCount() + " " + p.stack().getItem()).toList();
    }

    private String wrong() {
        final ItemStack outer = bundle(new ItemStack(Items.IRON_INGOT, 3), bundle(new ItemStack(Items.STRING, 2)));
        final List<String> all = named(parts.all(outer));
        if (!all.equals(List.of("slot_0=3 minecraft:iron_ingot", "slot_1=1 minecraft:bundle", "slot_1/slot_0=2 minecraft:string"))) return "a bundle in a bundle reads " + all;
        if (parts.of(outer).size() != 2) return "directly in it are " + named(parts.of(outer));
        final ItemStack string = parts.find(outer, "slot_1/slot_0").orElse(ItemStack.EMPTY);
        if (!string.is(Items.STRING)) return "by its path there is " + string;
        string.setCount(64);
        if (!named(parts.all(outer)).equals(all)) return "what was found by its path could be changed";
        for (final StackPart p : parts.all(outer)) p.stack().setCount(64);
        for (final StackPart p : parts.of(outer)) p.stack().setCount(64);
        if (!named(parts.all(outer)).equals(all)) return "what a list gave out could be changed";
        final List<String> self = named(parts.all(new ItemStack(Items.BARRIER)));
        if (!self.equals(List.of("stick=1 minecraft:stick"))) return "a stack in itself reads " + self;
        if (!parts.has(Items.BUNDLE) || parts.has(Items.STICK) || !parts.all(new ItemStack(Items.STICK)).isEmpty()) return "a stick has parts, or a bundle none";
        return null;
    }
}
