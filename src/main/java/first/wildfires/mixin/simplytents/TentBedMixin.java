package first.wildfires.mixin.simplytents;

import first.wildfires.compat.simplytents.TentPacking;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "earth.terrarium.handcrafted.common.blocks.FancyBedBlock", remap = false)
public abstract class TentBedMixin {
    @Redirect(method = "m_6810_", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/Containers;m_18992_(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V"),
            require = 1, remap = false)
    private void wildfires$keepPackedBedding(Level level, double x, double y, double z, ItemStack item) {
        if (!TentPacking.removing(level, BlockPos.containing(x, y, z))) {
            Containers.dropItemStack(level, x, y, z, item);
        }
    }
}
