package first.wildfires.mixin.jei;

import first.wildfires.Wildfires;
import first.wildfires.jei.DieCastingJeiLayout;
import mezz.jei.api.gui.drawable.IScalableDrawable;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.common.Internal;
import mezz.jei.common.config.IClientConfig;
import mezz.jei.gui.recipes.RecipeGuiLogic;
import mezz.jei.gui.recipes.RecipeLayoutWithButtons;
import mezz.jei.gui.recipes.layouts.IRecipeLayoutList;
import mezz.jei.gui.recipes.lookups.ILookupState;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = RecipeGuiLogic.class, remap = false)
public abstract class DieCastingPaginationMixin {
    @Unique
    private static final ResourceLocation WILDFIRES_DIE_CASTING = Wildfires.rl("die_casting");

    @Shadow private IRecipeLayoutList cachedRecipeLayoutsWithButtons;
    @Shadow private ILookupState state;
    @Unique private int wildfires$lastDieCastingHeight = -1;

    @Shadow
    public abstract IRecipeCategory<?> getSelectedRecipeCategory();

    @Inject(method = "getVisibleRecipeLayoutsWithButtons", at = @At("HEAD"))
    private void wildfires$rebuildDieCastingCardsAfterResize(int height, int gap, AbstractContainerMenu menu,
                                                            CallbackInfoReturnable<List<RecipeLayoutWithButtons<?>>> cir) {
        IRecipeCategory<?> category = getSelectedRecipeCategory();
        if (WILDFIRES_DIE_CASTING.equals(category.getRecipeType().getUid())
                && category.getHeight() != wildfires$lastDieCastingHeight) {
            wildfires$lastDieCastingHeight = category.getHeight();
            cachedRecipeLayoutsWithButtons = null;
        }
    }

    @ModifyArg(method = "getVisibleRecipeLayoutsWithButtons", at = @At(value = "INVOKE",
            target = "Lmezz/jei/gui/recipes/lookups/ILookupState;setRecipesPerPage(I)V"))
    private int wildfires$limitDieCastingRecipes(int recipesPerPage) {
        IRecipeCategory<?> category = getSelectedRecipeCategory();
        if (!WILDFIRES_DIE_CASTING.equals(category.getRecipeType().getUid())) {
            return recipesPerPage;
        }
        // Fit the tallest possible pair so the page size stays stable when flipping pages.
        int extraHeight = state.getFocusedRecipes().getRecipes().stream()
                .mapToInt(recipe -> DieCastingJeiLayout.extraHeight(category, recipe))
                .filter(extra -> extra > 0).limit(2).sum();
        int twoCards = 2 * (category.getHeight() + 2 * DieCastingJeiLayout.CARD_BORDER) + extraHeight;
        IClientConfig config = Internal.getJeiClientConfigs().getClientConfig();
        int maxHeight = DieCastingJeiLayout.maxPanelHeight(Minecraft.getInstance().getWindow().getGuiScaledHeight(), config);
        return DieCastingJeiLayout.fitsTwoCards(maxHeight, twoCards) ? 2 : 1;
    }

    @ModifyArg(method = "lambda$createRecipeLayoutsWithButtons$2", at = @At(value = "INVOKE",
            target = "Lmezz/jei/api/recipe/IRecipeManager;createRecipeLayoutDrawable(Lmezz/jei/api/recipe/category/IRecipeCategory;Ljava/lang/Object;Lmezz/jei/api/recipe/IFocusGroup;Lmezz/jei/api/gui/drawable/IScalableDrawable;I)Ljava/util/Optional;"),
            index = 4)
    private int wildfires$thinDieCastingCardBorder(IRecipeCategory<?> category, Object recipe, IFocusGroup focuses,
                                                    IScalableDrawable background, int border) {
        return WILDFIRES_DIE_CASTING.equals(category.getRecipeType().getUid()) ? DieCastingJeiLayout.CARD_BORDER : border;
    }
}
