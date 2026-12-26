package first.wildfires.mixin.firmalife;

import first.wildfires.compat.firmalife.ModernLifeGreenhouseHeat;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.dries007.tfc.common.blocks.crop.CropHelpers;
import net.minecraft.core.BlockPos;

@Mixin(value = CropHelpers.class, remap = false)
public abstract class GreenhouseCropGrowthMixin {
    // First min is the valid growth branch. Leave expiry and yield limits alone.
    @WrapOperation(method = "growthTickStep", at = @At(value = "INVOKE",
            target = "Ljava/lang/Math;min(FF)F", ordinal = 0, remap = false), remap = false, require = 1)
    private static float wildfires$grow(float step, float remaining, Operation<Float> original,
                                        Level level, BlockPos pos) {
        return original.call(ModernLifeGreenhouseHeat.growthStep(level, pos, step), remaining);
    }
}
