package dev.acemagex.instinct.world;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** {@code /instinct}, for operators: what a creature thinks, its log, what the minds cost, telling one a word, having one come up out of the ground, and which one guards its land. */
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
                .then(Commands.literal("guard")
                        .then(Commands.literal("set").then(Commands.argument("creature", EntityArgument.entity()).executes(this::guard)))
                        .then(Commands.literal("free").executes(this::free).then(Commands.literal("all").executes(this::freeAll)))
                        .then(Commands.literal("judge").then(file().executes(c -> judge(c, false))))
                        .then(Commands.literal("place").then(file().executes(c -> judge(c, true))))
                        .then(Commands.literal("list").executes(this::guardians)))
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

    /** Makes it a guardian: from then on nobody may change its area while it lives. */
    private int guard(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Life life = life(c);
        final String why = minds.lock.guards(life);
        if (why != null) {
            c.getSource().sendFailure(Component.literal("It can't be a guardian: " + why));
            return 0;
        }
        return say(c, "It guards " + Guardians.of(life.level()).by(life.mob.getUUID()).say() + ", until it is beaten or `/instinct guard free` is given in there");
    }

    /** A guardian file, by its name without the end: faetouched:leshy. */
    private RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> file() {
        return Commands.argument("file", ResourceLocationArgument.id()).suggests((c, b) -> SharedSuggestionProvider.suggestResource(minds.trees.haunts().stream().map(Trees.Haunted::name), b));
    }

    /** Whether a guardian of that file would do right there, with all that is against it; and puts it there if nothing is. It takes a while, and they are told then. */
    private int judge(final CommandContext<CommandSourceStack> c, final boolean puts) {
        final CommandSourceStack who = c.getSource();
        final ResourceLocation name = ResourceLocationArgument.getId(c, "file");
        final Trees.Haunted by = minds.trees.haunts().stream().filter(h -> h.name().equals(name)).findFirst().orElse(null);
        if (by == null) {
            who.sendFailure(Component.literal("There is no guardian file " + name));
            return 0;
        }
        final ServerLevel level = who.getLevel();
        final BlockPos at = BlockPos.containing(who.getPosition());
        final Places places = Places.of(level);
        places.ask(new Judging(level, by, minds.trees.of(by), minds.finder, at.getX(), at.getZ(), true), done -> {
            final StringBuilder out = new StringBuilder();
            for (final String s : done.says) out.append("\n- ").append(s);
            final String why = puts && done.against.isEmpty() ? places.puts(level, done) : null;
            if (why != null) done.against.add(why);
            if (done.against.isEmpty()) {
                who.sendSuccess(() -> Component.literal((puts ? "It guards this land from now on:" : "A good place:") + out), false);
            } else {
                for (final String s : done.against) out.append("\n- against it: ").append(s);
                who.sendFailure(Component.literal("No place for a guardian:" + out));
            }
        });
        return say(c, "Looking at the land here");
    }

    /** Frees the land in which the command is given, for good. */
    private int free(final CommandContext<CommandSourceStack> c) {
        final Guarded here = Guardians.of(c.getSource().getLevel()).whose(c.getSource().getPosition());
        if (here == null) {
            c.getSource().sendFailure(Component.literal("No guardian's land here: `/instinct guard list` names them"));
            return 0;
        }
        final boolean lives = minds.lock.free(c.getSource().getLevel(), here, "by command");
        return say(c, "Free for good: " + here.say() + (lives ? "" : "; its guardian was not in the world, and is gone with it"));
    }

    private int freeAll(final CommandContext<CommandSourceStack> c) {
        final List<Guarded> all = List.copyOf(Guardians.of(c.getSource().getLevel()).all());
        int gone = 0;
        for (final Guarded g : all) if (!minds.lock.free(c.getSource().getLevel(), g, "by command")) gone++;
        say(c, "Free for good: the land of " + all.size() + " in this world" + (gone == 0 ? "" : "; " + gone + " of the guardians were not in the world, and are gone with it"));
        return all.size();
    }

    private int guardians(final CommandContext<CommandSourceStack> c) {
        final var all = Guardians.of(c.getSource().getLevel()).all();
        say(c, all.isEmpty() ? "No guardian in this world" : all.stream().map(g -> g.say() + ": " + g.is()).collect(Collectors.joining(String.valueOf((char) 10))));
        say(c, Places.of(c.getSource().getLevel()).say());
        return all.size();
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
