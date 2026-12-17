package first.wildfires.mixin.tfc;

import first.wildfires.compat.tfc.SupportScan;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class SupportChangeMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"), require = 1)
    private void wildfires$invalidate(BlockPos pos, BlockState state, boolean moving,
            CallbackInfoReturnable<BlockState> cir) {
        if (cir.getReturnValue() != null && ((LevelChunk)(Object)this).getLevel().isClientSide) {
            SupportScan.invalidate(pos, cir.getReturnValue(), state);
        }
    }
}
