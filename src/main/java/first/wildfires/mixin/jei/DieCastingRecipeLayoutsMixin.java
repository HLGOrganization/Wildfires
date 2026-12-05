package first.wildfires.mixin.jei;

import first.wildfires.Wildfires;
import first.wildfires.jei.DieCastingJeiLayout;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.common.util.ImmutableRect2i;
import mezz.jei.gui.recipes.RecipeGuiLayouts;
import mezz.jei.gui.recipes.RecipeLayoutWithButtons;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = RecipeGuiLayouts.class, remap = false)
public abstract class DieCastingRecipeLayoutsMixin {
    @Unique private static final ResourceLocation WILDFIRES_DIE_CASTING = Wildfires.rl("die_casting");
    @Shadow @Final private List<RecipeLayoutWithButtons<?>> recipeLayoutsWithButtons;

    @Inject(method = "updateLayout", at = @At(value = "INVOKE",
            target = "Lmezz/jei/gui/recipes/RecipeGuiLayouts;updateRecipeButtonPositions()V"))
    private void wildfires$spaceDieCastingCards(ImmutableRect2i area, int recipesPerPage, CallbackInfo ci) {
        if (recipeLayoutsWithButtons.isEmpty()) {
            return;
        }
        IRecipeLayoutDrawable<?> first = recipeLayoutsWithButtons.get(0).recipeLayout();
        if (!WILDFIRES_DIE_CASTING.equals(first.getRecipeCategory().getRecipeType().getUid())) {
            return;
        }

        int freeHeight = area.getHeight();
        for (RecipeLayoutWithButtons<?> row : recipeLayoutsWithButtons) {
            freeHeight -= row.recipeLayout().getRectWithBorder().getHeight();
        }
        int gap = Math.min(DieCastingJeiLayout.RECIPE_GAP,
                Math.max(0, freeHeight) / (recipeLayoutsWithButtons.size() + 1));
        int top = area.getY() + gap;
        // Move the cards before JEI aligns its bookmark and transfer buttons.
        for (RecipeLayoutWithButtons<?> row : recipeLayoutsWithButtons) {
            IRecipeLayoutDrawable<?> card = row.recipeLayout();
            Rect2i border = card.getRectWithBorder();
            Rect2i content = card.getRect();
            card.setPosition(content.getX(), top + content.getY() - border.getY());
            top += border.getHeight() + gap;
        }
    }
}
