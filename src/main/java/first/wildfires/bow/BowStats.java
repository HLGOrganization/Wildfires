package first.wildfires.bow;

import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;

public final class BowStats {
    public static final int BASE_DURABILITY = 150;
    public static final int DURABILITY_PER_LEVEL = 15;
    public static final int MAX_LEVEL = 9;
    public static final int BASE_DRAW_TICKS = 20;
    public static final double RANGE_BONUS = 4.0D;
    public static final double PER_LEVEL = 0.05D;
    public static final double OVERBURN_PENALTY = 0.10D;
    public static final double OIL_DURABILITY_BONUS = 0.25D;

    public static final String ARROW_QUALITY = "WildfiresArrowQuality";
    private static final String ARROW_RANGE = "WildfiresArrowRange";
    private static final String ARROW_OVERBURNED = "WildfiresArrowOverburned";

    private static final double MAX_EXTRA_DAMAGE = 3.0D;
    // Vanilla arrow at 3 blocks/tick, fired level from 1.52 blocks above flat ground in air.
    private static final double FLAT_FULL_DRAW_RANGE = 24.234739D;

    private BowStats() {
    }

    public static int clampLevel(int level) {
        return Math.max(0, Math.min(MAX_LEVEL, level));
    }

    public static double multiplier(int level, boolean overburned) {
        return 1.0D + clampLevel(level) * PER_LEVEL - (overburned ? OVERBURN_PENALTY : 0.0D);
    }

    public static int durabilityFor(int level, boolean overburned, boolean oiled, double stringRatio) {
        double base = BASE_DURABILITY + clampLevel(level) * DURABILITY_PER_LEVEL;
        double condition = 1.0D - (overburned ? OVERBURN_PENALTY : 0.0D)
            + (oiled ? OIL_DURABILITY_BONUS : 0.0D);
        return (int) Math.round(base * condition * stringRatio);
    }

    public static int drawTicksFor(int level, boolean overburned) {
        return (int) Math.round(BASE_DRAW_TICKS / multiplier(level, overburned));
    }

    public static int vanillaChargeTicks(int usedTicks, int fullDrawTicks) {
        return Math.round(BASE_DRAW_TICKS * drawProgress(usedTicks, fullDrawTicks));
    }

    public static float drawProgress(int usedTicks, int fullDrawTicks) {
        return Math.max(0.0F, Math.min(1.0F, (float) usedTicks / fullDrawTicks));
    }

    public static double extraDamage(int level) {
        return MAX_EXTRA_DAMAGE * clampLevel(level) / MAX_LEVEL;
    }

    public static float damageForShot(float damage, int level, boolean overburned) {
        return (float) ((damage + extraDamage(level)) * (overburned ? 1.0D - OVERBURN_PENALTY : 1.0D));
    }

    public static double launchSpeedFactor(double rangeBonus) {
        return 1.0D + rangeBonus / FLAT_FULL_DRAW_RANGE;
    }

    public static void stampArrow(AbstractArrow arrow, ItemStack bow) {
        var data = arrow.getPersistentData();
        data.putInt(ARROW_QUALITY, WoodenCogBowItem.getBendLevel(bow));
        data.putBoolean(ARROW_OVERBURNED, WoodenCogBowItem.isOverburned(bow));
        data.putDouble(ARROW_RANGE, WoodenCogBowItem.getRangeBonus(bow));
    }

    public static double arrowSpeedFactor(AbstractArrow arrow) {
        return launchSpeedFactor(arrow.getPersistentData().getDouble(ARROW_RANGE));
    }

    public static float damageFromArrow(AbstractArrow arrow, float damage) {
        var data = arrow.getPersistentData();
        if (!data.contains(ARROW_QUALITY)) {
            return damage;
        }
        return damageForShot(damage, data.getInt(ARROW_QUALITY), data.getBoolean(ARROW_OVERBURNED));
    }
}
