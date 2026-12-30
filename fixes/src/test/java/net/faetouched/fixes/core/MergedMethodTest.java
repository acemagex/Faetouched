package net.faetouched.fixes.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.selectors.ElementNode;
import org.spongepowered.asm.mixin.injection.selectors.InvalidSelectorException;
import org.spongepowered.asm.mixin.injection.selectors.MatchResult;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;
import org.spongepowered.asm.util.Annotations;

class MergedMethodTest {

    private static final MergedMethod TICK = MergedMethod.parse("a.mod.PlayerMixin postTick", null);

    private static MatchResult asks(String name, String mixin) {
        MethodNode method = new MethodNode(Opcodes.ACC_PRIVATE, name, "()V", null, null);
        if (mixin != null) Annotations.setVisible(method, MixinMerged.class, "mixin", mixin, "priority", 1000);
        return TICK.match(ElementNode.of(new ClassNode(), method));
    }

    @Test
    void findsTheMethodUnderItsMadeUpName() {
        assertEquals(MatchResult.EXACT_MATCH, asks("handler$zjd000$mod$postTick", "a.mod.PlayerMixin"));
        assertEquals(MatchResult.EXACT_MATCH, asks("handler$abc123$postTick", "a.mod.PlayerMixin"));
        assertEquals(MatchResult.EXACT_MATCH, asks("postTick", "a.mod.PlayerMixin"), "one that kept its name");
    }

    @Test
    void leavesEveryOtherMethodAlone() {
        assertEquals(MatchResult.NONE, asks("handler$zjd000$other$postTick", "another.mod.PlayerMixin"), "another mod's of the same name");
        assertEquals(MatchResult.NONE, asks("handler$zjd000$mod$notpostTick", "a.mod.PlayerMixin"), "a longer name");
        assertEquals(MatchResult.NONE, asks("handler$zjd000$mod$postTick", null), "one that no mixin brought");
    }

    @Test
    void wantsBothNames() {
        assertThrows(InvalidSelectorException.class, () -> MergedMethod.parse("postTick", null));
    }

    @Test
    void matchesOnlyOne() {
        assertEquals(1, TICK.getMaxMatchCount(), "with more, Mixin passes over merged methods");
    }
}
