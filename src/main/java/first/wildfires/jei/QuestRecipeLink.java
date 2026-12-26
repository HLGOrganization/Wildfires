package first.wildfires.jei;

import dev.fallingcloud.slate.quests.client.view.ItemSpecs;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.logging.LogUtils;

@JeiPlugin
public final class QuestRecipeLink implements IModPlugin {
    private static volatile IJeiRuntime runtime;

    @Mod.EventBusSubscriber(modid = "wildfires", value = Dist.CLIENT)
    public static final class Input {
        private static Screen screen;
        private static Tip hovered;
        private static int mouseX, mouseY;

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void startFrame(ScreenEvent.Render.Pre event) {
            clear();
            mouseX = event.getMouseX();
            mouseY = event.getMouseY();
        }

        @SubscribeEvent
        public static void closing(ScreenEvent.Closing event) { clear(); }

        private static void clear() { screen = null; hovered = null; }

        // Called only at Slate's own clipped tooltip hit, outside the action buttons.
        public static void hover(Tip tip) {
            screen = Minecraft.getInstance().screen;
            hovered = tip;
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void click(ScreenEvent.MouseButtonPressed.Pre event) {
            if (event.getButton() == 0 && Math.abs(mouseX - event.getMouseX()) <= 3
                    && Math.abs(mouseY - event.getMouseY()) <= 3 && open(event.getScreen())) {
                event.setCanceled(true);
            }
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void key(ScreenEvent.KeyPressed.Pre event) {
            if (event.getKeyCode() == org.lwjgl.glfw.GLFW.GLFW_KEY_R && open(event.getScreen())) {
                event.setCanceled(true);
            }
        }

        private static boolean open(Screen current) {
            if (hovered == null || current != screen) return false;
            Tip target = hovered;
            clear();
            return target.open();
        }
    }

    @Override public ResourceLocation getPluginUid() { return new ResourceLocation("wildfires", "quest_recipe"); }
    @Override public void onRuntimeAvailable(IJeiRuntime value) { runtime = value; }
    @Override public void onRuntimeUnavailable() { runtime = null; }

    // Each row owns its tooltip list. Keep the actual task spec, even for decorative icons.
    public static final class Tip extends ArrayList<Component> {
        private final String spec;
        public Tip(List<Component> lines, String spec) {
            super(lines);
            this.spec = spec;
            add(Component.literal("左键或 R 查看 JEI 合成配方").withStyle(net.minecraft.ChatFormatting.GOLD));
        }

        // A native preview can be published before JEI notifies plugins. Resolve it
        // at click time only, so it cannot survive a refresh or a server change.
        private static IJeiRuntime currentRuntime() {
            IJeiRuntime notified = QuestRecipeLink.runtime;
            if (notified != null) return notified;
            try {
                return mezz.jei.common.Internal.getJeiRuntime();
            } catch (IllegalStateException | LinkageError unavailable) {
                return null;
            }
        }

        public boolean open() {
            IJeiRuntime runtime = currentRuntime();
            if (runtime == null) return message("JEI 正在加载，请稍后再试");
            var factory = runtime.getJeiHelpers().getFocusFactory();
            List<IFocus<?>> focuses = new ArrayList<>();
            for (ItemStack stack : ItemSpecs.stacks(spec)) {
                if (!stack.isEmpty()) focuses.add(factory.createFocus(RecipeIngredientRole.OUTPUT,
                        VanillaTypes.ITEM_STACK, stack.copy()));
            }
            if (focuses.isEmpty()) return message("任务目标没有匹配的物品");
            Screen previous = Minecraft.getInstance().screen;
            runtime.getRecipesGui().show(focuses);
            LogUtils.getLogger().info("Wildfires quest JEI: {} outputs, screen changed={}, source={}",
                    focuses.size(), previous != Minecraft.getInstance().screen,
                    runtime == QuestRecipeLink.runtime ? "plugin" : "native-preview");
            if (Minecraft.getInstance().screen == previous) return message("JEI 未找到可显示的合成配方");
            return true;
        }

        private boolean message(String text) {
            var player = Minecraft.getInstance().player;
            if (player != null) player.displayClientMessage(Component.literal(text), true);
            LogUtils.getLogger().info("Wildfires quest JEI: {}", text);
            return true;
        }
    }
}
