package first.wildfires.mixin.minecraft;

import first.wildfires.weather.RainIntensity;
import net.dries007.tfc.util.climate.Climate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class RainDensityMixin {
    @Shadow private ClientLevel level;
    @Unique private long wildfires$sampleTime = Long.MIN_VALUE;
    @Unique private float wildfires$previous = 1f;
    @Unique private float wildfires$target = 1f;
    @Unique private float wildfires$repeat = 1f;
    @Unique private float wildfires$opacity = 1f;

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void wildfires$resetRain(ClientLevel next, CallbackInfo ci) {
        wildfires$sampleTime = Long.MIN_VALUE;
        wildfires$repeat = wildfires$opacity = 1f;
    }

    @Inject(method = "renderSnowAndRain", at = @At("HEAD"))
    private void wildfires$sampleRain(LightTexture light, float partial, double x, double y, double z, CallbackInfo ci) {
        if (level == null || level.getRainLevel(partial) <= 0f) return;
        long now = level.getGameTime();
        long elapsed = now - wildfires$sampleTime;
        if (elapsed >= 10 || elapsed < 0 || wildfires$sampleTime == Long.MIN_VALUE) {
            BlockPos pos = BlockPos.containing(x, y, z);
            float next = level.hasChunkAt(pos)
                    ? RainIntensity.scale(Climate.getRainfall(level, pos), level.isThundering()) : 1f;
            wildfires$previous = elapsed < 0 || elapsed > 20 || wildfires$sampleTime == Long.MIN_VALUE
                    ? next : wildfires$target;
            wildfires$target = next;
            wildfires$sampleTime = now;
            elapsed = 0;
        }
        float strength = wildfires$previous + (wildfires$target - wildfires$previous) * ((elapsed + partial) / 10f);
        // Use the existing rain quads. Avoid stretching a small crop of the texture in dry areas.
        wildfires$repeat = Math.max(1f, strength);
        wildfires$opacity = strength <= 1f ? strength : Math.min(1.45f, 1f + 0.2f * (strength - 1f));
    }

    // Keep reduced/minimal and fast graphics at their existing budgets. Never scale the loop by 3.5.
    @ModifyConstant(method = "tickRain", constant = @Constant(floatValue = 100f), require = 1, allow = 1)
    private float wildfires$splashBudget(float base) {
        if (wildfires$opacity < 1f) return base * wildfires$opacity;
        if (wildfires$repeat <= 1f || !Minecraft.useFancyGraphics()
                || Minecraft.getInstance().options.particles().get() != ParticleStatus.ALL) return base;
        return base * Math.min(1.15f, 1f + 0.06f * (wildfires$repeat - 1f));
    }

    @ModifyArg(method = "renderSnowAndRain", index = 0, require = 4, allow = 4,
            slice = @Slice(from = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;RAIN_LOCATION:Lnet/minecraft/resources/ResourceLocation;"),
                    to = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;SNOW_LOCATION:Lnet/minecraft/resources/ResourceLocation;")),
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;uv(FF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private float wildfires$rainU(float value) {
        return value * wildfires$repeat;
    }

    @ModifyArg(method = "renderSnowAndRain", index = 3, require = 4, allow = 4,
            slice = @Slice(from = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;RAIN_LOCATION:Lnet/minecraft/resources/ResourceLocation;"),
                    to = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;SNOW_LOCATION:Lnet/minecraft/resources/ResourceLocation;")),
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;color(FFFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private float wildfires$rainAlpha(float value) {
        return Math.min(1f, value * wildfires$opacity);
    }
}
