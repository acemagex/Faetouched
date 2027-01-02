package dev.acemagex.anneal.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.anneal.Anneal;
import dev.acemagex.anneal.command.Describe;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceItem;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.station.AnnealBlocks;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.Cues;
import dev.acemagex.anneal.strike.PlatePicks;
import dev.acemagex.heddle.api.BodySize;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.slf4j.Logger;

/** Anneal's client half: how a piece is drawn, and what a hot one gives off in the player's own hands. */
@Mod(value = Anneal.MOD_ID, dist = Dist.CLIENT)
public final class AnnealClient {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
    private static final int[] SEEN = {Cues.NONE, Cues.NONE};
    private static PieceDrawer drawer;

    public AnnealClient(final IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerBlockEntityRenderer(AnnealBlocks.HEARTH.get(), c -> new StationRenderer<>(drawer()));
            e.registerBlockEntityRenderer(AnnealBlocks.ANVIL.get(), c -> new StationRenderer<>(drawer()));
            e.registerBlockEntityRenderer(AnnealBlocks.TROUGH.get(), c -> new TroughRenderer(drawer()));
            e.registerBlockEntityRenderer(AnnealBlocks.BLOOMERY_ENTITY.get(), c -> new BloomeryRenderer(drawer()));
        });
        modBus.addListener(RegisterClientExtensionsEvent.class, e -> e.registerItem(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return drawer();
            }
        }, AnnealItems.PIECE.get()));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> guard("a hot piece in the hand", AnnealClient::tick));
        modBus.addListener(RegisterHeddleClientEvent.class, e -> e.scene(PlatePicks.ID, Plates.INSTANCE));
        AnvilEntity.onPlate = anvil -> guard("a plate on an anvil", () -> Plates.INSTANCE.ticked(anvil));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> guard("the plates near by", Plates.INSTANCE::afterTick));
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> guard("turning a plate", Plates.INSTANCE::frame));
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, e -> {
            final ItemStack stack = e.getItemStack();
            final Definitions<Item> defs = AnnealData.client();
            defs.ofBlank(stack.getItem()).map(id -> defs.works().get(id)).filter(work -> defs.next(work).isPresent()).ifPresent(work -> e.getToolTip().add(PieceItem.goesOn(work)));
            if (defs.forks(stack.getItem())) e.getToolTip().add(PieceItem.byPattern());
            if (defs.isPattern(stack.getItem())) e.getToolTip().add(Component.translatable("anneal.pattern.use").withStyle(ChatFormatting.GRAY));
            final int purity = AnnealItems.purity(stack);
            final Optional<Double> best = AnnealItems.bestOfBlank(defs, stack).filter(b -> b < 1);
            // a blank of metal that no bloomery made says so too: its smith is to know before the work, not after it
            if (best.isEmpty() && !stack.has(AnnealItems.PURITY.get())) return;
            e.getToolTip().add(best.map(b -> Component.translatable("anneal.purity.best", purity, Reading.percent(b)))
                    .orElseGet(() -> Component.translatable("anneal.purity", purity)).withStyle(ChatFormatting.GRAY));
        });
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> guard("/annealc", () -> e.getDispatcher().register(Commands.literal("annealc")
                .then(Commands.literal("look").executes(c -> {
                    final Minecraft mc = Minecraft.getInstance();
                    c.getSource().sendSuccess(() -> Describe.looked(mc.player, "client"), false);
                    return 1;
                })))));
    }

    private static PieceDrawer drawer() {
        if (drawer == null) drawer = new PieceDrawer();
        return drawer;
    }

    /** A piece carried in either hand sounds and sparks as one on a station does, so its heat is heard with the eyes elsewhere. */
    private static void tick() {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused()) return;
        for (final InteractionHand hand : InteractionHand.values()) {
            final Optional<Reading> r = Reading.inAir(AnnealData.client(), player.getItemInHand(hand), mc.level.getGameTime());
            final Vec3 look = player.getLookAngle();
            final double size = BodySize.length(BodySize.of(player));
            final Vec3 at = player.getEyePosition().add(look.scale(0.8 * size)).add(0, -0.35 * size, 0);
            SEEN[hand.ordinal()] = Cues.tick(mc.level, at, size, r, SEEN[hand.ordinal()]);
        }
    }

    private static void guard(final String what, final Runnable work) {
        try {
            work.run();
        } catch (final RuntimeException | LinkageError e) {
            if (FAILED.add(what)) LOG.error("Anneal: {} failed (logged the first time only); the game goes on without it", what, e);
        }
    }
}
