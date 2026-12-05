package first.wildfires.jei;

import mezz.jei.common.config.IClientConfig;
import net.minecraft.util.Mth;

public final class DieCastingJeiLayout {
    public static final int RECIPE_GAP = 18;
    public static final int CARD_BORDER = 1;
    public static final int TAB_MARGIN = 22;
    static final int MIN_CARD_HEIGHT = 83;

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

    public static boolean usesCompactHeader(int panelHeight) {
        int twoCards = 2 * (MIN_CARD_HEIGHT + 2 * CARD_BORDER);
        return panelHeight < RECIPE_AREA_INSETS + twoCards + 3 * RECIPE_GAP;
    }

    public static int panelInsets(int panelHeight) {
        return usesCompactHeader(panelHeight) ? COMPACT_RECIPE_AREA_INSETS : RECIPE_AREA_INSETS;
    }
}
