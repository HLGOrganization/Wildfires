package first.wildfires.mixin.minecraft;

import first.wildfires.camping.CampBedSpawns;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class CampBedAnchorRemovalMixin {
    @Inject(method = "onBlockStateChange", at = @At("HEAD"))
    private void wildfires$invalidateBrokenAnchor(BlockPos pos, BlockState before, BlockState after, CallbackInfo callback) {
        CampBedSpawns.onBlockChanged((ServerLevel) (Object) this, pos, before, after);
    }
}
