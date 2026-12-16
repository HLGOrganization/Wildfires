package first.wildfires.storage;

import first.wildfires.Wildfires;

import net.dries007.tfc.client.screen.TFCContainerScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Wildfires.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GiantCanScreen extends TFCContainerScreen<GiantCanMenu> {
    private static final ResourceLocation LARGE_CAN_TEXTURE = ResourceLocation.fromNamespaceAndPath("wildfires", "textures/gui/giant_can.png");

    private GiantCanScreen(GiantCanMenu menu, Inventory inventory, Component title) {
        // The large can has its own background; the small can keeps the native 2x2 template.
        super(menu, inventory, title, menu.capacity == 4 ? INVENTORY_2x2 : LARGE_CAN_TEXTURE);
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(GiantCan.menuType, GiantCanScreen::new);
            MenuScreens.register(GiantCan.smallMenuType, GiantCanScreen::new);
            for (ResourceLocation can : new ResourceLocation[] { GiantCan.ID, GiantCan.SMALL_ID }) {
                var item = ForgeRegistries.ITEMS.getValue(can);
                if (item != null) ItemProperties.register(item,
                        ResourceLocation.fromNamespaceAndPath("wildfires", "can_sealed"),
                        (stack, level, entity, seed) -> "sealed".equals(GiantCanProcessing.stage(stack)) ? 1.0F : 0.0F);
            }
        });
    }

}
