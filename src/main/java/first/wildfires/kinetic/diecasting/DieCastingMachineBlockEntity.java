package first.wildfires.kinetic.diecasting;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import first.wildfires.kinetic.diecasting.recipe.DieCastingRecipe;
import first.wildfires.register.DieCastingRegister;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.fluids.FluidStack;

import java.util.Comparator;

public final class DieCastingMachineBlockEntity extends KineticBlockEntity {
    // The retracted head is half a block up; the mold extends 3/16 below it.
    private static final float HEAD_TRAVEL = 21.0f / 16.0f;
    private static final Comparator<DieCastingRecipe> RECIPE_ORDER =
            Comparator.comparingInt((DieCastingRecipe recipe) -> recipe.fluid().getRequiredAmount())
                    .thenComparing(DieCastingRecipe::getId);

    private ItemStack upperMold = ItemStack.EMPTY;
    private DieCastingRecipe activeRecipe;
    private DieCastingTableAccess activeTable;
    private ItemStack activeLowerMold = ItemStack.EMPTY;
    private FluidStack activeFluid = FluidStack.EMPTY;
    private int remainingTicks;
    private boolean pressing;
    private float previousHeadOffset;
    private float headOffset;

    public DieCastingMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ItemStack getUpperMold() {
        return upperMold.copy();
    }

    public boolean acceptsUpperMold(ItemStack stack) {
        return level != null && !stack.isEmpty() && level.getRecipeManager()
                .getAllRecipesFor(DieCastingRegister.RECIPE_TYPE.get()).stream()
                .anyMatch(recipe -> recipe.matchesUpperMold(stack));
    }

    public boolean insertUpperMold(ItemStack stack, boolean simulate) {
        if (!upperMold.isEmpty() || !acceptsUpperMold(stack)) {
            return false;
        }
        if (!simulate && !level.isClientSide) {
            upperMold = stack.copyWithCount(1);
            notifyUpdate();
        }
        return true;
    }

    public ItemStack removeUpperMold() {
        if (level == null || level.isClientSide || upperMold.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = upperMold;
        upperMold = ItemStack.EMPTY;
        clearCycle();
        notifyUpdate();
        return removed;
    }

    @Override
    public void destroy() {
        super.destroy();
        ItemStack mold = removeUpperMold();
        if (!mold.isEmpty() && level != null) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), mold);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            previousHeadOffset = headOffset;
            headOffset = Mth.approach(headOffset, pressing ? HEAD_TRAVEL : 0, HEAD_TRAVEL / 5);
            return;
        }

        if (getSpeed() == 0 || upperMold.isEmpty()) {
            stopCycle();
            return;
        }
        DieCastingTableAccess table = findTable();
        if (table == null || !table.wildfires$canPress()) {
            stopCycle();
            return;
        }
        ItemStack lower = table.wildfires$lowerMold();
        FluidStack fluid = table.wildfires$fluid();
        if (activeRecipe != null) {
            // A replaced table, swapped input or recipe reload must not finish an old cycle.
            if (table != activeTable || !ItemStack.isSameItemSameTags(lower, activeLowerMold)
                    || !fluid.isFluidEqual(activeFluid) || fluid.getAmount() < activeRecipe.fluid().getRequiredAmount()
                    || level.getRecipeManager().byKey(activeRecipe.getId()).orElse(null) != activeRecipe) {
                stopCycle();
                return;
            }
            if (--remainingTicks <= 0) {
                table.wildfires$finishPress(activeRecipe.fluid().getRequiredAmount(), activeRecipe.createResult());
                stopCycle();
            }
            return;
        }

        DieCastingRecipe recipe = findRecipe(lower, fluid);
        if (recipe == null || fluid.getAmount() < recipe.fluid().getRequiredAmount()) {
            return;
        }
        activeRecipe = recipe;
        activeTable = table;
        activeLowerMold = lower.copy();
        activeFluid = fluid.copy();
        remainingTicks = recipe.processingTime();
        pressing = true;
        sendData();
    }

    DieCastingRecipe findRecipe(ItemStack lowerMold, FluidStack fluid) {
        if (level == null || upperMold.isEmpty() || lowerMold.isEmpty() || fluid.isEmpty()) {
            return null;
        }
        return level.getRecipeManager().getAllRecipesFor(DieCastingRegister.RECIPE_TYPE.get()).stream()
                // Create's NBT matcher can attach an empty tag to the passed stack.
                .filter(recipe -> recipe.matchesMolds(upperMold, lowerMold) && recipe.fluid().test(fluid.copy()))
                .min(RECIPE_ORDER)
                .orElse(null);
    }

    private DieCastingTableAccess findTable() {
        BlockPos gap = worldPosition.below();
        BlockPos tablePos = gap.below();
        if (!level.hasChunkAt(tablePos) || !level.getBlockState(gap).isAir()) {
            return null;
        }
        BlockEntity below = level.getBlockEntity(tablePos);
        if (below instanceof DieCastingTableAccess table && DieCastingTableAccess.isCastingTable(below)) {
            return table;
        }
        return null;
    }

    private void clearCycle() {
        activeRecipe = null;
        activeTable = null;
        activeLowerMold = ItemStack.EMPTY;
        activeFluid = FluidStack.EMPTY;
        remainingTicks = 0;
        pressing = false;
    }

    private void stopCycle() {
        if (pressing) {
            clearCycle();
            sendData();
        }
    }

    public float getHeadOffset(float partialTicks) {
        return Mth.lerp(partialTicks, previousHeadOffset, headOffset);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition.below(2), worldPosition.offset(1, 1, 1));
    }

    @Override
    protected void write(CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        if (!upperMold.isEmpty()) {
            tag.put("UpperMold", upperMold.save(new CompoundTag()));
        }
        if (clientPacket) {
            tag.putBoolean("Pressing", pressing);
        }
    }

    @Override
    protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        upperMold = ItemStack.of(tag.getCompound("UpperMold")).copyWithCount(1);
        if (clientPacket) {
            pressing = tag.getBoolean("Pressing");
        } else {
            clearCycle();
        }
    }
}
