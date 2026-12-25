package net.faetouched.fixes.mixin.registrate;

import com.google.common.collect.Table;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tterrag.registrate.AbstractRegistrate;
import net.faetouched.fixes.fix.registrate.RegistrateWrites;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code create_item_rescue}: notes every entry a registrate is asked to take (see {@link RegistrateWrites}). */
@Mixin(value = AbstractRegistrate.class, remap = false)
public abstract class WritesMixin {

    @Shadow
    @Final
    private String modid;

    @WrapOperation(method = "accept", at = @At(value = "INVOKE",
            target = "Lcom/google/common/collect/Table;put(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object faetouched_fixes$note(Table<?, ?, ?> table, Object type, Object name, Object registration,
            Operation<Object> original) {
        RegistrateWrites.note(this.modid, (ResourceKey<?>) type, (String) name, registration);
        return original.call(table, type, name, registration);
    }
}
