package net.faetouched.fixes.fix.flywheel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.function.BooleanSupplier;

import dev.engine_room.flywheel.impl.task.ParallelTaskExecutor;
import dev.engine_room.flywheel.impl.task.TaskExecutorImpl;
import dev.engine_room.flywheel.impl.task.ThreadGroupNotifier;
import net.faetouched.fixes.mixin.flywheel.ParallelTaskExecutorMixin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.function.Executable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * The switch on Flywheel's own executor and its own threads. No game runs here, so Mixin does not either: {@link Woven}
 * puts the mixin's three calls into Flywheel's class at the places the mixin names, and
 * {@link #theMixinNamesPlacesFlywheelHas} holds those names against the jar.
 */
@Timeout(value = 60, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
public class HelperThreadsTest { // public: the woven class lives in another package and calls wake()

    private static final int HELPERS = 4;
    private static final int FLYWHEELS_PRIORITY = 3;
    private static final String EXECUTOR = "dev.engine_room.flywheel.impl.task.ParallelTaskExecutor";

    private final List<Executable> cleanUp = new ArrayList<>();
    private final AtomicBoolean executeCameBack = new AtomicBoolean();

    @AfterEach
    @Timeout(value = 60, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD) // the class's counts for tests only
    void putBack() throws Throwable {
        try {
            for (Executable step : cleanUp) {
                step.execute();
            }
        } finally {
            HelperThreads.started(List.of());
            HelperThreads.use(HelperThreads.AT_START);
        }
    }

    // ---- The cause, and that the switch takes it away ----

    @Test
    void asFlywheelHasItTheDrawingThreadWaitsForAHelperHoldingTheLock() throws Exception {
        final TaskExecutorImpl executor = woven();
        HelperThreads.use(HelperThreads.State.FLYWHEEL);
        final Thread drawing = executeWhileALockIsHeld(executor);
        until("the drawing thread is blocked", () -> drawing.getState() == Thread.State.BLOCKED);
        assertFalse(executeCameBack.get());
    }

    @Test
    void withoutTheSwitchFlywheelDoesTheSame() throws Exception {
        final ParallelTaskExecutor flywheels = new ParallelTaskExecutor("Test", HELPERS);
        flywheels.startWorkers();
        cleanUp.add(() -> stop(flywheels, flywheels::stopWorkers));
        final Thread drawing = executeWhileALockIsHeld(flywheels);
        until("the drawing thread is blocked", () -> drawing.getState() == Thread.State.BLOCKED);
        assertFalse(executeCameBack.get());
    }

    @Test
    void withNoHelpersTheDrawingThreadNeverMeetsTheLock() throws Exception {
        final TaskExecutorImpl executor = woven();
        HelperThreads.use(HelperThreads.State.NONE);
        final Thread drawing = executeWhileALockIsHeld(executor);
        drawing.join(10_000);
        assertTrue(executeCameBack.get(), "execute came back although the lock was held");
    }

    @Test
    void withNoHelpersEveryTaskRunsOnTheDrawingThread() throws Exception {
        final TaskExecutorImpl executor = woven();
        HelperThreads.use(HelperThreads.State.NONE);
        final Set<Thread> ranOn = ConcurrentHashMap.newKeySet();
        for (int frame = 0; frame < 200; frame++) {
            for (int task = 0; task < 50; task++) {
                executor.execute(() -> ranOn.add(Thread.currentThread()));
            }
            executor.syncPoint();
        }
        assertEquals(Set.of(Thread.currentThread()), ranOn);
    }

    // ---- Changing it while Flywheel works ----

    @Test
    void noTaskIsLostOrRunTwiceWhileTheStateChanges() throws Exception {
        final TaskExecutorImpl executor = woven();
        final AtomicBoolean done = new AtomicBoolean();
        final Thread changer = new Thread(() -> {
            final HelperThreads.State[] states = HelperThreads.State.values();
            for (int i = 0; !done.get(); i++) {
                HelperThreads.use(states[i % states.length]);
                Thread.onSpinWait();
            }
        }, "changes the state");
        changer.start();
        cleanUp.add(() -> done.set(true));
        final int frames = 2_000;
        final int tasks = 40;
        final AtomicIntegerArray ran = new AtomicIntegerArray(frames * tasks);
        for (int frame = 0; frame < frames; frame++) {
            for (int task = 0; task < tasks; task += 2) {
                final int first = frame * tasks + task;
                // Flywheel's plans start further tasks from inside a task.
                executor.execute(() -> {
                    ran.incrementAndGet(first);
                    executor.execute(() -> ran.incrementAndGet(first + 1));
                });
            }
            executor.syncPoint();
            for (int task = 0; task < tasks; task++) {
                assertEquals(1, ran.get(frame * tasks + task), "frame " + frame + ", task " + task + " after the sync point");
            }
        }
        done.set(true);
        changer.join();
    }

    @Test
    void goingBackWakesTheHelpersAgain() throws Exception {
        final TaskExecutorImpl executor = woven();
        HelperThreads.use(HelperThreads.State.NONE);
        executor.execute(() -> { });
        executor.syncPoint();
        HelperThreads.use(HelperThreads.State.FLYWHEEL);
        final Set<Thread> ranOn = ConcurrentHashMap.newKeySet();
        final CountDownLatch ran = new CountDownLatch(1);
        executor.execute(() -> {
            ranOn.add(Thread.currentThread());
            ran.countDown();
        });
        ran.await();
        assertFalse(ranOn.contains(Thread.currentThread()), "nobody here worked the queue off, so a helper ran it");
    }

    @Test
    void eachStateSetsThePriorityAndGoesBackToFlywheelsOwn() throws Exception {
        final TaskExecutorImpl executor = woven();
        assertEquals(Set.of(HelperThreads.HIGHER_PRIORITY), priorities(executor), "a game starts with the helpers raised");
        assertEquals("higher (higher priority). 4 threads, priority 7.", HelperThreads.describe());
        HelperThreads.use(HelperThreads.State.NONE);
        assertEquals(Set.of(FLYWHEELS_PRIORITY), priorities(executor));
        HelperThreads.use(HelperThreads.State.HIGHER);
        HelperThreads.use(HelperThreads.State.FLYWHEEL);
        assertEquals(Set.of(FLYWHEELS_PRIORITY), priorities(executor));
        assertEquals("flywheel (as Flywheel has it). 4 threads, priority 3.", HelperThreads.describe());
    }

    @Test
    void aStateChosenBeforeFlywheelStartsItsHelpersHolds() throws Exception {
        HelperThreads.use(HelperThreads.State.FLYWHEEL);
        assertTrue(HelperThreads.describe().contains("no helper threads yet"), HelperThreads.describe());
        final TaskExecutorImpl executor = woven();
        assertEquals(Set.of(FLYWHEELS_PRIORITY), priorities(executor));
        HelperThreads.use(HelperThreads.State.HIGHER);
        assertEquals(Set.of(HelperThreads.HIGHER_PRIORITY), priorities(executor));
    }

    /** Loaded anew, since the tests before this one have changed the class they share. */
    @Test
    void aGameStartsWithTheHelpersRaised() throws Exception {
        final Class<?> untouched = new Fresh().loadClass(HelperThreads.class.getName());
        assertNotSame(HelperThreads.class, untouched);
        assertEquals("higher (higher priority). Flywheel has started no helper threads yet, or is set to have none.",
                untouched.getMethod("describe").invoke(null));
    }

    @Test
    void theWorkIsCutUpForOneThreadOnlyWhenNoHelperIsWoken() throws Exception {
        final TaskExecutorImpl executor = woven();
        assertEquals(HELPERS, executor.threadCount());
        HelperThreads.use(HelperThreads.State.HIGHER);
        assertEquals(HELPERS, executor.threadCount());
        HelperThreads.use(HelperThreads.State.NONE);
        assertEquals(1, executor.threadCount());
        HelperThreads.use(HelperThreads.State.FLYWHEEL);
        assertEquals(HELPERS, executor.threadCount());
    }

    // ---- The mixin against Flywheel's class ----

    @Test
    void theMixinNamesPlacesFlywheelHas() throws Exception {
        final ClassNode flywheels = read(ParallelTaskExecutor.class);
        final ClassNode mixin = read(ParallelTaskExecutorMixin.class);
        assertTrue(flywheels.fields.stream().anyMatch(f -> f.name.equals("threads") && f.desc.equals("Ljava/util/List;")));
        final List<String> handled = new ArrayList<>();
        for (MethodNode handler : mixin.methods) {
            for (AnnotationNode injector : annotations(handler)) {
                for (Object name : (List<?>) value(injector, "method")) {
                    final MethodNode target = method(flywheels, (String) name);
                    handled.add(target.name);
                    if (injector.desc.endsWith("WrapWithCondition;")) {
                        final AnnotationNode at = (AnnotationNode) ((List<?>) value(injector, "at")).getFirst();
                        assertEquals(1, calls(target, (String) value(at, "target")), "the wake-up is there once");
                    }
                }
            }
        }
        handled.sort(null);
        assertEquals(List.of("execute", "startWorkers", "threadCount"), handled);
    }

    // ---- Helpers ----

    /** A thread standing in for the drawing thread calls {@code execute} while another holds Flywheel's lock. */
    private Thread executeWhileALockIsHeld(TaskExecutorImpl executor) throws Exception {
        final Object lock = field(executor, "taskNotifier");
        final CountDownLatch held = new CountDownLatch(1);
        final CountDownLatch letGo = new CountDownLatch(1);
        final Thread holder = new Thread(() -> {
            synchronized (lock) {
                held.countDown();
                try {
                    letGo.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }, "stands in for a helper without a processor");
        holder.start();
        held.await();
        final Thread drawing = new Thread(() -> {
            executor.execute(() -> { });
            executeCameBack.set(true); // not reached when it throws, which would end the thread too
        }, "stands in for the drawing thread");
        cleanUp.addFirst(() -> {
            letGo.countDown();
            until("both stand-ins have ended", () -> !holder.isAlive() && !drawing.isAlive());
        });
        drawing.start();
        return drawing;
    }

    /**
     * Flywheel's {@code stopWorkers} wakes the helpers once and then waits for each to end. A helper that saw the
     * executor running just before that call and falls asleep just after it never wakes, so this goes on waking them.
     * The game never comes there: Flywheel starts its helpers once and stops them nowhere.
     */
    private static void stop(TaskExecutorImpl executor, Executable stopWorkers) throws Exception {
        final ThreadGroupNotifier helpers = (ThreadGroupNotifier) field(executor, "taskNotifier");
        final FutureTask<Void> stopping = new FutureTask<>(() -> {
            try {
                stopWorkers.execute();
            } catch (Throwable e) {
                throw new AssertionError(e);
            }
            return null;
        });
        new Thread(stopping, "stops the helpers").start();
        until("the helpers have ended", () -> {
            helpers.postNotification();
            return stopping.isDone();
        });
        stopping.get();
    }

    private static void until(String what, BooleanSupplier isSo) throws InterruptedException {
        final long end = System.nanoTime() + 10_000_000_000L;
        while (!isSo.getAsBoolean()) {
            assertTrue(System.nanoTime() < end, "waited 10 s for: " + what);
            Thread.sleep(1);
        }
    }

    private static Set<Integer> priorities(TaskExecutorImpl executor) throws Exception {
        final Set<Integer> found = ConcurrentHashMap.newKeySet();
        for (Object thread : (List<?>) field(executor, "threads")) {
            found.add(((Thread) thread).getPriority());
        }
        return found;
    }

    private static Object field(Object owner, String name) throws Exception {
        final Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    /** Flywheel's executor with the mixin's calls in it, its helpers started and asleep. */
    private TaskExecutorImpl woven() throws Exception {
        final Class<?> type = new Woven().loadClass(EXECUTOR);
        final Object executor = type.getConstructor(String.class, int.class).newInstance("Test", HELPERS);
        type.getMethod("startWorkers").invoke(executor);
        cleanUp.add(() -> stop((TaskExecutorImpl) executor, () -> type.getMethod("stopWorkers").invoke(executor)));
        for (Object thread : (List<?>) field(executor, "threads")) {
            until("a helper is asleep", () -> ((Thread) thread).getState() == Thread.State.WAITING);
        }
        return (TaskExecutorImpl) executor;
    }

    /** Stands where {@code @WrapWithCondition} stands. Called from the woven class. */
    public static void wake(ThreadGroupNotifier notifier) {
        if (HelperThreads.wakes()) {
            notifier.postNotification();
        }
    }

    private static ClassNode read(Class<?> type) throws IOException {
        try (InputStream in = type.getResourceAsStream(type.getSimpleName() + ".class")) {
            final ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }

    private static MethodNode method(ClassNode owner, String name) {
        final List<MethodNode> found = owner.methods.stream().filter(m -> m.name.equals(name)).toList();
        assertEquals(1, found.size(), name + " in " + owner.name);
        return found.getFirst();
    }

    private static int calls(MethodNode in, String target) {
        int found = 0;
        for (AbstractInsnNode insn : in.instructions) {
            if (insn instanceof MethodInsnNode call && target.equals("L" + call.owner + ";" + call.name + call.desc)) {
                found++;
            }
        }
        return found;
    }

    private static List<AnnotationNode> annotations(MethodNode method) {
        final List<AnnotationNode> all = new ArrayList<>();
        if (method.visibleAnnotations != null) {
            all.addAll(method.visibleAnnotations);
        }
        if (method.invisibleAnnotations != null) {
            all.addAll(method.invisibleAnnotations);
        }
        return all;
    }

    private static Object value(AnnotationNode annotation, String name) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (annotation.values.get(i).equals(name)) {
                return annotation.values.get(i + 1);
            }
        }
        throw new AssertionError(annotation.desc + " has no " + name + ": " + Map.of("values", annotation.values));
    }

    /** Loads {@link HelperThreads} anew, as the game does at a start; everything else is shared. */
    private static final class Fresh extends ClassLoader {

        Fresh() {
            super(HelperThreadsTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (!name.startsWith(HelperThreads.class.getName())) {
                return super.loadClass(name, resolve);
            }
            synchronized (getClassLoadingLock(name)) {
                final Class<?> loaded = findLoadedClass(name);
                if (loaded != null) {
                    return loaded;
                }
                try (InputStream in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                    final byte[] bytes = in.readAllBytes();
                    return defineClass(name, bytes, 0, bytes.length);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }
    }

    /** Loads Flywheel's executor and its thread class anew, with the three calls in place; everything else is shared. */
    private static final class Woven extends ClassLoader {

        Woven() {
            super(HelperThreadsTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (!name.startsWith(EXECUTOR)) {
                return super.loadClass(name, resolve);
            }
            synchronized (getClassLoadingLock(name)) {
                final Class<?> loaded = findLoadedClass(name);
                if (loaded != null) {
                    return loaded;
                }
                try (InputStream in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                    final ClassNode node = new ClassNode();
                    new ClassReader(in).accept(node, 0);
                    if (name.equals(EXECUTOR)) {
                        weave(node);
                    }
                    final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                    node.accept(writer);
                    final byte[] bytes = writer.toByteArray();
                    return defineClass(name, bytes, 0, bytes.length);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }

        private static void weave(ClassNode executor) {
            final String helperThreads = Type.getInternalName(HelperThreads.class);
            for (AbstractInsnNode insn : method(executor, "execute").instructions) {
                if (insn instanceof MethodInsnNode call && call.name.equals("postNotification")) {
                    call.setOpcode(Opcodes.INVOKESTATIC);
                    call.owner = Type.getInternalName(HelperThreadsTest.class);
                    call.name = "wake";
                    call.desc = "(L" + Type.getInternalName(ThreadGroupNotifier.class) + ";)V";
                }
            }
            final MethodNode start = method(executor, "startWorkers");
            final InsnList started = new InsnList();
            started.add(new VarInsnNode(Opcodes.ALOAD, 0));
            started.add(new FieldInsnNode(Opcodes.GETFIELD, executor.name, "threads", "Ljava/util/List;"));
            started.add(new MethodInsnNode(Opcodes.INVOKESTATIC, helperThreads, "started", "(Ljava/util/List;)V"));
            start.instructions.insertBefore(lastReturn(start), started);
            final MethodNode count = method(executor, "threadCount");
            count.instructions.insertBefore(lastReturn(count),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, helperThreads, "sharedBy", "(I)I"));
        }

        private static AbstractInsnNode lastReturn(MethodNode method) {
            AbstractInsnNode insn = method.instructions.getLast();
            while (insn.getOpcode() != Opcodes.RETURN && insn.getOpcode() != Opcodes.IRETURN) {
                insn = insn.getPrevious();
            }
            return insn;
        }
    }
}
