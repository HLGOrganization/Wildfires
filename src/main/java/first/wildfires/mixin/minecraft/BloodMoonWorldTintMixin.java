package first.wildfires.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.systems.RenderSystem;
import first.wildfires.api.celestial.CelestialState;
import first.wildfires.client.celestial.CelestialClientStateCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public abstract class BloodMoonWorldTintMixin {
    @Unique private static final int WILDFIRES_BLOOD_MOON_TINT = 0x269B2115;

    // The world and its post effects are already on the main target here. All 2D UI is drawn later.
    @ModifyExpressionValue(method = "render", at = @At(value = "NEW",
            target = "(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;)Lnet/minecraft/client/gui/GuiGraphics;",
            remap = false))
    private GuiGraphics wildfires$tintWorldBeforeGui(GuiGraphics graphics, float partialTick, long frameTime,
                                                       boolean renderLevel) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (!renderLevel || level == null || level.dimension() != Level.OVERWORLD || minecraft.player == null) {
            return graphics;
        }
        CelestialState state = CelestialClientStateCache.stateOrNull(
                level, minecraft.gameRenderer.getMainCamera().getPosition(), partialTick);
        if (state != null && state.visibleBloodMoon()) {
            FogRenderer.setupNoFog();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), WILDFIRES_BLOOD_MOON_TINT);
        }
        return graphics;
    }
}
