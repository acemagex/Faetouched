package net.faetouched.fixes.fix.structurify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.FutureTask;

import com.faboslav.structurify.common.world.level.chunk.ChunkGeneratorHeightCache;
import net.faetouched.fixes.mixin.structurify.HeightCacheMixin;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@link WeakHeightCache} beside Structurify's own cache, from its jar. No game runs here: a chunk is stood in for by a
 * height accessor of its own, which is all the cache knows of one.
 */
class WeakHeightCacheTest {

    /** Big enough that a hundred of them kept alive can't be overlooked. */
    private static final class Chunk implements LevelHeightAccessor {

        @SuppressWarnings("unused")
        private final byte[] blocks = new byte[100_000];

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinBuildHeight() {
            return -64;
        }
    }

    private static final Heightmap.Types SURFACE = Heightmap.Types.WORLD_SURFACE_WG;
    private static final Heightmap.Types FLOOR = Heightmap.Types.OCEAN_FLOOR_WG;

    // ---- The same answers ----

    @Test
    void everyAnswerIsTheOneStructurifysOwnCacheGives() throws Exception {
        // Past the size, so that what is forgotten and when is compared too. Now and then chunks are finished and new ones
        // take their places: Structurify's cache still holds the old ones, ours holds entries that match nothing.
        onItsOwnThread(() -> {
            final Random random = new Random(98);
            final List<Chunk> chunks = new ArrayList<>();
            for (int i = 0; i < 60; i++) {
                chunks.add(new Chunk());
            }
            final WeakHeightCache ours = new WeakHeightCache(WeakHeightCache.MAX_ENTRIES);
            int found = 0;
            int notFound = 0;
            for (int n = 0; n < 400_000; n++) {
                if (n % 20_000 == 19_999) {
                    for (int i = 0; i < 10; i++) {
                        chunks.set(random.nextInt(60), new Chunk());
                    }
                    System.gc();
                }
                // Mostly the chunks of the moment, sometimes any: as neighbours' structures ask again later.
                final int at = random.nextInt(10) == 0 ? random.nextInt(60) : (n / 8_000 + random.nextInt(3)) % 60;
                final Chunk chunk = chunks.get(at);
                final int x = random.nextInt(32);
                final int z = random.nextInt(32);
                final Heightmap.Types type = random.nextBoolean() ? SURFACE : FLOOR;
                final Integer theirs = ChunkGeneratorHeightCache.getFirstFreeHeight(null, x, z, type, chunk, null);
                assertEquals(theirs, ours.get(null, x, z, type, chunk, null), "question " + n);
                if (theirs == null || random.nextInt(50) == 0) { // now and then an answer is stored again
                    final int height = random.nextInt(300);
                    ChunkGeneratorHeightCache.putFirstFreeHeight(null, x, z, type, chunk, null, height);
                    ours.put(null, x, z, type, chunk, null, height);
                }
                if (theirs == null) {
                    notFound++;
                } else {
                    found++;
                }
            }
            assertTrue(found > 50_000, "answers found: " + found);
            assertTrue(notFound > WeakHeightCache.MAX_ENTRIES * 2, "entries pushed out: " + notFound);
            assertEquals(WeakHeightCache.MAX_ENTRIES, ours.size());
            return null;
        });
    }

    @Test
    void anEntryAnswersOnlyForTheVeryObjectsItWasStoredWith() {
        final WeakHeightCache cache = new WeakHeightCache(100);
        final Object generator = new Object();
        final Object state = new Object();
        final Chunk chunk = new Chunk();
        cache.put(generator, 3, 5, SURFACE, chunk, state, 71);
        assertEquals(71, cache.get(generator, 3, 5, SURFACE, chunk, state));
        assertNull(cache.get(new Object(), 3, 5, SURFACE, chunk, state));
        assertNull(cache.get(generator, 4, 5, SURFACE, chunk, state));
        assertNull(cache.get(generator, 3, 4, SURFACE, chunk, state));
        assertNull(cache.get(generator, 3, 5, FLOOR, chunk, state));
        assertNull(cache.get(generator, 3, 5, SURFACE, new Chunk(), state));
        assertNull(cache.get(generator, 3, 5, SURFACE, chunk, new Object()));
        assertNull(cache.get(null, 3, 5, SURFACE, null, null), "nothing is not a chunk that is gone");
    }

    @Test
    void twoObjectsWithTheSameHashAreToldApart() {
        // Identity hashes repeat now and then; about 60,000 objects are enough to meet two alike.
        final Map<Integer, Object> seen = new HashMap<>();
        Object one = null;
        Object other = null;
        for (int i = 0; i < 5_000_000 && one == null; i++) {
            other = new Object();
            one = seen.put(System.identityHashCode(other), other);
        }
        assertNotNull(one, "no two objects with the same hash");
        final WeakHeightCache cache = new WeakHeightCache(100);
        cache.put(one, 1, 1, SURFACE, null, null, 61);
        cache.put(null, 1, 1, SURFACE, one, null, 62);
        cache.put(null, 1, 1, SURFACE, null, one, 63);
        assertNull(cache.get(other, 1, 1, SURFACE, null, null));
        assertNull(cache.get(null, 1, 1, SURFACE, other, null));
        assertNull(cache.get(null, 1, 1, SURFACE, null, other));
        assertEquals(61, cache.get(one, 1, 1, SURFACE, null, null));
        assertEquals(62, cache.get(null, 1, 1, SURFACE, one, null));
        assertEquals(63, cache.get(null, 1, 1, SURFACE, null, one));
    }

    @Test
    void eachThreadHasItsOwn() throws Exception {
        final WeakHeightCache mine = WeakHeightCache.ofThisThread();
        assertSame(mine, WeakHeightCache.ofThisThread());
        assertNotSame(mine, onItsOwnThread(WeakHeightCache::ofThisThread));
    }

    // ---- The fault, and that it is gone ----

    @Test
    void structurifysOwnCacheKeepsEveryChunk() throws Exception {
        // The control: with the fault gone from Structurify this fails, and the fix can go.
        onItsOwnThread(() -> {
            final List<WeakReference<Chunk>> chunks = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                final Chunk chunk = new Chunk();
                chunks.add(new WeakReference<>(chunk));
                ChunkGeneratorHeightCache.putFirstFreeHeight(null, i, 0, SURFACE, chunk, null, 64);
            }
            collect(chunks);
            assertTrue(alive(chunks) >= 99, "kept: " + alive(chunks));
            return null;
        });
    }

    @Test
    void oursKeepsNone() throws Exception {
        final WeakHeightCache cache = new WeakHeightCache(WeakHeightCache.MAX_ENTRIES);
        final List<WeakReference<Chunk>> chunks = new ArrayList<>();
        onItsOwnThread(() -> { // so that no chunk is still in a local variable here
            for (int i = 0; i < 100; i++) {
                final Chunk chunk = new Chunk();
                chunks.add(new WeakReference<>(chunk));
                cache.put(null, i, 0, SURFACE, chunk, null, 64);
                assertEquals(64, cache.get(null, i, 0, SURFACE, chunk, null));
            }
            return null;
        });
        collect(chunks);
        assertEquals(0, alive(chunks));
        assertEquals(100, cache.size(), "an entry whose chunk is gone keeps its place in the order");
        assertNull(cache.get(null, 0, 0, SURFACE, null, null), "and matches nothing, not even no chunk");
    }

    @Test
    void aWorldThatWasLeftIsNotKeptEither() throws Exception {
        final WeakHeightCache cache = new WeakHeightCache(WeakHeightCache.MAX_ENTRIES);
        final Chunk chunk = new Chunk();
        final List<WeakReference<Chunk>> world = new ArrayList<>();
        onItsOwnThread(() -> {
            final Chunk generator = new Chunk();
            final Chunk state = new Chunk();
            world.add(new WeakReference<>(generator));
            world.add(new WeakReference<>(state));
            cache.put(generator, 1, 1, SURFACE, chunk, state, 64);
            return null;
        });
        collect(world);
        assertEquals(0, alive(world));
    }

    // ---- The places the mixin names ----

    @Test
    void theMixinsHandlersAnswerFromOurCacheAndStopStructurifys() throws Exception {
        onItsOwnThread(() -> {
            final Chunk chunk = new Chunk();
            final CallbackInfoReturnable<Integer> before = new CallbackInfoReturnable<>("get", true);
            getHandler().invoke(null, null, 7, 9, SURFACE, chunk, null, before);
            assertTrue(before.isCancelled(), "an answer that isn't there is an answer too");
            assertNull(before.getReturnValue());
            final CallbackInfo stored = new CallbackInfo("put", true);
            putHandler().invoke(null, null, 7, 9, SURFACE, chunk, null, 81, stored);
            assertTrue(stored.isCancelled());
            final CallbackInfoReturnable<Integer> after = new CallbackInfoReturnable<>("get", true);
            getHandler().invoke(null, null, 7, 9, SURFACE, chunk, null, after);
            assertTrue(after.isCancelled());
            assertEquals(81, after.getReturnValue());
            assertEquals(81, WeakHeightCache.ofThisThread().get(null, 7, 9, SURFACE, chunk, null));
            return null;
        });
    }

    private static Method getHandler() throws NoSuchMethodException {
        return handler("faetouched_fixes$getWeakly", ChunkGenerator.class, int.class, int.class, Heightmap.Types.class,
                LevelHeightAccessor.class, RandomState.class, CallbackInfoReturnable.class);
    }

    private static Method putHandler() throws NoSuchMethodException {
        return handler("faetouched_fixes$putWeakly", ChunkGenerator.class, int.class, int.class, Heightmap.Types.class,
                LevelHeightAccessor.class, RandomState.class, int.class, CallbackInfo.class);
    }

    private static Method handler(final String name, final Class<?>... takes) throws NoSuchMethodException {
        final Method handler = HeightCacheMixin.class.getDeclaredMethod(name, takes);
        handler.setAccessible(true);
        return handler;
    }

    @Test
    void everyUseGoesThroughTheTwoMethodsTheMixinNames() throws IOException, NoSuchMethodException {
        assertEquals(List.of("get"), List.of(getHandler().getAnnotation(Inject.class).method()));
        assertEquals(List.of("put"), List.of(putHandler().getAnnotation(Inject.class).method()));
        final String owner = "com/faboslav/structurify/common/world/level/chunk/ChunkGeneratorHeightCache";
        final ClassNode theirs = new ClassNode();
        try (InputStream in = ChunkGeneratorHeightCache.class.getClassLoader().getResourceAsStream(owner + ".class")) {
            assertNotNull(in);
            new ClassReader(in).accept(theirs, 0);
        }
        final String asked = "(Lnet/minecraft/world/level/chunk/ChunkGenerator;II"
                + "Lnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/world/level/LevelHeightAccessor;"
                + "Lnet/minecraft/world/level/levelgen/RandomState;";
        assertEquals(1, theirs.methods.stream()
                .filter(m -> m.name.equals("get") && m.desc.equals(asked + ")Ljava/lang/Integer;")).count());
        assertEquals(1, theirs.methods.stream().filter(m -> m.name.equals("put") && m.desc.equals(asked + "I)V")).count());
        int uses = 0;
        for (final MethodNode method : theirs.methods) {
            final boolean named = method.name.equals("get") || method.name.equals("put");
            for (final var insn : method.instructions) {
                if (insn instanceof MethodInsnNode call && call.owner.equals(owner)) {
                    uses++;
                }
                if (insn.getOpcode() == Opcodes.GETSTATIC) {
                    assertTrue(named, method.name + " reads the map itself");
                }
                assertFalse(insn.getOpcode() == Opcodes.PUTSTATIC && !method.name.equals("<clinit>"));
            }
        }
        assertEquals(4, uses, "the four public methods each call one of the two");
    }

    // ---- Tools ----

    private static <T> T onItsOwnThread(final java.util.concurrent.Callable<T> work) throws Exception {
        final FutureTask<T> task = new FutureTask<>(work);
        final Thread thread = new Thread(task, "height cache test");
        thread.start();
        try {
            return task.get();
        } catch (final java.util.concurrent.ExecutionException e) {
            if (e.getCause() instanceof AssertionError failed) {
                throw failed;
            }
            throw e;
        }
    }

    /** Asks for a collection until every one is gone, or for as long as twenty tries take. */
    private static void collect(final List<? extends WeakReference<?>> references) throws InterruptedException {
        for (int i = 0; i < 20 && alive(references) > 0; i++) {
            System.gc();
            Thread.sleep(20);
        }
    }

    private static long alive(final List<? extends WeakReference<?>> references) {
        return references.stream().filter(r -> !r.refersTo(null)).count();
    }
}
