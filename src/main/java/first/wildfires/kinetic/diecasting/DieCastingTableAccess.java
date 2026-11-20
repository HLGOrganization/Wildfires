package first.wildfires.kinetic.diecasting;

import first.wildfires.kinetic.diecasting.recipe.DieCastingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fluids.FluidStack;

/** Optional bridge to a Create Metallurgy casting table. */
public interface DieCastingTableAccess {
    ResourceLocation CASTING_TABLE = new ResourceLocation("createmetallurgy", "casting_table");

    ItemStack wildfires$lowerMold();

    FluidStack wildfires$fluid();

    boolean wildfires$canPress();

    boolean wildfires$hasPressedResult();

    void wildfires$finishPress(int amount, ItemStack result);

    static boolean isCastingTable(BlockEntity table) {
        return CASTING_TABLE.equals(BuiltInRegistries.BLOCK.getKey(table.getBlockState().getBlock()));
    }

    static int requiredAmount(BlockEntity table, ItemStack lower, FluidStack fluid) {
        Level level = table.getLevel();
        if (level == null || !isCastingTable(table) || lower.isEmpty() || fluid.isEmpty()) {
            return 0;
        }
        BlockPos gap = table.getBlockPos().above();
        BlockPos machinePos = gap.above();
        if (!level.hasChunkAt(machinePos) || !level.getBlockState(gap).isAir()
                || !(level.getBlockEntity(machinePos) instanceof DieCastingMachineBlockEntity machine)) {
            return 0;
        }
        DieCastingRecipe recipe = machine.findRecipe(lower, fluid);
        return recipe == null ? 0 : recipe.fluid().getRequiredAmount();
    }
}
