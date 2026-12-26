package dev.acemagex.instinct.world;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.io.IOException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** {@code /instinct}, for operators: what a creature thinks, its log, what the minds cost, telling one a word, and having one come up out of the ground. */
public final class InstinctCommands {
    private static final SimpleCommandExceptionType NONE = new SimpleCommandExceptionType(Component.literal("That creature has no mind of Instinct's"));
    private static final SimpleCommandExceptionType NONE_CALLS = new SimpleCommandExceptionType(Component.literal("Only a living creature or a player can call it"));

    /** Ticks for that: as many as the Leshy's hounds take. */
    private static final int RISES = 20;

    private final Minds minds;

    public InstinctCommands(final Minds minds) {
        this.minds = minds;
    }

    public void register(final RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("instinct").requires(s -> s.hasPermission(2))
                .then(Commands.literal("info").then(Commands.argument("creature", EntityArgument.entity()).executes(this::info)))
                .then(Commands.literal("log").then(Commands.argument("creature", EntityArgument.entity()).executes(this::log)))
                .then(Commands.literal("call").then(Commands.argument("creature", EntityArgument.entity()).executes(c -> call(c, true)).then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> call(c, BoolArgumentType.getBool(c, "on"))))))
                .then(Commands.literal("groups").then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
                    minds.groups(BoolArgumentType.getBool(c, "on"));
                    return say(c, BoolArgumentType.getBool(c, "on") ? "Creatures hunt together again" : "Each creature hunts for itself");
                })))
                .then(Commands.literal("rise").then(Commands.argument("creature", EntityArgument.entity()).executes(this::rise)))
                .then(Commands.literal("cost").executes(c -> say(c, Cost.report().say() + "\n" + minds.finder.say())))
                .then(Commands.literal("tell").then(Commands.argument("creature", EntityArgument.entity()).then(Commands.argument("word", StringArgumentType.word())
                        .executes(c -> tell(c, true)).then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> tell(c, BoolArgumentType.getBool(c, "on"))))))));
    }

    private static int say(final CommandContext<CommandSourceStack> c, final String what) {
        c.getSource().sendSuccess(() -> Component.literal(what), false);
        return 1;
    }

    private Life life(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Life life = minds.of(EntityArgument.getEntity(c, "creature"));
        if (life == null) throw NONE.create();
        return life;
    }

    private int info(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return say(c, String.join("\n", life(c).info()));
    }

    /** Begins a log, or ends the one that runs. */
    private int log(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Life life = life(c);
        if (life.unlog("the log was ended")) return say(c, "Its log is ended");
        try {
            return say(c, "Its log is written to " + FMLPaths.GAMEDIR.get().relativize(life.log()) + ", until this command is given again");
        } catch (final IOException ex) {
            c.getSource().sendFailure(Component.literal("The log could not be begun: " + ex.getMessage()));
            return 0;
        }
    }

    /** Has it come up out of the ground where it stands: to look at that, and at a clip and an effect for it. */
    private int rise(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Life life = life(c);
        final String why = life.rising != null ? "it comes up already" : Rising.refuses(life.mob, life.mob.position());
        if (why != null) {
            c.getSource().sendFailure(Component.literal("It can't come up there: " + why));
            return 0;
        }
        life.rises(new Rising(life.mob, life.mob.position(), RISES));
        return say(c, "It comes up out of the ground");
    }

    /** Whoever gives the command is its caller, or nobody is. */
    private int call(final CommandContext<CommandSourceStack> c, final boolean on) throws CommandSyntaxException {
        final Entity e = life(c).mob;
        if (on && !(c.getSource().getEntityOrException() instanceof LivingEntity)) throw NONE_CALLS.create();
        minds.call(e, on ? (LivingEntity) c.getSource().getEntityOrException() : null);
        return say(c, on ? "It is called" : "Nobody calls it");
    }

    private int tell(final CommandContext<CommandSourceStack> c, final boolean on) throws CommandSyntaxException {
        final Entity e = life(c).mob;
        final String word = StringArgumentType.getString(c, "word");
        minds.tell(e, word, on);
        return say(c, on ? "It was told \"" + word + "\"" : "It is no longer told \"" + word + "\"");
    }
}
