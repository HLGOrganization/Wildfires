package first.wildfires.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import first.wildfires.bow.BowStats;
import first.wildfires.bow.WoodenCogBowItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BowItem.class)
public abstract class WildfireBowReleaseMixin {
    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/BowItem;getPowerForTime(I)F"))
    private float wildfires$drawPower(int usedTicks, Operation<Float> original, ItemStack bow) {
        if (bow.getItem() instanceof WoodenCogBowItem) {
            usedTicks = BowStats.vanillaChargeTicks(usedTicks, WoodenCogBowItem.getFullDrawTicks(bow));
        }
        return original.call(usedTicks);
    }

    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;shootFromRotation(Lnet/minecraft/world/entity/Entity;FFFFF)V"))
    private void wildfires$prepareArrow(AbstractArrow arrow, Entity shooter, float pitch, float yaw, float offset,
                                        float speed, float inaccuracy, Operation<Void> original, ItemStack bow) {
        if (bow.getItem() instanceof WoodenCogBowItem) {
            BowStats.stampArrow(arrow, bow);
            speed *= (float) BowStats.arrowSpeedFactor(arrow);
        }
        original.call(arrow, shooter, pitch, yaw, offset, speed, inaccuracy);
    }

    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean wildfires$spawnArrow(Level level, Entity entity, Operation<Boolean> original) {
        if (entity instanceof AbstractArrow arrow) {
            // Power has applied and the bow may already have broken. Use the arrow's own range tag.
            double speedFactor = BowStats.arrowSpeedFactor(arrow);
            if (speedFactor != 1.0D) {
                arrow.setBaseDamage(arrow.getBaseDamage() / speedFactor);
            }
        }
        return original.call(level, entity);
    }
}
