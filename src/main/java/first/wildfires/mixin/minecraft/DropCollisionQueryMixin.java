package first.wildfires.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import first.wildfires.compat.minecraft.DropCollisionBox;
import first.wildfires.compat.minecraft.DropRest;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemEntity.class)
public abstract class DropCollisionQueryMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z"),
            require = 1, allow = 1)
    private boolean wildfires$dropQuery(Level level, Entity source, AABB box, Operation<Boolean> original) {
        if (source != null && source.getClass() == ItemEntity.class && source.level() == level
                && level instanceof ServerLevel server && server.getServer().isSameThread()
                && box.getClass() == AABB.class && !source.canBeCollidedWith()) {
            if (DropCollisionBox.ENABLED) box = new DropCollisionBox(box);
            // Only the static block portion is known empty. Never cache moving obstacles.
            DropRest rest = source instanceof DropRest.Owner owner ? owner.wildfires$rest() : null;
            if (rest != null && rest.clear((ItemEntity) source, box)
                    && !level.getWorldBorder().isInsideCloseToBorder(source, box)) {
                return level.getEntityCollisions(source, box).isEmpty();
            }
        }
        return original.call(level, source, box);
    }
}
