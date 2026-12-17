package first.wildfires.mixin.minecraft;

import first.wildfires.compat.minecraft.DropRest;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "team.creative.itemphysic.server.ItemPhysicServer", remap = false)
public abstract class DropFluidMixin {
    @Inject(method = "updateFluidHeightAndDoFluidPushing(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/tags/TagKey;D)Z",
            at = {
                @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;m_20191_()Lnet/minecraft/world/phys/AABB;"),
                @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;getBoundingBox()Lnet/minecraft/world/phys/AABB;")
            }, cancellable = true, require = 0, allow = 1)
    private static void wildfires$dryDrop(ItemEntity item, TagKey<Fluid> tag, double speed,
                                         CallbackInfoReturnable<Boolean> cir) {
        DropRest rest = item instanceof DropRest.Owner owner ? owner.wildfires$rest() : null;
        if (rest != null && rest.dry(item) && item instanceof DropRest.Eyes eyes) {
            eyes.wildfires$markEye(tag);
            cir.setReturnValue(false);
        }
    }
}
