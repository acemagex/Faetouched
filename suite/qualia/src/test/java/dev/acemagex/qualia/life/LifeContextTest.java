package dev.acemagex.qualia.life;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.RuleContext;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import sun.misc.Unsafe;

/**
 * Pure tests of {@link Life}'s context-copying helpers without a running game (B-114, H6): the caller's
 * {@link RuleContext} is copied via {@link RuleContext#toBuilder()} and never changed, its random source is shared
 * (so two fresh contexts from the same seed repeat while reusing one advances the stream), and a context of another
 * level is refused. Entities and full {@code breed}/{@code spawned} calls need a bootstrapped game and are covered by
 * the test world's H8 row {@code context untouched}.
 */
class LifeContextTest {

    private static final Class<?> TEST_LEVEL = defineTestLevel();
    private static final Level LEVEL_A = newLevel();
    private static final Level LEVEL_B = newLevel();

    private static Class<?> defineTestLevel() {
        try {
            final ClassWriter cw = new ClassWriter(0);
            cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER,
                    "dev/acemagex/qualia/life/TestLevel", null, "net/minecraft/world/level/Level", null);
            cw.visitEnd();
            return MethodHandles.lookup().defineClass(cw.toByteArray());
        } catch (final IllegalAccessException e) {
            throw new AssertionError(e);
        }
    }

    private static Level newLevel() {
        try {
            final Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (Level) ((Unsafe) f.get(null)).allocateInstance(TEST_LEVEL);
        } catch (final ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /**
     * Proves {@link Life#copyBase} copies the caller's {@link RuleContext} without changing it: mutations to the
     * returned builder (position, subjects added or removed, score) appear only on the built copy while the caller's
     * context keeps no position, entity, actor or added subjects, preserves caller-supplied extra subjects onto the
     * copy, and shares the base random source (B-114, H6).
     */
    @Test
    void copyBaseLeavesTheCallersContextUntouchedAndKeepsItsFields() {
        final RuleContext bare = RuleContext.of(LEVEL_A).seed(42L).build();
        final RuleContext.Builder copy = Life.copyBase(LEVEL_A, bare);
        copy.position(new BlockPos(10, 64, -3)).blockSubject("added", new BlockPos(1, 2, 3)).score(0.75);
        final RuleContext derived = copy.build();

        assertTrue(bare.position().isEmpty(), "caller's context still has no position");
        assertTrue(bare.entity().isEmpty(), "caller's context still has no entity");
        assertTrue(bare.actor().isEmpty(), "caller's context still has no actor");
        assertTrue(bare.subjectNames().isEmpty(), "caller's context still has no subjects");
        assertTrue(bare.score().isEmpty(), "caller's context still has no score");

        assertSame(LEVEL_A, derived.level());
        assertEquals(Optional.of(new BlockPos(10, 64, -3)), derived.position());
        assertEquals(Set.of("added"), derived.subjectNames());
        assertEquals(0.75, derived.score().orElseThrow());
        assertSame(bare.random(), derived.random(), "toBuilder shares the base context's random source");

        final RuleContext withExtra = RuleContext.of(LEVEL_A)
                .blockSubject("caller_extra", BlockPos.ZERO)
                .blockSubject(LifeReader.PLAYER, new BlockPos(5, 5, 5))
                .build();
        final RuleContext derived2 = Life.copyBase(LEVEL_A, withExtra)
                .noSubject(LifeReader.PLAYER)
                .blockSubject(LifeReader.ENTITY, new BlockPos(9, 9, 9))
                .build();
        assertEquals(Set.of("caller_extra", LifeReader.PLAYER), withExtra.subjectNames(),
                "removing or adding subjects on the copy leaves the caller's context untouched");
        assertEquals(Set.of("caller_extra", LifeReader.ENTITY), derived2.subjectNames(),
                "extra subjects from the caller survive onto the copy");
    }

    /**
     * Proves two fresh {@link RuleContext}s built from the same seed yield identical random draws through
     * {@link Life#copyBase}, while copying the same context a second time shares its random source and continues the
     * stream (B-114, H6).
     */
    @Test
    void twoFreshContextsFromTheSameSeedRepeatWhileReusingOneAdvancesTheStream() {
        final RuleContext fresh1 = RuleContext.of(LEVEL_A).seed(12345L).build();
        final RuleContext fresh2 = RuleContext.of(LEVEL_A).seed(12345L).build();
        assertNotSame(fresh1.random(), fresh2.random());

        final RuleContext copy1 = Life.copyBase(LEVEL_A, fresh1).build();
        final RuleContext copy2 = Life.copyBase(LEVEL_A, fresh2).build();
        final List<Double> draws1 = new ArrayList<>();
        final List<Double> draws2 = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            draws1.add(copy1.random().nextDouble());
            draws2.add(copy2.random().nextDouble());
        }
        assertEquals(draws1, draws2, "two fresh contexts from the same seed give the same draws");

        final RuleContext copy1Again = Life.copyBase(LEVEL_A, fresh1).build();
        assertSame(fresh1.random(), copy1Again.random());
        final List<Double> continued = new ArrayList<>();
        for (int i = 0; i < 8; i++) continued.add(copy1Again.random().nextDouble());
        assertNotEquals(draws1, continued, "reusing one context continues its shared random stream");
    }

    /**
     * Proves a null base context starts a fresh {@link RuleContext.Builder} for the given level (B-114, H6).
     */
    @Test
    void nullBaseStartsAFreshContextForTheLevel() {
        final RuleContext built = Life.copyBase(LEVEL_A, null).position(BlockPos.ZERO).build();
        assertSame(LEVEL_A, built.level());
        assertEquals(Optional.of(BlockPos.ZERO), built.position());
        assertTrue(built.subjectNames().isEmpty());
    }

    /**
     * Proves {@link Life#copyBase} and {@link Life#requireLevel} refuse a base context whose level is not the level
     * given with an {@link IllegalArgumentException}, and refuse a null level (B-114, H6).
     */
    @Test
    void aBaseContextOfAnotherLevelIsRefused() {
        final RuleContext other = RuleContext.of(LEVEL_B).seed(7L).build();
        assertThrows(IllegalArgumentException.class, () -> Life.copyBase(LEVEL_A, other));
        assertThrows(IllegalArgumentException.class, () -> Life.requireLevel(LEVEL_A, other));
        assertThrows(NullPointerException.class, () -> Life.copyBase(null, null));
        assertThrows(NullPointerException.class, () -> Life.requireLevel(null, null));
    }
}
