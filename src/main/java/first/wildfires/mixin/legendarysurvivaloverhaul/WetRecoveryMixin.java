package first.wildfires.mixin.legendarysurvivaloverhaul;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sfiomn.legendarysurvivaloverhaul.common.capabilities.temperature.TemperatureCapability;
import sfiomn.legendarysurvivaloverhaul.config.Config;
import sfiomn.legendarysurvivaloverhaul.util.CapabilityUtil;

@Mixin(value = TemperatureCapability.class, remap = false)
public abstract class WetRecoveryMixin {
    @Unique private double wildfires$warmingFactor;

    @Inject(method = "tickUpdate", at = @At(value = "INVOKE",
            target = "Lsfiomn/legendarysurvivaloverhaul/common/capabilities/temperature/TemperatureCapability;tickTemperature(FF)V"), require = 1)
    private void wildfires$readWetness(Player player, Level level, TickEvent.Phase phase, CallbackInfo ci) {
        int wet = Config.Baked.wetnessEnabled ? CapabilityUtil.getWetnessCapability(player).getWetness() : 0;
        wildfires$warmingFactor = 1.0 - 0.5 * Math.max(0, Math.min(400, wet)) / 400.0;
    }

    // Scale the warming step before LSO clamps it to the remaining gap, so it can reach the target.
    @ModifyArg(method = "tickTemperature", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(DD)D"),
            index = 0, require = 1)
    private double wildfires$slowWarming(double step,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true, ordinal = 0) float current,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true, ordinal = 1) float target) {
        return target > current && wildfires$warmingFactor > 0 ? step * wildfires$warmingFactor : step;
    }
}
