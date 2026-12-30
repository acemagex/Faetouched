package net.faetouched.fixes.core;

import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.selectors.ElementNode;
import org.spongepowered.asm.mixin.injection.selectors.ISelectorContext;
import org.spongepowered.asm.mixin.injection.selectors.ITargetSelector;
import org.spongepowered.asm.mixin.injection.selectors.ITargetSelectorDynamic;
import org.spongepowered.asm.mixin.injection.selectors.ITargetSelectorDynamic.SelectorId;
import org.spongepowered.asm.mixin.injection.selectors.InvalidSelectorException;
import org.spongepowered.asm.mixin.injection.selectors.MatchResult;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;
import org.spongepowered.asm.util.Annotations;

/**
 * Names a method that another mod's mixin has put into a game class:
 * {@code method = "@Faetouched:Merged(the.mods.mixin.ClassName itsMethod)"}. Mixin gives an injected method a name that it
 * makes up at every start ({@code handler$zjd000$mod$itsMethod}), and a pattern in {@code method} never finds it: whatever
 * may match several methods passes over merged ones ({@code TargetSelectors.findRootTargets}). This one promises to match a
 * single method, and knows it by the mark that Mixin leaves on it.
 *
 * <p>The mixin that uses it needs a higher priority than the other mod's. It finds nothing, and so stops the game with an
 * error that names it, once the other mod renames either of the two.
 */
@SelectorId(namespace = "Faetouched", value = "Merged")
public final class MergedMethod implements ITargetSelectorDynamic {

    private final String mixin;
    private final String method;

    private MergedMethod(String mixin, String method) {
        this.mixin = mixin;
        this.method = method;
    }

    /** Called by Mixin, by this name, with what stands between the brackets. */
    public static MergedMethod parse(String input, ISelectorContext context) {
        final String[] parts = input.trim().split("\\s+");
        if (parts.length != 2) {
            throw new InvalidSelectorException("@Faetouched:Merged wants a mixin's class and its method, not: " + input);
        }
        return new MergedMethod(parts[0], parts[1]);
    }

    @Override
    public <TNode> MatchResult match(ElementNode<TNode> node) {
        final MethodNode found = node == null ? null : node.getMethod();
        return found != null && is(found) ? MatchResult.EXACT_MATCH : MatchResult.NONE;
    }

    boolean is(MethodNode found) {
        final AnnotationNode merged = Annotations.getVisible(found, MixinMerged.class);
        return merged != null && mixin.equals(Annotations.getValue(merged, "mixin"))
                && (found.name.equals(method) || found.name.endsWith("$" + method));
    }

    @Override
    public ITargetSelector next() {
        return null;
    }

    @Override
    public ITargetSelector configure(Configure request, String... args) {
        request.checkArgs(args);
        return this;
    }

    @Override
    public ITargetSelector validate() {
        return this;
    }

    @Override
    public ITargetSelector attach(ISelectorContext context) {
        return this;
    }

    @Override
    public int getMinMatchCount() {
        return 0;
    }

    /** What lets Mixin look at merged methods at all. */
    @Override
    public int getMaxMatchCount() {
        return 1;
    }

    @Override
    public String toString() {
        return "@Faetouched:Merged(" + mixin + " " + method + ")";
    }
}
