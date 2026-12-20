package net.faetouched.fixes.fix.signature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.MalformedParameterizedTypeException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.util.ClassSignature;

/** B-233: {@link SignatureRepair}, against the signatures Mixin really wrote and against the JVM's own reflection. */
class SignatureRepairTest {

    /** NeoForge 21.1.265's DeferredHolder, from its jar. */
    static final String HOLDER_BEFORE =
            "<R:Ljava/lang/Object;T:TR;>Ljava/lang/Object;Lnet/minecraft/core/Holder<TR;>;Ljava/util/function/Supplier<TT;>;";
    /** What Mixin wrote once Sparkweave 0.510.0's DeferredHolderMixin applied (dumped with -Dmixin.debug.export, B-233). */
    static final String HOLDER_AFTER = "<R:Ljava/lang/Object;>Ljava/lang/Object;Lnet/minecraft/core/Holder<TR;>;"
            + "Ljava/util/function/Supplier<TT;>;Ldev/upcraft/sparkweave/api/registry/RegistrySupplier;";
    /** Sparkweave's mixin class: DeferredHolderMixin<R, T extends R> implements RegistrySupplier<T>. */
    static final String SPARKWEAVE_MIXIN =
            "<R:Ljava/lang/Object;T:TR;>Ljava/lang/Object;Ldev/upcraft/sparkweave/api/registry/RegistrySupplier<TT;>;";

    @Test
    void mixinsOwnMergeLosesTheFormal() {
        // The cause, reproduced with Mixin's own class: if this starts failing, Mixin changed, so re-check whether
        // the fix is still needed (the playbook's "After a target mod updates").
        // (In the game Mixin first maps the mixin's variables onto the target's, so its text is HOLDER_AFTER; merged
        // directly, as here, the mixin's R and T come in renamed. Either way T is used and no longer declared.)
        ClassSignature target = ClassSignature.of(HOLDER_BEFORE);
        target.merge(ClassSignature.of(SPARKWEAVE_MIXIN));
        assertTDangles(target.toString());
        // and the cause is Mixin's reading: the original, read and written back with nothing merged
        assertTDangles(ClassSignature.of(HOLDER_BEFORE).toString());
    }

    private static void assertTDangles(String sig) {
        SignatureRepair.Parsed p = SignatureRepair.parse(sig);
        assertTrue(p.used().contains("T"), sig);
        assertTrue(p.formals().stream().noneMatch(f -> f.name().equals("T")), "T still declared: " + sig);
    }

    @Test
    void mendsDeferredHolder() {
        SignatureRepair.Result r = SignatureRepair.repair(HOLDER_BEFORE, HOLDER_AFTER);
        assertEquals(SignatureRepair.Status.MENDED, r.status());
        assertEquals("<R:Ljava/lang/Object;T:TR;>Ljava/lang/Object;Lnet/minecraft/core/Holder<TR;>;"
                + "Ljava/util/function/Supplier<TT;>;Ldev/upcraft/sparkweave/api/registry/RegistrySupplier;", r.signature());
        assertEquals("T dropped", r.note());
    }

    @Test
    void leavesAloneWhatMixinDidNotDamage() {
        assertEquals(SignatureRepair.Status.UNCHANGED, SignatureRepair.repair(HOLDER_BEFORE, HOLDER_BEFORE).status());
        assertEquals(SignatureRepair.Status.UNCHANGED, SignatureRepair.repair(null, HOLDER_AFTER).status());
        assertEquals(SignatureRepair.Status.UNCHANGED, SignatureRepair.repair(HOLDER_BEFORE, null).status());
        // an added interface, every formal kept
        assertEquals(SignatureRepair.Status.UNCHANGED, SignatureRepair.repair(
                "<E:Ljava/lang/Object;>Ljava/lang/Object;Ljava/util/List<TE;>;",
                "<E:Ljava/lang/Object;>Ljava/lang/Object;Ljava/util/List<TE;>;Ljava/util/function/Supplier<TE;>;").status());
        // an inner class using its outer class's variable, before and after
        assertEquals(SignatureRepair.Status.UNCHANGED, SignatureRepair.repair(
                "Ljava/lang/Object;Ljava/util/function/Supplier<TE;>;",
                "Ljava/lang/Object;Ljava/util/function/Supplier<TE;>;Ljava/lang/Runnable;").status());
    }

    @Test
    void mendsALostBoundAndKeepsAFormalMixinAdded() {
        SignatureRepair.Result rebound = SignatureRepair.repair(
                "<T::Ljava/lang/Comparable<TT;>;>Ljava/lang/Object;",
                "<T:Ljava/lang/Object;>Ljava/lang/Object;Ljava/lang/Runnable;");
        assertEquals(SignatureRepair.Status.MENDED, rebound.status());
        assertEquals("<T::Ljava/lang/Comparable<TT;>;>Ljava/lang/Object;Ljava/lang/Runnable;", rebound.signature());

        SignatureRepair.Result added = SignatureRepair.repair(
                "<A:Ljava/lang/Object;B:TA;>Ljava/lang/Object;",
                "<A:Ljava/lang/Object;X:Ljava/lang/Object;>Ljava/lang/Object;Ljava/util/function/Supplier<TX;>;");
        assertEquals(SignatureRepair.Status.MENDED, added.status());
        assertEquals("<A:Ljava/lang/Object;B:TA;X:Ljava/lang/Object;>Ljava/lang/Object;Ljava/util/function/Supplier<TX;>;",
                added.signature());
    }

    @Test
    void reportsWhatItCannotMend() {
        // a variable declared nowhere, every original formal kept
        SignatureRepair.Result dangling = SignatureRepair.repair(
                "<A:Ljava/lang/Object;>Ljava/lang/Object;",
                "<A:Ljava/lang/Object;>Ljava/lang/Object;Ljava/util/function/Supplier<TZ;>;");
        assertEquals(SignatureRepair.Status.UNMENDED, dangling.status());
        assertNull(dangling.signature());
        // not a signature at all
        assertEquals(SignatureRepair.Status.UNMENDED,
                SignatureRepair.repair("<A:Ljava/lang/Object;>Ljava/lang/Object;", "<A:Ljava/lang/Object;Ljava/lang").status());
    }

    @Test
    void parsesArraysWildcardsAndInnerClasses() {
        SignatureRepair.Parsed p = SignatureRepair.parse("<K:Ljava/lang/Object;V::Ljava/lang/Comparable<-TV;>;>"
                + "Lfoo/Outer<TK;>.Inner<[TV;*+[I>;Ljava/util/function/Supplier<[[Ljava/lang/String;>;");
        assertEquals(2, p.formals().size());
        assertEquals("::Ljava/lang/Comparable<-TV;>;", p.formals().get(1).bounds()); // an interface bound only
        assertTrue(p.used().contains("K") && p.used().contains("V"));
    }

    // --- the JVM's own reflection, on classes shaped like DeferredHolder and DeferredItem ---

    private static final String PARENT_BEFORE = "<R:Ljava/lang/Object;T:TR;>Ljava/lang/Object;"
            + "Ljava/lang/Comparable<TR;>;Ljava/util/function/Supplier<TT;>;";
    private static final String PARENT_MIXIN = "<R:Ljava/lang/Object;>Ljava/lang/Object;"
            + "Ljava/lang/Comparable<TR;>;Ljava/util/function/Supplier<TT;>;Ljava/lang/Runnable;";
    /** DeferredItem's shape: Child<T> extends Parent<Number, T>. */
    private static final String CHILD = "<T:Ljava/lang/Number;>Lb233/Parent<Ljava/lang/Number;TT;>;";

    @Test
    void reflectionFailsOnMixinsSignatureAndWorksOnTheMendedOne() throws Exception {
        // control: Mixin's signature breaks the subclass on every Java, and the class itself (Java 25 throws
        // TypeNotPresentException, Java 21 gives a null type argument)
        Loader broken = new Loader(PARENT_MIXIN);
        assertThrows(MalformedParameterizedTypeException.class, () -> broken.child.getGenericSuperclass());
        assertTrue(supplierArgumentBroken(broken.parent), "Supplier<T> should not reflect on Mixin's signature");

        String mended = SignatureRepair.repair(PARENT_BEFORE, PARENT_MIXIN).signature();
        Loader fixed = new Loader(mended);
        ParameterizedType sup = assertInstanceOf(ParameterizedType.class, fixed.child.getGenericSuperclass());
        assertEquals(2, sup.getActualTypeArguments().length);
        Type arg = ((ParameterizedType) fixed.parent.getGenericInterfaces()[1]).getActualTypeArguments()[0];
        TypeVariable<?> t = assertInstanceOf(TypeVariable.class, arg);
        assertEquals("T", t.getName());
        assertEquals("R", t.getBounds()[0].getTypeName());
    }

    private static boolean supplierArgumentBroken(Class<?> parent) {
        try {
            Type supplier = parent.getGenericInterfaces()[1];
            return ((ParameterizedType) supplier).getActualTypeArguments()[0] == null;
        } catch (TypeNotPresentException e) {
            return true;
        }
    }

    /** Defines b233.Parent (with the given signature) and b233.Child in a loader of their own. */
    private static final class Loader extends ClassLoader {
        final Class<?> parent;
        final Class<?> child;

        Loader(String parentSignature) {
            super(SignatureRepairTest.class.getClassLoader());
            byte[] p = classBytes("b233/Parent", parentSignature, "java/lang/Object",
                    new String[]{"java/lang/Comparable", "java/util/function/Supplier", "java/lang/Runnable"});
            byte[] c = classBytes("b233/Child", CHILD, "b233/Parent", new String[0]);
            parent = defineClass("b233.Parent", p, 0, p.length);
            child = defineClass("b233.Child", c, 0, c.length);
        }

        private static byte[] classBytes(String name, String signature, String superName, String[] interfaces) {
            ClassWriter w = new ClassWriter(0);
            w.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, name, signature, superName, interfaces);
            w.visitEnd();
            return w.toByteArray();
        }
    }
}
