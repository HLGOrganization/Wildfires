package first.wildfires.bow;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class WoodenCogBowItem extends BowItem {
    static final String KEY_RANGE = "BowRange";

    public WoodenCogBowItem(Properties properties) {
        super(properties);
    }

    public static int getBendLevel(ItemStack stack) {
        var tag = stack.getTag();
        return tag == null ? 0 : BowStats.clampLevel(tag.getInt(BowArmStages.KEY_BEND_LEVEL));
    }

    public static boolean isOverburned(ItemStack stack) {
        var tag = stack.getTag();
        return tag != null && tag.getBoolean(BowArmStages.KEY_OVERBURNED);
    }

    public static boolean isOiled(ItemStack stack) {
        var tag = stack.getTag();
        return tag != null && tag.getBoolean(BowArmStages.KEY_OILED);
    }

    public static double getRangeBonus(ItemStack stack) {
        var tag = stack.getTag();
        if (tag == null || !tag.contains(KEY_RANGE, Tag.TAG_ANY_NUMERIC)) {
            return BowStats.RANGE_BONUS;
        }
        double bonus = tag.getDouble(KEY_RANGE);
        return Double.isFinite(bonus) ? Math.max(0.0D, Math.min(BowStats.RANGE_BONUS, bonus)) : BowStats.RANGE_BONUS;
    }

    public static int getFullDrawTicks(ItemStack stack) {
        return BowStats.drawTicksFor(getBendLevel(stack), isOverburned(stack));
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return BowStats.durabilityFor(getBendLevel(stack), isOverburned(stack), isOiled(stack), BowString.ratioOfBow(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        int bend = getBendLevel(stack);
        ChatFormatting quality = bend >= 8 ? ChatFormatting.GREEN : bend >= 5 ? ChatFormatting.YELLOW : ChatFormatting.RED;
        tooltip.add(Component.translatable("wildfires.bow.bend_level", bend, BowStats.MAX_LEVEL).withStyle(quality));
        if (isOverburned(stack)) {
            tooltip.add(Component.translatable("wildfires.bow.overburned").withStyle(ChatFormatting.DARK_RED));
        }
        if (isOiled(stack)) {
            tooltip.add(Component.translatable("wildfires.bow.oiled").withStyle(ChatFormatting.GOLD));
        }
        String material = BowString.materialOfBow(stack);
        if (!material.isEmpty()) {
            tooltip.add(Component.translatable("wildfires.bow.string", Component.translatable("wildfires.bow.string." + material),
                Double.toString(BowString.ratioOfBow(stack))).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("wildfires.bow.durability", stack.getMaxDamage() - stack.getDamageValue(),
            stack.getMaxDamage()).withStyle(ChatFormatting.GRAY));
        double range = getRangeBonus(stack);
        if (range > 0.0D) {
            tooltip.add(Component.translatable("wildfires.bow.range", Double.toString(range)).withStyle(ChatFormatting.AQUA));
        }
    }
}
