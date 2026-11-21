package first.wildfires.bow;

import first.wildfires.Wildfires;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * 压弯悬浮窗的客户端事件。
 *
 * <h2>接哪几个钩子</h2>
 *
 * <ul>
 *   <li>{@link RenderGuiOverlayEvent} 的等价物 —— 这里用
 *       {@code RenderGuiEvent.Post}：每帧画完 HUD 之后叠加我们的条。</li>
 *   <li>{@link InputEvent.MouseButton} —— 右键开始或判定，同时阻断方块默认交互。</li>
 *   <li>{@link TickEvent.ClientTickEvent} —— 超时自动清掉本地会话。</li>
 * </ul>
 *
 * <h2>★ 只在客户端</h2>
 *
 * <p>整个类标了 {@code Dist.CLIENT}，专职处理渲染和输入。
 */
@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE,
    value = Dist.CLIENT)
public final class BowBendClientEvents {

    private BowBendClientEvents() {
    }

    /** 每帧画完 HUD 后叠加悬浮条。 */
    @SubscribeEvent
    public static void onRenderGui(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
        if (!BowBendHud.shouldShow()) {
            return;
        }
        BowBendHud.render(event.getGuiGraphics(),
            event.getWindow().getGuiScaledWidth(),
            event.getWindow().getGuiScaledHeight(),
            event.getPartialTick());
    }

    /** 弓臂按住 Shift 右键才归压弯流程，避免普通右键误触方块或其他物品交互。 */
    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (event.getAction() != org.lwjgl.glfw.GLFW.GLFW_PRESS) {
            return;
        }
        if (event.getButton() != org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            return;
        }

        var minecraft = net.minecraft.client.Minecraft.getInstance();
        if (minecraft.screen != null || minecraft.player == null
            || !(minecraft.player.getMainHandItem().getItem() instanceof BowArmItem)) {
            return;
        }
        if (!minecraft.options.keyShift.isDown()) {
            return;
        }

        event.setCanceled(true);
        boolean judging = BowBendClient.isActive();
        BowBendNetworking.sendRightClick();
        if (judging) {
            BowBendClient.clear();
        }
    }

    /** 生存模式隐藏成品弓自定义属性；创造模式显示完整提示且统一灰色。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBowTooltip(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof WoodenCogBowItem)) {
            return;
        }

        List<Component> tooltip = event.getToolTip();
        boolean creative = event.getEntity() != null && event.getEntity().getAbilities().instabuild;
        if (!creative) {
            // Keep the item name and non-bow details; hide only our custom stat lines.
            tooltip.removeIf(line -> line.getContents() instanceof TranslatableContents translatable
                && translatable.getKey().startsWith("wildfires.bow."));
            return;
        }

        for (int i = 0; i < tooltip.size(); i++) {
            tooltip.set(i, tooltip.get(i).copy().withStyle(ChatFormatting.GRAY));
        }
    }

    /** 客户端 tick：超时就清掉本地会话，免得条一直挂着。 */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!BowBendClient.isActive()) {
            return;
        }
        // 和服务端保持一致：一轮最长 20 秒。
        if (BowBendClient.elapsedTicks() > 20 * 20) {
            BowBendClient.clear();
        }
    }
}
