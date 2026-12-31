package dev.acemagex.handandhearth.host;

import dev.acemagex.handandhearth.host.HostEntity.Store;
import dev.acemagex.handandhearth.rules.About;
import dev.acemagex.handandhearth.rules.Amount;
import dev.acemagex.handandhearth.rules.Engine.Next;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Stage;
import dev.acemagex.handandhearth.rules.Work;
import java.math.BigDecimal;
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
     * @param waits the pool it goes short of, if nothing comes next
     */
    static List<Component> of(@Nullable final Component thing, final Work work, final Optional<? extends Stage<?>> stage, final Optional<Next> next, final Optional<About> when, final Optional<String> waits) {
        final List<Component> out = new ArrayList<>();
        if (thing != null) out.add(thing);
        if (stage.isEmpty()) return out;
        final Component name = stage(work.process(), work.stage());
        final Fit fit = stage.get().fit(work);
        // "not enough yet" would ask for more of what spoils it
        final boolean plain = !stage.get().measured() || fit == Fit.TOO_LITTLE && stage.get().readyEarly();
        final MutableComponent stands = stage.get().stuck(work) ? Component.translatable("handandhearth.telling.stuck", name) : plain ? name.copy() : stands(work.process(), work.stage(), fit);
        out.add(thing == null ? stands : stands.withStyle(ChatFormatting.GRAY));
        if (next.isPresent() && when.isPresent()) {
            final MutableComponent time = Component.translatable("handandhearth.telling.when." + when.get().word(), when.get().number());
            out.add((next.get().stage().equals(work.stage()) ? Component.translatable("handandhearth.telling.next." + key(next.get().fit()), time)
                    : Component.translatable("handandhearth.telling.next.stage", stage(work.process(), next.get().stage()), time)).withStyle(ChatFormatting.DARK_GRAY));
        } else waits.ifPresent(pool -> out.add(Component.translatable("handandhearth.telling.waits", measure(pool)).withStyle(ChatFormatting.DARK_GRAY)));
        return out;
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
        // a double of ten million and a half would be 1.00000005E7
        return BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(Amount.ONE)).stripTrailingZeros().toPlainString();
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
