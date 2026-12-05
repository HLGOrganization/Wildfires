package first.wildfires.celestial;

import first.wildfires.api.celestial.DaylightState;
import first.wildfires.network.BloodMoonNightSyncPacket;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** A forced blood moon belongs to one calendar night in one world. */
public final class BloodMoonNight extends SavedData {
    private static final long DAY = 24_000L;
    private static final long DUSK = 18_000L;
    private static final long NIGHT = 12_000L;
    private static final long NO_NIGHT = Long.MIN_VALUE;
    private static final double NIGHT_SPEED = 2.0D / 3.0D;
    private static long clientForcedStart = NO_NIGHT;
    private static boolean clientExtended;

    private long forcedStart = NO_NIGHT;
    private long checkedNight = NO_NIGHT;
    private boolean naturalBloodMoon;
    private boolean extended;

    private static BloodMoonNight get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(BloodMoonNight::load, BloodMoonNight::new,
                "wildfires_blood_moon_night");
    }

    private static BloodMoonNight load(CompoundTag tag) {
        BloodMoonNight night = new BloodMoonNight();
        if (tag.contains("ForcedStart", Tag.TAG_LONG)) {
            night.forcedStart = tag.getLong("ForcedStart");
        }
        return night;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (forcedStart != NO_NIGHT) {
            tag.putLong("ForcedStart", forcedStart);
        }
        return tag;
    }

    public static void force(ServerLevel level) {
        long now = Calendars.get(level).getCalendarTicks();
        long dusk = nightStart(now);
        long target = isNight(now, dusk) ? now : dusk + DAY;
        BloodMoonNight night = get(level);
        night.forcedStart = nightStart(target);
        night.extended = true;
        night.setDirty();
        if (target != now) {
            Calendars.SERVER.setTimeFromCalendarTime(target);
        }
        night.packet().sendToAll();
    }

    public static boolean isForced(Level level, long tick) {
        if (level.dimension() != Level.OVERWORLD) {
            return false;
        }
        long start = level instanceof ServerLevel server ? get(server).forcedStart : clientForcedStart;
        return start != NO_NIGHT && isNight(tick, start);
    }

    static DaylightState forcedDaylight(double tick) {
        double progress = (tick - nightStart((long) Math.floor(tick))) / NIGHT;
        double elevation = -Math.max(0.002D, 0.65D * Math.sin(Math.PI * progress));
        return new DaylightState(elevation, false, 0.5D + 0.5D * progress, 0.0D);
    }

    public static double serverTimeScale(ServerLevel level, long tick) {
        BloodMoonNight night = get(level);
        if (night.forcedStart != NO_NIGHT && !isNight(tick, night.forcedStart)) {
            night.forcedStart = NO_NIGHT;
            night.setDirty();
        }
        boolean extended = night.forcedStart != NO_NIGHT || night.isNaturalBloodMoonNight(level, tick);
        if (extended != night.extended) {
            night.extended = extended;
            night.packet().sendToAll();
        }
        return extended ? NIGHT_SPEED : 1.0D;
    }

    private boolean isNaturalBloodMoonNight(ServerLevel level, long tick) {
        long dusk = nightStart(tick);
        if (!isNight(tick, dusk)) {
            return false;
        }
        if (checkedNight != dusk) {
            checkedNight = dusk;
            naturalBloodMoon = predictsBloodMoon(level, dusk);
        }
        return naturalBloodMoon;
    }

    private static boolean predictsBloodMoon(ServerLevel level, long dusk) {
        CelestialRuntimeSettings settings = CelestialEphemerisSavedData.get(level.getServer())
                .settings(CelestialConfig.serverSettings());
        OverworldCelestialProvider.FrameContext current = OverworldCelestialProvider.context(level, 0.0F, settings);
        // The day length is world-wide. Sample the night at the equator, independent of player movement.
        for (long tick = dusk; tick < dusk + NIGHT; tick += 60L) {
            OverworldCelestialProvider.FrameContext frame = new OverworldCelestialProvider.FrameContext(
                    tick, current.daysInMonth(), current.hemisphereScale(), settings,
                    current.synodicDays(), current.anomalisticDays(), current.sineLunarInclination());
            if (frame.visibleBloodMoonAt(0.5D * current.hemisphereScale()) > 0.0D) {
                return true;
            }
        }
        return false;
    }

    public static void sync(ServerPlayer player) {
        ServerLevel level = player.server.overworld();
        serverTimeScale(level, Calendars.get(level).getCalendarTicks());
        get(level).packet().sendTo(player);
    }

    private BloodMoonNightSyncPacket packet() {
        return new BloodMoonNightSyncPacket(forcedStart, extended);
    }

    public static void acceptClientState(long forcedStart, boolean extended) {
        clientForcedStart = forcedStart;
        clientExtended = extended;
    }

    public static void resetClient() {
        acceptClientState(NO_NIGHT, false);
    }

    public static double clientTimeScale() {
        return clientExtended ? NIGHT_SPEED : 1.0D;
    }

    private static long nightStart(long tick) {
        return tick - Math.floorMod(tick - DUSK, DAY);
    }

    private static boolean isNight(long tick, long dusk) {
        return tick >= dusk && tick - dusk < NIGHT;
    }
}
