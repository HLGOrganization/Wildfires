package first.wildfires.mixin.minecraft;

import first.wildfires.camping.GroundSleep;
import first.wildfires.camping.GroundSleepAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

@Mixin(LivingEntity.class)
abstract class GroundSleepPoseMixin implements GroundSleepAccess {
    @Unique
    private static final EntityDataAccessor<Byte> wildfires$groundDirection =
            SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.BYTE);

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void wildfires$defineGroundSleepDirection(CallbackInfo callback) {
        ((LivingEntity) (Object) this).getEntityData().define(wildfires$groundDirection, (byte) -1);
    }

    @Override
    @Nullable
    public Direction wildfires$getGroundSleepDirection() {
        byte value = ((LivingEntity) (Object) this).getEntityData().get(wildfires$groundDirection);
        return value < 0 ? null : Direction.from2DDataValue(value);
    }

    @Override
    public void wildfires$setGroundSleepDirection(@Nullable Direction direction) {
        ((LivingEntity) (Object) this).getEntityData().set(wildfires$groundDirection,
                direction == null ? (byte) -1 : (byte) direction.get2DDataValue());
    }

    @Inject(method = "getBedOrientation", at = @At("HEAD"), cancellable = true)
    private void wildfires$orientGroundSleep(CallbackInfoReturnable<Direction> callback) {
        Direction direction = wildfires$getGroundSleepDirection();
        if (direction != null) {
            callback.setReturnValue(direction);
        }
    }

    @Inject(method = "setPosToBed", at = @At("HEAD"), cancellable = true)
    private void wildfires$lowerGroundSleep(BlockPos head, CallbackInfo callback) {
        if (wildfires$getGroundSleepDirection() != null) {
            wildfires$lieOnGround(head);
            callback.cancel();
        }
    }

    @Inject(method = "onSyncedDataUpdated(Lnet/minecraft/network/syncher/EntityDataAccessor;)V", at = @At("TAIL"))
    private void wildfires$applySyncedGroundDirection(EntityDataAccessor<?> key, CallbackInfo callback) {
        LivingEntity entity = (LivingEntity) (Object) this;
        // The sleep position and direction can arrive in either order.
        if (key.equals(wildfires$groundDirection) && entity.level().isClientSide
                && wildfires$getGroundSleepDirection() != null) {
            entity.getSleepingPos().ifPresent(this::wildfires$lieOnGround);
        }
    }

    @Unique
    private void wildfires$lieOnGround(BlockPos head) {
        LivingEntity entity = (LivingEntity) (Object) this;
        Direction direction = wildfires$getGroundSleepDirection();
        if (direction != null) {
            double y = head.getY() + GroundSleep.surfaceHeight(entity.level(), head, direction);
            entity.setPos(head.getX() + 0.5, y, head.getZ() + 0.5);
        }
    }
}
