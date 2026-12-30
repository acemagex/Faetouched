package net.faetouched.fixes.fix.immersiveportals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Reads the two real jars. The world reaches Immersive Portals through a method that only stands before another of the
 * same name: were they to differ, no mixin would fail and the effects would silently be gone.
 */
class PhotonWorldTest {

    private static final String ASKS = "qouteall/imm_ptl/core/mixin/client/particle/IEParticle";
    private static final String EFFECT = "com/lowdragmc/photon/client/gameobject/FXObject";
    private static final String MIXIN = "net/faetouched/fixes/mixin/immersiveportals/PhotonObjectMixin";

    @Test
    void theMixinAnswersWhatImmersivePortalsAsks() throws IOException {
        List<MethodNode> asked = read(ASKS).methods;
        assertEquals(1, asked.size());
        MethodNode answer = method(read(MIXIN), asked.getFirst().name);
        assertEquals(asked.getFirst().desc, answer.desc);
        assertEquals(Opcodes.ACC_PUBLIC, answer.access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC));
    }

    /** When this fails, look whether Photon now names the world itself; then this part of the fix can go. */
    @Test
    void photonNamesNoWorld() throws IOException {
        ClassNode effect = read(EFFECT);
        assertFalse(effect.methods.stream().anyMatch(m -> m.name.equals("portal_getWorld")));
        AbstractInsnNode toSuper = null;
        for (AbstractInsnNode i : method(effect, "<init>").instructions) {
            if (i instanceof MethodInsnNode call && call.owner.equals("net/minecraft/client/particle/Particle")) {
                toSuper = i;
                break;
            }
        }
        // this, then the world, then three numbers
        AbstractInsnNode world = toSuper;
        for (int back = 0; back < 4; back++) world = world.getPrevious();
        assertEquals(Opcodes.ACONST_NULL, world.getOpcode());
    }

    private static MethodNode method(ClassNode type, String name) {
        List<MethodNode> found = type.methods.stream().filter(m -> m.name.equals(name)).toList();
        assertTrue(found.size() == 1, type.name + " has " + found.size() + " methods called " + name);
        return found.getFirst();
    }

    private static ClassNode read(String type) throws IOException {
        try (InputStream in = PhotonWorldTest.class.getClassLoader().getResourceAsStream(type + ".class")) {
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, ClassReader.SKIP_DEBUG);
            return node;
        }
    }
}
