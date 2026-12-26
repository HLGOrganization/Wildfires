package first.wildfires.mixin.minecraft;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyboardHandler.class)
public abstract class AdvancedTooltipMixin {
    // Use the same server-synced permission level as vanilla debug inspection (F3+I).
    @Unique
    private static boolean wildfires$canUseAdvancedTooltips(Minecraft client) {
        return client.player != null && client.player.hasPermissions(2);
    }

    @Inject(method = "handleDebugKeys", at = @At("HEAD"), cancellable = true, require = 1)
    private void wildfires$checkAdvancedTooltips(int key, CallbackInfoReturnable<Boolean> result) {
        if (key != GLFW.GLFW_KEY_H) return;
        Minecraft client = Minecraft.getInstance();
        if (wildfires$canUseAdvancedTooltips(client)) return;
        client.options.advancedItemTooltips = false;
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal("仅作弊模式可用"), true);
        }
        result.setReturnValue(true);
    }

    // The option is shared by worlds. Recheck it after login and permission changes without disk writes.
    @Inject(method = "tick", at = @At("HEAD"), require = 1)
    private void wildfires$clearUnauthorizedTooltips(CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.options.advancedItemTooltips && client.player != null
                && !wildfires$canUseAdvancedTooltips(client)) {
            client.options.advancedItemTooltips = false;
        }
    }
}
