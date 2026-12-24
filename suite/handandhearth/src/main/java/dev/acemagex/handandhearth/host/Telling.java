package dev.acemagex.handandhearth.host;

import dev.acemagex.handandhearth.host.HostEntity.Store;
import dev.acemagex.handandhearth.rules.About;
import dev.acemagex.handandhearth.rules.Amount;
import dev.acemagex.handandhearth.rules.Engine.Next;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Span;
import dev.acemagex.handandhearth.rules.Stage;
import dev.acemagex.handandhearth.rules.Work;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** The words about a thing at a station: what it is, how it stands, and when that next changes if all around it stays as it is. */
public final class Telling {

    private Telling() {
    }

    /**
     * Up to three lines.
     *
     * @param thing what lies there; null where nothing does and something only grows
     * @param stage the stage it is in, if its station's data knows it
     * @param when  when what comes next comes about
     */
    static List<Component> of(@Nullable final Component thing, final Work work, final Optional<? extends Stage<?>> stage, final Optional<Next> next, final Optional<About> when) {
        final List<Component> out = new ArrayList<>();
        if (thing != null) out.add(thing);
        if (stage.isEmpty()) return out;
        final Component name = stage(work.process(), work.stage());
        final MutableComponent stands = measured(stage.get()) ? stands(work.process(), work.stage(), stage.get().fit(work)) : name.copy();
        out.add(thing == null ? stands : stands.withStyle(ChatFormatting.GRAY));
        if (next.isPresent() && when.isPresent()) {
            final MutableComponent time = Component.translatable("handandhearth.telling.when." + when.get().word(), when.get().number());
            out.add((next.get().stage().equals(work.stage()) ? Component.translatable("handandhearth.telling.next." + key(next.get().fit()), time)
                    : Component.translatable("handandhearth.telling.next.stage", stage(work.process(), next.get().stage()), time)).withStyle(ChatFormatting.DARK_GRAY));
        }
        return out;
    }

    /** Whether there is a right measure to it at all. */
    private static boolean measured(final Stage<?> stage) {
        return stage.doses().stream().anyMatch(d -> !d.right().equals(Span.ALL));
    }

    private static String key(final Fit fit) {
        return fit.name().toLowerCase(Locale.ROOT);
    }

    /** What a stage is called: its text, or the name its file gives it. The server does not know which texts a client has. */
    public static MutableComponent stage(final String process, final String stage) {
        return Component.translatableWithFallback("handandhearth.stage." + process.replace(':', '.').replace('/', '.') + "." + stage, plain(stage));
    }

    /** A stage and how it stands. */
    public static MutableComponent stands(final String process, final String stage, final Fit fit) {
        return Component.translatable("handandhearth.telling.stands." + key(fit), stage(process, stage));
    }

    /** What a pool, a level or a reading is called: its text, or the name its file gives it. */
    public static MutableComponent measure(final String name) {
        return Component.translatableWithFallback("handandhearth.measure." + name, plain(name));
    }

    /** What a pool or a level has, down to a tenth. */
    public static Component store(final Store store) {
        final String has = number(Math.floorDiv(store.has(), Amount.ONE / 10) * (Amount.ONE / 10));
        return store.holds() > 0 ? Component.translatable("handandhearth.telling.store.pool", measure(store.name()), has, number(store.holds()))
                : Component.translatable("handandhearth.telling.store.level", measure(store.name()), has);
    }

    /** An amount as its file has it. */
    public static String number(final long amount) {
        return amount % Amount.ONE == 0 ? String.valueOf(amount / Amount.ONE) : String.valueOf(Amount.number(amount));
    }

    /** What a handle is called: its text, or the name its block gives it. */
    public static MutableComponent handle(final String name) {
        return Component.translatableWithFallback("handandhearth.handle." + name, plain(name));
    }

    private static String plain(final String name) {
        final String words = name.replace('_', ' ');
        return words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1);
    }
}
