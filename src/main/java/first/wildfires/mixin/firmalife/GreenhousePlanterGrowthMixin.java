package first.wildfires.mixin.firmalife;

import first.wildfires.compat.firmalife.ModernLifeGreenhouseHeat;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.eerussianguy.firmalife.common.blockentities.LargePlanterBlockEntity;
import com.eerussianguy.firmalife.common.util.Mechanics;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = Mechanics.class, remap = false)
public abstract class GreenhousePlanterGrowthMixin {
    // Firmalife 2.1.28 stores base growth plus nutrients in local 14 before checking water.
    @ModifyVariable(method = "growthTickStep", at = @At("STORE"), index = 14, remap = false, require = 1)
    private static float wildfires$grow(float step, Level level, RandomSource random, long start, long end,
                                        LargePlanterBlockEntity planter) {
        return ModernLifeGreenhouseHeat.growthStep(level, planter.getBlockPos(), step);
    }
}
