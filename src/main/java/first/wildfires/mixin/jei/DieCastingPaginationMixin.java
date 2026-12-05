package first.wildfires.mixin.jei;

import first.wildfires.Wildfires;
import first.wildfires.jei.DieCastingJeiLayout;
import mezz.jei.api.gui.drawable.IScalableDrawable;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.gui.recipes.RecipeGuiLogic;
import mezz.jei.gui.recipes.RecipeLayoutWithButtons;
import mezz.jei.gui.recipes.layouts.IRecipeLayoutList;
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
        return WILDFIRES_DIE_CASTING.equals(getSelectedRecipeCategory().getRecipeType().getUid())
                ? Math.min(recipesPerPage, 2) : recipesPerPage;
    }

    @ModifyArg(method = "lambda$createRecipeLayoutsWithButtons$2", at = @At(value = "INVOKE",
            target = "Lmezz/jei/api/recipe/IRecipeManager;createRecipeLayoutDrawable(Lmezz/jei/api/recipe/category/IRecipeCategory;Ljava/lang/Object;Lmezz/jei/api/recipe/IFocusGroup;Lmezz/jei/api/gui/drawable/IScalableDrawable;I)Ljava/util/Optional;"),
            index = 4)
    private int wildfires$thinDieCastingCardBorder(IRecipeCategory<?> category, Object recipe, IFocusGroup focuses,
                                                    IScalableDrawable background, int border) {
        return WILDFIRES_DIE_CASTING.equals(category.getRecipeType().getUid()) ? DieCastingJeiLayout.CARD_BORDER : border;
    }
}
