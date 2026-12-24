package dev.acemagex.nock.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.command.Describe;
import dev.acemagex.nock.stick.NockBlocks;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.nock.stick.StickPicks;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/** Nock's client half: the bow on a stick as it is drawn, the words beside it, and where a hand can take it. */
@Mod(value = Nock.MOD_ID, dist = Dist.CLIENT)
public final class NockClient {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    public NockClient(final IEventBus modBus) {
        final StickWords words = new StickWords();
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerBlockEntityRenderer(NockBlocks.STICK.get(), c -> new StickRenderer(words)));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(Nock.id("words"), (g, delta) -> guard("the bows' words", () -> words.screen(g))));
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, words::world);
        modBus.addListener(RegisterHeddleClientEvent.class, e -> e.scene(StickPicks.SCENE, new SceneListener() { }));
        StickEntity.clientTick = stick -> guard("a bow's picks", () -> StickScenes.tick(stick));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            guard("the bows' picks", StickScenes::tick);
            words.clear();
        });
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("nockc").then(Commands.literal("look").executes(c -> {
            final Component counts = Component.translatable("nock.command.client_counts", StickScenes.count(), StickRenderer.made());
            c.getSource().sendSuccess(() -> Describe.looked(Minecraft.getInstance().player, "client").append(". ").append(counts), false);
            return 1;
        }))));
    }

    private static void guard(final String what, final Runnable work) {
        try {
            work.run();
        } catch (final RuntimeException | LinkageError e) {
            if (FAILED.add(what)) LOG.error("Nock: {} failed (logged the first time only); the game goes on without it", what, e);
        }
    }
}
