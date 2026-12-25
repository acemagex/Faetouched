package dev.acemagex.cantrip.staff;

import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Either;
import com.mojang.logging.LogUtils;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Verdict;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

/**
 * Two conditions a pack asks before work on magic things begins, since {@link Making} can only refuse it at its end: whether a
 * staff would take a part, and whether the acting player knows a cut.
 *
 * <p>A staff is asked by doing the work and letting it go: the answer and its words are the outcome's own.
 */
public final class Asking implements Condition {

    private static final Logger LOG = LogUtils.getLogger();

    private final AskSettings set;
    private final JsonObject source;
    private boolean told;

    private Asking(final AskSettings set, final JsonObject source) {
        this.set = set;
        this.source = source;
    }

    public static void registerHeddle(final RegisterHeddleEvent e) {
        e.condition(Cantrip.id(AskSettings.TAKES), (settings, reader) -> AskSettings.takes(settings, reader).map(s -> new Asking(s, settings)));
        e.condition(Cantrip.id(AskSettings.KNOWS), (settings, reader) -> AskSettings.knows(settings, reader).map(s -> new Asking(s, settings)));
    }

    @Override
    public JsonObject source() {
        return source;
    }

    @Override
    public Verdict test(final RuleContext ctx) {
        final Definitions defs = Cantrip.definitions();
        final MakeSettings.Op op = set.work().orElse(MakeSettings.Op.LEARN_SPELL);
        final Map<ResourceLocation, ?> parts = switch (op) {
            case MAKE_STAFF -> defs.frames();
            case CARVE_GLYPH -> defs.glyphs();
            case ENCHANT_STAFF -> defs.enchantments();
            case CUT_GEM, LEARN_SPELL -> defs.spells();
        };
        // Parts are read after rules may be, so a name no file has is told where it is asked about.
        if (!parts.containsKey(set.part())) return mistake(set.part() + " is no " + op.part);
        if (set.work().isEmpty()) {
            return Verdict.of(ctx.actor().filter(p -> CantripItems.CASTER.get(p).known().contains(set.part())).isPresent(), Component.translatable("cantrip.ask.unknown_cut"));
        }
        final ItemStack stack = ctx.item().orElse(ItemStack.EMPTY);
        if (!(stack.getItem() instanceof StaffItem)) return Verdict.no(Component.translatable("cantrip.ask.no_staff"));
        final StaffData staff = stack.getOrDefault(CantripItems.STAFF.get(), StaffData.BARE);
        OptionalInt slot = OptionalInt.empty();
        if (set.face().isPresent()) {
            final double face = set.face().get().value(ctx);
            slot = MakeSettings.slot(face);
            if (slot.isEmpty()) return mistake("its \"face\" came to " + face + ", which is none of a staff's");
        }
        final Either<StaffData, Component> done = switch (op) {
            case MAKE_STAFF -> StaffEdits.make(staff, set.part(), Optional.empty());
            case ENCHANT_STAFF -> StaffEdits.enchant(staff, set.part());
            default -> StaffEdits.carve(staff, slot, set.part());
        };
        return done.map(x -> Verdict.yes(), Verdict::no);
    }

    /** What the file has wrong: no to whoever asks, and said in the log once. */
    private Verdict mistake(final String why) {
        if (!told) LOG.warn("Cantrip: {} asks for what cannot be: {}", source, why);
        told = true;
        return Verdict.no(Component.translatable("cantrip.ask.mistake"));
    }
}
