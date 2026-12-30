package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.data.Look;
import dev.acemagex.cantrip.staff.CantripItems;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** {@code cantrip:wind_up} (0.14.0): what shows a spell being wound up at its caster's hand, and nothing more. The casting takes
 *  it away when the spell is cast, let go or broken off; each client keeps it at the hand it sees and shows its spell's look,
 *  but for the caster's own, which drew one at the press. Never saved. */
public final class WindUp extends Entity {

    private static final EntityDataAccessor<Optional<UUID>> CASTER = SynchedEntityData.defineId(WindUp.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> SPELL = SynchedEntityData.defineId(WindUp.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> GEM = SynchedEntityData.defineId(WindUp.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WOOD = SynchedEntityData.defineId(WindUp.class, EntityDataSerializers.INT);
    /** How long the spell takes, so that an effect grows over just that. */
    private static final EntityDataAccessor<Integer> TICKS = SynchedEntityData.defineId(WindUp.class, EntityDataSerializers.INT);

    /** Client: whether the client itself drew it at a press. */
    private boolean drawn;
    private boolean shown;

    public WindUp(final EntityType<? extends WindUp> type, final Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Client: the caster's own, from the press on; the server knows nothing of it. */
    public static WindUp drawn(final Player by, final ResourceLocation spell, final Shows.Hues hues, final int ticks) {
        final WindUp w = new WindUp(CantripEntities.WIND_UP.get(), by.level());
        w.drawn = true;
        w.show(by, spell, hues, ticks);
        return w;
    }

    void show(final Player by, final ResourceLocation spell, final Shows.Hues hues, final int ticks) {
        entityData.set(CASTER, Optional.of(by.getUUID()));
        entityData.set(SPELL, spell.toString());
        entityData.set(GEM, hues.gem());
        entityData.set(WOOD, hues.wood());
        entityData.set(TICKS, ticks);
        follow(by);
    }

    /** Whose it is; none for one that nobody's casting made. */
    public Optional<UUID> caster() {
        return entityData.get(CASTER);
    }

    public ResourceLocation spell() {
        return ResourceLocation.parse(entityData.get(SPELL));
    }

    public Shows.Hues hues() {
        return new Shows.Hues(entityData.get(GEM), entityData.get(WOOD));
    }

    public int ticks() {
        return entityData.get(TICKS);
    }

    private void follow(final Player by) {
        setPos(Shows.hand(Shows.size(by), by.getEyePosition(), by.getLookAngle()));
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.Builder b) {
        b.define(CASTER, Optional.empty());
        b.define(SPELL, "");
        b.define(GEM, 0xFFFFFF);
        b.define(WOOD, 0);
        b.define(TICKS, 1);
    }

    /** Nothing of the game's own tick: it would splash at a hand that dips into water. */
    @Override
    public void tick() {
        final Optional<Player> by = caster().map(level()::getPlayerByUUID);
        by.ifPresent(this::follow);
        if (!level().isClientSide) {
            if (by.isEmpty()) discard();
            return;
        }
        if (shown) return;
        shown = true;
        if (drawn || by.filter(Player::isLocalPlayer).isEmpty()) Shows.follow(this, CantripItems.sentParts().look(spell()).cue(Look.Moment.CHARGE), hues(), Shows.size(by.orElse(null)), ticks());
    }

    @Override
    protected void readAdditionalSaveData(final CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(final CompoundTag tag) {
    }
}
