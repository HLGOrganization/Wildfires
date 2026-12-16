package first.wildfires.mixin.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.equipment.potatoCannon.PotatoCannonItem;
import first.wildfires.flora.WeedSeeds;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PotatoCannonItem.class)
abstract class WeedSeedCannonSpreadMixin {
    // Chocolate berries have a 1.05 velocity multiplier, so their base speed is 2 * 1.05.
    // Create adds a fixed crosswise offset for split shots. For the faster seeds,
    // scale that offset to keep the cone about 20% wider without lowering speed.
    @WrapOperation(method = "use", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/createmod/catnip/math/VecHelper;lookAt(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 wildfires$widenSeedSpread(Vec3 offset, Vec3 flight, Operation<Vec3> original,
            @Local(index = 6) ItemStack ammo) {
        if (WeedSeeds.isSeedItem(ammo)) offset = offset.scale(flight.length() * (1.2D / 2.1D));
        return original.call(offset, flight);
    }
}
