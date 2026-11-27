package first.wildfires.mixin.minecraft;

import first.wildfires.camping.CampBedBlock;
import first.wildfires.camping.CampBedSpawns;
import first.wildfires.camping.CampBeds;
import first.wildfires.camping.GroundSleep;
import first.wildfires.camping.GroundSleepAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class CampBedSleepMixin {
    @Unique
    private BlockPos wildfires$completedCampSleep;

    @Unique
    private int wildfires$groundWakePenaltyTicks;

    @Redirect(method = "startSleepInBed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;"))
    private Comparable<?> wildfires$groundOrBedFacing(BlockState state, Property<?> property) {
        Direction groundFacing = ((GroundSleepAccess) this).wildfires$getGroundSleepDirection();
        return groundFacing == null ? state.getValue(property) : groundFacing;
    }

    @Inject(method = "setRespawnPosition", at = @At("TAIL"))
    private void wildfires$clearStaleAnchor(ResourceKey<Level> dimension, BlockPos pos, float angle,
                                            boolean forced, boolean notify, CallbackInfo callback) {
        CampBedSpawns.clearIfSpawnChanged((ServerPlayer) (Object) this);
    }

    @Redirect(method = "startSleepInBed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;setRespawnPosition(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/core/BlockPos;FZZ)V"))
    private void wildfires$deferCampSpawn(ServerPlayer player, ResourceKey<Level> dimension, BlockPos pos,
                                           float angle, boolean forced, boolean notify) {
        if (((GroundSleepAccess) player).wildfires$getGroundSleepDirection() == null
                && !(player.level().getBlockState(pos).getBlock() instanceof CampBedBlock)) {
            player.setRespawnPosition(dimension, pos, angle, forced, notify);
        }
    }

    @Inject(method = "stopSleepInBed", at = @At("HEAD"))
    private void wildfires$captureCampSleep(boolean wakeImmediately, boolean updateLevel, CallbackInfo callback) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        Direction groundFacing = ((GroundSleepAccess) player).wildfires$getGroundSleepDirection();
        wildfires$groundWakePenaltyTicks = groundFacing != null && player.isSleeping()
                ? GroundSleep.wakePenaltyTicks(player, groundFacing) : 0;
        wildfires$completedCampSleep = wildfires$groundWakePenaltyTicks == 0 && !wakeImmediately && !updateLevel && player.isSleeping()
                ? player.getSleepingPos().orElse(null) : null;
    }

    @Inject(method = "stopSleepInBed", at = @At("TAIL"))
    private void wildfires$finishCampSleep(boolean wakeImmediately, boolean updateLevel, CallbackInfo callback) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        int groundPenalty = wildfires$groundWakePenaltyTicks;
        wildfires$groundWakePenaltyTicks = 0;
        if (groundPenalty > 0) {
            ((GroundSleepAccess) player).wildfires$setGroundSleepDirection(null);
            GroundSleep.finishSleep(player, groundPenalty);
        }
        BlockPos head = wildfires$completedCampSleep;
        wildfires$completedCampSleep = null;
        if (head != null) {
            CampBeds.finishSleep(player, head);
        }
    }
}
