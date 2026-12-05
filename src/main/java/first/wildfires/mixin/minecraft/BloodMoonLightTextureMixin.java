package first.wildfires.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import first.wildfires.api.celestial.CelestialState;
import first.wildfires.client.celestial.CelestialClientStateCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.Level;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LightTexture.class)
public abstract class BloodMoonLightTextureMixin {
    @Unique private boolean wildfires$bloodMoonVision;
    @Unique private boolean wildfires$screenWasOpen;

    @ModifyExpressionValue(method = "updateLightTexture",
            at = @At(value = "FIELD",
                    target = "Lnet/minecraft/client/renderer/LightTexture;updateLightTexture:Z",
                    opcode = Opcodes.GETFIELD, ordinal = 0))
    private boolean wildfires$refreshWhenScreenChanges(boolean update) {
        boolean screenOpen = Minecraft.getInstance().screen != null;
        boolean changed = screenOpen != wildfires$screenWasOpen;
        wildfires$screenWasOpen = screenOpen;
        return update || changed;
    }

    // The first color vector is built after vanilla has selected its night-vision strength.
    @ModifyVariable(method = "updateLightTexture", index = 9,
            at = @At(value = "INVOKE", target = "Lorg/joml/Vector3f;<init>(FFF)V", ordinal = 0, remap = false))
    private float wildfires$applyBloodMoonVision(float original, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        wildfires$bloodMoonVision = false;
        if (minecraft.screen != null || minecraft.level == null || minecraft.player == null
                || minecraft.level.dimension() != Level.OVERWORLD) {
            return original;
        }
        CelestialState state = CelestialClientStateCache.stateOrNull(
                minecraft.level, minecraft.player.position(), partialTick);
        wildfires$bloodMoonVision = state != null && state.visibleBloodMoon();
        return wildfires$bloodMoonVision ? Math.max(original, 0.5F) : original;
    }

    @ModifyArg(method = "updateLightTexture", index = 2,
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/NativeImage;setPixelRGBA(III)V"))
    private int wildfires$tintBloodMoonLight(int abgr) {
        if (!wildfires$bloodMoonVision) {
            return abgr;
        }
        int green = Math.round((abgr >>> 8 & 255) * 0.90F);
        int blue = Math.round((abgr >>> 16 & 255) * 0.85F);
        return (abgr & 0xFF0000FF) | (blue << 16) | (green << 8);
    }
}
