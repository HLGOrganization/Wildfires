package first.wildfires.mixin.minecraft;

import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.CauldronBlock;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CauldronBlock.class)
public abstract class CauldronBlockMixin {
    @Inject(method = "canReceiveStalactiteDrip", at = @At("HEAD"), cancellable = true)
    private void wildfires$rejectLavaDrips(Fluid fluid, CallbackInfoReturnable<Boolean> callback) {
        if (fluid.is(FluidTags.LAVA)) {
            callback.setReturnValue(false);
        }
    }
}
