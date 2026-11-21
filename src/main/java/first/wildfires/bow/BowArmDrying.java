package first.wildfires.bow;

import net.minecraft.world.item.ItemStack;

public final class BowArmDrying {
    private BowArmDrying() {
    }

    public static boolean isUnfinishedArm(ItemStack stack) {
        if (!BowArmItem.isBowArm(stack) || BowArmItem.getStage(stack) == BowArmStages.Stage.DRIED) {
            return false;
        }
        var tag = stack.getTag();
        return tag == null || !tag.getBoolean(BowArmStages.KEY_BURNING);
    }

    public static boolean tickDaylight(ItemStack stack) {
        var tag = stack.getOrCreateTag();
        int current = tag.getInt(BowArmStages.KEY_DRY_TICKS);
        int progress = Math.max(0, Math.min(current, BowArmStages.DRY_TICKS_REQUIRED - 1)) + 1;
        tag.putInt(BowArmStages.KEY_DRY_TICKS, progress);
        return progress == BowArmStages.DRY_TICKS_REQUIRED;
    }

    public static boolean reset(ItemStack stack) {
        var tag = stack.getTag();
        if (tag == null || !tag.contains(BowArmStages.KEY_DRY_TICKS)) {
            return false;
        }
        tag.remove(BowArmStages.KEY_DRY_TICKS);
        return true;
    }

    public static void finish(ItemStack stack) {
        // Older oiled arms only recorded the stage. Preserve their oil bonus before replacing it.
        if (BowArmItem.getStage(stack) == BowArmStages.Stage.OILED) {
            stack.getOrCreateTag().putBoolean(BowArmStages.KEY_OILED, true);
        }
        BowArmItem.setStage(stack, BowArmStages.Stage.DRIED);
        reset(stack);
    }
}
