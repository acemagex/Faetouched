package dev.acemagex.snag.judge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class OwnersTest {

    private static final Known KNOWN = Known.read();

    private static String owner(final String... lines) {
        return Owners.of(Stacks.stack(lines), 0, Stacks.NAMES, KNOWN);
    }

    @Test
    void theNamesMixinGives() {
        assertEquals("kubejs", Owners.injectedBy("handler$jee000$kubejs$kjs$postTickServer"));
        assertEquals("c2me_base", Owners.injectedBy("wrapMethod$fai000$c2me_base$instrumentGetChunk"));
        assertEquals("unium", Owners.injectedBy("md9a64f4$unium$lambda$read$0"));
        assertNull(Owners.injectedBy("lambda$spin$2"));
        assertNull(Owners.injectedBy("getChunk$mixinextras$wrapped$104"));
        assertNull(Owners.injectedBy("mixinextras$bridge$renderLevel$299"));
        assertNull(Owners.injectedBy("tick"));
    }

    @Test
    void whatAModInjectsIsItsOwn() {
        assertEquals("gases", owner("minecraft/net.minecraft.world.level.Level.setBlock", "minecraft/net.minecraft.server.MinecraftServer.handler$abc000$gases$spread", "minecraft/net.minecraft.server.MinecraftServer.tickServer"));
    }

    @Test
    void aWrapperThatPassesTheCallOnIsNot() {
        assertNull(owner("minecraft/net.minecraft.world.item.CreativeModeTab.buildContents$mixinextras$wrapped$47", "minecraft/net.minecraft.world.item.CreativeModeTab.mixinextras$bridge$buildContents$mixinextras$wrapped$47$48",
                "minecraft/net.minecraft.world.item.CreativeModeTab.wrapMethod$zem000$modernfix$buildContentsIfChanged"));
    }

    @Test
    void aWrapperThatWorksItselfIs() {
        assertEquals("modernfix", owner("java.base/java.util.HashMap.get", "minecraft/net.minecraft.world.item.CreativeModeTab.wrapMethod$zem000$modernfix$buildContentsIfChanged", "minecraft/net.minecraft.world.item.CreativeModeTab.buildContents"));
    }

    @Test
    void aRedirectThatCallsTheGameOnIsNot() {
        // The method that was asked for runs above the redirect: that is the call it was put in place of.
        assertNull(owner("minecraft/net.minecraft.world.level.block.state.BlockBehaviour.getShape", "minecraft/net.minecraft.server.level.ServerLevel.redirect$abc000$gases$getShape", "minecraft/net.minecraft.server.level.ServerLevel.tick"));
        assertEquals("gases", owner("java.base/java.util.HashMap.get", "minecraft/net.minecraft.server.level.ServerLevel.redirect$abc000$gases$getShape", "minecraft/net.minecraft.server.level.ServerLevel.tick"));
    }

    @Test
    void theListIsWellFormed() {
        assertTrue(KNOWN.rules().size() > 30);
        assertThrows(IllegalArgumentException.class, () -> Known.parse(List.of("doing | no words")));
        assertThrows(IllegalArgumentException.class, () -> Known.parse(List.of("guess | a.B | words")));
        for (final Known.Rule rule : KNOWN.rules()) assertFalse(rule.words().isBlank() || rule.words().endsWith("."), rule.toString());
    }

    /** A Minecraft method that was renamed would leave its rule silently dead. */
    @Test
    void theGamesOwnPlacesExist() {
        final List<String> missing = KNOWN.rules().stream().filter(r -> !r.type().endsWith(".") && (r.type().startsWith("net.minecraft.") || r.type().startsWith("com.mojang.") || r.type().startsWith("org.lwjgl.")))
                .filter(r -> !r.method().contains("$")).filter(r -> !exists(r)).map(Object::toString).toList();
        assertEquals(List.of(), missing);
    }

    private static boolean exists(final Known.Rule rule) {
        try {
            final Class<?> type = Class.forName(rule.type(), false, OwnersTest.class.getClassLoader());
            return rule.method().isEmpty() || Arrays.stream(type.getDeclaredMethods()).anyMatch(m -> m.getName().contains(rule.method()));
        } catch (final ClassNotFoundException e) {
            return false;
        }
    }
}
