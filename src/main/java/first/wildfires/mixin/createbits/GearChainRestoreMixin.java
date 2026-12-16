package first.wildfires.mixin.createbits;

import first.wildfires.compat.createbits.GearChainCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.kipti.bnb.content.cogwheel_chain.graph.CogwheelChain", remap = false)
abstract class GearChainRestoreMixin {
    @Group(name = "wildfires$restoreSource", min = 1, max = 1)
    @Redirect(method = "removeChainCogwheelFromLevelIfPresent", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_46597_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"), require = 0)
    private static boolean wildfires$restoreSrg(Level level, BlockPos pos, BlockState original) {
        return level.setBlockAndUpdate(pos, GearChainCompat.restoredGear(level, pos, original));
    }

    @Group(name = "wildfires$restoreSource", min = 1, max = 1)
    @Redirect(method = "removeChainCogwheelFromLevelIfPresent", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"), require = 0)
    private static boolean wildfires$restoreDev(Level level, BlockPos pos, BlockState original) {
        return level.setBlockAndUpdate(pos, GearChainCompat.restoredGear(level, pos, original));
    }
}
