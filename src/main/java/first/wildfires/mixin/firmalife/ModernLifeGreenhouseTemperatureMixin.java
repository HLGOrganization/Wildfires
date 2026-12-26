package first.wildfires.mixin.firmalife;

import com.eerussianguy.firmalife.common.blockentities.ClimateType;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import first.wildfires.compat.firmalife.ModernLifeGreenhouseHeat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import first.wildfires.thermal.CropAir;

@Pseudo
@Mixin(targets = "com.jccy.tfcmodernlife.common.climate.GreenhouseTemperatureHelper", remap = false)
public abstract class ModernLifeGreenhouseTemperatureMixin {
    // Keep the station's ambient reading and tier.autoRange(), replacing only its target.
    @Redirect(method = "calculateAutoTemperature", at = @At(value = "INVOKE",
            target = "Lcom/jccy/tfcmodernlife/common/climate/GreenhouseTemperatureHelper;getAverageTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)F",
            remap = false), remap = false, require = 1)
    private static float wildfires$greenhouseTarget(Level level, BlockPos pos) {
        return 16.0F;
    }

    // TFCModernLife 1.1.2 returns ambient at the first return only when there is no station.
    @ModifyReturnValue(
            method = "getControlledTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lcom/eerussianguy/firmalife/common/blockentities/ClimateType;F)F",
            at = @At(value = "RETURN", ordinal = 0), remap = false, require = 1)
    private static float wildfires$outdoorCrop(float value, Level level, BlockPos pos, ClimateType type, float ambient) {
        if (type != ClimateType.GREENHOUSE) return value;
        return ModernLifeGreenhouseHeat.localTemperature(level, pos, value + CropAir.offset(level, pos));
    }

    @ModifyReturnValue(
            method = "getControlledTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lcom/eerussianguy/firmalife/common/blockentities/ClimateType;F)F",
            at = @At(value = "RETURN", ordinal = 1), remap = false, require = 1)
    private static float wildfires$addFurnaceHeat(float controlled, Level level, BlockPos pos, ClimateType type, float ambient) {
        if (type != ClimateType.GREENHOUSE) return controlled;
        float result = controlled + ModernLifeGreenhouseHeat.controlledBonus(level, pos);
        return ModernLifeGreenhouseHeat.localTemperature(level, pos, result);
    }
}
