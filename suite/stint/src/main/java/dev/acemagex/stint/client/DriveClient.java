package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.stint.api.client.ClientChoreography;
import dev.acemagex.stint.api.client.ClientProps;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.StepClient;
import dev.acemagex.stint.step.Drive;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Unit;

/**
 * {@code stint:drive}'s client half (docs/api-sketch-0.2.md, section 5.3): it draws nothing of its own (the props'
 * moves are in the props scene); from the one start message it plays the drive's sound at each prop as that prop
 * starts in, on the world's game time, skipping starts already past when the message arrived. Client only.
 */
public final class DriveClient implements StepClient<Unit> {

    public static final DriveClient INSTANCE = new DriveClient();

    private record Due(long at, Vec3 where, SoundEvent sound) { }

    /** Ticks late a prop's sound still plays (a start message arrives a tick or two after the server's game time). */
    static final int LATE = 3;

    private final List<Due> due = new ArrayList<>();

    private DriveClient() {
    }

    @Override
    public void choreography(final ClientChoreography c) {
        if (!Drive.CHOREOGRAPHY.equals(c.id()) || !c.params().contains("sound", Tag.TAG_STRING)) return;
        final ResourceLocation id = ResourceLocation.tryParse(c.params().getString("sound"));
        final SoundEvent sound = id == null ? null : BuiltInRegistries.SOUND_EVENT.getOptional(id).orElse(null);
        if (sound == null) return;
        final String step = c.params().getString("step");
        final int stagger = c.params().getInt("stagger");
        final var level = Minecraft.getInstance().level;
        if (level == null) return;
        final long now = level.getGameTime();
        int i = 0;
        for (final ClientStep s : c.record().steps()) {
            if (!s.id().equals(step)) continue;
            for (final PropLine l : ClientProps.of(s)) {
                final long at = Drive.startOf(c.start(), i++, stagger);
                if (at >= now - LATE) due.add(new Due(at, l.at() instanceof Anchor.Face f ? f.world() : Vec3.ZERO, sound));
            }
        }
    }

    /** Each client tick: the sounds whose time has come. */
    public void tick() {
        final var level = Minecraft.getInstance().level;
        if (level == null || due.isEmpty()) return;
        final long now = level.getGameTime();
        due.removeIf(d -> {
            if (d.at() > now) return false;
            level.playLocalSound(d.where().x, d.where().y, d.where().z, d.sound(), SoundSource.BLOCKS, 1F, 1F, false);
            return true;
        });
    }

    public void clear() {
        due.clear();
    }
}
