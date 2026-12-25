package dev.acemagex.stint.test;

import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.StintEndedEvent;
import dev.acemagex.stint.record.Rec;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * What a player reads when a step fails its stint (0.22.0, {@code fail-words}): the step's own words when its work fails, and
 * that the time ran out when it did. {@code carve-ruin} asks here for the words of a carving with none of its own. Internal:
 * test only.
 */
final class FailRows {

    private static final int SLOT = 64;
    /** The words in {@code test/fail_words.json}: plain text, which its key is too. */
    private static final String OWN = "the test went wrong";
    /** Longer than the step's {@code length}, so the stint has ended whatever the server was doing. */
    private static final int PATIENCE = 200;
    private static boolean listening;
    /** A failed stint's key and the translation key of what was said of it. */
    private static final Map<String, String> SAID = new HashMap<>();
    private static final Runnable NONE = () -> { };
    /** Run once, as the next stint fails, while its piece still stands: its remains can take that away. Later rows fail stints too. */
    private static Runnable onFailed = NONE;

    private FailRows() {
    }

    static boolean run(final ServerLevel level, final String row) {
        if (!row.equals("fail-words")) return false;
        final BlockPos pos = CarveRows.place(level, SLOT);
        CarveRows.once(row, () -> level.isPositionEntityTicking(pos), () -> work(level, row, pos));
        return true;
    }

    /** Has every failure from now on heard, and this run as the next one is told. */
    static void listen(final Runnable then) {
        SAID.clear();
        onFailed = then;
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener(StintEndedEvent.class, e -> {
            if (e.reason() != StintEndReason.FAILED) return;
            SAID.put(e.record().identity().asKey(), key(e.detail()));
            final Runnable then = onFailed;
            onFailed = NONE;
            then.run();
        });
    }

    /** What was said of a failed stint: a translation key or plain text, or empty when it has not failed. */
    static Optional<String> said(final String stint) {
        return Optional.ofNullable(SAID.get(stint));
    }

    private static String key(final Optional<Component> words) {
        return words.map(w -> w.getContents() instanceof TranslatableContents t ? t.getKey() : w.getString()).orElse("nothing");
    }

    private static String work(final ServerLevel level, final String row, final BlockPos pos) {
        listen(NONE);
        final FakePlayer p = CraftRows.player(level, pos);
        final Optional<Rec> failed = begin(level, p, pos);
        if (failed.isEmpty()) return "no stint began";
        final String first = failed.get().identity().asKey();
        Stint.engine().act(p, failed.get().identity(), "work", new TestOpen.Score(-1));
        final String own = said(first).orElse("nothing, for it did not fail");
        if (!own.equals(OWN)) return "a step that failed said " + own + ", not its own words";
        final Optional<Rec> late = begin(level, p, pos.east(2));
        if (late.isEmpty()) return "no second stint began";
        final String second = late.get().identity().asKey();
        CarveRows.once(row, () -> said(second).isPresent(), PATIENCE, () -> {
            final String time = said(second).orElse("nothing, for it did not fail");
            return time.equals("stint.failed.time") ? null : "a step whose time ran out said " + time;
        });
        return CarveRows.GOING_ON;
    }

    private static Optional<Rec> begin(final ServerLevel level, final FakePlayer p, final BlockPos at) {
        level.setBlock(at, Blocks.CHISELED_RED_SANDSTONE.defaultBlockState(), 3);
        Stint.engine().touch(p, new Touched.Block(at, Direction.SOUTH, Vec3.atCenterOf(at)));
        return Stint.engine().file().at(level.dimension(), at);
    }
}
