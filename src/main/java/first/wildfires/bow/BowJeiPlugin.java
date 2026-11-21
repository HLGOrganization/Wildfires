package first.wildfires.bow;

import first.wildfires.Wildfires;
import first.wildfires.register.BowRegister;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@JeiPlugin
public final class BowJeiPlugin implements IModPlugin {

    @Override
    public @NotNull ResourceLocation getPluginUid() {
        return Wildfires.rl("bow_jei_plugin");
    }

    @Override
    public void registerRecipes(@NotNull IRecipeRegistration registration) {
        ItemStack arm = new ItemStack(BowRegister.BOW_ARM.get());
        BowArmItem.setStage(arm, BowArmStages.Stage.DRIED);

        NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(Ingredient.of(arm));
        ingredients.add(BowString.jeiIngredient());

        CraftingRecipe displayOnly = new ShapelessRecipe(
            Wildfires.rl("bow_display"), "wildfires", CraftingBookCategory.MISC,
            new ItemStack(BowRegister.BOW.get()), ingredients);
        registration.addRecipes(RecipeTypes.CRAFTING, List.of(displayOnly));
    }
}
