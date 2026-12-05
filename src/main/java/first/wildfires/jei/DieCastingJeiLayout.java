package first.wildfires.jei;

import first.wildfires.kinetic.diecasting.recipe.DieCastingRecipe;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.common.config.IClientConfig;
import net.minecraft.util.Mth;

public final class DieCastingJeiLayout {
    public static final int RECIPE_GAP = 18;
    public static final int CARD_BORDER = 1;
    public static final int TAB_MARGIN = 22;
    static final int MIN_CARD_HEIGHT = 83;
    // Screen projection of the press-to-compressor gap at the normal rendering scale.
    static final int COMPRESSOR_SPACE = 41;

    private static final int MAX_CARD_HEIGHT = 100;
    // JEI 15's category/page buttons and padding occupy 40 GUI pixels above and below its recipe area.
    private static final int RECIPE_AREA_INSETS = 40;
    private static final int COMPACT_RECIPE_AREA_INSETS = 22;

    private DieCastingJeiLayout() {}

    public static int bottomMargin(IClientConfig config) {
        return config.isCenterSearchBarEnabled() ? 28 : 2;
    }

    public static int maxPanelHeight(int windowHeight, IClientConfig config) {
        return Math.min(config.getMaxRecipeGuiHeight(), windowHeight - TAB_MARGIN - bottomMargin(config));
    }

    public static int cardHeight(int windowHeight, IClientConfig config) {
        int panelHeight = maxPanelHeight(windowHeight, config);
        int cardArea = panelHeight - panelInsets(panelHeight) - 3 * RECIPE_GAP;
        return Mth.clamp(cardArea / 2 - 2 * CARD_BORDER, MIN_CARD_HEIGHT, MAX_CARD_HEIGHT);
    }

    public static int extraHeight(IRecipeCategory<?> category, Object recipe) {
        return category instanceof DieCastingRecipeCategory casting && recipe instanceof DieCastingRecipe dieCasting
                && casting.showsCompressor(dieCasting) ? COMPRESSOR_SPACE : 0;
    }

    // Reserve space for two vacuum cards so paging and ingredient lookups cannot resize the panel.
    public static int tallestPairHeight(int cardHeight) {
        return 2 * (cardHeight + COMPRESSOR_SPACE + 2 * CARD_BORDER);
    }

    public static int desiredPanelHeight(int cardsHeight, int rows, boolean compact) {
        int insets = compact ? COMPACT_RECIPE_AREA_INSETS : RECIPE_AREA_INSETS;
        return insets + cardsHeight + (rows + 1) * RECIPE_GAP;
    }

    public static boolean fitsTwoCards(int panelHeight, int cardsHeight) {
        return panelHeight >= panelInsets(panelHeight) + cardsHeight;
    }

    public static boolean usesCompactHeader(int panelHeight) {
        int twoCards = 2 * (MIN_CARD_HEIGHT + 2 * CARD_BORDER);
        return panelHeight < desiredPanelHeight(twoCards, 2, false);
    }

    private static int panelInsets(int panelHeight) {
        return usesCompactHeader(panelHeight) ? COMPACT_RECIPE_AREA_INSETS : RECIPE_AREA_INSETS;
    }
}
