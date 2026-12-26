package first.wildfires.mixin.jade;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.newterraearth.tfe.compat.jade.NTEJadeIntegration$CropGrowthProvider", remap = false)
public abstract class TfeCropPercentMixin {
    // Call 0 displays expiry after maturity. Call 1 is only reached for growth < 1.
    @ModifyExpressionValue(method = "appendTooltip", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcom/newterraearth/tfe/compat/jade/NTEJadeIntegration;percent(FF)I"), require = 1)
    private int wildfires$unfinishedPercent(int rounded) {
        return Math.min(99, rounded);
    }
}
