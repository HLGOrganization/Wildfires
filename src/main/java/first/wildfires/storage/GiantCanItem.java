package first.wildfires.storage;

import net.dries007.tfc.common.capabilities.heat.HeatHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import org.jetbrains.annotations.Nullable;
import java.util.List;

final class GiantCanItem extends BlockItem {
    GiantCanItem(GiantCan block, Properties properties) {
        super(block, properties);
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag tag) {
        // A TFC ingot of iron has heat capacity 2.857; use the body mass.
        int bodyInIngotUnits = ((GiantCan) getBlock()).slots() == 4 ? 5 : 8;
        return new HeatHandler(2.857F * bodyInIngotUnits, 0, 0);
    }

    @Override
    public Component getName(ItemStack stack) {
        String state = GiantCanProcessing.stage(stack);
        if ("sealed".equals(state)) {
            return Component.translatable("item.wildfires.can.sealed", super.getName(stack));
        }
        return Component.translatable("item.wildfires.can.unlidded", super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> text, TooltipFlag flag) {
        super.appendHoverText(stack, level, text, flag);
        var tag = stack.getTag();
        if (tag != null && tag.contains("SequencedAssembly", Tag.TAG_COMPOUND)) {
            int step = tag.getCompound("SequencedAssembly").getInt("Step");
            if (step > 0 && step < 4) text.add(Component.translatable("item.wildfires.can.press_progress", step - 1, 3));
        }
    }
}
