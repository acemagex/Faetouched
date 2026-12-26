package net.faetouched.fixes.fix.unium;

import java.lang.reflect.Field;
import java.util.Set;
import java.util.TreeSet;

import net.faetouched.fixes.core.MixinRemoval;
import org.slf4j.Logger;

/**
 * Fix {@code unium_beside_dh}: beside C2ME and Distant Horizons, Unium 2.1 leaves out everything but four repairs, since
 * Distant Horizons' own land making competed for C2ME's workers on the pack its author measured. With that land making
 * off, this keeps Unium's shortcuts that give the same answers with less work, and nothing else of it.
 *
 * <p>Two steps, both while Mixin chooses what to apply:
 * <ol>
 * <li>{@link #begin} cuts Unium's list of mixins down to {@link #SHORTCUTS} and its own {@link #REPAIRS}, then answers
 *     the question Unium keeps in {@code Companion.dhFixes} ("only the repairs?") with no;</li>
 * <li>{@link #end}, once every mod's mixins are chosen and before any mod is built, empties that answer, so Unium finds
 *     its own again. The rest of it goes on as it does beside Distant Horizons: no previews of far land (Distant
 *     Horizons would store them as land), no flight zones, no client part.</li>
 * </ol>
 *
 * <p>No class of Unium's is changed or copied. Its plugin class asks the same class at the same moment, so loading it
 * here is no earlier than Unium does itself.
 */
public final class KeptShortcuts {

    public static final String CONFIG = "unium.mixins.json";
    static final String COMPANION = "space.yuna.boost.Companion";
    static final String CHOICE = "dhFixes";

    /** Unium's own four, which it applies beside Distant Horizons anyway. */
    static final Set<String> REPAIRS = Set.of(
            "ZetaEventBusMixin", "BalmConfigMixin", "IntegratedApiPieceCountsMixin", "MoogsPieceCountsMixin");

    /**
     * Those of its companion list that shorten a lookup or a scan and give the same answer. Left out: everything of its
     * previews, flight, resending of chunks and other mods' maps.
     */
    static final Set<String> SHORTCUTS = Set.of(
            "BiomeManagerAccessor", "BiomeManagerFastMixin", "ClimateRTreeFlatMixin", "ClimateSamplerMemoMixin",
            "SurfaceSystemBiomeMixin", "SurfaceBiomeConditionMixin",
            "TagKeyMixin", "HolderReferenceTagMixin",
            "BeardifierAccessor", "BeardifierZeroMixin",
            "GameRulesMixin", "GameRulesKeyMixin", "FlowingFluidOcclusionMixin",
            "BiomeSourceMixin", "ConcentricRingsPlacementMixin", "ChunkGeneratorStructureStateAccessor",
            "VanillaRegistriesMixin", "CountOnEveryLayerPlacementMixin", "OreFeatureFastMixin",
            "PalettedContainerPackMixin", "EndDragonFightMixin", "ServerChunkCacheInvoker");

    private static boolean begun;

    private KeptShortcuts() {
    }

    /** The list first: should it fail, Unium's own answer must stand, or its previews would come along. */
    public static void begin(Logger log) {
        try {
            final Set<String> keep = new TreeSet<>(SHORTCUTS);
            keep.addAll(REPAIRS);
            final Set<String> missing = MixinRemoval.keepOnly(CONFIG, keep);
            if (!missing.isEmpty()) {
                log.warn("Fix unium_beside_dh: {} no longer lists {}; the fix may be out of date", CONFIG, missing);
            }
            answer(Boolean.FALSE);
            begun = true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            log.error("Fix unium_beside_dh: could not keep Unium's shortcuts; it goes on with its repairs only", e);
        }
    }

    public static void end(Logger log) {
        if (!begun) {
            return;
        }
        begun = false;
        try {
            answer(null);
            final Set<String> chosen = new TreeSet<>(MixinRemoval.chosen(CONFIG));
            final Set<String> refused = new TreeSet<>(SHORTCUTS);
            refused.removeAll(chosen);
            chosen.retainAll(SHORTCUTS);
            if (chosen.isEmpty()) {
                log.error("Fix unium_beside_dh: Unium applies none of its shortcuts; the fix is out of date");
            } else {
                log.info("Fix unium_beside_dh: Unium keeps {} of {} shortcuts beside Distant Horizons{}", chosen.size(),
                        SHORTCUTS.size(), refused.isEmpty() ? "" : "; it left out " + refused);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            log.error("Fix unium_beside_dh: could not give Unium its own answer back; its previews may show", e);
        }
    }

    private static void answer(Boolean onlyRepairs) throws ReflectiveOperationException {
        final Field choice = Class.forName(COMPANION, true, KeptShortcuts.class.getClassLoader()).getDeclaredField(CHOICE);
        choice.setAccessible(true);
        choice.set(null, onlyRepairs);
    }
}
