package first.wildfires.mixin.firmalife;

import com.eerussianguy.firmalife.common.blockentities.ClimateType;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import first.wildfires.compat.firmalife.ModernLifeGreenhouseHeat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.jccy.tfcmodernlife.common.climate.GreenhouseTemperatureHelper", remap = false)
public abstract class ModernLifeGreenhouseTemperatureMixin {
    @ModifyExpressionValue(
            method = "getControlledTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lcom/eerussianguy/firmalife/common/blockentities/ClimateType;F)F",
            at = @At(value = "INVOKE",
                    target = "Lcom/jccy/tfcmodernlife/common/climate/ClimateStationAccess;tfcml$getEffectiveTemperature()F",
                    remap = false), remap = false, require = 1)
    private static float wildfires$addFurnaceHeat(float controlled, Level level, BlockPos pos, ClimateType type, float ambient) {
        return controlled + ModernLifeGreenhouseHeat.controlledBonus(level, pos);
    }
}
