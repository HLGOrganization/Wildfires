package first.wildfires.mixin.jei;

import first.wildfires.Wildfires;
import first.wildfires.jei.DieCastingJeiLayout;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.common.Internal;
import mezz.jei.common.config.IClientConfig;
import mezz.jei.common.util.ImmutableRect2i;
import mezz.jei.gui.elements.GuiIconButton;
import mezz.jei.gui.recipes.IRecipeGuiLogic;
import mezz.jei.gui.recipes.RecipeLayoutWithButtons;
import mezz.jei.gui.recipes.RecipesGui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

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

    @Shadow
    private AbstractContainerMenu getParentContainerMenu() {
        throw new AssertionError();
    }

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
        wildfires$compactHeader = false;
        if (dieCasting && maxHeight > 0) {
            // Query the same page that JEI will lay out below, before it positions the title and buttons.
            List<RecipeLayoutWithButtons<?>> cards = logic.getVisibleRecipeLayoutsWithButtons(maxHeight, 4, getParentContainerMenu());
            int rows = logic.getRecipesPerPage();
            int cardsHeight = (rows - cards.size()) * (category.getHeight() + 2 * DieCastingJeiLayout.CARD_BORDER);
            for (RecipeLayoutWithButtons<?> card : cards) {
                cardsHeight += card.recipeLayout().getRectWithBorder().getHeight();
            }
            wildfires$compactHeader = maxHeight < DieCastingJeiLayout.desiredPanelHeight(cardsHeight, rows, false);
            int desired = DieCastingJeiLayout.desiredPanelHeight(cardsHeight, rows, wildfires$compactHeader);
            target = wildfires$fitDieCastingPanel(target, Math.min(desired, maxHeight), config);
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
    private ImmutableRect2i wildfires$fitDieCastingPanel(ImmutableRect2i base, int panelHeight, IClientConfig config) {
        int centeredY = base.getY() + (base.getHeight() - panelHeight) / 2;
        int lowestY = height - DieCastingJeiLayout.bottomMargin(config) - panelHeight;
        int y = Math.max(DieCastingJeiLayout.TAB_MARGIN, Math.min(centeredY, lowestY));
        return new ImmutableRect2i(base.getX(), y, base.getWidth(), panelHeight);
    }
}
