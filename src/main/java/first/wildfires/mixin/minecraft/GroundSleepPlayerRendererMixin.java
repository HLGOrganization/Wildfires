package first.wildfires.mixin.minecraft;

import first.wildfires.camping.GroundSleepAccess;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
abstract class GroundSleepPlayerRendererMixin {
    @Inject(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"), cancellable = true)
    private void wildfires$restOnGround(AbstractClientPlayer player, float partialTick,
                                        CallbackInfoReturnable<Vec3> callback) {
        if (player.hasPose(Pose.SLEEPING)
                && ((GroundSleepAccess) player).wildfires$getGroundSleepDirection() != null) {
            // The vanilla sleep rotation pivots through the center of the head.
            callback.setReturnValue(callback.getReturnValue().add(0, 17.0 / 64.0, 0));
        }
    }
}
