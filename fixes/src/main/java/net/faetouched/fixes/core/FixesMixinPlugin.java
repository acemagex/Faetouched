package net.faetouched.fixes.core;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.faetouched.fixes.fix.signature.SignatureRepairExtension;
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
