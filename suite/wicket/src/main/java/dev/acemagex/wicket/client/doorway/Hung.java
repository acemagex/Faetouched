package dev.acemagex.wicket.client.doorway;

import dev.acemagex.wicket.client.door.Beyond;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.level.storage.LevelSummary;

/** One of the player's worlds or servers as it hangs on its wheel, with what the game's own lists say of it. */
abstract sealed class Hung {

    final Picture picture = new Picture();

    abstract Component name();

    /** Under the name. */
    abstract List<Component> words();

    abstract Beyond.Choice choice();

    /** Why it can't be opened at all, or null. */
    abstract Component barred();

    /** When it was played last, in the game's milliseconds, or -1 where nobody can say. */
    long played() {
        return -1;
    }

    boolean is(final Beyond.Choice c) {
        return choice().equals(c);
    }

    static final class World extends Hung {

        private static final DateTimeFormatter DATE = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault());

        final LevelSummary of;

        World(final LevelSummary of, final byte[] png) {
            this.of = of;
            picture.set(png);
        }

        @Override
        Component name() {
            return Component.literal(of.getLevelName().isBlank() ? of.getLevelId() : of.getLevelName());
        }

        @Override
        List<Component> words() {
            final long last = of.getLastPlayed();
            return List.of(grey(Component.literal(of.getLevelId() + (last == -1 ? "" : " (" + DATE.format(Instant.ofEpochMilli(last)) + ")"))), grey(of.getInfo()));
        }

        /** Of a damaged one the game only knows when its file was written. */
        @Override
        long played() {
            return of instanceof LevelSummary.CorruptedLevelSummary ? -1 : of.getLastPlayed();
        }

        @Override
        Beyond.Choice choice() {
            return new Beyond.Save(of.getLevelId());
        }

        /** Not that somebody else holds it: that may have ended since the list was read, and opening it says so if not. */
        @Override
        Component barred() {
            if (of instanceof LevelSummary.SymlinkLevelSummary) return of.getInfo();
            // a damaged save has no version that one could ask for; opening it leads to the game's own page for mending it
            if (of instanceof LevelSummary.CorruptedLevelSummary) return null;
            if (of.requiresManualConversion()) return Component.translatable("selectWorld.conversion.tooltip");
            return of.isCompatible() ? null : Component.translatable("selectWorld.incompatible.tooltip");
        }
    }

    static final class Server extends Hung {

        /** How many of those who are online are named. */
        private static final int NAMED = 5;

        final ServerData of;
        /** What is being asked now, and what the server said last. Written by the thread that asks. */
        volatile ServerData asking, said;

        Server(final ServerData of) {
            this.of = of;
        }

        /** Its picture comes with its answer; the list keeps the one from the last time. */
        void look() {
            final ServerData s = said;
            picture.set(s != null && s.getIconBytes() != null ? s.getIconBytes() : of.getIconBytes());
        }

        @Override
        Component name() {
            return Component.literal(of.name);
        }

        @Override
        List<Component> words() {
            final ServerData s = said != null ? said : asking;
            final List<Component> l = new ArrayList<>();
            if (s == null) return l;
            if (s.motd != null) l.add(grey(s.motd));
            if (s.state() == ServerData.State.INCOMPATIBLE) l.add(s.version.copy().withStyle(ChatFormatting.RED));
            if (s.state() != ServerData.State.SUCCESSFUL && s.state() != ServerData.State.INCOMPATIBLE) return l;
            if (s.status != null) l.add(Component.translatable("wicket.doorway.online", s.status));
            final List<Component> who = s.playerList;
            if (!who.isEmpty()) l.add(grey(ComponentUtils.formatList(who.subList(0, Math.min(NAMED, who.size())), Component.literal(", "))));
            return l;
        }

        @Override
        Beyond.Choice choice() {
            return new Beyond.Server(of);
        }

        /** The list is read anew now and then, so a server is known by what the player wrote down. */
        @Override
        boolean is(final Beyond.Choice c) {
            return c instanceof Beyond.Server s && s.data().ip.equals(of.ip) && s.data().name.equals(of.name);
        }

        @Override
        Component barred() {
            return null;
        }
    }

    private static Component grey(final Component c) {
        return Component.empty().withStyle(ChatFormatting.GRAY).append(c);
    }
}
