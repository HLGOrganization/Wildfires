package first.wildfires.mixin.jei;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import first.wildfires.jei.DieCastingJeiLayout;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.library.gui.recipes.RecipeLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RecipeLayout.class, remap = false)
public abstract class DieCastingRecipeHeightMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
            target = "Lmezz/jei/api/recipe/category/IRecipeCategory;getHeight()I"))
    private int wildfires$fitCompressor(IRecipeCategory<?> category, Operation<Integer> original,
                                       @Local(argsOnly = true) Object recipe) {
        return original.call(category) + DieCastingJeiLayout.extraHeight(category, recipe);
    }
}
