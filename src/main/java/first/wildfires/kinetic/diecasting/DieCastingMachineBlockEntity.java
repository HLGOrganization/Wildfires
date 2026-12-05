package first.wildfires.kinetic.diecasting;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import first.wildfires.kinetic.diecasting.recipe.DieCastingRecipe;
import first.wildfires.mixin.vintageimprovements.VacuumChamberModeAccessor;
import first.wildfires.register.DieCastingRegister;
import net.dries007.tfc.common.capabilities.heat.HeatCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Comparator;

public final class DieCastingMachineBlockEntity extends KineticBlockEntity {
    public static final ResourceLocation VACUUM_PUMP = ResourceLocation.fromNamespaceAndPath("vintageimprovements", "vacuum_chamber");
    // The mold contacts the top of the lower half mold, or the table surface without it.
    private static final float HEAD_TRAVEL = 13.0f / 16.0f;
    private static final float HEAD_TRAVEL_WITHOUT_LOWER_HALF = 1.0f;
    private static final int HEAD_MOVEMENT_TICKS = 5;
    private static final Comparator<DieCastingRecipe> RECIPE_ORDER =
            Comparator.comparingInt(DieCastingRecipe::requiredFluidAmount)
                    .thenComparing(DieCastingRecipe::getId);

    private ItemStack upperMold = ItemStack.EMPTY;
    private DieCastingRecipe activeRecipe;
    private DieCastingTableAccess activeTable;
    private ItemStack activeLowerMold = ItemStack.EMPTY;
    private FluidStack activeFluid = FluidStack.EMPTY;
    private long remainingWork;
    private int retractTicks;
    private boolean pressing;
    private boolean deepStroke;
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
            float travel = deepStroke ? HEAD_TRAVEL_WITHOUT_LOWER_HALF : HEAD_TRAVEL;
            headOffset = Mth.approach(headOffset, pressing ? travel : 0, travel / HEAD_MOVEMENT_TICKS);
            if (pressing && level.getGameTime() % 4 == 0 && !hasCompressor(worldPosition.above(2))) {
                addAirflowParticles();
            }
            return;
        }

        if (retractTicks > 0) {
            retractTicks--;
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
        CompressorMode compressorMode = getCompressorMode();
        if (activeRecipe != null) {
            // A replaced table, swapped input or recipe reload must not finish an old cycle.
            if (table != activeTable || !ItemStack.isSameItemSameTags(lower, activeLowerMold)
                    || !fluid.isFluidEqual(activeFluid) || fluid.getAmount() < activeRecipe.requiredFluidAmount()
                    || level.getRecipeManager().byKey(activeRecipe.getId()).orElse(null) != activeRecipe
                    || !compressorMode.allows(activeRecipe)) {
                stopCycle();
                return;
            }
            // A regular tick processes two work units. Pressurizing adds one.
            remainingWork -= compressorMode == CompressorMode.PRESSURIZING ? 3 : 2;
            if (remainingWork <= 0) {
                ItemStack result = activeRecipe.createResult();
                int fluidAmount = activeRecipe.requiredFluidAmount();
                if (fluidAmount > 0) {
                    HeatCapability.setTemperature(result, 800.0F);
                }
                table.wildfires$finishPress(fluidAmount, result, activeRecipe.consumesLower());
                if (table.wildfires$hasPressedResult() && level instanceof ServerLevel server) {
                    // The table is two blocks below the press. Release steam just above its surface.
                    server.sendParticles(ParticleTypes.CLOUD, worldPosition.getX() + 0.5, worldPosition.getY() - 0.9,
                            worldPosition.getZ() + 0.5, 16, 0.24, 0.06, 0.24, 0.055);
                    AllSoundEvents.STEAM.playOnServer(server, worldPosition.below(2), 0.8F, 1.0F);
                    retractTicks = HEAD_MOVEMENT_TICKS;
                }
                stopCycle();
            }
            return;
        }

        DieCastingRecipe recipe = findRecipe(lower, fluid, compressorMode);
        if (recipe == null || fluid.getAmount() < recipe.requiredFluidAmount()) {
            return;
        }
        activeRecipe = recipe;
        activeTable = table;
        activeLowerMold = lower.copy();
        activeFluid = fluid.copy();
        remainingWork = recipe.processingTime() * 2L;
        deepStroke = !DieCastingTableAccess.isHalfMold(lower);
        pressing = true;
        sendData();
    }

    DieCastingRecipe findRecipe(ItemStack lowerMold, FluidStack fluid) {
        // The casting table can reserve fluid before its compressor is configured.
        return findRecipe(lowerMold, fluid, null);
    }

    private DieCastingRecipe findRecipe(ItemStack lowerMold, FluidStack fluid, CompressorMode compressorMode) {
        if (level == null || upperMold.isEmpty() || lowerMold.isEmpty()) {
            return null;
        }
        return level.getRecipeManager().getAllRecipesFor(DieCastingRegister.RECIPE_TYPE.get()).stream()
                .filter(recipe -> recipe.matchesMolds(upperMold, lowerMold) && recipe.matchesFluid(fluid))
                .filter(recipe -> compressorMode == null || compressorMode.allows(recipe))
                .min(RECIPE_ORDER)
                .orElse(null);
    }

    public static boolean isBelowCompressor(Level level, BlockPos compressorPos) {
        BlockPos press = compressorPos.below(2);
        return level.hasChunkAt(press) && level.getBlockEntity(press) instanceof DieCastingMachineBlockEntity;
    }

    private boolean hasCompressor(BlockPos pos) {
        return level.hasChunkAt(pos) && VACUUM_PUMP.equals(ForgeRegistries.BLOCKS.getKey(level.getBlockState(pos).getBlock()));
    }

    private CompressorMode getCompressorMode() {
        BlockPos pumpPos = worldPosition.above(2);
        if (!hasCompressor(pumpPos) || !(level.getBlockEntity(pumpPos) instanceof KineticBlockEntity pump)
                || !(pump instanceof VacuumChamberModeAccessor compressor)) {
            return CompressorMode.NORMAL;
        }
        boolean powered = pump.getSpeed() != 0;
        if (compressor.wildfires$isPressurizing()) {
            return powered ? CompressorMode.PRESSURIZING : CompressorMode.NORMAL;
        }
        return powered ? CompressorMode.VACUUM : CompressorMode.UNPOWERED_VACUUM;
    }

    private enum CompressorMode {
        NORMAL, PRESSURIZING, VACUUM, UNPOWERED_VACUUM;

        private boolean allows(DieCastingRecipe recipe) {
            return recipe.requiresVacuum() ? this == VACUUM : this == NORMAL || this == PRESSURIZING;
        }
    }

    private void addAirflowParticles() {
        double centerX = worldPosition.getX() + 0.5;
        double centerY = worldPosition.getY() + 1.2;
        double centerZ = worldPosition.getZ() + 0.5;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            double distance = 1.0 + level.random.nextDouble() * 0.3;
            double sideways = (level.random.nextDouble() - 0.5) * 0.8;
            double x = centerX + side.getStepX() * distance + side.getStepZ() * sideways;
            double y = worldPosition.getY() + 0.75 + level.random.nextDouble() * 0.3;
            double z = centerZ + side.getStepZ() * distance + side.getStepX() * sideways;
            level.addParticle(ParticleTypes.CLOUD, x, y, z,
                    (centerX - x) * 0.055, (centerY - y) * 0.055, (centerZ - z) * 0.055);
        }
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
        remainingWork = 0;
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
            tag.putBoolean("DeepStroke", deepStroke);
        }
    }

    @Override
    protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        upperMold = ItemStack.of(tag.getCompound("UpperMold")).copyWithCount(1);
        if (clientPacket) {
            pressing = tag.getBoolean("Pressing");
            deepStroke = tag.getBoolean("DeepStroke");
        } else {
            // Existing machines can have a saved shaft connection above or below.
            if (worldPosition.above().equals(source) || worldPosition.below().equals(source)) {
                clearKineticInformation();
                sequenceContext = null;
                updateSpeed = true;
            }
            clearCycle();
        }
    }
}
