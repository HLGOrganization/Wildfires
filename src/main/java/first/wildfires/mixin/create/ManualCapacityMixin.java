package first.wildfires.mixin.create;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.stress.BlockStressValues;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlockStressValues.class, remap = false)
public abstract class ManualCapacityMixin {
    @Inject(method = "getCapacity", at = @At("HEAD"), cancellable = true, require = 1)
    private static void wildfires$manualCapacity(Block block, CallbackInfoReturnable<Double> ci) {
        if (block == AllBlocks.HAND_CRANK.get() || block == AllBlocks.COPPER_VALVE_HANDLE.get()) {
            // Create scales capacity by 32 RPM for both manual sources.
            ci.setReturnValue(4.0);
        }
    }
}
