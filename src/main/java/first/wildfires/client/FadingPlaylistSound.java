package first.wildfires.client;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

public final class FadingPlaylistSound extends SimpleSoundInstance implements TickableSoundInstance {
    private static final int DURATION = 60;
    private int progress = 1;
    private boolean outgoing;

    public FadingPlaylistSound(SoundEvent event) {
        super(event.getLocation(), SoundSource.MUSIC, 1f / DURATION, 1f, SoundInstance.createUnseededRandom(),
                false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
    }

    public void fadeOut() {
        outgoing = true;
    }

    @Override public boolean isStopped() {
        return progress == 0;
    }

    @Override public void tick() {
        progress = outgoing ? Math.max(0, progress - 1) : Math.min(DURATION, progress + 1);
        volume = (float) progress / DURATION;
    }
}
