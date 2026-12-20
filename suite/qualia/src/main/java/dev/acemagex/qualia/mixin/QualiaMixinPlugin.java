package dev.acemagex.qualia.mixin;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLPaths;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * The plugin of {@code qualia.mixins.json}: the hard switch. Mixin creates a config's plugin on both sides
 * ({@code MixinConfig.onSelect}), so it lives in common code and names no client class; on a dedicated server the config
 * has no mixin for it to decide about. Internal.
 */
public final class QualiaMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOG = LogUtils.getLogger();
    private static volatile boolean enabled = true;
    private static volatile String why = "not read yet";

    /** Whether the mixins were let apply at this start, for {@code /qualia look status}. */
    public static boolean enabled() {
        return enabled;
    }

    /** Why, as the switch's read put it. */
    public static String why() {
        return why;
    }

    @Override
    public void onLoad(final String mixinPackage) {
        MixinSwitch.Decision d;
        try {
            d = MixinSwitch.read(FMLPaths.CONFIGDIR.get());
        } catch (final RuntimeException e) {
            d = new MixinSwitch.Decision(true, "the config folder is not known yet (" + e + "), so the mixins stay on");
        }
        enabled = d.enabled();
        why = d.why();
        LOG.info("Qualia: mixins {} ({})", d.enabled() ? "on" : "off", d.why());
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(final String targetClassName, final String mixinClassName) {
        return enabled;
    }

    @Override
    public void acceptTargets(final Set<String> myTargets, final Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(final String targetClassName, final ClassNode targetClass, final String mixinClassName, final IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(final String targetClassName, final ClassNode targetClass, final String mixinClassName, final IMixinInfo mixinInfo) {
        APPLIED.add(mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1));
    }

    /** The simple names of the mixins applied this start (an injector that found no target still counts as applied). */
    public static Set<String> applied() {
        return Set.copyOf(APPLIED);
    }

    private static final Set<String> APPLIED = java.util.concurrent.ConcurrentHashMap.newKeySet();
}
