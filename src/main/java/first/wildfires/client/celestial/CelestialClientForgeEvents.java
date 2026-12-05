package first.wildfires.client.celestial;

import com.mojang.blaze3d.systems.RenderSystem;
import first.wildfires.Wildfires;
import first.wildfires.api.celestial.CelestialState;
import first.wildfires.celestial.BloodMoonNight;
import first.wildfires.celestial.CelestialSettingsCache;
import first.wildfires.client.space.SpaceClientState;
import first.wildfires.client.space.OrbitVisualDebugClock;
import first.wildfires.client.space.render.OrbitSkyRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Clears synchronized settings and GPU-owned sky buffers when the client leaves a world. */
@Mod.EventBusSubscriber(modid = Wildfires.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CelestialClientForgeEvents {

    private static final int CRIMSON_FOREST_FOG = 0x330303;
    private static final float BLOOD_MOON_FOG_BLEND = 0.70F;

    private CelestialClientForgeEvents() {}

    @SubscribeEvent
    public static void tintBloodMoonFog(ViewportEvent.ComputeFogColor event) {
        if (!hasBloodMoonFog(event.getCamera(), (float) event.getPartialTick())) {
            return;
        }
        event.setRed(Mth.lerp(BLOOD_MOON_FOG_BLEND, event.getRed(), (CRIMSON_FOREST_FOG >> 16 & 255) / 255.0F));
        event.setGreen(Mth.lerp(BLOOD_MOON_FOG_BLEND, event.getGreen(), (CRIMSON_FOREST_FOG >> 8 & 255) / 255.0F));
        event.setBlue(Mth.lerp(BLOOD_MOON_FOG_BLEND, event.getBlue(), (CRIMSON_FOREST_FOG & 255) / 255.0F));
    }

    @SubscribeEvent
    public static void changeBloodMoonFogDistance(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || event.getType() != FogType.NONE
                || !hasBloodMoonFog(event.getCamera(), (float) event.getPartialTick())) {
            return;
        }
        float far = event.getFarPlaneDistance();
        // Match vanilla's thick-fog falloff without increasing an existing effect's visibility range.
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), far * 0.05F));
        event.setFarPlaneDistance(Math.min(far, 192.0F) * 0.5F);
        event.setCanceled(true);
    }

    private static boolean hasBloodMoonFog(Camera camera, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (minecraft.screen != null || level == null || level.dimension() != Level.OVERWORLD
                || camera.getFluidInCamera() != FogType.NONE) {
            return false;
        }
        CelestialState state = CelestialClientStateCache.stateOrNull(level, camera.getPosition(), partialTick);
        return state != null && state.visibleBloodMoon();
    }

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        SpaceClientState.clear();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        OrbitVisualDebugClock.clear();
        CelestialSettingsCache.reset();
        BloodMoonNight.resetClient();
        SpaceClientState.clear();
        if (RenderSystem.isOnRenderThread()) {
            CelestialRenderer.close();
            OrbitSkyRenderer.close();
        } else {
            RenderSystem.recordRenderCall(() -> {
                CelestialRenderer.close();
                OrbitSkyRenderer.close();
            });
        }
    }

}
