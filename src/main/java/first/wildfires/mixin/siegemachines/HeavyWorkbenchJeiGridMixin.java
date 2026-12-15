package first.wildfires.mixin.siegemachines;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "ru.magistu.siegemachines.plugins.jei.SiegeWorkbenchRecipeCategory", remap = false)
abstract class HeavyWorkbenchJeiGridMixin {
    private static final String LAYOUT =
            "setRecipe(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;Lru/magistu/siegemachines/item/recipes/SiegeWorkbenchRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V";
    private static final String ADD_SLOT =
            "Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;addSlot(Lmezz/jei/api/recipe/RecipeIngredientRole;II)Lmezz/jei/api/gui/builder/IRecipeSlotBuilder;";

    // Individual primitive arguments avoid generated Args classes, which the
    // Forge/JEI class loading path could not resolve in this mod combination.
    @ModifyArg(method = LAYOUT, at = @At(value = "INVOKE", target = ADD_SLOT), index = 1, require = 0)
    private int wildfires$alignHeavyWorkbenchSlotX(int x) {
        return x + 1;
    }

    @ModifyArg(method = LAYOUT, at = @At(value = "INVOKE", target = ADD_SLOT), index = 2, require = 0)
    private int wildfires$alignHeavyWorkbenchSlotY(int y) {
        return y + 1;
    }
}
