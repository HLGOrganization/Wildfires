package first.wildfires.mixin.tfc;

import first.wildfires.compat.tfc.SupportScan;
import java.util.Set;
import net.dries007.tfc.util.Support;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** TFC 3.2.30. Only Jade caches results. Direct queries read current sections. */
@Mixin(value = Support.class, remap = false)
public abstract class SupportQueryMixin {
    @Inject(method = "isSupported", at = @At("HEAD"), cancellable = true, require = 1)
    private static void wildfires$point(BlockGetter world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (world instanceof Level level) {
            cir.setReturnValue(new SupportScan(level, pos, 1, 1, 1, pos).supported);
        }
    }

    @Inject(method = "findUnsupportedPositions", at = @At("HEAD"), cancellable = true, require = 1)
    private static void wildfires$area(BlockGetter world, BlockPos a, BlockPos b,
            CallbackInfoReturnable<Set<BlockPos>> cir) {
        if (!(world instanceof Level level)) return;
        int nx = Math.abs(a.getX() - b.getX()) + 1;
        int ny = Math.abs(a.getY() - b.getY()) + 1;
        int nz = Math.abs(a.getZ() - b.getZ()) + 1;
        if (nx > 128 || ny > 128 || nz > 128 || nx * ny * nz > 65536) return;
        BlockPos lo = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()),
                Math.min(a.getZ(), b.getZ()));
        cir.setReturnValue(new SupportScan(level, lo, nx, ny, nz, null).unsupported);
    }
}
