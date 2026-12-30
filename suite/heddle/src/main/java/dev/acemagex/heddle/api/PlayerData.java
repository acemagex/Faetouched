package dev.acemagex.heddle.api;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * A value kept on each player: saved with the player under a whole-number format with its migrations, optionally kept
 * through death, sent to that player only (never to anyone else), and replaced whole, never changed in place. A thin,
 * typed definition over NeoForge's data attachments, adding what they lack: the format number, the whole-value rule
 * and listeners on the client ({@code PlayerDataClient} in {@code api.client}).
 *
 * <p>Build one in a static field and register it in your mod's own {@code DeferredRegister} for
 * {@code NeoForgeRegistries.ATTACHMENT_TYPES}, which also names it:
 *
 * <pre>{@code
 * public static final PlayerData<State> STATE = PlayerData.builder(State.CODEC, State.STREAM_CODEC, State::empty)
 *         .format(2).migrate(1, old -> old.set("charge", old.createDouble(0))).keepOnDeath()
 *         .register(ATTACHMENTS, "state");
 * }</pre>
 *
 * <p><b>Saved form:</b> {@code {format: <n>, value: <the codec's form>}} as NBT. A value saved in a newer format than
 * this one is refused with a log line and the player starts with the empty value; an older one is lifted step by step
 * through the {@code migrate} functions (format {@code from} to {@code from + 1}) and then read; one with no path is
 * refused the same way. It is saved again in the current format.
 *
 * <p><b>Sent:</b> through NeoForge's attachment sync, to the player only, on every {@link #set} and on login, respawn
 * and a change of dimension. So never write a value every tick: write times to count from (the player's clock,
 * {@code HeddleApi.activities()}), and keep values small.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/player-data.md). A final class: Heddle's own.
 */
public final class PlayerData<T> {

    private static final Logger LOG = LogUtils.getLogger();
    private static volatile BiConsumer<PlayerData<?>, Object> clientHook;

    private final ResourceLocation id;
    private final Codec<T> saved;
    private final StreamCodec<? super RegistryFriendlyByteBuf, T> sent;
    private final Supplier<T> empty;
    private final int format;
    private final Map<Integer, UnaryOperator<Dynamic<?>>> migrations;
    private final Supplier<AttachmentType<T>> type;

    /** Every registered PlayerData by its ID, for Heddle's script binding (Heddle.playerData). */
    private static final Map<ResourceLocation, PlayerData<?>> BY_ID = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * A registered PlayerData by its ID. Heddle's script binding only: refuses any caller outside Heddle's module and
     * {@code dev.acemagex.heddle.script} (a mod holds its own definitions, never another mod's).
     */
    @org.jetbrains.annotations.ApiStatus.Internal
    public static Optional<PlayerData<?>> byId(final ResourceLocation id) {
        scriptBindingOnly(StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass(), "byId");
        return Optional.ofNullable(BY_ID.get(id));
    }

    /** The player's value in its saved form, as JSON (registry-aware). Heddle's script binding only, as {@link #byId}. */
    @org.jetbrains.annotations.ApiStatus.Internal
    public com.google.gson.JsonElement toJson(final Player player) {
        scriptBindingOnly(StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass(), "toJson");
        final T value = get(player);
        return saved.encodeStart(net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, player.registryAccess()), value)
                .getOrThrow(msg -> new IllegalStateException(id + " could not be written as JSON: " + msg));
    }

    private static void scriptBindingOnly(final Class<?> caller, final String what) {
        if (caller.getModule() != PlayerData.class.getModule() || !caller.getPackageName().equals("dev.acemagex.heddle.script")) {
            throw new IllegalStateException("PlayerData." + what + " is Heddle's own (its script binding)");
        }
    }

    private PlayerData(final Builder<T> b, final DeferredRegister<AttachmentType<?>> register, final String name) {
        this.id = ResourceLocation.fromNamespaceAndPath(register.getNamespace(), name);
        this.saved = b.saved;
        this.sent = b.sent;
        this.empty = b.empty;
        this.format = b.format;
        this.migrations = Map.copyOf(b.migrations);
        final boolean keepOnDeath = b.keepOnDeath;
        this.type = register.register(name, () -> {
            final AttachmentType.Builder<T> t = AttachmentType.builder(empty).serialize(new Serializer()).sync(new Sync());
            if (keepOnDeath) t.copyOnDeath();
            return t.build();
        });
        // listed once every field is set (a second definition under one ID throws, as its DeferredRegister would)
        if (BY_ID.putIfAbsent(this.id, this) != null) throw new IllegalStateException("Heddle: a second PlayerData " + this.id);
    }

    /** A definition with no attachment behind it, for plain tests of the saved form. */
    private PlayerData(final Builder<T> b, final ResourceLocation id) {
        this.id = id;
        this.saved = b.saved;
        this.sent = b.sent;
        this.empty = b.empty;
        this.format = b.format;
        this.migrations = Map.copyOf(b.migrations);
        this.type = () -> {
            throw new IllegalStateException(id + " has no attachment (a test definition)");
        };
    }

    /** For Heddle's plain tests: the saved form without registering an attachment. */
    static <T> PlayerData<T> unregistered(final Builder<T> b, final ResourceLocation id) {
        b.checkMigrations();
        return new PlayerData<>(b, id);
    }

    /** Starts a definition: how a value is saved, how it is sent, and the value a player starts with. */
    public static <T> Builder<T> builder(final Codec<T> saved, final StreamCodec<? super RegistryFriendlyByteBuf, T> sent, final Supplier<T> empty) {
        return new Builder<>(saved, sent, empty);
    }

    /** The attachment's ID: the register's namespace and the name it was registered under. */
    public ResourceLocation id() {
        return id;
    }

    /** The format values are saved in now. */
    public int format() {
        return format;
    }

    /** Either side: the player's value (on a client, the copy the server last sent). Never null. */
    public T get(final Player player) {
        return player.getData(type.get());
    }

    /** Server: replaces the value whole and sends it to the player. */
    public void set(final ServerPlayer player, final T value) {
        player.setData(type.get(), Objects.requireNonNull(value, "value"));
    }

    /** Server: gets the value, changes a copy, and sets it, sending it only if the new value differs ({@code equals}). */
    public void update(final ServerPlayer player, final UnaryOperator<T> change) {
        final T before = get(player);
        final T after = Objects.requireNonNull(change.apply(before), "the changed value");
        if (!after.equals(before)) set(player, after);
    }

    @Override
    public String toString() {
        return "PlayerData[" + id + ", format " + format + "]";
    }

    /** Heddle's client side tells its listeners through this; called by Heddle only. */
    @ApiStatus.Internal
    public static synchronized void installClientHook(final BiConsumer<PlayerData<?>, Object> hook) {
        final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
        if (caller.getModule() != PlayerData.class.getModule() || !caller.getPackageName().equals("dev.acemagex.heddle.client")) {
            throw new IllegalStateException("PlayerData.installClientHook is Heddle's own");
        }
        if (clientHook != null) throw new IllegalStateException("PlayerData's client hook is already installed");
        clientHook = Objects.requireNonNull(hook, "hook");
    }

    // ---------- the saved form ----------

    /** The saved form of a value. */
    Tag write(final T value, @Nullable final HolderLookup.Provider registries) {
        final DynamicOps<Tag> ops = ops(registries);
        final CompoundTag tag = new CompoundTag();
        tag.putInt("format", format);
        tag.put("value", saved.encodeStart(ops, value).getOrThrow(m -> new IllegalStateException(id + ": " + m)));
        return tag;
    }

    /**
     * The saved form of a value, or null when its own codec cannot write it (logged): the value is then left out of a save,
     * and starts empty on a new player. NeoForge copies a value to the respawned player by writing it, with nothing to
     * catch a throw there, which would stop the respawn.
     */
    @Nullable
    Tag writeOrNull(final T value, @Nullable final HolderLookup.Provider registries) {
        try {
            return write(value, registries);
        } catch (final RuntimeException e) {
            LOG.error("Heddle: {} could not be written; it is left out", id, e);
            return null;
        }
    }

    /** Reads a saved form: lifts an older format through the migrations; refuses a newer one, or one with no path. */
    DataResult<T> read(final Tag tag, @Nullable final HolderLookup.Provider registries) {
        if (!(tag instanceof CompoundTag c) || !c.contains("format", Tag.TAG_ANY_NUMERIC) || !c.contains("value")) {
            return DataResult.error(() -> "not a saved " + id + " (no format or value)");
        }
        final int found = c.getInt("format");
        if (found > format) return DataResult.error(() -> "saved in format " + found + ", newer than this version reads (" + format + ")");
        if (found < 1) return DataResult.error(() -> "saved in format " + found + ", which no version writes");
        final DynamicOps<Tag> ops = ops(registries);
        Dynamic<?> value = new Dynamic<>(ops, c.get("value"));
        for (int f = found; f < format; f++) {
            final UnaryOperator<Dynamic<?>> step = migrations.get(f);
            if (step == null) {
                final int at = f;
                return DataResult.error(() -> "saved in format " + found + ", and no migration lifts format " + at);
            }
            value = Objects.requireNonNull(step.apply(value), "a migration's result");
        }
        return saved.parse(value.convert(ops));
    }

    private static DynamicOps<Tag> ops(@Nullable final HolderLookup.Provider registries) {
        return registries == null ? NbtOps.INSTANCE : registries.createSerializationContext(NbtOps.INSTANCE);
    }

    private final class Serializer implements IAttachmentSerializer<Tag, T> {
        @Override
        public T read(final IAttachmentHolder holder, final Tag tag, final HolderLookup.Provider provider) {
            return PlayerData.this.read(tag, provider).resultOrPartial(m -> LOG.error("Heddle: {} could not be read ({}); it starts empty", id, m))
                    .orElseGet(empty);
        }

        @Override
        @Nullable
        public Tag write(final T attachment, final HolderLookup.Provider provider) {
            return PlayerData.this.writeOrNull(attachment, provider);
        }
    }

    /** To the holder only; on the client, tells Heddle's listeners the value read. */
    private final class Sync implements AttachmentSyncHandler<T> {
        @Override
        public boolean sendToPlayer(final IAttachmentHolder holder, final ServerPlayer to) {
            return holder == to;
        }

        @Override
        public void write(final RegistryFriendlyByteBuf buf, final T attachment, final boolean initialSync) {
            sent.encode(buf, attachment);
        }

        @Override
        public T read(final IAttachmentHolder holder, final RegistryFriendlyByteBuf buf, @Nullable final T previousValue) {
            final T value = sent.decode(buf);
            final BiConsumer<PlayerData<?>, Object> hook = clientHook;
            if (hook != null) hook.accept(PlayerData.this, value);
            return value;
        }
    }

    /** A definition being built. */
    public static final class Builder<T> {
        private final Codec<T> saved;
        private final StreamCodec<? super RegistryFriendlyByteBuf, T> sent;
        private final Supplier<T> empty;
        private int format = 1;
        private final Map<Integer, UnaryOperator<Dynamic<?>>> migrations = new TreeMap<>();
        private boolean keepOnDeath;

        private Builder(final Codec<T> saved, final StreamCodec<? super RegistryFriendlyByteBuf, T> sent, final Supplier<T> empty) {
            this.saved = Objects.requireNonNull(saved, "saved");
            this.sent = Objects.requireNonNull(sent, "sent");
            this.empty = Objects.requireNonNull(empty, "empty");
        }

        /** The format values are saved in now; default 1. */
        public Builder<T> format(final int format) {
            if (format < 1) throw new IllegalArgumentException("a format is a whole number from 1, not " + format);
            this.format = format;
            return this;
        }

        /** How a value saved in format {@code from} is lifted to {@code from + 1}, over its saved form. */
        public Builder<T> migrate(final int from, final UnaryOperator<Dynamic<?>> toNext) {
            if (from < 1) throw new IllegalArgumentException("a migration lifts a format from 1, not " + from);
            if (migrations.putIfAbsent(from, Objects.requireNonNull(toNext, "toNext")) != null) {
                throw new IllegalArgumentException("a second migration from format " + from);
            }
            return this;
        }

        /** Keep the value when the player dies (it is always kept through a change of dimension and a return from the End). */
        public Builder<T> keepOnDeath() {
            this.keepOnDeath = true;
            return this;
        }

        /** Registers the attachment type in the mod's register under this name, and returns the definition. */
        public PlayerData<T> register(final DeferredRegister<AttachmentType<?>> register, final String name) {
            Objects.requireNonNull(register, "register");
            Objects.requireNonNull(name, "name");
            checkMigrations();
            return new PlayerData<>(this, register, name);
        }

        private void checkMigrations() {
            for (final int from : migrations.keySet()) {
                if (from >= format) throw new IllegalArgumentException("a migration from format " + from + ", which is not older than the format " + format);
            }
        }
    }
}
