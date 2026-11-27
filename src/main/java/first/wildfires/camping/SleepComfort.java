package first.wildfires.camping;

import first.wildfires.Wildfires;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import sfiomn.legendarysurvivaloverhaul.api.temperature.TemperatureEnum;
import sfiomn.legendarysurvivaloverhaul.config.Config;
import sfiomn.legendarysurvivaloverhaul.util.CapabilityUtil;

final class SleepComfort {
    static final int HARD_FLOOR_PENALTY = 15 * 20;
    static final int SOFT_FLOOR_PENALTY = 5 * 20;
    static final int TEMPERATURE_PENALTY_MULTIPLIER = 3;

    private SleepComfort() {}

    static boolean hasExtremeTemperature(ServerPlayer player) {
        if (!Wildfires.LSOLoaded || !Config.Baked.temperatureEnabled) {
            return false;
        }
        TemperatureEnum temperature = CapabilityUtil.getTempCapability(player).getTemperatureEnum();
        return temperature == TemperatureEnum.FROSTBITE || temperature == TemperatureEnum.HEAT_STROKE;
    }

    static void applyWakePenalty(ServerPlayer player, int ticks) {
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, ticks));
    }
}
