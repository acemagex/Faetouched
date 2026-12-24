package dev.acemagex.effluvia.world;

import dev.acemagex.effluvia.data.DefinitionReader;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.FileText;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.SyncChannel;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * The server's data files on its clients, for what they show of gas. Heddle sends them on joining and after a reload, before
 * the recipes and tags, so a recipe viewer that waits for those finds them there.
 */
public final class SharedData {

    /** The most Heddle sends. */
    private static final int MOST = 1_000_000;
    public static final StreamCodec<ByteBuf, String> CODEC = ByteBufCodecs.stringUtf8(MOST);

    private static volatile Definitions client = Definitions.EMPTY;

    private SharedData() {
    }

    public static void register(final RegisterHeddleEvent e) {
        final SyncChannel<String> channel = e.syncChannel(ResourceLocation.fromNamespaceAndPath("effluvia", "data"), CODEC, server -> GasData.text());
        channel.onClientUpdate(text -> client = shown(text));
        channel.onClientCleared(() -> client = Definitions.EMPTY);
    }

    /** What the server this client is on runs; nothing on a dedicated server or outside a world. */
    public static Definitions client() {
        return client;
    }

    /** What a client shows of what the server sent: the gases that server runs, and the reactions that name no other. */
    public static Definitions shown(final String text) {
        return read(text).only(GasService::runs);
    }

    /** Reads what the server sent. It has checked every name, those of its damage types too, which are not looked up here. */
    public static Definitions read(final String text) {
        return DefinitionReader.read(FileText.read(text), Map.of(), new RegistryNames(null)).definitions();
    }
}
