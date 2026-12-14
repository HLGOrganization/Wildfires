package first.wildfires.mixin.minecraft;

import first.wildfires.Wildfires;
import first.wildfires.api.celestial.CelestialApi;
import first.wildfires.api.celestial.CelestialEventState;
import first.wildfires.celestial.BloodMoonNight;
import net.dries007.tfc.util.calendar.Calendars;
import net.dries007.tfc.util.calendar.ICalendar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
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

    @Unique private static final ResourceLocation WILDFIRES_NIGHT_PLAYLIST = Wildfires.rl("music.overworld_night");
    @Unique private static final Music WILDFIRES_NIGHT_MUSIC = new Music(
            Holder.direct(SoundEvent.createVariableRangeEvent(WILDFIRES_NIGHT_PLAYLIST)), 0, 0, true);

    @ModifyVariable(method = "tick", at = @At("STORE"), index = 1)
    private Music wildfires$selectOverworldPlaylist(Music normalMusic) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level != null && level.dimension() == Level.OVERWORLD && minecraft.player != null) {
            long calendarTicks = Calendars.get(level).getCalendarTicks();
            if (wildfires$hasTracks(minecraft, WILDFIRES_BLOOD_MOON_PLAYLIST)
                    && (BloodMoonNight.isForced(level, calendarTicks)
                        || CelestialApi.events(level, minecraft.player.blockPosition())
                                .map(CelestialEventState::bloodMoonVisible).orElse(false))) {
                return WILDFIRES_BLOOD_MOON_MUSIC;
            }

            int hour = ICalendar.getHourOfDay(calendarTicks);
            if ((normalMusic == Musics.GAME || normalMusic == Musics.CREATIVE)
                    && (hour >= 18 || hour < 6)
                    && wildfires$nightSelected(calendarTicks)
                    && wildfires$hasTracks(minecraft, WILDFIRES_NIGHT_PLAYLIST)) {
                return WILDFIRES_NIGHT_MUSIC;
            }
        }

        MusicManager manager = (MusicManager) (Object) this;
        manager.stopPlaying(WILDFIRES_BLOOD_MOON_MUSIC);
        manager.stopPlaying(WILDFIRES_NIGHT_MUSIC);
        return normalMusic;
    }

    // 18:00 到次日 06:00 共用一个夜晚编号。跨午夜、重登都不会重新抽取。
    @Unique
    private static boolean wildfires$nightSelected(long calendarTicks) {
        long night = Math.floorDiv(calendarTicks - 18_000L, 24_000L);
        return new java.util.Random(night * 0x9E3779B97F4A7C15L + 0x51A7L).nextInt(100) < 30;
    }

    @Unique
    private static boolean wildfires$hasTracks(Minecraft minecraft, ResourceLocation id) {
        WeighedSoundEvents playlist = minecraft.getSoundManager().getSoundEvent(id);
        return playlist != null && playlist.getWeight() > 0;
    }
}
