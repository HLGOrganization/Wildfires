package first.wildfires.mixin.createbits;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import first.wildfires.api.customEvent.KineticBlockEntityTickEvent;
import first.wildfires.compat.createbits.GearChainCompat;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = first.wildfires.event.forgeEvent.ForgeEvent.class, remap = false)
abstract class GearChainOverloadMixin {
    @Redirect(method = "kineticBlockEntityTick", at = @At(value = "INVOKE", target = "Ljava/lang/Object;equals(Ljava/lang/Object;)Z"))
    private static boolean wildfires$useGearLimits(Object configBlock, Object currentBlock, KineticBlockEntityTickEvent.Post event) {
        KineticBlockEntity kinetic = event.getKineticBlockEntity();
        if (currentBlock instanceof Block block) return configBlock.equals(GearChainCompat.originalGearBlock(kinetic, block));
        return configBlock.equals(currentBlock);
    }
}
