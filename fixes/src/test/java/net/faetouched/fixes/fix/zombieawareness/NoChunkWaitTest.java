package net.faetouched.fixes.fix.zombieawareness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * No game runs here, so these read the two classes: the mixin's annotations are held against Zombie Awareness's own
 * {@code ZAUtil}, and every place where {@code ZAUtil} reads land is listed, so a version that reads in another place
 * fails here when its pin is raised. What the fix does in a running game was measured in flights over new land
 * (see {@code fixes/docs/server-waits.md}).
 */
class NoChunkWaitTest {

    private static final String LEVEL = "net/minecraft/world/level/Level";
    private static final Set<String> READS_LAND = Set.of("getHeight", "isLoaded", "getBlockState", "getChunk", "hasChunk");

    private static ClassNode read(String name) throws IOException {
        try (InputStream in = NoChunkWaitTest.class.getClassLoader().getResourceAsStream(name + ".class")) {
            assertNotNull(in, name + " is not on the test classpath");
            final ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, ClassReader.SKIP_FRAMES);
            return node;
        }
    }

    private static Object value(AnnotationNode annotation, String key) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (annotation.values.get(i).equals(key)) {
                return annotation.values.get(i + 1);
            }
        }
        throw new AssertionError("no " + key + " in " + annotation.desc);
    }

    /** The calls on Level that read land, counted as {@code method>call}. */
    private static Map<String, Integer> landReads(ClassNode zaUtil) {
        final Map<String, Integer> reads = new TreeMap<>();
        for (final MethodNode method : zaUtil.methods) {
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode call && call.owner.equals(LEVEL) && READS_LAND.contains(call.name)) {
                    reads.merge(method.name + ">" + call.name, 1, Integer::sum);
                }
            }
        }
        return reads;
    }

    @Test
    @SuppressWarnings("unchecked") // annotation values come as Object
    void theMixinNamesCallsThatZombieAwarenessMakes() throws IOException {
        final ClassNode zaUtil = read("com/corosus/zombieawareness/ZAUtil");
        final ClassNode mixin = read("net/faetouched/fixes/mixin/zombieawareness/NoChunkWaitMixin");
        int checked = 0;
        for (final MethodNode handler : mixin.methods) {
            if (handler.visibleAnnotations == null) {
                continue;
            }
            for (final AnnotationNode wrap : handler.visibleAnnotations) {
                if (!Type.getType(wrap.desc).getClassName().endsWith("WrapOperation")) {
                    continue;
                }
                final String target = (String) value(((List<AnnotationNode>) value(wrap, "at")).get(0), "target");
                for (final String named : (List<String>) value(wrap, "method")) {
                    final MethodNode method = zaUtil.methods.stream()
                            .filter(m -> (m.name + m.desc).equals(named))
                            .findFirst()
                            .orElseThrow(() -> new AssertionError("ZAUtil has no " + named));
                    int calls = 0;
                    for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn instanceof MethodInsnNode call
                                && ("L" + call.owner + ";" + call.name + call.desc).equals(target)) {
                            calls++;
                        }
                    }
                    assertEquals(1, calls, named + " calls " + target);
                    checked++;
                }
            }
        }
        assertEquals(3, checked, "methods the mixin names");
    }

    @Test
    void zombieAwarenessReadsLandNowhereElse() throws IOException {
        // Guarded: ai_FindLightSource, canSpawnTrace (its getBlockState comes after its isLoaded) and spawnWaypoint.
        // tryPlayTargetSound is left alone: it asks about the two creatures' own blocks, and the pack has
        // soundAlerts off.
        assertEquals(Map.of(
                "ai_FindLightSource>isLoaded", 1,
                "canSpawnTrace>isLoaded", 1,
                "canSpawnTrace>getBlockState", 1,
                "spawnWaypoint>getHeight", 1,
                "tryPlayTargetSound>isLoaded", 2),
                landReads(read("com/corosus/zombieawareness/ZAUtil")));
    }
}
