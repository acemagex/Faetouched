package net.faetouched.fixes.fix.signature;

import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.ext.Extensions;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.IExtensionRegistry;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;

/**
 * A Mixin extension (B-233): Mixin calls {@link #preApply} before it applies a class's mixins and {@link #postApply}
 * after, and only after, it has written the class's merged generic signature ({@code TargetClassContext.applyMixins}:
 * apply, applySignature, then the extensions' postApply), which a config plugin's own postApply runs too early to see.
 * Here the signature from before is compared with Mixin's, and {@link SignatureRepair} puts back lost formals.
 *
 * <p>Registered from the fix mod's mixin plugin while Mixin selects configs, which it does before it chooses its active
 * extensions, so it is active before any game class is transformed (MixinExtras registers its own the same way).
 * Every class Mixin transforms passes through it; anything it cannot read it leaves as Mixin wrote it.
 */
public final class SignatureRepairExtension implements IExtension {

    /** Stands for "no signature", compared by identity, so no real signature can equal it. */
    @SuppressWarnings("StringOperationCanBeSimplified")
    private static final String NO_SIGNATURE = new String("none");

    private final Logger log;
    private final boolean verify;
    /**
     * The class being transformed and its signature from before. Mixin transforms one class at a time
     * ({@code MixinProcessor.applyMixins} is synchronized), so one slot is enough; a class whose mixins threw never
     * reaches {@link #postApply}, and the next {@link #preApply} replaces it, so nothing builds up.
     */
    private ITargetClassContext pendingContext;
    private String pendingSignature;

    private SignatureRepairExtension(Logger log, boolean verify) {
        this.log = log;
        this.verify = verify;
    }

    /**
     * Adds the extension to the running Mixin transformer.
     *
     * @param verify only log what would be mended, change nothing (the fix's verify mode)
     * @return whether it was added
     */
    public static boolean register(Logger log, boolean verify) {
        try {
            final Object transformer = MixinEnvironment.getCurrentEnvironment().getActiveTransformer();
            if (!(transformer instanceof IMixinTransformer mixinTransformer)) {
                log.warn("Fix mixin_signature_repair: no active Mixin transformer ({}); nothing mended", transformer);
                return false;
            }
            final IExtensionRegistry registry = mixinTransformer.getExtensions();
            if (!(registry instanceof Extensions extensions)) {
                log.warn("Fix mixin_signature_repair: Mixin's extension registry is a {}; nothing mended", registry);
                return false;
            }
            extensions.add(new SignatureRepairExtension(log, verify));
            log.info("Fix mixin_signature_repair: watching every class Mixin transforms{}",
                    verify ? " (verify mode: logging only, changing nothing)" : "");
            return true;
        } catch (Throwable t) {
            log.warn("Fix mixin_signature_repair: could not register with Mixin; nothing mended", t);
            return false;
        }
    }

    @Override
    public boolean checkActive(MixinEnvironment environment) {
        return true;
    }

    @Override
    public synchronized void preApply(ITargetClassContext context) {
        pendingContext = null;
        pendingSignature = null;
        try {
            final String sig = context.getClassNode().signature;
            pendingSignature = sig == null ? NO_SIGNATURE : sig;
            pendingContext = context;
        } catch (Throwable t) {
            log.warn("Fix mixin_signature_repair: could not read a class before Mixin", t);
        }
    }

    @Override
    public synchronized void postApply(ITargetClassContext context) {
        final String was = pendingContext == context ? pendingSignature : null;
        pendingContext = null;
        pendingSignature = null;
        try {
            if (was == null) {
                return;
            }
            final ClassNode node = context.getClassNode();
            final SignatureRepair.Result r = SignatureRepair.repair(was == NO_SIGNATURE ? null : was, node.signature);
            switch (r.status()) {
                case UNCHANGED -> {
                }
                case MENDED -> {
                    if (verify) {
                        log.info("Fix mixin_signature_repair verify: would mend {} ({}): {} -> {}",
                                node.name, r.note(), node.signature, r.signature());
                    } else {
                        log.info("Fix mixin_signature_repair mended {} ({}): {} -> {}",
                                node.name, r.note(), node.signature, r.signature());
                        node.signature = r.signature();
                    }
                }
                case UNMENDED -> log.warn("Fix mixin_signature_repair: {}'s signature after Mixin is broken and not mended: {} "
                        + "(before: {}, after: {})", node.name, r.note(), was == NO_SIGNATURE ? "none" : was, node.signature);
            }
        } catch (Throwable t) {
            log.warn("Fix mixin_signature_repair: could not check a class after Mixin; left as Mixin wrote it", t);
        }
    }

    @Override
    public void export(MixinEnvironment env, String name, boolean force, ClassNode classNode) {
    }
}
