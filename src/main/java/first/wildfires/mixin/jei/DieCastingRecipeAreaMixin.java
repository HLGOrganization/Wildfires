package first.wildfires.mixin.jei;

import first.wildfires.Wildfires;
import first.wildfires.jei.DieCastingJeiLayout;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.common.Internal;
import mezz.jei.common.config.IClientConfig;
import mezz.jei.common.util.ImmutableRect2i;
import mezz.jei.gui.elements.GuiIconButton;
import mezz.jei.gui.recipes.IRecipeGuiLogic;
import mezz.jei.gui.recipes.RecipesGui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RecipesGui.class, remap = false)
public abstract class DieCastingRecipeAreaMixin extends Screen {
    @Unique private static final ResourceLocation WILDFIRES_DIE_CASTING = Wildfires.rl("die_casting");

    @Shadow @Final private IRecipeGuiLogic logic;
    @Shadow @Final private GuiIconButton previousRecipeCategory;
    @Shadow @Final private GuiIconButton nextRecipeCategory;
    @Shadow @Final private GuiIconButton previousPage;
    @Shadow @Final private GuiIconButton nextPage;
    @Shadow private boolean init;
    @Shadow private int headerHeight;
    @Shadow private ImmutableRect2i idealArea;
    @Shadow private ImmutableRect2i area;

    @Unique private ImmutableRect2i wildfires$regularArea;
    @Unique private ImmutableRect2i wildfires$lastArea;
    @Unique private int wildfires$regularHeaderHeight;
    @Unique private boolean wildfires$compactHeader;

    protected DieCastingRecipeAreaMixin(Component title) {
        super(title);
    }

    @Inject(method = "updateLayout", at = @At("HEAD"))
    private void wildfires$fitTwoDieCastingRecipes(CallbackInfo ci) {
        if (!init) {
            return;
        }
        // JEI replaces idealArea when it reinitializes the screen after a resize.
        if (idealArea != wildfires$lastArea) {
            wildfires$regularArea = idealArea;
            wildfires$regularHeaderHeight = headerHeight;
        }
        ImmutableRect2i target = wildfires$regularArea;
        IRecipeCategory<?> category = logic.getSelectedRecipeCategory();
        boolean dieCasting = WILDFIRES_DIE_CASTING.equals(category.getRecipeType().getUid());
        IClientConfig config = Internal.getJeiClientConfigs().getClientConfig();
        int maxHeight = DieCastingJeiLayout.maxPanelHeight(height, config);
        wildfires$compactHeader = dieCasting && maxHeight > 0 && DieCastingJeiLayout.usesCompactHeader(maxHeight);
        if (dieCasting && maxHeight > 0) {
            target = wildfires$fitDieCastingPanel(target, category.getHeight(), maxHeight, config);
        }
        if (target.getY() != idealArea.getY() || target.getHeight() != idealArea.getHeight()) {
            int dy = target.getY() - idealArea.getY();
            previousRecipeCategory.setY(previousRecipeCategory.getY() + dy);
            nextRecipeCategory.setY(nextRecipeCategory.getY() + dy);
            area = new ImmutableRect2i(area.getX(), target.getY(), area.getWidth(), target.getHeight());
        }
        wildfires$positionNavigation();
        idealArea = target;
        wildfires$lastArea = target;
    }

    @Unique
    private void wildfires$positionNavigation() {
        int categoryY = previousRecipeCategory.getY();
        int rowHeight = previousRecipeCategory.getHeight() + 2;
        int pageY = wildfires$compactHeader ? categoryY : categoryY + rowHeight;
        previousPage.setY(pageY);
        nextPage.setY(pageY);
        if (wildfires$compactHeader) {
            previousPage.setX(nextPage.getX() - previousPage.getWidth() - 36);
            nextRecipeCategory.setX(previousPage.getX() - nextRecipeCategory.getWidth() - 3);
        } else {
            previousPage.setX(previousRecipeCategory.getX());
            nextRecipeCategory.setX(nextPage.getX());
        }
        headerHeight = wildfires$compactHeader ? wildfires$regularHeaderHeight - rowHeight : wildfires$regularHeaderHeight;
    }

    @Inject(method = "getRecipeLayoutsArea", at = @At("RETURN"), cancellable = true)
    private void wildfires$tightenBodyPadding(CallbackInfoReturnable<ImmutableRect2i> cir) {
        if (wildfires$compactHeader) {
            // Use one extra pixel above the cards and two at the bottom of the panel.
            ImmutableRect2i body = cir.getReturnValue();
            cir.setReturnValue(new ImmutableRect2i(body.getX(), body.getY() - 1, body.getWidth(), body.getHeight() + 3));
        }
    }

    @Unique
    private ImmutableRect2i wildfires$fitDieCastingPanel(ImmutableRect2i base, int recipeHeight, int maxHeight,
                                                        IClientConfig config) {
        int twoCards = 2 * (recipeHeight + 2 * DieCastingJeiLayout.CARD_BORDER);
        int desired = DieCastingJeiLayout.panelInsets(maxHeight) + twoCards + 3 * DieCastingJeiLayout.RECIPE_GAP;
        int panelHeight = Math.min(desired, maxHeight);
        int centeredY = base.getY() + (base.getHeight() - panelHeight) / 2;
        int lowestY = height - DieCastingJeiLayout.bottomMargin(config) - panelHeight;
        int y = Math.max(DieCastingJeiLayout.TAB_MARGIN, Math.min(centeredY, lowestY));
        return new ImmutableRect2i(base.getX(), y, base.getWidth(), panelHeight);
    }
}
