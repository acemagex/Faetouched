package dev.acemagex.heddle;

import dev.acemagex.heddle.api.RuleContext;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import net.minecraft.world.level.Level;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import sun.misc.Unsafe;

/**
 * Contexts for tests that run without a game, made through {@link RuleContext#of} as in the game, so the api's
 * promise that the level is never null holds in the tests too.
 *
 * <p>A real level cannot be made without a running game, and the game's own level classes reach the registries as
 * they load. So {@link #level()} is an instance of an empty subclass of {@link Level}, generated here and allocated
 * without running any constructor: every field is empty, so {@code isClientSide()} is false, and anything else that
 * reads the level fails (an abstract method throws {@code AbstractMethodError}). Only rules that never read the level
 * may be tested with these.
 */
public final class TestContexts {

    private static final Level LEVEL = allocate();

    private TestContexts() {
    }

    private static Level allocate() {
        try {
            final ClassWriter cw = new ClassWriter(0);
            cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, "dev/acemagex/heddle/TestLevel", null, "net/minecraft/world/level/Level", null);
            cw.visitEnd();
            final Class<?> c = MethodHandles.lookup().defineClass(cw.toByteArray());
            final Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (Level) ((Unsafe) f.get(null)).allocateInstance(c);
        } catch (final ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    public static Level level() {
        return LEVEL;
    }

    public static RuleContext.Builder builder() {
        return RuleContext.of(LEVEL);
    }

    public static RuleContext empty() {
        return builder().build();
    }

    public static RuleContext withScore(final double score) {
        return builder().score(score).build();
    }
}
