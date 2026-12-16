package first.wildfires.storage;

import net.dries007.tfc.common.capabilities.heat.HeatCapability;
import net.dries007.tfc.util.calendar.Calendars;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.dries007.tfc.common.recipes.inventory.ItemStackInventory;
import net.minecraft.nbt.ListTag;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

public final class GiantCanProcessing {
    private static final ThreadLocal<ItemStack> SAFE_MELT = new ThreadLocal<>();
    private GiantCanProcessing() {}

    public static boolean isSealingRecipe(ResourceLocation id) {
        return id != null && id.getNamespace().equals("wildfires")
                && (id.getPath().equals("sealing/giant_can") || id.getPath().equals("sealing/small_can"));
    }

    public static boolean hotOpenCan(ItemStack stack) {
        var heat = HeatCapability.get(stack);
        return capacity(stack) > 0 && "filling".equals(stage(stack)) && heat != null && heat.getTemperature() > 200.0F;
    }

    public static String stage(ItemStack stack) {
        var root = stack.getTag();
        String stage = root == null ? "" : root.getCompound("BlockStateTag").getString("stage");
        return stage.isEmpty() ? "filling" : stage;
    }

    public static boolean isCan(ItemStack stack) {
        return capacity(stack) > 0;
    }

    public static boolean hasContents(ItemStack stack) {
        if (!isCan(stack)) return false;
        CompoundTag data = BlockItem.getBlockEntityData(stack);
        return data != null && !data.getCompound("Inventory").getList("Items", Tag.TAG_COMPOUND).isEmpty();
    }

    public static boolean needsSafeCrucible(ItemStack input) {
        return SAFE_MELT.get() != input && hasContents(input);
    }

    private static HeatingRecipe findCanRecipe(ItemStack input) {
        ItemStack previous = SAFE_MELT.get();
        SAFE_MELT.set(input);
        try {
            return HeatingRecipe.getRecipe(input);
        } finally {
            if (previous == null) SAFE_MELT.remove(); else SAFE_MELT.set(previous);
        }
    }

    private static int capacity(ItemStack stack) {
        return stack.getItem() instanceof GiantCanItem item && item.getBlock() instanceof GiantCan block ? block.slots() : 0;
    }

    public static void setStage(ItemStack stack, GiantCan.Stage stage) {
        stack.getOrCreateTagElement("BlockStateTag").putString("stage", stage.getSerializedName());
    }

    public static ItemStack advance(ItemStack source, ItemStack recipeResult) {
        int size = capacity(source);
        if (size == 0 || capacity(recipeResult) != size) return recipeResult;
        ItemStack output = recipeResult.copy();
        var oldData = BlockItem.getBlockEntityData(source);
        boolean finished = output.getTag() == null || !output.getTag().contains("SequencedAssembly", Tag.TAG_COMPOUND);
        if (oldData != null) {
            CompoundTag next = oldData.copy();
            next.remove("PryHits");
            if (finished) {
                var inventory = contents(source, size);
                long now = Calendars.SERVER.getTicks();
                for (int i = 0; i < size; i++) {
                    inventory.setStackInSlot(i, PausedFood.freeze(inventory.getStackInSlot(i), now));
                }
                next.put("Inventory", inventory.serializeNBT());
            }
            BlockItem.setBlockEntityData(output, GiantCan.storageType, next);
        }
        setStage(output, finished ? GiantCan.Stage.SEALED : GiantCan.Stage.FILLING);
        var from = HeatCapability.get(source);
        var to = HeatCapability.get(output);
        if (from != null && to != null) to.setTemperature(from.getTemperature());
        return output;
    }

    public static int meltAmount(ItemStack stack) {
        int size = capacity(stack);
        if (size == 0 || !"sealed".equals(stage(stack)) && !"filling".equals(stage(stack))) return 0;
        boolean sealed = "sealed".equals(stage(stack));
        // If the lid has been fed in but sealing isn't complete, it is lost when melting the body.
        return (size == 4 ? 500 : 800) + (sealed ? 200 : 0);
    }

    private static ItemStackHandler contents(ItemStack stack, int size) {
        ItemStackHandler inventory = new ItemStackHandler(size);
        CompoundTag data = BlockItem.getBlockEntityData(stack);
        if (data != null && data.contains("Inventory", Tag.TAG_COMPOUND)) {
            var nbt = data.getCompound("Inventory").copy();
            nbt.putInt("Size", size);
            inventory.deserializeNBT(nbt);
        }
        return inventory;
    }

    public static boolean meltCan(ServerLevel level, BlockPos pos, IItemHandlerModifiable input, int slot,
            ItemStack can, float temperature, BiPredicate<FluidStack, IFluidHandler.FluidAction> output) {
        if (can.getCount() != 1 || meltAmount(can) == 0 || temperature <= 0F) return false;
        HeatingRecipe recipe = findCanRecipe(can);
        if (recipe == null || !recipe.isValidTemperature(temperature)) return false;
        FluidStack liquid = recipe.assembleFluid(new ItemStackInventory(can));
        if (liquid.isEmpty() || !output.test(liquid, IFluidHandler.FluidAction.SIMULATE)) return false;

        var blockEntity = level.getBlockEntity(pos);
        var state = level.getBlockState(pos);
        CompoundTag canTag = can.getTag() == null ? null : can.getTag().copy();
        List<ItemEntity> spawned = new ArrayList<>();
        var stored = contents(can, capacity(can));
        long now = Calendars.SERVER.getTicks();
        boolean allSpawned = true;
        for (int i = 0; i < stored.getSlots(); i++) {
            ItemStack content = PausedFood.thaw(stored.getStackInSlot(i), now);
            if (content.isEmpty()) continue;
            ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, content);
            drop.setDefaultPickUpDelay();
            double angle = level.random.nextDouble() * Math.PI * 2;
            drop.setDeltaMovement(Math.cos(angle) * 0.24, 0.33, Math.sin(angle) * 0.24);
            if (!level.addFreshEntity(drop)) {
                allSpawned = false;
                break;
            }
            spawned.add(drop);
        }
        if (allSpawned && level.getBlockEntity(pos) == blockEntity && level.getBlockState(pos) == state
                && input.getStackInSlot(slot) == can && can.getCount() == 1
                && java.util.Objects.equals(canTag, can.getTag())
                && output.test(liquid, IFluidHandler.FluidAction.SIMULATE)
                && output.test(liquid, IFluidHandler.FluidAction.EXECUTE)) {
            input.setStackInSlot(slot, ItemStack.EMPTY);
            return true;
        }
        spawned.forEach(ItemEntity::discard);
        return false;
    }

    public static void meltInCrucible(ServerLevel level, BlockPos pos, IItemHandlerModifiable inv) {
        if (!(inv instanceof IFluidHandler fluidHandler)) return;
        // Only the crucible's nine heating inputs, never its mold slot.
        for (int slot = 0; slot < Math.min(9, inv.getSlots()); slot++) {
            ItemStack can = inv.getStackInSlot(slot);
            if (!isCan(can)) continue;
            var heat = HeatCapability.get(can);
            if (heat == null) continue;
            meltCan(level, pos, inv, slot, can, heat.getTemperature(),
                    (liquid, action) -> fluidHandler.fill(liquid, action) == liquid.getAmount());
        }
    }

    public static void meltInForge(ServerLevel level, BlockPos pos, IItemHandlerModifiable inv, int slot, ItemStack can) {
        var heat = HeatCapability.get(can);
        if (heat == null || inv.getSlots() < 14 || slot < 5 || slot > 9) return;
        float temperature = heat.getTemperature();
        meltCan(level, pos, inv, slot, can, temperature, (liquid, action) -> {
            // Native forge pours into slots 10..13. Run the native pouring helper on detached copies;
            // commit those copies only when the whole volume is accepted. It can never spill the rest.
            ItemStackHandler copies = new ItemStackHandler(4);
            for (int i = 0; i < 4; i++) copies.setStackInSlot(i, inv.getStackInSlot(10 + i).copy());
            FluidStack remaining = liquid.copy();
            for (int i = 0; i < 4 && !remaining.isEmpty(); i++) {
                remaining = Helpers.mergeOutputFluidIntoSlot(copies, remaining, temperature, i);
            }
            if (!remaining.isEmpty()) return false;
            if (action.execute()) {
                for (int i = 0; i < 4; i++) {
                    if (!copies.getStackInSlot(i).serializeNBT().equals(inv.getStackInSlot(10 + i).serializeNBT())) {
                        inv.setStackInSlot(10 + i, copies.getStackInSlot(i));
                    }
                }
            }
            return true;
        });
    }
}
