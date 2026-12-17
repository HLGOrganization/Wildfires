package first.wildfires.mixin.minecraft;

import first.wildfires.compat.minecraft.DropCollisionBox;
import first.wildfires.compat.minecraft.DropRest;
import java.util.Set;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class DropMovementMixin implements DropRest.Eyes {
    @Shadow @Final
    private Set<TagKey<Fluid>> fluidOnEyes;

    @Override public void wildfires$markEye(TagKey<Fluid> tag) {
        fluidOnEyes.add(tag);
    }

    // Only the broad phase of Entity.collide. Keep the actual motion box untouched.
    @ModifyArg(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"),
            index = 1, require = 1, allow = 1)
    private AABB wildfires$movingDrop(Entity source, AABB box) {
        if (DropCollisionBox.ENABLED && source != null && source.getClass() == ItemEntity.class
                && box.getClass() == AABB.class && source.level() instanceof ServerLevel server
                && server.getServer().isSameThread() && !source.canBeCollidedWith()) {
            return new DropCollisionBox(box);
        }
        return box;
    }

    // The entity is flush on a solid floor. Only the item's own downward gravity
    // step can resolve to zero here. Entity.move still handles contact callbacks.
    @Inject(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void wildfires$floorContact(Vec3 delta, CallbackInfoReturnable<Vec3> cir) {
        DropRest rest = (Object) this instanceof DropRest.Owner owner ? owner.wildfires$rest() : null;
        if (rest != null && rest.blocked(delta)) cir.setReturnValue(Vec3.ZERO);
    }
}
