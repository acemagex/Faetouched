package dev.acemagex.qualia.quale;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import org.junit.jupiter.api.Test;

/** Which commands open the reload window (a dispatcher shaped like vanilla's /reload and /datapack). */
class ReloadCommandsTest {

    private static final CommandDispatcher<Object> D = new CommandDispatcher<>();

    static {
        D.register(LiteralArgumentBuilder.literal("reload").executes(c -> 1));
        D.register(LiteralArgumentBuilder.literal("datapack")
                .then(LiteralArgumentBuilder.literal("enable").then(RequiredArgumentBuilder.argument("name", StringArgumentType.word()).executes(c -> 1)))
                .then(LiteralArgumentBuilder.literal("disable").then(RequiredArgumentBuilder.argument("name", StringArgumentType.word()).executes(c -> 1)))
                .then(LiteralArgumentBuilder.literal("list").executes(c -> 1)));
        D.register(LiteralArgumentBuilder.literal("say").then(RequiredArgumentBuilder.argument("text", StringArgumentType.greedyString()).executes(c -> 1)));
        // /execute ... run <command>, as vanilla's: "run" redirects to the root
        D.register(LiteralArgumentBuilder.literal("execute").then(LiteralArgumentBuilder.literal("run").redirect(D.getRoot())));
    }

    @Test
    void throughExecuteRunToo() {
        assertTrue(starts("execute run reload"));
        assertTrue(starts("execute run datapack enable mypack"));
        assertFalse(starts("execute run datapack list"));
        assertFalse(starts("execute run say reload"));
    }

    private static boolean starts(final String command) {
        return ReloadCommands.startsDataReload(D.parse(command, new Object()));
    }

    @Test
    void reloadAndDatapackEnableOrDisableStartALoad() {
        assertTrue(starts("reload"));
        assertTrue(starts("datapack enable mypack"));
        assertTrue(starts("datapack disable mypack"));
    }

    @Test
    void otherCommandsDoNot() {
        assertFalse(starts("datapack list"));
        assertFalse(starts("say reload"));
        assertFalse(starts("unknown"));
    }
}
