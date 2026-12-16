package first.wildfires.mixin.createbits;

import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import first.wildfires.compat.createbits.GearChainCompat;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.kipti.bnb.content.cogwheel_chain.graph.PlacingCogwheelChain", remap = false)
abstract class GearChainTargetsMixin {
    @Inject(method = "isValidBlockTarget", at = @At("RETURN"), cancellable = true)
    private static void wildfires$additionalGear(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && GearChainCompat.isCompatibleGear(state)) cir.setReturnValue(true);
    }

    @Inject(method = "isLargeBlockTarget", at = @At("RETURN"), cancellable = true)
    private static void wildfires$largeGear(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && GearChainCompat.isCompatibleGear(state) && ICogWheel.isLargeCog(state))
            cir.setReturnValue(true);
    }

    @Inject(method = "hasSmallCogwheelOffset", at = @At("RETURN"), cancellable = true)
    private static void wildfires$smallGearOffset(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && GearChainCompat.isCompatibleGear(state) && ICogWheel.isSmallCog(state)
            && !net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock()).getPath().contains("flanged"))
            cir.setReturnValue(true);
    }
}
