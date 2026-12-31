package net.faetouched.fixes.mixin.rhino;

import java.util.function.Supplier;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.ContextFactory;
import net.faetouched.fixes.fix.rhino.OwnedPerThread;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code rhino_closed_worlds}, the contexts. KubeJS makes a factory for each loading of the scripts, so one for each world,
 * and means it to go with them. See {@link OwnedPerThread} for why it stayed.
 */
@Mixin(value = ContextFactory.class, remap = false)
public abstract class ContextFactoryMixin {

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
            target = "Ljava/lang/ThreadLocal;withInitial(Ljava/util/function/Supplier;)Ljava/lang/ThreadLocal;"))
    private ThreadLocal<Context> faetouched_fixes$ownContexts(Supplier<Context> make, Operation<ThreadLocal<Context>> original) {
        return new OwnedPerThread<>(make);
    }
}
