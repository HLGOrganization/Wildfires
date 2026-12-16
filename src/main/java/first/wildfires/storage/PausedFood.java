package first.wildfires.storage;

import net.dries007.tfc.common.capabilities.food.FoodCapability;
import net.dries007.tfc.common.capabilities.food.FoodHandler;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * The permanent TFC timestamp is only used on a private stored copy so it
 * survives serialization. This marker preserves the original age, including
 * TFC's rounded creation dates, and is removed on every extraction path.
 */
final class PausedFood {
    private static final String AGE = "wildfires:giant_can_food_age";

    private PausedFood() {}

    static ItemStack freeze(ItemStack stack, long now) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack copy = stack.copy();
        var food = FoodCapability.get(copy);
        if (food != null && !food.isRotten() && food.getRottenDate() != FoodHandler.NEVER_DECAY_DATE) {
            copy.getOrCreateTag().putLong(AGE, now - food.getCreationDate());
            FoodCapability.setNeverExpires(copy);
        }
        return copy;
    }

    static ItemStack thaw(ItemStack stack, long now) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack copy = stack.copy();
        var tag = copy.getTag();
        if (tag != null && tag.contains(AGE, Tag.TAG_LONG)) {
            long created = now - tag.getLong(AGE);
            tag.remove(AGE);
            if (tag.isEmpty()) copy.setTag(null);
            // -1 and -2 are special TFC sentinel values, not ordinary dates.
            if (created == FoodHandler.UNKNOWN_CREATION_DATE || created == FoodHandler.NEVER_DECAY_CREATION_DATE) {
                created = -3;
            }
            FoodCapability.setCreationDate(copy, created);
        }
        return copy;
    }
}
