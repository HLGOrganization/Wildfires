package first.wildfires.jei;

import com.mojang.logging.LogUtils;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

/** Adds navigation to Siege Machines' existing heavy-workbench category without replacing it. */
@JeiPlugin
public final class HeavyWorkbenchJeiPlugin implements IModPlugin {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String SIEGE = "siegemachines";
    private static final String SIEGE_PACKAGE = "ru.magistu.siegemachines.";
    private static final ResourceLocation WORKBENCH = new ResourceLocation(SIEGE, "siege_workbench");

    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation("wildfires", "heavy_workbench_jei");
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        var type = findRecipeType();
        if (type == null) {
            return;
        }
        var item = ForgeRegistries.ITEMS.getValue(WORKBENCH);
        if (item != null && item != Items.AIR) {
            registration.addRecipeCatalysts(type, item);
        }
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        var type = findRecipeType();
        if (type == null) {
            return;
        }
        try {
            // This is optional; avoid linking a hard dependency on Siege Machines.
            var screen = Class.forName(SIEGE_PACKAGE + "client.gui.workbench.SiegeWorkbenchScreen",
                    false, getClass().getClassLoader()).asSubclass(AbstractContainerScreen.class);
            registerArrow(registration, screen, type);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            LOGGER.warn("Could not attach the JEI arrow to the heavy workbench", e);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void registerArrow(IGuiHandlerRegistration registration,
                                      Class<? extends AbstractContainerScreen> screen, RecipeType<?> type) {
        // The arrow pixels are x=90..110, y=35..49 in both the mod and pack textures.
        // A little padding improves hit detection without covering any slots.
        registration.addRecipeClickArea((Class) screen, 88, 32, 25, 21, type);
    }

    private RecipeType<?> findRecipeType() {
        if (!ModList.get().isLoaded(SIEGE)) {
            return null;
        }
        try {
            var category = Class.forName(SIEGE_PACKAGE + "plugins.jei.SiegeWorkbenchRecipeCategory",
                    true, getClass().getClassLoader());
            Object type = category.getField("RECIPE_TYPE").get(null);
            return type instanceof RecipeType<?> recipeType ? recipeType : null;
        } catch (ReflectiveOperationException | LinkageError e) {
            LOGGER.warn("Could not find Siege Machines' native JEI recipe type", e);
            return null;
        }
    }
}
