package first.wildfires.mixin.tfc;

import java.util.Set;
import first.wildfires.compat.tfc.SupportScan;
import net.dries007.tfc.util.Support;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.floweytf.tfcsupportindicator.CollapseComponentProvider", remap = false)
public abstract class JadeSupportMixin {
    @Unique private boolean wildfires$incomplete;
    @Unique private boolean wildfires$reported;

    @Inject(method = "appendTooltip", at = @At("HEAD"), require = 1)
    private void wildfires$reset(CallbackInfo ci) {
        wildfires$incomplete = false;
    }

    @Inject(method = "appendTooltip", at = @At(value = "INVOKE",
            target = "Lsnownee/jade/api/ITooltip;add(Lnet/minecraft/network/chat/Component;)V", ordinal = 0),
            cancellable = true, require = 1)
    private void wildfires$hideUnknown(CallbackInfo ci) {
        if (wildfires$incomplete) ci.cancel();
    }

    @Redirect(method = "appendTooltip", at = @At(value = "INVOKE",
            target = "Lnet/dries007/tfc/util/Support;isSupported(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z"), require = 1, allow = 1)
    private boolean wildfires$point(BlockGetter world, BlockPos pos) {
        return world instanceof Level level && level.isClientSide
                ? SupportScan.tooltip(level, pos).supported : Support.isSupported(world, pos);
    }

    @Redirect(method = "appendTooltip", at = @At(value = "INVOKE",
            target = "Lnet/dries007/tfc/util/Support;findUnsupportedPositions(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Ljava/util/Set;"), require = 1, allow = 1)
    private Set<BlockPos> wildfires$area(BlockGetter world, BlockPos lo, BlockPos hi) {
        if (world instanceof Level level && level.isClientSide && lo.offset(8,4,8).equals(hi)) {
            SupportScan scan = SupportScan.tooltip(level, lo.offset(4,2,4));
            wildfires$incomplete = scan.incomplete();
            if (!wildfires$reported) {
                wildfires$reported = true;
                com.mojang.logging.LogUtils.getLogger().info("Wildfires Jade support scan active");
            }
            return scan.unsupported;
        }
        return Support.findUnsupportedPositions(world, lo, hi);
    }
}
