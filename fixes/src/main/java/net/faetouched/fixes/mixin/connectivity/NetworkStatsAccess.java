package net.faetouched.fixes.mixin.connectivity;

import java.util.List;
import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Fix {@code connectivity_closed_worlds}: where Connectivity keeps the packets of the last minutes. */
@Mixin(targets = "com.connectivity.networkstats.NetworkStatGatherer", remap = false)
public interface NetworkStatsAccess {

    @Accessor("minuteData")
    static List<Map<?, ?>> faetouched_fixes$minutes() {
        throw new AssertionError();
    }

    @Accessor("connectionPacketData")
    static Map<?, ?> faetouched_fixes$now() {
        throw new AssertionError();
    }
}
