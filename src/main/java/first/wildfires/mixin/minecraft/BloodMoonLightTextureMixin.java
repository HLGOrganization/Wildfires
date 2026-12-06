package first.wildfires.mixin.minecraft;

import first.wildfires.api.celestial.CelestialState;
import first.wildfires.client.celestial.CelestialClientStateCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LightTexture.class)
public abstract class BloodMoonLightTextureMixin {
    // The first color vector is built after vanilla has selected its night-vision strength.
    @ModifyVariable(method = "updateLightTexture", index = 9,
            at = @At(value = "INVOKE", target = "Lorg/joml/Vector3f;<init>(FFF)V", ordinal = 0, remap = false))
    private float wildfires$applyBloodMoonVision(float original, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || minecraft.level == null || minecraft.player == null
                || minecraft.level.dimension() != Level.OVERWORLD) {
            return original;
        }
        CelestialState state = CelestialClientStateCache.stateOrNull(
                minecraft.level, minecraft.player.position(), partialTick);
        return state != null && state.visibleBloodMoon() ? Math.max(original, 0.5F) : original;
    }
}
