package first.wildfires.mixin.create;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinInventory;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import first.wildfires.storage.GiantCanProcessing;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.chauvedev.woodencog.recipes.heatedRecipes.ItemHeatingBehaviour", remap = false)
public abstract class GiantCanBasinHeatingMixin {
    @Shadow private static boolean reservedByMachine(BasinBlockEntity basin, ItemStack stack) { throw new AssertionError(); }
    @Shadow private static int storeMoltenMetal(BasinBlockEntity basin, FluidStack fluid, boolean foundry,
            IFluidHandler.FluidAction action) { throw new AssertionError(); }

    @Inject(method = "processHeatedItem", at = @At("HEAD"), cancellable = true)
    private void wildfires$meltFilledCan(BasinBlockEntity basin, BasinInventory input, int slot,
            ItemStack can, float temperature, boolean foundry, CallbackInfoReturnable<Boolean> ci) {
        if (!GiantCanProcessing.hasContents(can)) return;
        // Do not fall through to the generic residue/overheating path for a loaded container.
        ci.setReturnValue(false);
        if (!(basin.getLevel() instanceof ServerLevel server) || reservedByMachine(basin, can)) return;
        ci.setReturnValue(GiantCanProcessing.meltCan(server, basin.getBlockPos(), input, slot, can, temperature,
                (liquid, action) -> wildfires$storeFully(basin, liquid, foundry, action)));
    }

    @Unique
    private static boolean wildfires$storeFully(BasinBlockEntity basin, FluidStack liquid, boolean foundry,
            IFluidHandler.FluidAction action) {
        if (action.simulate()) return storeMoltenMetal(basin, liquid, foundry, action) == liquid.getAmount();
        Map<SmartFluidTankBehaviour.TankSegment, CompoundTag> before = new LinkedHashMap<>();
        for (var type : java.util.List.of(SmartFluidTankBehaviour.INPUT, SmartFluidTankBehaviour.OUTPUT)) {
            var behaviour = basin.getBehaviour(type);
            if (behaviour != null) {
                for (var segment : behaviour.getTanks()) before.put(segment, segment.writeNBT());
            }
        }
        if (storeMoltenMetal(basin, liquid, foundry, action) == liquid.getAmount()) return true;
        before.forEach((segment, nbt) -> {
            segment.readNBT(nbt, false);
            segment.onFluidStackChanged();
        });
        return false;
    }
}
