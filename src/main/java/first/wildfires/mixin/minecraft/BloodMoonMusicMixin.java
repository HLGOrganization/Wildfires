package first.wildfires.mixin.minecraft;

import first.wildfires.Wildfires;
import first.wildfires.client.FadingPlaylistSound;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Redirect;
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
                return wildfires$transition(WILDFIRES_BLOOD_MOON_MUSIC);
            }

            int hour = ICalendar.getHourOfDay(calendarTicks);
            if ((normalMusic == Musics.GAME || normalMusic == Musics.CREATIVE)
                    && (hour >= 18 || hour < 6)
                    && wildfires$nightSelected(calendarTicks)
                    && wildfires$hasTracks(minecraft, WILDFIRES_NIGHT_PLAYLIST)) {
                return wildfires$transition(WILDFIRES_NIGHT_MUSIC);
            }
        }

        return wildfires$transition(normalMusic);
    }

    @Shadow private SoundInstance currentMusic;
    @Shadow private int nextSongDelay;
    @Unique private FadingPlaylistSound wildfires$outgoing;

    @Unique
    private static boolean wildfires$night(ResourceLocation id) {
        return WILDFIRES_NIGHT_PLAYLIST.equals(id) || WILDFIRES_BLOOD_MOON_PLAYLIST.equals(id);
    }

    @Unique
    private static boolean wildfires$managed(ResourceLocation id) {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension() == Level.OVERWORLD && (wildfires$night(id)
                || Musics.GAME.getEvent().value().getLocation().equals(id)
                || Musics.CREATIVE.getEvent().value().getLocation().equals(id));
    }

    @Redirect(method = "startPlaying", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;forMusic(Lnet/minecraft/sounds/SoundEvent;)Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;"))
    private SimpleSoundInstance wildfires$start(SoundEvent event) {
        return wildfires$managed(event.getLocation()) ? new FadingPlaylistSound(event)
                : SimpleSoundInstance.forMusic(event);
    }

    @Unique
    private Music wildfires$transition(Music target) {
        var next = target.getEvent().value().getLocation();
        var sounds = Minecraft.getInstance().getSoundManager();
        boolean managed = wildfires$managed(next);
        if (wildfires$outgoing != null && (!managed || wildfires$outgoing.isStopped())) {
            sounds.stop(wildfires$outgoing);
            wildfires$outgoing = null;
        }
        if (currentMusic == null || next.equals(currentMusic.getLocation())) return target;
        boolean leavingNight = wildfires$night(currentMusic.getLocation());
        if (managed && (leavingNight || wildfires$night(next)) && currentMusic instanceof FadingPlaylistSound old) {
            if (wildfires$outgoing != null) sounds.stop(wildfires$outgoing);
            old.fadeOut();
            wildfires$outgoing = old;
            currentMusic = null;
            nextSongDelay = 0;
        } else if (leavingNight) {
            ((MusicManager) (Object) this).stopPlaying();
        }
        return target;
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
