package first.wildfires.bow;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.math.Axis;
import first.wildfires.Wildfires;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.io.InputStream;

/**
 * 压弯小游戏的悬浮窗（HUD 叠加，不是独立界面）。
 *
 * <h2>2026-11-17 老大重新设计</h2>
 *
 * <ul>
 *   <li><b>按住 Shift</b> 时，在准星<b>上方</b>显示弧形判定轨道</li>
 *   <li>指针沿着弧线往返移动，温度对应的红黄绿黑判定区与轨道同弧度</li>
 *   <li><b>松开 Shift 就消失</b></li>
 *   <li>黄区、绿区放在<b>中间</b>，两端是红区</li>
 * </ul>
 *
 * <h2>为什么不用 Screen</h2>
 *
 * <p>{@code Screen} 会暂停单人游戏、解锁鼠标、挡住世界 —— 对一个「按住键就出现的小条」来说太重了。
 * 改成 HUD 叠加之后：游戏不暂停、鼠标不解锁、松开 Shift 立即隐藏。
 */
@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BowBendHud {

    private static final int ARC_BASE_ABOVE_CROSSHAIR = 43;
    private static final int ARC_TEXTURE_WIDTH = 128;
    private static final int ARC_TEXTURE_HEIGHT = 32;
    private static final int ARC_TEXTURE_BASE = 28;
    private static final double TANGENT_SAMPLE_RADIUS = 4.0D;
    private static final ResourceLocation TRACK_TEXTURE = texture("track");
    private static final ResourceLocation ZONES_TEXTURE = Wildfires.rl("textures/gui/bow_bend/runtime_zones");
    private static BowBendTrack track;
    private static DynamicTexture zonesTexture;
    private static int lastZoneTemperature = Integer.MIN_VALUE;
    private static boolean lastZoneDry;
    private static final int SLIDER_SHADOW = 0xF0181C20;
    private static final int SLIDER = 0xFFF3F7FA;

    private BowBendHud() {
    }

    @SubscribeEvent
    public static void onResourceReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            if (zonesTexture != null) {
                Minecraft.getInstance().getTextureManager().release(ZONES_TEXTURE);
                zonesTexture = null;
            }
            track = null;
        });
    }

    /** 这个悬浮窗现在该不该显示。 */
    public static boolean shouldShow() {
        if (!BowBendClient.isActive()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) {
            return false;
        }
        // ★ 老大要求：「手持弓臂按住 shift 时出现」—— 手上不是弓臂就不显示。
        if (!(mc.player.getMainHandItem().getItem() instanceof BowArmItem)) {
            return false;
        }
        // ★ 松开 Shift 就消失。
        //   注意这里判断的是「现在是否按着」，不是「刚刚按下」的边沿 ——
        //   所以"按着 Shift 进入"不会因为一进来就是按着的状态而立刻退出，
        //   而是会一直显示，直到松手。
        return mc.options.keyShift.isDown();
    }

    /** 画温度对应的弧形判定区和沿弧线滑动的长指针。 */
    public static void render(GuiGraphics graphics, int screenW, int screenH, float partialTick) {
        BowBendClient.Session session = BowBendClient.current();
        if (session == null) {
            return;
        }

        int centerX = screenW / 2;
        int baseY = screenH / 2 - ARC_BASE_ABOVE_CROSSHAIR;
        int left = centerX - ARC_TEXTURE_WIDTH / 2;
        int top = baseY - ARC_TEXTURE_BASE;
        if (track == null) {
            track = loadTrack();
        }
        updateZones(session.dry(), BowBendClient.temperatureAt(partialTick));
        blitTrack(graphics, TRACK_TEXTURE, left, top);
        blitTrack(graphics, ZONES_TEXTURE, left, top);

        double position = BowBendGame.pointerPositionSmooth(
            BowBendClient.elapsedTicks(), partialTick, session.round());
        drawPointer(graphics, left, top, position);
    }

    private static void drawPointer(GuiGraphics graphics, int left, int top, double position) {
        double column = track.columnAt(position);
        double scaleX = ARC_TEXTURE_WIDTH / (double) track.width;
        double scaleY = ARC_TEXTURE_HEIGHT / (double) track.height;
        double x = left + (column + 0.5D) * scaleX;
        double y = top + track.centerYAt(column) * scaleY;

        // Sample the same arc that is colored below. A short span smooths its pixel steps.
        double before = Math.max(track.firstColumn, column - TANGENT_SAMPLE_RADIUS);
        double after = Math.min(track.lastColumn, column + TANGENT_SAMPLE_RADIUS);
        double tangentX = (after - before) * scaleX;
        double tangentY = (track.centerYAt(after) - track.centerYAt(before)) * scaleY;

        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0D);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(tangentY, tangentX)));
        graphics.fill(-3, -11, 3, 11, SLIDER_SHADOW);
        pose.translate(-1.5D, 0.0D, 0.0D);
        graphics.fill(0, -9, 3, 9, SLIDER);
        pose.popPose();
    }

    private static ResourceLocation texture(String name) {
        return Wildfires.rl("textures/gui/bow_bend/" + name + ".png");
    }

    private static void updateZones(boolean dry, double temperature) {
        int roundedTemperature = (int) Math.round(Math.max(0.0D,
            Math.min(BowBendGame.NORMAL_ZONE_TEMPERATURE, temperature)));
        if (zonesTexture != null && roundedTemperature == lastZoneTemperature && dry == lastZoneDry) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (zonesTexture == null) {
            zonesTexture = new DynamicTexture(new NativeImage(track.width, track.height, false));
            minecraft.getTextureManager().register(ZONES_TEXTURE, zonesTexture);
        }
        NativeImage pixels = zonesTexture.getPixels();
        for (int x = 0; x < track.width; x++) {
            int color = zoneColor(BowBendGame.zoneAt(track.positionAt(x), dry, roundedTemperature));
            for (int y = 0; y < track.height; y++) {
                int alpha = track.alphaAt(x, y);
                pixels.setPixelRGBA(x, y, alpha == 0 ? 0 : (alpha << 24) | color);
            }
        }
        zonesTexture.upload();
        lastZoneTemperature = roundedTemperature;
        lastZoneDry = dry;
    }

    private static BowBendTrack loadTrack() {
        try {
            Resource resource = Minecraft.getInstance().getResourceManager().getResource(TRACK_TEXTURE)
                .orElseThrow(() -> new IllegalStateException("Missing bow-bend track texture"));
            try (InputStream input = resource.open(); NativeImage mask = NativeImage.read(input)) {
                return new BowBendTrack(mask.getWidth(), mask.getHeight(), (x, y) -> mask.getPixelRGBA(x, y) >>> 24);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load bow-bend track texture", exception);
        }
    }

    private static int zoneColor(BowBendGame.Zone zone) {
        return switch (zone) {
            case RED -> 0x515BE0;
            case YELLOW -> 0x52CFFF;
            case GREEN -> 0x75C653;
            case BLACK -> 0x0A0908;
        };
    }

    private static void blitTrack(GuiGraphics graphics, ResourceLocation texture, int left, int top) {
        graphics.blit(texture, left, top,
            ARC_TEXTURE_WIDTH, ARC_TEXTURE_HEIGHT,
            0, 0, track.width, track.height,
            track.width, track.height);
    }
}
