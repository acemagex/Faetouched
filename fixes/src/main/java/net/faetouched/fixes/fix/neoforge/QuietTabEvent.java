package net.faetouched.fixes.fix.neoforge;

import java.util.function.Consumer;

import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.Logging;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoadingException;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.fml.event.IModBusEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * For fix {@code neoforge_quiet_tab_event}: hands an event to every mod as {@code ModLoader.postEvent} does, without the
 * two log lines that {@code ModContainer.acceptEvent} writes for each mod and each priority. Order and errors are the same.
 */
public final class QuietTabEvent {

    private static final Logger LOGGER = LogManager.getLogger("faetouched_fixes");

    private QuietTabEvent() {
    }

    /** Tells every mod of the game. */
    public static <T extends Event & IModBusEvent> void post(final T event) {
        post(ModList.get()::forEachModInOrder, event);
    }

    /**
     * Every mod hears the event at one priority before any hears it at the next.
     *
     * @param mods  goes through the mods in their order, as {@code ModList.forEachModInOrder} does
     * @param event what they are told
     * @throws ModLoadingException if a mod's listener fails; the mods after it are not told
     */
    static <T extends Event & IModBusEvent> void post(final Consumer<Consumer<ModContainer>> mods, final T event) {
        for (final EventPriority phase : EventPriority.values()) {
            mods.accept(mod -> tell(mod, phase, event));
        }
    }

    private static <T extends Event & IModBusEvent> void tell(final ModContainer mod, final EventPriority phase,
            final T event) {
        final IEventBus bus = mod.getEventBus();
        if (bus == null) {
            return;
        }
        try {
            bus.post(phase, event);
        } catch (final Throwable t) {
            LOGGER.error(Logging.LOADING, "Caught exception during event {} dispatch for modid {}", event, mod.getModId(), t);
            throw new ModLoadingException(ModLoadingIssue
                    .error("fml.modloadingissue.errorduringevent", event.getClass().getName())
                    .withAffectedMod(mod.getModInfo())
                    .withCause(t));
        }
    }
}
