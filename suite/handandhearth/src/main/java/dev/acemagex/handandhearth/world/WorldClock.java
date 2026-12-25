package dev.acemagex.handandhearth.world;

import dev.acemagex.handandhearth.rules.Clock;
import dev.acemagex.heddle.api.TimeClock;
import net.minecraft.world.level.Level;

/** One of Heddle's two clocks in a running world, as a station counts by it. The same on both sides. */
public record WorldClock(TimeClock clock, Level level) implements Clock {

    @Override
    public String name() {
        return clock.getSerializedName();
    }

    @Override
    public long now() {
        return clock.now(level);
    }

    @Override
    public long since(final long then) {
        return TimeClock.elapsed(then, now());
    }
}
