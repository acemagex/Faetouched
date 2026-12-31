package net.faetouched.fixes.mixin.rhino;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Interpreter;
import dev.latvian.mods.rhino.Scriptable;
import net.faetouched.fixes.fix.rhino.FrameStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fix {@code rhino_closed_worlds}, the frames. Every way out of the interpreter's loop puts the context's notes back, except a
 * {@code yield}: the generator's frame stays noted as the running call, and each further call stacks one more on it. Such a
 * frame holds the event it ran for, and an event holds its server.
 *
 * <p>Mended around the only caller that can meet a {@code yield}, not in the loop itself: that method is so long that a few
 * more bytes could keep Java from compiling it.
 */
@Mixin(value = Interpreter.class, remap = false)
public abstract class GeneratorFrameMixin {

    @WrapMethod(method = "resumeGenerator")
    private static Object faetouched_fixes$leaveNoFrame(Context cx, Scriptable scope, int operation, Object savedState,
                                                        Object value, Operation<Object> original) {
        FrameStack frames = (FrameStack) cx;
        Object frame = frames.faetouched_fixes$frame();
        int depth = frames.faetouched_fixes$depth();
        try {
            return original.call(cx, scope, operation, savedState, value);
        } finally {
            frames.faetouched_fixes$backTo(frame, depth);
        }
    }
}
