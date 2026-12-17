package first.wildfires.mixin.tfc;

import net.dries007.tfc.common.blocks.wood.TFCLeavesBlock;
import net.dries007.tfc.util.Helpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TFCLeavesBlock.class, remap = false)
public abstract class TFCLeavesBlockMixin {
    @Shadow @Final private int maxDecayDistance;
    @Shadow private int getDistance(BlockState state) { throw new AssertionError(); }

    // TFC 3.2.30 scans Helpers.DIRECTIONS and stops at the first log.
    // Reuse only this call's loaded chunk. Every neighbor and tag stays live.
    @Inject(method = "updateDistance(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)I",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void wildfires$localDistance(LevelAccessor world, BlockPos origin,
                                         CallbackInfoReturnable<Integer> cir) {
        if (!(world instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        int x = origin.getX(), y = origin.getY(), z = origin.getZ();
        if ((x & 15) == 0 || (x & 15) == 15 || (z & 15) == 0 || (z & 15) == 15
                || y <= level.getMinBuildHeight() || y + 1 >= level.getMaxBuildHeight()) return;
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) return;

        int distance = maxDecayDistance + 1;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (Direction direction : Helpers.DIRECTIONS) {
            cursor.set(origin).move(direction);
            distance = Math.min(distance, getDistance(chunk.getBlockState(cursor)) + 1);
            if (distance == 1) break;
        }
        cir.setReturnValue(distance);
    }
}
