package first.wildfires.mixin.legendarysurvivaloverhaul;

import net.dries007.tfc.util.Fuel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import first.wildfires.compat.firmalife.GreenhouseHeating;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sfiomn.legendarysurvivaloverhaul.common.blockentities.AbstractThermalBlockEntity;
import sfiomn.legendarysurvivaloverhaul.common.blockentities.HeaterBlockEntity;

/** Only the stove base ticks. Read the post-tick flame state without consuming extra fuel. */
@Mixin(value = AbstractThermalBlockEntity.class, remap = false)
public abstract class HeaterGreenhouseMixin {
    @Shadow(remap = false) private int tickCount;

    private static Fuel wildfires$fuel(ItemStack stack) {
        Fuel fuel = Fuel.get(stack);
        return fuel != null && fuel.getDuration() > 0 && fuel.getTemperature() > 0
                && Float.isFinite(fuel.getTemperature()) ? fuel : null;
    }

    @Inject(method = "isItemValid", at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void wildfires$acceptFuel(Item item, CallbackInfoReturnable<Boolean> result) {
        if ((Object) this instanceof HeaterBlockEntity && wildfires$fuel(item.getDefaultInstance()) != null) {
            result.setReturnValue(true);
        }
    }

    // Only commit the temperature when the stove actually takes this stack.
    @Redirect(method = "refillFuel", at = @At(value = "INVOKE", remap = false,
            target = "Lsfiomn/legendarysurvivaloverhaul/common/blockentities/AbstractThermalBlockEntity;getFuelValue(Lnet/minecraft/world/item/ItemStack;)I"),
            remap = false, require = 1)
    private int wildfires$ignite(AbstractThermalBlockEntity device, ItemStack stack) {
        if (device instanceof HeaterBlockEntity) {
            Fuel fuel = wildfires$fuel(stack);
            if (fuel != null) {
                device.getPersistentData().putFloat(GreenhouseHeating.STOVE_FUEL_TEMP, fuel.getTemperature());
                return (int) Math.min(Integer.MAX_VALUE, 2L * fuel.getDuration());
            }
            device.getPersistentData().remove(GreenhouseHeating.STOVE_FUEL_TEMP);
        }
        return device.getFuelValue(stack);
    }

    // LSO normally decrements once per 21 ticks. TFC durations are already ticks.
    @Inject(method = "serverTick", at = @At("HEAD"), remap = false, require = 1)
    private static void wildfires$tickFuel(Level level, BlockPos pos, BlockState state,
                                           AbstractThermalBlockEntity device, CallbackInfo ci) {
        if (device instanceof HeaterBlockEntity && device.isLit()
                && device.getPersistentData().contains(GreenhouseHeating.STOVE_FUEL_TEMP)) {
            ((HeaterGreenhouseMixin) (Object) device).tickCount = 21;
        }
    }

    @Inject(method = "serverTick", at = @At("RETURN"), remap = false, require = 1)
    private static void wildfires$warmGreenhouse(Level level, BlockPos pos, BlockState previous,
                                                 AbstractThermalBlockEntity device, CallbackInfo ci) {
        if (!(level instanceof ServerLevel server) || !(device instanceof HeaterBlockEntity)
                || device.isRemoved()) return;
        if (!device.isLit()) {
            device.getPersistentData().remove(GreenhouseHeating.STOVE_FUEL_TEMP);
            return;
        }
        BlockState current = device.getBlockState();
        if (current.hasProperty(BlockStateProperties.LIT) && current.getValue(BlockStateProperties.LIT)
                && GreenhouseHeating.isInside(server, pos)) {
            GreenhouseHeating.recordWork(server, device);
        }
    }
}
