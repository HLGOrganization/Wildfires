package first.wildfires.mixin.tfc;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import first.wildfires.bow.BowArmItem;
import first.wildfires.tfc.heat.CapacityOnlyHeatHandler;
import net.dries007.tfc.ForgeEventHandler;
import net.dries007.tfc.common.capabilities.heat.HeatDefinition;
import net.dries007.tfc.common.capabilities.heat.HeatHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ForgeEventHandler.class, remap = false)
public abstract class ItemHeatCapabilityMixin {
    @WrapOperation(method = "attachItemCapabilities", at = @At(value = "INVOKE",
        target = "Lnet/dries007/tfc/common/capabilities/heat/HeatDefinition;create()Lnet/minecraftforge/common/capabilities/ICapabilityProvider;"))
    private static ICapabilityProvider wildfires$configureItemHeat(HeatDefinition definition,
            Operation<ICapabilityProvider> original, AttachCapabilitiesEvent<ItemStack> event) {
        ICapabilityProvider provider = original.call(definition);
        ItemStack stack = event.getObject();
        if (BowArmItem.isBowArm(stack) && provider instanceof HeatHandler heat) {
            return new BowArmItem.ArmHeatHandler(stack, heat);
        }
        if (provider instanceof HeatHandler heat && heat.getClass() == HeatHandler.class
                && heat.getWorkingTemperature() == 0.0F && heat.getWeldingTemperature() == 0.0F) {
            return new CapacityOnlyHeatHandler(stack.getItem(), heat.getHeatCapacity());
        }
        return provider;
    }
}
