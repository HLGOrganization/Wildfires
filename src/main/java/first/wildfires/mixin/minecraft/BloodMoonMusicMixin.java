package first.wildfires.mixin.minecraft;

import first.wildfires.Wildfires;
import first.wildfires.api.celestial.CelestialApi;
import first.wildfires.api.celestial.CelestialEventState;
import first.wildfires.celestial.BloodMoonNight;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MusicManager.class)
public abstract class BloodMoonMusicMixin {
    @Unique private static final ResourceLocation WILDFIRES_BLOOD_MOON_PLAYLIST = Wildfires.rl("music.blood_moon");
    @Unique private static final Music WILDFIRES_BLOOD_MOON_MUSIC = new Music(
            Holder.direct(SoundEvent.createVariableRangeEvent(WILDFIRES_BLOOD_MOON_PLAYLIST)), 0, 0, true);

    @ModifyVariable(method = "tick", at = @At("STORE"), index = 1)
    private Music wildfires$selectBloodMoonPlaylist(Music normalMusic) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level != null && level.dimension() == Level.OVERWORLD && minecraft.player != null) {
            WeighedSoundEvents playlist = minecraft.getSoundManager().getSoundEvent(WILDFIRES_BLOOD_MOON_PLAYLIST);
            if (playlist != null && playlist.getWeight() > 0
                    && (BloodMoonNight.isForced(level, Calendars.get(level).getCalendarTicks())
                        || CelestialApi.events(level, minecraft.player.blockPosition())
                                .map(CelestialEventState::bloodMoonVisible).orElse(false))) {
                return WILDFIRES_BLOOD_MOON_MUSIC;
            }
        }

        ((MusicManager) (Object) this).stopPlaying(WILDFIRES_BLOOD_MOON_MUSIC);
        return normalMusic;
    }
}
