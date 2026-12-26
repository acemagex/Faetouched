package net.faetouched.fixes.core;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import net.faetouched.fixes.fix.chunksfadein.ModSwitch;
import net.faetouched.fixes.fix.distanthorizons.LandMaking;
import net.faetouched.fixes.fix.signature.SignatureRepairExtension;
import net.faetouched.fixes.fix.unium.KeptShortcuts;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModInfo;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * The mixin config's plugin: it lists the mixins of the fixes that apply (side, target mods at a
 * tested version, toggle on) and nothing else, so a fix whose target is missing or updated never
 * reaches Mixin. The config is {@code required} with {@code defaultRequire 1}: a fix that applies
 * but no longer matches its target stops the game with a mixin error naming it, rather than
 * running half-applied.
 */
public final class FixesMixinPlugin implements IMixinConfigPlugin {

    public static final Logger LOG = LoggerFactory.getLogger("faetouched_fixes");

    private static volatile List<FixGate.Decision> decisions;

    /** The decisions for this launch, made once (by the plugin, before any mod is constructed). */
    public static List<FixGate.Decision> decisions() {
        List<FixGate.Decision> d = decisions;
        if (d == null) {
            synchronized (FixesMixinPlugin.class) {
                d = decisions;
                if (d == null) {
                    d = decide();
                    decisions = d;
                }
            }
        }
        return d;
    }

    private static List<FixGate.Decision> decide() {
        final FixesConfig config = FixesConfig.load(FMLPaths.CONFIGDIR.get(), Fixes.ALL)
                .withSystemProperties(System::getProperty, Fixes.ALL);
        for (String warning : config.warnings()) {
            LOG.warn(warning);
        }
        final boolean isClient = FMLLoader.getDist().isClient();
        final List<FixGate.Decision> out = FixGate.decideAll(Fixes.ALL, isClient, FixesMixinPlugin::modVersion, config);
        for (FixGate.Decision d : out) {
            if (d.active()) {
                LOG.info("Fix {} armed: {}", d.fix().id(), d.fix().description());
            } else {
                LOG.info("Fix {} skipped ({})", d.fix().id(), d.reason());
            }
        }
        return out;
    }

    private static Optional<String> modVersion(String modId) {
        final LoadingModList list = LoadingModList.get();
        if (list == null) {
            return Optional.empty();
        }
        for (ModInfo mod : list.getMods()) {
            if (mod.getModId().equals(modId)) {
                return Optional.of(mod.getVersion().toString());
            }
        }
        return Optional.empty();
    }

    private static boolean extensionRegistered;

    @Override
    public void onLoad(String mixinPackage) {
        if (extensionRegistered) {
            return;
        }
        extensionRegistered = true;
        for (FixGate.Decision d : decisions()) {
            if (d.active() && d.fix() == Fixes.MIXIN_SIGNATURE_REPAIR) {
                // Mixin selects configs (this call) before it picks its active extensions, so this one is live
                // before any game class is transformed.
                SignatureRepairExtension.register(LOG, FixSwitches.verify(d.fix().id()));
            }
            if (d.active() && d.fix() == Fixes.IMMERSIVE_PORTALS_SODIUM) {
                removeReplaced(d.fix(), Fixes.IMMERSIVE_PORTALS_CONFIG, Fixes.IMMERSIVE_PORTALS_REPLACED);
            }
            if (d.active() && d.fix() == Fixes.IMMERSIVE_PORTALS_CROSSING_EVENTS) {
                removeReplaced(d.fix(), Fixes.IMMERSIVE_PORTALS_CORE_CONFIG, Fixes.IMMERSIVE_PORTALS_PEARL);
            }
            if (d.active() && d.fix() == Fixes.CHUNKSFADEIN_FAR_LAND_SHADERS && ModSwitch.isOff(FMLPaths.CONFIGDIR.get())) {
                removeReplaced(d.fix(), Fixes.CHUNKSFADEIN_CONFIG, Fixes.CHUNKSFADEIN_FAR_LAND);
            }
            if (d.active() && d.fix() == Fixes.UNIUM_BESIDE_DH) {
                if (LandMaking.isOff(FMLPaths.CONFIGDIR.get())) {
                    KeptShortcuts.begin(LOG);
                } else {
                    LOG.info("Fix {}: Distant Horizons makes land of its own, so Unium steps back as it does by itself", d.fix().id());
                }
            }
        }
    }

    /** A failure is only logged: the other mod's own mixin then stops the game and names itself. */
    private static void removeReplaced(Fix fix, String config, Set<String> mixins) {
        try {
            final Set<String> missing = MixinRemoval.remove(config, mixins);
            if (missing.isEmpty()) {
                LOG.info("Fix {} replaces {} of {}", fix.id(), new TreeSet<>(mixins), config);
            } else {
                LOG.warn("Fix {}: {} no longer lists {}; the fix may be out of date", fix.id(), config, missing);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOG.error("Fix {}: could not take {} out of {}", fix.id(), mixins, config, e);
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return true; // getMixins() lists only the active fixes' mixins.
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
        KeptShortcuts.end(LOG); // Mixin asks this once every config's mixins are chosen
    }

    @Override
    public List<String> getMixins() {
        return FixGate.activeMixins(decisions(), FixSwitches::verify);
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        LOG.info("Applied {} to {}", mixinClassName, targetClassName);
    }
}
