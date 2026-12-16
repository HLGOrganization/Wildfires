package first.wildfires.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import first.wildfires.client.EncumbranceFov;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractClientPlayer.class)
public abstract class EncumbranceFovMixin {
    @ModifyExpressionValue(
            method = "getFieldOfViewModifier",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/player/AbstractClientPlayer;getAttributeValue(Lnet/minecraft/world/entity/ai/attributes/Attribute;)D"),
            require = 1
    )
    private double wildfires$excludeEncumbranceFromFov(double actualSpeed) {
        AbstractClientPlayer player = (AbstractClientPlayer) (Object) this;
        return EncumbranceFov.movementSpeedForFov(player.getAttribute(Attributes.MOVEMENT_SPEED), actualSpeed);
    }
}
