package net.faetouched.fixes.fix.distanthorizons;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiGeneratorPlan;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiAfterDhInitEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import org.slf4j.Logger;

/**
 * Fix {@code dh_threads_from_file}: beside C2ME and Chunky, Distant Horizons lays its own thread count (half the
 * processor's threads, or C2ME's count) over the one in its settings at every start. Once it says that it is ready,
 * that is taken off again through its own API, and {@code numberOfThreads} from the file or its settings screen counts.
 *
 * <p>Distant Horizons does it so that Chunky's fast land making can't leave it behind, and because its own land making
 * would starve. So while its land making is on, its number stays.
 *
 * <p>Names Distant Horizons' classes: load it only when the fix is armed.
 */
public final class ThreadsFromFile {

    private ThreadsFromFile() {
    }

    /** Distant Horizons fires the event once; bound later than that, it is fired at once. */
    public static void setup(Logger log) {
        DhApi.events.bind(DhApiAfterDhInitEvent.class, new Ready(log));
    }

    /** What is to happen with a thread count that is laid over the file's; kept apart so it can be tested. */
    static String decide(IDhApiConfigValue<Integer> threads, boolean landMakingOff) {
        final Integer laidOver = threads.getApiValue();
        if (laidOver == null) {
            return "nothing is laid over the settings: " + threads.getTrueValue() + " threads";
        }
        if (!landMakingOff) {
            return "its own land making is on, so it keeps the " + laidOver + " threads it chose";
        }
        if (!threads.clearValue()) {
            return "it refuses to give up the " + laidOver + " threads it chose";
        }
        return threads.getValue() + " threads, as its settings say, instead of the " + laidOver + " it chose";
    }

    /** Public, with a name: Distant Horizons calls it from its own code. */
    public static final class Ready extends DhApiAfterDhInitEvent {
        private final Logger log;

        Ready(Logger log) {
            this.log = log;
        }

        @Override
        public void afterDistantHorizonsInit(DhApiEventParam<Void> input) {
            final IDhApiConfig configs = DhApi.Delayed.configs;
            final boolean off = configs.worldGenerator().GeneratorPlan().getValue() == EDhApiGeneratorPlan.DISABLED;
            log.info("Fix dh_threads_from_file: {}", decide(configs.multiThreading().threadCount(), off));
        }
    }
}
