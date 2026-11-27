package first.wildfires.camping;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.VertexConsumer;
import first.wildfires.Wildfires;
import first.wildfires.network.GroundSleepInputPacket;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = Wildfires.MODID, value = Dist.CLIENT)
public final class GroundSleepClient {
    private static final KeyMapping KEY = new KeyMapping("key.wildfires.ground_sleep", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.wildfires");
    private static final int RING_SEGMENTS = 64;
    private static final float RING_INNER = 11.5f;
    private static final float RING_OUTER = 13.5f;
    private static LocalPlayer holdingPlayer;
    private static BlockPos holdingSpot;
    private static Direction holdingDirection;
    private static int heldTicks;

    private GroundSleepClient() {}

    @Mod.EventBusSubscriber(modid = Wildfires.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class KeyRegistration {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            event.register(KEY);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        BlockPos spot = player != null && client.screen == null && client.isWindowActive() && KEY.isDown()
                ? GroundSleep.aimedSpot(player) : null;
        if (holdingPlayer != player) {
            holdingPlayer = player;
            holdingSpot = null;
            holdingDirection = null;
        }
        if (spot == null) {
            if (holdingSpot != null) {
                if (heldTicks < GroundSleep.HOLD_TICKS) {
                    GroundSleepInputPacket.send(GroundSleepInputPacket.Action.CANCEL);
                }
                holdingSpot = null;
                holdingDirection = null;
            }
        } else if (!spot.equals(holdingSpot) || player.getDirection() != holdingDirection) {
            holdingSpot = spot;
            holdingDirection = player.getDirection();
            heldTicks = 0;
            GroundSleepInputPacket.send(GroundSleepInputPacket.Action.BEGIN);
        } else if (heldTicks < GroundSleep.HOLD_TICKS && ++heldTicks == GroundSleep.HOLD_TICKS) {
            GroundSleepInputPacket.send(GroundSleepInputPacket.Action.CONFIRM);
        }
    }

    @SubscribeEvent
    public static void renderHoldRing(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()) || holdingSpot == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.options.hideGui || !client.options.getCameraType().isFirstPerson()
                || client.screen != null || !client.isWindowActive() || !KEY.isDown()
                || client.player == null || client.player != holdingPlayer || client.player.isSleeping()) {
            return;
        }

        float progress = heldTicks == GroundSleep.HOLD_TICKS ? 1.0f
                : Mth.clamp((heldTicks - 1 + event.getPartialTick()) / GroundSleep.HOLD_TICKS, 0.0f, 1.0f);
        GuiGraphics graphics = event.getGuiGraphics();
        // The vanilla crosshair centers a 15-by-15 icon using integer coordinates.
        float centerX = (graphics.guiWidth() - 15) / 2 + 7.5f;
        float centerY = (graphics.guiHeight() - 15) / 2 + 7.5f;
        Matrix4f pose = graphics.pose().last().pose();
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.guiOverlay());
        drawArc(vertices, pose, centerX, centerY, 1.0f, 0xB5272727);
        drawArc(vertices, pose, centerX, centerY, progress, 0xFFF4F4F4);
        graphics.flush();
    }

    private static void drawArc(VertexConsumer vertices, Matrix4f pose, float centerX, float centerY,
                                float fraction, int color) {
        float end = fraction * RING_SEGMENTS;
        for (int segment = 0; segment < end; segment++) {
            float startAngle = segment * Mth.TWO_PI / RING_SEGMENTS;
            float endAngle = Math.min(segment + 1, end) * Mth.TWO_PI / RING_SEGMENTS;
            vertex(vertices, pose, centerX, centerY, RING_OUTER, startAngle, color);
            vertex(vertices, pose, centerX, centerY, RING_INNER, startAngle, color);
            vertex(vertices, pose, centerX, centerY, RING_INNER, endAngle, color);
            vertex(vertices, pose, centerX, centerY, RING_OUTER, endAngle, color);
        }
    }

    private static void vertex(VertexConsumer vertices, Matrix4f pose, float centerX, float centerY,
                               float radius, float angle, int color) {
        vertices.vertex(pose, centerX + Mth.sin(angle) * radius, centerY - Mth.cos(angle) * radius, 0)
                .color(color).endVertex();
    }
}
