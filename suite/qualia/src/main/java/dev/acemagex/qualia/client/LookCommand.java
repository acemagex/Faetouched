package dev.acemagex.qualia.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import dev.acemagex.qualia.Qualia;
import dev.acemagex.qualia.look.FleeceColour;
import dev.acemagex.qualia.look.LookFile;
import dev.acemagex.qualia.look.LookIndex;
import dev.acemagex.qualia.look.LookPlan;
import dev.acemagex.qualia.look.RecolourCache;
import dev.acemagex.qualia.look.RecolourKey;
import dev.acemagex.qualia.mixin.QualiaMixinPlugin;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;

/**
 * {@code /qualia look}, a client command under {@code /qualia} since 0.9.1, was {@code /qualialook} (suite/qualia/docs/look-overlays-and-items.md):
 * {@code list}, {@code refused}, {@code status} and {@code at}, each returning a number as Qualia's commands do.
 */
final class LookCommand {

    private LookCommand() {
    }

    static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        // 0.9.1 (B-201): under /qualia, beside the server's tree (NeoForge runs a typed line on the client dispatcher first and
        // sends it on only when no client node takes it, and merges both trees for suggestions); /qualialook stays one release
        dispatcher.register(Commands.literal("qualia").then(Commands.literal("look")
                .then(Commands.literal("list").executes(LookCommand::list))
                .then(Commands.literal("refused").executes(LookCommand::refused))
                .then(Commands.literal("status").executes(LookCommand::status))
                .then(Commands.literal("at").executes(LookCommand::at))
                .then(Commands.literal("recipe").then(Commands.argument("recipe", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                        .executes(LookCommand::recipe)))));
        dispatcher.register(Commands.literal("qualialook")
                .executes(LookCommand::renamed)
                .then(Commands.argument("rest", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(LookCommand::renamed)));
    }

    /** The old name: says the new one and runs nothing (kept for one release). */
    private static int renamed(final CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendFailure(Component.literal("[qualia] /qualialook is now /qualia look (the old name is going away in the next release)"));
        return 0;
    }

    /** {@code /qualia look recipe <id>}: whether this client holds the recipe, and where the recipe viewer shows it. */
    private static int recipe(final CommandContext<CommandSourceStack> ctx) {
        final ResourceLocation id = ctx.getArgument("recipe", ResourceLocation.class);
        final var conn = Minecraft.getInstance().getConnection();
        final var held = conn == null ? java.util.Optional.<net.minecraft.world.item.crafting.RecipeHolder<?>>empty() : conn.getRecipeManager().byKey(id);
        fact(ctx, "on this client", held.map(h -> "yes, " + BuiltInRegistries.RECIPE_TYPE.getKey(h.value().getType()) + " by "
                + BuiltInRegistries.RECIPE_SERIALIZER.getKey(h.value().getSerializer())).orElse("no"));
        final var report = ViewerReport.hook;
        if (report == null) {
            fact(ctx, "recipe viewer", "no report (the plugin has not run, or recipe_viewer is off)");
        } else {
            try {
                for (final String line : report.apply(id)) say(ctx, line);
            } catch (final RuntimeException e) {
                fact(ctx, "recipe viewer", "the report failed: " + e);
            }
        }
        return held.isPresent() ? 1 : 0;
    }

    private static void say(final CommandContext<CommandSourceStack> ctx, final String text) {
        ctx.getSource().sendSystemMessage(Component.literal(text));
    }

    private static int list(final CommandContext<CommandSourceStack> ctx) {
        final List<LookFile> files = ClientLook.index().files();
        say(ctx, "Qualia: " + files.size() + " look files bound");
        for (final LookFile f : files) say(ctx, "  " + f.id() + ": " + f.quale() + " on " + names(f));
        return files.size();
    }

    private static String names(final LookFile f) {
        final String types = f.types().stream().map(ResourceLocation::toString).collect(Collectors.joining(", "));
        final String tags = f.tags().stream().map(t -> "#" + t).collect(Collectors.joining(", "));
        return types.isEmpty() ? tags : tags.isEmpty() ? types : types + ", " + tags;
    }

    private static int refused(final CommandContext<CommandSourceStack> ctx) {
        final Map<ResourceLocation, String> refused = ClientLook.index().refused();
        // before the first bind, the reload's own refusals are not in the index yet
        say(ctx, "Qualia: " + refused.size() + " look files refused" + (refused.isEmpty() && ClientLook.resourceRefusals() > 0
                ? " (" + ClientLook.resourceRefusals() + " at the last resource reload; join a world to see them)" : ""));
        for (final String why : refused.values()) say(ctx, "  " + why);
        return refused.size();
    }

    /** One fact on a line of its own, with a plain label (the author could not find "released" in a long line). */
    private static void fact(final CommandContext<CommandSourceStack> ctx, final String label, final Object value) {
        say(ctx, "  " + label + ": " + value);
    }

    private static int status(final CommandContext<CommandSourceStack> ctx) {
        say(ctx, "Qualia look status");
        say(ctx, " Settings (config/qualia-client.toml):");
        for (final String[] s : ClientConfig.settings()) fact(ctx, s[0], s[1]);
        say(ctx, " Mixins:");
        fact(ctx, "mixins at game start", (QualiaMixinPlugin.enabled() ? "on" : "off") + " (" + QualiaMixinPlugin.why() + ")");
        fact(ctx, "mixins applied", QualiaMixinPlugin.applied());
        fact(ctx, "tint handler has run", yes(ClientLook.tintRan));
        fact(ctx, "recolour handler has run", yes(ClientLook.recolourRan));
        fact(ctx, "glow handler has run", yes(ClientLook.glowRan));
        fact(ctx, "glow colour handler has run", yes(ClientLook.colourRan));
        fact(ctx, "fleece handler has run", yes(ClientLook.fleeceRan));
        final RecolourCache<RecolourKey, ResourceLocation> cache = RecolourTextures.cache();
        say(ctx, " Recoloured textures:");
        fact(ctx, "recoloured textures held now", cache.held() + " of " + RecolourCache.MAX_ENTRIES);
        fact(ctx, "recoloured pixels held now", cache.pixels() + " of " + RecolourCache.MAX_PIXELS);
        fact(ctx, "recoloured textures made since the game started", cache.made());
        fact(ctx, "recoloured textures released since the game started", cache.released());
        fact(ctx, "recolours deferred by the budget since the game started", cache.deferred());
        fact(ctx, "slowest recolour", RecolourTextures.slowest().isEmpty() ? "none yet" : RecolourTextures.slowest());
        for (final Map.Entry<RecolourKey, String> f : cache.failed().entrySet()) fact(ctx, "recolour failed", f.getKey().source() + " (" + f.getKey().describe() + "): " + f.getValue());
        say(ctx, " Drawn since the last resource reload:");
        fact(ctx, "recoloured texture", yes(ClientLook.drewRecolour));
        fact(ctx, "tint by the wrap", yes(ClientLook.drewTint));
        fact(ctx, "overlay", yes(ClientLook.drewOverlay));
        fact(ctx, "client glow", yes(ClientLook.drewGlow));
        fact(ctx, "particles", yes(ClientLook.spawnedParticles));
        fact(ctx, "name tag", yes(ClientLook.showedName));
        fact(ctx, "fleece", yes(ClientLook.drewFleece));
        say(ctx, " Off after a failure this session:");
        boolean any = false;
        if (ClientLook.tintOff()) { fact(ctx, "off", "the tint"); any = true; }
        if (ClientLook.recolourOff()) { fact(ctx, "off", "recolouring"); any = true; }
        if (ClientLook.glowOff()) { fact(ctx, "off", "the client glow"); any = true; }
        if (ClientLook.fleeceOff()) { fact(ctx, "off", "the fleece"); any = true; }
        for (final EntityType<?> t : ClientLook.layersOff()) { fact(ctx, "off", "the look layer on " + BuiltInRegistries.ENTITY_TYPE.getKey(t)); any = true; }
        for (final ResourceLocation f : ClientLook.particlesOff()) { fact(ctx, "off", "the particles of " + f); any = true; }
        if (!any) fact(ctx, "off", "nothing");
        final LookIndex<EntityType<?>> index = ClientLook.index();
        say(ctx, " Look files:");
        fact(ctx, "look files bound", index.files().size());
        fact(ctx, "look files refused", index.refused().size());
        return index.files().size();
    }

    private static String yes(final boolean b) {
        return b ? "yes" : "no";
    }

    private static String said(final LookFile.Fleece f) {
        final FleeceColour c = f.colour();
        return f.texture().map(ResourceLocation::toString).orElse("the game's texture")
                + (c.equals(FleeceColour.SAME) ? "" : ", paler by " + c.paler() + ", lighter by " + c.lighter() + ", richer by " + c.richer() + ", warmer by " + c.warmer())
                + (f.thicker() > 0 ? ", thicker by " + f.thicker() + " pixels" : "");
    }

    /** Why a look file's fleece isn't drawn on the entity, or null. */
    private static String fleeceUnseen(final Entity e) {
        if (!(e instanceof Sheep sheep)) return "only sheep have the game's wool layer";
        if (sheep.isSheared()) return "it is shorn";
        if (!ClientConfig.fleece()) return "fleece = false or look = false";
        if (ClientLook.fleeceOff()) return "off after a failure, see /qualia look status";
        return ClientLook.fleeceRan ? null : "no wool layer has asked yet: mixins = false, or the injector was not applied";
    }

    private static int at(final CommandContext<CommandSourceStack> ctx) {
        final Minecraft mc = Minecraft.getInstance();
        final Entity e = mc.crosshairPickEntity;
        if (e == null) {
            say(ctx, "Qualia: no entity under the crosshair");
            return 0;
        }
        final ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        final List<LookFile> files = ClientLook.index().forType(e.getType());
        if (files.isEmpty()) {
            say(ctx, "Qualia: no look file names " + type);
            return 0;
        }
        say(ctx, "Qualia: " + type + " (" + e.getId() + "), files: " + files.stream().map(f -> f.id().toString()).collect(Collectors.joining(", ")));
        final LookPlan.Plan plan = LookPlan.plan(files, ClientLook.qualia(), Qualia.core().entities().get(e));
        say(ctx, "  holds: multiply " + (plan.tintWanted() ? String.format("#%06X", plan.tint()) : "none")
                + ", texture mode " + plan.texture().map(t -> t.mode().id).orElse("none")
                + ", overlays " + plan.overlays().size() + ", glow " + (plan.glow().isPresent() ? plan.glow().get().rgb().isPresent()
                        ? String.format("#%06X", plan.glow().get().rgb().getAsInt()) : "(the game's colour)" : "none")
                + ", particles " + plan.particles().size() + ", name " + (plan.name().isPresent() ? plan.name().get().text().getString() : "none"));
        if (files.stream().anyMatch(f -> !f.fleeces().isEmpty())) {
            final LookFile.Fleece fleece = LookPlan.fleece(files, ClientLook.qualia(), Qualia.core().entities().get(e));
            final String unseen = fleeceUnseen(e);
            say(ctx, "  fleece: " + (fleece == null ? "the game's own" : said(fleece)) + (unseen == null ? "" : " (not drawn: " + unseen + ")"));
        }
        // the one texture the plan asks for (suite/qualia/docs/look-tints.md), and its stand-in by the colour route
        final RecolourKey key = plan.key(ResourceLocation.fromNamespaceAndPath("qualia", "texture"));
        final ClientLook.Route tr = ClientLook.textureRoute();
        final boolean texRecent = tr != null && tr.entityId() == e.getId() && ClientLook.currentFrame() - tr.frame() <= 2;
        if (key != null) {
            final LookPlan.Multiply standIn = plan.multiply(false);
            final String sIn = standIn == null ? "no stand-in (the entry has no colour)" : String.format("stand-in by the colour route #%06X", standIn.rgb());
            if (texRecent) say(ctx, "  texture: " + tr.how() + "; " + sIn);
            else if (!ClientLook.recolourAllowed()) say(ctx, "  texture: " + key.describe() + ", not recoloured: tint = false, recolour = false or look = false, or off after a failure; " + sIn);
            else say(ctx, "  texture: " + key.describe() + ", not recoloured: its renderer did not ask LivingEntityRenderer.getRenderType this frame; " + sIn);
        }
        final ClientLook.Route r = ClientLook.route();
        if (r != null && r.entityId() == e.getId() && ClientLook.currentFrame() - r.frame() <= 2) {
            say(ctx, "  tint in the last frame: " + r.how());
        } else if (texRecent || recent(ClientLook.swapSeen(), e)) {
            // the swap ran (whether or not it recoloured: recolour = false, tint = false) and the wrap did not
            if (ClientLook.tintOff()) say(ctx, "  tint in the last frame: the wrap did not run: it is off after a failure (see /qualia look status)");
            else say(ctx, "  tint in the last frame: the wrap did not run: its renderer skips the wrapped call, or the wrap's injector was not applied (the injector, when /qualia look status says tint handler has run: no)");
        } else {
            final EntityRenderer<? super Entity> renderer = mc.getEntityRenderDispatcher().getRenderer(e);
            final String name = renderer.getClass().getName();
            if (!(renderer instanceof LivingEntityRenderer<?, ?>)) say(ctx, "  not reached: its renderer is not a LivingEntityRenderer (" + name + ")");
            else if (!ClientConfig.look()) say(ctx, "  not drawn: look = false in config/qualia-client.toml");
            else say(ctx, "  not reached: its renderer (" + name + ") made neither hook's call in the last frames");
        }
        return files.size();
    }

    /** Whether a route was recorded for this entity in the last two frames. */
    private static boolean recent(final ClientLook.Route r, final Entity e) {
        return r != null && r.entityId() == e.getId() && ClientLook.currentFrame() - r.frame() <= 2;
    }
}
