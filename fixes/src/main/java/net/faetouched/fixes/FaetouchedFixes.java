package net.faetouched.fixes;

import java.util.List;
import java.util.function.BooleanSupplier;

import net.faetouched.fixes.core.FixGate;
import net.faetouched.fixes.core.FixSwitches;
import net.faetouched.fixes.core.FixesMixinPlugin;
import net.faetouched.fixes.core.VerifyCounter;
import net.faetouched.fixes.core.Fixes;
import net.faetouched.fixes.fix.flight.FlightSettings;
import net.faetouched.fixes.fix.flywheel.HelperCommand;
import net.faetouched.fixes.fix.lithostitched.CellularCells;
import net.faetouched.fixes.fix.patchouli.GuideBook;
import net.faetouched.fixes.fix.unium.ParityProbe;
import net.faetouched.fixes.fix.worldpreview.RunningWorld;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** The mod's entry point: the fixes themselves are mixins chosen by {@link FixesMixinPlugin}. */
@Mod(FaetouchedFixes.MOD_ID)
public final class FaetouchedFixes {

    public static final String MOD_ID = "faetouched_fixes";

    public FaetouchedFixes(IEventBus mods, ModContainer mod) {
        int armed = 0;
        for (FixGate.Decision d : FixesMixinPlugin.decisions()) {
            if (d.active()) {
                armed++;
            }
        }
        FixesMixinPlugin.LOG.info("Faetouched Fixes: {} of {} fixes armed", armed, FixesMixinPlugin.decisions().size());
        final List<String> verifying = FixGate.verifying(FixesMixinPlugin.decisions(), FixSwitches::verify);
        if (!verifying.isEmpty()) {
            FixesMixinPlugin.LOG.warn("Faetouched Fixes: verify mode is on for {} (-D{}<id>.verify=true): the original answers are "
                    + "computed too, so this run is slower than normal", verifying, FixSwitches.PREFIX);
        }
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> onServerStopped());
        // Its classes name Dynamic Trees' types: touched only when the fix is armed (both mods present).
        if (armed(Fixes.UNIUM_DT_PREVIEW.id())) {
            ParityProbe.setup();
        }
        if (armed(Fixes.FLIGHT_SPEED_LIMIT.id())) {
            FlightSettings.setup(mods, mod);
        }
        // Names Patchouli's types.
        if (armed(Fixes.PATCHOULI_GUIDE_BOOK.id())) {
            GuideBook.setup(mods);
        }
        // Client classes: the fix is never armed on a dedicated server.
        if (armed(Fixes.FLYWHEEL_HELPERS.id())) {
            HelperCommand.setup();
        }
        // Whoever shows World Preview's map in a place of its own may only show a right one, and asks for this word. Beside C2ME
        // a map must also be one that can be closed.
        if (armed(Fixes.WORLD_PREVIEW_QUIET_SERVER.id()) && armed(Fixes.WORLD_PREVIEW_OWN_LAND.id())
                && armed(Fixes.WORLD_PREVIEW_RUNNING_WORLD.id())
                && (armed(Fixes.WORLD_PREVIEW_PUT_AWAY.id()) || !ModList.get().isLoaded("c2me"))) {
            mods.addListener(InterModEnqueueEvent.class, event -> vouchForTheMap());
        }
    }

    /** The word is a question that the other mod may ask: whether data is being read for a map now, and a new world should wait. */
    private static void vouchForTheMap() {
        final List<String> missing = RunningWorld.missing(ModList.get()::isLoaded);
        if (missing.isEmpty()) {
            InterModComms.sendTo("wicket", "true_map", () -> (BooleanSupplier) RunningWorld::readsForAMap);
        } else {
            FixesMixinPlugin.LOG.error("Faetouched Fixes doesn't vouch for World Preview's map: a mod keeps its data elsewhere now: {}", missing);
        }
    }

    private static boolean armed(String fixId) {
        for (FixGate.Decision d : FixesMixinPlugin.decisions()) {
            if (d.active() && d.fix().id().equals(fixId)) {
                return true;
            }
        }
        return false;
    }

    // A stopped server's worldgen caches are dropped (they are keyed by the world seed, so this only
    // frees memory), and verify mode's totals go to the log, where a benchmark run reads them.
    private static void onServerStopped() {
        CellularCells.clear();
        for (VerifyCounter counter : VerifyCounter.all()) {
            if (counter.checks() > 0) {
                if (counter.mismatches() > 0) {
                    FixesMixinPlugin.LOG.error(counter.summary());
                } else {
                    FixesMixinPlugin.LOG.info(counter.summary());
                }
            }
        }
    }
}
