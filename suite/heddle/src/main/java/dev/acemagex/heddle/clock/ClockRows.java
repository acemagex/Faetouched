package dev.acemagex.heddle.clock;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.CurveShape;
import dev.acemagex.heddle.api.TimeClock;
import dev.acemagex.heddle.api.TimeCurve;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;

/**
 * The two clocks on a real server (0.23.0), under the test switch: {@code /heddle test row clocks}, for a server with
 * nobody on it. It runs the day at half speed with NeoForge's own call, as a mod that bends the day does; if a mod has set
 * a speed already, that stands. It answers {@code [heddle-test] clocks ok} or {@code [heddle-test] clocks FAIL <why>}, and
 * says how far the day ran. Internal: test only.
 */
public final class ClockRows {

    private static final Logger LOG = LogUtils.getLogger();
    /** Their value is the ticks that have passed, exactly: a power of two loses nothing. */
    private static final CurveShape COUNTING = new CurveShape.Points(List.of(new CurveShape.Point(0, 0), new CurveShape.Point(0x1p40, 0x1p40)));
    private static final int WATCHED = 200;
    /** As a night asleep, and as a command that sets the morning again. */
    private static final int LEAP = 12_000;
    private static final int BACK = 9_000;

    private ServerLevel level;
    private int age;
    private TimeCurve game;
    private TimeCurve day;
    private long gameWas;
    private long dayWas;
    /** Whether the row itself runs the day at half speed. */
    private boolean halved;
    private double last;
    private double ran;
    private double afterBack;

    /** Joins {@code /heddle}, whose own commands are registered before it. */
    public void register(final CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("heddle").then(Commands.literal("test")
                .then(Commands.literal("row").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("clocks").executes(c -> start(c.getSource().getServer().overworld()))))));
    }

    private int start(final ServerLevel in) {
        if (level != null) {
            LOG.info("[heddle-test] clocks FAIL it is still running");
            return 0;
        }
        level = in;
        age = -1;
        return 1;
    }

    /** Each server tick. */
    public void tick() {
        if (level == null) return;
        final long gameNow = TimeClock.GAME.now(level);
        final long dayNow = TimeClock.DAY.now(level);
        if (++age == 0) {
            // not in the command: that runs after the levels' tick or before it, depending on who gave it
            halved = level.getDayTimePerTick() < 0;
            if (halved) level.setDayTimePerTick(0.5F);
            gameWas = gameNow;
            dayWas = dayNow;
            game = TimeCurve.from(TimeClock.GAME, gameNow, COUNTING);
            day = TimeCurve.from(TimeClock.DAY, dayNow, COUNTING);
            last = 0;
            return;
        }
        final String why = step(age, gameNow, dayNow);
        if (why == null) return;
        LOG.info("[heddle-test] clocks {}", why.isEmpty() ? "ok, the day ran " + ran + " of " + WATCHED + " ticks" : "FAIL " + why);
        if (halved) level.setDayTimePerTick(-1);
        level = null;
    }

    /** What is wrong; empty once all is well, null while it goes on. */
    private String step(final int n, final long gameNow, final long dayNow) {
        if (game.value(gameNow) != n) return "after " + n + " ticks the game clock's curve is at " + game.value(gameNow);
        final double value = day.value(dayNow);
        if (value < last) return "the day clock's curve fell from " + last + " to " + value;
        if (n < WATCHED) {
            last = value;
            return null;
        }
        if (n == WATCHED) {
            if (value != dayNow - dayWas || !(value > 0) || halved && Math.abs(value - WATCHED / 2.0) > 1) {
                return "in " + n + " ticks the day ran " + (dayNow - dayWas) + ", and its curve " + value;
            }
            for (final ServerLevel l : level.getServer().getAllLevels()) {
                if (TimeClock.DAY.now(l) != dayNow || TimeClock.GAME.now(l) != gameNow) return l.dimension().location() + " has clocks of its own";
            }
            ran = value;
            last = value + LEAP;
            level.setDayTime(dayNow + LEAP);
            return null;
        }
        if (n == WATCHED + 1) {
            // the leap counts whole, and once settled, the way back takes nothing away
            last = value;
            day = day.settled(dayNow);
            level.setDayTime(dayNow - BACK);
            return null;
        }
        if (n == WATCHED + 2) {
            if (value != last) return "the day was set back, and its curve moved from " + last + " to " + value;
            day = day.settled(dayNow);
            afterBack = value;
            return null;
        }
        if (n < 2 * WATCHED) {
            last = value;
            return null;
        }
        if (!(value > afterBack)) return "a settled curve did not go on after the day was set back: " + value;
        level.setDayTime(dayWas + (gameNow - gameWas));
        return "";
    }
}
