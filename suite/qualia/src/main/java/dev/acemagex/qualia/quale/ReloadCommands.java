package dev.acemagex.qualia.quale;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.context.ParsedCommandNode;
import java.util.List;

/**
 * Which commands start a data load: {@code /reload}, {@code /datapack enable ...} and {@code /datapack disable ...},
 * also when run through {@code /execute ... run} (Brigadier keeps a redirected command in the parse's child contexts).
 * On those, the game reads loot tables (and so any rule inside one) before {@code AddReloadListenerEvent} fires, so
 * Qualia opens its reload window on NeoForge's {@code CommandEvent}, which fires before the command runs. Not seen: a
 * {@code reload}, {@code datapack enable} or {@code datapack disable} line inside a function (NeoForge posts
 * {@code CommandEvent} only for a command typed or sent, not for a function's lines) and a reload another mod starts by
 * code. A command that then fails leaves the window open until the
 * next load, which only defers read-time checks.
 */
public final class ReloadCommands {

    private ReloadCommands() {
    }

    public static <S> boolean startsDataReload(final ParseResults<S> parse) {
        for (CommandContextBuilder<S> ctx = parse.getContext(); ctx != null; ctx = ctx.getChild()) {
            if (startsDataReload(ctx.getNodes())) return true;
        }
        return false;
    }

    private static <S> boolean startsDataReload(final List<? extends ParsedCommandNode<S>> nodes) {
        if (nodes.isEmpty()) return false;
        final String root = nodes.get(0).getNode().getName();
        if (root.equals("reload")) return true;
        if (root.equals("datapack") && nodes.size() > 1) {
            final String sub = nodes.get(1).getNode().getName();
            return sub.equals("enable") || sub.equals("disable");
        }
        return false;
    }
}
