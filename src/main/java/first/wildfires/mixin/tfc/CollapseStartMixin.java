package first.wildfires.mixin.tfc;

import first.wildfires.compat.tfc.CollapseStarts;
import net.dries007.tfc.common.recipes.CollapseRecipe;
import net.dries007.tfc.util.tracker.WorldTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = CollapseRecipe.class, remap = false)
public abstract class CollapseStartMixin {
    @Redirect(method = "tryTriggerCollapse", at = @At(value = "INVOKE",
            target = "Lnet/dries007/tfc/common/recipes/CollapseRecipe;startCollapse(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"),
            require = 1, allow = 1)
    private static boolean wildfires$budget(Level level, BlockPos center, Level caller, BlockPos sound) {
        return ((CollapseStarts.Owner) (Object) WorldTracker.get(level)).wildfires$starts().request(level, center, sound);
    }
}
