package perfrecord;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import perfprobe.Standalone;

/**
 * The jar for ordinary play: it records from the start of the game to its end, into a new folder under local/perf/ in the game's
 * folder, and does nothing else. No network, no commands, no change to the game, nothing written elsewhere. It stops by itself
 * at the limits in Standalone.
 */
@Mod(value = "perfrecord", dist = Dist.CLIENT)
public class PerfRecord {
    public PerfRecord() {
        Standalone.start();
    }
}
