package dev.acemagex.wicket.door;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import net.neoforged.fml.loading.FMLPaths;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * The door's hooks into the game. With the castle's switch off none is put in, so the game's code is what it was; a switch
 * turned on later counts from the next start. A hook that finds no place, since another mod or version changed it, closes the
 * door for this run: a guard with a hole is worse for a world than no door. Asked on a server too, so it names no client class.
 */
public final class Hooks implements IMixinConfigPlugin {

    private static final Logger LOG = LogUtils.getLogger();
    /** Every method that a hook puts in starts so. */
    private static final String OURS = "wicket$";
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();
    private static volatile boolean on;
    /** -Dwicket.sky=true: a world made of a castle has the castle's sky with the switch off too, for whoever looks at a castle without the lobby. */
    private static final boolean SKY = Boolean.getBoolean("wicket.sky");
    private static final Set<String> SKIES = Set.of("SkyMixin", "NightMixin", "NameMixin");

    /** Whether two sessions may be open: all hooks looked at so far hold. */
    public static boolean hold() {
        return on && MISSING.isEmpty();
    }

    /** Whether the castle's own sky was put in. Without it its haze and its light would stand under another one. */
    public static boolean paints() {
        return on || SKY;
    }

    public static Set<String> missing() {
        return Set.copyOf(MISSING);
    }

    /** The switch, read as text: Mixin asks before NeoForge has read any settings. No file, or one that can't be read, is off. */
    static boolean on(final Path configFolder) {
        final Path file = configFolder.resolve("wicket-client.toml");
        if (!Files.isRegularFile(file)) return false;
        try {
            return on(Files.readAllLines(file, StandardCharsets.UTF_8));
        } catch (final IOException e) {
            return false;
        }
    }

    static boolean on(final List<String> lines) {
        for (final String raw : lines) {
            final String line = raw.replaceFirst("#.*", "").strip();
            if (line.startsWith("[")) return false;
            if (line.matches("castle\\s*=\\s*(true|false)")) return line.endsWith("true");
        }
        return false;
    }

    /** What a mixin adds that the class itself must call. An invoker or accessor is only ever called from outside, and throws by itself where it found nothing. */
    static List<String> hooks(final ClassNode mixin) {
        return mixin.methods.stream().filter(m -> m.name.startsWith(OURS) && !opens(m)).map(m -> m.name).toList();
    }

    private static boolean opens(final MethodNode m) {
        return m.visibleAnnotations != null && m.visibleAnnotations.stream().anyMatch(a -> a.desc.startsWith("Lorg/spongepowered/asm/mixin/gen/"));
    }

    /** The hooks of one kind that were put into the class and that nothing in it calls. Their names change on the way in and keep the old one at the end. */
    static Set<String> uncalled(final ClassNode target, final List<String> hooks) {
        final Set<String> out = new TreeSet<>(hooks);
        for (final MethodNode m : target.methods) {
            for (final AbstractInsnNode i : m.instructions) {
                if (i instanceof MethodInsnNode call && call.owner.equals(target.name)) out.removeIf(h -> call.name.endsWith(h));
            }
        }
        return out;
    }

    @Override
    public void onLoad(final String mixinPackage) {
        try {
            on = on(FMLPaths.CONFIGDIR.get());
        } catch (final RuntimeException e) {
            LOG.warn("Wicket: the switch could not be read so early, so there is no door", e);
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(final String targetClassName, final String mixinClassName) {
        return on || SKY && SKIES.contains(mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1));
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
        for (final String h : uncalled(targetClass, hooks(mixinInfo.getClassNode(0)))) {
            MISSING.add(targetClassName + " " + h);
            LOG.warn("Wicket: a hook found no place in {}, so there is no door in this run: {}", targetClassName, h);
        }
    }
}
