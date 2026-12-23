package net.faetouched.fixes.mixin.immersiveportals;

import java.lang.ref.WeakReference;
import net.faetouched.fixes.fix.immersiveportals.VisualizedDuck;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** One field: the Flywheel manager a block entity was last handed to, so it is handed over once, not every frame. */
@Mixin(BlockEntity.class)
public abstract class BlockEntityVisualizedMixin implements VisualizedDuck {

    @Unique
    private WeakReference<Object> faetouched_fixes$visualManager;

    @Override
    public boolean faetouched_fixes$visualizedBy(Object manager) {
        if (faetouched_fixes$visualManager != null && faetouched_fixes$visualManager.refersTo(manager)) {
            return false;
        }
        faetouched_fixes$visualManager = new WeakReference<>(manager);
        return true;
    }
}
