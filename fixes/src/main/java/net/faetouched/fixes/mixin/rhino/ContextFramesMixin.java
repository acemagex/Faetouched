package net.faetouched.fixes.mixin.rhino;

import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.ObjArray;
import net.faetouched.fixes.fix.rhino.FrameStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** Fix {@code rhino_closed_worlds}: the two notes of a context that {@link GeneratorFrameMixin} puts back. */
@Mixin(value = Context.class, remap = false)
public abstract class ContextFramesMixin implements FrameStack {

    @Shadow
    Object lastInterpreterFrame;

    @Shadow
    ObjArray previousInterpreterInvocations;

    @Unique
    @Override
    public Object faetouched_fixes$frame() {
        return lastInterpreterFrame;
    }

    @Unique
    @Override
    public int faetouched_fixes$depth() {
        return previousInterpreterInvocations == null ? 0 : previousInterpreterInvocations.size();
    }

    @Unique
    @Override
    public void faetouched_fixes$backTo(Object frame, int depth) {
        lastInterpreterFrame = frame;
        if (previousInterpreterInvocations != null && previousInterpreterInvocations.size() > depth) {
            previousInterpreterInvocations.setSize(depth);
        }
    }
}
